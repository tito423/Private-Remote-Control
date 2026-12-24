using System;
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
