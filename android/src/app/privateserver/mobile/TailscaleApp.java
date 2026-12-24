package app.privateserver.mobile;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** The Tailscale app carries the connection to the laptop, so a new phone needs it first. */
final class TailscaleApp {
    static final String PACKAGE = "com.tailscale.ipn";
    private static final Uri IN_PLAY_APP = Uri.parse("market://details?id=" + PACKAGE);
    private static final Uri IN_BROWSER = Uri.parse("https://play.google.com/store/apps/details?id=" + PACKAGE);

    private TailscaleApp() {}

    static boolean installed(Context context) { return launcher(context) != null; }

    /** Opens Tailscale, or its Google Play page when it is not installed. */
    static void open(Activity activity) {
        Intent launcher = launcher(activity);
        if (launcher != null) { activity.startActivity(launcher); return; }
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, IN_PLAY_APP)); }
        catch (ActivityNotFoundException noPlayStore) {
            try { activity.startActivity(new Intent(Intent.ACTION_VIEW, IN_BROWSER)); }
            catch (ActivityNotFoundException noBrowser) {
                android.widget.Toast.makeText(activity, IN_BROWSER.toString(), android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }

    private static Intent launcher(Context context) {
        return context.getPackageManager().getLaunchIntentForPackage(PACKAGE);
    }
}
