using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using Microsoft.Win32;

internal static class TaskOwner
{
    internal static object Run(string command, TaskRules.Input input)
    {
        switch (command)
        {
            case "task-windows": return Windows();
            case "task-window-list": return TaskWindows.List();
            case "task-window-set":
                return TaskWindows.Change(input.Line("id", 20), input.Choice("action", TaskWindows.Actions));
            case "task-apps": return Apps();
            case "task-start": return Start(input);
            case "task-startup-get": return new { items = StartupItems().Select(row => row.Reply()).ToArray() };
            case "task-startup-set": return SetStartup(input.Line("id", TaskRules.InputLimit), input.Flag("enabled"));
            case "theme-get": return TaskTheme.Read(Registry.CurrentUser, TaskTheme.Personalize);
            case "theme-set":
                return TaskTheme.Change(Registry.CurrentUser, TaskTheme.Personalize,
                    input.Choice("mode", "dark", "light", "toggle"), BroadcastTheme);
            default: throw new TaskOperationException("invalid");
        }
    }

    private static object Start(TaskRules.Input input)
    {
        var launch = new ShellExecuteInfo {
            Size = Marshal.SizeOf(typeof(ShellExecuteInfo)),
            // NOCLOSEPROCESS | NOASYNC | FLAG_NO_UI | DOENVSUBST. Keep the handle only to return the PID.
            Mask = 0x740,
            File = input.Line("command", 1024), Parameters = input.Line("arguments", 2048, true),
            Directory = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), Show = 1,
            Verb = input.Flag("admin") ? "runas" : null,
        };
        if (!ShellExecuteEx(ref launch)) throw new Win32Exception();
        try
        {
            uint pid = launch.Process == IntPtr.Zero ? 0 : GetProcessId(launch.Process);
            return new { ok = true, pid = pid == 0 ? (uint?)null : pid };
        }
        finally { if (launch.Process != IntPtr.Zero) CloseHandle(launch.Process); }
    }

    private static void BroadcastTheme()
    {
        UIntPtr ignored;
        // Hung windows must not hold the owner helper or the request open indefinitely.
        SendMessageTimeout(new IntPtr(0xffff), 0x001a, UIntPtr.Zero, "ImmersiveColorSet", 2, 100, out ignored);
    }

    private sealed class AppWindow
    {
        public string title { get; set; }
        public bool responding { get; set; }
    }

    private static object Windows()
    {
        var windows = new Dictionary<string, AppWindow>();
        EnumWindows((window, unused) =>
        {
            if (!IsWindowVisible(window) || (GetWindowLong(window, -20) & 0x80) != 0) return true; // WS_EX_TOOLWINDOW
            int cloaked;
            if (DwmGetWindowAttribute(window, 14, out cloaked, sizeof(int)) == 0 && cloaked != 0) return true;
            uint pid;
            if (GetWindowThreadProcessId(window, out pid) == 0 || pid == 0 || window == GetShellWindow()) return true;
            var title = new StringBuilder(1024);
            GetWindowText(window, title, title.Capacity);
            string key = pid.ToString(System.Globalization.CultureInfo.InvariantCulture);
            AppWindow previous;
            if (!windows.TryGetValue(key, out previous))
                windows[key] = new AppWindow { title = title.ToString(), responding = !IsHungAppWindow(window) };
            else
            {
                if (previous.title.Length == 0 && title.Length > 0) previous.title = title.ToString();
                previous.responding &= !IsHungAppWindow(window);
            }
            return true;
        }, IntPtr.Zero);
        return windows;
    }

    private static IEnumerable<string> Files(string root, bool recursive)
    {
        if (String.IsNullOrEmpty(root) || !Directory.Exists(root)) yield break;
        string[] directories = new string[0], files;
        try
        {
            files = Directory.GetFiles(root);
            if (recursive) directories = Directory.GetDirectories(root);
        }
        catch (UnauthorizedAccessException) { yield break; }
        catch (IOException) { yield break; }
        foreach (string file in files) yield return file;
        foreach (string dir in directories)
        {
            try { if ((File.GetAttributes(dir) & FileAttributes.ReparsePoint) != 0) continue; }
            catch (IOException) { continue; }
            catch (UnauthorizedAccessException) { continue; }
            foreach (string file in Files(dir, true)) yield return file;
        }
    }

    private static object Apps()
    {
        var user = Files(Environment.GetFolderPath(Environment.SpecialFolder.Programs), true);
        var common = Files(Environment.GetFolderPath(Environment.SpecialFolder.CommonPrograms), true);
        var apps = user.Concat(common).Where(file =>
            TaskRules.Names.Equals(Path.GetExtension(file), ".lnk") || TaskRules.Names.Equals(Path.GetExtension(file), ".url"))
            .Distinct(TaskRules.Names)
            .Select(file => new { name = Path.GetFileNameWithoutExtension(file), command = file })
            .OrderBy(app => app.name, StringComparer.CurrentCultureIgnoreCase).ThenBy(app => app.command, TaskRules.Names)
            .Take(500).ToArray();
        return new { apps };
    }

    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
    private const string ApprovedKey = @"Software\Microsoft\Windows\CurrentVersion\Explorer\StartupApproved\";

    private sealed class StartupItem
    {
        internal string Name, Command, Location, Bucket;
        internal RegistryHive Hive;
        internal string Id()
        {
            using (var hash = SHA256.Create())
                return Convert.ToBase64String(hash.ComputeHash(Encoding.UTF8.GetBytes(
                    Hive + "|" + Bucket + "|" + Name.ToUpperInvariant())));
        }
        internal object Reply()
        {
            using (var root = RegistryKey.OpenBaseKey(Hive, RegistryView.Registry64))
            using (var approved = root.OpenSubKey(ApprovedKey + Bucket))
            {
                byte[] state = approved == null ? null : approved.GetValue(Name) as byte[];
                // StartupApproved records 2/6 for enabled and 3/7 for disabled.
                return new { id = Id(), name = Bucket == "StartupFolder" ? Path.GetFileNameWithoutExtension(Name) : Name,
                    command = Command, location = Location, enabled = state == null || state.Length < 4 || (state[0] & 1) == 0 };
            }
        }
    }

    private static IEnumerable<StartupItem> StartupItems()
    {
        return RegistryItems(RegistryHive.CurrentUser, RegistryView.Registry64, "HKCU Run", "Run")
            .Concat(FolderItems(Environment.SpecialFolder.Startup, RegistryHive.CurrentUser, "Startup folder (user)"))
            .Concat(MachineStartupItems())
            .OrderBy(row => row.Name, StringComparer.CurrentCultureIgnoreCase);
    }

    private static IEnumerable<StartupItem> MachineStartupItems()
    {
        return RegistryItems(RegistryHive.LocalMachine, RegistryView.Registry64, "HKLM Run", "Run")
            .Concat(RegistryItems(RegistryHive.LocalMachine, RegistryView.Registry32, "HKLM Run", "Run32"))
            .Concat(FolderItems(Environment.SpecialFolder.CommonStartup, RegistryHive.LocalMachine, "Startup folder (all users)"));
    }

    private static IEnumerable<StartupItem> RegistryItems(RegistryHive hive, RegistryView view, string location, string bucket)
    {
        using (var root = RegistryKey.OpenBaseKey(hive, view))
        using (var run = root.OpenSubKey(RunKey))
        {
            if (run == null) yield break;
            foreach (string name in run.GetValueNames())
            {
                var value = run.GetValue(name, null, RegistryValueOptions.DoNotExpandEnvironmentNames) as string;
                if (!String.IsNullOrWhiteSpace(value))
                    yield return new StartupItem { Hive = hive, Name = name, Command = value, Location = location, Bucket = bucket };
            }
        }
    }

    private static IEnumerable<StartupItem> FolderItems(Environment.SpecialFolder folder, RegistryHive hive, string location)
    {
        foreach (string file in Files(Environment.GetFolderPath(folder), false))
        {
            string name = Path.GetFileName(file);
            if (TaskRules.Names.Equals(name, "desktop.ini")) continue;
            yield return new StartupItem { Hive = hive, Name = name, Command = file, Location = location, Bucket = "StartupFolder" };
        }
    }

    internal static object SetStartup(string id, bool enabled, bool machineOnly = false)
    {
        var row = (machineOnly ? MachineStartupItems() : StartupItems()).FirstOrDefault(item => item.Id() == id);
        if (row == null) throw new TaskOperationException("not-found");
        var value = new byte[12]; // DWORD state followed by the disable FILETIME.
        value[0] = enabled ? (byte)2 : (byte)3;
        if (!enabled) Buffer.BlockCopy(BitConverter.GetBytes(DateTime.UtcNow.ToFileTimeUtc()), 0, value, 4, 8);
        using (var root = RegistryKey.OpenBaseKey(row.Hive, RegistryView.Registry64))
        using (var approved = root.CreateSubKey(ApprovedKey + row.Bucket))
            approved.SetValue(row.Name, value, RegistryValueKind.Binary);
        return new { ok = true };
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct ShellExecuteInfo
    {
        internal int Size, Mask;
        internal IntPtr Window;
        internal string Verb, File, Parameters, Directory;
        internal int Show;
        internal IntPtr Instance, IdList;
        internal string ClassName;
        internal IntPtr ClassKey;
        internal uint Hotkey;
        internal IntPtr Icon, Process;
    }

    private delegate bool WindowCallback(IntPtr window, IntPtr param);
    [DllImport("shell32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool ShellExecuteEx(ref ShellExecuteInfo info);
    [DllImport("kernel32.dll")] private static extern uint GetProcessId(IntPtr process);
    [DllImport("kernel32.dll")] private static extern bool CloseHandle(IntPtr handle);
    [DllImport("user32.dll")] private static extern bool EnumWindows(WindowCallback callback, IntPtr param);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] private static extern IntPtr GetShellWindow();
    [DllImport("user32.dll", EntryPoint = "GetWindowLongW")] private static extern int GetWindowLong(IntPtr window, int index);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetWindowText(IntPtr window, StringBuilder text, int size);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr window, out uint pid);
    [DllImport("user32.dll")] private static extern bool IsHungAppWindow(IntPtr window);
    [DllImport("dwmapi.dll")] private static extern int DwmGetWindowAttribute(IntPtr window, int attribute, out int value, int size);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern IntPtr SendMessageTimeout(IntPtr window, uint message, UIntPtr param, string text, uint flags,
        uint timeout, out UIntPtr result);
}
