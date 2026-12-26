package app.privateserver.mobile;

import android.net.Uri;
import android.os.SystemClock;
import java.io.InputStream;
import java.net.HttpURLConnection;
import org.json.JSONObject;

/**
 * Shared long-polling loop for laptop alert routes.
 * Holds a blocked socket read without a wake lock; incoming packets wake the CPU,
 * and the caller pulses a short timed wake lock only around each exchange.
 */
final class LaptopPoll {
    /** Seconds the server holds an unchanged request open. */
    static final int WAIT_SECONDS = 240;
    private static final long WAIT_MS = WAIT_SECONDS * 1_000L;
    /** Extra read margin past the server hold for slow TLS or JSON responses. */
    private static final int READ_TIMEOUT_EXTRA_MS = 30_000;
    private static final int READ_TIMEOUT_MS = WAIT_SECONDS * 1_000 + READ_TIMEOUT_EXTRA_MS;
    /** Socket timeouts pause while the CPU sleeps, so a request open for longer than this is on a dead connection. */
    static final long STALE_AFTER_MS = WAIT_MS + 60_000L;
    /** Older servers omit the cursor and reply immediately; wait 5 minutes instead of busy-polling. */
    private static final long LEGACY_POLL_DELAY_MS = 5 * 60_000L;
    /** Waits after consecutive failures or refusals, so a laptop that is off costs almost nothing. */
    private static final long[] BACKOFF_MS = { 5_000L, 15_000L, 30_000L, 60_000L, 5 * 60_000L };

    interface Callbacks {
        boolean active();
        void onReply(JSONObject body) throws Exception;
        void onClear();
        void onAnswered();
        void onFailed();
        void onClose();
    }

    private final Remote remote;
    private final String route;
    private final int maxBodyBytes;
    private final boolean requireCursor;
    private final Runnable pulseWakeLock;
    private final Callbacks callbacks;
    private final Thread worker;
    private final Object sleepLock = new Object();

    private boolean wakeRequested;
    private volatile boolean sleeping;
    private volatile boolean closed;
    private volatile boolean failing;
    private volatile HttpURLConnection connection;
    /** On the clock that keeps counting while the phone sleeps. */
    private volatile long requestStartedAt;
    private int failures;

    LaptopPoll(Remote remote, String threadName, String route, int maxBodyBytes,
            boolean requireCursor, Runnable pulseWakeLock, Callbacks callbacks) {
        this.remote = remote;
        this.route = route;
        this.maxBodyBytes = maxBodyBytes;
        this.requireCursor = requireCursor;
        this.pulseWakeLock = pulseWakeLock;
        this.callbacks = callbacks;
        worker = new Thread(this::poll, threadName);
        worker.start();
    }

    boolean running() { return worker.isAlive(); }
    /** True when the last request got no usable reply. A refusal is a reply. */
    boolean failing() { return failing; }

    /** Ends a wait between attempts, and replaces a request that should have been answered long ago. */
    void checkUp() {
        if (connection != null && SystemClock.elapsedRealtime() - requestStartedAt > STALE_AFTER_MS) reconnect();
        else if (sleeping) endPause();
    }

    /** Drops the open request, if any, and starts the next one without waiting. */
    void reconnect() {
        endPause();
        dropConnection();
    }

    private void endPause() {
        synchronized (sleepLock) {
            wakeRequested = true;
            sleepLock.notifyAll();
        }
    }

    private void dropConnection() {
        HttpURLConnection open = connection;
        // Closing a TLS connection may write to the network, which Android refuses on the main thread.
        if (open != null) new Thread(open::disconnect, "alert-disconnect").start();
    }

    void close() {
        closed = true;
        worker.interrupt();
        reconnect();
        callbacks.onClose();
    }

    private void poll() {
        String cursor = "";
        while (!closed && callbacks.active()) {
            HttpURLConnection request = null;
            long delay = 0;
            try {
                // Keep the CPU awake briefly while fetching any challenge nonce and sending the request.
                pulseWakeLock.run();
                String suffix = route + "?after=" + Uri.encode(cursor) + "&wait=" + WAIT_SECONDS;
                request = remote.connection("GET", suffix);
                request.setReadTimeout(READ_TIMEOUT_MS);
                requestStartedAt = SystemClock.elapsedRealtime();
                connection = request;
                if (closed) return;
                int status = request.getResponseCode();
                if (closed) return;
                // Refresh the timed lock as soon as a reply wakes the phone so handling and the next send finish.
                pulseWakeLock.run();
                failing = false;
                callbacks.onAnswered();
                if (status == 403 || status == 404 || status == 409) {
                    if (status == 403 || status == 404) {
                        cursor = "";
                        callbacks.onClear();
                    }
                    delay = nextBackoff();
                } else {
                    Remote.requireOk(request);
                    try (InputStream body = request.getInputStream()) {
                        JSONObject result = new JSONObject(Remote.read(body, maxBodyBytes));
                        String nextCursor = result.isNull("cursor") ? "" : result.optString("cursor", "");
                        if (requireCursor && nextCursor.isEmpty()) {
                            cursor = "";
                            delay = LEGACY_POLL_DELAY_MS;
                        } else {
                            cursor = result.getString("cursor");
                        }
                        if (closed) return;
                        callbacks.onReply(result);
                        failures = 0;
                    }
                }
            } catch (Exception error) {
                if (closed) return;
                failing = true;
                callbacks.onFailed();
                delay = nextBackoff();
            } finally {
                connection = null;
                if (request != null) request.disconnect();
            }
            if (delay > 0 && !closed) pause(delay);
        }
    }

    private long nextBackoff() {
        return BACKOFF_MS[Math.min(failures++, BACKOFF_MS.length - 1)];
    }

    private void pause(long delayMs) {
        long deadline = SystemClock.elapsedRealtime() + delayMs;
        synchronized (sleepLock) {
            sleeping = true;
            try {
                while (!closed && !wakeRequested) {
                    long remaining = deadline - SystemClock.elapsedRealtime();
                    if (remaining <= 0) break;
                    sleepLock.wait(remaining);
                }
            } catch (InterruptedException ignored) {
            } finally {
                sleeping = false;
                wakeRequested = false;
            }
        }
    }
}
