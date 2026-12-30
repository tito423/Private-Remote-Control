using System;
using Microsoft.Win32;

internal static class TaskTheme
{
    internal const string Personalize = @"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize";
    internal const string Apps = "AppsUseLightTheme", SystemTheme = "SystemUsesLightTheme";

    internal static string Mode(object value) { return value is int && (int)value == 0 ? "dark" : "light"; }

    internal static object Read(RegistryKey root, string path)
    {
        using (var key = root.OpenSubKey(path))
            return new { apps = Mode(key == null ? null : key.GetValue(Apps)),
                system = Mode(key == null ? null : key.GetValue(SystemTheme)) };
    }

    internal static object Change(RegistryKey root, string path, string mode, Action broadcast)
    {
        using (var key = root.CreateSubKey(path))
        {
            object oldApps = key.GetValue(Apps);
            object oldSystem = key.GetValue(SystemTheme);
            if (mode == "toggle") mode = Mode(oldApps) == "dark" ? "light" : "dark";
            if (mode != "dark" && mode != "light") throw new TaskOperationException("invalid");
            int next = mode == "dark" ? 0 : 1;
            var oldAppsKind = oldApps == null ? RegistryValueKind.Unknown : key.GetValueKind(Apps);
            var oldSystemKind = oldSystem == null ? RegistryValueKind.Unknown : key.GetValueKind(SystemTheme);
            try
            {
                key.SetValue(Apps, next, RegistryValueKind.DWord);
                key.SetValue(SystemTheme, next, RegistryValueKind.DWord);
                broadcast();
            }
            catch
            {
                Restore(key, Apps, oldApps, oldAppsKind);
                Restore(key, SystemTheme, oldSystem, oldSystemKind);
                throw;
            }
            return new { ok = true, apps = mode, system = mode };
        }
    }

    private static void Restore(RegistryKey key, string name, object value, RegistryValueKind kind)
    {
        if (value == null) key.DeleteValue(name, false);
        else key.SetValue(name, value, kind);
    }
}
