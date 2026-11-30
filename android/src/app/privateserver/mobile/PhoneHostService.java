package app.privateserver.mobile;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Display;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Publishes availability, then shares only after an in-person decision and fresh system consent. */
public final class PhoneHostService extends Service {
    private static final String CHANNEL = "phone-host-sharing";
    private static final String STOP = "app.privateserver.mobile.PHONE_HOST_STOP";
    private static final int NOTIFICATION = 804;
    static final String FROM_BOOT = "from-boot";
    private static final long SHOT_INTERVAL_MS = 340;
    private static final long AUTO_CONSENT_MS = 8000;
    private static PhoneHostService current;
    private static Runnable observer;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newFixedThreadPool(4);
    private final HandlerThread captureThread = new HandlerThread("phone-host-projection");
    private final Object retry = new Object();
    private final AtomicBoolean frameInFlight = new AtomicBoolean();
    private volatile boolean running;
    private Handler captureWorker;
    private boolean receiverRegistered;
    private String address;
    private PhoneRelayClient client;
    private volatile Link link;
    private JSONObject pending;
    private String deciding;
    private volatile Capture capture;

    private static final class Link {
        final String id;
        final AtomicBoolean closing = new AtomicBoolean();
        Link(String id) { this.id = id; }
    }

    private static final class Capture {
        final Link link;
        final String viewer;
        final AtomicReference<byte[]> latest = new AtomicReference<>();
        volatile boolean approved;
        volatile boolean unattended; // accessibility screenshots, no MediaProjection
        volatile boolean viewOnly = true;
        int quality = PhoneHostFrames.INITIAL_QUALITY; // capture worker only
        PhoneHostProjection projection; // capture worker only

        Capture(Link link, String viewer) {
            this.link = link;
            this.viewer = viewer;
        }
    }

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction()) && !control()) stopHosting(true);
        }
    };

    static void observe(Runnable callback) { observer = callback; }
    static void unobserve(Runnable callback) { if (observer == callback) observer = null; }
    static PhoneHostService active() { return current; }
    String pendingId() { return pending == null ? null : pending.optString("id"); }
    String viewerDevice() { return pending == null ? null : pending.optString("deviceId", null); }
    String viewerName() { return pending == null ? "" : pending.optString("name"); }
    boolean deciding() { return deciding != null; }
    boolean sharing() { return capture != null && capture.approved; }
    boolean online() { return link != null; }

    static boolean canNotify(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return manager.areNotificationsEnabled() &&
            (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    @Override public void onCreate() {
        super.onCreate();
        DeviceAuth.init(this);
        captureThread.start();
        captureWorker = new Handler(captureThread.getLooper());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            if (intent != null) PhoneHostTrust.forget(this);
            stopHosting();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        address = intent.getStringExtra(PhoneRelayClient.ADDRESS);
        try {
            client = new PhoneRelayClient(address);
            if (!canNotify(this) || (!screenAvailable() && !control())) throw new IllegalStateException();
            PhoneHostTrust.remember(this, address);
            foreground(false);
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, filter, RECEIVER_NOT_EXPORTED);
            else registerReceiver(screenOff, filter);
            receiverRegistered = true;
            running = true;
            current = this;
            network.execute(this::poll);
            notifyObserver();
        } catch (Exception error) {
            stopHosting();
        }
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private Context localized() { return AppSettings.localizedContext(this); }

    private void foreground(boolean sharing) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        Context language = localized();
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
            language.getString(R.string.phone_host_title), NotificationManager.IMPORTANCE_DEFAULT));
        if (!canNotify(this)) throw new IllegalStateException("Phone sharing notification disabled");
        Notification notice = notification(language, sharing);
        if (Build.VERSION.SDK_INT >= 29) {
            int type = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
            if (sharing) type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
            startForeground(NOTIFICATION, notice, type);
        } else {
            startForeground(NOTIFICATION, notice);
        }
    }

    private Notification notification(Context language, boolean sharing) {
        Intent open = new Intent(this, PhoneHostSettingsActivity.class)
            .putExtra(PhoneRelayClient.ADDRESS, address);
        Intent stop = new Intent(this, PhoneHostService.class).setAction(STOP);
        PendingIntent openAction = PendingIntent.getActivity(this, NOTIFICATION, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopAction = PendingIntent.getService(this, NOTIFICATION, stop, PendingIntent.FLAG_IMMUTABLE);
        int state = sharing ? R.string.phone_host_active : pending == null
            ? R.string.phone_host_waiting : R.string.phone_host_request;
        String text = state == R.string.phone_host_request
            ? language.getString(state, viewerName()) : language.getString(state);
        return new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(language.getString(R.string.phone_host_title))
            .setContentText(text)
            .setContentIntent(openAction)
            .setDeleteIntent(stopAction)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null, language.getString(R.string.phone_host_stop), stopAction).build())
            .build();
    }

    private void updateNotice() {
        if (running) getSystemService(NotificationManager.class).notify(NOTIFICATION, notification(localized(), sharing()));
        notifyObserver();
    }

    private boolean screenAvailable() {
        return getSystemService(PowerManager.class).isInteractive() &&
            !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    @SuppressWarnings("deprecation")
    private Point size() {
        Point result = new Point();
        getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(result);
        return result;
    }

    private void poll() {
        long backoff = 1000;
        while (running) {
            Link registration = null;
            try {
                Point screen = size();
                registration = new Link(client.connect(screen.x, screen.y, control()));
                Link connected = registration;
                ui.post(() -> {
                    if (!running || connected.closing.get()) return;
                    link = connected;
                    updateNotice();
                });
                long revision = -1;
                while (running && !connected.closing.get()) {
                    JSONObject state = client.events(connected.id, revision);
                    if (!canNotify(this)) {
                        ui.post(this::stopHosting);
                        break;
                    }
                    org.json.JSONArray input = state.optJSONArray("input");
                    if (input != null && input.length() > 0) ui.post(() -> apply(connected, input));
                    long next = state.getLong("revision");
                    if (next != revision) {
                        JSONObject viewer = state.optJSONObject("viewer");
                        ui.post(() -> receive(connected, viewer));
                        revision = next;
                    }
                    backoff = 1000;
                }
            } catch (Exception error) {
                // A new connection starts in the lobby with a new ID and no capture grant.
            } finally {
                if (registration != null) {
                    Link gone = registration;
                    ui.post(() -> disconnected(gone));
                    closeRemote(gone);
                }
            }
            synchronized (retry) {
                if (!running) return;
                try { retry.wait(backoff); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            backoff = Math.min(10_000, backoff * 2);
        }
    }

    private void receive(Link connected, JSONObject viewer) {
        if (!running || link != connected || connected.closing.get()) return;
        pending = viewer;
        String viewerId = pendingId();
        if (deciding != null && !deciding.equals(viewerId)) deciding = null;
        if (capture != null && !capture.viewer.equals(viewerId)) releaseCapture();
        if (!canNotify(this)) { stopHosting(); return; }
        updateNotice();
        if (viewer != null && !viewer.optBoolean("approved") && deciding == null && capture == null && control() &&
                PhoneHostTrust.trusted(this, viewer.optString("deviceId"))) {
            autoShare(viewerId);
        }
    }

    // ---------- trusted viewer, no one at this phone ----------

    static boolean control() {
        PhoneControlService service = PhoneControlService.active();
        return service != null;
    }

    private void autoShare(String viewer) {
        deciding = viewer;
        notifyObserver();
        if (screenAvailable()) {
            // Full-speed capture: ask Android, and let our accessibility service press «Start now» for our app only.
            PhoneControlService.armConsent();
            try {
                startActivity(new Intent(this, PhoneHostSettingsActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(PhoneRelayClient.ADDRESS, address)
                    .putExtra(PhoneHostSettingsActivity.AUTO_VIEWER, viewer));
            } catch (RuntimeException error) {
                PhoneControlService.disarmConsent();
            }
            ui.postDelayed(() -> autoFallback(viewer), AUTO_CONSENT_MS);
        } else {
            autoFallback(viewer);
        }
    }

    /** No projection (locked screen, dialog not pressed, or refused by Android): use accessibility screenshots. */
    void autoFallback(String viewer) {
        PhoneControlService.disarmConsent();
        if (capture != null || !matchesPending(viewer) || !viewer.equals(deciding)) return;
        if (!PhoneControlService.canScreenshot()) { refuse(viewer); return; }
        Capture session = new Capture(link, viewer);
        session.unattended = true;
        session.viewOnly = pending.optBoolean("viewOnly", true);
        capture = session;
        captureWorker.post(() -> shoot(session));
        network.execute(() -> confirm(session));
    }

    private void switchToScreenshots(Capture old) {
        if (capture != old || !old.approved || !PhoneControlService.canScreenshot()) { stopHosting(!screenAvailable()); return; }
        Capture session = new Capture(old.link, old.viewer);
        session.unattended = true;
        session.viewOnly = old.viewOnly;
        session.approved = true;
        captureWorker.post(() -> { if (old.projection != null) old.projection.close(); });
        capture = session;
        captureWorker.post(() -> shoot(session));
    }

    private void shoot(Capture session) {
        if (!running || capture != session) return;
        PhoneControlService service = PhoneControlService.active();
        if (service == null) { ui.post(() -> { if (capture == session) stopHosting(); }); return; }
        service.screenshot(captureWorker::post, shot -> {
            if (shot != null) {
                if (capture == session && session.approved) queueFrame(session, encode(session, shot));
                else shot.recycle();
            }
            captureWorker.postDelayed(() -> shoot(session), SHOT_INTERVAL_MS);
        });
    }

    private static byte[] encode(Capture session, android.graphics.Bitmap shot) {
        int width = shot.getWidth(), height = shot.getHeight(), longest = Math.max(width, height);
        int scaledWidth = PhoneHostFrames.scaledEdge(width, longest), scaledHeight = PhoneHostFrames.scaledEdge(height, longest);
        android.graphics.Bitmap scaled = scaledWidth == width && scaledHeight == height ? shot
            : android.graphics.Bitmap.createScaledBitmap(shot, scaledWidth, scaledHeight, true);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(256 * 1024);
        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, session.quality, out);
        if (scaled != shot) scaled.recycle();
        shot.recycle();
        byte[] jpeg = out.toByteArray();
        session.quality = PhoneHostFrames.nextQuality(session.quality, jpeg.length);
        return jpeg;
    }

    private void apply(Link connected, org.json.JSONArray input) {
        Capture session = capture;
        PhoneControlService service = PhoneControlService.active();
        if (!running || link != connected || session == null || !session.approved || session.viewOnly || service == null) return;
        for (int index = 0; index < input.length(); index++) {
            try { service.perform(input.getJSONObject(index)); }
            catch (Exception ignored) { /* one bad event does not end the session */ }
        }
    }

    void stopByOwner() {
        PhoneHostTrust.forget(this);
        stopHosting();
    }

    private void disconnected(Link gone) {
        if (link != gone) return;
        link = null;
        pending = null;
        deciding = null;
        releaseCapture();
        updateNotice();
    }

    boolean beginConsent(String viewer) {
        if (!matchesPending(viewer) || deciding != null || !screenAvailable() || !canNotify(this)) return false;
        deciding = viewer;
        notifyObserver();
        return true;
    }

    private boolean matchesPending(String viewer) {
        return running && link != null && !link.closing.get() && pending != null &&
            !pending.optBoolean("approved") && viewer != null && viewer.equals(pendingId());
    }

    void refuse(String viewer) {
        if (!matchesPending(viewer)) return;
        deciding = viewer;
        Link connected = link;
        notifyObserver();
        network.execute(() -> {
            try { client.decision(connected.id, viewer, false); }
            catch (Exception error) { closeRemote(connected); }
        });
    }

    void share(String viewer, int result, Intent data) {
        PhoneControlService.disarmConsent();
        if (!matchesPending(viewer) || !viewer.equals(deciding) || !screenAvailable() || capture != null) return;
        Capture session = new Capture(link, viewer);
        session.viewOnly = pending.optBoolean("viewOnly", true);
        try {
            foreground(true);
            MediaProjection projection = getSystemService(MediaProjectionManager.class).getMediaProjection(result, data);
            if (projection == null) throw new IllegalStateException("Screen recording permission unavailable");
            capture = session;
            captureWorker.post(() -> startProjection(session, projection));
        } catch (RuntimeException error) {
            stopHosting();
        }
    }

    private void startProjection(Capture session, MediaProjection permission) {
        if (capture != session) { permission.stop(); return; }
        try {
            session.projection = PhoneHostProjection.start(this, permission, captureWorker, new PhoneHostProjection.Listener() {
                @Override public void onJpeg(byte[] jpeg) {
                    if (capture == session && session.approved) queueFrame(session, jpeg);
                }

                @Override public void onStopped() {
                    ui.post(() -> {
                        if (capture != session) return;
                        if (control()) switchToScreenshots(session);
                        else stopHosting(!screenAvailable());
                    });
                }
            });
            ui.post(() -> {
                if (capture == session && running) network.execute(() -> confirm(session));
            });
        } catch (RuntimeException error) {
            ui.post(() -> { if (capture == session) stopHosting(); });
        }
    }

    private void confirm(Capture session) {
        try {
            if (capture != session || session.link.closing.get()) return;
            client.decision(session.link.id, session.viewer, true);
            session.approved = true;
            ui.post(() -> { if (capture == session) updateNotice(); });
        } catch (Exception error) {
            ui.post(() -> { if (capture == session) stopHosting(); });
        }
    }

    private void queueFrame(Capture session, byte[] jpeg) {
        session.latest.set(jpeg);
        ui.post(() -> sendLatest(session));
    }

    private void sendLatest(Capture session) {
        if (!running || capture != session || !frameInFlight.compareAndSet(false, true)) return;
        byte[] jpeg = session.latest.getAndSet(null);
        if (jpeg == null) {
            frameInFlight.set(false);
            return;
        }
        network.execute(() -> {
            try {
                if (capture == session && !session.link.closing.get() && (session.unattended || screenAvailable()) &&
                        canNotify(this)) {
                    client.frame(session.link.id, session.viewer, jpeg);
                } else {
                    ui.post(() -> { if (capture == session) stopHosting(); });
                }
            } catch (Exception error) {
                ui.post(() -> { if (capture == session) stopHosting(); });
            } finally {
                frameInFlight.set(false);
                ui.post(() -> { if (capture != null) sendLatest(capture); });
            }
        });
    }

    private void releaseCapture() {
        Capture prior = capture;
        capture = null;
        if (prior == null) return;
        prior.latest.set(null);
        captureWorker.post(() -> { if (prior.projection != null) prior.projection.close(); });
        if (running) {
            try { foreground(false); }
            catch (RuntimeException error) { stopHosting(); }
        }
    }

    private void closeRemote(Link registration) {
        if (registration.closing.compareAndSet(false, true)) client.stop(registration.id, false);
    }

    void stopHosting() { stopHosting(false); }

    private void stopHosting(boolean locked) {
        running = false;
        synchronized (retry) { retry.notifyAll(); }
        Link closing = link;
        link = null;
        pending = null;
        deciding = null;
        releaseCapture();
        if (closing != null && closing.closing.compareAndSet(false, true)) {
            network.execute(() -> client.stop(closing.id, locked));
        }
        if (current == this) current = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        notifyObserver();
        stopSelf();
    }

    private static void notifyObserver() { if (observer != null) observer.run(); }

    @Override public void onDestroy() {
        stopHosting();
        if (receiverRegistered) unregisterReceiver(screenOff);
        captureThread.quitSafely();
        network.shutdown();
        super.onDestroy();
    }
}
