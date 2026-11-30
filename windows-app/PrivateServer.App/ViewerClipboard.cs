using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows.Threading;
using PrivateServer.Core;
using Clipboard = System.Windows.Forms.Clipboard;

namespace PrivateServer.App;

internal sealed class ViewerClipboard(Dispatcher dispatcher, Action<string> notify)
{
    private readonly SemaphoreSlim _work = new(1, 1);
    private RemoteDesktopSession? _session;
    private string? _connection;
    private uint _remoteSeq;
    private uint? _ownSequence;
    private byte[]? _lastText;
    private byte[]? _lastImage;
    private bool _localPending;
    private uint? _pendingRemote;

    [DllImport("user32.dll")]
    private static extern uint GetClipboardSequenceNumber();

    public void SetSession(RemoteDesktopSession? session)
    {
        _session = session;
        _connection = session?.SessionId;
        _remoteSeq = 0;
        _ownSequence = null;
        _lastText = _lastImage = null;
        _pendingRemote = null;
        _localPending = false;
    }

    public void LocalChange()
    {
        if (_session?.CanWriteClipboard != true) return;
        _localPending = true;
        _ = DrainAsync();
    }

    public void RemoteChange(RemoteDesktopSession session, string id, uint seq)
    {
        dispatcher.BeginInvoke(() =>
        {
            if (_session != session || _connection != id || !session.ClipboardEnabled) return;
            _pendingRemote = seq;
            _ = DrainAsync();
        });
    }

    private async Task DrainAsync()
    {
        if (!_work.Wait(0)) return;
        try
        {
            while (_session is { SessionId: not null } session && _connection == session.SessionId &&
                (_localPending || _pendingRemote is not null))
            {
                var id = _connection;
                var ct = session.ConnectionToken;
                try
                {
                    if (_localPending)
                    {
                        _localPending = false;
                        if (session.CanWriteClipboard) await PushAsync(session, id, ct);
                    }
                    if (_pendingRemote is uint remote && Current(session, id, ct))
                    {
                        _pendingRemote = null;
                        if (session.ClipboardEnabled && remote != _remoteSeq)
                            await PullAsync(session, id, ct);
                    }
                }
                catch (OperationCanceledException) { }
                catch (Exception)
                {
                    if (Current(session, id, ct)) notify("clipboardUnavailable");
                }
            }
        }
        finally { _work.Release(); }
    }

    private bool Current(RemoteDesktopSession session, string? id, CancellationToken ct)
        => _session == session && _connection == id && session.SessionId == id && !ct.IsCancellationRequested;

    private async Task PushAsync(RemoteDesktopSession session, string? id, CancellationToken ct)
    {
        uint localSeq = GetClipboardSequenceNumber();
        if (_ownSequence == localSeq) return;
        if (Clipboard.ContainsFileDropList()) return; // A file moves only on explicit paste/drop.
        DesktopClipboard item;
        byte[] hash;
        if (Clipboard.ContainsImage())
        {
            using var bitmap = Clipboard.GetImage();
            if (bitmap is null || bitmap.Width > 16384 || bitmap.Height > 16384 || (long)bitmap.Width * bitmap.Height > 64_000_000)
            {
                notify("clipboardTooLarge");
                return;
            }
            using var bytes = new MemoryStream();
            bitmap.Save(bytes, ImageFormat.Png);
            if (bytes.Length > DesktopClipboard.PngLimit)
            {
                notify("clipboardTooLarge");
                return;
            }
            var png = bytes.ToArray();
            hash = DesktopClipboard.HashImage(png);
            if (DesktopClipboard.IsEcho(_lastImage, hash)) return;
            item = new(0, "image", Png: png);
        }
        else if (Clipboard.ContainsText())
        {
            string value = Clipboard.GetText();
            if (!DesktopClipboard.FitsText(value))
            {
                notify("clipboardTooLarge");
                return;
            }
            hash = DesktopClipboard.HashText(value);
            if (DesktopClipboard.IsEcho(_lastText, hash)) return;
            item = new(0, "text", value);
        }
        else return;

        var seq = await session.WriteClipboardAsync(item, ct);
        if (Current(session, id, ct))
        {
            _remoteSeq = seq;
            _lastText = item.Kind == "text" ? hash : null;
            _lastImage = item.Kind == "image" ? hash : null;
        }
    }

    private async Task PullAsync(RemoteDesktopSession session, string? id, CancellationToken ct)
    {
        var localBefore = GetClipboardSequenceNumber();
        var item = await session.ReadClipboardAsync(_remoteSeq, ct);
        if (!Current(session, id, ct) || !session.ClipboardEnabled) return;
        if (item.Kind == "unchanged" || localBefore != GetClipboardSequenceNumber()) return;
        if (item.Kind == "text" && item.Text is { Length: > 0 } value)
        {
            var hash = DesktopClipboard.HashText(value);
            if (!DesktopClipboard.IsEcho(_lastText, hash))
            {
                Clipboard.SetText(value);
                (_lastText, _lastImage) = (hash, null);
            }
        }
        else if (item.Kind == "image" && item.Png is { } png)
        {
            var hash = DesktopClipboard.HashImage(png);
            if (!DesktopClipboard.IsEcho(_lastImage, hash))
            {
                using var bytes = new MemoryStream(png, writable: false);
                using var decoded = Image.FromStream(bytes, useEmbeddedColorManagement: false, validateImageData: true);
                using var bitmap = new Bitmap(decoded);
                Clipboard.SetImage(bitmap);
                // Hash the actual image representation Windows will hand back to the listener.
                using var clipboardImage = Clipboard.GetImage();
                if (clipboardImage is not null)
                {
                    using var encoded = new MemoryStream();
                    clipboardImage.Save(encoded, ImageFormat.Png);
                    hash = DesktopClipboard.HashImage(encoded.GetBuffer().AsSpan(0, (int)encoded.Length));
                }
                (_lastText, _lastImage) = (null, hash);
            }
        }
        else if (item.Kind is "empty" or "text")
        {
            Clipboard.Clear();
            _lastText = _lastImage = null;
        }
        _ownSequence = GetClipboardSequenceNumber();
        _remoteSeq = item.Seq;
    }
}
