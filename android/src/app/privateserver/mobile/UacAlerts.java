package app.privateserver.mobile;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.BidiFormatter;
import android.text.format.DateFormat;
import android.util.Log;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class UacAlerts extends Service {
    static final String EXTRA_PROMPT = "app.privateserver.mobile.UAC_PROMPT";
    private static final String EXTRA_ANSWER = "app.privateserver.mobile.UAC_ANSWER";
    private static final String LEGACY_SETTING = "uac-alert-address";
    private static final String SETTING = "uac-alert-addresses";
    private static final String MONITOR_CHANNEL = "uac-monitor";
    private static final String ALERT_CHANNEL = "uac-prompts";
    private static final int MONITOR_ID = 6741, ALERT_ID = 6742, RESULT_ID = 6743;
    private static final String ALERT_ROUTE = "/api/desktop/uac-alerts";
    /** After a failed request, report a laptop silent once it has not answered for a minute. */
    private static final long FAILED_SILENT_AFTER_MS = 60_000L;
    /** Brings the monitor back and drops stale sockets. Android allows idle alarms about every nine minutes. */
    private static final long CHECKUP_MS = 10 * 60_000L;
    /** Shorter checkup while a laptop is failing so backoff retries happen promptly. */
    private static final long RETRY_CHECKUP_MS = 3 * 60_000L;
    /** Bounds the wake lock to one request/reply exchange so the CPU sleeps between alerts. */
    private static final long WAKE_LOCK_MS = 8_000L;

    // Polling threads read these to describe the laptops while the main thread adds and removes entries.
    private final Map<String, UacPoll> polls = new ConcurrentHashMap<>();
    private final Map<String, TailnetAlerts> tailnet = new ConcurrentHashMap<>();
    private final Map<String, HealthAlerts> health = new ConcurrentHashMap<>();
    /** When each laptop last answered. The monitor shows it, so a silent link cannot pass for a working one. */
    private final Map<String, Long> lastContact = new ConcurrentHashMap<>();
    private String monitorText;
    private long checkupInterval;
    private boolean destroyed;
    private PowerManager.WakeLock awake;
    private ConnectivityManager.NetworkCallback networkWatcher;

    static boolean allowed(Context context) {
        return Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED;
    }

    private static synchronized Set<String> enabledAddresses() {
        if (!AppSettings.prefs().contains(SETTING)) {
            Set<String> migrated = new HashSet<>();
            String legacy = AppSettings.prefs().getString(LEGACY_SETTING, "");
            if (!legacy.isEmpty()) {
                try { migrated.add(AppSettings.laptopAddress(legacy)); }
                catch (AppError.InvalidInput invalid) { }
            }
            AppSettings.prefs().edit().putStringSet(SETTING, migrated).remove(LEGACY_SETTING).apply();
        }
        return new HashSet<>(AppSettings.prefs().getStringSet(SETTING, java.util.Collections.emptySet()));
    }

    static boolean enabled(String address) { return enabledAddresses().contains(address); }

    static synchronized void enable(Context context, String address) {
        Set<String> addresses = enabledAddresses();
        addresses.add(address);
        AppSettings.prefs().edit().putStringSet(SETTING, addresses).apply();
        resume(context);
    }

    static synchronized void disable(Context context, String address) {
        Set<String> addresses = enabledAddresses();
        addresses.remove(address);
        AppSettings.prefs().edit().putStringSet(SETTING, addresses).apply();
        resume(context);
    }

    static void resume(Context context) {
        if (allowed(context) && AppSettings.laptops().stream().anyMatch(laptop -> DeviceAuth.paired(laptop.address))) {
            context.startForegroundService(new Intent(context, UacAlerts.class));
        } else {
            context.stopService(new Intent(context, UacAlerts.class));
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        AppSettings.init(this);
        DeviceAuth.init(this);
        List<AppSettings.Laptop> paired = AppSettings.laptops();
        paired.removeIf(laptop -> !DeviceAuth.paired(laptop.address));
        updateChannels();
        if (!allowed(this) || paired.isEmpty()) {
            // The checkup alarm can outlive the permission, and Android crashes a service that starts without this.
            startForeground(MONITOR_ID, monitorNotification());
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        Set<String> addresses = new HashSet<>();
        for (AppSettings.Laptop laptop : paired) addresses.add(laptop.address);
        synchronized (this) {
            lastContact.keySet().retainAll(addresses);
            monitorText = monitorText();
            startForeground(MONITOR_ID, monitorNotification());
        }
        watchNetwork();
        Set<String> uacAddresses = enabledAddresses();
        uacAddresses.retainAll(addresses);
        polls.entrySet().removeIf(entry -> {
            if (uacAddresses.contains(entry.getKey()) && entry.getValue().loop.running()) return false;
            entry.getValue().close();
            return true;
        });
        tailnet.entrySet().removeIf(entry -> {
            if (addresses.contains(entry.getKey()) && entry.getValue().loop.running()) return false;
            entry.getValue().close();
            return true;
        });
        health.entrySet().removeIf(entry -> {
            if (addresses.contains(entry.getKey()) && entry.getValue().loop.running()) return false;
            entry.getValue().close();
            return true;
        });
        // The alarm's own wake lock ends with this method; the retries it starts need a few seconds more.
        pulseWakeLock();
        for (UacPoll poll : polls.values()) poll.loop.checkUp();
        for (TailnetAlerts alerts : tailnet.values()) alerts.loop.checkUp();
        for (HealthAlerts alerts : health.values()) alerts.loop.checkUp();
        for (String address : addresses) {
            if (uacAddresses.contains(address)) polls.computeIfAbsent(address, UacPoll::new);
            tailnet.computeIfAbsent(address, value -> new TailnetAlerts(
                this, value, this::pulseWakeLock, () -> laptopAnswered(value), this::refreshMonitor));
            health.computeIfAbsent(address, value -> new HealthAlerts(
                this, value, this::pulseWakeLock, () -> laptopAnswered(value), this::refreshMonitor));
        }
        scheduleCheckup(desiredCheckupMs());
        return START_STICKY;
    }

    /** Android 14 lets the owner swipe this away. The laptop is still being watched, so it comes straight back. */
    private Notification monitorNotification() {
        Context strings = AppSettings.localizedContext(this);
        PendingIntent openApp = PendingIntent.getActivity(this, MONITOR_ID, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, MONITOR_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle(strings.getString(R.string.laptop_alert_monitor))
            .setContentText(monitorText).setContentIntent(openApp).setDeleteIntent(restart(this))
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build();
    }

    private static PendingIntent restart(Context context) {
        return PendingIntent.getForegroundService(context, MONITOR_ID, new Intent(context, UacAlerts.class),
            PendingIntent.FLAG_IMMUTABLE);
    }

    private boolean isFailing(String address) {
        UacPoll uac = polls.get(address);
        if (uac != null && uac.loop.failing()) return true;
        TailnetAlerts tailnetAlerts = tailnet.get(address);
        if (tailnetAlerts != null && tailnetAlerts.loop.failing()) return true;
        HealthAlerts healthAlerts = health.get(address);
        return healthAlerts != null && healthAlerts.loop.failing();
    }

    private boolean isSilent(String address, long contact, long now) {
        if (contact == 0) return false;
        long limit = isFailing(address) ? FAILED_SILENT_AFTER_MS : LaptopPoll.STALE_AFTER_MS;
        return now - contact >= limit;
    }

    private long desiredCheckupMs() {
        long now = System.currentTimeMillis();
        for (AppSettings.Laptop laptop : AppSettings.laptops()) {
            if (!DeviceAuth.paired(laptop.address)) continue;
            long contact = lastContact.getOrDefault(laptop.address, 0L);
            if (isFailing(laptop.address) || isSilent(laptop.address, contact, now)) return RETRY_CHECKUP_MS;
        }
        return CHECKUP_MS;
    }

    /** Describes the laptop that needs attention most, preferring connecting, then silent, then oldest reply. */
    private String monitorText() {
        Context strings = AppSettings.localizedContext(this);
        long now = System.currentTimeMillis();
        AppSettings.Laptop quietest = null;
        int bestRank = Integer.MAX_VALUE;
        long oldest = Long.MAX_VALUE;
        boolean quietestSilent = false;
        for (AppSettings.Laptop laptop : AppSettings.laptops()) {
            if (!DeviceAuth.paired(laptop.address)) continue;
            long contact = lastContact.getOrDefault(laptop.address, 0L);
            boolean silent = isSilent(laptop.address, contact, now);
            int rank = contact == 0 ? 0 : silent ? 1 : 2;
            if (rank > bestRank || (rank == bestRank && contact >= oldest)) continue;
            bestRank = rank;
            oldest = contact;
            quietest = laptop;
            quietestSilent = silent;
        }
        if (quietest == null) return "";
        String name = BidiFormatter.getInstance(strings.getResources().getConfiguration().getLocales().get(0))
            .unicodeWrap(quietest.name);
        if (oldest == 0) return strings.getString(R.string.laptop_alert_connecting, name);
        String time = DateFormat.getTimeFormat(strings).format(new Date(oldest));
        return strings.getString(quietestSilent
            ? R.string.laptop_alert_silent : R.string.laptop_alert_connected, name, time);
    }

    private void laptopAnswered(String address) {
        lastContact.put(address, System.currentTimeMillis());
        refreshMonitor();
    }

    private synchronized void refreshMonitor() {
        if (destroyed) return;
        long desired = desiredCheckupMs();
        if (desired != checkupInterval) scheduleCheckup(desired);
        String text = monitorText();
        if (text.equals(monitorText)) return;
        monitorText = text;
        getSystemService(NotificationManager.class).notify(MONITOR_ID, monitorNotification());
    }

    private synchronized void scheduleCheckup(long delayMs) {
        checkupInterval = delayMs;
        getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + delayMs, restart(this));
    }

    /** Timed wake lock for one request/reply exchange so the CPU sleeps while waiting on the socket. */
    private synchronized void pulseWakeLock() {
        if (destroyed) return;
        if (awake == null) {
            awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PrivateRemoteControl:alerts");
            awake.setReferenceCounted(false);
        }
        awake.acquire(WAKE_LOCK_MS);
    }

    /** Moving between Wi-Fi and mobile data leaves the open request waiting on a dead connection. Start a new one. */
    private void watchNetwork() {
        if (networkWatcher != null) return;
        networkWatcher = new ConnectivityManager.NetworkCallback() {
            private Network current;

            @Override public void onAvailable(Network network) {
                boolean changed = current != null && !current.equals(network);
                current = network;
                if (changed) reconnect();
            }
        };
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(networkWatcher,
            new Handler(getMainLooper()));
    }

    private void reconnect() {
        for (UacPoll poll : polls.values()) poll.loop.reconnect();
        for (TailnetAlerts alerts : tailnet.values()) alerts.loop.reconnect();
        for (HealthAlerts alerts : health.values()) alerts.loop.reconnect();
    }

    private void updateChannels() {
        Context strings = AppSettings.localizedContext(this);
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(MONITOR_CHANNEL,
            strings.getString(R.string.uac_alert_monitor), NotificationManager.IMPORTANCE_LOW));
        notifications.createNotificationChannel(new NotificationChannel(ALERT_CHANNEL,
            strings.getString(R.string.uac_alert_channel), NotificationManager.IMPORTANCE_HIGH));
        TailnetAlerts.createChannel(this, strings);
        HealthAlerts.createChannel(this, strings);
    }

    /** What the owner's alert offers so far. Each step only adds to the one before, until the laptop is locked. */
    private enum Stage { LOCKED, OPEN_ONLY, BUTTONS, PICTURE }

    private final class UacPoll {
        private final Map<String, Stage> shown = new HashMap<>();
        private final Remote remote;
        private final LaptopPoll loop;
        private volatile boolean closed;

        UacPoll(String address) {
            remote = new Remote(address);
            loop = new LaptopPoll(remote, "uac-alerts", ALERT_ROUTE, 32768, false, UacAlerts.this::pulseWakeLock,
                new LaptopPoll.Callbacks() {
                    @Override public boolean active() {
                        return allowed(UacAlerts.this) && enabled(remote.base) && DeviceAuth.paired(remote.base);
                    }
                    @Override public void onReply(JSONObject body) throws Exception {
                        showAlerts(body.getJSONArray("alerts"));
                    }
                    @Override public void onClear() { showAlerts(new JSONArray()); }
                    @Override public void onAnswered() { laptopAnswered(remote.base); }
                    @Override public void onFailed() { refreshMonitor(); }
                    @Override public void onClose() { clearNotifications(); }
                });
        }

        private void showAlerts(JSONArray alerts) {
            Set<String> active = new HashSet<>();
            for (int index = 0; index < alerts.length(); index++) {
                JSONObject prompt = alerts.optJSONObject(index);
                if (prompt == null) continue;
                String id = prompt.optString("id");
                if (!validId(id)) continue;
                active.add(id);
                // The laptop lists a picture only once it has found the prompt's Yes and No buttons.
                boolean answerable = (ALERT_ROUTE + "/image?id=" + id).equals(prompt.optString("image"));
                advance(id, prompt, prompt.optBoolean("locked") ? Stage.LOCKED
                    : answerable ? Stage.BUTTONS : Stage.OPEN_ONLY, null);
                if (!answerable || stage(id) == Stage.PICTURE) continue;
                // The buttons are already up; a slow or failed picture must not hold them back.
                try {
                    byte[] data = remote.desktopBytes("GET", "uac-alerts/image?id=" + id, null, 150 * 1024);
                    Bitmap image = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (image != null) advance(id, prompt, Stage.PICTURE, image);
                } catch (Exception unavailable) {
                    Log.d("PrivateRemoteControl", "UAC notification image unavailable.");
                }
            }
            synchronized (this) {
                if (closed) return;
                NotificationManager notifications = getSystemService(NotificationManager.class);
                shown.keySet().removeIf(id -> {
                    if (active.contains(id)) return false;
                    notifications.cancel(tag(remote.base, id), ALERT_ID);
                    return true;
                });
            }
        }

        private synchronized Stage stage(String id) { return shown.get(id); }

        private synchronized void advance(String id, JSONObject prompt, Stage next, Bitmap image) {
            Stage current = shown.get(id);
            if (closed || next == current ||
                (current != null && next != Stage.LOCKED && next.compareTo(current) < 0)) return;
            // Pop up for a new prompt, and again when a button-less alert gains its buttons. The rest are quiet updates.
            showPrompt(remote.base, id, prompt, next, image, current == null || next == Stage.BUTTONS);
            shown.put(id, next);
        }

        void close() {
            closed = true;
            loop.close();
        }

        private synchronized void clearNotifications() {
            NotificationManager notifications = getSystemService(NotificationManager.class);
            for (String id : shown.keySet()) notifications.cancel(tag(remote.base, id), ALERT_ID);
            shown.clear();
        }
    }

    static Uri actionUri(String type, String address, String id, String choice) {
        return new Uri.Builder().scheme("private-server").authority(type)
            .appendPath(address).appendPath(id).appendPath(choice).build();
    }

    private static String tag(String address, String id) { return address + "/" + id; }

    private void showPrompt(String address, String id, JSONObject prompt, Stage stage, Bitmap image, boolean popUp) {
        Intent desktop = new Intent(this, DesktopActivity.class)
            .setData(actionUri("uac", address, id, "open"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("address", address).putExtra(EXTRA_PROMPT, id);
        PendingIntent open = PendingIntent.getActivity(this, ALERT_ID, desktop, PendingIntent.FLAG_IMMUTABLE);
        Context strings = AppSettings.localizedContext(this);
        AppSettings.Laptop laptop = AppSettings.laptop(address);
        if (laptop == null) return;
        BidiFormatter direction = BidiFormatter.getInstance(strings.getResources().getConfiguration().getLocales().get(0));
        String title = strings.getString(R.string.uac_alert_laptop_title, direction.unicodeWrap(laptop.name));
        Notification.Builder detail = new Notification.Builder(this, ALERT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle(title)
            .setContentText(strings.getString(stage == Stage.LOCKED ? R.string.uac_alert_locked : R.string.uac_alert_open))
            .setContentIntent(open).setCategory(Notification.CATEGORY_EVENT)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setOnlyAlertOnce(!popUp);
        if (stage.compareTo(Stage.BUTTONS) >= 0) {
            String program = direction.unicodeWrap(label(prompt, "program", strings, R.string.uac_alert_unknown_program));
            String publisher = direction.unicodeWrap(label(prompt, "publisher", strings, R.string.uac_alert_unknown_publisher));
            String text = strings.getString(R.string.uac_alert_details, program, publisher);
            Notification.Action no = action(strings, address, id, false);
            detail.setContentText(text)
                .setStyle(image == null ? new Notification.BigTextStyle().bigText(text)
                    : new Notification.BigPictureStyle().bigPicture(image).setSummaryText(text))
                .addAction(action(strings, address, id, true)).addAction(no)
                .setPublicVersion(new Notification.Builder(this, ALERT_CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle(title)
                    .setVisibility(Notification.VISIBILITY_PUBLIC).addAction(no).build());
        }
        notify(this, tag(address, id), ALERT_ID, detail.build());
    }

    private Notification.Action action(Context strings, String address, String id, boolean yes) {
        boolean confirmInApp = yes && Build.VERSION.SDK_INT < 31;
        String choice = yes ? "yes" : "no";
        Intent target = new Intent(this, confirmInApp ? ConfirmAnswer.class : AnswerReceiver.class)
            .setData(actionUri("uac-answer", address, id, choice))
            .putExtra("address", address).putExtra(EXTRA_PROMPT, id).putExtra(EXTRA_ANSWER, choice);
        int flags = PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pending = confirmInApp ? PendingIntent.getActivity(this, ALERT_ID, target, flags)
            : PendingIntent.getBroadcast(this, ALERT_ID, target, flags);
        Notification.Action.Builder builder = new Notification.Action.Builder(null,
            strings.getString(yes ? R.string.uac_alert_yes : R.string.uac_alert_no), pending);
        if (Build.VERSION.SDK_INT >= 31) builder.setAuthenticationRequired(yes);
        return builder.build();
    }

    private static String label(JSONObject prompt, String key, Context strings, int fallback) {
        String value = prompt.isNull(key) ? "" : prompt.optString(key).trim();
        return value.isEmpty() ? strings.getString(fallback) : value;
    }

    private static boolean validId(String id) {
        return id != null && id.matches("[0-9a-f]{32}");
    }

    private static boolean validAnswer(Intent intent) {
        String address = intent.getStringExtra("address");
        String answer = intent.getStringExtra(EXTRA_ANSWER);
        return validId(intent.getStringExtra(EXTRA_PROMPT)) && ("yes".equals(answer) || "no".equals(answer)) &&
            address != null && AppSettings.laptop(address) != null && enabled(address) && DeviceAuth.paired(address);
    }

    static boolean unlocked(Context context) {
        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        return keyguard != null && keyguard.isDeviceSecure() && !keyguard.isDeviceLocked();
    }

    static void notify(Context context, String tag, int id, Notification notification) {
        try { context.getSystemService(NotificationManager.class).notify(tag, id, notification); }
        catch (SecurityException revoked) { Log.d("PrivateRemoteControl", "UAC notification permission changed."); }
    }

    private static void answer(Context context, Intent intent) {
        if (!validAnswer(intent)) return;
        String id = intent.getStringExtra(EXTRA_PROMPT);
        String address = intent.getStringExtra("address");
        String decision = intent.getStringExtra(EXTRA_ANSWER);
        if ("yes".equals(decision) && !unlocked(context)) {
            showResult(context, tag(address, id), R.string.uac_alert_secure_phone, false);
            return;
        }
        int message = R.string.uac_alert_answer_failed;
        HttpURLConnection request = null;
        try {
            Remote remote = new Remote(address);
            request = remote.connection("POST", ALERT_ROUTE + "/answer");
            request.setConnectTimeout(3500);
            request.setReadTimeout(5500);
            byte[] body = Remote.object("id", id, "answer", decision).toString().getBytes(StandardCharsets.UTF_8);
            request.setDoOutput(true);
            request.setFixedLengthStreamingMode(body.length);
            request.setRequestProperty("Content-Type", "application/json");
            if (!validAnswer(intent) || ("yes".equals(decision) && !unlocked(context))) return;
            try (OutputStream output = request.getOutputStream()) { output.write(body); }
            if (request.getResponseCode() == 410) {
                DeviceAuth.harvest(request.getURL(), request.getHeaderField("X-Auth-Next-Nonce"));
                message = R.string.uac_alert_answer_closed;
            } else {
                Remote.requireOk(request);
                try (InputStream input = request.getInputStream()) {
                    String result = new JSONObject(Remote.read(input, 4096)).optString("result");
                    if ("approved".equals(result)) message = R.string.uac_alert_answer_approved;
                    if ("denied".equals(result)) message = R.string.uac_alert_answer_denied;
                    if ("closed".equals(result)) message = R.string.uac_alert_answer_closed;
                }
            }
        } catch (Exception error) {
            Log.d("PrivateRemoteControl", "UAC reply was not confirmed.");
        } finally {
            if (request != null) request.disconnect();
        }
        showResult(context, tag(address, id), message, message != R.string.uac_alert_answer_failed);
    }

    private static void showResult(Context context, String id, int message, boolean replace) {
        Context strings = AppSettings.localizedContext(context);
        if (replace) context.getSystemService(NotificationManager.class).cancel(id, ALERT_ID);
        notify(context, id, RESULT_ID, new Notification.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(strings.getString(R.string.uac_alert_title))
            .setContentText(strings.getString(message)).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setTimeoutAfter(8000).setOnlyAlertOnce(true).setAutoCancel(true).build());
    }

    /** Android stops the monitor when the phone restarts or the app is updated. Bring it back without opening the app. */
    public static final class RestartReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
            AppSettings.init(context);
            DeviceAuth.init(context);
            try { resume(context); }
            catch (RuntimeException refused) { Log.w("PrivateRemoteControl", "Android refused to restart laptop alerts."); }
        }
    }

    public static final class AnswerReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            AppSettings.init(context);
            DeviceAuth.init(context);
            if (!validAnswer(intent) || (Build.VERSION.SDK_INT < 31 && "yes".equals(intent.getStringExtra(EXTRA_ANSWER)))) return;
            PendingResult pending = goAsync();
            new Thread(() -> {
                try { answer(context, intent); }
                finally { pending.finish(); }
            }, "uac-answer").start();
        }
    }

    public static final class ConfirmAnswer extends Activity {
        private static final int CONFIRM = 1;

        @Override protected void onCreate(Bundle state) {
            super.onCreate(state);
            AppSettings.init(this);
            DeviceAuth.init(this);
            if (!validAnswer(getIntent()) || !"yes".equals(getIntent().getStringExtra(EXTRA_ANSWER))) {
                finish();
                return;
            }
            if (state != null) return;
            Context strings = AppSettings.localizedContext(this);
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            Intent credential = keyguard != null && keyguard.isDeviceSecure()
                ? keyguard.createConfirmDeviceCredentialIntent(strings.getString(R.string.uac_alert_title), null) : null;
            if (credential == null) {
                Toast.makeText(this, strings.getString(R.string.uac_alert_secure_phone), Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            startActivityForResult(credential, CONFIRM);
        }

        @Override protected void onActivityResult(int request, int result, Intent data) {
            super.onActivityResult(request, result, data);
            if (request != CONFIRM) return;
            if (result == RESULT_OK) {
                Intent decision = getIntent();
                Context context = getApplicationContext();
                new Thread(() -> answer(context, decision), "uac-answer").start();
            }
            finish();
        }
    }

    @Override public void onDestroy() {
        synchronized (this) {
            destroyed = true;
            if (awake != null && awake.isHeld()) awake.release();
        }
        getSystemService(AlarmManager.class).cancel(restart(this));
        if (networkWatcher != null) getSystemService(ConnectivityManager.class).unregisterNetworkCallback(networkWatcher);
        for (UacPoll poll : polls.values()) poll.close();
        for (TailnetAlerts poll : tailnet.values()) poll.close();
        for (HealthAlerts poll : health.values()) poll.close();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
