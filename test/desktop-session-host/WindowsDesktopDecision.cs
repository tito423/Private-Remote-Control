using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Drawing;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.ServiceProcess;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

internal static class WindowsDesktopDecision
{
    private static void StopBarFolds()
    {
        var start = new DateTime(2026, 1, 1);
        var bar = new StopBarFold(start);
        Bar(bar, start, 4.9, false, true, "stays open at the start");
        Bar(bar, start, 5, false, false, "folds after the start");
        Bar(bar, start, 6, true, false, "a passing pointer does not open it");
        Bar(bar, start, 6.2, false, false, "the pointer left");
        Bar(bar, start, 7, true, false, "a new hover starts from zero");
        Bar(bar, start, 7.4, true, true, "a resting pointer opens it");
        Bar(bar, start, 20, true, true, "stays open under the pointer");
        Bar(bar, start, 21.4, false, true, "stays a moment after the pointer leaves");
        Bar(bar, start, 21.5, false, false, "folds again");
        bar.Restart(start.AddSeconds(30));
        Bar(bar, start, 34, false, true, "a new session shows it again");
    }

    private static void Bar(StopBarFold bar, DateTime start, double seconds, bool pointerOver, bool open, string what)
    {
        if (bar.Update(pointerOver, start.AddSeconds(seconds)) != open) throw new Exception("Stop bar: " + what);
    }

    private static void Main()
    {
        OwnerOperationDecisions();
        TextIsBatchedWithoutSplittingPairs();
        WasapiLoopbackCaptureAndConversionDecisions();
        LongMixedArabicEnglishMultiLineTextIsExactAndPaced();
        PartialSendInputIsRetriedWithoutDuplicates();
        StopBarFolds();
        DesktopCaptureFallback();
        Expect(SessionService.ConsoleLocked, "Default", false);
        Expect(SessionService.ConsoleLocked, "Winlogon", true);
        Expect(SessionService.ConsoleUnlocked, "Winlogon", true);
        Expect(SessionService.ConsoleUnlocked, "Default", false);
        Expect(SessionService.ConsoleFlagsUnknown, "Default", false);
        DesktopHost.Native.FollowAllDesktops = true;
        Expect(SessionService.ConsoleUnlocked, "Default", true);
        Expect(SessionService.ConsoleUnlocked, "OtherDesktop", false);
        Expect(SessionService.ConsoleUnavailable, "Winlogon", false);
        DesktopHost.Native.FollowAllDesktops = false;
        DesktopHost.Native.SignInOnly = true;
        Expect(-1, "Winlogon", true);
        Expect(SessionService.ConsoleLocked, "Default", false);
        Expect(SessionService.ConsoleUnlocked, "Default", false);
        DesktopHost.Native.SignInOnly = false;
        ExpectRelay(-1, SessionService.ConsoleUser.None, true, SessionService.RelayMode.SignIn);
        ExpectRelay(SessionService.ConsoleLocked, SessionService.ConsoleUser.None, true, SessionService.RelayMode.SignIn);
        ExpectRelay(SessionService.ConsoleUnlocked, SessionService.ConsoleUser.None, true, SessionService.RelayMode.Refused);
        ExpectRelay(-1, SessionService.ConsoleUser.None, false, SessionService.RelayMode.Refused);
        ExpectRelay(SessionService.ConsoleLocked, SessionService.ConsoleUser.Unknown, true, SessionService.RelayMode.Refused);
        ExpectRelay(SessionService.ConsoleUnlocked, SessionService.ConsoleUser.Other, true, SessionService.RelayMode.Refused);
        ExpectRelay(SessionService.ConsoleUnlocked, SessionService.ConsoleUser.Owner, true, SessionService.RelayMode.Full);
        ExpectRelay(SessionService.ConsoleLocked, SessionService.ConsoleUser.Owner, false, SessionService.RelayMode.Secure);
        var key = new byte[32];
        string secret = new String('0', 64);
        string valid = new String('a', 32);
        Answer(secret + " answer " + valid + " yes", key, valid, "yes");
        Answer(secret + " answer " + valid + " no", key, valid, "no");
        Answer(secret + " answer " + valid.Substring(1) + " yes", key, null, null);
        Answer(secret + " answer " + valid.ToUpperInvariant() + " yes", key, null, null);
        Answer(secret + " answer " + valid + "\r yes", key, null, null);
        Answer(secret + " answer " + valid + " yes extra", key, null, null);
        Answer(secret + " answer " + valid + " YES", key, null, null);
        Answer(new String('1', 64) + " answer " + valid + " yes", key, null, null);
        SlowPromptStillGetsItsPicture();
        ClosedPromptStopsTheRetries();
        FormatFailureIncludesStackRedactsAndTrims();
        SessionGuardsAndNullInputs();
        TraceSidAndOwnerConsoleDecisions();
        UacMonitorRecoversWatchersAndPollsSafetyNet();
        ConsentWindowSelectionRespectsDesktopIsolation();
        InputLogBudgetAndMonitorCoordinates();
        DefaultTextPreservesUnicode();
        MonitorBoundsResolutionNeverBlocksSetThreadDesktop();
    }

    private sealed class TestDuplication : IDesktopDuplication
    {
        internal CaptureUpdate Next;
        internal bool LoseAccess, Disposed;
        public bool DrawCursor { get { return false; } }

        public CaptureUpdate Read(Bitmap target, uint timeout)
        {
            if (LoseAccess) throw new COMException("test access lost", unchecked((int)0x887A0026));
            if (Next == CaptureUpdate.Updated) target.SetPixel(0, 0, Color.Blue);
            return Next;
        }

        public void Dispose() { Disposed = true; }
    }

    private static void DesktopCaptureFallback()
    {
        long clock = 0;
        int opens = 0;
        int copies = 0;
        var first = new TestDuplication { Next = CaptureUpdate.Pending };
        var replacement = new TestDuplication { Next = CaptureUpdate.Updated };
        var area = new Rectangle(-2, 4, 2, 2);
        var shifted = new Rectangle(2, 4, 2, 2);
        using (var bitmap = new Bitmap(2, 2, System.Drawing.Imaging.PixelFormat.Format32bppRgb))
        using (var capture = new DesktopCapture(
            bounds =>
            {
                opens++;
                if (bounds == shifted) throw new NotSupportedException();
                if (opens == 1) return first;
                return replacement;
            },
            (frame, bounds) => { copies++; frame.SetPixel(0, 0, Color.Green); },
            () => clock))
        {
            capture.Grab(bitmap, area, false);
            Check(opens == 0 && copies == 1 && capture.DrawCursor, "secure/ineligible desktop uses GDI only");
            capture.Grab(bitmap, area, true);
            Check(opens == 1 && copies == 2 && !first.Disposed && bitmap.GetPixel(0, 0).ToArgb() == Color.Green.ToArgb(),
                "DXGI first-frame timeout immediately produces current GDI pixels");
            first.Next = CaptureUpdate.Updated;
            Check(capture.Grab(bitmap, area, true) == CaptureUpdate.Updated &&
                bitmap.GetPixel(0, 0).ToArgb() == Color.Blue.ToArgb() && !capture.DrawCursor, "DXGI replaces GDI once ready");
            first.Next = CaptureUpdate.Unchanged;
            Check(capture.Grab(bitmap, area, true) == CaptureUpdate.Unchanged && copies == 2,
                "normal DXGI timeout retains the valid frame");
            first.LoseAccess = true;
            capture.Grab(bitmap, area, true);
            Check(copies == 3 && first.Disposed && bitmap.GetPixel(0, 0).ToArgb() == Color.Green.ToArgb(),
                "DXGI access loss disposes stale pixels and falls back in the same call");
            clock = 1999;
            capture.Grab(bitmap, area, true);
            Check(opens == 1 && copies == 4, "failed duplication is not recreated every frame");
            clock = 2000;
            capture.Grab(bitmap, area, true);
            Check(opens == 2 && copies == 4, "DXGI reopens after the retry interval");
            capture.Grab(bitmap, shifted, true);
            Check(opens == 3 && replacement.Disposed && copies == 5, "monitor change discards the old duplication");
            clock += 10000;
            capture.Grab(bitmap, shifted, true);
            Check(opens == 3 && copies == 6, "unsupported topology stays on GDI until the next valid display");
        }

        var ready = new TestDuplication { Next = CaptureUpdate.Updated };
        using (var bitmap = new Bitmap(2, 2))
        using (var capture = new DesktopCapture(_ => ready, (_, __) => { }, () => clock))
        {
            capture.Grab(bitmap, area, true);
            capture.Grab(bitmap, area, false);
            Check(ready.Disposed, "protected desktop or privacy curtain clears any ordinary desktop duplication");
        }
    }


    private static void OwnerOperationDecisions()
    {
        var cases = new[] {
            "screens 0", "clipboard-get 0 4294967295", "clipboard-set 1048576", "clipboard-set-image 10485760",
            "screenshot 0 -1", "lock 0", "lock-on-end 0 1", "audio 0", "mic 0", "mic-restore 0",
            "rdp-power 0 100.64.1.2 3389"
        };
        foreach (string sample in cases)
        {
            SessionService.Operation request;
            Check(SessionService.Operation.TryParse(sample, null, out request), "operation accepted: " + sample);
            Check(SessionService.MayRunOperation(request, true, SessionService.ConsoleUnlocked, true), "owner operation allowed");
            if (request.Command == "rdp-power")
            {
                Check(SessionService.MayRunOperation(request, false, SessionService.ConsoleLocked, false),
                    "machine power watcher can keep a pre-logon RDP connection awake");
                continue;
            }
            Check(!SessionService.MayRunOperation(request, true, SessionService.ConsoleLocked, true), "locked operation denied");
            Check(!SessionService.MayRunOperation(request, true, SessionService.ConsoleFlagsUnknown, true), "unknown desktop denied");
            Check(!SessionService.MayRunOperation(request, false, SessionService.ConsoleUnlocked, true), "other user denied");
            Check(SessionService.MayRunOperation(request, true, SessionService.ConsoleUnlocked, false) == !request.NeedsRelay,
                "operations require a visible relay except monitor discovery and mic recovery");
        }

        SessionService.Operation ignored;
        foreach (string invalid in new[] {
            "stream 0", "clip 0", "clipboard-get 0 -1", "clipboard-get 0 4294967296", "clipboard-set -1",
            "clipboard-set 1048577", "clipboard-set-image 10485761", "clipboard-set-image 0", "screens 0 ",
            "screenshot 0 -2", "screenshot 1 0", "screenshot 0 16", "lock-on-end 0 true", "mic 1",
            "rdp-power 0 127.0.0.1 3389", "rdp-power 0 100.64.1.2 65536", "rdp-power 0 100.64.1.2 0"
        })
            Check(!SessionService.Operation.TryParse(invalid, null, out ignored), "invalid operation rejected: " + invalid);
        Check(!SessionService.Operation.TryParse("audio 0", "mic", out ignored), "wrong channel denied");
        Check(!SessionService.Operation.TryParse("mic-restore 0", "operation", out ignored), "mic recovery is serialized with mic input");
        Check(SessionService.OperationResult(false, 0, new byte[] { 1, 2 }).SequenceEqual(new byte[] { 0, 0, 0, 0, 2, 1, 2 }),
            "one-shot result starts with a status and big-endian length");
    }

    private static void TextIsBatchedWithoutSplittingPairs()
    {
        string text = new String('x', 30) + "\uD83D\uDE00\r\n\t\r\u0645" + new String('y', 100);
        var batches = DesktopHost.Native.BuildTextBatches(text, false).ToArray();
        Check(batches.Length > 1 && batches.All(batch => batch.Length == 2 || batch.Length == 4),
            "text is sent one logical character per SendInput batch");
        Check(batches.All(batch => !Char.IsHighSurrogate((char)batch[batch.Length - 1].value.keyboard.scan)),
            "surrogate pairs stay in one batch");
        string actual = DecodeTextBatches(batches);
        Check(actual == new String('x', 30) + "\uD83D\uDE00\n\t\n\u0645" + new String('y', 100),
            "ordinary desktop converts newlines and tabs to physical keys and preserves Arabic and emoji");
        var defaultControl = DesktopHost.Native.BuildTextInput("\n\t", false);
        Check(defaultControl.Length == 4 &&
            defaultControl[0].value.keyboard.key == 13 && defaultControl[0].value.keyboard.flags == 0 &&
            defaultControl[1].value.keyboard.key == 13 && defaultControl[1].value.keyboard.flags == 2 &&
            defaultControl[2].value.keyboard.key == 9 && defaultControl[2].value.keyboard.flags == 0 &&
            defaultControl[3].value.keyboard.key == 9 && defaultControl[3].value.keyboard.flags == 2,
            "ordinary desktop sends physical Enter and Tab virtual keys");
        var winlogon = DesktopHost.Native.BuildTextInput("\n\t", true);
        Check(winlogon[0].value.keyboard.key == 13 && winlogon[2].value.keyboard.key == 9,
            "Winlogon retains physical Enter and Tab");
    }

    private static string DecodeTextBatches(IEnumerable<DesktopHost.Native.Input[]> batches)
    {
        var output = new System.Text.StringBuilder();
        foreach (DesktopHost.Native.Input[] batch in batches)
        {
            Check(batch.Length == 2 || batch.Length == 4, "batch size stays bounded per logical character");
            for (int i = 0; i < batch.Length; i += 2)
            {
                var down = batch[i].value.keyboard;
                var up = batch[i + 1].value.keyboard;
                if ((down.flags & 4) != 0)
                {
                    Check(down.key == 0 && down.flags == 4 && up.key == 0 && up.flags == 6 && down.scan == up.scan,
                        "Unicode event has matching down/up pair");
                    Check(down.scan != '\n' && down.scan != '\t' && down.scan != '\r',
                        "line breaks and tabs must never be sent as KEYEVENTF_UNICODE");
                    output.Append((char)down.scan);
                }
                else
                {
                    Check(down.flags == 0 && up.flags == 2 && down.key == up.key && down.scan != 0,
                        "virtual key event has matching down/up pair with real scan code");
                    if (down.key == 13) output.Append('\n');
                    else if (down.key == 9) output.Append('\t');
                    else throw new InvalidOperationException("Unexpected virtual key on Default desktop: " + down.key);
                }
            }
        }
        return output.ToString();
    }

    private static void LongMixedArabicEnglishMultiLineTextIsExactAndPaced()
    {
        var lines = new List<string>(25);
        for (int line = 1; line <= 25; line++)
            lines.Add(String.Format(System.Globalization.CultureInfo.InvariantCulture,
                "{0:00} PRC-241 keyboard test: \u0645\u0631\u062d\u0628\u0627 \u0628\u0627\u0644\u0639\u0627\u0644\u0645 | English text 0123456789",
                line));
        string expected = String.Join("\n", lines.ToArray());
        Check(expected.Length == 1649, "expected 1649-char mixed Arabic/English fixture");

        var sentBatches = new List<DesktopHost.Native.Input[]>();
        var delays = new List<int>();
        int drains = 0;
        bool completed = DesktopHost.Native.TypeText(
            expected,
            false,
            batch => { sentBatches.Add(batch); return true; },
            delayMs => { delays.Add(delayMs); return true; },
            () => { drains++; });

        Check(completed, "long mixed text completes");
        Check(sentBatches.Count == expected.Length, "every character gets its own atomic batch");
        Check(delays.Count == expected.Length - 1, "pause occurs between batches and never after the last");
        Check(delays.Count(ms => ms == DesktopHost.Native.NewlineDelayMs) == 24,
            "every newline gets extra settle delay");
        Check(drains >= 24, "foreground window drain runs on newlines and interval boundaries");
        Check(DecodeTextBatches(sentBatches) == expected,
            "reconstructed 1649-char 25-line Arabic/English text matches verbatim with zero repeats or drops");

        // Single-character typing incurs zero delay and zero foreground drain overhead.
        int singleDelays = 0, singleDrains = 0;
        Check(DesktopHost.Native.TypeText("a", false, batch => true, ms => { singleDelays++; return true; }, () => singleDrains++),
            "single char completes");
        Check(singleDelays == 0 && singleDrains == 0, "single char typing adds no pacing delay");

        // Desktop switch or cancellation mid-text aborts immediately without leaking remaining characters.
        int sentBeforeSwitch = 0;
        bool aborted = DesktopHost.Native.TypeText(expected, false, batch => ++sentBeforeSwitch < 10, ms => true, null);
        Check(!aborted && sentBeforeSwitch == 10, "typing stops immediately when Send fails on desktop switch");
    }

    private static void PartialSendInputIsRetriedWithoutDuplicates()
    {
        // Surrogate pair (4 INPUT events): simulate SendInput returning 1, then 0 (contention), then 2, then 1.
        DesktopHost.Native.Input[] events = DesktopHost.Native.BuildTextInput("\uD83D\uDE00", false);
        Check(events.Length == 4, "surrogate pair produces 4 INPUT events");

        var delivered = new List<DesktopHost.Native.Input>();
        var returns = new Queue<uint>(new uint[] { 1, 0, 2, 1 });
        int waits = 0, failures = 0, successes = 0;
        bool ok = DesktopHost.Native.SendInputs(
            events,
            () => true,
            slice =>
            {
                uint count = returns.Dequeue();
                for (int i = 0; i < (int)count; i++) delivered.Add(slice[i]);
                return count;
            },
            delayMs => { waits++; return true; },
            (sent, total) => failures++,
            total => successes++);

        Check(ok && failures == 0 && successes == 1 && waits == 3, "partial SendInput retried to completion");
        Check(delivered.Count == events.Length, "no dropped or duplicated events after partial SendInput");
        for (int i = 0; i < events.Length; i++)
        {
            Check(delivered[i].value.keyboard.scan == events[i].value.keyboard.scan &&
                delivered[i].value.keyboard.flags == events[i].value.keyboard.flags,
                "event #" + i + " preserved in exact order");
        }

        // Permanent zero-progress SendInput stops after MaxSendAttempts and reports failure.
        int zeroCalls = 0, failSent = -1, failTotal = -1;
        bool failed = DesktopHost.Native.SendInputs(
            events,
            () => true,
            slice => { zeroCalls++; return 0; },
            delayMs => true,
            (sent, total) => { failSent = sent; failTotal = total; },
            total => { throw new InvalidOperationException("must not report success"); });
        Check(!failed && zeroCalls == DesktopHost.Native.MaxSendAttempts && failSent == 0 && failTotal == 4,
            "permanent SendInput failure stops at bounded attempt count");

        // Desktop switch mid-retry stops immediately without sending remaining events.
        int allowedChecks = 0, switchedDispatches = 0;
        bool switched = DesktopHost.Native.SendInputs(
            events,
            () => ++allowedChecks == 1,
            slice => { switchedDispatches++; return 1; },
            delayMs => true,
            (sent, total) => { },
            total => { throw new InvalidOperationException("must not report success after desktop switch"); });
        Check(!switched && switchedDispatches == 1, "desktop switch during partial retry aborts cleanly");
    }

    private static void FormatFailureIncludesStackRedactsAndTrims()
    {
        byte[] secret = new byte[32];
        for (int i = 0; i < secret.Length; i++) secret[i] = (byte)(i + 1);
        string secretHex = BitConverter.ToString(secret).Replace("-", "").ToLowerInvariant();
        string otherHex = new String('a', 64);

        Exception thrown = null;
        try
        {
            try { throw new NullReferenceException("inner secret=" + secretHex); }
            catch (Exception inner)
            {
                throw new InvalidOperationException(
                    "outer " + secretHex.ToUpperInvariant() + " hash=" + otherHex + " token=my-tok Bearer my-jwt",
                    inner);
            }
        }
        catch (Exception ex) { thrown = ex; }

        string formatted = SessionService.FormatFailure("Session helper failed", thrown, secret);
        Check(formatted.StartsWith("Session helper failed: System.InvalidOperationException", StringComparison.Ordinal), "header");
        Check(formatted.Contains("System.NullReferenceException"), "inner exception included");
        Check(formatted.Contains("FormatFailureIncludesStackRedactsAndTrims"), "stack trace included");
        Check(!formatted.Contains(secretHex) && !formatted.Contains(secretHex.ToUpperInvariant()), "session secret redacted");
        Check(!formatted.Contains(otherHex), "long hex secret redacted");
        Check(!formatted.Contains("my-tok") && !formatted.Contains("my-jwt"), "key-value and bearer secrets redacted");
        Check(formatted.Contains("[REDACTED]"), "redaction marker present");

        string win32 = SessionService.FormatFailure("Session helper failed", new Win32Exception(5), secret);
        Check(win32.Contains("(Win32 5)"), "Win32 error code included");

        string longMessage = SessionService.FormatFailure("Session helper failed", new Exception(new String('x', 500)), secret, 120);
        Check(longMessage.Length == 120 && longMessage.EndsWith("(truncated)", StringComparison.Ordinal), "long message trimmed");

        string nullEx = SessionService.FormatFailure(null, null, secret, 8);
        Check(nullEx.Length == 8, "null exception and tiny limit handled");

        Check(SessionService.TrimForEventLog(null, 10) == "", "TrimForEventLog handles null");
    }

    private static void SessionGuardsAndNullInputs()
    {
        Check(!SessionService.IsValidConsoleSession(UInt32.MaxValue), "0xFFFFFFFF invalid");
        Check(!SessionService.IsValidConsoleSession(0), "session 0 invalid");
        Check(SessionService.IsValidConsoleSession(1), "session 1 valid");
        Check(SessionService.FormatSessionId(UInt32.MaxValue) == "none (0xFFFFFFFF)", "format 0xFFFFFFFF");
        Check(SessionService.FormatSessionId(2) == "2", "format numeric session");

        SessionService.RelayMode mode;
        string reason;
        Check(!SessionService.ShouldAllowRelayStart(UInt32.MaxValue, SessionService.ConsoleUnlocked,
            SessionService.ConsoleUser.Owner, true, out mode, out reason) &&
            mode == SessionService.RelayMode.Refused && reason.Contains("0xFFFFFFFF"), "refuse 0xFFFFFFFF even for Owner");
        Check(!SessionService.ShouldAllowRelayStart(0, SessionService.ConsoleLocked,
            SessionService.ConsoleUser.None, true, out mode, out reason) &&
            mode == SessionService.RelayMode.Refused, "refuse session 0 even for None");
        Check(SessionService.ShouldAllowRelayStart(1, SessionService.ConsoleUnlocked,
            SessionService.ConsoleUser.Owner, true, out mode, out reason) &&
            mode == SessionService.RelayMode.Full && reason == null, "allow valid owner session");

        Check(SessionService.ShouldClearSessionPrompts(SessionChangeReason.SessionLogoff), "clear on logoff");
        Check(SessionService.ShouldClearSessionPrompts(SessionChangeReason.ConsoleDisconnect), "clear on disconnect");
        Check(SessionService.ShouldClearSessionPrompts(SessionChangeReason.RemoteConnect), "clear on remote takeover");
        Check(!SessionService.ShouldClearSessionPrompts(SessionChangeReason.SessionLock), "keep on lock");
        Check(!SessionService.ShouldClearSessionPrompts(SessionChangeReason.SessionUnlock), "keep on unlock");
        Check(!SessionService.ShouldClearSessionPrompts(SessionChangeReason.SessionLogon), "keep on logon");
        Check(!SessionService.ShouldClearSessionPrompts(SessionChangeReason.ConsoleConnect), "keep on connect");

        string fileName;
        Check(!SessionService.CanUseProcessMainModule(null, out fileName) && fileName == null, "null process safe");
        using (var current = Process.GetCurrentProcess())
            Check(SessionService.CanUseProcessMainModule(current, out fileName) && !String.IsNullOrEmpty(fileName), "current process module ok");

        Check(UacPrompt.ProcessCreation(1, UInt32.MaxValue) == 0, "ProcessCreation rejects 0xFFFFFFFF");
        Check(UacPrompt.ProcessCreation(1, 0) == 0, "ProcessCreation rejects session 0");

        SessionService.Request parsed;
        string id, answer;
        Check(!SessionService.Request.TryParse(null, new byte[32], out parsed), "Request.TryParse null line");
        Check(!SessionService.Request.TryParse("abc", null, out parsed), "Request.TryParse null secret");
        Check(!SessionService.Request.MatchesSecret(null, new byte[32]), "MatchesSecret null value");
        Check(!SessionService.Request.MatchesSecret("00", null), "MatchesSecret null secret");
        Check(!SessionService.TryParseUacAnswer(null, new byte[32], out id, out answer), "TryParseUacAnswer null line");
        Check(!SessionService.TryParseUacAnswer("abc", null, out id, out answer), "TryParseUacAnswer null secret");

        uint readVal;
        Check(!UacMonitor.TryReadUInt32(null, out readVal), "TryReadUInt32 null");
        Check(!UacMonitor.TryReadUInt32(-1, out readVal), "TryReadUInt32 negative int");
        Check(!UacMonitor.TryReadUInt32("12", out readVal), "TryReadUInt32 string");
        Check(UacMonitor.TryReadUInt32((uint)42, out readVal) && readVal == 42, "TryReadUInt32 uint");
        Check(UacMonitor.TryReadUInt32(7, out readVal) && readVal == 7, "TryReadUInt32 int");
        Check(UacMonitor.TryReadUInt32((ulong)9, out readVal) && readVal == 9, "TryReadUInt32 ulong");
    }

    private sealed class FakeTraceWatcher : UacMonitor.ITraceWatcher
    {
        internal readonly Action<string> OnStopped;
        internal Action StartWork;
        internal volatile bool Disposed;

        internal FakeTraceWatcher(Action<string> onStopped)
        {
            OnStopped = onStopped;
        }

        public void Start()
        {
            if (StartWork != null) StartWork();
        }

        public void Dispose()
        {
            Disposed = true;
        }
    }

    private static void TraceSidAndOwnerConsoleDecisions()
    {
        var systemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);
        var systemBytes = new byte[systemSid.BinaryLength];
        systemSid.GetBinaryForm(systemBytes, 0);
        Check(UacMonitor.IsAcceptableTraceSid(systemBytes), "LocalSystem SID accepted");
        Check(UacMonitor.IsAcceptableTraceSid(null), "missing SID deferred to live token check");
        Check(UacMonitor.IsAcceptableTraceSid(new byte[0]), "empty SID deferred to live token check");

        var worldSid = new SecurityIdentifier(WellKnownSidType.WorldSid, null);
        var worldBytes = new byte[worldSid.BinaryLength];
        worldSid.GetBinaryForm(worldBytes, 0);
        Check(!UacMonitor.IsAcceptableTraceSid(worldBytes), "non-SYSTEM SID rejected");
        Check(!UacMonitor.IsAcceptableTraceSid(new byte[] { 0xFF, 0x00 }), "malformed SID bytes rejected");

        foreach (SessionService.ConsoleUser user in Enum.GetValues(typeof(SessionService.ConsoleUser)))
        {
            bool allowed = SessionService.IsOwnerConsoleDecision(2, 2, user, SessionService.WtsActive, SessionService.WtsConsoleProtocol);
            Check(allowed == (user == SessionService.ConsoleUser.Owner), "Only the configured owner is allowed");
        }
        var owner = SessionService.ConsoleUser.Owner;
        Check(!SessionService.IsOwnerConsoleDecision(1, 2, owner, 0, 0), "inactive owner session rejected");
        Check(!SessionService.IsOwnerConsoleDecision(0, 0, owner, 0, 0), "session 0 rejected");
        uint none = SessionService.NoActiveConsoleSession;
        Check(!SessionService.IsOwnerConsoleDecision(none, none, owner, 0, 0), "0xFFFFFFFF rejected");
        Check(!SessionService.IsOwnerConsoleDecision(2, 2, owner, 4, 0), "WTSDisconnected rejected");
        Check(!SessionService.IsOwnerConsoleDecision(2, 2, owner, 0, 2), "RDP rejected");
        Check(!SessionService.IsOwnerConsoleDecision(2, 2, owner, -1, 0), "unverified connection rejected");
        Check(!SessionService.IsOwnerConsoleDecision(2, 2, owner, 0, -1), "unverified protocol rejected");
        Check(SessionService.SelectRelayMode(SessionService.ConsoleUnavailable, SessionService.ConsoleUser.None, true)
            == SessionService.RelayMode.Refused, "a failed console query never admits a pre-logon relay");
    }

    private static void UacMonitorRecoversWatchersAndPollsSafetyNet()
    {
        TimeSpan elapsed = TimeSpan.Zero;
        DateTime startedAt = DateTime.UtcNow;
        bool alive = true;
        bool failPoll = false;
        int attempt = 0;
        var watchers = new List<FakeTraceWatcher>();
        var warnings = new System.Collections.Concurrent.ConcurrentQueue<string>();
        using (var startEntered = new ManualResetEventSlim())
        using (var finishStart = new ManualResetEventSlim())
        using (var monitor = new UacMonitor(
            session => session == 2, session => true, warnings.Enqueue,
            (pid, session, created, mayOpen) => Task.FromResult<UacPrompt.Snapshot>(null), null,
            (pid, session) => alive && pid == 7788 && session == 2 ? startedAt.ToFileTimeUtc() : 0,
            (query, onEvent, onStopped) => {
                var watcher = new FakeTraceWatcher(onStopped);
                lock (watchers) watchers.Add(watcher);
                if (query.Contains("StartTrace"))
                {
                    int startAttempt = Interlocked.Increment(ref attempt);
                    watcher.StartWork = () => {
                        if (startAttempt == 1)
                        {
                            startEntered.Set();
                            finishStart.Wait(TimeSpan.FromSeconds(5));
                            onStopped("CallCancelled");
                        }
                        if (startAttempt == 2) throw new COMException("WMI busy");
                    };
                }
                return watcher;
            },
            () => {
                if (failPoll) throw new Win32Exception();
                return alive ? new[] { new UacMonitor.ConsentProcessInfo {
                    Pid = 7788, Session = 2, StartTimeUtc = startedAt,
                } } : new UacMonitor.ConsentProcessInfo[0];
            },
            Timeout.InfiniteTimeSpan, () => elapsed))
        {
            monitor.PollAndMaintain();
            Check(startEntered.Wait(TimeSpan.FromSeconds(3)), "subscription started on a separate worker");
            var serializer = new JavaScriptSerializer();
            Func<System.Collections.ArrayList> journal = () =>
                (System.Collections.ArrayList)serializer.Deserialize<Dictionary<string, object>>(monitor.Snapshot())["events"];
            Check(journal().Count == 1, "process poll reports while WMI Start is blocked");
            finishStart.Set();
            Check(SpinWait.SpinUntil(() => { lock (watchers) return watchers.Count == 2 && watchers[0].Disposed; }, 3000),
                "both watchers from cancelled startup are disposed");
            Check(!monitor.WatchersHealthy, "Stopped during Start cannot be overwritten");
            monitor.PollAndMaintain();
            Check(Volatile.Read(ref attempt) == 1, "failed starts respect the cooldown");
            Check(journal().Count == 1, "repeated polls do not duplicate an alert");

            elapsed += UacMonitor.WatcherRetryInterval;
            Check(SpinWait.SpinUntil(() => {
                monitor.PollAndMaintain();
                lock (watchers) return watchers.Count == 4 && watchers[2].Disposed;
            }, 3000), "startup exceptions dispose both watchers");
            Check(!monitor.WatchersHealthy, "startup exception leaves trace unhealthy");

            elapsed += UacMonitor.WatcherRetryInterval;
            Check(SpinWait.SpinUntil(() => {
                monitor.PollAndMaintain();
                return monitor.WatchersHealthy;
            }, 3000), "maintenance recovers the subscriptions");
            watchers[1].OnStopped("stale callback");
            Check(monitor.WatchersHealthy, "a stale callback cannot invalidate the current pair");
            watchers[5].OnStopped("CallCancelled");
            Check(!monitor.WatchersHealthy, "an active watcher cancellation triggers recovery");
            elapsed += UacMonitor.WatcherRetryInterval;
            Check(SpinWait.SpinUntil(() => {
                monitor.PollAndMaintain();
                return monitor.WatchersHealthy;
            }, 3000), "maintenance recovers after active watcher cancellation");

            failPoll = true;
            monitor.PollAndMaintain();
            Check(warnings.ToArray().Any(message => message.Contains("Could not poll")), "poll exceptions are contained");
            failPoll = false;
            alive = false;
            monitor.PollAndMaintain();
            Check(journal().Count == 2, "the closed prompt produces exactly one stop");
            monitor.Dispose();
            monitor.PollAndMaintain();
            Check(watchers[6].Disposed && watchers[7].Disposed && !monitor.WatchersHealthy, "dispose retires the last pair");
        }
    }

    private static void ConsentWindowSelectionRespectsDesktopIsolation()
    {
        IntPtr backdrop = new IntPtr(0x100);
        IntPtr dialog = new IntPtr(0x200);
        IntPtr otherApp = new IntPtr(0x300);

        // On Default (allowDesktopFallback = false), never read or click a non-foreground consent window.
        var defaultBlocked = UacPrompt.OrderConsentWindowCandidates(otherApp, 999, true, 500, new[] { dialog }, false);
        Check(defaultBlocked.Length == 0, "Default desktop rejects non-foreground consent window");
        var defaultZero = UacPrompt.OrderConsentWindowCandidates(IntPtr.Zero, 0, false, 500, new[] { dialog }, false);
        Check(defaultZero.Length == 0, "Default desktop rejects zero foreground");
        var defaultFg = UacPrompt.OrderConsentWindowCandidates(dialog, 500, true, 500, new[] { dialog }, false);
        Check(defaultFg.Length == 1 && defaultFg[0] == dialog, "Default desktop accepts foreground consent window");

        // On Winlogon (allowDesktopFallback = true), falls back to owned visible windows when backdrop or null holds foreground.
        var winlogonZero = UacPrompt.OrderConsentWindowCandidates(IntPtr.Zero, 0, false, 500, new[] { backdrop, dialog }, true);
        Check(winlogonZero.Length == 2 && winlogonZero[0] == backdrop && winlogonZero[1] == dialog,
            "Winlogon falls back when foreground is zero");
        var winlogonBackdrop = UacPrompt.OrderConsentWindowCandidates(backdrop, 500, true, 500, new[] { backdrop, dialog }, true);
        Check(winlogonBackdrop.Length == 2 && winlogonBackdrop[0] == backdrop && winlogonBackdrop[1] == dialog,
            "Winlogon deduplicates foreground backdrop and keeps dialog candidate");
    }

    private static void InputLogBudgetAndMonitorCoordinates()
    {
        var budget = new DesktopHost.InputLogBudget();
        for (int i = 0; i < DesktopHost.InputLogBudget.MaxDefaultSuccessLogs; i++)
            Check(budget.TryAcquireSuccess("Default"), "Default click log #" + (i + 1));
        Check(!budget.TryAcquireSuccess("Default"), "Default click logs capped at 12");

        // Exhausting Default logs must NEVER silence Winlogon logs or failure logs.
        for (int i = 0; i < DesktopHost.InputLogBudget.MaxSecureSuccessLogs; i++)
            Check(budget.TryAcquireSuccess("Winlogon"), "Winlogon click log #" + (i + 1) + " still recorded");
        Check(!budget.TryAcquireSuccess("Winlogon"), "Winlogon click logs capped independently");

        for (int i = 0; i < DesktopHost.InputLogBudget.MaxFailureLogs; i++)
            Check(budget.TryAcquireFailure("Default"), "Failure log #" + (i + 1) + " still recorded after Default/Winlogon caps");
        Check(!budget.TryAcquireFailure("Default"), "Failure logs capped at 24");
        Check(budget.TryAcquireFailure("Winlogon"), "Default failures cannot mask Winlogon failures");

        var displays = new[] {
            new DesktopHost.Native.Display { Bounds = new Rectangle(0, 0, 1920, 1080), Primary = true },
            new DesktopHost.Native.Display { Bounds = new Rectangle(-2560, -360, 2560, 1440) },
        };
        Rectangle area;
        Check(DesktopHost.Native.TryGetMonitorBounds(displays, -1, out area) &&
            area == new Rectangle(-2560, -360, 4480, 1440), "virtual desktop spans negative monitor offsets");
        Check(DesktopHost.Native.TryGetMonitorBounds(displays, 1, out area) &&
            area == displays[1].Bounds, "monitor index uses the enumerated physical bounds");
        Check(!DesktopHost.Native.TryGetMonitorBounds(displays, 2, out area), "unknown monitor rejected");
        Check(!DesktopHost.Native.TryGetMonitorBounds(new DesktopHost.Native.Display[0], -1, out area), "empty layout rejected");
    }

    private static void DefaultTextPreservesUnicode()
    {
        const string text = "Aa\u0663\uD83D\uDE00";
        var inputs = DesktopHost.Native.BuildTextInput(text, false);
        Check(inputs.Length == text.Length * 2, "one down and one up per Unicode code unit");
        for (int i = 0; i < text.Length; i++)
        {
            var down = inputs[i * 2].value.keyboard;
            var up = inputs[i * 2 + 1].value.keyboard;
            Check(down.key == 0 && down.scan == text[i] && down.flags == 4, "Unicode down preserves its unit and order");
            Check(up.key == 0 && up.scan == text[i] && up.flags == 6, "matching Unicode key up");
        }
    }

    [DllImport("user32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern IntPtr CreateDesktop(string name, IntPtr device, IntPtr devmode, int flags, uint access, IntPtr attrs);
    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool SetThreadDesktop(IntPtr desktop);
    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool CloseDesktop(IntPtr desktop);

    private static void MonitorBoundsResolutionNeverBlocksSetThreadDesktop()
    {
        IntPtr tempDesktop = IntPtr.Zero;
        int creationError = 0;
        // CreateDesktop assigns its caller to the new desktop. Use a different thread for the actual switch.
        var creator = new Thread(() => {
            tempDesktop = CreateDesktop("ps_decision_" + Guid.NewGuid().ToString("N"),
                IntPtr.Zero, IntPtr.Zero, 0, 0x01FF, IntPtr.Zero);
            if (tempDesktop == IntPtr.Zero) creationError = Marshal.GetLastWin32Error();
        });
        creator.Start();
        creator.Join();
        if (tempDesktop == IntPtr.Zero)
        {
            Console.WriteLine("Win32 monitor switch probe unavailable (CreateDesktop error " + creationError + ").");
            return;
        }
        int switchError = 0;
        Exception failure = null;
        try
        {
            var worker = new Thread(() => {
                try
                {
                    Rectangle rect;
                    DesktopHost.Native.TryGetMonitorBounds(-1, out rect);
                    DesktopHost.Native.TryGetMonitorBounds(0, out rect);
                    if (!SetThreadDesktop(tempDesktop)) switchError = Marshal.GetLastWin32Error();
                }
                catch (Exception error) { failure = error; }
            });
            worker.SetApartmentState(ApartmentState.MTA);
            worker.Start();
            worker.Join();
            Check(switchError == 0, "monitor enumeration blocked SetThreadDesktop (Win32 " + switchError + ")");
            if (failure != null) throw failure;
            Console.WriteLine("Win32 monitor switch probe passed.");
        }
        finally { CloseDesktop(tempDesktop); }
    }

    private static void Check(bool condition, string what)
    {
        if (!condition) throw new InvalidOperationException("Failed: " + what);
    }

    private static void SlowPromptStillGetsItsPicture()
    {
        int tries = 0, warnings = 0;
        var ready = new UacPrompt.Snapshot();
        var image = UacMonitor.CaptureUntilReady(() => {
            tries++;
            if (tries == 1) throw new InvalidOperationException();
            return Task.FromResult(tries < 4 ? null : ready);
        }, () => true, message => warnings++, TimeSpan.FromMilliseconds(1)).Result;
        if (image != ready || tries != 4 || warnings != 2)
            throw new InvalidOperationException("A slow UAC prompt lost its picture: tries=" + tries + " warnings=" + warnings);
    }

    private static void ClosedPromptStopsTheRetries()
    {
        int tries = 0;
        var image = UacMonitor.CaptureUntilReady(() => { tries++; return Task.FromResult<UacPrompt.Snapshot>(null); },
            () => tries < 3, message => { }, TimeSpan.FromMilliseconds(1)).Result;
        if (image != null || tries != 3) throw new InvalidOperationException("UAC picture retries outlived the prompt: " + tries);
    }

    private static void Answer(string header, byte[] secret, string expectedId, string expectedDecision)
    {
        string id, decision;
        bool parsed = SessionService.TryParseUacAnswer(header, secret, out id, out decision);
        if (parsed != (expectedId != null) || id != expectedId || decision != expectedDecision)
            throw new InvalidOperationException("Unexpected UAC answer parser result");
    }

    private static void Expect(int consoleState, string desktopName, bool expected)
    {
        if (DesktopHost.SecureDesktopNeeded(consoleState, desktopName) != expected)
            throw new InvalidOperationException("Unexpected secure desktop decision: " + consoleState + ", " + desktopName);
    }

    private static void ExpectRelay(int state, SessionService.ConsoleUser user, bool full, SessionService.RelayMode expected)
    {
        if (SessionService.SelectRelayMode(state, user, full) != expected)
            throw new InvalidOperationException("Unexpected console relay decision: " + state + ", " + user + ", " + full);
    }

    private sealed class StubAudioClient : DesktopHost.WasapiLoopback.IAudioClient
    {
        public int Initialize(int shareMode, uint streamFlags, long hnsBufferDuration, long hnsPeriodicity, IntPtr pFormat, ref Guid audioSessionGuid) { return 0; }
        public int GetBufferSize(out uint pNumBufferFrames) { pNumBufferFrames = 0; return 0; }
        public int GetStreamLatency(out long phnsLatency) { phnsLatency = 0; return 0; }
        public int GetCurrentPadding(out uint pNumPaddingFrames) { pNumPaddingFrames = 0; return 0; }
        public int IsFormatSupported(int shareMode, IntPtr pFormat, out IntPtr ppClosestMatch) { ppClosestMatch = IntPtr.Zero; return 0; }
        public int GetMixFormat(out IntPtr ppDeviceFormat) { ppDeviceFormat = IntPtr.Zero; return 0; }
        public int GetDevicePeriod(out long phnsDefaultDevicePeriod, out long phnsMinimumDevicePeriod) { phnsDefaultDevicePeriod = 0; phnsMinimumDevicePeriod = 0; return 0; }
        public int Start() { return 0; }
        public int Stop() { return 0; }
        public int Reset() { return 0; }
        public int SetEventHandle(IntPtr eventHandle) { return 0; }
        public int GetService(ref Guid riid, out object ppv) { ppv = null; return 0; }
    }

    private static void WasapiLoopbackCaptureAndConversionDecisions()
    {
        Type[] comInterfaces = typeof(DesktopHost.WasapiLoopback)
            .GetNestedTypes(BindingFlags.Public | BindingFlags.NonPublic)
            .Where(t => t.IsInterface && t.IsImport).ToArray();
        Check(comInterfaces.Length >= 6, "WASAPI COM interfaces are declared");
        foreach (Type iface in comInterfaces)
        {
            foreach (MethodInfo method in iface.GetMethods())
            {
                bool preserveSig = (method.GetMethodImplementationFlags() & MethodImplAttributes.PreserveSig) != 0;
                Check(preserveSig, iface.Name + "." + method.Name + " must keep [PreserveSig] so COM status codes are not misread");
            }
        }

        ApartmentState observedApartment = ApartmentState.Unknown;
        int mtaExit = -1;
        var staCaller = new Thread(delegate()
        {
            mtaExit = DesktopHost.WasapiLoopback.RunOnMta(delegate()
            {
                observedApartment = Thread.CurrentThread.GetApartmentState();
                return 0;
            });
        });
        staCaller.SetApartmentState(ApartmentState.STA);
        staCaller.Start();
        staCaller.Join();
        Check(mtaExit == 0 && observedApartment == ApartmentState.MTA,
            "STA callers hop onto an MTA thread before activating virtual loopback");

        byte[] blob = DesktopHost.WasapiLoopback.BuildProcessLoopbackBlob(4242);
        Check(blob.Length == 12 &&
            BitConverter.ToInt32(blob, 0) == 1 &&
            BitConverter.ToInt32(blob, 4) == 4242 &&
            BitConverter.ToInt32(blob, 8) == 1,
            "process-loopback blob excludes the helper process tree");

        byte[] wfx = DesktopHost.WasapiLoopback.BuildPcm16WaveFormat(48000, 2);
        int parsedRate, parsedCh;
        bool parsedFloat;
        Check(wfx.Length == 18 &&
            DesktopHost.WasapiLoopback.TryParseMixFormat(wfx, out parsedRate, out parsedCh, out parsedFloat) &&
            parsedRate == 48000 && parsedCh == 2 && !parsedFloat,
            "16-bit stereo PCM WAVEFORMATEX round-trips cleanly");

        byte[] header = DesktopHost.WasapiLoopback.BuildStreamHeader(48000, 2);
        Check(header.SequenceEqual(new byte[] { 0, 0, 0xBB, 0x80, 0, 2, 0, 16 }),
            "stream header encodes big-endian sample rate, channels, and 16-bit depth");

        var processStub = new StubAudioClient();
        var endpointStub = new StubAudioClient();
        bool endpointCalled = false;
        DesktopHost.WasapiLoopback.IAudioClient chosen;
        int chosenRate, chosenCh;
        bool chosenFloat;
        bool okPrimary = DesktopHost.WasapiLoopback.SelectCaptureSource(
            (out DesktopHost.WasapiLoopback.IAudioClient c, out int r, out int ch, out bool fl) =>
                { c = processStub; r = 48000; ch = 2; fl = false; return true; },
            (out DesktopHost.WasapiLoopback.IAudioClient c, out int r, out int ch, out bool fl) =>
                { endpointCalled = true; c = endpointStub; r = 44100; ch = 2; fl = true; return true; },
            out chosen, out chosenRate, out chosenCh, out chosenFloat);
        Check(okPrimary && ReferenceEquals(chosen, processStub) && !endpointCalled && !chosenFloat && chosenRate == 48000,
            "pre-mute process loopback is preferred over endpoint loopback");

        bool okFallback = DesktopHost.WasapiLoopback.SelectCaptureSource(
            (out DesktopHost.WasapiLoopback.IAudioClient c, out int r, out int ch, out bool fl) =>
                { c = null; r = 0; ch = 0; fl = false; return false; },
            (out DesktopHost.WasapiLoopback.IAudioClient c, out int r, out int ch, out bool fl) =>
                { c = endpointStub; r = 44100; ch = 2; fl = true; return true; },
            out chosen, out chosenRate, out chosenCh, out chosenFloat);
        Check(okFallback && ReferenceEquals(chosen, endpointStub) && chosenFloat && chosenRate == 44100,
            "endpoint loopback acts as fallback when virtual process loopback is unavailable");

        byte[] floatSrc = new byte[16];
        Buffer.BlockCopy(BitConverter.GetBytes(0.5f), 0, floatSrc, 0, 4);
        Buffer.BlockCopy(BitConverter.GetBytes(-1.75f), 0, floatSrc, 4, 4);
        Buffer.BlockCopy(BitConverter.GetBytes(float.NaN), 0, floatSrc, 8, 4);
        Buffer.BlockCopy(BitConverter.GetBytes(2.25f), 0, floatSrc, 12, 4);
        byte[] dest = new byte[8];
        int written = DesktopHost.WasapiLoopback.ConvertPacketToPcm16(floatSrc, 2, 2, 2, true, 0u, dest);
        Check(written == 8 &&
            BitConverter.ToInt16(dest, 0) == 16383 &&
            BitConverter.ToInt16(dest, 2) == -32767 &&
            BitConverter.ToInt16(dest, 4) == 0 &&
            BitConverter.ToInt16(dest, 6) == 32767,
            "float32 packets clamp out-of-range values and silence NaN samples");

        DesktopHost.WasapiLoopback.ConvertPacketToPcm16(floatSrc, 2, 2, 2, true, DesktopHost.WasapiLoopback.SilentBufferFlag, dest);
        Check(dest.All(b => b == 0), "AUDCLNT_BUFFERFLAGS_SILENT clears dirty output bytes");

        byte[] pcmSrc = new byte[4];
        Buffer.BlockCopy(BitConverter.GetBytes((short)12345), 0, pcmSrc, 0, 2);
        Buffer.BlockCopy(BitConverter.GetBytes((short)-23456), 0, pcmSrc, 2, 2);
        DesktopHost.WasapiLoopback.ConvertPacketToPcm16(pcmSrc, 1, 2, 2, false, 0u, dest);
        Check(BitConverter.ToInt16(dest, 0) == 12345 && BitConverter.ToInt16(dest, 2) == -23456,
            "16-bit PCM packets pass through intact");
    }
}
