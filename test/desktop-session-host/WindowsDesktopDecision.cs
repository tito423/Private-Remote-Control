using System;

internal static class WindowsDesktopDecision
{
    private static void Main()
    {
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
