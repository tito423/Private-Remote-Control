package app.privateserver.mobile;

/**
 * Pure-Java unit tests for ReconnectPolicy: exponential backoff, 60 s window cap,
 * resume -> fresh-stream fallback on console changes, and every terminal stop condition.
 */
public final class ReconnectPolicyTest {
    public static void main(String[] args) {
        testExponentialBackoffAndCap();
        testSixtySecondWindowAndManualFallback();
        testResetAfterReconnectRestartsBackoff();
        testNetworkBlipResumesThenFallsBackToFreshStreamOnRetryable410();
        testConsoleChangeEndEventOpensFreshStreamDirectly();
        testNeverRetriesAfterUserOrServerStop();
        testNeverRetriesAfterRevokedUntrustedOrAuthFailure();
        testUnannotated410FromResumeFailsClosed();
        testRebootModeWindowAndPace();
        System.out.println("9 ReconnectPolicy unit tests passed");
    }

    private static void testExponentialBackoffAndCap() {
        long[] expected = {500L, 1_000L, 2_000L, 4_000L, 4_000L, 4_000L};
        for (int i = 0; i < expected.length; i++) {
            check(ReconnectPolicy.backoffDelayMs(i) == expected[i],
                "attempt " + i + " expected " + expected[i] + " ms, got " + ReconnectPolicy.backoffDelayMs(i));
        }
        ReconnectPolicy policy = new ReconnectPolicy();
        long now = 10_000L;
        for (int i = 0; i < expected.length; i++) {
            ReconnectPolicy.Decision d = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, false, true, 503,
                    "console-changed", "console-changed", Boolean.TRUE),
                now);
            check(d.action == ReconnectPolicy.Action.OPEN_FRESH_STREAM, "503 console-changed must open fresh stream");
            check(d.delayMs == expected[i], "step " + i + " delay expected " + expected[i] + ", got " + d.delayMs);
            check(d.attempt == i + 1, "attempt count must increment");
            now += d.delayMs;
        }
    }

    private static void testSixtySecondWindowAndManualFallback() {
        ReconnectPolicy policy = new ReconnectPolicy();
        long start = 1_000L;
        long now = start;
        int retries = 0;
        ReconnectPolicy.Decision last = null;
        while (retries < 100) {
            last = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, false, true, 503,
                    "console-changed", "console-changed", Boolean.TRUE),
                now);
            if (!last.shouldRetry()) break;
            check(now + last.delayMs <= start + ReconnectPolicy.MAX_WINDOW_MS,
                "delay must never sleep past the 60 s window");
            now += last.delayMs;
            retries++;
        }
        check(last != null && last.action == ReconnectPolicy.Action.STOP_MANUAL,
            "exhausting 60 s must fall back to manual tap screen");
        check(now == start + ReconnectPolicy.MAX_WINDOW_MS,
            "window must stop cleanly at 60 s, stopped at " + (now - start));
        check(retries >= 15 && retries <= 20, "expected ~17 retries in 60 s, got " + retries);
        check(!policy.isActive(), "policy resets after manual fallback");
    }

    private static void testResetAfterReconnectRestartsBackoff() {
        ReconnectPolicy policy = new ReconnectPolicy();
        ReconnectPolicy.Failure transientDrop = new ReconnectPolicy.Failure(
            false, false, false, false, true, false, 0, "", "", null);
        check(policy.onFailure(transientDrop, 100L).delayMs == 500L, "first delay is 500 ms");
        check(policy.onFailure(transientDrop, 600L).delayMs == 1_000L, "second delay is 1000 ms");
        policy.reset();
        check(!policy.isActive() && policy.attempts() == 0, "reset clears active state");
        ReconnectPolicy.Decision after = policy.onFailure(transientDrop, 50_000L);
        check(after.delayMs == 500L && after.attempt == 1, "backoff restarts at 500 ms after connect");
    }

    private static void testNetworkBlipResumesThenFallsBackToFreshStreamOnRetryable410() {
        ReconnectPolicy policy = new ReconnectPolicy();
        ReconnectPolicy.Decision first = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, false, false, true, false, 0, "", "", null),
            1_000L);
        check(first.action == ReconnectPolicy.Action.RESUME_SESSION, "blip with resume token must try resume first");
        check(first.delayMs == 500L, "first retry delay is 500 ms");

        // Server ended the protected desktop session while socket was detached and replies 410 retryable=true.
        ReconnectPolicy.Decision second = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, true, false, true, true, 410,
                "protected-desktop-disconnected", "console-changed", Boolean.TRUE),
            1_500L);
        check(second.action == ReconnectPolicy.Action.OPEN_FRESH_STREAM,
            "retryable 410 from /resume must switch to opening a fresh stream");
        check(second.delayMs == 1_000L && second.attempt == 2,
            "backoff continues inside the same 60 s window");
    }

    private static void testConsoleChangeEndEventOpensFreshStreamDirectly() {
        ReconnectPolicy policy = new ReconnectPolicy();
        for (String reason : new String[]{"console-changed", "sign-in-handoff-failed", "protected-desktop-disconnected"}) {
            policy.reset();
            ReconnectPolicy.Decision d = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, true, true, 0,
                    reason, "console-changed", Boolean.TRUE),
                2_000L);
            check(d.action == ReconnectPolicy.Action.OPEN_FRESH_STREAM,
                reason + " must skip dead resume and open a fresh stream");
            check(d.delayMs == 500L, "first delay is 500 ms");
            check(ReconnectPolicy.isConsoleReason(d.reason, d.category), "must classify as console reason");
        }
    }

    private static void testNeverRetriesAfterUserOrServerStop() {
        ReconnectPolicy policy = new ReconnectPolicy();
        ReconnectPolicy.Decision userStop = policy.onFailure(
            new ReconnectPolicy.Failure(true, false, false, false, true, false, 0, "", "", null),
            1_000L);
        check(userStop.action == ReconnectPolicy.Action.STOP_TERMINAL, "user Stop must never retry");

        String[] stopReasons = {
            "local-stopped", "admin-stopped", "client-stopped",
            "replaced-by-same-device", "view-only-ended",
            "resume-rejected", "session-unavailable"
        };
        for (String reason : stopReasons) {
            ReconnectPolicy.Decision d = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, true, true, 0,
                    reason, "stopped", Boolean.FALSE),
                1_000L);
            check(d.action == ReconnectPolicy.Action.STOP_TERMINAL, reason + " must never auto-reconnect");
            check(ReconnectPolicy.isStoppedReason(d.reason, d.category), reason + " must be recognized as stopped");
            check(!policy.isActive(), "terminal stop must not leave recovery active");
        }

        // Explicit retryable=false must stop even for an unrecognized reason.
        ReconnectPolicy.Decision unknownNonRetryable = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, false, false, true, true, 0,
                "custom-stop", "ended", Boolean.FALSE),
            1_000L);
        check(unknownNonRetryable.action == ReconnectPolicy.Action.STOP_TERMINAL,
            "explicit retryable=false must never retry");
    }

    private static void testNeverRetriesAfterRevokedUntrustedOrAuthFailure() {
        ReconnectPolicy policy = new ReconnectPolicy();
        for (String reason : new String[]{"revoked", "untrusted", "device-changed"}) {
            ReconnectPolicy.Decision d = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, true, true, 0,
                    reason, "revoked", Boolean.FALSE),
                1_000L);
            check(d.action == ReconnectPolicy.Action.STOP_TERMINAL, reason + " must never auto-reconnect");
            check(ReconnectPolicy.isRevokedReason(d.reason, d.category), reason + " must classify as revoked");
        }
        for (int status : new int[]{401, 403}) {
            ReconnectPolicy.Decision d = policy.onFailure(
                new ReconnectPolicy.Failure(false, false, false, false, true, false, status,
                    "", "", Boolean.TRUE),
                1_000L);
            check(d.action == ReconnectPolicy.Action.STOP_TERMINAL, "HTTP " + status + " must never auto-reconnect");
        }
        ReconnectPolicy.Decision authFlag = policy.onFailure(
            new ReconnectPolicy.Failure(false, true, false, true, false, false, 0, "", "", null),
            1_000L);
        check(authFlag.action == ReconnectPolicy.Action.STOP_TERMINAL, "authFailed flag must never auto-reconnect");
    }

    private static void testUnannotated410FromResumeFailsClosed() {
        ReconnectPolicy policy = new ReconnectPolicy();
        ReconnectPolicy.Decision d = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, true, false, true, true, 410, "", "", null),
            1_000L);
        check(d.action == ReconnectPolicy.Action.STOP_TERMINAL,
            "unannotated 410 from older server must fail closed and not auto-retry");
    }

    private static void testRebootModeWindowAndPace() {
        ReconnectPolicy policy = new ReconnectPolicy();
        policy.enterRebootMode(10_000L);
        check(policy.isRebootMode() && policy.isActive(), "reboot mode activates recovery");
        ReconnectPolicy.Decision d1 = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, false, true, false, false, 0, "", "", null),
            18_000L);
        check(d1.action == ReconnectPolicy.Action.RELOAD_SCREENS, "reboot mode reloads screens");
        check(d1.delayMs == ReconnectPolicy.REBOOT_DELAY_MS, "reboot mode uses fixed 5 s interval");

        ReconnectPolicy.Decision expired = policy.onFailure(
            new ReconnectPolicy.Failure(false, false, false, true, false, false, 0, "", "", null),
            10_000L + ReconnectPolicy.REBOOT_MAX_WINDOW_MS);
        check(expired.action == ReconnectPolicy.Action.STOP_MANUAL, "reboot mode stops after 180 s");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
