using System.Collections.Concurrent;
using System.Diagnostics;
using System.IO;
using System.Net.Http;
using System.Text.Json;
using PrivateServer.Core;

namespace PrivateServer.App;

/// <summary>
/// Strict JSON RPC bridge between WebView2 UI and the native Windows C# host.
/// Handles Server-role admin pipe commands, Client-role pinned TLS requests,
/// remote desktop streaming, dual-pane file transfers, and native OS actions.
/// </summary>
public sealed partial class HostBridge : IDisposable
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        PropertyNameCaseInsensitive = true,
    };

    private readonly AppLaunchOptions _options;
    private readonly AdminPipeClient _admin;
    private readonly ClientStore _store;
    private readonly DeviceIdentity _identity;
    private readonly Action<string, object?> _emitToUi;
    private readonly Action<bool, string, string, bool, bool> _updateStopBar;
    private readonly Action _bringToFront;

    private readonly ConcurrentDictionary<string, PinnedTlsClient> _clients = new();
    private readonly ConcurrentDictionary<string, CancellationTokenSource> _transferCancels = new();

    public DeviceIdentity Identity => _identity;

    public HostBridge(
        AppLaunchOptions options,
        AdminPipeClient admin,
        ClientStore store,
        DeviceIdentity identity,
        Action<string, object?> emitToUi,
        Action<bool, string, string, bool, bool> updateStopBar,
        Action bringToFront)
    {
        _options = options;
        _admin = admin;
        _store = store;
        _identity = identity;
        _emitToUi = emitToUi;
        _updateStopBar = updateStopBar;
        _bringToFront = bringToFront;
        _viewerClipboard = new(System.Windows.Application.Current.Dispatcher,
            code => _emitToUi("viewer-notice", new { code }));
    }

    public async Task<object?> HandleAsync(string action, JsonElement payload, CancellationToken ct)
    {
        return action switch
        {
            // ---- App bootstrap & preferences ----
            "app.init" => HandleAppInit(),
            "app.savePreferences" => HandleSavePreferences(payload),
            "app.copyText" => HandleCopyText(payload),
            "app.openPath" => HandleOpenPath(payload),
            "app.openSupport" => HandleOpenSupport(),
            "app.pickFiles" => HandlePickFiles(),
            "app.pickFolder" => HandlePickFolder(),
            "app.startupStatus" => StartupManager.QueryStatus(),
            "app.setAutoStart" => HandleSetAutoStart(payload),

            // ---- Server Role (over local Named Pipe admin channel) ----
            "server.status" => await AdminRawJsonAsync("GET", "/admin/status", null, ct),
            "server.tailnetPending" => await AdminRawJsonAsync("GET", "/admin/tailnet/pending", null, ct),
            "server.tailnetSign" => await AdminRawJsonAsync("POST", "/admin/tailnet/sign", payload.GetRawText(), ct),
            "server.laptopName" => await AdminRawJsonAsync("POST", "/admin/laptop-name",
                JsonSerializer.Serialize(new { name = GetString(payload, "name") }), ct),
            "server.devices" => await AdminRawJsonAsync("GET", "/admin/devices", null, ct),
            "server.pairStatus" => await AdminRawJsonAsync("GET", "/admin/pair/status", null, ct),
            "server.pairCreate" => await AdminRawJsonAsync("POST", "/admin/pair/create", payload.GetRawText(), ct),
            "server.pairCancel" => await AdminRawJsonAsync("POST", "/admin/pair/cancel", "{}", ct),
            "server.deviceTrust" => await AdminRawJsonAsync(
                "POST",
                $"/admin/devices/{Uri.EscapeDataString(GetString(payload, "id"))}/trust",
                JsonSerializer.Serialize(new { trusted = GetBool(payload, "trusted") }),
                ct),
            "server.deviceRevoke" => await AdminRawJsonAsync(
                "POST",
                $"/admin/devices/{Uri.EscapeDataString(GetString(payload, "id"))}/revoke",
                "{}",
                ct),
            "server.sessions" => await HandleServerSessionsAsync(ct),
            "server.sessionEnd" => await AdminRawJsonAsync(
                "POST",
                $"/admin/sessions/{Uri.EscapeDataString(GetString(payload, "id"))}/end",
                "{}",
                ct),
            "server.sessionViewOnly" => await AdminRawJsonAsync(
                "POST",
                $"/admin/sessions/{Uri.EscapeDataString(GetString(payload, "id"))}/view-only",
                JsonSerializer.Serialize(new { viewOnly = GetBool(payload, "viewOnly") }),
                ct),
            "server.approvalDecide" => await AdminRawJsonAsync(
                "POST",
                $"/admin/approvals/{Uri.EscapeDataString(GetString(payload, "id"))}/decide",
                JsonSerializer.Serialize(new
                {
                    decision = GetString(payload, "decision"),
                    trust = GetBool(payload, "trust"),
                }),
                ct),
            "server.storage" => await AdminRawJsonAsync("GET", "/admin/storage", null, ct),
            "server.setRootWritable" => await AdminRawJsonAsync(
                "POST",
                "/admin/storage/root-writable",
                JsonSerializer.Serialize(new { id = GetString(payload, "id"), writable = GetBool(payload, "writable") }),
                ct),
            "server.transfers" => await AdminRawJsonAsync("GET", "/admin/transfers", null, ct),
            "server.trash" => await AdminRawJsonAsync("GET", "/admin/trash", null, ct),
            "server.trashRestore" => await AdminRawJsonAsync("POST", "/admin/trash/restore", payload.GetRawText(), ct),
            "server.trashDelete" => await AdminRawJsonAsync("POST", "/admin/trash/delete", payload.GetRawText(), ct),
            "server.logs" => await HandleServerLogsAsync(payload, ct),
            "server.authPolicy" => await AdminRawJsonAsync("POST", "/admin/auth/policy", payload.GetRawText(), ct),

            // ---- Client Role: Address Book & Pairing ----
            "client.listServers" => _store.Load().Servers,
            "client.saveServer" => HandleSaveServer(payload),
            "client.deleteServer" => HandleDeleteServer(payload),
            "client.pair" => await HandleClientPairAsync(payload, ct),
            "client.probe" => await HandleClientProbeAsync(payload, ct),

            // ---- Client Role: Remote Desktop ----
            "client.screens" => await HandleClientScreensAsync(payload, ct),
            "client.streamStart" => HandleClientStreamStart(payload),
            "client.streamStop" => await HandleClientStreamStopAsync(payload),
            "client.input" => await HandleClientInputAsync(payload, ct),
            "client.desktopControl" => await HandleDesktopControlAsync(payload),
            "client.desktopAudio" => HandleDesktopAudio(payload),
            "client.desktopScreenshot" => await SaveDesktopScreenshotAsync(payload),
            "client.desktopHistory" => await GetDesktopHistoryAsync(payload, ct),
            "client.viewerFocus" => HandleViewerFocus(payload),
            "client.viewerPaste" => await HandleViewerPasteAsync(payload),
            "client.viewerCopyFile" => await CopyRemoteFileAsync(payload),
            "client.viewerQueue" => await QueueViewerFilesAsync(payload, HandlePickFilesList()),
            "client.viewerReceive" => QueueViewerDownload(payload),
            "client.viewerResume" => await ResumeViewerTransferAsync(payload),
            "client.launchRdp" => throw new System.Security.SecurityException("RDP certificate pinning is unavailable in the native launcher."),

            // ---- Client Role: Dual-Pane Files, Preview & Transfers ----
            "client.localRoots" => FileTransferClient.ListLocalRoots(),
            "client.localList" => FileTransferClient.ListLocalDirectory(GetString(payload, "path")),
            "client.remoteInfo" => await HandleClientRemoteInfoAsync(payload, ct),
            "client.remoteList" => await HandleClientRemoteListAsync(payload, ct),
            "client.remoteText" => await HandleClientRemoteTextAsync(payload, ct),
            "client.remoteMutate" => await HandleClientRemoteMutateAsync(payload, ct),
            "client.upload" => await HandleClientUploadAsync(payload, ct),
            "client.download" => await HandleClientDownloadAsync(payload, ct),
            "client.cancelTransfer" => HandleCancelTransfer(payload),

            _ => throw new InvalidOperationException($"Unknown bridge action: {action}"),
        };
    }

    public PinnedTlsClient GetOrCreateClient(string serverId)
    {
        var saved = _store.Load().Servers.FirstOrDefault(s => s.Id == serverId)
            ?? throw new KeyNotFoundException("السيرفر غير موجود في دفتر الأجهزة.");

        return _clients.AddOrUpdate(
            serverId,
            _ => new PinnedTlsClient(
                _identity,
                saved.Host,
                saved.Port,
                saved.DeviceId,
                saved.ServerFingerprint,
                requireTailnetHost: !_options.AllowLoopbackClientForTest,
                pinnedCertificateKey: saved.CertificateKey),
            (_, existing) =>
            {
                if (!string.Equals(existing.ExpectedHost, saved.Host, StringComparison.OrdinalIgnoreCase)
                    || existing.BaseUri.Port != saved.Port
                    || !string.Equals(existing.PinnedCertificateKey, saved.CertificateKey, StringComparison.Ordinal))
                {
                    existing.Dispose();
                    return new PinnedTlsClient(
                        _identity,
                        saved.Host,
                        saved.Port,
                        saved.DeviceId,
                        saved.ServerFingerprint,
                        requireTailnetHost: !_options.AllowLoopbackClientForTest,
                        pinnedCertificateKey: saved.CertificateKey);
                }
                existing.DeviceId = saved.DeviceId;
                existing.PinnedServerFingerprint = saved.ServerFingerprint;
                return existing;
            });
    }

    public async Task HandleAdminSseEventAsync(AdminSseEvent ev)
    {
        JsonElement? parsed = null;
        try
        {
            using var doc = JsonDocument.Parse(ev.DataJson);
            parsed = doc.RootElement.Clone();
        }
        catch { }

        if (ev.Type is "session-started" or "session-updated" && parsed is JsonElement sess)
        {
            _updateStopBar(
                true,
                sess.TryGetProperty("id", out var idEl) ? idEl.GetString() ?? "" : "",
                sess.TryGetProperty("deviceName", out var dnEl) ? dnEl.GetString() ?? "جهاز" : "جهاز",
                sess.TryGetProperty("viewOnly", out var voEl) && voEl.GetBoolean(),
                sess.TryGetProperty("trusted", out var trEl) && trEl.GetBoolean());
        }
        else if (ev.Type == "session-ended")
        {
            _updateStopBar(false, "", "", false, false);
        }
        else if (ev.Type == "approval-requested")
        {
            _bringToFront();
        }

        _emitToUi("admin-event", new { type = ev.Type, data = parsed });
        await Task.CompletedTask;
    }

    private object HandleAppInit()
    {
        var data = _store.Load();
        var prefs = data.Preferences;
        return new
        {
            version = typeof(HostBridge).Assembly.GetName().Version?.ToString(3) ?? "",
            machineName = Environment.MachineName,
            deviceFingerprint = _identity.FingerprintHex,
            shortDeviceFingerprint = _identity.ShortFingerprint,
            keyExportable = _identity.IsExportable,
            role = _options.InitialRole ?? prefs.Role,
            theme = _options.InitialTheme ?? prefs.Theme,
            language = _options.InitialLang ?? prefs.Language,
            initialTab = _options.InitialTab ?? "",
            defaultQuality = prefs.DefaultQuality,
            startup = StartupManager.QueryStatus(),
            servers = data.Servers,
        };
    }

    /// <summary>Dark, light and the ten named themes (same set as Rafeeq Al-Darb's text Qur'an).</summary>
    private static readonly HashSet<string> Themes = new(StringComparer.Ordinal)
    {
        "dark", "light", "classic", "night", "sepia", "madinah", "charcoal",
        "azure", "emerald", "parchment", "rose", "contrast",
    };

    private object HandleSavePreferences(JsonElement payload)
    {
        var data = _store.Load();
        if (payload.TryGetProperty("role", out var r) && r.GetString() is string rs && (rs == "server" || rs == "client"))
            data.Preferences.Role = rs;
        if (payload.TryGetProperty("theme", out var t) && t.GetString() is string ts && Themes.Contains(ts))
            data.Preferences.Theme = ts;
        if (payload.TryGetProperty("language", out var l) && l.GetString() is string ls && (ls == "ar" || ls == "en"))
            data.Preferences.Language = ls;
        if (payload.TryGetProperty("defaultQuality", out var q) && q.TryGetInt32(out var qi) && qi >= 0 && qi <= 2)
            data.Preferences.DefaultQuality = qi;
        _store.Save(data);
        return data.Preferences;
    }

    private static object HandleCopyText(JsonElement payload)
    {
        var text = GetString(payload, "text");
        System.Windows.Application.Current.Dispatcher.Invoke(() =>
        {
            System.Windows.Clipboard.SetText(text);
        });
        return new { ok = true };
    }

    private const string SupportUrl = "https://paypal.me/Tito320";

    private static object HandleOpenSupport()
    {
        using var browser = Process.Start(new ProcessStartInfo(SupportUrl) { UseShellExecute = true });
        return new { ok = true };
    }

    private static object HandleOpenPath(JsonElement payload)
    {
        var target = GetString(payload, "path");
        if (string.IsNullOrWhiteSpace(target) || (!Directory.Exists(target) && !File.Exists(target)))
            throw new FileNotFoundException("المسار غير موجود.");
        Process.Start(new ProcessStartInfo("explorer.exe", $"\"{target}\"") { UseShellExecute = true });
        return new { ok = true };
    }

    private static object HandlePickFiles() => new { files = HandlePickFilesList() };

    private static string[] HandlePickFilesList()
    {
        string[] files = [];
        System.Windows.Application.Current.Dispatcher.Invoke(() =>
        {
            using var dlg = new System.Windows.Forms.OpenFileDialog { Multiselect = true, Title = "اختار ملفات للرفع" };
            if (dlg.ShowDialog() == System.Windows.Forms.DialogResult.OK)
                files = dlg.FileNames;
        });
        return files;
    }

    private static object HandlePickFolder() => new { path = PickFolderPath() };

    private static string? PickFolderPath()
    {
        string? folder = null;
        System.Windows.Application.Current.Dispatcher.Invoke(() =>
        {
            using var dlg = new System.Windows.Forms.FolderBrowserDialog { Description = "اختار مجلد محلي" };
            if (dlg.ShowDialog() == System.Windows.Forms.DialogResult.OK)
                folder = dlg.SelectedPath;
        });
        return folder;
    }

    private static object HandleSetAutoStart(JsonElement payload)
    {
        bool enable = GetBool(payload, "enable");
        var exePath = Environment.ProcessPath ?? Path.Combine(AppContext.BaseDirectory, "PrivateRemoteControl.exe");
        return StartupManager.SetAppAutoStart(enable, exePath);
    }

    private async Task<JsonElement> AdminRawJsonAsync(string method, string path, string? jsonBody, CancellationToken ct)
    {
        var raw = await _admin.RequestJsonRawAsync(method, path, jsonBody, ct);
        using var doc = JsonDocument.Parse(raw);
        return doc.RootElement.Clone();
    }

    private async Task<JsonElement> HandleServerSessionsAsync(CancellationToken ct)
    {
        var result = await AdminRawJsonAsync("GET", "/admin/sessions", null, ct);
        if (result.TryGetProperty("sessions", out var arr) && arr.GetArrayLength() > 0)
        {
            var s = arr[0];
            _updateStopBar(
                true,
                s.TryGetProperty("id", out var idEl) ? idEl.GetString() ?? "" : "",
                s.TryGetProperty("deviceName", out var dnEl) ? dnEl.GetString() ?? "جهاز" : "جهاز",
                s.TryGetProperty("viewOnly", out var voEl) && voEl.GetBoolean(),
                s.TryGetProperty("trusted", out var trEl) && trEl.GetBoolean());
        }
        else
        {
            _updateStopBar(false, "", "", false, false);
        }
        return result;
    }

    private async Task<JsonElement> HandleServerLogsAsync(JsonElement payload, CancellationToken ct)
    {
        var category = GetString(payload, "category");
        var severity = GetString(payload, "severity");
        var limit = payload.TryGetProperty("limit", out var l) && l.TryGetInt32(out var li) ? li : 200;
        var q = $"/admin/logs?category={Uri.EscapeDataString(category)}&severity={Uri.EscapeDataString(severity)}&limit={limit}";
        return await AdminRawJsonAsync("GET", q, null, ct);
    }

    private object HandleSaveServer(JsonElement payload)
    {
        var rawAddress = GetString(payload, "address");
        var defaultPort = payload.TryGetProperty("port", out var pEl) && pEl.TryGetInt32(out var pVal) && pVal > 0 ? pVal : 10000;
        var (host, port) = PinnedTlsClient.ParseServerAddress(rawAddress, defaultPort, requireTailnetHost: !_options.AllowLoopbackClientForTest);

        var data = _store.Load();
        var id = GetString(payload, "id");
        var existing = string.IsNullOrEmpty(id)
            ? data.Servers.FirstOrDefault(s => s.Host.Equals(host, StringComparison.OrdinalIgnoreCase) && s.Port == port)
            : data.Servers.FirstOrDefault(s => s.Id == id);

        if (existing is null)
        {
            existing = new SavedServerEntry
            {
                Id = Guid.NewGuid().ToString("D"),
                Host = host,
                Port = port,
                Name = string.IsNullOrWhiteSpace(GetString(payload, "name")) ? host.Split('.')[0] : GetString(payload, "name"),
                Favorite = GetBool(payload, "favorite"),
            };
            data.Servers.Add(existing);
        }
        else
        {
            existing.Host = host;
            existing.Port = port;
            var name = GetString(payload, "name");
            if (!string.IsNullOrWhiteSpace(name)) existing.Name = name;
            if (payload.TryGetProperty("favorite", out var fav)) existing.Favorite = fav.GetBoolean();
            if (payload.TryGetProperty("inputMode", out var im) && im.GetString() is string ims) existing.InputMode = ims;
        }
        _store.Save(data);
        return existing;
    }

    private object HandleDeleteServer(JsonElement payload)
    {
        var id = GetString(payload, "id");
        var data = _store.Load();
        data.Servers.RemoveAll(s => s.Id == id);
        _store.Save(data);
        if (_clients.TryRemove(id, out var c)) c.Dispose();
        return new { ok = true };
    }

    private async Task<object> HandleClientPairAsync(JsonElement payload, CancellationToken ct)
    {
        var serverId = GetString(payload, "serverId");
        var code = GetString(payload, "code");
        var deviceName = GetString(payload, "deviceName");
        if (string.IsNullOrWhiteSpace(deviceName)) deviceName = Environment.MachineName;

        var data = _store.Load();
        var entry = data.Servers.FirstOrDefault(s => s.Id == serverId)
            ?? throw new KeyNotFoundException("السيرفر غير موجود.");

        using var tempClient = new PinnedTlsClient(
            _identity,
            entry.Host,
            entry.Port,
            requireTailnetHost: !_options.AllowLoopbackClientForTest);

        var paired = await tempClient.PairAsync(code, deviceName, ct);
        entry.DeviceId = paired.DeviceId;
        entry.Trusted = paired.Trusted;
        entry.ServerFingerprint = paired.ServerFingerprint;
        entry.CertificateKey = paired.CertificateKey;
        entry.ShortServerFingerprint = paired.ShortServerFingerprint;
        entry.ServerPublicKeyPem = paired.ServerPublicKeyPem;
        entry.PairedAt = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        _store.Save(data);

        if (_clients.TryRemove(serverId, out var old)) old.Dispose();
        return new
        {
            server = entry,
            compareFingerprint = paired.CompareFingerprint,
            shortServerFingerprint = paired.ShortServerFingerprint,
            shortDeviceFingerprint = _identity.ShortFingerprint,
            trusted = paired.Trusted,
        };
    }

    private async Task<object> HandleClientProbeAsync(JsonElement payload, CancellationToken ct)
    {
        var serverId = GetString(payload, "serverId");
        var sw = Stopwatch.StartNew();
        try
        {
            var client = GetOrCreateClient(serverId);
            if (string.IsNullOrEmpty(client.DeviceId))
            {
                var ch = await client.RequestChallengeAsync(ct);
                sw.Stop();
                return new { online = true, paired = false, rttMs = sw.ElapsedMilliseconds, shortServerFingerprint = ch.ShortServerFingerprint };
            }

            var info = await client.GetJsonAsync("/api/info", ct);
            sw.Stop();
            var data = _store.Load();
            var entry = data.Servers.FirstOrDefault(s => s.Id == serverId);
            if (entry is not null)
            {
                if (info.TryGetProperty("deviceTrusted", out var dt)) entry.Trusted = dt.GetBoolean();
                if (info.TryGetProperty("device", out var devName) && !string.IsNullOrWhiteSpace(devName.GetString()))
                    entry.Name = devName.GetString()!;
                entry.LastConnectedAt = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
                _store.Save(data);
            }
            return new { online = true, paired = true, rttMs = sw.ElapsedMilliseconds, info };
        }
        catch (Exception ex)
        {
            sw.Stop();
            return new { online = false, error = ex.Message, rttMs = sw.ElapsedMilliseconds };
        }
    }

    private async Task<object> HandleClientScreensAsync(JsonElement payload, CancellationToken ct)
    {
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        return await client.GetJsonAsync("/api/desktop/screens", ct);
    }

    private async Task<object> HandleClientRemoteInfoAsync(JsonElement payload, CancellationToken ct)
    {
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        return await client.GetJsonAsync("/api/info", ct);
    }

    private async Task<object> HandleClientRemoteListAsync(JsonElement payload, CancellationToken ct)
    {
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        var root = GetString(payload, "root");
        var path = GetString(payload, "path");
        var kind = GetString(payload, "kind");
        var q = GetString(payload, "q");
        int cursor = Math.Max(0, GetInt(payload, "cursor", 0));
        var url = $"/api/list?paged=1&limit=300&root={Uri.EscapeDataString(root)}&path={Uri.EscapeDataString(path)}&kind={Uri.EscapeDataString(kind)}&q={Uri.EscapeDataString(q)}&cursor={cursor}";
        return await client.GetJsonAsync(url, ct);
    }

    private async Task<object> HandleClientRemoteTextAsync(JsonElement payload, CancellationToken ct)
    {
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        var root = GetString(payload, "root");
        var path = GetString(payload, "path");
        return await client.GetJsonAsync($"/api/text?root={Uri.EscapeDataString(root)}&path={Uri.EscapeDataString(path)}", ct);
    }

    private async Task<object> HandleClientRemoteMutateAsync(JsonElement payload, CancellationToken ct)
    {
        var client = GetOrCreateClient(GetString(payload, "serverId"));
        var op = GetString(payload, "op");
        if (op is not ("mkdir" or "rename" or "move" or "trash" or "restore" or "text"))
            throw new ArgumentException("عملية غير مدعومة.");
        var body = payload.GetProperty("body");
        var bodyObj = JsonSerializer.Deserialize<object>(body.GetRawText()) ?? new { };
        return await client.PostJsonAsync($"/api/{op}", bodyObj, ct);
    }

    private async Task<object> HandleClientUploadAsync(JsonElement payload, CancellationToken ct)
    {
        var serverId = GetString(payload, "serverId");
        var localPath = GetString(payload, "localPath");
        var remoteRoot = GetString(payload, "remoteRoot");
        var remoteFolder = GetString(payload, "remoteFolder");
        var client = GetOrCreateClient(serverId);

        var jobCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        string? trackedId = null;
        try
        {
            return await FileTransferClient.UploadFileAsync(client, localPath, remoteRoot, remoteFolder, prog =>
            {
                if (trackedId is null)
                {
                    trackedId = prog.Id;
                    _transferCancels[trackedId] = jobCts;
                }
                _emitToUi("client-transfer", prog);
            }, jobCts.Token);
        }
        finally
        {
            if (trackedId is not null) _transferCancels.TryRemove(trackedId, out _);
            jobCts.Dispose();
        }
    }

    private async Task<object> HandleClientDownloadAsync(JsonElement payload, CancellationToken ct)
    {
        var serverId = GetString(payload, "serverId");
        var remoteRoot = GetString(payload, "remoteRoot");
        var remotePath = GetString(payload, "remotePath");
        var fileName = GetString(payload, "fileName");
        var localFolder = GetString(payload, "localFolder");
        var client = GetOrCreateClient(serverId);

        var jobCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        string? trackedId = null;
        try
        {
            return await FileTransferClient.DownloadFileAsync(client, remoteRoot, remotePath, localFolder, fileName, prog =>
            {
                if (trackedId is null)
                {
                    trackedId = prog.Id;
                    _transferCancels[trackedId] = jobCts;
                }
                _emitToUi("client-transfer", prog);
            }, jobCts.Token);
        }
        finally
        {
            if (trackedId is not null) _transferCancels.TryRemove(trackedId, out _);
            jobCts.Dispose();
        }
    }

    private object HandleCancelTransfer(JsonElement payload)
    {
        var id = GetString(payload, "id");
        if (_transferCancels.TryGetValue(id, out var cts))
            cts.Cancel();
        return new { ok = true };
    }

    private static string GetString(JsonElement el, string prop)
        => el.ValueKind == JsonValueKind.Object && el.TryGetProperty(prop, out var v) && v.ValueKind == JsonValueKind.String
            ? v.GetString() ?? ""
            : "";

    private static bool GetBool(JsonElement el, string prop)
        => el.ValueKind == JsonValueKind.Object && el.TryGetProperty(prop, out var v) && v.ValueKind == JsonValueKind.True;

    public void Dispose()
    {
        StopAudio();
        _viewerClipboard.SetSession(null);
        _viewer?.Dispose();
        _viewer = null;
        foreach (var c in _clients.Values) c.Dispose();
        _clients.Clear();
        foreach (var cts in _transferCancels.Values) cts.Cancel();
        _transferCancels.Clear();
    }
}
