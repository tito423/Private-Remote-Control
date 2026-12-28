using System.IO;
using System.IO.Pipes;
using System.Net.Http;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Text;
using System.Text.Json;

namespace PrivateServer.Core;

public sealed record AdminChannelMeta(string PipePath, string Secret, int Pid, int Port, long StartedAt);

public sealed record AdminSseEvent(string Type, string DataJson);

/// <summary>
/// Connects strictly to the local Node server's Windows Named Pipe admin channel
/// using the per-launch X-Admin-Secret stored with owner-only NTFS ACL.
/// Opens zero network ports.
/// </summary>
public sealed class AdminPipeClient : IDisposable
{
    private readonly string? _explicitChannelFile;
    private readonly string _projectDir;
    private readonly string _serviceChannel;
    private readonly bool _discoverInstalledService;
    private AdminChannelMeta? _meta;
    private HttpClient? _http;
    private SocketsHttpHandler? _handler;
    private readonly SemaphoreSlim _connLock = new(1, 1);
    private bool _disposed;

    public string? ActiveChannelFile { get; private set; }
    public bool IsConnected => _meta is not null;

    public AdminPipeClient(string projectDir, string? explicitChannelFile = null, bool discoverInstalledService = false)
    {
        _projectDir = projectDir;
        _explicitChannelFile = explicitChannelFile;
        _discoverInstalledService = discoverInstalledService;
        _serviceChannel = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData),
            "PrivateRemoteControl", "ServerHost", "channel", "admin-channel.json");
    }

    public string? LocateChannelFile()
    {
        if (!string.IsNullOrWhiteSpace(_explicitChannelFile) && File.Exists(_explicitChannelFile))
            return _explicitChannelFile;
        if (_discoverInstalledService && File.Exists(_serviceChannel)) return _serviceChannel;

        var candidates = new[]
        {
            Path.Combine(_projectDir, "runtime", "uploads", "admin-channel.json"),
            Path.Combine(_projectDir, "runtime", "admin-channel.json"),
        };

        foreach (var path in candidates)
        {
            if (File.Exists(path)) return path;
        }
        return null;
    }

    private async Task<(HttpClient Client, AdminChannelMeta Meta)> EnsureClientAsync(CancellationToken ct)
    {
        await _connLock.WaitAsync(ct);
        try
        {
            var file = LocateChannelFile()
                ?? throw new FileNotFoundException("قناة الإدارة المحلية غير متاحة. تأكد إن السيرفر المحلي شغّال.");

            var raw = await File.ReadAllTextAsync(file, ct);
            var parsed = JsonSerializer.Deserialize<AdminChannelMeta>(raw, new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true,
            }) ?? throw new InvalidDataException("ملف قناة الإدارة غير صالح.");

            if (_meta is not null
                && _http is not null
                && _meta.PipePath == parsed.PipePath
                && _meta.Secret == parsed.Secret)
            {
                return (_http, _meta);
            }

            ResetConnectionUnsafe();
            ActiveChannelFile = file;
            _meta = parsed;

            var pipeName = ExtractPipeName(parsed.PipePath);
            bool serviceChannel = string.Equals(file, _serviceChannel, StringComparison.OrdinalIgnoreCase);
            _handler = new SocketsHttpHandler
            {
                PooledConnectionLifetime = TimeSpan.FromMinutes(10),
                ConnectCallback = async (_, token) =>
                {
                    var pipe = serviceChannel
                        ? new NamedPipeClientStream(".", pipeName, PipeAccessRights.ReadWrite | PipeAccessRights.Synchronize,
                            PipeOptions.Asynchronous, TokenImpersonationLevel.Anonymous, HandleInheritability.None)
                        : new NamedPipeClientStream(".", pipeName, PipeDirection.InOut,
                            PipeOptions.Asynchronous | PipeOptions.CurrentUserOnly, TokenImpersonationLevel.None);
                    try
                    {
                        await pipe.ConnectAsync(3000, token);
                        if (serviceChannel && (pipe.GetAccessControl().GetOwner(typeof(SecurityIdentifier)) is not SecurityIdentifier owner ||
                            !owner.IsWellKnown(WellKnownSidType.LocalSystemSid)))
                            throw new UnauthorizedAccessException("The server service pipe must be owned by LocalSystem.");
                        return pipe;
                    }
                    catch { pipe.Dispose(); throw; }
                },
            };
            _http = new HttpClient(_handler, disposeHandler: false)
            {
                BaseAddress = new Uri("http://admin.local"),
                Timeout = Timeout.InfiniteTimeSpan,
            };
            return (_http, _meta);
        }
        finally
        {
            _connLock.Release();
        }
    }

    private static string ExtractPipeName(string fullPipePath)
    {
        const string prefix = @"\\.\pipe\";
        if (fullPipePath.StartsWith(prefix, StringComparison.OrdinalIgnoreCase))
            return fullPipePath[prefix.Length..];
        return fullPipePath;
    }

    private void ResetConnectionUnsafe()
    {
        _http?.Dispose();
        _handler?.Dispose();
        _http = null;
        _handler = null;
        _meta = null;
    }

    public void Reset()
    {
        if (_disposed) return;
        _connLock.Wait();
        try { ResetConnectionUnsafe(); } finally { _connLock.Release(); }
    }

    public async Task<string> RequestJsonRawAsync(string method, string path, string? jsonBody = null, CancellationToken ct = default)
    {
        var (client, meta) = await EnsureClientAsync(ct);
        using var cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        cts.CancelAfter(TimeSpan.FromSeconds(10));

        using var req = new HttpRequestMessage(new HttpMethod(method), path);
        req.Headers.Add("X-Admin-Secret", meta.Secret);
        if (jsonBody is not null)
            req.Content = new StringContent(jsonBody, Encoding.UTF8, "application/json");

        try
        {
            using var res = await client.SendAsync(req, cts.Token);
            var text = await res.Content.ReadAsStringAsync(cts.Token);
            if (!res.IsSuccessStatusCode)
            {
                string errMsg = $"HTTP {(int)res.StatusCode}";
                try
                {
                    using var doc = JsonDocument.Parse(text);
                    if (doc.RootElement.TryGetProperty("error", out var e)) errMsg = e.GetString() ?? errMsg;
                }
                catch { }
                throw new HttpRequestException(errMsg, null, res.StatusCode);
            }
            return text;
        }
        catch (HttpRequestException)
        {
            throw;
        }
        catch
        {
            Reset();
            throw;
        }
    }

    /// <summary>
    /// Maintains a persistent Server-Sent Events subscription to /admin/events over the named pipe.
    /// Automatically reconnects if the server restarts.
    /// </summary>
    public async Task ListenEventsAsync(Func<AdminSseEvent, Task> onEvent, Action<bool>? onConnectionChanged, CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try
            {
                var (client, meta) = await EnsureClientAsync(ct);
                using var req = new HttpRequestMessage(HttpMethod.Get, "/admin/events");
                req.Headers.Add("X-Admin-Secret", meta.Secret);
                using var res = await client.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct);
                res.EnsureSuccessStatusCode();
                onConnectionChanged?.Invoke(true);

                using var stream = await res.Content.ReadAsStreamAsync(ct);
                using var reader = new StreamReader(stream, Encoding.UTF8);

                string eventType = "message";
                var dataBuilder = new StringBuilder();

                while (!ct.IsCancellationRequested)
                {
                    var line = await reader.ReadLineAsync(ct);
                    if (line is null) break;
                    if (line.Length == 0)
                    {
                        if (dataBuilder.Length > 0)
                        {
                            await onEvent(new AdminSseEvent(eventType, dataBuilder.ToString().TrimEnd('\n')));
                            dataBuilder.Clear();
                            eventType = "message";
                        }
                        continue;
                    }
                    if (line.StartsWith(':')) continue;
                    if (line.StartsWith("event:", StringComparison.Ordinal))
                        eventType = line[6..].Trim();
                    else if (line.StartsWith("data:", StringComparison.Ordinal))
                        dataBuilder.Append(line[5..].Trim()).Append('\n');
                }
            }
            catch (OperationCanceledException)
            {
                break;
            }
            catch
            {
                onConnectionChanged?.Invoke(false);
                Reset();
                try { await Task.Delay(2000, ct); } catch { break; }
            }
        }
    }

    public void Dispose()
    {
        if (_disposed) return;
        _disposed = true;
        ResetConnectionUnsafe();
        _connLock.Dispose();
    }
}
