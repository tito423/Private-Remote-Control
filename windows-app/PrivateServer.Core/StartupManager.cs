using System.Diagnostics;
using System.IO;

namespace PrivateServer.Core;

public sealed record StartupStatus(
    bool ServerTaskExists,
    bool ServerTaskEnabled,
    string ServerTaskState,
    bool AppAutoStartEnabled
);

/// <summary>
/// Inspects the existing Windows Scheduled Task ("Private Server Universal - Windows companion")
/// and manages optional logon auto-start for the Windows Control Center app via HKCU Run / Scheduled Task.
/// </summary>
public static class StartupManager
{
    public const string ServerTaskName = "Private Server Universal - Windows companion";
    public const string AppTaskName = "Private Server Universal - Windows App";

    public static StartupStatus QueryStatus()
    {
        var (exists, enabled, state) = QueryScheduledTask(ServerTaskName);
        var (appExists, appEnabled, _) = QueryScheduledTask(AppTaskName);
        return new StartupStatus(exists, enabled, state, appExists && appEnabled);
    }

    private static (bool Exists, bool Enabled, string State) QueryScheduledTask(string name)
    {
        try
        {
            var schtasks = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "schtasks.exe");
            using var proc = Process.Start(new ProcessStartInfo
            {
                FileName = schtasks,
                ArgumentList = { "/Query", "/TN", name, "/FO", "LIST" },
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            });
            if (proc is null) return (false, false, "Unknown");
            var output = proc.StandardOutput.ReadToEnd();
            proc.WaitForExit(3000);
            if (proc.ExitCode != 0) return (false, false, "NotInstalled");

            bool disabled = output.Contains("Disabled", StringComparison.OrdinalIgnoreCase);
            string state = output.Contains("Running", StringComparison.OrdinalIgnoreCase) ? "Running"
                : disabled ? "Disabled"
                : "Ready";
            return (true, !disabled, state);
        }
        catch
        {
            return (false, false, "Unknown");
        }
    }

    public static StartupStatus SetAppAutoStart(bool enable, string exePath)
    {
        var schtasks = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "schtasks.exe");
        if (enable)
        {
            using var proc = Process.Start(new ProcessStartInfo
            {
                FileName = schtasks,
                ArgumentList = { "/Create", "/F", "/SC", "ONLOGON", "/TN", AppTaskName, "/TR", $"\"{exePath}\" --minimized" },
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            });
            proc?.WaitForExit(4000);
        }
        else
        {
            using var proc = Process.Start(new ProcessStartInfo
            {
                FileName = schtasks,
                ArgumentList = { "/Delete", "/F", "/TN", AppTaskName },
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            });
            proc?.WaitForExit(4000);
        }
        return QueryStatus();
    }
}
