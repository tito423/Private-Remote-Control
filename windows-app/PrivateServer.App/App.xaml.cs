using System.IO;
using System.Windows;
using PrivateServer.Core;

namespace PrivateServer.App;

public sealed record AppLaunchOptions(
    string ProjectDir,
    string? AdminChannelOverride,
    string? StoreDirOverride,
    bool StartMinimized,
    string? InitialRole,
    string? InitialTheme,
    string? InitialLang,
    string? InitialTab,
    string? ScreenshotPath,
    string? StopBarScreenshotPath,
    bool AllowLoopbackClientForTest
);

public partial class App : System.Windows.Application
{
    private MainWindow? _mainWindow;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        var opts = ParseArgs(e.Args);
        var store = new ClientStore(opts.StoreDirOverride);
        var lang = opts.InitialLang ?? store.Load().Preferences.Language;
        var oldMode = ShutdownMode;
        ShutdownMode = ShutdownMode.OnExplicitShutdown;
        var identity = IdentityStartup.Open(() => DeviceIdentity.OpenOrCreate(), code =>
            KeyStoreDialog.Retry(lang, store.DirectoryPath, code));
        if (identity is null)
        {
            Shutdown();
            return;
        }
        _mainWindow = new MainWindow(opts, store, identity);
        MainWindow = _mainWindow;
        ShutdownMode = oldMode;
        if (!opts.StartMinimized)
        {
            _mainWindow.Show();
        }
    }

    private static AppLaunchOptions ParseArgs(string[] args)
    {
        string? projectDir = null;
        string? adminChannel = null;
        string? storeDir = null;
        bool minimized = false;
        string? role = null;
        string? theme = null;
        string? lang = null;
        string? tab = null;
        string? screenshot = null;
        string? stopBarShot = null;
        bool allowLoopback = false;

        for (int i = 0; i < args.Length; i++)
        {
            switch (args[i])
            {
                case "--minimized": minimized = true; break;
                case "--project-dir" when i + 1 < args.Length: projectDir = args[++i]; break;
                case "--admin-channel" when i + 1 < args.Length: adminChannel = args[++i]; break;
                case "--store-dir" when i + 1 < args.Length: storeDir = args[++i]; break;
                case "--role" when i + 1 < args.Length: role = args[++i]; break;
                case "--theme" when i + 1 < args.Length: theme = args[++i]; break;
                case "--lang" when i + 1 < args.Length: lang = args[++i]; break;
                case "--tab" when i + 1 < args.Length: tab = args[++i]; break;
                case "--screenshot" when i + 1 < args.Length: screenshot = args[++i]; break;
                case "--stopbar-screenshot" when i + 1 < args.Length: stopBarShot = args[++i]; break;
                case "--allow-loopback-test": allowLoopback = true; break;
            }
        }

        projectDir ??= ResolveProjectDir();
        return new AppLaunchOptions(
            projectDir,
            adminChannel,
            storeDir,
            minimized,
            role,
            theme,
            lang,
            tab,
            screenshot,
            stopBarShot,
            allowLoopback);
    }

    private static string ResolveProjectDir()
    {
        // Walk up from AppContext.BaseDirectory looking for server.mjs
        var dir = new DirectoryInfo(AppContext.BaseDirectory);
        for (int depth = 0; depth < 7 && dir is not null; depth++)
        {
            if (File.Exists(Path.Combine(dir.FullName, "server.mjs")))
                return dir.FullName;
            dir = dir.Parent;
        }
        return AppContext.BaseDirectory;
    }
}
