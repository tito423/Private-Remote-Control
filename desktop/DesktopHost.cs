using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows.Forms;

[assembly: AssemblyTitle("Private Remote Control - Desktop")]
[assembly: AssemblyProduct("Private Remote Control")]

internal static class DesktopHost
{
    internal const int MaxClipboardTextBytes = 1024 * 1024;
    internal const int MaxClipboardImageBytes = 10 * 1024 * 1024;
    private static readonly byte[] PngSignature = { 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };

    private static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = 24 * 1024 * 1024 };
    private static readonly ManualResetEvent Stop = new ManualResetEvent(false);
    private static readonly object InputLock = new object();
    private static readonly object StreamLock = new object();
    private static readonly object StateLock = new object();

    private static bool left, right;
    private static string lastFrameDesktop;
    private static Rectangle bounds;
    private static int currentMonitor;
    private static int currentQuality = 1;
    private static int currentFpsOverride;
    // The zoomed part of the monitor the phone shows; null streams the whole monitor.
    private static RectangleF? currentView;
    private static bool configChanged;
    private static bool protoV2;
    private static bool watchLockTransition;
    private static bool lockOnEnd;
    private static volatile bool watchRelayClipboard;
    private static Stream stdoutStream;
    private static int indicatorStarted;
    private static volatile PrivacyCurtain privacyCurtain;
    private static int locallyStopped;
    private static ChatBanner chatBanner;

    [STAThread]
    private static int Main(string[] args)
    {
        try
        {
            if (args.Length > 0 && args[0] == TaskRollback.RunCommand)
                return args.Length == 2 ? TaskRollback.Run(args[1]) : 4;
            if (args.Length == 2 && args[0] == "service") return SessionService.Run(args[1]);
            if (args.Length == 2 && args[0] == "relay") return SessionService.RunRelay(args[1]);
            if (args.Length == 2 && args[0] == "owner-operation") return SessionService.RunOwnerHelper(args[1]);
            if (args.Length == 2 && args[0] == "uac-snap") return SessionService.RunUac(args[1], null, false);
            if (args.Length == 2 && args[0] == "uac-open") return SessionService.RunUac(args[1], null, true);
            if (args.Length == 3 && args[0] == "uac-answer") return SessionService.RunUac(args[1], args[2], false);
            if (args.Length == 3 && args[0] == "rdp-power")
                return DesktopPower.WatchWindowsSignIn(args[1], args[2]);

            if (args.Length == 1 && args[0] == "mic")
                using (Stream input = Console.OpenStandardInput()) return PhoneMic.Run(input.Read);
            if (args.Length == 1 && args[0] == "mic-restore") return PhoneMic.Restore();
            Console.OutputEncoding = new UTF8Encoding(false);
            if (args.Length > 0 && (TaskRules.IsOwnerCommand(args[0]) || TaskRules.IsMachineCommand(args[0])))
                return TaskOperations.RunDirect(args, OwnerTaskAvailable);
            SetDpiAwareness();

            if (args.Length == 1 && args[0] == "screens")
            {
                if (!Environment.UserInteractive) return 3;
                return ListScreens(Console.Out);
            }
            if (args.Length == 1 && args[0] == "probe")
            {
                if (!Native.OnOrdinaryDesktop()) return 3;
                using (var sample = new Bitmap(16, 16))
                using (var graphics = Graphics.FromImage(sample))
                {
                    graphics.CopyFromScreen(Screen.PrimaryScreen.Bounds.Location, Point.Empty, sample.Size);
                    Console.WriteLine("Local capture API passed; no pixels exported.");
                }
                return 0;
            }
            if (args.Length == 1 && args[0] == "cursor")
            {
                Point position;
                if (!Native.OnOrdinaryDesktop() || !Native.GetCursorPos(out position)) return 3;
                Console.WriteLine(Json.Serialize(new { x = position.X, y = position.Y }));
                return 0;
            }
            if (args.Length >= 1 && args[0] == "clipboard-get")
            {
                return HandleClipboardGet(args.Length >= 2 ? args[1] : null, Console.Out, Native.OnOrdinaryDesktop);
            }
            if (args.Length == 1 && args[0] == "clipboard-set")
            {
                using (Stream input = Console.OpenStandardInput())
                    return HandleClipboardSetText(input, Console.Out, Native.OnOrdinaryDesktop);
            }
            if (args.Length == 1 && args[0] == "clipboard-set-image")
            {
                using (Stream input = Console.OpenStandardInput())
                    return HandleClipboardSetImage(input, Console.Out, Native.OnOrdinaryDesktop);
            }
            if (args.Length == 2 && args[0] == "screenshot")
            {
                using (var image = new MemoryStream())
                using (Stream output = Console.OpenStandardOutput())
                {
                    int code = HandleScreenshot(args[1], image, Native.OnOrdinaryDesktop);
                    if (code == 0) image.WriteTo(output);
                    return code;
                }
            }
            if (args.Length == 1 && args[0] == "audio")
            {
                return HandleAudioLoopback();
            }
            if (args.Length == 1 && args[0] == "lock")
            {
                return Lock(Native.OnOrdinaryDesktop);
            }
            if (args.Length != 3 || args[0] != "stream" || !Environment.UserInteractive) return 3;

            int display = Int32.Parse(args[1]);
            int quality = Int32.Parse(args[2]);
            Rectangle initialBounds;
            if (!TryResolveMonitorBounds(display, out initialBounds) || quality < 0 || quality > 3) return 4;

            using (DesktopPower.Acquire("Private Remote Control: live desktop session"))
                return RunStream(display, quality, initialBounds);
        }
        catch
        {
            Console.Error.WriteLine("Windows desktop helper failed.");
            return 5;
        }
    }

    private static void SetDpiAwareness()
    {
        if (!Native.SetProcessDpiAwarenessContext(Native.PerMonitorV2))
            Native.SetThreadDpiAwarenessContext(Native.PerMonitorV2);
    }

    private static int ListScreens(TextWriter output)
    {
        var displays = Native.GetDisplays().Select((screen, index) => new {
            id = index, width = screen.Bounds.Width, height = screen.Bounds.Height,
            x = screen.Bounds.X, y = screen.Bounds.Y, primary = screen.Primary
        }).ToArray();
        if (displays.Length == 0) return 3;
        output.WriteLine(Json.Serialize(displays));
        return 0;
    }

    private static int Lock(Func<bool> desktopAvailable)
    {
        return Environment.UserInteractive && desktopAvailable() && Native.LockWorkStation() ? 0 : 3;
    }

    private static bool OwnerDesktopAvailable()
    {
        return Environment.UserInteractive && Native.InConsoleSession() &&
            Native.ConsoleState() == SessionService.ConsoleUnlocked && Native.OnOrdinaryDesktop();
    }

    private static bool OwnerTaskAvailable()
    {
        // Task operations use this owner's default desktop and HKCU. They do not attach to
        // the input desktop, which can briefly be covered by a lock screen or an elevation prompt.
        return Environment.UserInteractive && Native.InConsoleSession() &&
            SessionService.IsSignedInConsoleState(Native.ConsoleState());
    }

    internal static void RunOwnerOperation(SessionService.Operation request, Stream pipe)
    {
        if (request.Streaming)
        {
            RunOwnerMedia(request.Command, pipe);
            return;
        }
        int code = 3;
        bool task = TaskRules.IsOwnerCommand(request.Command);
        Func<bool> available = task ? (Func<bool>)OwnerTaskAvailable : OwnerDesktopAvailable;
        using (var output = new MemoryStream())
        {
            try
            {
                if (available())
                {
                    SetDpiAwareness();
                    using (var text = new StreamWriter(output, new UTF8Encoding(false), 1024, true))
                    {
                        switch (request.Command)
                        {
                            case "screens": code = ListScreens(text); break;
                            case "clipboard-get": code = HandleClipboardGet(request.Argument, text, OwnerDesktopAvailable); break;
                            case "clipboard-set":
                            case "clipboard-set-image":
                                var bytes = new byte[request.InputLength];
                                if (!SessionService.ReadExactly(pipe, bytes, CancellationToken.None).GetAwaiter().GetResult()) return;
                                using (var input = new MemoryStream(bytes, false))
                                    code = request.Command == "clipboard-set" ?
                                        HandleClipboardSetText(input, text, OwnerDesktopAvailable) :
                                        HandleClipboardSetImage(input, text, OwnerDesktopAvailable);
                                break;
                            case "screenshot": code = HandleScreenshot(request.Argument, output, OwnerDesktopAvailable); break;
                            case "lock": code = Lock(OwnerDesktopAvailable); break;
                            case "mic-restore": code = PhoneMic.Restore(); break;
                            default:
                                if (task)
                                {
                                    TaskOperations.Write(request.Command, pipe, request.InputLength, text);
                                    code = 0;
                                }
                                else code = 4;
                                break;
                        }
                    }
                    if (output.Length > request.OutputLimit) code = 4;
                    else if (output.Length != 0 && !available()) code = 3;
                }
            }
            catch (OperationCanceledException) { code = 3; }
            catch (Exception) { code = 5; }
            byte[] packet = SessionService.OperationResult(false, code, code == 0 ? output.ToArray() : new byte[0]);
            pipe.Write(packet, 0, packet.Length);
        }
    }

    private static void RunOwnerMedia(string command, Stream pipe)
    {
        bool ready = false;
        Action started = () => { pipe.WriteByte(0); ready = true; };
        int code = 3;
        if (OwnerDesktopAvailable())
        {
            if (command == "audio")
                code = WasapiLoopback.StreamAudio(pipe, OwnerDesktopAvailable, started);
            else
                code = PhoneMic.Run(new FramedMicrophone(pipe).Read, OwnerDesktopAvailable, started);
        }
        if (!ready || command == "mic") pipe.WriteByte((byte)(ready || code != 0 ? code : 5));
    }

    private sealed class FramedMicrophone
    {
        // The wire carries bounded PCM chunks, followed by an explicit zero-length frame.
        private readonly Stream pipe;
        private readonly byte[] header = new byte[4];
        private int available;
        private bool ended;

        internal FramedMicrophone(Stream pipe) { this.pipe = pipe; }

        internal int Read(byte[] buffer, int offset, int count)
        {
            if (ended || !OwnerDesktopAvailable()) return 0;
            if (available == 0)
            {
                if (!SessionService.ReadExactly(pipe, header, CancellationToken.None).GetAwaiter().GetResult()) return 0;
                available = System.Net.IPAddress.NetworkToHostOrder(BitConverter.ToInt32(header, 0));
                if (available < 0 || available > SessionService.MicrophoneFrameLimit)
                    throw new InvalidDataException("Invalid microphone frame.");
                if (available == 0) { ended = true; return 0; }
            }
            int read = pipe.Read(buffer, offset, Math.Min(count, available));
            available -= read;
            return OwnerDesktopAvailable() ? read : 0;
        }
    }

    private static int RunStream(int display, int quality, Rectangle initialBounds)
    {
        lock (StateLock)
        {
            currentMonitor = display;
            currentQuality = quality;
            bounds = initialBounds;
        }
        protoV2 = Environment.GetEnvironmentVariable("PRIVATE_SERVER_PROTO_V2") == "1";
        string handoff = Environment.GetEnvironmentVariable("PRIVATE_SERVER_LOCK_HANDOFF");
        watchLockTransition = handoff == "1" || handoff == "after-unlock";
        bool waitForOrdinaryCapture = handoff == "after-unlock";
        bool externalStopBar = Environment.GetEnvironmentVariable("PRIVATE_SERVER_EXTERNAL_STOPBAR") == "1";
        if (!externalStopBar)
        {
            StartIndicatorOnce();
        }
        var input = new Thread(() => ReadInput(Console.OpenStandardInput())) { IsBackground = true };
        input.Start();

        bool localCursor = Environment.GetEnvironmentVariable("PRIVATE_SERVER_LOCAL_CURSOR") == "1";
        try
        {
            using (Stream output = Console.OpenStandardOutput())
            {
                stdoutStream = output;
                if (protoV2) StartClipboardWatcher(() => Native.OnOrdinaryDesktop());
                Capture(output, localCursor, waitForOrdinaryCapture);
            }
        }
        finally
        {
            Stop.Set();
            HidePrivacyCurtain();
            CloseChatBanner();
            ReleaseMouse();
            if (lockOnEnd)
            {
                try { Native.LockWorkStation(); } catch { }
            }
        }
        return Volatile.Read(ref locallyStopped) != 0 ? 6 : 0;
    }

    internal static int RunLockScreen(Stream relay, int display, int quality, bool localCursor, bool protocolV2,
        SessionService.RelayMode mode)
    {
        if (relay == null) return 4;
        Native.SecureDesktopMode = true;
        Native.FollowAllDesktops = mode == SessionService.RelayMode.Full;
        Native.SignInOnly = mode == SessionService.RelayMode.SignIn;
        if (!Native.SetProcessDpiAwarenessContext(Native.PerMonitorV2))
            Native.SetThreadDpiAwarenessContext(Native.PerMonitorV2);
        bool ordinary;
        if (!AttachSecureDesktopWithRetry(out ordinary))
        {
            if (!ordinary) { SessionService.HelperLog("Secure helper could not attach: " + Native.GetLastAttachFailure()); return 4; }
            relay.WriteByte(2);
            relay.Flush();
            return 0;
        }
        if (!TryResolveMonitorBounds(display, out bounds)) { SessionService.HelperLog("Secure helper could not resolve monitor " + display); return 4; }

        currentMonitor = display;
        currentQuality = quality;
        protoV2 = protocolV2;
        using (DesktopPower.Acquire("Private Remote Control: live secure desktop session"))
        {
            relay.WriteByte(1);
            stdoutStream = relay;
            StartIndicatorOnce();
            if (protoV2 && Native.FollowAllDesktops)
                StartClipboardWatcher(() => watchRelayClipboard && OwnerDesktopAvailable());
            var input = new Thread(() => ReadInput(relay)) { IsBackground = true, Name = "secure-input" };
            input.Start();
            bool handBack = Capture(relay, localCursor);
            bool stopped = Volatile.Read(ref locallyStopped) != 0;
            Stop.Set();
            ReleaseMouse();
            if (stopped || handBack)
            {
                try
                {
                    lock (StreamLock)
                    {
                        // Private relay packets, consumed by Node before reaching the phone.
                        WriteInt(relay, stopped ? -4 : -3);
                        relay.Flush();
                    }
                }
                catch (IOException) { }
                catch (ObjectDisposedException) { }
                // Let the client receive the final packet before the service disconnects.
                input.Join(1000);
            }
            return stopped ? 6 : 0;
        }
    }

    internal static bool SecureDesktopNeeded(int consoleState, string desktopName)
    {
        if (consoleState == SessionService.ConsoleUnavailable) return false;
        if (Native.SameDesktop(desktopName, "Winlogon")) return true;
        return !Native.SignInOnly && Native.FollowAllDesktops &&
            consoleState == SessionService.ConsoleUnlocked && Native.SameDesktop(desktopName, "Default");
    }

    // Enumerate monitors without WinForms Screen.AllScreens:
    // Screen.AllScreens creates a hidden SystemEvents/WinForms window on the calling thread's
    // current desktop, which permanently breaks SetThreadDesktop("Winlogon") with ERROR_BUSY (170).
    private static bool TryResolveMonitorBounds(int display, out Rectangle rect)
    {
        return Native.TryGetMonitorBounds(display, out rect);
    }

    private static int HandleClipboardGet(string since, TextWriter output, Func<bool> desktopAvailable)
    {
        if (!Environment.UserInteractive || !desktopAvailable()) return 3;
        uint seq = Native.GetClipboardSequenceNumber();
        uint sinceSeq;
        UInt32.TryParse(since, out sinceSeq);
        if (sinceSeq != 0 && sinceSeq == seq)
        {
            output.WriteLine(Json.Serialize(new { seq = seq, unchanged = true }));
            return 0;
        }

        IDataObject data = RetryClipboard(Clipboard.GetDataObject, desktopAvailable);
        if (data != null && data.GetDataPresent(DataFormats.UnicodeText))
        {
            string value = data.GetData(DataFormats.UnicodeText) as string ?? "";
            int utf8Bytes = Encoding.UTF8.GetByteCount(value);
            if (utf8Bytes > MaxClipboardTextBytes)
            {
                output.WriteLine(Json.Serialize(new { seq = seq, kind = "too-large", bytes = utf8Bytes, limit = MaxClipboardTextBytes }));
                return 0;
            }
            output.WriteLine(Json.Serialize(new { seq = seq, kind = "text", text = value, bytes = utf8Bytes }));
            return 0;
        }

        if (data != null && data.GetDataPresent(DataFormats.Bitmap))
        {
            using (Image img = data.GetData(DataFormats.Bitmap) as Image)
            {
                if (img != null)
                {
                    using (var ms = new MemoryStream())
                    {
                        img.Save(ms, ImageFormat.Png);
                        if (ms.Length > MaxClipboardImageBytes)
                        {
                            output.WriteLine(Json.Serialize(new { seq = seq, kind = "too-large", bytes = ms.Length, limit = MaxClipboardImageBytes }));
                            return 0;
                        }
                        byte[] png = ms.ToArray();
                        output.WriteLine(Json.Serialize(new {
                            seq = seq,
                            kind = "image",
                            mime = "image/png",
                            imageBase64 = Convert.ToBase64String(png),
                            bytes = png.Length
                        }));
                        return 0;
                    }
                }
            }
        }

        output.WriteLine(Json.Serialize(new { seq = seq, kind = "empty", text = "", bytes = 0 }));
        return 0;
    }

    private static T RetryClipboard<T>(Func<T> operation, Func<bool> desktopAvailable)
    {
        const int MaxAttempts = 10, PauseMs = 50;
        const int CannotOpenClipboard = unchecked((int)0x800401D0);
        for (int attempt = 1; ; attempt++)
        {
            if (!desktopAvailable()) throw new OperationCanceledException();
            try { return operation(); }
            catch (ExternalException error)
            {
                if (error.ErrorCode != CannotOpenClipboard || attempt >= MaxAttempts) throw;
                Thread.Sleep(PauseMs);
            }
        }
    }

    private static byte[] ReadCapped(Stream input, int maxBytes)
    {
        using (var ms = new MemoryStream())
        {
            byte[] buf = new byte[16384];
            int read;
            while ((read = input.Read(buf, 0, buf.Length)) > 0)
            {
                if (ms.Length + read > maxBytes)
                {
                    return null;
                }
                ms.Write(buf, 0, read);
            }
            return ms.ToArray();
        }
    }

    private static int HandleClipboardSetText(Stream input, TextWriter output, Func<bool> desktopAvailable)
    {
        if (!Environment.UserInteractive || !desktopAvailable()) return 3;
        byte[] raw = ReadCapped(input, MaxClipboardTextBytes);
        if (raw == null) return 4;
        string value = new UTF8Encoding(false, true).GetString(raw);
        RetryClipboard(() => {
            if (value.Length == 0) Clipboard.Clear();
            else Clipboard.SetDataObject(new DataObject(DataFormats.UnicodeText, value), true, 0, 0);
            return true;
        }, desktopAvailable);
        uint seq = Native.GetClipboardSequenceNumber();
        output.WriteLine(Json.Serialize(new { ok = true, seq = seq, kind = "text", bytes = raw.Length }));
        return 0;
    }

    private static int HandleClipboardSetImage(Stream input, TextWriter output, Func<bool> desktopAvailable)
    {
        if (!Environment.UserInteractive || !desktopAvailable()) return 3;
        byte[] raw = ReadCapped(input, MaxClipboardImageBytes);
        if (raw == null || raw.Length < PngSignature.Length) return 4;
        for (int i = 0; i < PngSignature.Length; i++)
        {
            if (raw[i] != PngSignature[i]) return 4;
        }
        using (var ms = new MemoryStream(raw))
        using (Image img = Image.FromStream(ms))
        {
            RetryClipboard(() => {
                Clipboard.SetDataObject(new DataObject(DataFormats.Bitmap, img), true, 0, 0);
                return true;
            }, desktopAvailable);
        }
        uint seq = Native.GetClipboardSequenceNumber();
        output.WriteLine(Json.Serialize(new { ok = true, seq = seq, kind = "image", bytes = raw.Length }));
        return 0;
    }

    private static int HandleScreenshot(string monitorArg, Stream output, Func<bool> desktopAvailable)
    {
        if (!Environment.UserInteractive || !desktopAvailable()) return 3;
        int display;
        if (!Int32.TryParse(monitorArg, out display)) return 4;
        Rectangle rect;
        if (!TryResolveMonitorBounds(display, out rect)) return 4;
        using (var bmp = new Bitmap(rect.Width, rect.Height, PixelFormat.Format32bppRgb))
        using (var capture = new DesktopCapture())
        {
            if (!desktopAvailable()) return 3;
            capture.Grab(bmp, rect, Native.InConsoleSession());
            if (!desktopAvailable()) return 3;
            bmp.Save(output, ImageFormat.Png);
            output.Flush();
        }
        return 0;
    }

    private static int HandleAudioLoopback()
    {
        if (!Environment.UserInteractive) return 3;
        return WasapiLoopback.StreamToStdout();
    }

    // After a tap, tell the phone when the focused element is a text field (PIN box, search,
    // address bar…) so it opens its keyboard by itself. UI Automation, on its own thread:
    // a slow or hung target app can never block input or capture.
    private static class TextFocus
    {
        private static readonly AutoResetEvent Wake = new AutoResetEvent(false);
        private static Thread worker;

        internal static void Probe()
        {
            if (!protoV2) return;
            lock (Wake)
            {
                if (worker == null)
                {
                    worker = new Thread(Run) { IsBackground = true, Name = "text-focus" };
                    worker.SetApartmentState(ApartmentState.MTA);
                    worker.Start();
                }
            }
            Wake.Set();
        }

        private static void Run()
        {
            while (!Stop.WaitOne(0))
            {
                if (!Wake.WaitOne(1000)) continue;
                Thread.Sleep(300); // let the target take focus first
                try
                {
                    if (Native.SecureDesktopMode)
                    {
                        bool ordinary;
                        if (!Native.AttachSecureInputDesktop(out ordinary)) continue;
                    }
                    if (Editable()) EmitControlEvent(new { type = "text-focus" });
                }
                catch (Exception) { }
            }
        }

        private static bool Editable()
        {
            var element = System.Windows.Automation.AutomationElement.FocusedElement;
            if (element == null) return false;
            var current = element.Current;
            if (current.IsPassword) return true;
            var kind = current.ControlType;
            object pattern;
            bool writableValue = element.TryGetCurrentPattern(System.Windows.Automation.ValuePattern.Pattern, out pattern) &&
                !((System.Windows.Automation.ValuePattern)pattern).Current.IsReadOnly;
            if (kind == System.Windows.Automation.ControlType.Edit) return true;
            if (kind == System.Windows.Automation.ControlType.Document || kind == System.Windows.Automation.ControlType.ComboBox)
                return writableValue;
            return false;
        }
    }

    private static void EmitControlEvent(object payload)
    {
        if (!protoV2 || stdoutStream == null || Stop.WaitOne(0)) return;
        try
        {
            byte[] jsonBytes = Encoding.UTF8.GetBytes(Json.Serialize(payload));
            lock (StreamLock)
            {
                if (Stop.WaitOne(0)) return;
                WriteInt(stdoutStream, -2);
                WriteInt(stdoutStream, jsonBytes.Length);
                stdoutStream.Write(jsonBytes, 0, jsonBytes.Length);
                stdoutStream.Flush();
            }
        }
        catch { }
    }

    private static void StartClipboardWatcher(Func<bool> canWatch)
    {
        new Thread(() => WatchClipboard(canWatch)) { IsBackground = true, Name = "clipboard-watch" }.Start();
    }

    private static void WatchClipboard(Func<bool> canWatch)
    {
        uint? lastSeq = null;
        while (!Stop.WaitOne(350))
        {
            if (!canWatch()) { lastSeq = null; continue; }
            uint seq = Native.GetClipboardSequenceNumber();
            if (lastSeq != seq && canWatch())
            {
                lastSeq = seq;
                EmitControlEvent(new { type = "clipboard-changed", seq = seq });
            }
        }
    }

    private static void StartIndicatorOnce()
    {
        if (Interlocked.Exchange(ref indicatorStarted, 1) == 0)
        {
            Thread indicator = new Thread(ShowIndicator) { IsBackground = true, Name = "stop-indicator-supervisor" };
            indicator.SetApartmentState(ApartmentState.MTA);
            indicator.Start();
        }
    }

    // Each desktop gets its own short-lived STA thread: WinForms creates a parking window on
    // the thread's desktop, so reusing one STA thread across Default -> Winlogon fails with ERROR_BUSY (170).
    private static void ShowIndicator()
    {
        if (!Native.SecureDesktopMode)
        {
            RunIndicatorOnStaThread();
            return;
        }
        while (!Stop.WaitOne(0))
        {
            int outcome = RunIndicatorOnStaThread();
            if (outcome < 0) return;
            if (Stop.WaitOne(outcome == 0 ? 200 : 50)) return;
        }
    }

    // Returns -1 to stop supervising, 0 when attach was not ready yet, 1 after a banner closed on desktop change.
    private static int RunIndicatorOnStaThread()
    {
        int outcome = 0;
        IntPtr desktop = IntPtr.Zero;
        var worker = new Thread(delegate()
        {
            try
            {
                bool ordinary;
                if (Native.SecureDesktopMode && !Native.AttachSecureInputDesktop(out ordinary))
                {
                    outcome = (ordinary || !Native.InConsoleSession()) ? -1 : 0;
                    return;
                }
                Native.SetThreadDpiAwarenessContext(Native.PerMonitorV2);
                Rectangle currentBounds;
                lock (StateLock) currentBounds = bounds;
                using (var banner = new Indicator(currentBounds, Stop, Native.SecureDesktopMode ? (Func<bool>)Native.InputAllowed : null))
                {
                    Native.MarkStopBar(banner.Handle);
                    Application.Run(banner);
                }
                outcome = 1;
            }
            catch (Exception error)
            {
                Native.LogInputFailure("Stop indicator failed: " + error.GetType().Name);
            }
            finally { desktop = Native.AttachedDesktopHandle; }
        }) { IsBackground = true, Name = "stop-indicator" };
        worker.SetApartmentState(ApartmentState.STA);
        worker.Start();
        worker.Join();
        // Windows can release this handle once the form thread no longer uses its desktop.
        if (desktop != IntPtr.Zero) Native.CloseDesktop(desktop);
        return outcome;
    }

    private static void SetPrivacyMode(bool enabled)
    {
        if (!enabled)
        {
            HidePrivacyCurtain();
            ReportPrivacy(false, true);
            return;
        }
        if (privacyCurtain != null)
        {
            ReportPrivacy(true, true);
            return;
        }
        var ready = new ManualResetEvent(false);
        bool supported = false;
        Thread curtainThread = new Thread(delegate()
        {
            try
            {
                var form = new PrivacyCurtain(Stop);
                form.HandleCreated += delegate
                {
                    supported = Native.SetWindowDisplayAffinity(form.Handle, 0x00000011);
                };
                form.Shown += delegate
                {
                    if (!supported)
                    {
                        form.Close();
                    }
                    else
                    {
                        privacyCurtain = form;
                        Native.RaiseStopBars();
                    }
                    ready.Set();
                };
                if (!form.IsDisposed) Application.Run(form);
            }
            catch
            {
                ready.Set();
            }
            finally
            {
                privacyCurtain = null;
            }
        }) { IsBackground = true };
        curtainThread.SetApartmentState(ApartmentState.STA);
        curtainThread.Start();
        ready.WaitOne(2000);
        ReportPrivacy(supported, supported);
    }

    private static void ReportPrivacy(bool active, bool supported)
    {
        // Only a fixed status marker, read by the parent process; no content is logged.
        Console.Error.WriteLine(active ? "PS_PRIVACY_ON" : "PS_PRIVACY_OFF");
        EmitControlEvent(new { type = "privacy-state", active = active, supported = supported });
    }

    private static void StopFromLaptop()
    {
        Interlocked.Exchange(ref locallyStopped, 1);
        Stop.Set();
    }

    private static void HidePrivacyCurtain()
    {
        var form = privacyCurtain;
        privacyCurtain = null;
        if (form != null && !form.IsDisposed)
        {
            try { form.BeginInvoke((MethodInvoker)delegate { form.Close(); }); } catch { }
        }
    }

    private static void ShowChatMessage(string text)
    {
        if (String.IsNullOrEmpty(text)) return;
        var existing = chatBanner;
        if (existing != null && !existing.IsDisposed)
        {
            try { existing.BeginInvoke((MethodInvoker)delegate { existing.SetIncoming(text); }); return; }
            catch { }
        }
        Thread thread = new Thread(delegate()
        {
            try
            {
                Rectangle currentBounds;
                lock (StateLock) currentBounds = bounds;
                var form = new ChatBanner(Stop, text, delegate(string reply)
                {
                    EmitControlEvent(new { type = "chat", from = "laptop", text = reply });
                });
                form.StartPosition = FormStartPosition.Manual;
                form.Location = new Point(currentBounds.Right - form.Width - 15, currentBounds.Top + 56);
                chatBanner = form;
                Application.Run(form);
            }
            catch { }
            finally { chatBanner = null; }
        }) { IsBackground = true };
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
    }

    private static void CloseChatBanner()
    {
        var form = chatBanner;
        chatBanner = null;
        if (form != null && !form.IsDisposed)
        {
            try { form.BeginInvoke((MethodInvoker)delegate { form.Close(); }); } catch { }
        }
    }

    private static void WriteInt(Stream output, int value)
    {
        byte[] bytes = { (byte)(value >> 24), (byte)(value >> 16), (byte)(value >> 8), (byte)value };
        output.Write(bytes, 0, bytes.Length);
    }

    private static bool Capture(Stream output, bool localCursor, bool waitForOrdinaryCapture = false)
    {
        int[] maxWidths = { 800, 1200, 1600, 1920 };
        int[] maxHeights = { 600, 900, 1200, 1080 };
        int[] defaultFps = { 8, 12, 20, 24 };
        long[] jpegQualities = { 50L, 62L, 75L, 82L };
        ImageCodecInfo codec = ImageCodecInfo.GetImageEncoders().First(item => item.FormatID == ImageFormat.Jpeg.Guid);

        while (!Stop.WaitOne(0))
        {
            Rectangle activeBounds;
            int activeQuality;
            int activeFpsOverride;
            lock (StateLock)
            {
                activeBounds = bounds;
                activeQuality = Math.Max(0, Math.Min(3, currentQuality));
                activeFpsOverride = currentFpsOverride;
                configChanged = false;
            }

            int maxWidth = maxWidths[activeQuality];
            int maxHeight = maxHeights[activeQuality];
            int fps = activeFpsOverride >= 4 && activeFpsOverride <= 30 ? activeFpsOverride : defaultFps[activeQuality];
            long jpeg = jpegQualities[activeQuality];

            double scale = Math.Min(1.0, Math.Min((double)maxWidth / activeBounds.Width, (double)maxHeight / activeBounds.Height));
            int width = Math.Max(1, (int)(activeBounds.Width * scale));
            int height = Math.Max(1, (int)(activeBounds.Height * scale));

            using (var source = new DesktopCapture())
            using (var raw = new Bitmap(activeBounds.Width, activeBounds.Height, PixelFormat.Format32bppRgb))
            using (var scaled = new Bitmap(width, height, PixelFormat.Format24bppRgb))
            using (Graphics resize = Graphics.FromImage(scaled))
            using (var setting = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, jpeg))
            using (var parameters = new EncoderParameters(1))
            using (var packet = new MemoryStream())
            using (var detail = new DetailFrame())
            using (var detailSetting = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, Math.Max(jpeg, StreamView.DetailJpegQuality)))
            using (var detailParameters = new EncoderParameters(1))
            {
                parameters.Param[0] = setting;
                detailParameters.Param[0] = detailSetting;
                Rectangle sentCrop = Rectangle.Empty;
                resize.InterpolationMode = activeQuality >= 2 ? InterpolationMode.Bilinear : InterpolationMode.Low;
                byte[] previous = null;
                Point? renderedCursor = null;
                Stopwatch monitorCheck = Stopwatch.StartNew();
                string capturedDesktop = Native.AttachedDesktopName;
                Stopwatch lastSent = Stopwatch.StartNew();

                while (!Stop.WaitOne(0))
                {
                    bool restartLoop;
                    lock (StateLock) restartLoop = configChanged;
                    if (restartLoop) break;

                    var frameTime = Stopwatch.StartNew();
                    bool ready;
                    if (Native.SecureDesktopMode)
                    {
                        if (!Native.InConsoleSession()) return false;
                        bool ordinary;
                        ready = AttachSecureDesktopWithRetry(out ordinary);
                        if (ordinary) return true;
                        if (ready && !Native.SameDesktop(capturedDesktop, Native.AttachedDesktopName))
                        {
                            source.Reset();
                            previous = null;
                            int mon;
                            lock (StateLock) mon = currentMonitor;
                            Rectangle switchedBounds;
                            ready = TryResolveMonitorBounds(mon, out switchedBounds);
                            if (ready)
                            {
                                capturedDesktop = Native.AttachedDesktopName;
                                bool changed;
                                lock (StateLock)
                                {
                                    changed = mon == currentMonitor && switchedBounds != bounds;
                                    if (changed)
                                    {
                                        bounds = switchedBounds;
                                        configChanged = true;
                                    }
                                }
                                if (changed)
                                {
                                    EmitControlEvent(new { type = "monitor-changed", monitor = mon, width = switchedBounds.Width, height = switchedBounds.Height });
                                    break;
                                }
                            }
                        }
                    }
                    else
                    {
                        int consoleState = Native.ConsoleState();
                        bool locked = consoleState == SessionService.ConsoleLocked;
                        ready = !locked && Native.OnOrdinaryDesktop();
                        // Winlogon may deny the user helper permission to read its name.
                        // Detect that switch for UAC, independently of the WTS lock flag.
                        bool secureDesktopSwitch = !waitForOrdinaryCapture && !ready && consoleState == SessionService.ConsoleUnlocked;
                        if (watchLockTransition && (locked || secureDesktopSwitch))
                        {
                            lockOnEnd = false; // The server keeps the setting for the next helper.
                            Stop.Set();
                            lock (StreamLock)
                            {
                                WriteInt(output, 0);
                                WriteInt(output, -5);
                                output.Flush();
                            }
                            return false;
                        }
                    }
                    if (ready && monitorCheck.ElapsedMilliseconds >= 1000)
                    {
                        bool changed;
                        ready = RefreshCaptureBounds(out changed);
                        monitorCheck.Restart();
                        if (changed) break;
                    }
                    if (!ready)
                    {
                        source.Reset();
                        if (Native.SecureDesktopMode && Native.ConsoleState() == SessionService.ConsoleUnlocked)
                            Native.LogInputFailure("Secure capture thread could not attach: " + Native.GetLastAttachFailure());
                        Volatile.Write(ref lastFrameDesktop, null);
                        if (!Native.SecureDesktopMode) ReleaseMouse();
                        lock (StreamLock)
                        {
                            WriteInt(output, 0);
                            output.Flush();
                        }
                        previous = null;
                        Stop.WaitOne(1000);
                        continue;
                    }
                    bool ordinaryDesktop = !Native.SecureDesktopMode || Native.SameDesktop(capturedDesktop, "Default");
                    bool allowDxgi = ordinaryDesktop && Native.InConsoleSession() && privacyCurtain == null;
                    CaptureUpdate update;
                    try { update = source.Grab(raw, activeBounds, allowDxgi); }
                    catch (System.ComponentModel.Win32Exception)
                    {
                        if (!Native.SecureDesktopMode && Native.InputAllowed()) throw;
                        Stop.WaitOne(100); // desktop switch in progress (lock/unlock)
                        continue;
                    }
                    if (!Native.InputAllowed())
                    {
                        source.Reset();
                        previous = null;
                        continue;
                    }
                    waitForOrdinaryCapture = false;

                    bool sendCursorSeed = localCursor && previous == null;
                    Point seedPointer = Point.Empty;
                    bool seedInside = false;
                    if (sendCursorSeed)
                    {
                        seedInside = Native.GetCursorPos(out seedPointer) && activeBounds.Contains(seedPointer);
                    }
                    Point? cursor = null;
                    if (!localCursor && source.DrawCursor)
                    {
                        Point pointer;
                        if (Native.GetCursorPos(out pointer) && activeBounds.Contains(pointer))
                            cursor = new Point(pointer.X - activeBounds.Left, pointer.Y - activeBounds.Top);
                    }

                    // Only a phone that reads frame-region events (protocol v2) gets a zoomed part.
                    RectangleF? view;
                    lock (StateLock) view = protoV2 ? currentView : null;
                    Rectangle crop = view.HasValue ? StreamView.Crop(activeBounds.Size, view.Value) : Rectangle.Empty;
                    bool regionChanged = crop != sentCrop || (previous == null && !crop.IsEmpty);

                    byte[] frame = previous;
                    if (previous == null || regionChanged || update == CaptureUpdate.Updated || cursor != renderedCursor)
                    {
                        packet.SetLength(0);
                        if (crop.IsEmpty)
                        {
                            resize.DrawImage(raw, new Rectangle(0, 0, width, height));
                            if (cursor.HasValue)
                            {
                                Point tip = cursor.Value;
                                Cursors.Arrow.DrawStretched(resize, new Rectangle(
                                    (int)(tip.X * scale), (int)(tip.Y * scale),
                                    Math.Max(1, (int)(18 * scale)), Math.Max(1, (int)(22 * scale))));
                            }
                            scaled.Save(packet, codec, parameters);
                        }
                        else
                        {
                            detail.Render(raw, crop, StreamView.Output(crop, scaled.Size), cursor)
                                .Save(packet, codec, detailParameters);
                        }
                        frame = packet.ToArray();
                        renderedCursor = cursor;
                    }
                    if ((previous == null || regionChanged || lastSent.ElapsedMilliseconds >= 1100 ||
                        (!Object.ReferenceEquals(frame, previous) && !previous.SequenceEqual(frame))) && Native.InputAllowed())
                    {
                        lock (StreamLock)
                        {
                            if (sendCursorSeed)
                            {
                                WriteInt(output, -1);
                                WriteInt(output, seedInside ? seedPointer.X - activeBounds.Left : -1);
                                WriteInt(output, seedInside ? seedPointer.Y - activeBounds.Top : -1);
                                WriteInt(output, activeBounds.Width);
                                WriteInt(output, activeBounds.Height);
                            }
                            // The phone places the next frame by this region; width 0 is the whole monitor.
                            if (regionChanged) EmitControlEvent(new {
                                type = "frame-region", x = crop.X, y = crop.Y, width = crop.Width, height = crop.Height,
                                desktopWidth = activeBounds.Width, desktopHeight = activeBounds.Height });
                            WriteInt(output, frame.Length);
                            output.Write(frame, 0, frame.Length);
                            Volatile.Write(ref lastFrameDesktop, Native.AttachedDesktopName);
                            output.Flush();
                        }
                        previous = frame;
                        sentCrop = crop;
                        lastSent.Restart();
                    }
                    Stop.WaitOne(Math.Max(1, 1000 / fps - (int)frameTime.ElapsedMilliseconds));
                }
            }
        }
        return false;
    }

    private static bool RefreshCaptureBounds(out bool changed)
    {
        int monitor;
        lock (StateLock) monitor = currentMonitor;
        Rectangle updated;
        changed = false;
        if (!TryResolveMonitorBounds(monitor, out updated)) return false;
        lock (StateLock)
        {
            if (monitor == currentMonitor && updated != bounds)
            {
                bounds = updated;
                configChanged = true;
                changed = true;
            }
        }
        if (changed)
            EmitControlEvent(new { type = "monitor-changed", monitor = monitor, width = updated.Width, height = updated.Height });
        return true;
    }

    private static void HandleControlMessage(Dictionary<string, object> control)
    {
        string cmd = control.ContainsKey("control") ? Convert.ToString(control["control"]) : "";
        // The lock-screen helper takes only view controls; the full-desktop helper serves
        // the whole control session, so it takes every control a user helper takes.
        if (Native.SecureDesktopMode && !Native.FollowAllDesktops && cmd != "monitor" && cmd != "quality" && cmd != "view") return;
        if (cmd == "watch-clipboard" && Native.FollowAllDesktops && control.ContainsKey("enabled"))
        {
            watchRelayClipboard = Convert.ToBoolean(control["enabled"]);
            return;
        }
        if (cmd == "release-input")
        {
            ReleaseMouse();
            return;
        }
        if (cmd == "show-indicator")
        {
            StartIndicatorOnce();
            return;
        }
        if (cmd == "monitor" && control.ContainsKey("monitor"))
        {
            int mon = Convert.ToInt32(control["monitor"]);
            Rectangle nextBounds;
            if (TryResolveMonitorBounds(mon, out nextBounds))
            {
                lock (StateLock)
                {
                    currentMonitor = mon;
                    currentView = null; // A zoom on one monitor means nothing on another.
                    bounds = nextBounds;
                    configChanged = true;
                }
                EmitControlEvent(new { type = "monitor-changed", monitor = mon, width = nextBounds.Width, height = nextBounds.Height });
            }
            return;
        }
        if (cmd == "view")
        {
            RectangleF? next = null;
            try
            {
                if (control.ContainsKey("x") && control.ContainsKey("y") && control.ContainsKey("width") && control.ContainsKey("height"))
                    next = StreamView.Parse(Convert.ToDouble(control["x"]), Convert.ToDouble(control["y"]),
                        Convert.ToDouble(control["width"]), Convert.ToDouble(control["height"]));
            }
            catch (FormatException) { }
            catch (InvalidCastException) { }
            lock (StateLock) currentView = next;
            return;
        }
        if (cmd == "quality")
        {
            lock (StateLock)
            {
                if (control.ContainsKey("quality"))
                {
                    int q = Convert.ToInt32(control["quality"]);
                    if (q >= 0 && q <= 3) currentQuality = q;
                }
                if (control.ContainsKey("fps"))
                {
                    int f = Convert.ToInt32(control["fps"]);
                    currentFpsOverride = (f >= 4 && f <= 30) ? f : 0;
                }
                configChanged = true;
            }
            return;
        }
        if (cmd == "privacy" && control.ContainsKey("enabled"))
        {
            SetPrivacyMode(Convert.ToBoolean(control["enabled"]));
            return;
        }
        if (cmd == "lock-on-end" && control.ContainsKey("enabled"))
        {
            lockOnEnd = Convert.ToBoolean(control["enabled"]);
            return;
        }
        if (cmd == "lock-now")
        {
            try { Native.LockWorkStation(); } catch { }
            return;
        }
        if (cmd == "sas")
        {
            bool ok = Native.TrySendSas();
            EmitControlEvent(new { type = "sas-result", ok = ok, fallback = "ctrl-shift-esc" });
            return;
        }
        if (cmd == "chat" && control.ContainsKey("text"))
        {
            string msg = Convert.ToString(control["text"]) ?? "";
            if (msg.Length > 500) msg = msg.Substring(0, 500);
            ShowChatMessage(msg);
        }
    }

    private const int DesktopSwitchMs = 600, DesktopRetryMs = 20, ButtonHoldMs = 30;
    // One display frame: lets the window under a fresh position see the move before the press.
    private const int MoveSettleMs = 16;
    private static readonly Stopwatch sincePress = new Stopwatch();
    private static readonly Stopwatch sinceMove = new Stopwatch();

    private static void ReadInput(Stream stream)
    {
        Native.SetThreadDpiAwarenessContext(Native.PerMonitorV2);
        using (var input = new StreamReader(stream, new UTF8Encoding(false), false, 4096, Native.SecureDesktopMode))
        {
            try
            {
                string line;
                while (!Stop.WaitOne(0) && (line = input.ReadLine()) != null)
                {
                    if (line.Length > 14000) break;
                    string trimmed = line.TrimStart();
                    if (trimmed.StartsWith("{"))
                    {
                        if (Stop.WaitOne(0)) break;
                        var control = Json.Deserialize<Dictionary<string, object>>(line);
                        if (control != null && control.ContainsKey("control"))
                        {
                            HandleControlMessage(control);
                        }
                        continue;
                    }
                    var events = Json.Deserialize<Dictionary<string, object>[]>(line);
                    lock (InputLock)
                    {
                        if (Stop.WaitOne(0)) break;
                        if (Native.SecureDesktopMode)
                        {
                            bool ordinary;
                            if (!AttachSecureDesktopWithRetry(out ordinary))
                            {
                                Native.LogInputFailure("Secure input thread could not attach: " + Native.GetLastAttachFailure());
                                continue;
                            }
                            // Never apply queued input to a desktop whose frame has not been sent.
                            if (!Native.SameDesktop(Native.AttachedDesktopName, Volatile.Read(ref lastFrameDesktop)))
                                continue;
                        }
                        else if (!Native.InputAllowed()) continue;
                        foreach (var item in events)
                        {
                            if (Stop.WaitOne(0)) break;
                            Apply(item);
                        }
                    }
                }
            }
            catch { }
            finally
            {
                ReleaseMouse();
                Stop.Set();
            }
        }
    }

    // Windows has no usable input desktop for a moment while a UAC prompt opens or closes.
    // Waiting that moment out keeps both capture frames and clicks; giving up at once would
    // either blank the phone screen (dropping input) or lose the click silently.
    private static bool AttachSecureDesktopWithRetry(out bool ordinary)
    {
        var waiting = Stopwatch.StartNew();
        while (true)
        {
            if (Native.AttachSecureInputDesktop(out ordinary)) return true;
            if (ordinary || !Native.InConsoleSession() ||
                waiting.ElapsedMilliseconds >= DesktopSwitchMs || Stop.WaitOne(DesktopRetryMs))
                return false;
        }
    }

    // A tap arrives as a move and a press together. Browsers and Electron apps hit-test the
    // press against the last mouse move they handled, so a press right behind the move can
    // land on the previous spot or nowhere.
    private static void SettleAfterMove()
    {
        if (!sinceMove.IsRunning) return;
        long remaining = MoveSettleMs - sinceMove.ElapsedMilliseconds;
        if (remaining > 0) Thread.Sleep((int)remaining);
    }

    // A press and release in the same instant is missed by programs that sample the button state.
    private static void HoldButton()
    {
        long remaining = ButtonHoldMs - sincePress.ElapsedMilliseconds;
        if (remaining > 0) Thread.Sleep((int)remaining);
    }

    internal static int MapCoordinate(double normalized, int origin, int size)
    {
        return origin + (int)Math.Round(Math.Max(0, Math.Min(1, normalized)) * (size - 1), MidpointRounding.AwayFromZero);
    }

    private static void Apply(Dictionary<string, object> item)
    {
        if (item == null || !item.ContainsKey("op")) return;
        string op = item["op"] as string;
        if (op == null) return;
        Rectangle currentBounds;
        lock (StateLock) currentBounds = bounds;
        switch (op)
        {
            case "move":
                int x = MapCoordinate(Convert.ToDouble(item["x"]), currentBounds.Left, currentBounds.Width);
                int y = MapCoordinate(Convert.ToDouble(item["y"]), currentBounds.Top, currentBounds.Height);
                if (Native.InputAllowed())
                {
                    Native.MoveTo(x, y);
                    sinceMove.Restart();
                }
                break;
            case "left-down": SettleAfterMove(); left = true; Native.Mouse(0x0002, 0); sincePress.Restart(); break;
            case "left-up": HoldButton(); left = false; Native.Mouse(0x0004, 0); TextFocus.Probe(); break;
            case "right-down": SettleAfterMove(); right = true; Native.Mouse(0x0008, 0); sincePress.Restart(); break;
            case "right-up": HoldButton(); right = false; Native.Mouse(0x0010, 0); break;
            case "wheel":
                int vertical = Convert.ToInt32(item["delta"]);
                if (vertical != 0) Native.Mouse(0x0800, vertical * 120);
                object deltaX;
                item.TryGetValue("deltaX", out deltaX);
                int horizontal = Convert.ToInt32(deltaX);
                if (horizontal != 0) Native.Mouse(0x1000, horizontal * 120);
                break;
            case "key": Native.Chord(Convert.ToInt32(item["key"]), Convert.ToInt32(item["mod"])); break;
            case "text":
                string text = item["text"] as string;
                if (!String.IsNullOrEmpty(text)) Native.Type(text);
                break;
        }
    }

    private static void ReleaseMouse()
    {
        lock (InputLock)
        {
            if (Native.SecureDesktopMode && !Native.InputAllowed()) { left = right = false; return; }
            if (left) { Native.Mouse(0x0004, 0); left = false; }
            if (right) { Native.Mouse(0x0010, 0); right = false; }
        }
    }

    private sealed class Indicator : Form
    {
        private static readonly Size OpenSize = new Size(298, 38), FoldedSize = new Size(72, 5);
        private static readonly Color OpenColor = Color.FromArgb(29, 42, 34), FoldedColor = Color.FromArgb(216, 249, 154);
        private readonly System.Windows.Forms.Timer timer;
        private readonly Rectangle screen;
        private readonly StopBarFold fold = new StopBarFold(DateTime.UtcNow);
        protected override bool ShowWithoutActivation { get { return true; } }
        protected override CreateParams CreateParams
        {
            get { var value = base.CreateParams; value.ExStyle |= 0x08000000; return value; }
        }
        internal Indicator(Rectangle screen, ManualResetEvent stop, Func<bool> desktopStillActive)
        {
            this.screen = screen;
            StartPosition = FormStartPosition.Manual;
            TopMost = true;
            ShowInTaskbar = false;
            FormBorderStyle = FormBorderStyle.None;
            ForeColor = Color.White;
            var status = new Label { Text = "Remote control active", Left = 9, Top = 8, Width = 220, Height = 24 };
            var cancel = new Button { Text = "Stop", Left = 233, Top = 4, Width = 59, Height = 29, FlatStyle = FlatStyle.Flat };
            cancel.Click += delegate { StopFromLaptop(); Close(); };
            Controls.Add(status);
            Controls.Add(cancel);
            Lay(true);
            timer = new System.Windows.Forms.Timer { Interval = 200 };
            timer.Tick += delegate
            {
                if (stop.WaitOne(0) || (desktopStillActive != null && !desktopStillActive())) { Close(); return; }
                bool wasOpen = fold.Open;
                bool open = fold.Update(Bounds.Contains(Cursor.Position), DateTime.UtcNow);
                if (open != wasOpen) Lay(open);
            };
            timer.Start();
        }

        /// <summary>The middle of the top edge, away from the window buttons in both corners.</summary>
        private void Lay(bool open)
        {
            Size size = open ? OpenSize : FoldedSize;
            BackColor = open ? OpenColor : FoldedColor;
            foreach (Control control in Controls) control.Visible = open;
            SetBounds(screen.Left + (screen.Width - size.Width) / 2, screen.Top, size.Width, size.Height);
        }
        protected override void Dispose(bool disposing)
        {
            if (disposing && timer != null) timer.Dispose();
            base.Dispose(disposing);
        }
    }

    private sealed class PrivacyCurtain : Form
    {
        private readonly System.Windows.Forms.Timer timer;
        protected override bool ShowWithoutActivation { get { return true; } }
        protected override CreateParams CreateParams
        {
            get
            {
                var cp = base.CreateParams;
                // WS_EX_NOACTIVATE (0x08000000) | WS_EX_TRANSPARENT (0x20) | WS_EX_LAYERED (0x80000) | WS_EX_TOOLWINDOW (0x80)
                cp.ExStyle |= 0x080800A0;
                return cp;
            }
        }
        internal PrivacyCurtain(ManualResetEvent stop)
        {
            TopMost = true;
            ShowInTaskbar = false;
            FormBorderStyle = FormBorderStyle.None;
            BackColor = Color.Black;
            StartPosition = FormStartPosition.Manual;
            Rectangle vs = SystemInformation.VirtualScreen;
            Location = vs.Location;
            Size = vs.Size;
            var notice = new Label
            {
                Text = "Private Remote Control • Privacy mode active (click Stop bar to end)",
                ForeColor = Color.FromArgb(140, 160, 145),
                AutoSize = true,
                Font = new Font("Segoe UI", 12F, FontStyle.Regular)
            };
            notice.Location = new Point(24, 24);
            Controls.Add(notice);
            timer = new System.Windows.Forms.Timer { Interval = 200 };
            timer.Tick += delegate { if (stop.WaitOne(0)) Close(); };
            timer.Start();
        }
        protected override void Dispose(bool disposing)
        {
            if (disposing && timer != null) timer.Dispose();
            base.Dispose(disposing);
        }
    }

    private sealed class ChatBanner : Form
    {
        private readonly System.Windows.Forms.Timer timer;
        private readonly Label messageLabel;
        private readonly TextBox replyBox;
        protected override bool ShowWithoutActivation { get { return true; } }
        internal ChatBanner(ManualResetEvent stop, string initialText, Action<string> onReply)
        {
            TopMost = true;
            ShowInTaskbar = false;
            FormBorderStyle = FormBorderStyle.FixedToolWindow;
            Text = "Private Remote Control • Chat";
            ClientSize = new Size(320, 108);
            BackColor = Color.FromArgb(24, 33, 27);
            ForeColor = Color.White;
            messageLabel = new Label
            {
                Text = initialText,
                Left = 10,
                Top = 8,
                Width = 300,
                Height = 52,
                ForeColor = Color.White
            };
            replyBox = new TextBox { Left = 10, Top = 68, Width = 225, Height = 26 };
            var sendBtn = new Button { Text = "Send", Left = 242, Top = 66, Width = 68, Height = 28, FlatStyle = FlatStyle.Flat };
            sendBtn.Click += delegate
            {
                string reply = replyBox.Text.Trim();
                if (reply.Length > 0)
                {
                    if (reply.Length > 500) reply = reply.Substring(0, 500);
                    replyBox.Text = "";
                    onReply(reply);
                }
            };
            Controls.Add(messageLabel);
            Controls.Add(replyBox);
            Controls.Add(sendBtn);
            timer = new System.Windows.Forms.Timer { Interval = 250 };
            timer.Tick += delegate { if (stop.WaitOne(0)) Close(); };
            timer.Start();
        }
        internal void SetIncoming(string text)
        {
            messageLabel.Text = text;
        }
        protected override void Dispose(bool disposing)
        {
            if (disposing && timer != null) timer.Dispose();
            base.Dispose(disposing);
        }
    }

    internal static class WasapiLoopback
    {
        private const int SharedMode = 0;
        private const uint LoopbackFlag = 0x00020000u;
        // Auto-convert to 16-bit PCM with the default-quality resampler for virtual process loopback.
        private const uint ProcessLoopbackFlags = LoopbackFlag | 0x80000000u | 0x08000000u;
        internal const uint SilentBufferFlag = 0x2u;
        private const ushort FormatPcm = 1;
        private const ushort FormatIeeeFloat = 3;
        private const ushort FormatExtensible = 0xFFFE;
        // Standard mixer rate used when no physical render endpoint is active.
        private const int DefaultSampleRate = 48000;
        private const int MinSampleRate = 8000;
        private const int MaxSampleRate = 192000;
        private const int StereoChannels = 2;
        private const int OutputBitsPerSample = 16;
        // 200 ms shared ring buffer absorbs scheduler jitter without adding playback lag.
        private const long BufferDuration100Ns = 2000000;
        // Bounded below desktop.mjs's 6 s startup deadline so fallback still has room to run.
        private const int ActivationTimeoutMs = 2500;
        private const short PropVariantBlobTag = 65;
        private const int ProcessLoopbackActivationKind = 1;
        private const int ExcludeTargetProcessTree = 1;
        private const string ProcessLoopbackPath = @"VAD\Process_Loopback";

        private static readonly Guid SubtypePcm = new Guid("00000001-0000-0010-8000-00aa00389b71");
        private static readonly Guid SubtypeIeeeFloat = new Guid("00000003-0000-0010-8000-00aa00389b71");

        internal delegate bool LoopbackOpener(out IAudioClient client, out int sampleRate, out int inChannels, out bool isFloat);

        [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
        private class MMDeviceEnumeratorCom { }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("A95664D2-9614-4F35-A746-DE8DB63617E6")]
        internal interface IMMDeviceEnumerator
        {
            [PreserveSig] int EnumAudioEndpoints(int dataFlow, int dwStateMask, out IntPtr ppDevices);
            [PreserveSig] int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice ppEndpoint);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("D666063F-1587-4E43-81F1-B948E807363F")]
        internal interface IMMDevice
        {
            [PreserveSig] int Activate(ref Guid iid, int dwClsCtx, IntPtr pActivationParams, [MarshalAs(UnmanagedType.IUnknown)] out object ppInterface);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2")]
        internal interface IAudioClient
        {
            [PreserveSig] int Initialize(int shareMode, uint streamFlags, long hnsBufferDuration, long hnsPeriodicity, IntPtr pFormat, ref Guid audioSessionGuid);
            [PreserveSig] int GetBufferSize(out uint pNumBufferFrames);
            [PreserveSig] int GetStreamLatency(out long phnsLatency);
            [PreserveSig] int GetCurrentPadding(out uint pNumPaddingFrames);
            [PreserveSig] int IsFormatSupported(int shareMode, IntPtr pFormat, out IntPtr ppClosestMatch);
            [PreserveSig] int GetMixFormat(out IntPtr ppDeviceFormat);
            [PreserveSig] int GetDevicePeriod(out long phnsDefaultDevicePeriod, out long phnsMinimumDevicePeriod);
            [PreserveSig] int Start();
            [PreserveSig] int Stop();
            [PreserveSig] int Reset();
            [PreserveSig] int SetEventHandle(IntPtr eventHandle);
            [PreserveSig] int GetService(ref Guid riid, [MarshalAs(UnmanagedType.IUnknown)] out object ppv);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317")]
        internal interface IAudioCaptureClient
        {
            [PreserveSig] int GetBuffer(out IntPtr ppData, out uint pNumFramesToRead, out uint pdwFlags, out ulong pu64DevicePosition, out ulong pu64QPCPosition);
            [PreserveSig] int ReleaseBuffer(uint numFramesRead);
            [PreserveSig] int GetNextPacketSize(out uint pNumFramesInNextPacket);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90")]
        internal interface IAgileMarker { }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("72A22D78-CDE4-431D-B8CC-843A71199B6D")]
        internal interface IAsyncActivation
        {
            [PreserveSig] int GetResult(out int status, [MarshalAs(UnmanagedType.IUnknown)] out object instance);
        }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("41D949AB-9862-444A-80F6-C261334DA5EB")]
        internal interface IActivationCallback
        {
            [PreserveSig] int Completed(IAsyncActivation operation);
        }

        [DllImport("mmdevapi.dll", CharSet = CharSet.Unicode, ExactSpelling = true)]
        private static extern int ActivateAudioInterfaceAsync(string devicePath, ref Guid interfaceId,
            IntPtr activationParams, IActivationCallback callback, out IAsyncActivation operation);

        private sealed class ActivationWaiter : IActivationCallback, IAgileMarker
        {
            private readonly ManualResetEvent gate = new ManualResetEvent(false);
            private int state; // 0 = waiting, 1 = caller timed out, 2 = callback finished
            internal int Status = -1;
            internal object Instance;

            public int Completed(IAsyncActivation operation)
            {
                object activated = null;
                int hr;
                try { operation.GetResult(out hr, out activated); }
                catch (Exception ex) { hr = Marshal.GetHRForException(ex); }

                if (Interlocked.CompareExchange(ref this.state, 2, 0) == 0)
                {
                    this.Status = hr;
                    this.Instance = activated;
                    try { this.gate.Set(); } catch { }
                }
                else
                {
                    if (activated != null && Marshal.IsComObject(activated)) Marshal.ReleaseComObject(activated);
                    this.gate.Close();
                }
                return 0;
            }

            internal bool Wait(int timeoutMs)
            {
                if (this.gate.WaitOne(timeoutMs))
                {
                    this.gate.Close();
                    return true;
                }
                if (Interlocked.CompareExchange(ref this.state, 1, 0) == 2)
                {
                    this.gate.Close();
                    return true;
                }
                return false;
            }
        }

        internal static int RunOnMta(Func<int> work)
        {
            if (Thread.CurrentThread.GetApartmentState() == ApartmentState.MTA) return work();
            int result = 5;
            Exception failure = null;
            var worker = new Thread(delegate()
            {
                try { result = work(); }
                catch (Exception ex) { failure = ex; }
            }) { IsBackground = true };
            worker.SetApartmentState(ApartmentState.MTA);
            worker.Start();
            worker.Join();
            if (failure != null) return 5;
            return result;
        }

        internal static byte[] BuildProcessLoopbackBlob(int excludedPid)
        {
            byte[] blob = new byte[12];
            Buffer.BlockCopy(BitConverter.GetBytes(ProcessLoopbackActivationKind), 0, blob, 0, 4);
            Buffer.BlockCopy(BitConverter.GetBytes(excludedPid), 0, blob, 4, 4);
            Buffer.BlockCopy(BitConverter.GetBytes(ExcludeTargetProcessTree), 0, blob, 8, 4);
            return blob;
        }

        internal static byte[] BuildPcm16WaveFormat(int sampleRate, int channels)
        {
            int blockAlign = channels * (OutputBitsPerSample / 8);
            int avgBytesPerSec = sampleRate * blockAlign;
            byte[] wfx = new byte[18];
            Buffer.BlockCopy(BitConverter.GetBytes((ushort)FormatPcm), 0, wfx, 0, 2);
            Buffer.BlockCopy(BitConverter.GetBytes((ushort)channels), 0, wfx, 2, 2);
            Buffer.BlockCopy(BitConverter.GetBytes(sampleRate), 0, wfx, 4, 4);
            Buffer.BlockCopy(BitConverter.GetBytes(avgBytesPerSec), 0, wfx, 8, 4);
            Buffer.BlockCopy(BitConverter.GetBytes((ushort)blockAlign), 0, wfx, 12, 2);
            Buffer.BlockCopy(BitConverter.GetBytes((ushort)OutputBitsPerSample), 0, wfx, 14, 2);
            return wfx;
        }

        internal static byte[] BuildStreamHeader(int sampleRate, int outChannels)
        {
            return new byte[] {
                (byte)(sampleRate >> 24), (byte)(sampleRate >> 16), (byte)(sampleRate >> 8), (byte)sampleRate,
                (byte)(outChannels >> 8), (byte)outChannels,
                0, OutputBitsPerSample
            };
        }

        internal static bool TryParseMixFormat(byte[] formatBytes, out int sampleRate, out int inChannels, out bool isFloat)
        {
            sampleRate = 0;
            inChannels = 0;
            isFloat = false;
            if (formatBytes == null || formatBytes.Length < 16) return false;

            ushort formatTag = BitConverter.ToUInt16(formatBytes, 0);
            inChannels = BitConverter.ToUInt16(formatBytes, 2);
            sampleRate = BitConverter.ToInt32(formatBytes, 4);
            ushort bitsPerSample = BitConverter.ToUInt16(formatBytes, 14);
            if (sampleRate < MinSampleRate || sampleRate > MaxSampleRate || inChannels < 1 || inChannels > 8) return false;

            if (formatTag == FormatIeeeFloat && bitsPerSample == 32) { isFloat = true; return true; }
            if (formatTag == FormatPcm && bitsPerSample == 16) { isFloat = false; return true; }
            if (formatTag == FormatExtensible && formatBytes.Length >= 40 && BitConverter.ToUInt16(formatBytes, 16) >= 22)
            {
                byte[] subBytes = new byte[16];
                Buffer.BlockCopy(formatBytes, 24, subBytes, 0, 16);
                Guid sub = new Guid(subBytes);
                if (sub == SubtypeIeeeFloat && bitsPerSample == 32) { isFloat = true; return true; }
                if (sub == SubtypePcm && bitsPerSample == 16) { isFloat = false; return true; }
            }
            return false;
        }

        internal static int ConvertPacketToPcm16(byte[] sourceBytes, int frames, int inChannels, int outChannels,
            bool isFloat, uint flags, byte[] destination)
        {
            int outBytes = frames * outChannels * 2;
            if ((flags & SilentBufferFlag) != 0 || sourceBytes == null)
            {
                Array.Clear(destination, 0, outBytes);
                return outBytes;
            }
            if (!isFloat && inChannels == outChannels)
            {
                Buffer.BlockCopy(sourceBytes, 0, destination, 0, outBytes);
                return outBytes;
            }
            int pos = 0;
            if (isFloat)
            {
                int frameStride = inChannels * 4;
                for (int f = 0; f < frames; f++)
                {
                    int baseOffset = f * frameStride;
                    for (int c = 0; c < outChannels; c++)
                    {
                        float s = BitConverter.ToSingle(sourceBytes, baseOffset + c * 4);
                        if (float.IsNaN(s)) s = 0f;
                        else if (s > 1f) s = 1f;
                        else if (s < -1f) s = -1f;
                        short v = (short)(s * 32767f);
                        destination[pos++] = (byte)(v & 0xFF);
                        destination[pos++] = (byte)((v >> 8) & 0xFF);
                    }
                }
            }
            else
            {
                int frameStride = inChannels * 2;
                for (int f = 0; f < frames; f++)
                {
                    int baseOffset = f * frameStride;
                    for (int c = 0; c < outChannels; c++)
                    {
                        int src = baseOffset + c * 2;
                        destination[pos++] = sourceBytes[src];
                        destination[pos++] = sourceBytes[src + 1];
                    }
                }
            }
            return outBytes;
        }

        internal static bool SelectCaptureSource(LoopbackOpener openProcessLoopback, LoopbackOpener openEndpointLoopback,
            out IAudioClient client, out int sampleRate, out int inChannels, out bool isFloat)
        {
            if (openProcessLoopback != null && openProcessLoopback(out client, out sampleRate, out inChannels, out isFloat))
                return true;
            if (openEndpointLoopback != null && openEndpointLoopback(out client, out sampleRate, out inChannels, out isFloat))
                return true;
            client = null;
            sampleRate = 0;
            inChannels = 0;
            isFloat = false;
            return false;
        }

        internal static int StreamToStdout()
        {
            int stopped = 0;
            var stdinWatch = new Thread(delegate()
            {
                try
                {
                    using (Stream stdin = Console.OpenStandardInput())
                    {
                        byte[] buf = new byte[16];
                        while (stdin.Read(buf, 0, buf.Length) > 0) { }
                    }
                }
                catch { }
                finally { Volatile.Write(ref stopped, 1); }
            }) { IsBackground = true };
            stdinWatch.Start();
            using (Stream output = Console.OpenStandardOutput())
                return StreamAudio(output, () => Volatile.Read(ref stopped) == 0, null);
        }

        internal static int StreamAudio(Stream output, Func<bool> captureAllowed, Action started)
        {
            return RunOnMta(() => StreamAudioCore(output, captureAllowed, started));
        }

        private static byte[] CopyMixFormatBytes(IntPtr formatPtr)
        {
            ushort tag = (ushort)Marshal.ReadInt16(formatPtr, 0);
            int length = 16;
            if (tag == FormatExtensible)
            {
                ushort extra = (ushort)Marshal.ReadInt16(formatPtr, 16);
                length = extra >= 22 ? 40 : 18;
            }
            byte[] raw = new byte[length];
            Marshal.Copy(formatPtr, raw, 0, length);
            return raw;
        }

        private static int ReadPreferredSampleRate(IMMDeviceEnumerator enumerator)
        {
            IMMDevice device = null;
            IAudioClient client = null;
            IntPtr formatPtr = IntPtr.Zero;
            try
            {
                if (enumerator == null || enumerator.GetDefaultAudioEndpoint(0, 0, out device) != 0 || device == null)
                    return DefaultSampleRate;
                Guid iid = typeof(IAudioClient).GUID;
                object obj;
                if (device.Activate(ref iid, 23, IntPtr.Zero, out obj) != 0 || obj == null)
                    return DefaultSampleRate;
                client = (IAudioClient)obj;
                if (client.GetMixFormat(out formatPtr) != 0 || formatPtr == IntPtr.Zero)
                    return DefaultSampleRate;
                int rate = Marshal.ReadInt32(formatPtr, 4);
                return rate >= MinSampleRate && rate <= MaxSampleRate ? rate : DefaultSampleRate;
            }
            catch
            {
                return DefaultSampleRate;
            }
            finally
            {
                if (formatPtr != IntPtr.Zero) Marshal.FreeCoTaskMem(formatPtr);
                if (client != null) Marshal.ReleaseComObject(client);
                if (device != null) Marshal.ReleaseComObject(device);
            }
        }

        private static bool TryInitializePcm16(IAudioClient client, int rate)
        {
            byte[] wfx = BuildPcm16WaveFormat(rate, StereoChannels);
            IntPtr wfxPtr = Marshal.AllocHGlobal(wfx.Length);
            try
            {
                Marshal.Copy(wfx, 0, wfxPtr, wfx.Length);
                Guid session = Guid.Empty;
                return client.Initialize(SharedMode, ProcessLoopbackFlags, BufferDuration100Ns, 0, wfxPtr, ref session) == 0;
            }
            finally
            {
                Marshal.FreeHGlobal(wfxPtr);
            }
        }

        private static bool TryOpenProcessLoopback(int preferredRate, int excludedPid,
            out IAudioClient client, out int sampleRate, out int inChannels, out bool isFloat)
        {
            client = null;
            sampleRate = 0;
            inChannels = 0;
            isFloat = false;
            IntPtr propMem = IntPtr.Zero;
            IAsyncActivation operation = null;
            IAudioClient activated = null;
            try
            {
                byte[] blob = BuildProcessLoopbackBlob(excludedPid);
                propMem = Marshal.AllocHGlobal(32 + blob.Length);
                for (int i = 0; i < 32; i++) Marshal.WriteByte(propMem, i, 0);
                IntPtr blobPtr = new IntPtr(propMem.ToInt64() + 32);
                Marshal.Copy(blob, 0, blobPtr, blob.Length);
                Marshal.WriteInt16(propMem, 0, PropVariantBlobTag);
                Marshal.WriteInt32(propMem, 8, blob.Length);
                Marshal.WriteIntPtr(propMem, 16, blobPtr);

                var waiter = new ActivationWaiter();
                Guid iid = typeof(IAudioClient).GUID;
                if (ActivateAudioInterfaceAsync(ProcessLoopbackPath, ref iid, propMem, waiter, out operation) != 0)
                    return false;
                if (!waiter.Wait(ActivationTimeoutMs) || waiter.Status != 0 || waiter.Instance == null)
                    return false;
                activated = (IAudioClient)waiter.Instance;

                int rate = preferredRate;
                if (!TryInitializePcm16(activated, rate))
                {
                    if (rate == DefaultSampleRate || !TryInitializePcm16(activated, DefaultSampleRate))
                        return false;
                    rate = DefaultSampleRate;
                }
                client = activated;
                activated = null;
                sampleRate = rate;
                inChannels = StereoChannels;
                isFloat = false;
                return true;
            }
            catch
            {
                return false;
            }
            finally
            {
                if (activated != null) Marshal.ReleaseComObject(activated);
                if (operation != null) Marshal.ReleaseComObject(operation);
                if (propMem != IntPtr.Zero) Marshal.FreeHGlobal(propMem);
            }
        }

        private static bool TryOpenEndpointLoopback(IMMDeviceEnumerator enumerator,
            out IAudioClient client, out int sampleRate, out int inChannels, out bool isFloat)
        {
            client = null;
            sampleRate = 0;
            inChannels = 0;
            isFloat = false;
            IMMDevice device = null;
            IAudioClient candidate = null;
            IntPtr formatPtr = IntPtr.Zero;
            try
            {
                if (enumerator == null || enumerator.GetDefaultAudioEndpoint(0, 0, out device) != 0 || device == null)
                    return false;
                Guid iid = typeof(IAudioClient).GUID;
                object obj;
                if (device.Activate(ref iid, 23, IntPtr.Zero, out obj) != 0 || obj == null)
                    return false;
                candidate = (IAudioClient)obj;
                if (candidate.GetMixFormat(out formatPtr) != 0 || formatPtr == IntPtr.Zero)
                    return false;

                int parsedRate, parsedChannels;
                bool parsedFloat;
                if (!TryParseMixFormat(CopyMixFormatBytes(formatPtr), out parsedRate, out parsedChannels, out parsedFloat))
                    return false;

                Guid session = Guid.Empty;
                if (candidate.Initialize(SharedMode, LoopbackFlag, BufferDuration100Ns, 0, formatPtr, ref session) != 0)
                    return false;

                client = candidate;
                candidate = null;
                sampleRate = parsedRate;
                inChannels = parsedChannels;
                isFloat = parsedFloat;
                return true;
            }
            catch
            {
                return false;
            }
            finally
            {
                if (formatPtr != IntPtr.Zero) Marshal.FreeCoTaskMem(formatPtr);
                if (candidate != null) Marshal.ReleaseComObject(candidate);
                if (device != null) Marshal.ReleaseComObject(device);
            }
        }

        private static int StreamAudioCore(Stream output, Func<bool> captureAllowed, Action started)
        {
            IMMDeviceEnumerator enumerator = null;
            IAudioClient client = null;
            IAudioCaptureClient capture = null;
            try
            {
                try { enumerator = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom(); }
                catch { enumerator = null; }

                int preferredRate = ReadPreferredSampleRate(enumerator);
                int selfPid = Process.GetCurrentProcess().Id;
                int sampleRate, inChannels;
                bool isFloat;
                bool opened = SelectCaptureSource(
                    (out IAudioClient c, out int r, out int ch, out bool fl) =>
                        TryOpenProcessLoopback(preferredRate, selfPid, out c, out r, out ch, out fl),
                    (out IAudioClient c, out int r, out int ch, out bool fl) =>
                        TryOpenEndpointLoopback(enumerator, out c, out r, out ch, out fl),
                    out client, out sampleRate, out inChannels, out isFloat);
                if (!opened || client == null) return 3;

                Guid iidCapture = typeof(IAudioCaptureClient).GUID;
                object captureObj;
                if (client.GetService(ref iidCapture, out captureObj) != 0 || captureObj == null) return 3;
                capture = (IAudioCaptureClient)captureObj;

                int outChannels = inChannels >= StereoChannels ? StereoChannels : 1;
                int inFrameBytes = inChannels * (isFloat ? 4 : 2);
                if (client.Start() != 0) return 3;

                if (!captureAllowed()) return 3;
                if (started != null) started();

                byte[] header = BuildStreamHeader(sampleRate, outChannels);
                output.Write(header, 0, header.Length);
                output.Flush();

                byte[] rawBuf = new byte[65536];
                byte[] pcmBuf = new byte[65536];

                while (captureAllowed())
                {
                    Thread.Sleep(10);
                    uint packetFrames;
                    while (captureAllowed() && capture.GetNextPacketSize(out packetFrames) == 0 && packetFrames > 0)
                    {
                        IntPtr dataPtr;
                        uint framesRead;
                        uint flags;
                        ulong devPos, qpcPos;
                        if (capture.GetBuffer(out dataPtr, out framesRead, out flags, out devPos, out qpcPos) != 0) break;
                        try
                        {
                            if (framesRead == 0) continue;
                            int frameCount = (int)framesRead;
                            int outBytes = frameCount * outChannels * 2;
                            if (pcmBuf.Length < outBytes) pcmBuf = new byte[outBytes];

                            byte[] srcBytes = null;
                            if ((flags & SilentBufferFlag) == 0 && dataPtr != IntPtr.Zero)
                            {
                                int rawBytes = frameCount * inFrameBytes;
                                if (rawBuf.Length < rawBytes) rawBuf = new byte[rawBytes];
                                Marshal.Copy(dataPtr, rawBuf, 0, rawBytes);
                                srcBytes = rawBuf;
                            }
                            ConvertPacketToPcm16(srcBytes, frameCount, inChannels, outChannels, isFloat, flags, pcmBuf);
                            if (!captureAllowed()) return 3;
                            output.Write(pcmBuf, 0, outBytes);
                        }
                        finally
                        {
                            capture.ReleaseBuffer(framesRead);
                        }
                    }
                    output.Flush();
                }
                return 0;
            }
            catch
            {
                return 5;
            }
            finally
            {
                if (client != null) { try { client.Stop(); } catch { } Marshal.ReleaseComObject(client); }
                if (capture != null) Marshal.ReleaseComObject(capture);
                if (enumerator != null) Marshal.ReleaseComObject(enumerator);
            }
        }
    }

    internal static class Native
    {
        private const string StopBarProperty = "PrivateServer.Desktop.StopBar";
        private delegate bool VisitWindow(IntPtr window, IntPtr state);
        [DllImport("user32.dll")] private static extern bool EnumWindows(VisitWindow visit, IntPtr state);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern bool SetProp(IntPtr window, string name, IntPtr value);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern IntPtr GetProp(IntPtr window, string name);
        [DllImport("user32.dll")] private static extern bool SetWindowPos(IntPtr window, IntPtr after,
            int x, int y, int width, int height, uint flags);
        internal static void MarkStopBar(IntPtr window)
        {
            SetProp(window, StopBarProperty, new IntPtr(1));
        }

        internal static void RaiseStopBars()
        {
            EnumWindows(delegate(IntPtr window, IntPtr state)
            {
                if (GetProp(window, StopBarProperty) != IntPtr.Zero)
                    SetWindowPos(window, new IntPtr(-1), 0, 0, 0, 0, 0x0001 | 0x0002 | 0x0010);
                return true;
            }, IntPtr.Zero);
        }
        internal static readonly IntPtr PerMonitorV2 = new IntPtr(-4);
        private const uint KeyUp = 2, Unicode = 4, Extended = 1;
        private const int MaxDesktopTransitionLogs = 24;
        // Bounded retries for transient SendInput zero-return contention without hanging.
        internal const int MaxSendAttempts = 8;
        internal const int SendRetryDelayMs = 8;
        // Pace multi-character SendInput typing so Windows 11 WinUI 3 / RichEdit drains each
        // VK_PACKET before the next overwrites it, and settles after Enter line breaks.
        internal const int TextBatchDelayMs = 1;
        internal const int NewlineDelayMs = 4;
        internal const int ForegroundDrainInterval = 16;
        private const uint ForegroundDrainTimeoutMs = 50;
        private const uint WmNull = 0x0000;
        private const uint SmtoAbortIfHung = 0x0002;
        private const uint CreateWaitableTimerHighResolution = 0x00000002;
        private const uint TimerAllAccess = 0x001F0003;
        private const uint WaitObject0 = 0x00000000;
        private delegate bool MonitorEnumProc(IntPtr monitor, IntPtr hdc, ref NativeRect clip, IntPtr state);
        [StructLayout(LayoutKind.Sequential)] private struct NativeRect { internal int Left, Top, Right, Bottom; }
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
        private struct MonitorInfo
        {
            internal int Size;
            internal NativeRect Monitor;
            internal NativeRect Work;
            internal uint Flags;
        }
        private const uint MonitorInfoPrimary = 1;
        [DllImport("user32.dll")] private static extern bool EnumDisplayMonitors(IntPtr hdc, IntPtr clip, MonitorEnumProc callback, IntPtr state);
        [DllImport("user32.dll")] private static extern IntPtr MonitorFromWindow(IntPtr window, uint flags);
        [DllImport("user32.dll", EntryPoint = "GetMonitorInfoW", ExactSpelling = true)]
        private static extern bool GetMonitorInfo(IntPtr monitor, ref MonitorInfo info);
        [DllImport("user32.dll")] internal static extern bool SetProcessDpiAwarenessContext(IntPtr value);
        [DllImport("user32.dll")] internal static extern IntPtr SetThreadDpiAwarenessContext(IntPtr value);
        [DllImport("user32.dll")] internal static extern bool SetCursorPos(int x, int y);
        [DllImport("user32.dll")] internal static extern bool GetCursorPos(out Point position);
        [DllImport("user32.dll")] internal static extern uint GetClipboardSequenceNumber();
        [DllImport("user32.dll")] internal static extern bool LockWorkStation();
        [DllImport("user32.dll", SetLastError = true)] internal static extern bool SetWindowDisplayAffinity(IntPtr hWnd, uint dwAffinity);
        [DllImport("sas.dll", SetLastError = true)] private static extern void SendSAS(bool asUser);
        [DllImport("user32.dll", SetLastError = true)] private static extern IntPtr OpenInputDesktop(uint flags, bool inherit, uint access);
        [DllImport("user32.dll")] internal static extern bool CloseDesktop(IntPtr desktop);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern bool GetUserObjectInformation(IntPtr handle, int index, StringBuilder value, int capacity, out int returned);
        [DllImport("user32.dll", SetLastError = true)] private static extern uint SendInput(uint count, Input[] inputs, int size);
        [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll", SetLastError = true)] private static extern IntPtr SendMessageTimeout(
            IntPtr window, uint message, UIntPtr wParam, IntPtr lParam, uint flags, uint timeoutMs, out UIntPtr result);
        [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)] private static extern IntPtr CreateWaitableTimerEx(
            IntPtr attributes, string name, uint flags, uint access);
        [DllImport("kernel32.dll", SetLastError = true)] private static extern bool SetWaitableTimer(
            IntPtr timer, ref long dueTime, int period, IntPtr completionRoutine, IntPtr completionArg, bool resume);
        [DllImport("kernel32.dll", SetLastError = true)] private static extern uint WaitForMultipleObjects(
            uint count, IntPtr[] handles, bool waitAll, uint milliseconds);
        [DllImport("kernel32.dll", SetLastError = true)] private static extern bool CloseHandle(IntPtr handle);

        [StructLayout(LayoutKind.Sequential)] internal struct MouseInput
        { internal int x, y; internal int data; internal uint flags, time; internal IntPtr extra; }
        [StructLayout(LayoutKind.Sequential)] internal struct KeyboardInput
        { internal ushort key, scan; internal uint flags, time; internal IntPtr extra; }
        [StructLayout(LayoutKind.Explicit)] internal struct InputValue
        { [FieldOffset(0)] internal MouseInput mouse; [FieldOffset(0)] internal KeyboardInput keyboard; }
        [StructLayout(LayoutKind.Sequential)] internal struct Input
        { internal uint type; internal InputValue value; }

        internal static bool TrySendSas()
        {
            try
            {
                if (!OnOrdinaryDesktop()) return false;
                SendSAS(false);
                for (int attempt = 0; attempt < 20; attempt++)
                {
                    if (!OnOrdinaryDesktop()) return true;
                    Thread.Sleep(50);
                }
                return false;
            }
            catch
            {
                return false;
            }
        }

        // Set only after the SYSTEM-only relay handshake.
        internal static bool SecureDesktopMode;
        /// SYSTEM helper that also keeps the unlocked Default desktop (control sessions).
        internal static bool FollowAllDesktops;
        internal static bool SignInOnly;

        private static readonly uint ProcessSession = CurrentSession();
        [ThreadStatic] private static IntPtr attachedDesktop;
        [ThreadStatic] private static string attachedDesktopName;
        [ThreadStatic] private static string lastAttachFailure;
        private static int desktopTransitionLogs;
        private static readonly InputLogBudget LogBudget = new InputLogBudget();
        [DllImport("user32.dll", SetLastError = true)] private static extern bool SetThreadDesktop(IntPtr desktop);

        private static uint CurrentSession()
        {
            using (var process = Process.GetCurrentProcess()) return (uint)process.SessionId;
        }

        internal static IntPtr AttachedDesktopHandle { get { return attachedDesktop; } }
        internal static string AttachedDesktopName { get { return attachedDesktopName; } }
        internal static string GetLastAttachFailure() { return lastAttachFailure ?? ""; }
        internal static bool OnWinlogonDesktop() { return SameDesktop(attachedDesktopName, "Winlogon") && SameDesktop(InputDesktopName(), "Winlogon"); }

        internal struct Display
        {
            internal Rectangle Bounds;
            internal bool Primary;
        }

        internal static Display[] GetDisplays()
        {
            var monitors = new List<Display>();
            bool success = EnumDisplayMonitors(IntPtr.Zero, IntPtr.Zero,
                delegate(IntPtr handle, IntPtr hdc, ref NativeRect clip, IntPtr state)
                {
                    Display display;
                    if (TryReadDisplay(handle, out display)) monitors.Add(display);
                    return true;
                }, IntPtr.Zero);
            return success ? monitors.ToArray() : new Display[0];
        }

        private static bool TryReadDisplay(IntPtr handle, out Display display)
        {
            display = new Display();
            var info = new MonitorInfo { Size = Marshal.SizeOf(typeof(MonitorInfo)) };
            if (handle == IntPtr.Zero || !GetMonitorInfo(handle, ref info)) return false;
            display.Bounds = Rectangle.FromLTRB(info.Monitor.Left, info.Monitor.Top, info.Monitor.Right, info.Monitor.Bottom);
            display.Primary = (info.Flags & MonitorInfoPrimary) != 0;
            return display.Bounds.Width > 0 && display.Bounds.Height > 0;
        }

        internal static bool TryGetWindowMonitorBounds(IntPtr window, out Rectangle bounds)
        {
            // Keep the nearest monitor for windows that move while a snapshot is being prepared.
            const uint MonitorDefaultToNearest = 2;
            Display display;
            bool found = TryReadDisplay(MonitorFromWindow(window, MonitorDefaultToNearest), out display);
            bounds = display.Bounds;
            return found;
        }

        internal static bool TryGetMonitorBounds(int display, out Rectangle rect)
        {
            return TryGetMonitorBounds(GetDisplays(), display, out rect);
        }

        internal static bool TryGetMonitorBounds(Display[] displays, int display, out Rectangle rect)
        {
            rect = Rectangle.Empty;
            if (displays.Length == 0 || display < -1 || display >= displays.Length) return false;
            rect = display == -1 ? displays[0].Bounds : displays[display].Bounds;
            if (display == -1)
                for (int i = 1; i < displays.Length; i++) rect = Rectangle.Union(rect, displays[i].Bounds);
            return true;
        }

        internal static bool AttachSecureInputDesktop(out bool ordinary)
        {
            ordinary = false;
            if (!InConsoleSession()) { lastAttachFailure = "not in console session"; return false; }
            IntPtr desktop = OpenInputDesktop(0, false, 0x01FF); // all desktop rights: SendInput needs DESKTOP_JOURNALPLAYBACK (0x20)
            if (desktop == IntPtr.Zero) { lastAttachFailure = "OpenInputDesktop err=" + Marshal.GetLastWin32Error(); return false; }
            try
            {
                string name = DesktopName(desktop);
                int state = ConsoleState();
                if (!SecureDesktopNeeded(state, name))
                {
                    ordinary = state == SessionService.ConsoleUnlocked && SameDesktop(name, "Default");
                    lastAttachFailure = "secure not needed: state=" + state + " desktop=" + name;
                    return false;
                }
                if (name == null || !InConsoleSession()) { lastAttachFailure = "no desktop name"; return false; }
                if (attachedDesktop != IntPtr.Zero && SameDesktop(name, attachedDesktopName)) return true;
                if (!SetThreadDesktop(desktop))
                {
                    lastAttachFailure = "SetThreadDesktop(" + name + ") err=" + Marshal.GetLastWin32Error();
                    return false;
                }

                string previousName = attachedDesktopName;
                // Windows will not close the old handle while the thread is attached to it.
                if (attachedDesktop != IntPtr.Zero) CloseDesktop(attachedDesktop);
                attachedDesktop = desktop;
                attachedDesktopName = name;
                desktop = IntPtr.Zero;
                if (!SameDesktop(previousName, name) &&
                    Interlocked.Increment(ref desktopTransitionLogs) <= MaxDesktopTransitionLogs)
                {
                    string threadName = Thread.CurrentThread.Name ?? "worker";
                    SessionService.HelperLog("Secure helper attached to desktop: " + name + " (" + threadName + ")");
                }
                return true;
            }
            finally { if (desktop != IntPtr.Zero) CloseDesktop(desktop); }
        }

        internal static bool InConsoleSession() { return ProcessSession == SessionService.ActiveConsoleSession; }
        internal static int ConsoleState() { return SessionService.ConsoleState(ProcessSession); }

        internal static bool InputAllowed()
        {
            string name = InputDesktopName();
            int state = ConsoleState();
            if (!SecureDesktopMode) return state != SessionService.ConsoleLocked && SameDesktop(name, "Default");
            return attachedDesktop != IntPtr.Zero && SameDesktop(name, attachedDesktopName) &&
                SecureDesktopNeeded(state, name) && InConsoleSession();
        }

        internal static bool OnOrdinaryDesktop() { return SameDesktop(InputDesktopName(), "Default"); }

        internal static bool SameDesktop(string first, string second)
        {
            return String.Equals(first, second, StringComparison.OrdinalIgnoreCase);
        }

        private static string InputDesktopName()
        {
            IntPtr desktop = OpenInputDesktop(0, false, 1);
            if (desktop == IntPtr.Zero) return null;
            try { return DesktopName(desktop); }
            finally { CloseDesktop(desktop); }
        }

        private static string DesktopName(IntPtr desktop)
        {
            var name = new StringBuilder(64);
            int unused;
            return GetUserObjectInformation(desktop, 2, name, name.Capacity * 2, out unused) ? name.ToString() : null;
        }

        internal static void LogInputFailure(string message)
        {
            if (SecureDesktopMode && LogBudget.TryAcquireFailure(attachedDesktopName))
                SessionService.HelperLog(message);
        }

        private static void LogInputSuccess(string desktopName, string message)
        {
            if (SecureDesktopMode && LogBudget.TryAcquireSuccess(desktopName))
                SessionService.HelperLog(message);
        }

        private static bool Send(Input[] events)
        {
            return SendInputs(
                events,
                delegate
                {
                    if (InputAllowed()) return true;
                    LogInputFailure("Secure input dropped: input desktop=" + (InputDesktopName() ?? "?") + " attached=" +
                        (attachedDesktopName ?? "none") + " state=" + ConsoleState());
                    return false;
                },
                delegate(Input[] slice) { return SendInput((uint)slice.Length, slice, Marshal.SizeOf(typeof(Input))); },
                delegate(int delayMs) { return !Stop.WaitOne(delayMs); },
                delegate(int sentTotal, int expected)
                {
                    LogInputFailure("SendInput sent " + sentTotal + "/" + expected + " err=" + Marshal.GetLastWin32Error() +
                        " desktop=" + attachedDesktopName);
                },
                delegate(int total)
                {
                    LogInputSuccess(attachedDesktopName, "SendInput ok " + total + " on " + attachedDesktopName);
                });
        }

        internal static bool SendInputs(
            Input[] events,
            Func<bool> inputAllowed,
            Func<Input[], uint> dispatch,
            Func<int, bool> wait,
            Action<int, int> onFailure,
            Action<int> onSuccess)
        {
            if (events == null || events.Length == 0) return true;
            int offset = 0;
            int zeroProgressAttempts = 0;
            while (offset < events.Length)
            {
                if (!inputAllowed()) return false;
                int remainingCount = events.Length - offset;
                Input[] slice;
                if (offset == 0)
                {
                    slice = events;
                }
                else
                {
                    slice = new Input[remainingCount];
                    Array.Copy(events, offset, slice, 0, remainingCount);
                }
                uint sent = dispatch(slice);
                if (sent > (uint)remainingCount) sent = (uint)remainingCount;
                if (sent == (uint)remainingCount)
                {
                    if (onSuccess != null) onSuccess(events.Length);
                    return true;
                }
                if (sent > 0)
                {
                    offset += (int)sent;
                    zeroProgressAttempts = 0;
                }
                else if (++zeroProgressAttempts >= MaxSendAttempts)
                {
                    if (onFailure != null) onFailure(offset, events.Length);
                    return false;
                }
                if (wait != null && !wait(SendRetryDelayMs)) return false;
            }
            if (onSuccess != null) onSuccess(events.Length);
            return true;
        }

        private const uint MouseMove = 0x0001, MouseVirtualDesk = 0x4000, MouseAbsolute = 0x8000;

        /// <summary>
        /// Moves through the input queue, in order with the clicks that follow, so the target window
        /// receives a real mouse move there. SetCursorPos afterwards pins the exact pixel.
        /// </summary>
        internal static void MoveTo(int x, int y)
        {
            Rectangle desk = SystemInformation.VirtualScreen;
            Send(new[] { new Input { value = new InputValue { mouse = new MouseInput {
                x = AbsoluteAxis(x, desk.Left, desk.Width), y = AbsoluteAxis(y, desk.Top, desk.Height),
                flags = MouseMove | MouseVirtualDesk | MouseAbsolute } } } });
            SetCursorPos(x, y);
        }

        /// <summary>Windows reads absolute input as pixel = value * size / 65536; this is the smallest value that lands on the pixel.</summary>
        internal static int AbsoluteAxis(int pixel, int origin, int size)
        {
            if (size <= 1) return 0;
            long offset = Math.Max(0, Math.Min(size - 1, pixel - origin));
            return (int)Math.Min(65535, (offset * 65536 + size - 1) / size);
        }

        internal static void Mouse(uint flags, int delta)
        {
            Send(new[] { new Input { value = new InputValue { mouse = new MouseInput { flags = flags, data = delta } } } });
        }

        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern short VkKeyScan(char character);
        [DllImport("user32.dll")] private static extern uint MapVirtualKey(uint code, uint mapType);

        private static Input Key(int key, int scan, uint flags)
        {
            // Real scan codes: LogonUI / the PIN box ignore keys that carry none.
            if ((flags & Unicode) == 0 && scan == 0 && key != 0) scan = (int)MapVirtualKey((uint)key, 0);
            return new Input {
                type = 1,
                value = new InputValue {
                    keyboard = new KeyboardInput { key = (ushort)key, scan = (ushort)scan, flags = flags }
                }
            };
        }

        private static bool IsExtended(int key)
        {
            return (key >= 0x21 && key <= 0x28)
                || key == 0x2c // PrtScn
                || key == 0x2d // Insert
                || key == 0x2e // Delete
                || key == 0x5b // LWin
                || key == 0x5c // RWin
                || key == 0x5d // Apps/Menu
                || key == 0x6f; // Numpad Divide
        }

        internal static void Chord(int key, int modifiers)
        {
            int[] modifiersKeys = { 0x10, 0x11, 0x12, 0x5b };
            var events = new List<Input>();
            for (int bit = 0; bit < modifiersKeys.Length; bit++)
                if ((modifiers & (1 << bit)) != 0) events.Add(Key(modifiersKeys[bit], 0, IsExtended(modifiersKeys[bit]) ? Extended : 0));
            uint extended = IsExtended(key) ? Extended : 0;
            events.Add(Key(key, 0, extended));
            events.Add(Key(key, 0, extended | KeyUp));
            for (int bit = modifiersKeys.Length - 1; bit >= 0; bit--)
                if ((modifiers & (1 << bit)) != 0) events.Add(Key(modifiersKeys[bit], 0, KeyUp | (IsExtended(modifiersKeys[bit]) ? Extended : 0)));
            Send(events.ToArray());
        }

        internal static void Type(string text)
        {
            bool useVirtualKeys = SecureDesktopMode && SameDesktop(attachedDesktopName, "Winlogon");
            using (var waiter = new HighResolutionWaiter())
            {
                TypeText(
                    text,
                    useVirtualKeys,
                    delegate(Input[] batch) { return !Stop.WaitOne(0) && Send(batch); },
                    delegate(int delayMs) { return waiter.Wait(delayMs); },
                    DrainForegroundWindow);
            }
        }

        internal static bool TypeText(
            string text,
            bool useVirtualKeys,
            Func<Input[], bool> sendBatch,
            Func<int, bool> pause,
            Action drainForeground)
        {
            if (String.IsNullOrEmpty(text)) return true;
            Input[][] batches = BuildTextBatches(text, useVirtualKeys).ToArray();
            for (int index = 0; index < batches.Length; index++)
            {
                Input[] batch = batches[index];
                if (!sendBatch(batch)) return false;
                if (index + 1 >= batches.Length) break;
                bool isEnter = IsEnterBatch(batch);
                if (!useVirtualKeys && drainForeground != null &&
                    (isEnter || ((index + 1) % ForegroundDrainInterval == 0)))
                {
                    drainForeground();
                }
                int delayMs = isEnter ? NewlineDelayMs : TextBatchDelayMs;
                if (pause != null && !pause(delayMs)) return false;
            }
            return true;
        }

        private static bool IsEnterBatch(Input[] batch)
        {
            return batch != null && batch.Length == 2 &&
                (batch[0].value.keyboard.flags & Unicode) == 0 &&
                batch[0].value.keyboard.key == 13;
        }

        private static void DrainForegroundWindow()
        {
            IntPtr foreground = GetForegroundWindow();
            if (foreground == IntPtr.Zero) return;
            UIntPtr unused;
            SendMessageTimeout(foreground, WmNull, UIntPtr.Zero, IntPtr.Zero,
                SmtoAbortIfHung, ForegroundDrainTimeoutMs, out unused);
        }

        private sealed class HighResolutionWaiter : IDisposable
        {
            private IntPtr timer;

            internal bool Wait(int milliseconds)
            {
                if (milliseconds <= 0) return !Stop.WaitOne(0);
                if (timer == IntPtr.Zero)
                    timer = CreateWaitableTimerEx(IntPtr.Zero, null, CreateWaitableTimerHighResolution, TimerAllAccess);
                if (timer == IntPtr.Zero)
                {
                    if (milliseconds <= TextBatchDelayMs)
                    {
                        Thread.Yield();
                        return !Stop.WaitOne(0);
                    }
                    return !Stop.WaitOne(milliseconds);
                }
                long dueTime = -10000L * milliseconds;
                if (!SetWaitableTimer(timer, ref dueTime, 0, IntPtr.Zero, IntPtr.Zero, false))
                    return !Stop.WaitOne(milliseconds);
                bool addedRef = false;
                try
                {
                    Stop.SafeWaitHandle.DangerousAddRef(ref addedRef);
                    IntPtr[] handles = { Stop.SafeWaitHandle.DangerousGetHandle(), timer };
                    uint result = WaitForMultipleObjects(2, handles, false, (uint)(milliseconds + 1000));
                    if (result == WaitObject0) return false;
                    return !Stop.WaitOne(0);
                }
                catch (ObjectDisposedException)
                {
                    return false;
                }
                finally
                {
                    if (addedRef) Stop.SafeWaitHandle.DangerousRelease();
                }
            }

            public void Dispose()
            {
                if (timer != IntPtr.Zero)
                {
                    CloseHandle(timer);
                    timer = IntPtr.Zero;
                }
            }
        }

        internal static IEnumerable<Input[]> BuildTextBatches(string text, bool useVirtualKeys)
        {
            if (String.IsNullOrEmpty(text)) yield break;
            // Send one logical character (down+up, Shift chord, or surrogate pair) per SendInput call.
            // Batching multiple KEYEVENTF_UNICODE characters into one call overflows WinUI 3 / RichEdit's
            // VK_PACKET handling on Windows 11 and causes dropped text and repeated characters.
            var batch = new List<Input>(4);
            for (int index = 0; index < text.Length; index++)
            {
                char character = text[index];
                if (character == '\r')
                {
                    if (index + 1 < text.Length && text[index + 1] == '\n') continue;
                    character = '\n';
                }
                batch.Clear();
                AppendTextCharacter(batch, character, useVirtualKeys);
                if (Char.IsSurrogatePair(text, index)) AppendTextCharacter(batch, text[++index], useVirtualKeys);
                if (batch.Count > 0) yield return batch.ToArray();
            }
        }

        internal static Input[] BuildTextInput(string text, bool useVirtualKeys)
        {
            return BuildTextBatches(text, useVirtualKeys).SelectMany(batch => batch).ToArray();
        }

        private static void AppendTextCharacter(List<Input> events, char character, bool useVirtualKeys)
        {
            if (character == '\r' || (Char.IsControl(character) && character != '\n' && character != '\t')) return;
            // Always send physical Enter and Tab virtual keys; Windows apps ignore KEYEVENTF_UNICODE for LF/TAB.
            if (character == '\n' || character == '\t')
            {
                int key = character == '\n' ? 13 : 9;
                events.Add(Key(key, 0, 0));
                events.Add(Key(key, 0, KeyUp));
                return;
            }
            // Winlogon PIN fields use real keystrokes, including Arabic digit equivalents.
            char typed = character;
            if (useVirtualKeys)
            {
                if (typed >= '\u0660' && typed <= '\u0669') typed = (char)('0' + (typed - '\u0660'));
                else if (typed >= '\u06f0' && typed <= '\u06f9') typed = (char)('0' + (typed - '\u06f0'));
                short scanned = VkKeyScan(typed);
                int vk = scanned & 0xFF, shiftState = (scanned >> 8) & 0xFF;
                if (scanned != -1 && vk != 0xFF && (shiftState & ~1) == 0)
                {
                    if (shiftState == 1) events.Add(Key(0x10, 0, 0));
                    events.Add(Key(vk, 0, 0));
                    events.Add(Key(vk, 0, KeyUp));
                    if (shiftState == 1) events.Add(Key(0x10, 0, KeyUp));
                    return;
                }
            }
            events.Add(Key(0, typed, Unicode));
            events.Add(Key(0, typed, Unicode | KeyUp));
        }
    }

    /// <summary>
    /// Keeps routine "SendInput ok" logs on Default from starving Winlogon/secure-desktop
    /// success logs or masking real drop/attach/SendInput failures in the Event Log.
    /// </summary>
    internal sealed class InputLogBudget
    {
        internal const int MaxDefaultSuccessLogs = 12;
        internal const int MaxSecureSuccessLogs = 12;
        internal const int MaxFailureLogs = 24;

        private int defaultSuccessCount;
        private int secureSuccessCount;
        private int defaultFailureCount;
        private int secureFailureCount;

        internal bool TryAcquireSuccess(string desktopName)
        {
            if (Native.SameDesktop(desktopName, "Default"))
                return Interlocked.Increment(ref defaultSuccessCount) <= MaxDefaultSuccessLogs;
            return Interlocked.Increment(ref secureSuccessCount) <= MaxSecureSuccessLogs;
        }

        internal bool TryAcquireFailure(string desktopName)
        {
            if (Native.SameDesktop(desktopName, "Default"))
                return Interlocked.Increment(ref defaultFailureCount) <= MaxFailureLogs;
            return Interlocked.Increment(ref secureFailureCount) <= MaxFailureLogs;
        }
    }
}
