package app.privateserver.mobile;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Quick Settings tile that toggles the current paired laptop's Windows dark/light theme in one tap.
 * Respects {@link AppLock}: if the app lock is active and locked, opens the app instead of sending a request.
 */
public final class LaptopThemeTile extends TileService {
    private static final int OPEN_APP_REQUEST_CODE = 7120;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean refreshing;
    private boolean toggling;
    private String toggleAfterRefresh;
    private boolean listening;
    private boolean destroyed;

    static void requestRefresh(Context context) {
        try {
            requestListeningState(context.getApplicationContext(),
                new ComponentName(context.getApplicationContext(), LaptopThemeTile.class));
        } catch (Exception ignored) { }
    }

    @Override public void onStartListening() {
        super.onStartListening();
        AppSettings.init(this);
        DeviceAuth.init(this);
        listening = true;
        String address = AppSettings.currentLaptop();
        boolean paired = !address.isEmpty() && DeviceAuth.paired(address);
        applyTile(paired, AppSettings.laptopTheme(address), toggling);
        if (paired && !AppLock.lockedNow(this) && !refreshing && !toggling) refreshStateFromLaptop(address);
    }

    @Override public void onStopListening() {
        listening = false;
        super.onStopListening();
    }

    @Override public void onClick() {
        super.onClick();
        AppSettings.init(this);
        DeviceAuth.init(this);
        if (AppLock.lockedNow(this)) {
            openApp();
            return;
        }
        String address = AppSettings.currentLaptop();
        if (address.isEmpty() || !DeviceAuth.paired(address)) {
            openApp();
            return;
        }
        if (toggling) return;
        if (refreshing) {
            toggleAfterRefresh = address;
            return;
        }
        toggle(address);
    }

    private void toggle(String address) {
        toggling = true;
        applyTile(true, AppSettings.laptopTheme(address), true);
        worker.execute(() -> {
            try {
                TasksApi.ThemeState state = new TasksApi(address).toggleTheme();
                AppSettings.laptopTheme(address, state.apps);
                ui.post(() -> finishToggle(address, state, null));
            } catch (Exception error) {
                ui.post(() -> finishToggle(address, null, error));
            }
        });
    }

    private void finishToggle(String address, TasksApi.ThemeState state, Exception error) {
        toggling = false;
        if (destroyed || !address.equals(AppSettings.currentLaptop())) return;
        String mode = AppSettings.laptopTheme(address);
        applyTile(true, mode, false);
        Context localized = AppSettings.localizedContext(this);
        String message = error == null ? localized.getString(state.isDark()
            ? R.string.laptop_theme_switched_dark : R.string.laptop_theme_switched_light)
            : Remote.explain(localized, error);
        Toast.makeText(localized, message, error == null ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
    }

    @Override public void onDestroy() {
        destroyed = true;
        worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void refreshStateFromLaptop(String address) {
        refreshing = true;
        worker.execute(() -> {
            try {
                TasksApi.ThemeState state = new TasksApi(address).getTheme();
                if (state.isKnown()) AppSettings.laptopTheme(address, state.apps);
            } catch (Exception ignored) {
                // Keep cached state quietly when the laptop is asleep or unreachable.
            }
            ui.post(() -> {
                if (destroyed) return;
                refreshing = false;
                if (listening && address.equals(AppSettings.currentLaptop())) {
                    applyTile(true, AppSettings.laptopTheme(address), false);
                }
                String queuedAddress = toggleAfterRefresh;
                toggleAfterRefresh = null;
                if (queuedAddress != null && queuedAddress.equals(AppSettings.currentLaptop())) onClick();
            });
        });
    }

    private void applyTile(boolean paired, String mode, boolean toggling) {
        Tile tile = getQsTile();
        if (tile == null) return;
        Context localized = AppSettings.localizedContext(this);
        tile.setLabel(localized.getString(R.string.laptop_theme_tile_label));

        int iconRes;
        String subtitle;
        int tileState;
        if (!paired) {
            iconRes = R.drawable.ic_tile_laptop_theme;
            subtitle = localized.getString(R.string.not_paired_with_device_key);
            tileState = Tile.STATE_UNAVAILABLE;
        } else if (AppLock.lockedNow(this)) {
            iconRes = R.drawable.ic_tile_laptop_theme;
            subtitle = localized.getString(R.string.app_lock);
            tileState = Tile.STATE_INACTIVE;
        } else if (toggling) {
            iconRes = TasksApi.MODE_LIGHT.equals(mode) ? R.drawable.ic_tile_theme_light : R.drawable.ic_tile_theme_dark;
            subtitle = localized.getString(R.string.laptop_theme_switching);
            tileState = Tile.STATE_ACTIVE;
        } else if (TasksApi.MODE_DARK.equals(mode)) {
            iconRes = R.drawable.ic_tile_theme_dark;
            subtitle = localized.getString(R.string.laptop_theme_dark);
            tileState = Tile.STATE_ACTIVE;
        } else if (TasksApi.MODE_LIGHT.equals(mode)) {
            iconRes = R.drawable.ic_tile_theme_light;
            subtitle = localized.getString(R.string.laptop_theme_light);
            tileState = Tile.STATE_INACTIVE;
        } else {
            iconRes = R.drawable.ic_tile_laptop_theme;
            subtitle = localized.getString(R.string.laptop_theme_toggle_short);
            tileState = Tile.STATE_INACTIVE;
        }

        tile.setIcon(Icon.createWithResource(this, iconRes));
        tile.setState(tileState);
        if (Build.VERSION.SDK_INT >= 29) {
            tile.setSubtitle(subtitle);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            tile.setStateDescription(subtitle);
        }
        tile.setContentDescription(localized.getString(R.string.laptop_theme_tile_description, subtitle));
        tile.updateTile();
    }

    @SuppressWarnings("deprecation")
    private void openApp() {
        Intent intent = new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pending = PendingIntent.getActivity(this, OPEN_APP_REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pending);
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
