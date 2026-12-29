package app.privateserver.mobile;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Decides whether a dropped remote-desktop stream should resume in place, open a fresh
 * stream, or stop and wait for a manual tap. Keeps exponential backoff and the recovery
 * window out of DesktopActivity so both can be unit-tested directly.
 */
final class ReconnectPolicy {
    // Backoff doubles 0.5 s -> 1 s -> 2 s -> 4 s (capped) so lock-screen and sign-in
    // handoffs come back quickly without hammering the server.
    static final long INITIAL_DELAY_MS = 500L;
    static final long MAX_DELAY_MS = 4_000L;
    // Total auto-recovery budget across console/session changes or a short network blip.
    static final long MAX_WINDOW_MS = 60_000L;
    // Explicit remote restart polls every 5 s for up to 3 minutes.
    static final long REBOOT_DELAY_MS = 5_000L;
    static final long REBOOT_MAX_WINDOW_MS = 180_000L;

    // Set.of needs Android 11 (API 30); minSdk is 26, so build the sets the portable way.
    private static Set<String> setOf(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }

    private static final Set<String> STOPPED_REASONS = setOf(
        "local-stopped",
        "admin-stopped",
        "client-stopped",
        "replaced-by-same-device",
        "view-only-ended",
        "resume-rejected",
        "session-unavailable"
    );
    private static final Set<String> REVOKED_REASONS = setOf(
        "revoked",
        "untrusted",
        "device-changed"
    );
    private static final Set<String> CONSOLE_REASONS = setOf(
        "console-changed",
        "sign-in-handoff-failed",
        "protected-desktop-disconnected"
    );

    enum Action {
        RESUME_SESSION,
        OPEN_FRESH_STREAM,
        RELOAD_SCREENS,
        STOP_MANUAL,
        STOP_TERMINAL
    }

    static final class Failure {
        final boolean userStopped;
        final boolean authFailed;
        final boolean fromResume;
        final boolean fromLoadScreens;
        final boolean canResumeExisting;
        final boolean sessionEndedOnServer;
        final int httpStatus;
        final String reason;
        final String category;
        final Boolean retryable;

        Failure(boolean userStopped, boolean authFailed, boolean fromResume, boolean fromLoadScreens,
                boolean canResumeExisting, boolean sessionEndedOnServer, int httpStatus,
                String reason, String category, Boolean retryable) {
            this.userStopped = userStopped;
            this.authFailed = authFailed;
            this.fromResume = fromResume;
            this.fromLoadScreens = fromLoadScreens;
            this.canResumeExisting = canResumeExisting;
            this.sessionEndedOnServer = sessionEndedOnServer;
            this.httpStatus = httpStatus;
            this.reason = reason == null ? "" : reason;
            this.category = category == null ? "" : category;
            this.retryable = retryable;
        }
    }

    static final class Decision {
        final Action action;
        final long delayMs;
        final int attempt;
        final long remainingMs;
        final String reason;
        final String category;

        private Decision(Action action, long delayMs, int attempt, long remainingMs, String reason, String category) {
            this.action = action;
            this.delayMs = delayMs;
            this.attempt = attempt;
            this.remainingMs = remainingMs;
            this.reason = reason == null ? "" : reason;
            this.category = category == null ? "" : category;
        }

        boolean shouldRetry() {
            return action == Action.RESUME_SESSION
                || action == Action.OPEN_FRESH_STREAM
                || action == Action.RELOAD_SCREENS;
        }

        static Decision retry(Action action, long delayMs, int attempt, long remainingMs, String reason, String category) {
            return new Decision(action, delayMs, attempt, remainingMs, reason, category);
        }

        static Decision stop(Action action, String reason, String category) {
            return new Decision(action, 0L, 0, 0L, reason, category);
        }
    }

    private long windowStartedMs = -1L;
    private int attempt = 0;
    private boolean rebootMode = false;

    void reset() {
        windowStartedMs = -1L;
        attempt = 0;
        rebootMode = false;
    }

    void enterRebootMode(long nowMs) {
        rebootMode = true;
        windowStartedMs = nowMs;
        attempt = 0;
    }

    boolean isActive() {
        return windowStartedMs >= 0L;
    }

    boolean isRebootMode() {
        return rebootMode;
    }

    int attempts() {
        return attempt;
    }

    static long backoffDelayMs(int attemptIndex) {
        int shift = Math.min(3, Math.max(0, attemptIndex));
        return Math.min(MAX_DELAY_MS, INITIAL_DELAY_MS << shift);
    }

    static boolean isStoppedReason(String reason, String category) {
        return "stopped".equals(category) || STOPPED_REASONS.contains(reason);
    }

    static boolean isRevokedReason(String reason, String category) {
        return "revoked".equals(category) || REVOKED_REASONS.contains(reason);
    }

    static boolean isConsoleReason(String reason, String category) {
        return "console-changed".equals(category) || CONSOLE_REASONS.contains(reason);
    }

    Decision onFailure(Failure failure, long nowMs) {
        if (failure.userStopped) {
            reset();
            return Decision.stop(Action.STOP_TERMINAL, "client-stopped", "stopped");
        }
        if (failure.authFailed || failure.httpStatus == 401 || failure.httpStatus == 403) {
            reset();
            String reason = failure.reason.isEmpty() ? "auth-failed" : failure.reason;
            return Decision.stop(Action.STOP_TERMINAL, reason, "revoked");
        }
        if (isRevokedReason(failure.reason, failure.category)) {
            reset();
            return Decision.stop(Action.STOP_TERMINAL, failure.reason, "revoked");
        }
        if (isStoppedReason(failure.reason, failure.category)) {
            reset();
            return Decision.stop(Action.STOP_TERMINAL, failure.reason, "stopped");
        }
        if (Boolean.FALSE.equals(failure.retryable)) {
            reset();
            return Decision.stop(Action.STOP_TERMINAL, failure.reason, failure.category);
        }
        // Fail-closed: an unannotated 410 from /api/desktop/resume (e.g. an older server) must
        // not auto-retry because it cannot distinguish Stop/Revoke from a console change.
        if (failure.fromResume && failure.httpStatus == 410 && !Boolean.TRUE.equals(failure.retryable)) {
            reset();
            return Decision.stop(Action.STOP_TERMINAL, failure.reason, "stopped");
        }

        if (windowStartedMs < 0L) windowStartedMs = nowMs;
        long budgetMs = rebootMode ? REBOOT_MAX_WINDOW_MS : MAX_WINDOW_MS;
        long elapsedMs = Math.max(0L, nowMs - windowStartedMs);
        if (elapsedMs >= budgetMs) {
            reset();
            return Decision.stop(Action.STOP_MANUAL, failure.reason, failure.category);
        }

        long remainingMs = budgetMs - elapsedMs;
        long rawDelay = rebootMode ? REBOOT_DELAY_MS : backoffDelayMs(attempt);
        long delayMs = Math.min(rawDelay, remainingMs);
        attempt++;

        Action nextAction;
        if (failure.fromLoadScreens || rebootMode) {
            nextAction = Action.RELOAD_SCREENS;
        } else if (failure.canResumeExisting && !failure.sessionEndedOnServer) {
            nextAction = Action.RESUME_SESSION;
        } else {
            nextAction = Action.OPEN_FRESH_STREAM;
        }
        return Decision.retry(nextAction, delayMs, attempt, remainingMs, failure.reason, failure.category);
    }
}
