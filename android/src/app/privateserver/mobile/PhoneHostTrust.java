package app.privateserver.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;


/** Host-side choices that stay on the controlled phone: host mode on/off and its laptop. */
public final class PhoneHostTrust extends BroadcastReceiver {
    private static final String PREFS = "phone-host";
    private static final String ON = "on";
    private static final String ADDRESS = "address";

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void remember(Context context, String address) {
        prefs(context).edit().putBoolean(ON, true).putString(ADDRESS, address).apply();
    }

    static void forget(Context context) { prefs(context).edit().putBoolean(ON, false).apply(); }

    /** BOOT_COMPLETED / package replaced: bring host mode back only if the owner left it on. */
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        SharedPreferences saved = prefs(context);
        String address = saved.getString(ADDRESS, null);
        if (!saved.getBoolean(ON, false) || address == null || !PhoneHostService.canNotify(context)) return;
        try {
            context.startForegroundService(new Intent(context, PhoneHostService.class)
                .putExtra(PhoneRelayClient.ADDRESS, address));
        } catch (RuntimeException ignored) {
            // Android may refuse a background start; the owner can open the app to resume.
        }
    }
}
