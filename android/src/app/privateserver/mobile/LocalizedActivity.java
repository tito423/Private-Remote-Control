package app.privateserver.mobile;

import android.app.Activity;
import android.content.Context;

/** Gives each activity and its dialogs the selected language before any views are made. */
abstract class LocalizedActivity extends Activity {
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppSettings.localizedContext(base));
    }

    @Override protected void onResume() {
        super.onResume();
        if (!getResources().getConfiguration().getLocales().get(0).equals(AppSettings.appLocale())) {
            recreate();
        }
    }
}
