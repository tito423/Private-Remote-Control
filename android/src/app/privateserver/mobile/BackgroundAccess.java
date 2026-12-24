package app.privateserver.mobile;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.Locale;

/** Android's battery saver may stop laptop alerts and phone control unless the owner allows them to keep running. */
final class BackgroundAccess {
    private static final String REVIEWED = "background-launch-reviewed";

    private BackgroundAccess() {}

    static boolean allowed(Context context) {
        return context.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(context.getPackageName());
    }

    static void ask(Activity activity) {
        if (allowed(activity)) return;
        try {
            activity.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:" + activity.getPackageName())));
        } catch (RuntimeException unsupported) {
            activity.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    /**
     * Honor and Huawei stop background apps through their own "App launch" list, whatever Android's
     * battery setting says. No API reads that list, so the owner is asked once.
     */
    static boolean needsLaunchReview() {
        String maker = Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        return (maker.equals("honor") || maker.equals("huawei")) && !AppSettings.prefs().getBoolean(REVIEWED, false);
    }

    static void openLaunchList(Activity activity) {
        AppSettings.prefs().edit().putBoolean(REVIEWED, true).apply();
        for (String owner : new String[]{"com.hihonor.systemmanager", "com.huawei.systemmanager"}) {
            try {
                activity.startActivity(new Intent().setComponent(
                    new ComponentName(owner, owner + ".startupmgr.ui.StartupNormalAppListActivity")));
                return;
            } catch (RuntimeException notOnThisPhone) { /* Missing or closed to other apps: try the next one. */ }
        }
        activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:" + activity.getPackageName())));
    }
}
