package app.privateserver.mobile;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.View;

/** What every screen shares: the selected language before any views are made, and the app lock. */
abstract class LocalizedActivity extends Activity {
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppSettings.localizedContext(base));
    }

    /** Only the lock screen itself may show while the app is locked. */
    boolean isLockScreen() { return false; }

    private boolean behindLock() { return !isLockScreen() && AppLock.locked(this); }

    @Override protected void onStart() {
        super.onStart();
        AppLock.screenShown();
        hideBehindLock();
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!AppLock.enabled(this));
    }

    @Override protected void onResume() {
        super.onResume();
        if (!getResources().getConfiguration().getLocales().get(0).equals(AppSettings.appLocale())) {
            recreate();
            return;
        }
        hideBehindLock();
        if (behindLock()) startActivity(AppLockActivity.intent(this, AppLockActivity.Mode.UNLOCK));
    }

    @Override protected void onStop() {
        AppLock.screenHidden();
        super.onStop();
    }

    private void hideBehindLock() {
        findViewById(android.R.id.content).setVisibility(behindLock() ? View.INVISIBLE : View.VISIBLE);
    }
}
