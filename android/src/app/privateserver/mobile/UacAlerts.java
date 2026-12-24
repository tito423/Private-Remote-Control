package app.privateserver.mobile;

import android.Manifest;
import android.app.Activity;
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
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.text.BidiFormatter;
import android.util.Log;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class UacAlerts extends Service {
    static final String EXTRA_PROMPT = "app.privateserver.mobile.UAC_PROMPT";
    private static final String EXTRA_ANSWER = "app.privateserver.mobile.UAC_ANSWER";
    private static final String LEGACY_SETTING = "uac-alert-address";
    private static final String SETTING = "uac-alert-addresses";
    private static final String MONITOR_CHANNEL = "uac-monitor";
    private static final String ALERT_CHANNEL = "uac-prompts";
    private static final int MONITOR_ID = 6741, ALERT_ID = 6742, RESULT_ID = 6743;
    private static final String ALERT_ROUTE = "/api/desktop/uac-alerts";

    private final Map<String, UacPoll> polls = new HashMap<>();
    private final Map<String, TailnetAlerts> tailnet = new HashMap<>();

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
        if (!allowed(this) || paired.isEmpty()) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        updateChannels();
        Context strings = AppSettings.localizedContext(this);
        Intent settings = new Intent(this, MainActivity.class);
        PendingIntent openApp = PendingIntent.getActivity(this, MONITOR_ID, settings, PendingIntent.FLAG_IMMUTABLE);
        startForeground(MONITOR_ID, new Notification.Builder(this, MONITOR_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle(strings.getString(R.string.laptop_alert_monitor))
            .setContentIntent(openApp).setOngoing(true).setOnlyAlertOnce(true).build());
        Set<String> addresses = new HashSet<>();
        for (AppSettings.Laptop laptop : paired) addresses.add(laptop.address);
        Set<String> uacAddresses = enabledAddresses();
        uacAddresses.retainAll(addresses);
        polls.entrySet().removeIf(entry -> {
            if (uacAddresses.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        tailnet.entrySet().removeIf(entry -> {
            if (addresses.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        for (String address : addresses) {
            if (uacAddresses.contains(address)) polls.computeIfAbsent(address, UacPoll::new);
            tailnet.computeIfAbsent(address, value -> new TailnetAlerts(this, value));
        }
        return START_STICKY;
    }

    private void updateChannels() {
        Context strings = AppSettings.localizedContext(this);
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(MONITOR_CHANNEL,
            strings.getString(R.string.uac_alert_monitor), NotificationManager.IMPORTANCE_LOW));
        notifications.createNotificationChannel(new NotificationChannel(ALERT_CHANNEL,
            strings.getString(R.string.uac_alert_channel), NotificationManager.IMPORTANCE_HIGH));
        TailnetAlerts.createChannel(this, strings);
    }

    /** What the owner's alert offers so far. Each step only adds to the one before, until the laptop is locked. */
    private enum Stage { LOCKED, OPEN_ONLY, BUTTONS, PICTURE }

    private final class UacPoll {
        private final Map<String, Stage> shown = new HashMap<>();
        private final Remote remote;
        private final Thread worker;
        private volatile boolean closed;
        private volatile HttpURLConnection connection;

        UacPoll(String address) {
            remote = new Remote(address);
            worker = new Thread(this::poll, "uac-alerts");
            worker.start();
        }

        private void poll() {
            String cursor = "";
            while (!closed && allowed(UacAlerts.this) && enabled(remote.base) && DeviceAuth.paired(remote.base)) {
                HttpURLConnection request = null;
                long retry = 0;
                try {
                    request = remote.connection("GET", ALERT_ROUTE + "?after=" + Uri.encode(cursor));
                    connection = request;
                    if (closed) return;
                    if (request.getResponseCode() == 403) {
                        showAlerts(new JSONArray());
                        cursor = "";
                        retry = 20_000L;
                    } else {
                        Remote.requireOk(request);
                        try (InputStream body = request.getInputStream()) {
                            JSONObject result = new JSONObject(Remote.read(body, 32768));
                            cursor = result.getString("cursor");
                            showAlerts(result.getJSONArray("alerts"));
                        }
                    }
                } catch (Exception error) {
                    retry = 5000L;
                } finally {
                    connection = null;
                    if (request != null) request.disconnect();
                }
                if (retry > 0) {
                    try { Thread.sleep(retry); }
                    catch (InterruptedException stopped) { return; }
                }
            }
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

        synchronized void close() {
            closed = true;
            worker.interrupt();
            HttpURLConnection request = connection;
            if (request != null) request.disconnect();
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
        for (UacPoll poll : polls.values()) poll.close();
        for (TailnetAlerts poll : tailnet.values()) poll.close();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
