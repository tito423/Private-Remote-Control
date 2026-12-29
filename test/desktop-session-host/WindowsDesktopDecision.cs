using System;
using System.ComponentModel;
using System.Diagnostics;
using System.ServiceProcess;
using System.Threading.Tasks;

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
        StopBarFolds();
        Expect(SessionService.ConsoleLocked, "Default", true);
        Expect(SessionService.ConsoleLocked, "Winlogon", true);
        Expect(SessionService.ConsoleUnlocked, "Winlogon", true);
        Expect(SessionService.ConsoleUnlocked, "Default", false);
        Expect(-1, "Default", false);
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
}
