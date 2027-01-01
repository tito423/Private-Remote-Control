package app.privateserver.mobile;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.BidiFormatter;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

final class HealthAlerts {
    static final String CHANNEL = "laptop-health";
    private static final String ROUTE = "/api/health/alerts";
    private static final String COMMAND_ROUTE = "/api/health/command";
    private static final String ACTION_COMMAND = "app.privateserver.mobile.HEALTH_COMMAND";
    private static final String EXTRA_ADDRESS = "address";
    private static final String EXTRA_ALERT_ID = "alertId";
    private static final String EXTRA_COMMAND = "command";
    private static final String EXTRA_LABEL = "label";
    private static final String SHUTDOWN_COMMAND = "shutdown";
    // 20 alerts of up to 16 KB each fit well below 512 KB while bounding untrusted JSON replies.
    private static final int MAX_REPLY_BYTES = 512 * 1024;
    private static final int MAX_COMMAND_REPLY_BYTES = 4096;
    private static final int CONNECT_TIMEOUT_MS = 3500;
    private static final int READ_TIMEOUT_MS = 18_000;
    private static final int MIN_PRIORITY = 1;
    private static final int MAX_PRIORITY = 5;
    private static final int URGENT_PRIORITY = 5;
    private static final int HIGH_ICON_PRIORITY = 4;
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_MESSAGE_LENGTH = 2000;
    private static final int MAX_ACTIONS = 4;
    private static final int MAX_LABEL_LENGTH = 40;
    // Keeps derived notification IDs positive and away from the fixed 4-digit IDs used by other services.
    private static final int ALERT_ID_BASE = 0x1000_0000;
    private static final int ALERT_ID_MASK = 0x3fff_ffff;
    private static final Set<String> COMMANDS = Collections.unmodifiableSet(new HashSet<>(
        Arrays.asList("status", "stopcharge", "restorecharge", "shutdown", "cancel", "lock")));

    private final Context context;
    private final Remote remote;
    final LaptopPoll loop;
    private final Set<Integer> postedIds = new HashSet<>();
    private volatile boolean closed;

    HealthAlerts(Context context, String address, Runnable pulseWakeLock, Runnable answered, Runnable failed) {
        this.context = context;
        remote = new Remote(address);
        loop = new LaptopPoll(remote, "health-alerts", ROUTE, MAX_REPLY_BYTES, true, pulseWakeLock,
            new LaptopPoll.Callbacks() {
                @Override public boolean active() {
                    return UacAlerts.allowed(context) && DeviceAuth.paired(remote.base);
                }
                @Override public void onReply(JSONObject body) {
                    if (body.optBoolean("enabled")) show(body.optJSONArray("alerts"));
                }
                @Override public void onClear() { clearNotifications(); }
                @Override public void onAnswered() { answered.run(); }
                @Override public void onFailed() { failed.run(); }
                @Override public void onClose() {
                    if (!DeviceAuth.paired(remote.base) || AppSettings.laptop(remote.base) == null) {
                        clearNotifications();
                    }
                }
            });
    }

    static void createChannel(Context context, Context strings) {
        NotificationChannel channel = new NotificationChannel(
            CHANNEL, strings.getString(R.string.health_alert_channel), NotificationManager.IMPORTANCE_HIGH);
        channel.enableVibration(true);
        channel.enableLights(true);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    synchronized void show(JSONArray alerts) {
        if (closed || alerts == null) return;
        AppSettings.Laptop laptop = AppSettings.laptop(remote.base);
        if (laptop == null) return;
        boolean prefixLaptop = pairedLaptopCount() > 1;
        for (int i = 0; i < alerts.length(); i++) {
            JSONObject alert = alerts.optJSONObject(i);
            if (alert != null) showAlert(laptop, alert, prefixLaptop);
        }
    }

    private void showAlert(AppSettings.Laptop laptop, JSONObject alert, boolean prefixLaptop) {
        String id = alert.optString("id", "");
        if (!validId(id)) return;
        String rawTitle = alert.isNull("title") ? "" : alert.optString("title", "");
        if (rawTitle.trim().isEmpty() || rawTitle.length() > MAX_TITLE_LENGTH) return;
        String message = alert.isNull("message") ? null : alert.optString("message", null);
        if (message == null || message.length() > MAX_MESSAGE_LENGTH) return;
        int priority = alert.optInt("priority", 0);
        if (priority < MIN_PRIORITY || priority > MAX_PRIORITY) return;
        JSONArray actions = alert.optJSONArray("actions");
        if (!validActions(actions)) return;

        Context strings = AppSettings.localizedContext(context);
        BidiFormatter direction = BidiFormatter.getInstance(strings.getResources().getConfiguration().getLocales().get(0));
        String title = prefixLaptop
            ? strings.getString(R.string.health_alert_laptop_title, direction.unicodeWrap(laptop.name), rawTitle)
            : rawTitle;
        int notificationId = notificationId(id);
        String group = groupKey(laptop.address);

        Intent openApp = new Intent(context, MainActivity.class)
            .setData(UacAlerts.actionUri("health", laptop.address, id, "open"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_LAPTOP, laptop.address);
        PendingIntent contentIntent = PendingIntent.getActivity(context, notificationId, openApp,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
            .setSmallIcon(priority >= HIGH_ICON_PRIORITY
                ? android.R.drawable.ic_dialog_alert : android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(contentIntent)
            .setGroup(group)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true);

        long timeSeconds = alert.optLong("time", 0L);
        if (timeSeconds > 0L) builder.setWhen(timeSeconds * 1000L).setShowWhen(true);

        if (priority == URGENT_PRIORITY) {
            builder.setCategory(Notification.CATEGORY_ALARM).setDefaults(Notification.DEFAULT_ALL);
        } else {
            builder.setCategory(Notification.CATEGORY_STATUS);
        }

        if (actions != null) {
            for (int i = 0; i < actions.length(); i++) {
                JSONObject item = actions.optJSONObject(i);
                builder.addAction(buildAction(laptop.address, id, notificationId, i,
                    item.optString("label"), item.optString("command")));
            }
        }

        postedIds.add(notificationId);
        UacAlerts.notify(context, group, notificationId, builder.build());
    }

    private Notification.Action buildAction(String address, String alertId, int notificationId,
            int actionIndex, String label, String command) {
        boolean requiresUnlock = SHUTDOWN_COMMAND.equals(command);
        boolean confirmInActivity = requiresUnlock && Build.VERSION.SDK_INT < 31;
        Intent target = new Intent(context, confirmInActivity ? ConfirmCommand.class : ActionReceiver.class)
            .setAction(ACTION_COMMAND)
            .setData(UacAlerts.actionUri("health-command", address, alertId, actionIndex + "-" + command))
            .putExtra(EXTRA_ADDRESS, address)
            .putExtra(EXTRA_ALERT_ID, alertId)
            .putExtra(EXTRA_COMMAND, command)
            .putExtra(EXTRA_LABEL, label);
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pending = confirmInActivity
            ? PendingIntent.getActivity(context, notificationId, target, flags)
            : PendingIntent.getBroadcast(context, notificationId, target, flags);
        Notification.Action.Builder button = new Notification.Action.Builder(null, label, pending);
        if (Build.VERSION.SDK_INT >= 31) button.setAuthenticationRequired(requiresUnlock);
        return button.build();
    }

    private static int pairedLaptopCount() {
        int count = 0;
        for (AppSettings.Laptop item : AppSettings.laptops()) {
            if (DeviceAuth.paired(item.address)) count++;
        }
        return count;
    }

    static String groupKey(String address) {
        return "laptop-health:" + address;
    }

    static int notificationId(String alertId) {
        int hash = UUID.nameUUIDFromBytes(alertId.getBytes(StandardCharsets.UTF_8)).hashCode();
        return ALERT_ID_BASE + (hash & ALERT_ID_MASK);
    }

    private static boolean validId(String id) {
        return id != null && id.matches("\\d{13}-[0-9a-f]{6}");
    }

    private static boolean validActions(JSONArray actions) {
        if (actions == null) return true;
        if (actions.length() > MAX_ACTIONS) return false;
        for (int i = 0; i < actions.length(); i++) {
            JSONObject item = actions.optJSONObject(i);
            if (item == null || item.isNull("label") || item.isNull("command")) return false;
            String label = item.optString("label", "");
            String command = item.optString("command", "");
            if (label.trim().isEmpty() || label.length() > MAX_LABEL_LENGTH || !COMMANDS.contains(command)) {
                return false;
            }
        }
        return true;
    }

    private static boolean validCommandIntent(Intent intent) {
        if (intent == null || !ACTION_COMMAND.equals(intent.getAction())) return false;
        String address = intent.getStringExtra(EXTRA_ADDRESS);
        String alertId = intent.getStringExtra(EXTRA_ALERT_ID);
        String command = intent.getStringExtra(EXTRA_COMMAND);
        return validId(alertId) && COMMANDS.contains(command) && address != null
            && AppSettings.laptop(address) != null && DeviceAuth.paired(address);
    }

    private static void sendCommand(Context context, Intent intent) {
        if (!validCommandIntent(intent)) return;
        String address = intent.getStringExtra(EXTRA_ADDRESS);
        String command = intent.getStringExtra(EXTRA_COMMAND);
        boolean requiresUnlock = SHUTDOWN_COMMAND.equals(command);
        int message = R.string.health_alert_command_failed;
        HttpURLConnection request = null;
        try {
            if (requiresUnlock && !UacAlerts.unlocked(context)) {
                message = R.string.health_alert_unlock_required;
            } else {
                request = new Remote(address).connection("POST", COMMAND_ROUTE);
                request.setConnectTimeout(CONNECT_TIMEOUT_MS);
                request.setReadTimeout(READ_TIMEOUT_MS);
                byte[] body = Remote.object("command", command).toString().getBytes(StandardCharsets.UTF_8);
                request.setDoOutput(true);
                request.setFixedLengthStreamingMode(body.length);
                request.setRequestProperty("Content-Type", "application/json");
                if (!validCommandIntent(intent)) return;
                if (requiresUnlock && !UacAlerts.unlocked(context)) {
                    showToast(context, R.string.health_alert_unlock_required);
                    return;
                }
                try (OutputStream output = request.getOutputStream()) { output.write(body); }
                Remote.requireOk(request);
                try (InputStream input = request.getInputStream()) {
                    if (new JSONObject(Remote.read(input, MAX_COMMAND_REPLY_BYTES)).optBoolean("ok")) {
                        message = R.string.health_alert_command_sent;
                    }
                }
            }
        } catch (Exception unavailable) {
            // A failed or timed-out request must never report that the command reached Laptop Health.
        } finally {
            if (request != null) request.disconnect();
        }
        showToast(context, message);
    }

    private static void showToast(Context context, int messageId) {
        Context app = context.getApplicationContext();
        int duration = messageId == R.string.health_alert_command_sent ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG;
        new Handler(Looper.getMainLooper()).post(() -> {
            Context strings = AppSettings.localizedContext(app);
            Toast.makeText(app, strings.getString(messageId), duration).show();
        });
    }

    public static final class ActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            AppSettings.init(context);
            DeviceAuth.init(context);
            if (!validCommandIntent(intent)) return;
            if (Build.VERSION.SDK_INT < 31 && SHUTDOWN_COMMAND.equals(intent.getStringExtra(EXTRA_COMMAND))) return;
            Context app = context.getApplicationContext();
            PendingResult result = goAsync();
            new Thread(() -> {
                try { sendCommand(app, intent); }
                finally { result.finish(); }
            }, "health-command").start();
        }
    }

    public static final class ConfirmCommand extends Activity {
        private static final int CONFIRM = 1;

        @Override protected void onCreate(Bundle state) {
            super.onCreate(state);
            AppSettings.init(this);
            DeviceAuth.init(this);
            Intent intent = getIntent();
            if (Build.VERSION.SDK_INT >= 31 || !validCommandIntent(intent)
                    || !SHUTDOWN_COMMAND.equals(intent.getStringExtra(EXTRA_COMMAND))) {
                finish();
                return;
            }
            if (state != null) return;
            Context strings = AppSettings.localizedContext(this);
            String label = intent.getStringExtra(EXTRA_LABEL);
            String promptTitle = label != null && !label.trim().isEmpty()
                ? label : strings.getString(R.string.shut_down_computer);
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            Intent credential = keyguard != null && keyguard.isDeviceSecure()
                ? keyguard.createConfirmDeviceCredentialIntent(promptTitle, null) : null;
            if (credential == null) {
                Toast.makeText(this, strings.getString(R.string.health_alert_unlock_required), Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            startActivityForResult(credential, CONFIRM);
        }

        @Override protected void onActivityResult(int request, int result, Intent data) {
            super.onActivityResult(request, result, data);
            if (request != CONFIRM) return;
            if (result == RESULT_OK) {
                Context app = getApplicationContext();
                Intent action = getIntent();
                new Thread(() -> sendCommand(app, action), "health-command").start();
            }
            finish();
        }
    }

    void close() {
        closed = true;
        loop.close();
    }

    private synchronized void clearNotifications() {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        String group = groupKey(remote.base);
        for (int id : postedIds) manager.cancel(group, id);
        postedIds.clear();
    }
}
