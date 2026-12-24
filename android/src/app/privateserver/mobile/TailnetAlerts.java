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
import android.text.BidiFormatter;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

final class TailnetAlerts {
    private static final String CHANNEL = "tailnet-approvals";
    private static final String NODE = "nodeKey";
    private static final String ADDRESS = "address";
    private static final String SIGN = "app.privateserver.mobile.TAILNET_SIGN";
    private static final String IGNORE = "app.privateserver.mobile.TAILNET_IGNORE";
    private static final int ALERT_ID = 6751, RESULT_ID = 6752;
    private final Context context;
    private final Remote remote;
    private final Runnable answered;
    private final Thread worker;
    private final Set<String> shown = new HashSet<>();
    private volatile boolean closed;
    private volatile HttpURLConnection connection;

    TailnetAlerts(Context context, String address, Runnable answered) {
        this.context = context;
        this.answered = answered;
        remote = new Remote(address);
        worker = new Thread(this::poll, "tailnet-alerts");
        worker.start();
    }

    static void createChannel(Context context, Context strings) {
        context.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
            CHANNEL, strings.getString(R.string.tailnet_alert_channel), NotificationManager.IMPORTANCE_HIGH));
    }

    boolean running() { return worker.isAlive(); }

    private void poll() {
        while (!closed && UacAlerts.allowed(context) && DeviceAuth.paired(remote.base)) {
            HttpURLConnection request = null;
            long delay = 10_000;
            try {
                request = remote.connection("GET", "/api/tailnet/pending");
                connection = request;
                if (closed) return;
                int status = request.getResponseCode();
                answered.run();
                if (status == 403 || status == 404) {
                    show(new JSONArray());
                    delay = 30_000;
                } else {
                    Remote.requireOk(request);
                    try (InputStream body = request.getInputStream()) {
                        JSONObject result = new JSONObject(Remote.read(body, 512 * 1024));
                        show(result.optBoolean("canSign") ? result.getJSONArray("peers") : new JSONArray());
                    }
                }
            } catch (Exception unavailable) {
                delay = 30_000;
            } finally {
                connection = null;
                if (request != null) request.disconnect();
            }
            try { Thread.sleep(delay); }
            catch (InterruptedException stopped) { break; }
        }
    }

    private synchronized void show(JSONArray peers) {
        if (closed) return;
        AppSettings.Laptop laptop = AppSettings.laptop(remote.base);
        if (laptop == null) return;
        Set<String> active = new HashSet<>();
        synchronized (TailnetAlerts.class) {
            Set<String> ignored = ignored(remote.base);
            for (int i = 0; i < peers.length(); i++) {
                JSONObject peer = peers.optJSONObject(i);
                if (peer == null) continue;
                String node = peer.optString(NODE);
                if (!validNode(node)) continue;
                String tag = tag(remote.base, node);
                active.add(tag);
                if (!ignored.contains(tag) && shown.add(tag)) {
                    showPeer(laptop, peer.optString("name"), node, tag);
                }
            }
            if (ignored.retainAll(active)) saveIgnored(remote.base, ignored);
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        shown.removeIf(tag -> {
            if (active.contains(tag)) return false;
            manager.cancel(tag, ALERT_ID);
            return true;
        });
    }

    private void showPeer(AppSettings.Laptop laptop, String peer, String node, String tag) {
        Context strings = AppSettings.localizedContext(context);
        BidiFormatter direction = BidiFormatter.getInstance(strings.getResources().getConfiguration().getLocales().get(0));
        String title = strings.getString(R.string.tailnet_alert_title, direction.unicodeWrap(peer));
        Notification.Builder message = new Notification.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title).setContentText(strings.getString(R.string.tailnet_alert_laptop, direction.unicodeWrap(laptop.name)))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true)
            .addAction(action(strings, laptop.address, node, true)).addAction(action(strings, laptop.address, node, false));
        UacAlerts.notify(context, tag, ALERT_ID, message.build());
    }

    private Notification.Action action(Context strings, String address, String node, boolean approve) {
        boolean confirm = approve && Build.VERSION.SDK_INT < 31;
        String action = approve ? SIGN : IGNORE;
        Intent target = new Intent(context, confirm ? ConfirmSign.class : DecisionReceiver.class)
            .setAction(action).setData(UacAlerts.actionUri("tailnet", address, node, action))
            .putExtra(ADDRESS, address).putExtra(NODE, node);
        PendingIntent pending = confirm ? PendingIntent.getActivity(context, ALERT_ID, target, PendingIntent.FLAG_IMMUTABLE)
            : PendingIntent.getBroadcast(context, ALERT_ID, target, PendingIntent.FLAG_IMMUTABLE);
        Notification.Action.Builder button = new Notification.Action.Builder(null,
            strings.getString(approve ? R.string.tailnet_alert_sign : R.string.tailnet_alert_ignore), pending);
        if (Build.VERSION.SDK_INT >= 31) button.setAuthenticationRequired(approve);
        return button.build();
    }

    private static boolean validNode(String key) { return key != null && key.matches("nodekey:[0-9a-f]{64}"); }

    private static boolean valid(Intent intent) {
        String address = intent.getStringExtra(ADDRESS);
        return validNode(intent.getStringExtra(NODE)) && address != null &&
            AppSettings.laptop(address) != null && DeviceAuth.paired(address);
    }

    private static String tag(String address, String node) {
        return UUID.nameUUIDFromBytes((address + "/" + node).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static Set<String> ignored(String address) {
        return new HashSet<>(AppSettings.prefs().getStringSet("tailnet-ignored:" + address, Collections.emptySet()));
    }

    private static void saveIgnored(String address, Set<String> tags) {
        AppSettings.prefs().edit().putStringSet("tailnet-ignored:" + address, tags).apply();
    }

    private static synchronized void ignore(Context context, Intent intent) {
        String address = intent.getStringExtra(ADDRESS);
        String tag = tag(address, intent.getStringExtra(NODE));
        Set<String> tags = ignored(address);
        tags.add(tag);
        saveIgnored(address, tags);
        context.getSystemService(NotificationManager.class).cancel(tag, ALERT_ID);
    }

    private static void sign(Context context, Intent intent) {
        if (!valid(intent)) return;
        String address = intent.getStringExtra(ADDRESS), node = intent.getStringExtra(NODE);
        String tag = tag(address, node);
        int message = R.string.tailnet_alert_sign_failed;
        HttpURLConnection request = null;
        try {
            if (!UacAlerts.unlocked(context)) {
                message = R.string.uac_alert_secure_phone;
            } else {
                request = new Remote(address).connection("POST", "/api/tailnet/sign");
                request.setConnectTimeout(3500);
                request.setReadTimeout(18_000);
                byte[] body = Remote.object(NODE, node).toString().getBytes(StandardCharsets.UTF_8);
                request.setDoOutput(true);
                request.setFixedLengthStreamingMode(body.length);
                request.setRequestProperty("Content-Type", "application/json");
                if (!valid(intent) || !UacAlerts.unlocked(context)) return;
                try (OutputStream output = request.getOutputStream()) { output.write(body); }
                Remote.requireOk(request);
                try (InputStream input = request.getInputStream()) {
                    if (new JSONObject(Remote.read(input, 4096)).optBoolean("ok")) {
                        message = R.string.tailnet_alert_signed;
                        context.getSystemService(NotificationManager.class).cancel(tag, ALERT_ID);
                    }
                }
            }
        } catch (Exception unavailable) {
            // A failed or timed-out response is never reported as a successful signature.
        } finally {
            if (request != null) request.disconnect();
        }
        Context strings = AppSettings.localizedContext(context);
        UacAlerts.notify(context, tag, RESULT_ID, new Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle(strings.getString(R.string.tailnet_alert_channel))
            .setContentText(strings.getString(message)).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setTimeoutAfter(8000).setOnlyAlertOnce(true).build());
    }

    public static final class DecisionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            AppSettings.init(context);
            DeviceAuth.init(context);
            if (!valid(intent)) return;
            if (IGNORE.equals(intent.getAction())) {
                ignore(context, intent);
            } else if (Build.VERSION.SDK_INT >= 31 && SIGN.equals(intent.getAction())) {
                Context app = context.getApplicationContext();
                PendingResult result = goAsync();
                new Thread(() -> {
                    try { sign(app, intent); }
                    finally { result.finish(); }
                }, "tailnet-sign").start();
            }
        }
    }

    public static final class ConfirmSign extends Activity {
        private static final int CONFIRM = 1;

        @Override protected void onCreate(Bundle state) {
            super.onCreate(state);
            AppSettings.init(this);
            DeviceAuth.init(this);
            if (Build.VERSION.SDK_INT >= 31 || !SIGN.equals(getIntent().getAction()) || !valid(getIntent())) { finish(); return; }
            if (state != null) return;
            Context strings = AppSettings.localizedContext(this);
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            Intent credential = keyguard != null && keyguard.isDeviceSecure()
                ? keyguard.createConfirmDeviceCredentialIntent(strings.getString(R.string.tailnet_alert_sign), null) : null;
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
                Context app = getApplicationContext();
                Intent action = getIntent();
                new Thread(() -> sign(app, action), "tailnet-sign").start();
            }
            finish();
        }
    }

    synchronized void close() {
        closed = true;
        worker.interrupt();
        HttpURLConnection request = connection;
        if (request != null) request.disconnect();
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        for (String tag : shown) manager.cancel(tag, ALERT_ID);
        shown.clear();
    }
}
