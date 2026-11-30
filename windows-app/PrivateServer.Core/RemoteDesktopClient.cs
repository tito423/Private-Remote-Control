using System.Buffers.Binary;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.NetworkInformation;
using System.Text;
using System.Text.Json;

namespace PrivateServer.Core;

public sealed record DesktopFrameEvent(
    string Kind,
    string? Base64Jpeg = null,
    int Width = 0,
    int Height = 0,
    int CursorX = -1,
    int CursorY = -1,
    string? SessionId = null,
    bool Trusted = false,
    bool ClipboardEnabled = false,
    bool ViewOnly = false,
    bool OwnerViewOnly = false,
    double Fps = 0,
    long BitsPerSecond = 0,
    long RttMs = 0,
    DesktopControlEvent? Control = null);

public sealed class RemoteDesktopSession(PinnedTlsClient client) : IDisposable
{
    private readonly CancellationTokenSource _stop = new();
    private readonly SemaphoreSlim _networkRestored = new(0, 1);
    private CancellationToken _connectionToken = new(true);
    private Task? _loop;
    private volatile bool _denyReconnect;
    private bool _clipboardRequested = true;
    private long _restartDeadline;
    private int _fps;
    private int _lastWidth;
    private int _lastHeight;

    public string? SessionId { get; private set; }
    public int Monitor { get; private set; }
    public int Quality { get; private set; }
    public bool ViewOnly { get; private set; }
    public bool OwnerViewOnly { get; private set; }
    public bool Trusted { get; private set; }
    public bool ClipboardEnabled { get; private set; }
    public CancellationToken ConnectionToken => _connectionToken;
    public bool CanWriteClipboard => SessionId is not null && Trusted && ClipboardEnabled && !ViewOnly;

    public void Start(int monitor, int quality, int fps, bool viewOnly, Action<DesktopFrameEvent> onEvent)
    {
        if (monitor is < -1 or > 15 || quality is < 0 or > 3 || (fps != 0 && fps is < 4 or > 30))
            throw new ArgumentOutOfRangeException(nameof(monitor));
        Monitor = monitor;
        Quality = quality;
        ViewOnly = viewOnly;
        _fps = fps;
        _loop = Task.Run(() => RunAsync(onEvent, _stop.Token));
    }

    private async Task RunAsync(Action<DesktopFrameEvent> emit, CancellationToken ct)
    {
        string? previousSession = null;
        int delay = 1;
        bool first = true;
        NetworkChange.NetworkAvailabilityChanged += OnNetworkAvailabilityChanged;
        try
        {
            while (!ct.IsCancellationRequested && !_denyReconnect)
            {
                using var connection = CancellationTokenSource.CreateLinkedTokenSource(ct);
                _connectionToken = connection.Token;
                try
                {
                    var restarted = Interlocked.Read(ref _restartDeadline);
                    if (!first)
                    {
                        if (restarted != 0 && Environment.TickCount64 >= restarted)
                        {
                            emit(new("restart-timeout"));
                            break;
                        }
                        emit(new(restarted == 0 ? "reconnecting" : "restarting"));
                        if (restarted == 0)
                            await _networkRestored.WaitAsync(TimeSpan.FromSeconds(delay), ct);
                        else
                        {
                            connection.CancelAfter(TimeSpan.FromMilliseconds(Math.Max(0, restarted - Environment.TickCount64)));
                            await Task.Delay(TimeSpan.FromSeconds(5), connection.Token);
                        }
                        delay = Math.Min(10, delay * 2);
                        if (await PingAndCheckStoppedAsync(previousSession, connection.Token))
                        {
                            emit(new("stopped"));
                            break;
                        }
                    }

                    string url = $"/api/desktop/stream?monitor={Monitor}&quality={Quality}&cursor=local&v=2" +
                        $"&clipboard={(_clipboardRequested ? 1 : 0)}&viewOnly={(ViewOnly ? 1 : 0)}";
                    using var res = await client.SendSignedAsync(HttpMethod.Get, url,
                        completion: HttpCompletionOption.ResponseHeadersRead, ct: connection.Token);
                    res.EnsureSuccessStatusCode();
                    connection.CancelAfter(Timeout.InfiniteTimeSpan);
                    var sessionId = Header(res, "X-Desktop-Session");
                    if (!Guid.TryParseExact(sessionId, "D", out _)) throw new InvalidDataException("Invalid desktop session.");
                    SessionId = sessionId;
                    previousSession = sessionId;
                    Trusted = Header(res, "X-Desktop-Trusted") == "1";
                    ClipboardEnabled = Trusted && Header(res, "X-Desktop-Clipboard") == "1";
                    OwnerViewOnly = false;
                    _lastWidth = _lastHeight = 0;
                    Interlocked.Exchange(ref _restartDeadline, 0);
                    delay = 1;
                    first = false;
                    emit(new("connected", SessionId: sessionId, Trusted: Trusted, ClipboardEnabled: ClipboardEnabled, ViewOnly: ViewOnly));

                    var ping = KeepAliveAsync(emit, sessionId, connection);
                    try
                    {
                        await using var stream = await res.Content.ReadAsStreamAsync(connection.Token);
                        if (_fps != 0)
                            await ControlAsync("quality", new { quality = Quality, fps = _fps }, connection.Token);
                        await ReadFramesAsync(stream, emit, sessionId, connection.Token);
                    }
                    finally
                    {
                        await connection.CancelAsync();
                        await ping;
                    }
                }
                catch (Exception ex) when (!ct.IsCancellationRequested && !_denyReconnect && DesktopProtocol.CanReconnect(ex)
                    && (!first || ex is not HttpRequestException { StatusCode: HttpStatusCode.Conflict }))
                {
                    // Only transient transport/service failures are reconnectable.
                }
                catch (OperationCanceledException) when (ct.IsCancellationRequested || _denyReconnect) { break; }
                catch (Exception ex)
                {
                    if (!ct.IsCancellationRequested) emit(new(DesktopProtocol.CanReconnect(ex) ? "unavailable" :
                        ex is HttpRequestException { StatusCode: HttpStatusCode.Forbidden or HttpStatusCode.Unauthorized } ? "denied" : "error"));
                    break;
                }
                finally
                {
                    SessionId = null;
                    _connectionToken = new CancellationToken(true);
                    emit(new("disconnected"));
                }
                first = false;
            }
        }
        finally
        {
            NetworkChange.NetworkAvailabilityChanged -= OnNetworkAvailabilityChanged;
            if (_denyReconnect) emit(new("denied"));
            emit(new("closed"));
        }
    }

    private void OnNetworkAvailabilityChanged(object? sender, NetworkAvailabilityEventArgs args)
    {
        if (!args.IsAvailable) return;
        try { _networkRestored.Release(); }
        catch (SemaphoreFullException) { }
        catch (ObjectDisposedException) { }
    }

    private async Task<bool> PingAndCheckStoppedAsync(string? previousSession, CancellationToken ct)
    {
        using var request = CancellationTokenSource.CreateLinkedTokenSource(ct);
        request.CancelAfter(TimeSpan.FromSeconds(4));
        await client.GetJsonAsync("/api/desktop/ping", request.Token);
        if (previousSession is null) return false;
        var sessions = await client.GetJsonAsync("/api/desktop/sessions", request.Token);
        return sessions.GetProperty("history").EnumerateArray().Any(item =>
            item.GetProperty("id").GetString() == previousSession &&
            item.GetProperty("reason").GetString() is "admin-stopped" or "local-stopped" or "revoked" or "untrusted");
    }

    private async Task KeepAliveAsync(Action<DesktopFrameEvent> emit, string sessionId, CancellationTokenSource connection)
    {
        var ct = connection.Token;
        using var timer = new PeriodicTimer(TimeSpan.FromSeconds(4));
        try
        {
            while (await timer.WaitForNextTickAsync(ct))
            {
                using var request = CancellationTokenSource.CreateLinkedTokenSource(ct);
                request.CancelAfter(TimeSpan.FromSeconds(4));
                var start = Stopwatch.GetTimestamp();
                await client.GetJsonAsync("/api/desktop/ping", request.Token);
                emit(new("ping", SessionId: sessionId, RttMs: (long)Stopwatch.GetElapsedTime(start).TotalMilliseconds));
                var sessions = await client.GetJsonAsync("/api/desktop/sessions", request.Token);
                foreach (var entry in sessions.GetProperty("active").EnumerateArray())
                {
                    if (entry.GetProperty("id").GetString() != sessionId) continue;
                    bool restricted = entry.TryGetProperty("ownerViewOnly", out var owner) && owner.GetBoolean();
                    bool viewOnly = entry.GetProperty("viewOnly").GetBoolean();
                    bool clipboard = Trusted && entry.GetProperty("clipboardEnabled").GetBoolean();
                    if (ViewOnly != viewOnly || OwnerViewOnly != restricted || ClipboardEnabled != clipboard)
                    {
                        ViewOnly = viewOnly;
                        OwnerViewOnly = restricted;
                        ClipboardEnabled = clipboard;
                        emit(new("policy", SessionId: sessionId, Trusted: Trusted, ClipboardEnabled: clipboard,
                            ViewOnly: viewOnly, OwnerViewOnly: restricted));
                    }
                    break;
                }
            }
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested) { }
        catch (Exception ex)
        {
            if (!DesktopProtocol.CanReconnect(ex)) _denyReconnect = true;
            await connection.CancelAsync();
        }
    }

    private async Task ReadFramesAsync(Stream stream, Action<DesktopFrameEvent> emit, string session, CancellationToken ct)
    {
        var length = new byte[4];
        var meta = new byte[16];
        int count = 0;
        long bytes = 0;
        var started = Stopwatch.GetTimestamp();
        double fps = 0;
        long bps = 0;

        while (!ct.IsCancellationRequested)
        {
            await stream.ReadExactlyAsync(length, ct);
            int header = BinaryPrimitives.ReadInt32BigEndian(length);
            switch (header)
            {
                case 0:
                    emit(new("locked", SessionId: session));
                    continue;
                case -1:
                    await stream.ReadExactlyAsync(meta, ct);
                    int x = BinaryPrimitives.ReadInt32BigEndian(meta);
                    int y = BinaryPrimitives.ReadInt32BigEndian(meta.AsSpan(4));
                    int width = BinaryPrimitives.ReadInt32BigEndian(meta.AsSpan(8));
                    int height = BinaryPrimitives.ReadInt32BigEndian(meta.AsSpan(12));
                    if (width is > 0 and <= 32768 && height is > 0 and <= 32768)
                    {
                        _lastWidth = width;
                        _lastHeight = height;
                        emit(new("meta", Width: width, Height: height, CursorX: x, CursorY: y, SessionId: session));
                    }
                    continue;
                case -2:
                    var ev = await DesktopProtocol.ReadControlEventAsync(stream, ct);
                    if (ev is not null)
                    {
                        if (ev.Type == "monitor-changed")
                        {
                            _lastWidth = ev.Width;
                            _lastHeight = ev.Height;
                        }
                        emit(new("control", SessionId: session, Control: ev));
                    }
                    continue;
            }
            if (header is < 0 or > 12 * 1024 * 1024) throw new InvalidDataException("Invalid desktop frame.");
            var frame = new byte[header];
            await stream.ReadExactlyAsync(frame, ct);
            count++;
            bytes += header + length.Length;
            var elapsed = Stopwatch.GetElapsedTime(started).TotalSeconds;
            if (elapsed >= 1)
            {
                fps = Math.Round(count / elapsed, 1);
                bps = (long)(bytes * 8 / elapsed);
                (count, bytes, started) = (0, 0, Stopwatch.GetTimestamp());
            }
            emit(new("frame", Base64Jpeg: Convert.ToBase64String(frame), Width: _lastWidth, Height: _lastHeight,
                SessionId: session, Fps: fps, BitsPerSecond: bps));
        }
    }

    private static string? Header(HttpResponseMessage response, string name) =>
        response.Headers.TryGetValues(name, out var values) ? values.FirstOrDefault() : null;

    public async Task SendInputAsync(object[] events, CancellationToken ct)
    {
        if (ViewOnly || SessionId is null || events.Length is 0 or > 64) return;
        await client.PostJsonAsync("/api/desktop/input", new { session = SessionId, events }, ct);
    }

    public async Task<JsonElement> ControlAsync(string op, object args, CancellationToken ct)
    {
        string session = SessionId ?? throw new InvalidOperationException("No active desktop session.");
        var fields = JsonSerializer.SerializeToElement(args).EnumerateObject()
            .ToDictionary(x => x.Name, x => (object)x.Value);
        fields.Add("session", session);
        fields.Add("op", op);
        var result = await client.PostJsonAsync("/api/desktop/control", fields, ct);
        if (SessionId != session) return result;
        switch (op)
        {
            case "clipboard":
                ClipboardEnabled = _clipboardRequested = result.GetProperty("clipboardEnabled").GetBoolean();
                break;
            case "viewOnly":
                ViewOnly = result.GetProperty("viewOnly").GetBoolean();
                break;
            case "monitor":
                Monitor = result.GetProperty("monitor").GetInt32();
                break;
            case "quality":
                Quality = result.GetProperty("quality").GetInt32();
                _fps = result.GetProperty("fps").GetInt32();
                break;
            case "restart":
                Interlocked.Exchange(ref _restartDeadline, Environment.TickCount64 + 180_000);
                break;
        }
        return result;
    }

    public async Task<DesktopClipboard> ReadClipboardAsync(uint since, CancellationToken ct)
    {
        if (!Trusted || !ClipboardEnabled || SessionId is null) throw new InvalidOperationException();
        using var res = await client.SendSignedAsync(HttpMethod.Get, $"/api/desktop/clipboard?since={since}",
            completion: HttpCompletionOption.ResponseHeadersRead, ct: ct);
        res.EnsureSuccessStatusCode();
        var bytes = await ReadClipboardBytesAsync(res.Content, DesktopClipboard.ResponseLimit, ct);
        return DesktopClipboard.Parse(bytes);
    }

    private static async Task<ReadOnlyMemory<byte>> ReadClipboardBytesAsync(HttpContent content, int limit, CancellationToken ct)
    {
        if (content.Headers.ContentLength > limit) throw DesktopProtocol.BadClipboard();
        await using var stream = await content.ReadAsStreamAsync(ct);
        using var buffer = new MemoryStream();
        var chunk = new byte[Math.Min(limit, 65536)];
        int read;
        while ((read = await stream.ReadAsync(chunk, ct)) != 0)
        {
            if (buffer.Length + read > limit) throw DesktopProtocol.BadClipboard();
            buffer.Write(chunk, 0, read);
        }
        return buffer.GetBuffer().AsMemory(0, (int)buffer.Length);
    }

    public async Task<uint> WriteClipboardAsync(DesktopClipboard item, CancellationToken ct)
    {
        if (!CanWriteClipboard) throw new InvalidOperationException();
        object payload = item switch
        {
            { Kind: "text", Text: string value } when DesktopClipboard.FitsText(value) => new { kind = "text", text = value },
            { Kind: "image", Png: byte[] png } when DesktopClipboard.FitsPng(png) =>
                new { kind = "image", mime = "image/png", imageBase64 = Convert.ToBase64String(png) },
            _ => throw DesktopProtocol.BadClipboard(),
        };
        using var content = new StringContent(JsonSerializer.Serialize(payload, PinnedTlsClient.RequestJsonOptions),
            Encoding.UTF8, "application/json");
        using var res = await client.SendSignedAsync(HttpMethod.Post, "/api/desktop/clipboard", content,
            completion: HttpCompletionOption.ResponseHeadersRead, ct: ct);
        res.EnsureSuccessStatusCode();
        var response = await ReadClipboardBytesAsync(res.Content, 1024, ct);
        using var doc = JsonDocument.Parse(response, new JsonDocumentOptions { MaxDepth = 4 });
        return doc.RootElement.GetProperty("seq").GetUInt32();
    }

    public async Task StopAsync()
    {
        await _stop.CancelAsync();
        if (_loop is not null) await _loop;
    }

    public void Dispose()
    {
        _stop.Cancel();
        if (_loop is null) Release();
        else _ = _loop.ContinueWith(_ => Release(), TaskScheduler.Default);
    }

    private void Release()
    {
        _stop.Dispose();
        _networkRestored.Dispose();
    }
}
