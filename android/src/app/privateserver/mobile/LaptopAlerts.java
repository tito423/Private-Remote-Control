package app.privateserver.mobile;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LaptopAlerts extends Service {
    private static final int MONITOR_ID = 17320;
    private static final String MONITOR_CHANNEL = "laptop-alerts";
    private final Map<String, TailnetAlerts> tailnet = new HashMap<>();

    static boolean allowed(Context context) {
        return Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED;
    }

    static void resume(Context context) {
        if (allowed(context) && AppSettings.laptops().stream().anyMatch(laptop -> DeviceAuth.paired(laptop.address))) {
            context.startForegroundService(new Intent(context, LaptopAlerts.class));
        } else {
            context.stopService(new Intent(context, LaptopAlerts.class));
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
        tailnet.entrySet().removeIf(entry -> {
            if (addresses.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        for (String address : addresses) {
            tailnet.computeIfAbsent(address, value -> new TailnetAlerts(this, value));
        }
        return START_STICKY;
    }

    private void updateChannels() {
        Context strings = AppSettings.localizedContext(this);
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(MONITOR_CHANNEL,
            strings.getString(R.string.laptop_alert_monitor), NotificationManager.IMPORTANCE_LOW));
        TailnetAlerts.createChannel(this, strings);
    }

    static Uri actionUri(String type, String address, String id, String choice) {
        return new Uri.Builder().scheme("private-server").authority(type)
            .appendPath(address).appendPath(id).appendPath(choice).build();
    }

    static boolean unlocked(Context context) {
        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        return keyguard != null && keyguard.isDeviceSecure() && !keyguard.isDeviceLocked();
    }

    static void notify(Context context, String tag, int id, Notification notification) {
        try { context.getSystemService(NotificationManager.class).notify(tag, id, notification); }
        catch (SecurityException revoked) { Log.d("PrivateServer", "Notification permission changed."); }
    }

    @Override public void onDestroy() {
        for (TailnetAlerts poll : tailnet.values()) poll.close();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
