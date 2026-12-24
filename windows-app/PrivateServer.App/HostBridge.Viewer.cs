using System.IO;
using System.Net.Http;
using System.Text.Json;
using System.Windows.Threading;
using PrivateServer.Core;
using Clipboard = System.Windows.Forms.Clipboard;

namespace PrivateServer.App;

public sealed partial class HostBridge
{
    private readonly ViewerClipboard _viewerClipboard;
    private readonly Dictionary<string, ViewerTransfer> _viewerTransfers = new();
    private readonly SemaphoreSlim _viewerTransferSlot = new(1, 1);
    private RemoteDesktopSession? _viewer;
    private string? _viewerServer;
    private CancellationTokenSource? _audio;
    private bool _audioEnabled;
    private bool _viewerFocused;

    private static Dispatcher Ui => System.Windows.Application.Current.Dispatcher;

    private object HandleClientStreamStart(JsonElement payload)
    {
        if (_viewer is not null) throw new InvalidOperationException("A desktop viewer is already open.");
        var serverId = GetString(payload, "serverId");
        var session = new RemoteDesktopSession(GetOrCreateClient(serverId));
        _viewer = session;
        _viewerServer = serverId;
        _audioEnabled = false;
        _viewerFocused = false;
        try
        {
            session.Start(GetInt(payload, "monitor", 0), GetInt(payload, "quality", 1), GetInt(payload, "fps", 0),
                GetBool(payload, "viewOnly"), frame => HandleViewerEvent(session, serverId, frame));
        }
        catch
        {
            _viewer = null;
            _viewerServer = null;
            session.Dispose();
            throw;
        }
        return new { ok = true };
    }

    private void HandleViewerEvent(RemoteDesktopSession session, string serverId, DesktopFrameEvent frame)
    {
        if (frame.Control is { Type: "clipboard-changed" } clipboard && frame.SessionId is string id)
        {
            _viewerClipboard.RemoteChange(session, id, clipboard.Seq);
            return;
        }
        if (frame.Kind is "connected" or "disconnected" or "closed")
        {
            Ui.BeginInvoke(() =>
            {
                if (_viewer != session) return;
                if (frame.Kind == "connected" && frame.SessionId == session.SessionId && session.SessionId is not null)
                {
                    _viewerClipboard.SetSession(session);
                    if (_audioEnabled) StartAudio(session, serverId);
                }
                else
                {
                    _viewerFocused = false;
                    _viewerClipboard.SetSession(null);
                    StopAudio();
                }
                if (frame.Kind == "closed")
                {
                    _viewer = null;
                    _viewerFocused = false;
                    _viewerServer = null;
                    session.Dispose();
                }
            });
        }
        if (_viewer == session) _emitToUi("remote-frame", new { serverId, frame });
    }

    private async Task<object> HandleClientStreamStopAsync(JsonElement payload)
    {
        if (_viewer is not { } session || _viewerServer != GetString(payload, "serverId")) return new { ok = true };
        _viewer = null;
        _viewerServer = null;
        _viewerFocused = false;
        _viewerClipboard.SetSession(null);
        StopAudio();
        await session.StopAsync();
        session.Dispose();
        return new { ok = true };
    }

    private RemoteDesktopSession RequireViewer(JsonElement payload, bool input = false, bool trusted = false)
    {
        var session = _viewer;
        if (session?.SessionId is null || _viewerServer != GetString(payload, "serverId") ||
            (input && session.ViewOnly) || (trusted && !session.Trusted))
            throw new InvalidOperationException("Action unavailable for this desktop session.");
        return session;
    }

    private async Task<object> HandleClientInputAsync(JsonElement payload, CancellationToken ct)
    {
        var session = RequireViewer(payload, input: true);
        var events = JsonSerializer.Deserialize<object[]>(payload.GetProperty("events").GetRawText(), JsonOptions) ?? [];
        await session.SendInputAsync(events, session.ConnectionToken);
        return new { ok = true };
    }

    private async Task<object> HandleDesktopControlAsync(JsonElement payload)
    {
        var op = GetString(payload, "op");
        var session = RequireViewer(payload,
            input: op is "privacy" or "lockOnEnd" or "lockNow" or "sas" or "restart" or "shutdown",
            trusted: op is "clipboard" or "privacy" or "lockOnEnd" or "lockNow" or "restart" or "shutdown");
        var enabled = GetBool(payload, "enabled");
        object args = op switch
        {
            "clipboard" or "privacy" or "lockOnEnd" => new { enabled },
            "viewOnly" when !session.OwnerViewOnly || enabled => new { enabled },
            "monitor" when GetInt(payload, "monitor", -2) is >= -1 and <= 15 => new { monitor = GetInt(payload, "monitor", 0) },
            "quality" when GetInt(payload, "quality", -1) is >= 0 and <= 3 &&
                GetInt(payload, "fps", -1) is 0 or 8 or 15 or 24 or 30
                => new { quality = GetInt(payload, "quality", 1), fps = GetInt(payload, "fps", 0) },
            "sas" or "lockNow" => new { },
            "chat" => new { text = DesktopProtocol.ValidateChat(GetString(payload, "text")) },
            "restart" or "shutdown" when GetBool(payload, "confirm") => new { confirm = true },
            _ => throw new InvalidOperationException("Invalid desktop command."),
        };
        if (op is "restart" or "shutdown")
        {
            if (!ConfirmPower(op == "shutdown")) return new { cancelled = true };
            if (session != RequireViewer(payload, input: true, trusted: true)) throw new InvalidOperationException();
        }
        return await session.ControlAsync(op, args, session.ConnectionToken);
    }

    private bool ConfirmPower(bool shutdown)
    {
        bool english = _store.Load().Preferences.Language == "en";
        string question = (shutdown, english) switch
        {
            (true, true) => "Shut down the remote PC now? You cannot turn it on again from here.",
            (true, false) => "هل تريد إيقاف تشغيل اللابتوب البعيد الآن؟ لن تستطيع تشغيله من هنا.",
            (false, true) => "Restart the remote Windows PC now?",
            (false, false) => "تأكد إنك عايز تعيد تشغيل اللابتوب البعيد دلوقتي.",
        };
        string title = (shutdown, english) switch
        {
            (true, true) => "Shut down remote PC",
            (true, false) => "إيقاف تشغيل اللابتوب",
            (false, true) => "Restart remote PC",
            (false, false) => "إعادة تشغيل اللابتوب",
        };
        return System.Windows.MessageBox.Show(System.Windows.Application.Current.MainWindow, question, title,
            System.Windows.MessageBoxButton.YesNo, System.Windows.MessageBoxImage.Warning,
            System.Windows.MessageBoxResult.No) == System.Windows.MessageBoxResult.Yes;
    }

    private object HandleDesktopAudio(JsonElement payload)
    {
        var session = RequireViewer(payload);
        _audioEnabled = GetBool(payload, "enabled");
        if (_audioEnabled) StartAudio(session, GetString(payload, "serverId"));
        else StopAudio();
        return new { enabled = _audioEnabled };
    }

    private void StartAudio(RemoteDesktopSession session, string serverId)
    {
        StopAudio();
        if (session.SessionId is not { } id) return;
        var cancel = CancellationTokenSource.CreateLinkedTokenSource(session.ConnectionToken);
        _audio = cancel;
        var client = GetOrCreateClient(serverId);
        _ = Task.Run(async () =>
        {
            var ct = cancel.Token;
            try { await ViewerAudio.PlayAsync(client, id, ct); }
            catch (OperationCanceledException) when (ct.IsCancellationRequested) { }
            catch (Exception) { }
            finally
            {
                _ = Ui.BeginInvoke(() =>
                {
                    if (_audio == cancel)
                    {
                        _audio = null;
                        if (!ct.IsCancellationRequested)
                        {
                            _audioEnabled = false;
                            _emitToUi("viewer-notice", new { code = "audioUnavailable" });
                        }
                    }
                    cancel.Dispose();
                });
            }
        });
    }

    private void StopAudio()
    {
        _audio?.Cancel();
        _audio = null;
    }

    private async Task<object> SaveDesktopScreenshotAsync(JsonElement payload)
    {
        var session = RequireViewer(payload);
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        var ct = session.ConnectionToken;
        using var res = await client.SendSignedAsync(HttpMethod.Get, $"/api/desktop/screenshot?monitor={session.Monitor}",
            completion: HttpCompletionOption.ResponseHeadersRead, ct: ct);
        res.EnsureSuccessStatusCode();
        const int maximum = 24 * 1024 * 1024;
        long length = res.Content.Headers.ContentLength ?? 0;
        if (res.Content.Headers.ContentType?.MediaType != "image/png" || length is < 33 or > maximum)
            throw new InvalidDataException("Invalid screenshot response.");
        await using var source = await res.Content.ReadAsStreamAsync(ct);
        var header = new byte[8];
        await source.ReadExactlyAsync(header, ct);
        if (!DesktopProtocol.IsPng(header)) throw new InvalidDataException("Invalid screenshot PNG.");

        string profile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        if (string.IsNullOrWhiteSpace(profile)) throw new IOException("Windows user profile unavailable.");
        RequireRealDirectory(profile);
        string pictures = Path.Combine(profile, "Pictures");
        RequireRealDirectory(pictures);
        string folder = Path.Combine(pictures, "Private Remote Control");
        RequireRealDirectory(folder);
        string path = Path.Combine(folder, $"Private Remote Control {DateTime.Now:yyyy-MM-dd HH-mm-ss}-{Guid.NewGuid():N}.png");
        string partial = path + ".part";
        try
        {
            await using (var output = new FileStream(partial, FileMode.CreateNew, FileAccess.Write, FileShare.None, 65536, true))
            {
                await output.WriteAsync(header, ct);
                var buffer = new byte[65536];
                long written = header.Length;
                int read;
                while ((read = await source.ReadAsync(buffer, ct)) != 0)
                {
                    if (read > length - written) throw new InvalidDataException("Invalid screenshot length.");
                    await output.WriteAsync(buffer.AsMemory(0, read), ct);
                    written += read;
                }
                if (written != length) throw new EndOfStreamException("Incomplete screenshot.");
            }
            File.Move(partial, path);
        }
        catch
        {
            try { File.Delete(partial); } catch { }
            throw;
        }
        return new { path };
    }

    private static void RequireRealDirectory(string path)
    {
        var dir = Directory.CreateDirectory(path);
        if ((dir.Attributes & FileAttributes.ReparsePoint) != 0) throw new IOException("Redirected output folder.");
    }

    private async Task<object> GetDesktopHistoryAsync(JsonElement payload, CancellationToken ct)
    {
        var data = await GetOrCreateClient(GetString(payload, "serverId")).GetJsonAsync("/api/desktop/sessions", ct);
        return data.GetProperty("history").EnumerateArray().Take(50).Select(entry => new
        {
            deviceName = GetString(entry, "deviceName"),
            platform = GetString(entry, "platform"),
            startedAt = entry.GetProperty("startedAt").GetInt64(),
            durationMs = entry.GetProperty("durationMs").GetInt64(),
            reason = GetString(entry, "reason"),
        }).ToArray();
    }

    internal void LocalClipboardChanged() => _viewerClipboard.LocalChange();

    private object HandleViewerFocus(JsonElement payload)
    {
        if (_viewerServer == GetString(payload, "serverId")) _viewerFocused = GetBool(payload, "focused");
        return new { ok = true };
    }

    internal bool CanCaptureViewerKeys => _viewerFocused && _viewer is { SessionId: not null, ViewOnly: false };

    internal async Task SendViewerKeyAsync(int key, int mod)
    {
        if (!CanCaptureViewerKeys || _viewer is not { } session) return;
        try
        {
            if (key == 76 && (mod & 8) != 0)
            {
                if (session.Trusted) await session.ControlAsync("lockNow", new { }, session.ConnectionToken);
            }
            else
            {
                await session.SendInputAsync([new { op = "key", key, mod }], session.ConnectionToken);
            }
        }
        catch (Exception) { }
    }

    private async Task<object> HandleViewerPasteAsync(JsonElement payload)
    {
        var session = RequireViewer(payload, input: true);
        if (Clipboard.ContainsFileDropList())
        {
            if (!session.CanWriteClipboard) throw new InvalidOperationException("File clipboard is disabled.");
            return await QueueViewerFilesAsync(payload, Clipboard.GetFileDropList().Cast<string>().ToArray());
        }
        await session.SendInputAsync([new { op = "key", key = 86, mod = 2 }], session.ConnectionToken);
        return new { ok = true };
    }

    private async Task<object> CopyRemoteFileAsync(JsonElement payload)
    {
        var session = RequireViewer(payload);
        if (!session.Trusted || !session.ClipboardEnabled) throw new InvalidOperationException("File clipboard is disabled.");
        var serverId = GetString(payload, "serverId");
        var ct = session.ConnectionToken;
        var folder = Path.Combine(Path.GetTempPath(), "Private Remote Control", Guid.NewGuid().ToString("N"));
        RequireRealDirectory(Path.GetDirectoryName(folder)!);
        Directory.CreateDirectory(folder);
        DeviceIdentity.ApplyOwnerOnlyAcl(folder);
        string name = GetString(payload, "fileName");
        await FileTransferClient.DownloadFileAsync(GetOrCreateClient(serverId), GetString(payload, "remoteRoot"),
            GetString(payload, "remotePath"), folder, name, null, ct);
        if (!session.ClipboardEnabled || session != _viewer) throw new InvalidOperationException("File clipboard is disabled.");
        ct.ThrowIfCancellationRequested();
        Clipboard.SetFileDropList(new System.Collections.Specialized.StringCollection { Path.Combine(folder, name) });
        return new { ok = true };
    }

    internal async Task<object> QueueViewerFilesAsync(JsonElement payload, IReadOnlyList<string> paths)
    {
        var session = RequireViewer(payload, input: true);
        var serverId = GetString(payload, "serverId");
        var root = GetString(payload, "remoteRoot");
        var folder = GetString(payload, "remoteFolder");
        if (paths.Count == 0) return new { ok = true };
        if (paths.Count > 32 || _viewerTransfers.Count + paths.Count > 128)
            throw new InvalidOperationException("Too many files in the transfer queue.");
        await RequireWritableRootAsync(GetOrCreateClient(serverId), root, session.ConnectionToken);

        var files = paths.Select(path => new FileInfo(path)).ToArray();
        if (files.Any(file => !file.Exists)) throw new IOException("Select existing local files.");
        foreach (var file in files)
        {
            var transfer = new ViewerTransfer(serverId, root, folder, file.FullName, file.Name, Upload: true,
                file.Length, file.LastWriteTimeUtc);
            _viewerTransfers.Add(transfer.Id, transfer);
            ScheduleTransfer(transfer, session);
        }
        return new { ok = true };
    }

    private object QueueViewerDownload(JsonElement payload)
    {
        var session = RequireViewer(payload);
        if (_viewerTransfers.Count >= 128) throw new InvalidOperationException("Too many files in the transfer queue.");
        if (PickFolderPath() is not string path) return new { ok = true };
        var transfer = new ViewerTransfer(GetString(payload, "serverId"), GetString(payload, "remoteRoot"),
            GetString(payload, "remotePath"), path, GetString(payload, "fileName"), Upload: false, 0, default);
        _viewerTransfers.Add(transfer.Id, transfer);
        ScheduleTransfer(transfer, session);
        return new { ok = true };
    }

    private Task<object> ResumeViewerTransferAsync(JsonElement payload)
    {
        var id = GetString(payload, "id");
        if (!_viewerTransfers.TryGetValue(id, out var transfer) || transfer.Server != GetString(payload, "serverId"))
            throw new InvalidOperationException("Transfer unavailable.");
        var session = RequireViewer(payload, input: transfer.Upload);
        if (!_transferCancels.ContainsKey(id)) ScheduleTransfer(transfer, session);
        return Task.FromResult<object>(new { ok = true });
    }

    private void ScheduleTransfer(ViewerTransfer job, RemoteDesktopSession session)
    {
        var cancel = CancellationTokenSource.CreateLinkedTokenSource(session.ConnectionToken);
        if (!_transferCancels.TryAdd(job.Id, cancel)) { cancel.Dispose(); return; }
        _ = RunViewerTransferAsync(job, session, cancel);
    }

    private async Task RunViewerTransferAsync(ViewerTransfer job, RemoteDesktopSession session, CancellationTokenSource cancel)
    {
        var progress = job.Progress ?? new ClientTransferProgress(job.Id, job.Upload ? "upload" : "download", job.Name, 0, job.Size, "queued", 0);
        void Report(ClientTransferProgress value)
        {
            job.Progress = progress = value;
            _emitToUi("viewer-transfer", new { serverId = job.Server, progress = value });
        }
        Report(progress with { Status = "queued" });
        bool entered = false;
        string? outcome = null;
        try
        {
            var ct = cancel.Token;
            await _viewerTransferSlot.WaitAsync(ct);
            entered = true;
            var client = GetOrCreateClient(job.Server);
            if (job.Upload)
            {
                if (session.ViewOnly) throw new InvalidOperationException();
                var file = new FileInfo(job.Local);
                if (!file.Exists || file.Length != job.Size || file.LastWriteTimeUtc != job.Modified)
                    throw new InvalidDataException();
                await RequireWritableRootAsync(client, job.Root, ct);
                await FileTransferClient.UploadFileAsync(client, job.Local, job.Root, job.Remote, Report, ct, job.Id);
            }
            else
            {
                await FileTransferClient.DownloadFileAsync(client, job.Root, job.Remote, job.Local, job.Name,
                    Report, ct, job.Download);
            }
            _viewerTransfers.Remove(job.Id);
        }
        catch (OperationCanceledException) { outcome = "paused"; }
        catch (InvalidDataException)
        {
            _viewerTransfers.Remove(job.Id);
            outcome = "failed";
        }
        catch (Exception) { outcome = "paused"; }
        finally
        {
            _transferCancels.TryRemove(job.Id, out _);
            cancel.Dispose();
            if (entered) _viewerTransferSlot.Release();
        }
        if (outcome is not null) Report(progress with { Status = outcome });
    }

    private static async Task RequireWritableRootAsync(PinnedTlsClient client, string root, CancellationToken ct)
    {
        var info = await client.GetJsonAsync("/api/info", ct);
        if (!info.GetProperty("roots").EnumerateArray().Any(r => GetString(r, "id") == root && GetBool(r, "writable")))
            throw new UnauthorizedAccessException("Remote folder is read-only.");
    }

    private static int GetInt(JsonElement payload, string name, int fallback) =>
        payload.TryGetProperty(name, out var value) && value.TryGetInt32(out int result) ? result : fallback;

    private sealed record ViewerTransfer(string Server, string Root, string Remote, string Local, string Name,
        bool Upload, long Size, DateTime Modified)
    {
        public string Id { get; } = Guid.NewGuid().ToString("D");
        public DownloadCheckpoint Download => _download ??= new(Id);
        private DownloadCheckpoint? _download;
        public ClientTransferProgress? Progress { get; set; }
    }
}
