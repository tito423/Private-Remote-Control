using System.ComponentModel;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Runtime.InteropServices;
using System.Text.Json;
using System.Web;
using System.Windows;
using System.Windows.Interop;
using Microsoft.Web.WebView2.Core;
using PrivateServer.Core;

namespace PrivateServer.App;

public partial class MainWindow : Window
{
    private const string VirtualHost = "app.privateserver.local";
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
    };

    private readonly AppLaunchOptions _options;
    private readonly AdminPipeClient _admin;
    private readonly ClientStore _store;
    private readonly DeviceIdentity _identity;
    private readonly HostBridge _bridge;
    private readonly CancellationTokenSource _lifetimeCts = new();
    private readonly System.Windows.Forms.NotifyIcon _trayIcon;
    private StopBarWindow? _stopBar;
    private ViewerWindowInput? _viewerInput;
    private bool _exiting;
    private bool _cleanedUp;
    private string _currentLang = "ar";

    public MainWindow(AppLaunchOptions options, ClientStore store, DeviceIdentity identity)
    {
        InitializeComponent();
        FitToWorkArea();
        _options = options;
        var installedApp = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Private Remote Control");
        bool installed = string.Equals(Path.TrimEndingDirectorySeparator(AppContext.BaseDirectory),
            Path.Combine(installedApp, "windows"), StringComparison.OrdinalIgnoreCase);
        _admin = new AdminPipeClient(options.ProjectDir, options.AdminChannelOverride, installed);
        _store = store;
        _identity = identity;
        _currentLang = options.InitialLang ?? _store.Load().Preferences.Language;

        _bridge = new HostBridge(
            options,
            _admin,
            _store,
            _identity,
            EmitToUi,
            UpdateStopBarFromAnyThread,
            BringToFrontFromAnyThread);

        _trayIcon = CreateTrayIcon();
        Loaded += MainWindow_Loaded;
    }

    private static Icon LoadTrayIcon()
    {
        using var stream = System.Windows.Application.GetResourceStream(new Uri("pack://application:,,,/app.ico")).Stream;
        return new Icon(stream, System.Windows.Forms.SystemInformation.SmallIconSize);
    }

    private System.Windows.Forms.NotifyIcon CreateTrayIcon()
    {
        var icon = new System.Windows.Forms.NotifyIcon
        {
            Text = "Private Remote Control",
            Icon = LoadTrayIcon(),
            Visible = string.IsNullOrEmpty(_options.ScreenshotPath) && string.IsNullOrEmpty(_options.StopBarScreenshotPath),
        };

        var menu = new System.Windows.Forms.ContextMenuStrip();
        menu.Items.Add("فتح Private Remote Control", null, (_, _) => ShowMainWindow());
        menu.Items.Add(new System.Windows.Forms.ToolStripSeparator());
        menu.Items.Add("خروج كامل", null, (_, _) => ExitApplication());
        icon.ContextMenuStrip = menu;
        icon.DoubleClick += (_, _) => ShowMainWindow();
        return icon;
    }

    /// <summary>
    /// Keeps the whole window, title bar included, on the screen. A 1920x1200 laptop at 150 %
    /// scaling has a 1280x752 work area, smaller than the 1360x840 default and the 1040x680
    /// minimum, so the centred window pushed its title bar (minimize/maximize/close) off the top.
    /// </summary>
    private void FitToWorkArea()
    {
        var area = SystemParameters.WorkArea;
        MinWidth = Math.Min(MinWidth, area.Width);
        MinHeight = Math.Min(MinHeight, area.Height);
        Width = Math.Min(Width, area.Width);
        Height = Math.Min(Height, area.Height);
        WindowStartupLocation = WindowStartupLocation.Manual;
        Left = area.Left + (area.Width - Width) / 2;
        Top = area.Top + (area.Height - Height) / 2;
    }

    private void ShowMainWindow()
    {
        Dispatcher.Invoke(() =>
        {
            Show();
            if (WindowState == WindowState.Minimized) WindowState = WindowState.Normal;
            Activate();
        });
    }

    private void BringToFrontFromAnyThread()
    {
        Dispatcher.BeginInvoke(() =>
        {
            if (!IsVisible) Show();
            if (WindowState == WindowState.Minimized) WindowState = WindowState.Normal;
            Topmost = true;
            Activate();
            Topmost = false;
        });
    }

    private void UpdateStopBarFromAnyThread(bool active, string sessionId, string deviceName, bool viewOnly, bool trusted)
    {
        Dispatcher.BeginInvoke(() =>
        {
            if (!active)
            {
                _stopBar?.Hide();
                return;
            }
            if (_stopBar is null)
            {
                _stopBar = new StopBarWindow(
                    async sid => await _admin.RequestJsonRawAsync("POST", $"/admin/sessions/{Uri.EscapeDataString(sid)}/end", "{}"),
                    async (sid, vo) => await _admin.RequestJsonRawAsync("POST", $"/admin/sessions/{Uri.EscapeDataString(sid)}/view-only",
                        JsonSerializer.Serialize(new { viewOnly = vo })));
            }
            _stopBar.UpdateSession(sessionId, deviceName, viewOnly, trusted, _currentLang);
            if (!_stopBar.IsVisible) _stopBar.Show();
        });
    }

    private async void MainWindow_Loaded(object sender, RoutedEventArgs e)
    {
        try
        {
            var userDataDir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "PrivateRemoteControl",
                "WebView2");
            Directory.CreateDirectory(userDataDir);
            DeviceIdentity.ApplyOwnerOnlyAcl(userDataDir);

            var env = await CoreWebView2Environment.CreateAsync(null, userDataDir);
            await WebView.EnsureCoreWebView2Async(env);

            var core = WebView.CoreWebView2;
            var wwwroot = Path.Combine(AppContext.BaseDirectory, "wwwroot");
            core.SetVirtualHostNameToFolderMapping(VirtualHost, wwwroot, CoreWebView2HostResourceAccessKind.DenyCors);

            // Hardened WebView2 security settings (§1, §6)
            core.Settings.AreHostObjectsAllowed = false;
            core.Settings.IsStatusBarEnabled = false;
            core.Settings.IsGeneralAutofillEnabled = false;
            core.Settings.IsPasswordAutosaveEnabled = false;
            core.Settings.AreDefaultContextMenusEnabled = false;
            core.Settings.IsZoomControlEnabled = false;
            core.Settings.IsWebMessageEnabled = true;
            core.Settings.IsScriptEnabled = true;
#if !DEBUG
            core.Settings.AreDevToolsEnabled = false;
#endif

            // Strictly lock navigation to our own virtual host — zero external sites/CDNs
            core.NavigationStarting += (_, args) =>
            {
                if (!Uri.TryCreate(args.Uri, UriKind.Absolute, out var uri)
                    || !string.Equals(uri.Scheme, "https", StringComparison.OrdinalIgnoreCase)
                    || !string.Equals(uri.Host, VirtualHost, StringComparison.OrdinalIgnoreCase))
                {
                    args.Cancel = true;
                }
            };

            core.NewWindowRequested += (_, args) => args.Handled = true;

            // Intercept authenticated media preview requests without exposing tokens in URLs
            core.AddWebResourceRequestedFilter($"https://{VirtualHost}/proxy/media*", CoreWebView2WebResourceContext.All);
            core.WebResourceRequested += Core_WebResourceRequested;

            core.WebMessageReceived += Core_WebMessageReceived;
            core.NavigationCompleted += Core_NavigationCompleted;

            // Start SSE listener to local Node server admin channel
            _ = Task.Run(() => _admin.ListenEventsAsync(
                _bridge.HandleAdminSseEventAsync,
                connected => EmitToUi("admin-connection", new { connected }),
                _lifetimeCts.Token));

            core.Navigate($"https://{VirtualHost}/index.html");
        }
        catch (Exception ex)
        {
            System.Windows.MessageBox.Show($"تعذّر تهيئة واجهة التطبيق:\n{ex.Message}", "Private Remote Control", MessageBoxButton.OK, MessageBoxImage.Error);
            ExitApplication();
        }
    }

    private async void Core_WebResourceRequested(object? sender, CoreWebView2WebResourceRequestedEventArgs e)
    {
        var deferral = e.GetDeferral();
        try
        {
            var uri = new Uri(e.Request.Uri);
            var qs = HttpUtility.ParseQueryString(uri.Query);
            var serverId = qs["serverId"] ?? "";
            var root = qs["root"] ?? "";
            var path = qs["path"] ?? "";
            var transcode = qs["transcode"] == "1";

            var client = _bridge.GetOrCreateClient(serverId);
            var range = e.Request.Headers.Contains("Range") ? e.Request.Headers.GetHeader("Range") : null;
            var remoteUrl = transcode
                ? $"/api/transcode?root={Uri.EscapeDataString(root)}&path={Uri.EscapeDataString(path)}"
                : $"/api/file?root={Uri.EscapeDataString(root)}&path={Uri.EscapeDataString(path)}";

            using var res = await client.SendMediaSignedAsync(remoteUrl, range, _lifetimeCts.Token);
            var bytes = await res.Content.ReadAsByteArrayAsync(_lifetimeCts.Token);
            var ms = new MemoryStream(bytes);
            var headers = new List<string>
            {
                $"Content-Type: {res.Content.Headers.ContentType?.ToString() ?? "application/octet-stream"}",
                "Cache-Control: private, no-store",
            };
            if (res.Content.Headers.ContentRange is not null)
                headers.Add($"Content-Range: {res.Content.Headers.ContentRange}");
            if (res.Headers.AcceptRanges.Count > 0)
                headers.Add("Accept-Ranges: bytes");

            e.Response = WebView.CoreWebView2.Environment.CreateWebResourceResponse(
                ms,
                (int)res.StatusCode,
                res.ReasonPhrase ?? "OK",
                string.Join("\r\n", headers));
        }
        catch
        {
            e.Response = WebView.CoreWebView2.Environment.CreateWebResourceResponse(
                Stream.Null, 502, "Bad Gateway", "Content-Type: text/plain");
        }
        finally
        {
            deferral.Complete();
        }
    }

    private async void Core_WebMessageReceived(object? sender, CoreWebView2WebMessageReceivedEventArgs e)
    {
        string reqId = "";
        try
        {
            if (!Uri.TryCreate(e.Source, UriKind.Absolute, out var source) ||
                source.Scheme != "https" || source.Host != VirtualHost || source.AbsolutePath != "/index.html")
                return;
            using var doc = JsonDocument.Parse(e.WebMessageAsJson);
            var root = doc.RootElement;
            reqId = root.TryGetProperty("reqId", out var idEl) ? idEl.GetString() ?? "" : "";
            var action = root.GetProperty("action").GetString() ?? "";
            var payload = root.TryGetProperty("payload", out var pEl) ? pEl.Clone() : default;

            if (action == "app.savePreferences" && payload.ValueKind == JsonValueKind.Object
                && payload.TryGetProperty("language", out var lEl) && lEl.GetString() is string lang)
            {
                _currentLang = lang;
            }

            object? result;
            if (action == "client.viewerDrop")
            {
                var files = e.AdditionalObjects;
                if (files.Count is 0 or > 32 || files.Any(file => file is not CoreWebView2File))
                    throw new InvalidOperationException("Select up to 32 local files.");
                result = await _bridge.QueueViewerFilesAsync(payload, files.Cast<CoreWebView2File>().Select(file => file.Path).ToArray());
            }
            else
            {
                result = await _bridge.HandleAsync(action, payload, _lifetimeCts.Token);
            }
            PostJson(new { reqId, ok = true, data = result });
        }
        catch (Exception ex)
        {
            PostJson(new { reqId, ok = false, error = ex.Message });
        }
    }

    protected override void OnSourceInitialized(EventArgs e)
    {
        base.OnSourceInitialized(e);
        _viewerInput = new ViewerWindowInput((HwndSource)PresentationSource.FromVisual(this), _bridge);
    }

    private async void Core_NavigationCompleted(object? sender, CoreWebView2NavigationCompletedEventArgs e)
    {
        if (string.IsNullOrEmpty(_options.ScreenshotPath) && string.IsNullOrEmpty(_options.StopBarScreenshotPath))
            return;

        // Wait for initial live data load + rendering before capturing screenshot
        await Task.Delay(2200);

        if (!string.IsNullOrEmpty(_options.ScreenshotPath))
        {
            Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(_options.ScreenshotPath))!);
            await using var fs = File.Create(_options.ScreenshotPath);
            await WebView.CoreWebView2.CapturePreviewAsync(CoreWebView2CapturePreviewImageFormat.Png, fs);
        }

        if (!string.IsNullOrEmpty(_options.StopBarScreenshotPath))
        {
            // Wait up to 3s for stop bar to appear from active session
            for (int i = 0; i < 30 && (_stopBar is null || !_stopBar.IsVisible); i++)
                await Task.Delay(100);

            if (_stopBar is not null && _stopBar.IsVisible)
            {
                await Task.Delay(250);
                CaptureWindowToPng(_stopBar, _options.StopBarScreenshotPath);
            }
        }

        ExitApplication();
    }

    [DllImport("user32.dll")]
    private static extern bool PrintWindow(IntPtr hwnd, IntPtr hdcBlt, uint nFlags);

    private static void CaptureWindowToPng(Window win, string outPath)
    {
        Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(outPath))!);
        var source = PresentationSource.FromVisual(win);
        double dpiX = source?.CompositionTarget?.TransformToDevice.M11 ?? 1.0;
        double dpiY = source?.CompositionTarget?.TransformToDevice.M22 ?? 1.0;
        int width = Math.Max(1, (int)Math.Round(win.ActualWidth * dpiX));
        int height = Math.Max(1, (int)Math.Round(win.ActualHeight * dpiY));
        using var bmp = new Bitmap(width, height, PixelFormat.Format32bppArgb);
        using var g = Graphics.FromImage(bmp);
        var hdc = g.GetHdc();
        try
        {
            var hwnd = new WindowInteropHelper(win).Handle;
            PrintWindow(hwnd, hdc, 2); // PW_RENDERFULLCONTENT
        }
        finally
        {
            g.ReleaseHdc(hdc);
        }
        bmp.Save(outPath, ImageFormat.Png);
    }

    private void EmitToUi(string eventName, object? data)
    {
        PostJson(new { @event = eventName, data });
    }

    private void PostJson(object message)
    {
        var json = JsonSerializer.Serialize(message, JsonOptions);
        Dispatcher.BeginInvoke(() =>
        {
            try
            {
                WebView.CoreWebView2?.PostWebMessageAsJson(json);
            }
            catch { }
        });
    }

    private void Window_Closing(object? sender, CancelEventArgs e)
    {
        if (!_exiting && string.IsNullOrEmpty(_options.ScreenshotPath) && string.IsNullOrEmpty(_options.StopBarScreenshotPath))
        {
            // Minimize to tray instead of killing the control center + stop bar monitor
            e.Cancel = true;
            Hide();
            return;
        }
        Cleanup();
    }

    private void ExitApplication()
    {
        _exiting = true;
        Cleanup();
        System.Windows.Application.Current.Shutdown();
    }

    private void Cleanup()
    {
        if (_cleanedUp) return;
        _cleanedUp = true;
        _lifetimeCts.Cancel();
        _trayIcon.Visible = false;
        _trayIcon.Dispose();
        _stopBar?.Close();
        _viewerInput?.Dispose();
        _bridge.Dispose();
        _admin.Dispose();
        _identity.Dispose();
    }
}
