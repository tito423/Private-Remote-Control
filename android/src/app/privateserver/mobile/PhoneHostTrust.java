package app.privateserver.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Host-side choices that stay on the controlled phone: host mode on/off, its laptop, and trusted viewers. */
public final class PhoneHostTrust extends BroadcastReceiver {
    private static final String PREFS = "phone-host";
    private static final String ON = "on";
    private static final String ADDRESS = "address";
    private static final String TRUSTED = "trusted";
    private static final String ID = "[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}";

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void remember(Context context, String address) {
        prefs(context).edit().putBoolean(ON, true).putString(ADDRESS, address).apply();
    }

    static void forget(Context context) { prefs(context).edit().putBoolean(ON, false).apply(); }

    static boolean trusted(Context context, String deviceId) {
        return deviceId != null && prefs(context).getStringSet(TRUSTED, new HashSet<>()).contains(deviceId);
    }

    static void trust(Context context, String deviceId) {
        if (deviceId == null || !deviceId.matches(ID)) return;
        Set<String> next = new HashSet<>(prefs(context).getStringSet(TRUSTED, new HashSet<>()));
        next.add(deviceId);
        prefs(context).edit().putStringSet(TRUSTED, next).apply();
    }

    static int trustedCount(Context context) { return prefs(context).getStringSet(TRUSTED, new HashSet<>()).size(); }

    static void clearTrusted(Context context) { prefs(context).edit().remove(TRUSTED).apply(); }

    /** BOOT_COMPLETED / package replaced: bring host mode back only if the owner left it on. */
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        SharedPreferences saved = prefs(context);
        String address = saved.getString(ADDRESS, null);
        if (!saved.getBoolean(ON, false) || address == null || !PhoneHostService.canNotify(context)) return;
        try {
            context.startForegroundService(new Intent(context, PhoneHostService.class)
                .putExtra(PhoneRelayClient.ADDRESS, address).putExtra(PhoneHostService.FROM_BOOT, true));
        } catch (RuntimeException ignored) {
            // Android may refuse a background start; the owner can open the app to resume.
        }
    }
}
