package app.privateserver.mobile;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Local disclosure and consent. This entry point is internal to the app. */
@SuppressWarnings("deprecation")
public final class PhoneHostSettingsActivity extends LocalizedActivity {
    private static final int CAPTURE = 80;
    private static final int NOTIFICATIONS = 81;
    static final String AUTO_VIEWER = "auto-viewer";
    private Button trustApprove;
    private Button battery;
    private Button forgetTrusted;
    private TextView controlStatus;
    private boolean auto;
    private final Runnable observer = this::refresh;
    private String address;
    private String consenting;
    private TextView status;
    private Button enable;
    private Button approve;
    private Button refuse;
    private Button stop;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        DeviceAuth.init(this);
        Design.applyTheme(this);
        address = getIntent().getStringExtra(PhoneRelayClient.ADDRESS);
        if (saved != null) {
            consenting = saved.getString("consenting");
            auto = saved.getBoolean("auto");
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = Design.dp(this, 20);
        content.setPadding(padding, padding, padding, padding);
        content.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        scroll.addView(content);

        TextView title = paragraph(content, 23, Design.INK);
        title.setText(R.string.phone_host_title);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        TextView disclosure = paragraph(content, 16, Design.INK);
        disclosure.setText(R.string.phone_host_disclosure);
        status = paragraph(content, 16, Design.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        enable = button(content, R.string.phone_host_enable, true, this::askEnable);
        approve = button(content, R.string.phone_host_approve, true, this::approve);
        trustApprove = button(content, R.string.phone_host_approve_trust, true, () -> {
            PhoneHostService host = PhoneHostService.active();
            if (host == null) return;
            PhoneHostTrust.trust(this, host.viewerDevice());
            approve();
        });
        refuse = button(content, R.string.phone_host_refuse, false, () -> {
            PhoneHostService host = PhoneHostService.active();
            if (host != null) host.refuse(host.pendingId());
        });
        stop = button(content, R.string.phone_host_stop, false, () -> {
            PhoneHostService host = PhoneHostService.active();
            if (host != null) host.stopByOwner();
        });
        TextView controlTitle = paragraph(content, 19, Design.INK);
        controlTitle.setText(R.string.phone_control_title);
        TextView controlHint = paragraph(content, 15, Design.MUTED);
        controlHint.setText(R.string.phone_control_disclosure);
        controlStatus = paragraph(content, 15, Design.MUTED);
        button(content, R.string.phone_control_open_settings, false, () -> new AlertDialog.Builder(this)
            .setTitle(R.string.phone_control_title)
            .setMessage(R.string.phone_control_disclosure)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.phone_control_open_settings, (dialog, which) ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .show());
        battery = button(content, R.string.phone_control_battery, false, this::askBattery);
        forgetTrusted = button(content, R.string.phone_control_forget, false, () -> {
            PhoneHostTrust.clearTrusted(this);
            refresh();
        });
        setContentView(scroll);
        refresh();
        autoConsent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        autoConsent(intent);
    }

    /** Started by PhoneHostService for a trusted viewer: open the recording consent right away. */
    private void autoConsent(Intent intent) {
        String viewer = intent == null ? null : intent.getStringExtra(AUTO_VIEWER);
        if (viewer == null) return;
        intent.removeExtra(AUTO_VIEWER);
        PhoneHostService host = PhoneHostService.active();
        if (host == null || !viewer.equals(host.pendingId())) return;
        auto = true;
        consenting = viewer;
        try {
            startActivityForResult(captureIntent(), CAPTURE);
        } catch (RuntimeException error) {
            consenting = null;
            auto = false;
            host.autoFallback(viewer);
        }
    }

    private Intent captureIntent() {
        MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
        // Android 14+: whole screen only, so the dialog has no app picker.
        if (Build.VERSION.SDK_INT >= 34) {
            return manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay());
        }
        return manager.createScreenCaptureIntent();
    }

    private void askBattery() {
        android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
        if (power.isIgnoringBatteryOptimizations(getPackageName())) { refresh(); return; }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(android.net.Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException error) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        PhoneHostService.observe(observer);
        refresh();
    }

    @Override protected void onPause() {
        PhoneHostService.unobserve(observer);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle saved) {
        super.onSaveInstanceState(saved);
        saved.putString("consenting", consenting);
        saved.putBoolean("auto", auto);
    }

    private void refresh() {
        PhoneHostService host = PhoneHostService.active();
        boolean available = host != null;
        boolean request = available && host.pendingId() != null && !host.sharing();
        boolean eligible = address != null && address.startsWith("https://") && DeviceAuth.paired(address);
        enable.setVisibility(available ? View.GONE : View.VISIBLE);
        enable.setEnabled(eligible);
        approve.setVisibility(request ? View.VISIBLE : View.GONE);
        trustApprove.setVisibility(request && PhoneHostService.control() ? View.VISIBLE : View.GONE);
        trustApprove.setEnabled(request && !host.deciding());
        controlStatus.setText(PhoneControlService.enabled(this) ? R.string.phone_control_on : R.string.phone_control_off);
        android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
        battery.setVisibility(power.isIgnoringBatteryOptimizations(getPackageName()) ? View.GONE : View.VISIBLE);
        forgetTrusted.setVisibility(PhoneHostTrust.trustedCount(this) > 0 ? View.VISIBLE : View.GONE);
        refuse.setVisibility(request ? View.VISIBLE : View.GONE);
        approve.setEnabled(request && !host.deciding());
        refuse.setEnabled(request && !host.deciding());
        stop.setVisibility(available ? View.VISIBLE : View.GONE);
        if (request) status.setText(getString(R.string.phone_host_request, host.viewerName()));
        else if (available) status.setText(host.sharing() ? R.string.phone_host_active
            : host.online() ? R.string.phone_host_waiting : R.string.phone_host_connecting);
        else status.setText(eligible ? R.string.phone_host_off : R.string.phone_relay_pair_first);
    }

    private void askEnable() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.phone_host_title)
            .setMessage(R.string.phone_host_disclosure)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.phone_host_enable, (dialog, which) -> ensureNotification())
            .show();
    }

    private void ensureNotification() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATIONS);
        } else startHost();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] result) {
        super.onRequestPermissionsResult(request, permissions, result);
        if (request == NOTIFICATIONS && result.length > 0) startHost();
    }

    private void startHost() {
        if (!PhoneHostService.canNotify(this)) {
            new AlertDialog.Builder(this)
                .setMessage(R.string.phone_host_needs_notification)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.phone_host_notifications, (dialog, which) -> startActivity(
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())))
                .show();
            return;
        }
        try {
            startForegroundService(new Intent(this, PhoneHostService.class).putExtra(PhoneRelayClient.ADDRESS, address));
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.phone_host_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void approve() {
        PhoneHostService host = PhoneHostService.active();
        if (host == null) return;
        String viewer = host.pendingId();
        if (!host.beginConsent(viewer)) return;
        consenting = viewer;
        try {
            auto = false;
            startActivityForResult(captureIntent(), CAPTURE);
        } catch (RuntimeException error) {
            host.refuse(viewer);
            consenting = null;
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != CAPTURE) return;
        String viewer = consenting;
        boolean automatic = auto;
        consenting = null;
        auto = false;
        PhoneHostService host = PhoneHostService.active();
        if (host == null || viewer == null) return;
        if (result == RESULT_OK && data != null) host.share(viewer, result, data);
        else if (automatic) host.autoFallback(viewer);
        else host.refuse(viewer);
        if (automatic) moveTaskToBack(true);
    }

    private TextView paragraph(LinearLayout parent, int size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, 0, 0, Design.dp(this, 12));
        parent.addView(view, -1, -2);
        return view;
    }

    private Button button(LinearLayout parent, int title, boolean primary, Runnable callback) {
        Button view = new Button(this);
        view.setText(title);
        view.setAllCaps(false);
        view.setTextColor(primary ? Design.DARK : Design.INK);
        Design.button(view, primary ? Design.LIME : Design.RAISED, 18, primary ? 0 : Design.LINE);
        view.setMinHeight(Design.dp(this, 48));
        view.setOnClickListener(ignored -> callback.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = Design.dp(this, 8);
        parent.addView(view, params);
        return view;
    }
}
