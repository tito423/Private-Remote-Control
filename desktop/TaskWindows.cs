using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;

// The open windows the owner can switch between from the phone, in the order Alt+Tab
// shows them, and the few things the phone may do to one of them.
internal static class TaskWindows
{
    internal static readonly string[] Actions = { "focus", "minimize", "maximize", "restore", "close" };
    private const int ToolWindow = 0x80, AppWindow = 0x40000;
    private const int ShowMaximized = 3, ShowMinimized = 6, ShowRestore = 9;
    private const uint CloseMessage = 0x0010;
    private const byte AltKey = 0x12;
    private const uint KeyUp = 0x0002;
    private const int TitleLimit = 512;

    internal sealed class Entry
    {
        internal IntPtr Handle;
        internal string Title, Process, State;
        internal bool Foreground;

        internal object Reply()
        {
            return new {
                id = Handle.ToInt64().ToString(System.Globalization.CultureInfo.InvariantCulture),
                title = Title, process = Process, state = State, foreground = Foreground,
            };
        }
    }

    /// <summary>The Alt+Tab rule: visible, titled, not a tool window, and owned only if it asks for a taskbar button.</summary>
    internal static bool Switchable(bool visible, int exStyle, bool cloaked, bool owned, string title)
    {
        if (!visible || cloaked || String.IsNullOrWhiteSpace(title)) return false;
        if ((exStyle & AppWindow) != 0) return true;
        return (exStyle & ToolWindow) == 0 && !owned;
    }

    internal static object List()
    {
        return new { windows = Open().Select(entry => entry.Reply()).ToArray() };
    }

    internal static object Change(string id, string action)
    {
        long value;
        if (!Int64.TryParse(id, System.Globalization.NumberStyles.None, System.Globalization.CultureInfo.InvariantCulture, out value))
            throw new TaskOperationException("invalid");
        // Act only on a window that is in the list right now, never on an arbitrary handle.
        IntPtr window = new IntPtr(value);
        if (!Open().Any(entry => entry.Handle == window)) throw new TaskOperationException("not-found");
        switch (action)
        {
            case "focus": Focus(window); break;
            case "minimize": ShowWindow(window, ShowMinimized); break;
            case "maximize": ShowWindow(window, ShowMaximized); Focus(window); break;
            case "restore": ShowWindow(window, ShowRestore); break;
            case "close":
                // A window of an elevated program refuses messages from this unelevated helper.
                if (!PostMessage(window, CloseMessage, IntPtr.Zero, IntPtr.Zero)) throw new TaskOperationException("denied");
                break;
            default: throw new TaskOperationException("invalid");
        }
        return new { ok = true };
    }

    private static void Focus(IntPtr window)
    {
        if (IsIconic(window)) ShowWindow(window, ShowRestore);
        // Windows lets a background process take the foreground right after a key event.
        keybd_event(AltKey, 0, 0, UIntPtr.Zero);
        keybd_event(AltKey, 0, KeyUp, UIntPtr.Zero);
        if (!SetForegroundWindow(window) || GetForegroundWindow() != window) SwitchToThisWindow(window, true);
    }

    private static List<Entry> Open()
    {
        var entries = new List<Entry>();
        IntPtr foreground = GetForegroundWindow();
        IntPtr shell = GetShellWindow();
        uint self = (uint)Process.GetCurrentProcess().Id;
        EnumWindows((window, unused) =>
        {
            if (window == shell) return true;
            int cloaked;
            bool hidden = DwmGetWindowAttribute(window, 14, out cloaked, sizeof(int)) == 0 && cloaked != 0;
            var title = new StringBuilder(TitleLimit);
            GetWindowText(window, title, title.Capacity);
            if (!Switchable(IsWindowVisible(window), GetWindowLong(window, -20), hidden,
                GetWindow(window, 4) != IntPtr.Zero, title.ToString())) return true;
            uint pid;
            if (GetWindowThreadProcessId(window, out pid) == 0 || pid == self) return true;
            entries.Add(new Entry {
                Handle = window, Title = title.ToString(), Process = ProcessName(pid),
                State = IsIconic(window) ? "minimized" : IsZoomed(window) ? "maximized" : "normal",
                Foreground = window == foreground,
            });
            return true;
        }, IntPtr.Zero);
        return entries;
    }

    private static string ProcessName(uint pid)
    {
        try { using (var process = Process.GetProcessById((int)pid)) return process.ProcessName; }
        catch (ArgumentException) { return ""; }
        catch (InvalidOperationException) { return ""; }
    }

    private delegate bool WindowCallback(IntPtr window, IntPtr param);
    [DllImport("user32.dll")] private static extern bool EnumWindows(WindowCallback callback, IntPtr param);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr window);
    [DllImport("user32.dll")] private static extern bool IsZoomed(IntPtr window);
    [DllImport("user32.dll")] private static extern IntPtr GetShellWindow();
    [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] private static extern IntPtr GetWindow(IntPtr window, uint command);
    [DllImport("user32.dll", EntryPoint = "GetWindowLongW")] private static extern int GetWindowLong(IntPtr window, int index);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetWindowText(IntPtr window, StringBuilder text, int size);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr window, out uint pid);
    [DllImport("dwmapi.dll")] private static extern int DwmGetWindowAttribute(IntPtr window, int attribute, out int value, int size);
    [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr window, int command);
    [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr window);
    [DllImport("user32.dll")] private static extern void SwitchToThisWindow(IntPtr window, bool altTab);
    [DllImport("user32.dll")] private static extern bool PostMessage(IntPtr window, uint message, IntPtr wParam, IntPtr lParam);
    [DllImport("user32.dll")] private static extern void keybd_event(byte key, byte scan, uint flags, UIntPtr extra);
}
