using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Automation;

internal static class UacPrompt
{
    internal const int MaxJpeg = 150 * 1024;
    internal const int MaxPacket = 212 * 1024;
    private const int ShowRestore = 9;
    private const uint MouseMove = 0x0001;
    private static readonly TimeSpan IdleBeforeOpening = TimeSpan.FromSeconds(4);
    private static readonly string ConsentPath = Path.Combine(Environment.SystemDirectory, "consent.exe");

    internal sealed class Snapshot
    {
        public long window { get; set; }
        public string jpeg { get; set; }
        public string program { get; set; }
        public string publisher { get; set; }
    }

    internal static long ProcessCreation(uint pid, uint session)
    {
        if (pid > Int32.MaxValue || !SessionService.IsValidConsoleSession(session)) return 0;
        try
        {
            using (var process = Process.GetProcessById((int)pid))
            {
                string fileName;
                if (process == null || process.HasExited || (uint)process.SessionId != session ||
                    !String.Equals(process.ProcessName, "consent", StringComparison.OrdinalIgnoreCase) ||
                    !SessionService.CanUseProcessMainModule(process, out fileName) ||
                    !String.Equals(fileName, ConsentPath, StringComparison.OrdinalIgnoreCase) ||
                    !SessionService.IsSystemProcess(process)) return 0;
                return process.StartTime.ToFileTimeUtc();
            }
        }
        catch (ArgumentException) { return 0; }
        catch (InvalidOperationException) { return 0; }
        catch (System.ComponentModel.Win32Exception) { return 0; }
    }

    /// <summary>
    /// Windows leaves a prompt from a background program minimized in the taskbar, where the phone can neither
    /// see nor answer it. Opens it the way a click on its taskbar button does. It never answers the prompt.
    /// Someone using the laptop right now is not interrupted.
    /// </summary>
    internal static void OpenIfWaiting(uint pid, long created)
    {
        uint session = SessionService.ActiveConsoleSession;
        if (!SessionService.IsConsoleUnlocked(session) || !DesktopHost.Native.OnOrdinaryDesktop() ||
            ProcessCreation(pid, session) != created || SinceLastInput() < IdleBeforeOpening) return;
        IntPtr waiting = WaitingWindow(pid);
        if (waiting == IntPtr.Zero) return;
        // Windows lets only the program with the latest input change the foreground window. This moves nothing.
        mouse_event(MouseMove, 0, 0, 0, UIntPtr.Zero);
        ShowWindowAsync(waiting, ShowRestore);
        SetForegroundWindow(waiting);
    }

    private static IntPtr WaitingWindow(uint pid)
    {
        IntPtr found = IntPtr.Zero;
        EnumWindows((window, unused) => {
            uint owner;
            GetWindowThreadProcessId(window, out owner);
            if (owner != pid || !IsWindowVisible(window) || !IsIconic(window)) return true;
            found = window;
            return false;
        }, IntPtr.Zero);
        return found;
    }

    private static TimeSpan SinceLastInput()
    {
        var last = new LastInput { Size = (uint)Marshal.SizeOf(typeof(LastInput)) };
        if (!GetLastInputInfo(ref last)) return TimeSpan.Zero;
        return TimeSpan.FromMilliseconds(unchecked((uint)Environment.TickCount - last.Tick));
    }

    internal static Snapshot Capture(uint pid, long created)
    {
        var waiting = Stopwatch.StartNew();
        do
        {
            var candidates = ConsentWindows(pid, created);
            foreach (var window in candidates)
            {
                try
                {
                    var root = AutomationElement.FromHandle(window);
                    if (root == null) continue;
                    var buttons = ConsentButtons(root);
                    if (buttons == null || FindButton(buttons, window, true) == null ||
                        FindButton(buttons, window, false) == null) continue;
                    var snapshot = ReadLabels(root, window);
                    snapshot.jpeg = CaptureJpeg(window);
                    if (snapshot.jpeg != null && IsCurrentConsentWindow(pid, created, window)) return snapshot;
                }
                catch (ElementNotAvailableException) { } // A backdrop or dialog can disappear during enumeration.
                catch (COMException) { }
            }
            Thread.Sleep(80);
        } while (waiting.ElapsedMilliseconds < 1500);
        return null;
    }

    // 0 = helper failure, 1 = invoked and closed, 2 = prompt no longer current.
    internal static byte Answer(uint pid, long created, long capturedWindow, bool yes)
    {
        if (capturedWindow == 0) return 2;
        var window = new IntPtr(capturedWindow);
        if (!IsCurrentConsentWindow(pid, created, window)) return 2;
        var root = AutomationElement.FromHandle(window);
        var buttons = root == null ? null : ConsentButtons(root);
        if (buttons == null) return 0;
        var button = FindButton(buttons, window, yes);
        object pattern;
        if (button == null || !button.TryGetCurrentPattern(InvokePattern.Pattern, out pattern)) return 0;
        if (!IsCurrentConsentWindow(pid, created, window)) return 2;
        ((InvokePattern)pattern).Invoke();
        var waiting = Stopwatch.StartNew();
        while (waiting.ElapsedMilliseconds < 800)
        {
            if (!IsWindowVisible(window) || ProcessCreation(pid, SessionService.ActiveConsoleSession) != created)
                return 1;
            Thread.Sleep(40);
        }
        return 0;
    }

    /// <summary>
    /// Orders candidate top-level windows for a consent.exe prompt. On Default, only the foreground
    /// window is accepted so a background prompt can never be read or clicked behind another app.
    /// On Winlogon, consent.exe owns the isolated secure desktop and also creates a dimmed backdrop
    /// window that can take or clear foreground when clicked, so visible non-iconic windows owned by
    /// the verified consent.exe PID are included after any foreground match.
    /// </summary>
    internal static IntPtr[] OrderConsentWindowCandidates(IntPtr foreground, uint foregroundOwner, bool foregroundVisible,
        uint targetPid, IntPtr[] visibleOwnedWindows, bool allowDesktopFallback)
    {
        var ordered = new List<IntPtr>(4);
        if (foreground != IntPtr.Zero && foregroundOwner == targetPid && foregroundVisible)
            ordered.Add(foreground);
        if (allowDesktopFallback && visibleOwnedWindows != null)
        {
            foreach (var candidate in visibleOwnedWindows)
            {
                if (candidate != IntPtr.Zero && !ordered.Contains(candidate))
                    ordered.Add(candidate);
            }
        }
        return ordered.ToArray();
    }

    private static bool IsCurrentConsentWindow(uint pid, long created, IntPtr target)
    {
        return target != IntPtr.Zero && ConsentWindows(pid, created).Contains(target);
    }

    private static IntPtr[] ConsentWindows(uint pid, long created)
    {
        bool ordinary;
        uint session = SessionService.ActiveConsoleSession;
        if (created <= 0 || !SessionService.IsConsoleUnlocked(session) ||
            !DesktopHost.Native.AttachSecureInputDesktop(out ordinary) || !DesktopHost.Native.InputAllowed() ||
            ProcessCreation(pid, session) != created) return new IntPtr[0];
        IntPtr foreground = GetForegroundWindow();
        uint foregroundOwner = 0;
        bool foregroundVisible = false;
        if (foreground != IntPtr.Zero)
        {
            GetWindowThreadProcessId(foreground, out foregroundOwner);
            foregroundVisible = IsWindowVisible(foreground) && !IsIconic(foreground);
        }
        bool onWinlogon = DesktopHost.Native.OnWinlogonDesktop();
        IntPtr[] owned = null;
        if (onWinlogon)
        {
            var list = new List<IntPtr>(4);
            EnumWindows((window, unused) => {
                uint owner;
                GetWindowThreadProcessId(window, out owner);
                if (owner == pid && IsWindowVisible(window) && !IsIconic(window)) list.Add(window);
                return true;
            }, IntPtr.Zero);
            owned = list.ToArray();
        }
        return OrderConsentWindowCandidates(foreground, foregroundOwner, foregroundVisible, pid, owned, onWinlogon);
    }

    private static AutomationElement[] ConsentButtons(AutomationElement root)
    {
        if (root == null) return null;
        var found = root.FindAll(TreeScope.Descendants, Condition.TrueCondition);
        if (found == null) return null;
        var elements = found.Cast<AutomationElement>()
            .Where(element => element != null && !element.Current.IsOffscreen).ToArray();
        if (elements.Any(element => element.Current.IsPassword || element.Current.ControlType == ControlType.Edit))
            return null;
        var buttons = elements.Where(element => {
            object pattern;
            return element.Current.ControlType == ControlType.Button && element.Current.IsEnabled &&
                element.TryGetCurrentPattern(InvokePattern.Pattern, out pattern);
        }).ToArray();
        return buttons.Length >= 2 ? buttons : null;
    }

    private static int ButtonRole(AutomationElement button)
    {
        var info = button.Current;
        int id = info.NativeWindowHandle == 0 ? 0 : GetDlgCtrlID(new IntPtr(info.NativeWindowHandle));
        if (id == 6 || info.AutomationId == "6" || info.AutomationId == "YesButton") return 1;
        if (id == 7 || info.AutomationId == "7" || info.AutomationId == "NoButton") return -1;
        string name = (info.Name ?? "").Replace("&", "").Trim();
        if (String.Equals(name, "Yes", StringComparison.OrdinalIgnoreCase) || name == "نعم") return 1;
        if (String.Equals(name, "No", StringComparison.OrdinalIgnoreCase) || name == "لا") return -1;
        return 0;
    }

    private static AutomationElement FindButton(AutomationElement[] buttons, IntPtr window, bool yes)
    {
        int role = yes ? 1 : -1;
        var identified = buttons.Where(button => ButtonRole(button) == role).ToArray();
        if (identified.Length > 0) return identified.Length == 1 ? identified[0] : null;

        // A localized classic consent dialog puts the two choice buttons on the
        // same row. Ignore links, stacked buttons and any ambiguous layout.
        var row = buttons.OrderByDescending(button => button.Current.BoundingRectangle.Bottom).Take(2)
            .OrderBy(button => button.Current.BoundingRectangle.Left).ToArray();
        var left = row[0].Current.BoundingRectangle;
        var right = row[1].Current.BoundingRectangle;
        if (left.IsEmpty || right.IsEmpty || left.Right > right.Left ||
            Math.Abs(left.Top - right.Top) > 2 || Math.Abs(left.Bottom - right.Bottom) > 2 ||
            Math.Abs(left.Width - right.Width) > 4) return null;
        if (buttons.Except(row).Any(button => Math.Abs(button.Current.BoundingRectangle.Bottom - left.Bottom) <= 2))
            return null;
        bool rtl = (GetWindowLong(window, -20) & 0x00400000) != 0;
        var candidate = row[yes != rtl ? 0 : 1];
        var other = row[yes != rtl ? 1 : 0];
        return ButtonRole(candidate) != -role && ButtonRole(other) != role ? candidate : null;
    }

    private static Snapshot ReadLabels(AutomationElement root, IntPtr window)
    {
        var found = root == null ? null : root.FindAll(TreeScope.Descendants,
            new PropertyCondition(AutomationElement.ControlTypeProperty, ControlType.Text));
        var labels = found == null ? new AutomationElement[0] : found.Cast<AutomationElement>()
            .Where(element => element != null && !element.Current.IsOffscreen && !String.IsNullOrWhiteSpace(element.Current.Name))
            .OrderBy(element => element.Current.BoundingRectangle.Top).ToArray();
        string program = null, publisher = null, preceding = null;
        foreach (var label in labels)
        {
            string value = (label.Current.Name ?? "").Trim();
            string id = label.Current.AutomationId ?? "";
            if (String.Equals(id, "ProgramName", StringComparison.OrdinalIgnoreCase) ||
                String.Equals(id, "AppName", StringComparison.OrdinalIgnoreCase)) program = value;
            if (id.IndexOf("publisher", StringComparison.OrdinalIgnoreCase) >= 0 ||
                value.IndexOf("publisher", StringComparison.OrdinalIgnoreCase) >= 0 ||
                value.Contains("الناشر") || value.Contains("ناشر"))
            {
                publisher = value;
                if (program == null) program = preceding;
                break;
            }
            preceding = value;
        }
        return new Snapshot { window = window.ToInt64(), program = Limit(program), publisher = Limit(publisher) };
    }

    private static string Limit(string value)
    {
        return value == null || value.Length <= 384 ? value : value.Substring(0, 384);
    }

    private static string CaptureJpeg(IntPtr window)
    {
        WindowRect frame;
        if (!GetWindowRect(window, out frame)) return null;
        Rectangle screen;
        if (!DesktopHost.Native.TryGetWindowMonitorBounds(window, out screen)) return null;
        var area = Rectangle.Intersect(Rectangle.FromLTRB(frame.Left, frame.Top, frame.Right, frame.Bottom), screen);
        if (area.Width < 1 || area.Height < 1) return null;
        using (var source = new Bitmap(area.Width, area.Height, PixelFormat.Format24bppRgb))
        {
            using (var graphics = Graphics.FromImage(source))
                graphics.CopyFromScreen(area.Location, Point.Empty, area.Size, CopyPixelOperation.SourceCopy);
            var codec = ImageCodecInfo.GetImageEncoders().FirstOrDefault(encoder => encoder.FormatID == ImageFormat.Jpeg.Guid);
            if (codec == null) return null;
            for (int width = Math.Min(area.Width, 720); width > 0; width /= 2)
            {
                int height = Math.Max(1, area.Height * width / area.Width);
                using (var scaled = new Bitmap(width, height, PixelFormat.Format24bppRgb))
                using (var data = new MemoryStream())
                using (var options = new EncoderParameters(1))
                {
                    using (var graphics = Graphics.FromImage(scaled))
                    {
                        graphics.InterpolationMode = InterpolationMode.HighQualityBicubic;
                        graphics.DrawImage(source, new Rectangle(0, 0, width, height));
                    }
                    options.Param[0] = new EncoderParameter(Encoder.Quality, 70L);
                    scaled.Save(data, codec, options);
                    if (data.Length <= MaxJpeg) return Convert.ToBase64String(data.ToArray());
                }
            }
        }
        return null;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct WindowRect { internal int Left, Top, Right, Bottom; }
    [StructLayout(LayoutKind.Sequential)]
    private struct LastInput { internal uint Size, Tick; }
    private delegate bool WindowVisitor(IntPtr window, IntPtr parameter);
    [DllImport("user32.dll")] private static extern bool EnumWindows(WindowVisitor visitor, IntPtr parameter);
    [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr window);
    [DllImport("user32.dll")] private static extern bool ShowWindowAsync(IntPtr window, int command);
    [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr window);
    [DllImport("user32.dll")] private static extern bool GetLastInputInfo(ref LastInput last);
    [DllImport("user32.dll")] private static extern void mouse_event(uint flags, int x, int y, uint data, UIntPtr extra);
    [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr window, out uint pid);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] private static extern int GetDlgCtrlID(IntPtr window);
    [DllImport("user32.dll", EntryPoint = "GetWindowLongW")] private static extern int GetWindowLong(IntPtr window, int index);
    [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr window, out WindowRect rect);
}
