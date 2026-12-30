package app.privateserver.mobile;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import static app.privateserver.mobile.Design.*;

public final class DesktopActivity extends LocalizedActivity {
    // The server sends Arabic error text for these existing control-flow checks.
    private static final String SERVER_PAIRING = "اقتران";
    private static final String SERVER_CANCELLED = "إلغاء";
    private static final String SERVER_DENIED = "رفض";
    private static final String SERVER_VIEW_ONLY = "العرض فقط";
    private static final int MAX_CLIPBOARD_TEXT_BYTES = 1024 * 1024;
    // Modifier bits of the "key" op: Shift=1, Ctrl=2, Alt=4, Win=8 (DesktopHost Chord).
    private static final int KEY_V = 0x56, MOD_CTRL = 2;
    private static final int MAX_CLIPBOARD_IMAGE_BYTES = 10 * 1024 * 1024;
    private static final int REQ_UNLOCK_USE = 301;
    private static final int REQ_UNLOCK_SAVE = 302;
    private static final int REQ_SEND_FILE = 303;
    private static final int REQ_RECV_FILE = 304;

    private enum PointerMode {
        TOUCH(R.string.pointer_touch), MOUSE(R.string.pointer_mouse), BOTH(R.string.pointer_both);

        final int label;
        PointerMode(int label) { this.label = label; }
    }

    private static final class SessionEndEvent {
        final String reason;
        final String category;
        final Boolean retryable;

        SessionEndEvent(String reason, String category, Boolean retryable) {
            this.reason = reason == null ? "" : reason;
            this.category = category == null ? "" : category;
            this.retryable = retryable;
        }
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    // Unbounded pool so a stuck request never blocks the next reconnect attempt.
    private final ExecutorService network = Executors.newCachedThreadPool();
    private final ExecutorService clipboardWork = Executors.newSingleThreadExecutor();
    private final ArrayDeque<JSONObject> events = new ArrayDeque<>();
    private final AtomicReference<StreamFrame> nextFrame = new AtomicReference<>();

    /** A decoded frame and the part of the laptop monitor it shows (null: the whole monitor). */
    private static final class StreamFrame {
        final Bitmap bitmap;
        final StreamRegion region;
        StreamFrame(Bitmap bitmap, StreamRegion region) {
            this.bitmap = bitmap;
            this.region = region;
        }
    }
    private final AtomicInteger framesInWindow = new AtomicInteger();
    private final AtomicLong bytesInWindow = new AtomicLong();
    private final AtomicInteger skippedInWindow = new AtomicInteger();
    private final AtomicInteger skippedTotal = new AtomicInteger();
    // Wait briefly before calculating rates so an immediate tick does not report a false 0 FPS.
    private static final long STATS_MIN_WINDOW_MS = 250;

    private Remote remote;
    private PhoneRelayClient phoneRelay;
    private String phoneDevice;
    private boolean phoneViewOnly = true;
    private final ExecutorService phoneInput = Executors.newSingleThreadExecutor();
    private String uacPrompt;
    private String key = "";
    private volatile String session = "";
    private JSONArray screens = new JSONArray();
    private JSONArray serverRoots = new JSONArray();
    private volatile int generation;
    private volatile int audioGeneration;
    private volatile HttpURLConnection streamConnection;
    private volatile long lastStreamPacket;
    private String resumeSession = "", resumeToken = "", streamLease = "";
    private long resumeUntil;
    private final ReconnectPolicy reconnectPolicy = new ReconnectPolicy();
    private ReconnectPolicy.Action pendingReconnectAction = ReconnectPolicy.Action.RELOAD_SCREENS;
    private boolean reconnectInFlight, pingPending, hasConnectedOnce;
    private LinearLayout reconnectOverlay;
    private TextView reconnectMessage;
    private TextView reconnectButton;
    private volatile HttpURLConnection audioConnection;
    private int screenId, quality = 1, customFps = 0;
    private boolean autoQuality = true;
    private boolean flushScheduled, sending, stopped, locked, fullscreen, viewOnly;
    private boolean deviceTrusted = false;
    private String laptopThemeMode = "";
    private int laptopThemeRevision;
    private boolean togglingLaptopTheme = false;
    private boolean clipboardSyncEnabled = false;
    private boolean clipboardToggledExplicitly = false;
    private boolean audioEnabled = false;
    private boolean privacyActive = false;
    private boolean lockOnEnd = false;
    private boolean keysBarVisible = false;
    private boolean userDisconnected = false;
    private int stickyMods = 0;
    private int lockedMods = 0;
    private long lastRttMs = StreamStats.UNKNOWN;
    private long lastStatsAt = 0;
    private int lastFps = StreamStats.UNKNOWN;
    private int lastKbps = StreamStats.UNKNOWN;
    private int lastSkippedPerSec = StreamStats.UNKNOWN;
    private volatile long lastRemoteClipSeq = 0;
    private final ClipboardDelivery clipboardDelivery = new ClipboardDelivery();
    private volatile boolean suppressNextLocalClip = false;

    private PointerMode pointerMode;
    private JSONObject windows;
    private RdpSession rdp;
    private String pendingWindowsUser, pendingWindowsPassword;
    private String pendingUploadRoot = "";
    private JSONObject pendingDownloadItem = null;

    private ScreenView surface;
    private TextView status;
    private StatsCardView statsCard;
    private TextView mouseMode;
    private TextView fullscreenMode;
    private TextView clipButton;
    private TextView audioButton, micButton;
    private volatile boolean micOn;
    private Thread micThread;
    private TextView keysButton;
    private LinearLayout desktopHeader;
    private LinearLayout specialKeysBar;
    private TextView[] modButtons = new TextView[4];
    private View exitFullscreen;
    private Keyboard keyboard;

    private ClipboardManager clipboardManager;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean transferReceiverRegistered = false;

    private final Runnable flushWork = this::flush;
    private final Runnable statsAndPingWork = this::runStatsAndPing;
    private final Runnable reconnectWork = this::attemptReconnect;

    private final ClipboardManager.OnPrimaryClipChangedListener localClipListener = () -> {
        if (suppressNextLocalClip) {
            suppressNextLocalClip = false;
            return;
        }
        syncPhoneClipboardToLaptop(false);
    };

    private final BroadcastReceiver transferReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            updateTransferNotice();
        }
    };

    @Override protected void onCreate(Bundle previous) {
        super.onCreate(previous);
        DeviceAuth.init(this);
        Design.applyTheme(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try { remote = new Remote(getIntent().getStringExtra("address")); }
        catch (Exception error) { finish(); return; }
        phoneDevice = getIntent().getStringExtra(PhoneViewer.DEVICE);
        if (phoneDevice != null) {
            try { phoneRelay = new PhoneRelayClient(remote.base); }
            catch (Exception error) { toast(Remote.explain(this, error)); finish(); return; }
            viewOnly = true; // the laptop desktop paths stay disabled; phone input has its own path
            phoneViewOnly = getIntent().getBooleanExtra(PhoneViewer.VIEW_ONLY, true);
            screenId = -1;
            pointerMode = PointerMode.TOUCH;
            showPhoneScreen();
            begin();
            return;
        }
        int saved = getPreferences(MODE_PRIVATE).getInt("pointer-mode", PointerMode.TOUCH.ordinal());
        pointerMode = PointerMode.values()[Math.max(0, Math.min(PointerMode.values().length - 1, saved))];
        clipboardManager = getSystemService(ClipboardManager.class);
        connectivityManager = getSystemService(ConnectivityManager.class);
        key = DesktopKeys.get(this, remote.base);
        try { windows = new JSONObject(DesktopKeys.get(this, remote.base + "#windows-server")); }
        catch (Exception ignored) {}
        registerNetworkWatcher();
        uacPrompt = getIntent().getStringExtra(UacAlerts.EXTRA_PROMPT);
        if (uacPrompt != null) {
            if (!DeviceAuth.paired(remote.base)) {
                toast(getString(R.string.uac_alert_expired));
                finish();
                return;
            }
            showDesktop();
            screenId = -1;
            begin();
        } else if (key.isEmpty() && !DeviceAuth.paired(remote.base)) showPair("");
        else { showDesktop(); loadScreens(); }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String prompt = intent.getStringExtra(UacAlerts.EXTRA_PROMPT);
        if (prompt == null || remote == null || phoneRelay != null) return;
        setIntent(intent);
        if (!remote.base.equals(intent.getStringExtra("address"))) {
            recreate();
        } else if (session.isEmpty() && !viewOnly && DeviceAuth.paired(remote.base)) {
            stopped = false;
            userDisconnected = false;
            uacPrompt = prompt;
            screenId = -1;
            if (surface == null) showDesktop();
            begin();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (phoneRelay != null) {
            if (stopped) {
                stopped = false;
                status.setText(R.string.phone_view_ended);
            }
            return;
        }
        if (!transferReceiverRegistered) {
            IntentFilter filter = new IntentFilter(Transfers.CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(transferReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(transferReceiver, filter);
            transferReceiverRegistered = true;
        }
        if (clipboardManager != null) {
            try { clipboardManager.addPrimaryClipChangedListener(localClipListener); } catch (Exception ignored) {}
        }
        if (stopped && surface != null && (!key.isEmpty() || DeviceAuth.paired(remote.base))) {
            stopped = false;
            userDisconnected = false;
            loadScreens();
        }
    }

    @Override protected void onStop() {
        stopped = true;
        ui.removeCallbacks(reconnectWork);
        ui.removeCallbacks(statsAndPingWork);
        if (clipboardManager != null) {
            try { clipboardManager.removePrimaryClipChangedListener(localClipListener); } catch (Exception ignored) {}
        }
        if (transferReceiverRegistered) {
            try { unregisterReceiver(transferReceiver); } catch (Exception ignored) {}
            transferReceiverRegistered = false;
        }
        endStream();
        super.onStop();
    }

    // ==================== Phone microphone -> laptop microphone ====================

    private void toggleMic() {
        if (micOn) { stopMic(); return; }
        if (session.isEmpty() || viewOnly || !deviceTrusted) { toast(getString(R.string.phone_mic_trusted_only)); return; }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 301);
            return;
        }
        startMic();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 301 && results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) startMic();
        else if (request == 301) toast(getString(R.string.phone_mic_permission));
    }

    private void startMic() {
        final String activeSession = session;
        micOn = true;
        updateToggleButtons();
        toast(getString(R.string.phone_mic_started));
        micThread = new Thread(() -> {
            final int rate = 16000;
            int minimum = android.media.AudioRecord.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
            android.media.AudioRecord recorder = null;
            HttpURLConnection connection = null;
            String failure = null;
            try {
                recorder = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
                    android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum, 6400));
                connection = remote.connection("POST", "/api/desktop/mic?session=" + Uri.encode(activeSession));
                connection.setDoOutput(true);
                connection.setChunkedStreamingMode(3200);
                connection.setRequestProperty("Content-Type", "application/octet-stream");
                connection.setReadTimeout(0);
                recorder.startRecording();
                byte[] buffer = new byte[3200]; // 100 ms
                try (java.io.OutputStream out = connection.getOutputStream()) {
                    while (micOn && session.equals(activeSession)) {
                        int read = recorder.read(buffer, 0, buffer.length);
                        if (read > 0) { out.write(buffer, 0, read); out.flush(); }
                        else if (read < 0) break;
                    }
                }
                int code = connection.getResponseCode();
                if (code == 503) failure = getString(R.string.phone_mic_no_cable);
                else if (code >= 400) failure = getString(R.string.phone_mic_failed);
            } catch (Exception error) {
                if (micOn) failure = getString(R.string.phone_mic_failed);
            } finally {
                if (recorder != null) { try { recorder.stop(); } catch (Exception ignored) {} recorder.release(); }
                if (connection != null) connection.disconnect();
                final String message = failure;
                ui.post(() -> {
                    micOn = false;
                    updateToggleButtons();
                    if (message != null) toast(message);
                });
            }
        }, "phone-mic");
        micThread.start();
    }

    private void stopMic() {
        if (!micOn) return;
        micOn = false;
        updateToggleButtons();
        toast(getString(R.string.phone_mic_stopped));
    }

    @Override protected void onDestroy() {
        micOn = false;
        unregisterNetworkWatcher();
        endStream();
        ui.removeCallbacksAndMessages(null);
        clipboardWork.shutdownNow();
        network.shutdown();
        super.onDestroy();
    }

    private void registerNetworkWatcher() {
        if (connectivityManager == null) return;
        try {
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network net) {
                    ui.post(() -> {
                        if (!stopped && !isDestroyed() && session.isEmpty() && !userDisconnected
                                && reconnectPolicy.isActive() && !reconnectInFlight) {
                            ui.removeCallbacks(reconnectWork);
                            ui.postDelayed(reconnectWork, 150);
                        }
                    });
                }
            };
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        } catch (Exception ignored) { networkCallback = null; }
    }

    private void unregisterNetworkWatcher() {
        if (connectivityManager != null && networkCallback != null) {
            try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
            networkCallback = null;
        }
    }

    private int d(int value) { return dp(this, value); }

    private LinearLayout layout(int direction) {
        LinearLayout pane = new LinearLayout(this);
        pane.setOrientation(direction);
        pane.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        if (direction == LinearLayout.HORIZONTAL) pane.setGravity(Gravity.CENTER_VERTICAL);
        return pane;
    }

    private TextView label(String content, int size, int color) {
        TextView label = new TextView(this);
        label.setText(content);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        label.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        label.setLineSpacing(d(4), 1);
        return label;
    }

    private TextView action(String caption, boolean primary, Runnable callback) {
        TextView button = label(caption, 13, primary ? DARK : INK);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(d(44));
        button.setPadding(d(11), d(4), d(11), d(4));
        button(button, primary ? LIME : RAISED, 13, primary ? 0 : LINE);
        button.setOnClickListener(view -> callback.run());
        button.setFocusable(true);
        return button;
    }

    private void styleToggleButton(TextView button, boolean active, String caption) {
        if (button == null) return;
        button.setText(caption);
        button.setTextColor(active ? DARK : INK);
        button(button, active ? LIME : RAISED, 13, active ? 0 : LINE);
    }

    private LinearLayout shell() {
        LinearLayout pane = layout(LinearLayout.VERTICAL);
        pane.setBackgroundColor(BG);
        return pane;
    }

    private LinearLayout header(String caption, String details) {
        LinearLayout bar = layout(LinearLayout.HORIZONTAL);
        bar.setPadding(d(12), d(7), d(12), d(7));
        bar.addView(action(getString(R.string.exit), false, () -> { userDisconnected = true; finish(); }), -2, d(46));
        LinearLayout titles = layout(LinearLayout.VERTICAL);
        titles.setPadding(d(8), 0, d(10), 0);
        TextView title = label(caption, 19, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titles.addView(title);
        status = label(details, 12, LIME);
        titles.addView(status);
        bar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        return bar;
    }

    private void showPair(String error) {
        surface = null;
        LinearLayout pane = shell();
        pane.addView(header(getString(R.string.link_phone), getString(R.string.private_control_tailscale)), -1, d(69));
        LinearLayout card = layout(LinearLayout.VERTICAL);
        card.setBackground(shape(this, SURFACE, 24, LINE));
        card.setPadding(d(17), d(18), d(17), d(17));
        TextView title = label(getString(R.string.desktop_pairing_title), 24, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(title);
        TextView instructions = label(getString(R.string.desktop_pairing_help), 15, MUTED);
        instructions.setPadding(0, d(9), 0, d(12));
        card.addView(instructions);
        EditText code = new EditText(this);
        code.setSingleLine(true);
        code.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        code.setTextDirection(View.TEXT_DIRECTION_LTR);
        code.setGravity(Gravity.CENTER);
        code.setTextColor(INK);
        code.setHintTextColor(MUTED);
        code.setHint(getString(R.string.ten_digit_code));
        code.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        code.setBackground(shape(this, RAISED, 13, LINE));
        card.addView(code, -1, d(54));
        TextView message = label(error, 13, RED);
        message.setPadding(0, d(4), 0, d(6));
        card.addView(message);
        TextView send = action(getString(R.string.link_this_phone), true, () -> {
            String raw = digits(code.getText().toString());
            if (raw.length() != 10) { message.setText(getString(R.string.enter_ten_digits)); return; }
            message.setText(getString(R.string.verifying));
            network.execute(() -> {
                try {
                    String response = remote.desktop("POST", "pair", null, Remote.object("code", raw));
                    String saved = new JSONObject(response).getString("key");
                    DesktopKeys.put(this, remote.base, saved);
                    ui.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        key = saved;
                        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(code.getWindowToken(), 0);
                        showDesktop();
                        if (!stopped) loadScreens();
                    });
                } catch (Exception fault) { ui.post(() -> message.setText(Remote.explain(this, fault))); }
            });
        });
        card.addView(send, -1, d(48));
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(-1, -2);
        placement.setMargins(d(18), d(16), d(18), d(16));
        pane.addView(card, placement);
        setContentView(pane);
    }

    private static String digits(String value) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            int digit = Character.digit(value.charAt(index), 10);
            if (digit >= 0) result.append(digit);
        }
        return result.toString();
    }

    private void showPhoneScreen() {
        LinearLayout pane = shell();
        String name = getIntent().getStringExtra(PhoneViewer.NAME);
        pane.addView(header(name == null || name.trim().isEmpty() ? getString(R.string.phone_view_title) : name,
            getString(R.string.phone_view_waiting)), -1, -2);
        surface = new ScreenView(this);
        surface.setContentDescription(getString(R.string.phone_view_title));
        pane.addView(surface, new LinearLayout.LayoutParams(-1, 0, 1));
        if (!phoneViewOnly) {
            LinearLayout keys = layout(LinearLayout.HORIZONTAL);
            keys.setPadding(d(4), d(4), d(4), d(4));
            keys.addView(action(getString(R.string.phone_key_back), false, () -> phoneKey("back")));
            keys.addView(action(getString(R.string.phone_key_home), false, () -> phoneKey("home")));
            keys.addView(action(getString(R.string.phone_key_recents), false, () -> phoneKey("recents")));
            keys.addView(action(getString(R.string.phone_key_notifications), false, () -> phoneKey("notifications")));
            keys.addView(action(getString(R.string.phone_key_keyboard), false, this::phoneKeyboard));
            keys.addView(action(getString(R.string.phone_key_more), false, this::phoneMore));
            android.widget.HorizontalScrollView strip = new android.widget.HorizontalScrollView(this);
            strip.setHorizontalScrollBarEnabled(false);
            strip.addView(keys);
            pane.addView(strip, -1, d(56));
        }
        setContentView(pane);
    }

    private void phoneSend(JSONObject event) {
        final String ticket = session, device = phoneDevice;
        if (phoneRelay == null || phoneViewOnly || ticket == null || ticket.isEmpty()) return;
        phoneInput.execute(() -> {
            try { phoneRelay.input(device, ticket, event); }
            catch (Exception error) { ui.post(() -> toast(Remote.explain(this, error))); }
        });
    }

    private void phoneKey(String key) { phoneSend(Remote.object("type", "key", "key", key)); }

    private void phoneMore() {
        String[] keys = {"quick", "volume-up", "volume-down", "lock", "power", "screenshot"};
        String[] names = {getString(R.string.phone_key_quick), getString(R.string.phone_key_volume_up),
            getString(R.string.phone_key_volume_down), getString(R.string.phone_key_lock),
            getString(R.string.phone_key_power), getString(R.string.phone_key_screenshot)};
        new android.app.AlertDialog.Builder(this).setItems(names, (dialog, which) -> phoneKey(keys[which])).show();
    }

    private void phoneKeyboard() {
        android.widget.EditText field = new android.widget.EditText(this);
        field.setSingleLine(false);
        field.setHint(R.string.phone_key_type_hint);
        new android.app.AlertDialog.Builder(this)
            .setTitle(R.string.phone_key_keyboard)
            .setView(field)
            .setNeutralButton(R.string.phone_key_delete, (dialog, which) -> phoneSend(Remote.object("type", "text", "text", "\b")))
            .setNegativeButton(R.string.phone_key_enter, (dialog, which) -> {
                String text = field.getText().toString();
                if (!text.isEmpty()) phoneSend(Remote.object("type", "text", "text", text));
                phoneSend(Remote.object("type", "text", "text", "\n"));
            })
            .setPositiveButton(R.string.phone_key_send, (dialog, which) -> {
                String text = field.getText().toString();
                if (!text.isEmpty() && text.length() <= 2000) phoneSend(Remote.object("type", "text", "text", text));
            })
            .show();
        field.requestFocus();
    }

    private void showDesktop() {
        LinearLayout pane = shell();
        desktopHeader = header(getString(R.string.remote_desktop), getString(R.string.connecting_to_computer));
        desktopHeader.addView(action(getString(R.string.more), false, this::displayOptions), -2, d(46));
        pane.addView(desktopHeader, -1, d(64));

        surface = new ScreenView(this);
        surface.setContentDescription(getString(R.string.windows_desktop));
        FrameLayout viewport = new FrameLayout(this);
        viewport.addView(surface, new FrameLayout.LayoutParams(-1, -1));

        statsCard = new StatsCardView(this, this::showStatsOptions);
        viewport.addView(statsCard);

        reconnectOverlay = layout(LinearLayout.VERTICAL);
        reconnectOverlay.setGravity(Gravity.CENTER_HORIZONTAL);
        reconnectOverlay.setPadding(d(16), d(12), d(16), d(12));
        reconnectOverlay.setBackground(shape(this, 0xFF0B110B, 10, 0x66FFFFFF));
        reconnectOverlay.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        reconnectMessage = label(getString(R.string.screen_reconnecting), 14, 0xFFF4F8EF);
        reconnectMessage.setGravity(Gravity.CENTER);
        reconnectOverlay.addView(reconnectMessage, new LinearLayout.LayoutParams(-2, -2));
        reconnectButton = action(getString(R.string.reconnect), true, this::reconnectNow);
        reconnectButton.setMinHeight(d(48));
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, -2);
        buttonParams.topMargin = d(10);
        reconnectOverlay.addView(reconnectButton, buttonParams);
        reconnectOverlay.setVisibility(View.GONE);
        FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        overlayParams.setMargins(d(20), d(20), d(20), d(20));
        viewport.addView(reconnectOverlay, overlayParams);

        LinearLayout fullscreenControls = layout(LinearLayout.HORIZONTAL);
        fullscreenMode = action(modeLabel(), false, this::choosePointerMode);
        fullscreenControls.addView(fullscreenMode);
        fullscreenControls.addView(action(getString(R.string.show_tools), false, () -> fullscreen(false)));
        exitFullscreen = fullscreenControls;
        exitFullscreen.setVisibility(View.GONE);
        exitFullscreen.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (fullscreen && statsCard != null) statsCard.topClearance(Math.max(d(54), b));
        });
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(-2, d(46), Gravity.TOP | Gravity.START);
        corner.setMargins(d(8), d(8), d(8), 0);
        viewport.addView(exitFullscreen, corner);
        pane.addView(viewport, new LinearLayout.LayoutParams(-1, 0, 1));

        specialKeysBar = buildSpecialKeysBar();
        specialKeysBar.setVisibility(View.GONE);
        pane.addView(specialKeysBar, -1, d(48));

        LinearLayout controls = layout(LinearLayout.HORIZONTAL);
        controls.setPadding(d(4), d(4), d(4), d(4));
        controls.setBackgroundColor(SURFACE);
        controls.addView(action(getString(R.string.keyboard), false, this::showKeyboard));
        controls.addView(action(getString(R.string.laptop_windows), false, this::showOpenWindows));
        controls.addView(action(getString(R.string.laptop_terminal), false, this::showTerminal));
        controls.addView(action(getString(R.string.desktop_files), false, this::fileTransferMenu));
        keysButton = action(getString(R.string.keys), false, this::toggleSpecialKeysBar);
        controls.addView(keysButton);
        clipButton = action(getString(R.string.clipboard), false, this::clipboardMenu);
        controls.addView(clipButton);
        audioButton = action(getString(R.string.sound), false, this::toggleAudio);
        controls.addView(audioButton);
        micButton = action(getString(R.string.phone_mic), false, this::toggleMic);
        controls.addView(micButton);
        controls.addView(action(getString(R.string.screenshot), false, this::takeRemoteScreenshot));
        controls.addView(action(getString(R.string.displays), false, this::monitors));
        controls.addView(action(getString(R.string.quality), false, this::qualities));
        controls.addView(action(getString(R.string.shortcuts), false, this::shortcuts));
        controls.addView(action(getString(R.string.windows_sign_in), true, this::windowsSignIn));

        HorizontalScrollView desktopTools = new HorizontalScrollView(this);
        desktopTools.setHorizontalScrollBarEnabled(false);
        desktopTools.setFillViewport(true);
        desktopTools.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        desktopTools.addView(controls, -2, -1);

        LinearLayout toolbar = layout(LinearLayout.HORIZONTAL);
        toolbar.setBackgroundColor(SURFACE);
        toolbar.setPadding(d(4), 0, d(4), 0);
        mouseMode = action(modeLabel(), false, this::choosePointerMode);
        toolbar.addView(mouseMode, -2, d(46));
        toolbar.addView(desktopTools, new LinearLayout.LayoutParams(0, -1, 1));
        pane.addView(toolbar, -1, d(56));

        keyboard = new Keyboard(this);
        pane.addView(keyboard, 1, 1);
        setContentView(pane);
        updateToggleButtons();
    }

    private LinearLayout buildSpecialKeysBar() {
        LinearLayout wrapper = layout(LinearLayout.HORIZONTAL);
        wrapper.setBackgroundColor(0xFF141D16);
        wrapper.setPadding(d(4), d(3), d(4), d(3));
        LinearLayout row = layout(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        String[] modLabels = { getString(R.string.key_shift), getString(R.string.key_ctrl), getString(R.string.key_alt), getString(R.string.key_win) };
        for (int i = 0; i < 4; i++) {
            final int bit = 1 << i;
            TextView btn = miniKeyButton(modLabels[i], () -> toggleStickyMod(bit));
            btn.setOnLongClickListener(v -> { toggleLockedMod(bit); return true; });
            modButtons[i] = btn;
            row.addView(btn);
        }

        Object[][] keys = {
            { getString(R.string.key_escape), 27 }, { getString(R.string.key_tab), 9 }, { getString(R.string.key_up), 38 }, { getString(R.string.key_down), 40 }, { getString(R.string.key_left), 37 }, { getString(R.string.key_right), 39 },
            { getString(R.string.key_home), 36 }, { getString(R.string.key_end), 35 }, { getString(R.string.key_page_up_short), 33 }, { getString(R.string.key_page_down_short), 34 }, { getString(R.string.key_insert_short), 45 }, { getString(R.string.key_delete_short), 46 },
            { getString(R.string.key_print_screen_short), 44 }, { getString(R.string.key_f1), 112 }, { getString(R.string.key_f2), 113 }, { getString(R.string.key_f3), 114 }, { getString(R.string.key_f4), 115 },
            { getString(R.string.key_f5), 116 }, { getString(R.string.key_f6), 117 }, { getString(R.string.key_f7), 118 }, { getString(R.string.key_f8), 119 },
            { getString(R.string.key_f9), 120 }, { getString(R.string.key_f10), 121 }, { getString(R.string.key_f11), 122 }, { getString(R.string.key_f12), 123 },
        };
        for (Object[] entry : keys) {
            final int vk = (Integer) entry[1];
            row.addView(miniKeyButton((String) entry[0], () -> pressWithStickyMods(vk, 0)));
        }

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row, -2, -1);
        wrapper.addView(scroll, -1, -1);
        return wrapper;
    }

    private TextView miniKeyButton(String text, Runnable onClick) {
        TextView btn = label(text, 12, INK);
        btn.setTextDirection(View.TEXT_DIRECTION_LTR);
        btn.setGravity(Gravity.CENTER);
        btn.setMinWidth(d(42));
        btn.setMinHeight(d(38));
        btn.setPadding(d(8), d(2), d(8), d(2));
        button(btn, RAISED, 10, LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, d(38));
        lp.setMargins(d(2), 0, d(2), 0);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    private void toggleSpecialKeysBar() {
        keysBarVisible = !keysBarVisible;
        if (specialKeysBar != null) specialKeysBar.setVisibility(keysBarVisible ? View.VISIBLE : View.GONE);
        styleToggleButton(keysButton, keysBarVisible, getString(R.string.keys));
        if (micButton != null) styleToggleButton(micButton, micOn, micOn ? getString(R.string.phone_mic_on) : getString(R.string.phone_mic));
    }

    private void toggleStickyMod(int bit) {
        if ((lockedMods & bit) != 0) {
            lockedMods &= ~bit;
            stickyMods &= ~bit;
        } else {
            stickyMods ^= bit;
        }
        refreshModButtons();
    }

    private void toggleLockedMod(int bit) {
        if ((lockedMods & bit) != 0) {
            lockedMods &= ~bit;
            stickyMods &= ~bit;
        } else {
            lockedMods |= bit;
            stickyMods |= bit;
        }
        refreshModButtons();
    }

    private void refreshModButtons() {
        String[] modLabels = { "Shift", "Ctrl", "Alt", "Win" };
        for (int i = 0; i < 4; i++) {
            int bit = 1 << i;
            boolean active = (stickyMods & bit) != 0;
            boolean isLocked = (lockedMods & bit) != 0;
            if (modButtons[i] != null) {
                styleToggleButton(modButtons[i], active, isLocked ? modLabels[i] + "🔒" : modLabels[i]);
            }
        }
    }

    private void pressWithStickyMods(int vk, int extraMods) {
        int combined = extraMods | stickyMods;
        press(vk, combined);
        if (stickyMods != lockedMods) {
            stickyMods = lockedMods;
            refreshModButtons();
        }
    }

    private void updateToggleButtons() {
        styleToggleButton(clipButton, clipboardSyncEnabled && deviceTrusted, clipboardSyncEnabled && deviceTrusted ? getString(R.string.clipboard_on) : getString(R.string.clipboard));
        styleToggleButton(audioButton, audioEnabled, audioEnabled ? getString(R.string.sound_on) : getString(R.string.sound));
        styleToggleButton(keysButton, keysBarVisible, getString(R.string.keys));
    }

    private String modeLabel() { return getString(R.string.control_mode, getString(pointerMode.label)); }

    private void choosePointerMode() {
        surface.cancelGesture();
        PointerMode[] modes = PointerMode.values();
        String[] choices = { getString(modes[0].label), getString(modes[1].label), getString(modes[2].label) };
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose_pointer_mode))
            .setSingleChoiceItems(choices, pointerMode.ordinal(), (dialog, index) -> {
                dialog.dismiss();
                pointerMode = modes[index];
                getPreferences(MODE_PRIVATE).edit().putInt("pointer-mode", index).apply();
                mouseMode.setText(modeLabel());
                fullscreenMode.setText(modeLabel());
            }).show();
    }

    private void displayOptions() {
        String title = surface != null && surface.zoom > 1f
            ? getString(R.string.session_options_zoom, Math.round(surface.zoom * 100)) : getString(R.string.session_options);
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add(getString(R.string.zoom_in)); actions.add(() -> surface.zoomBy(1.35f));
        labels.add(getString(R.string.zoom_out)); actions.add(() -> surface.zoomBy(1 / 1.35f));
        labels.add(getString(R.string.fit_screen)); actions.add(() -> surface.fit());
        labels.add(getString(R.string.fullscreen)); actions.add(() -> fullscreen(true));
        labels.add(viewOnly ? getString(R.string.enable_control) : getString(R.string.view_only_disable_input));
        actions.add(this::toggleViewOnly);
        labels.add(getString(R.string.stats_card_title));
        actions.add(this::showStatsOptions);
        labels.add(privacyActive ? getString(R.string.disable_privacy) : getString(R.string.enable_privacy));
        actions.add(this::togglePrivacyMode);
        labels.add(lockOnEnd ? getString(R.string.disable_lock_on_exit) : getString(R.string.lock_on_exit));
        actions.add(this::toggleLockOnEnd);
        labels.add(getString(R.string.lock_computer_now)); actions.add(this::sendLockNow);
        if (deviceTrusted && remote != null) {
            labels.add(getString(R.string.task_manager));
            actions.add(() -> startActivity(TaskManagerActivity.intent(this, remote.base)));
            labels.add(getString(R.string.laptop_windows_menu)); actions.add(this::showOpenWindows);
            labels.add(getString(R.string.laptop_terminal_title)); actions.add(this::showTerminal);
            labels.add(laptopThemeMenuLabel());
            actions.add(this::toggleLaptopTheme);
        }
        labels.add(getString(R.string.send_text_to_computer)); actions.add(this::showChatDialog);
        labels.add(getString(R.string.session_history)); actions.add(this::showSessionHistory);
        labels.add(getString(R.string.restart_computer)); actions.add(this::confirmRemoteRestart);
        labels.add(getString(R.string.shut_down_computer)); actions.add(this::confirmRemoteShutdown);
        labels.add(getString(R.string.reconnect)); actions.add(this::reconnectNow);
        new AlertDialog.Builder(this).setTitle(title)
            .setItems(labels.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
            .show();
    }

    private String laptopThemeMenuLabel() {
        if (TasksApi.MODE_DARK.equals(laptopThemeMode)) {
            return getString(R.string.laptop_theme_menu_state, getString(R.string.laptop_theme_dark));
        }
        if (TasksApi.MODE_LIGHT.equals(laptopThemeMode)) {
            return getString(R.string.laptop_theme_menu_state, getString(R.string.laptop_theme_light));
        }
        return getString(R.string.laptop_theme_tile_label);
    }

    private void fetchLaptopTheme() {
        if (!deviceTrusted || remote == null || togglingLaptopTheme || AppLock.locked(this)) return;
        Remote target = remote;
        int revision = ++laptopThemeRevision;
        if (laptopThemeMode.isEmpty()) laptopThemeMode = AppSettings.laptopTheme(target.base);
        network.execute(() -> {
            try {
                TasksApi.ThemeState state = new TasksApi(target).getTheme();
                ui.post(() -> {
                    if (!currentThemeRequest(target, revision) || !state.isKnown()) return;
                    applyLaptopTheme(target, state);
                });
            } catch (Exception ignored) {
                // Keep the cached label if the laptop cannot report its theme.
            }
        });
    }

    /** Shells and open windows need a trusted phone, like the Task Manager they are built on. */
    private LaptopTools laptopTools() {
        if (!deviceTrusted || remote == null || AppLock.locked(this)) {
            toast(getString(R.string.laptop_tools_trusted_only));
            return null;
        }
        return new LaptopTools(this, remote, network, ui, this::press);
    }

    private void showOpenWindows() {
        LaptopTools tools = laptopTools();
        if (tools != null) tools.showWindows();
    }

    private void showTerminal() {
        LaptopTools tools = laptopTools();
        if (tools != null) tools.showTerminal();
    }

    /**
     * Three-finger tap: the text copied on the phone is pasted where the laptop's cursor is,
     * through the laptop clipboard (Ctrl+V), so terminals receive it as a paste, not keystrokes.
     */
    private void pasteFromPhone() {
        if (session.isEmpty() || stopped || locked || viewOnly || rdp != null) return;
        String text = phoneClipboardText();
        if (text.isEmpty()) {
            toast(getString(R.string.paste_nothing_copied));
            return;
        }
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_CLIPBOARD_TEXT_BYTES) {
            toast(getString(R.string.clipboard_text_too_large));
            return;
        }
        final String pasteSession = session;
        clipboardWork.execute(() -> {
            try {
                if (!deviceTrusted) throw new IllegalStateException("untrusted");
                postClipboard(pasteSession, Remote.object("kind", "text", "text", text));
                ui.post(() -> {
                    if (!pasteSession.equals(session)) return;
                    press(KEY_V, MOD_CTRL);
                    toast(getString(R.string.pasted_on_laptop));
                });
            } catch (Exception clipboardOff) {
                // No laptop clipboard for this phone or session: type the text instead (one line only,
                // so a terminal does not run several commands at once).
                ui.post(() -> {
                    if (!pasteSession.equals(session)) return;
                    if (text.indexOf('\n') >= 0) toast(getString(R.string.paste_needs_clipboard));
                    else queue(Remote.object("op", "text", "text", text));
                });
            }
        });
    }

    private String phoneClipboardText() {
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) return "";
        try {
            ClipData clip = clipboardManager.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return "";
            CharSequence text = clip.getItemAt(0).coerceToText(this);
            return text == null ? "" : text.toString();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private void toggleLaptopTheme() {
        if (!deviceTrusted || remote == null || AppLock.locked(this)) return;
        if (togglingLaptopTheme) return;
        togglingLaptopTheme = true;
        Remote target = remote;
        int revision = ++laptopThemeRevision;
        network.execute(() -> {
            try {
                TasksApi.ThemeState state = new TasksApi(target).toggleTheme();
                ui.post(() -> {
                    togglingLaptopTheme = false;
                    if (!currentThemeRequest(target, revision)) return;
                    applyLaptopTheme(target, state);
                    toast(getString(state.isDark()
                        ? R.string.laptop_theme_switched_dark : R.string.laptop_theme_switched_light));
                });
            } catch (Exception error) {
                ui.post(() -> {
                    togglingLaptopTheme = false;
                    if (currentThemeRequest(target, revision)) toast(Remote.explain(this, error));
                });
            }
        });
    }

    private boolean currentThemeRequest(Remote target, int revision) {
        return !isFinishing() && !isDestroyed() && remote != null && target.base.equals(remote.base)
            && revision == laptopThemeRevision;
    }

    private void applyLaptopTheme(Remote target, TasksApi.ThemeState state) {
        laptopThemeMode = state.apps;
        AppSettings.laptopTheme(target.base, state.apps);
        LaptopThemeTile.requestRefresh(this);
    }

    private void showStatsOptions() {
        StatsCardOptions.show(this, false, this::updateStatsBadge);
    }

    private void fullscreen(boolean enabled) {
        fullscreen = enabled;
        if (enabled) hideKeyboard();
        desktopHeader.setVisibility(enabled ? View.GONE : View.VISIBLE);
        ((View) mouseMode.getParent()).setVisibility(enabled ? View.GONE : View.VISIBLE);
        if (specialKeysBar != null) specialKeysBar.setVisibility(!enabled && keysBarVisible ? View.VISIBLE : View.GONE);
        exitFullscreen.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (statsCard != null) {
            statsCard.topClearance(enabled ? Math.max(d(54), exitFullscreen.getBottom()) : 0);
        }
        applyFullscreen();
    }

    private void applyFullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(fullscreen
            ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            if (fullscreen) applyFullscreen();
            // Android 10+ restricts clipboard reads to focused windows: sync on focus gain.
            syncPhoneClipboardToLaptop(false);
        }
    }

    @Override public void onBackPressed() {
        if (fullscreen) fullscreen(false);
        else { userDisconnected = true; super.onBackPressed(); }
    }

    private void toggleViewOnly() {
        if (!viewOnly) {
            surface.cancelGesture();
            hideKeyboard();
        }
        viewOnly = !viewOnly;
        surface.invalidate();
        surface.syncStatsCursor();
        if (rdp == null && !session.isEmpty()) {
            sendControl(Remote.object("session", session, "op", "viewOnly", "enabled", viewOnly), null);
        }
        toast(viewOnly ? getString(R.string.view_only_enabled) : getString(R.string.full_control_enabled));
    }

    private void togglePrivacyMode() {
        if (rdp != null) { toast(getString(R.string.privacy_live_stream_only)); return; }
        if (!deviceTrusted) { toast(getString(R.string.privacy_trusted_only)); return; }
        if (viewOnly) { toast(getString(R.string.turn_off_view_only_first)); return; }
        if (session.isEmpty()) return;
        boolean next = !privacyActive;
        sendControl(Remote.object("session", session, "op", "privacy", "enabled", next), ok -> {
            if (ok) {
                privacyActive = next;
                toast(privacyActive ? getString(R.string.computer_screen_hidden) : getString(R.string.computer_screen_visible));
            }
        });
    }

    private void toggleLockOnEnd() {
        if (rdp != null) { toast(getString(R.string.live_stream_only)); return; }
        if (!deviceTrusted) { toast(getString(R.string.lock_trusted_only)); return; }
        if (viewOnly || session.isEmpty()) return;
        boolean next = !lockOnEnd;
        sendControl(Remote.object("session", session, "op", "lockOnEnd", "enabled", next), ok -> {
            if (ok) {
                lockOnEnd = next;
                toast(lockOnEnd ? getString(R.string.lock_on_exit_enabled) : getString(R.string.lock_on_exit_disabled));
            }
        });
    }

    private void sendLockNow() {
        if (viewOnly || session.isEmpty()) return;
        if (rdp != null) {
            press(76, 8); // Win+L
            return;
        }
        if (!deviceTrusted) { toast(getString(R.string.lock_trusted_only)); return; }
        sendControl(Remote.object("session", session, "op", "lockNow"), ok -> {
            if (ok) toast(getString(R.string.computer_screen_locked));
        });
    }

    private void showChatDialog() {
        if (rdp != null || session.isEmpty()) { toast(getString(R.string.messages_live_stream_only)); return; }
        EditText input = new EditText(this);
        input.setHint(getString(R.string.computer_message_hint));
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setPadding(d(14), d(10), d(14), d(10));
        new AlertDialog.Builder(this).setTitle(getString(R.string.message_to_computer)).setView(input)
            .setNegativeButton(getString(R.string.cancel), null)
            .setPositiveButton(getString(R.string.send), (d, w) -> {
                String msg = input.getText().toString().trim();
                if (!msg.isEmpty()) {
                    sendControl(Remote.object("session", session, "op", "chat", "text", msg), ok -> {
                        if (ok) toast(getString(R.string.message_sent));
                    });
                }
            }).show();
    }

    private void showSessionHistory() {
        network.execute(() -> {
            try {
                JSONObject data = new JSONObject(remote.desktop("GET", "sessions", key, null));
                JSONArray history = data.optJSONArray("history");
                List<String> rows = new ArrayList<>();
                SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
                if (history != null) {
                    for (int i = 0; i < Math.min(20, history.length()); i++) {
                        JSONObject item = history.optJSONObject(i);
                        if (item == null) continue;
                        long secs = item.optLong("durationMs") / 1000;
                        String dur = secs >= 60 ? getString(R.string.duration_minutes_seconds, secs / 60, secs % 60) : getString(R.string.duration_seconds, secs);
                        String when = fmt.format(new Date(item.optLong("startedAt")));
                        rows.add(getString(R.string.session_history_item, item.optString("deviceName", getString(R.string.device)), when, dur));
                    }
                }
                if (rows.isEmpty()) rows.add(getString(R.string.no_session_history));
                ui.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        new AlertDialog.Builder(this).setTitle(getString(R.string.control_session_history))
                            .setItems(rows.toArray(new String[0]), null)
                            .setPositiveButton(getString(R.string.dismiss), null).show();
                    }
                });
            } catch (Exception err) {
                ui.post(() -> toast(Remote.explain(this, err)));
            }
        });
    }

    private boolean powerAllowed() {
        if (rdp != null || session.isEmpty()) toast(getString(R.string.restart_live_stream_only));
        else if (!deviceTrusted) toast(getString(R.string.restart_trusted_only));
        else if (viewOnly) toast(getString(R.string.turn_off_view_only_first));
        else return true;
        return false;
    }

    /** Nothing can turn the laptop on again from here, so the question says so and no reconnection starts. */
    private void confirmRemoteShutdown() {
        if (!powerAllowed()) return;
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.shut_down_computer))
            .setMessage(getString(R.string.shut_down_confirmation))
            .setNegativeButton(getString(R.string.cancel), null)
            .setPositiveButton(getString(R.string.shut_down_now), (d, w) ->
                sendControl(Remote.object("session", session, "op", "shutdown", "confirm", true), ok -> {
                    if (!ok) return;
                    userDisconnected = true;
                    endStream();
                    status.setText(getString(R.string.shutting_down));
                })).show();
    }

    private void confirmRemoteRestart() {
        if (!powerAllowed()) return;
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirm_restart_computer))
            .setMessage(getString(R.string.restart_computer_confirmation))
            .setNegativeButton(getString(R.string.cancel), null)
            .setPositiveButton(getString(R.string.restart_now), (d, w) -> {
                String activeSession = session;
                sendControl(Remote.object("session", activeSession, "op", "restart", "confirm", true), ok -> {
                    if (ok) {
                        userDisconnected = false;
                        endStream();
                        reconnectPolicy.enterRebootMode(SystemClock.elapsedRealtime());
                        pendingReconnectAction = ReconnectPolicy.Action.RELOAD_SCREENS;
                        showManualReconnectStatus(getString(R.string.restarting_wait_for_reconnect));
                        ui.removeCallbacks(reconnectWork);
                        ui.postDelayed(reconnectWork, 8000);
                    }
                });
            }).show();
    }

    // ==================== P1.1 Bidirectional Clipboard Sync ====================

    private void clipboardMenu() {
        if (!deviceTrusted) {
            new AlertDialog.Builder(this).setTitle(getString(R.string.clipboard_sync))
                .setMessage(getString(R.string.clipboard_sync_trusted_only))
                .setPositiveButton(getString(R.string.acknowledge), null).show();
            return;
        }
        String[] choices = {
            clipboardSyncEnabled ? getString(R.string.disable_auto_sync) : getString(R.string.enable_auto_sync),
            getString(R.string.sync_now),
            getString(R.string.send_phone_clipboard_now),
            getString(R.string.get_computer_clipboard_now),
        };
        new AlertDialog.Builder(this).setTitle(getString(R.string.shared_clipboard)).setItems(choices, (d, idx) -> {
            if (idx == 0) {
                clipboardToggledExplicitly = true;
                clipboardSyncEnabled = !clipboardSyncEnabled;
                updateToggleButtons();
                if (rdp != null) rdp.setClipboardActive(clipboardSyncEnabled);
                else if (!session.isEmpty()) {
                    sendControl(Remote.object("session", session, "op", "clipboard", "enabled", clipboardSyncEnabled), null);
                }
                toast(clipboardSyncEnabled ? getString(R.string.clipboard_sync_enabled) : getString(R.string.clipboard_sync_disabled));
            } else if (idx == 1) {
                syncPhoneClipboardToLaptop(true);
                if (rdp == null) fetchRemoteClipboard(0, true);
            } else if (idx == 2) {
                syncPhoneClipboardToLaptop(true);
            } else if (idx == 3) {
                if (rdp != null) toast(getString(R.string.windows_clipboard_automatic));
                else fetchRemoteClipboard(0, true);
            }
        }).show();
    }

    private void syncPhoneClipboardToLaptop(boolean force) {
        if (session.isEmpty() || stopped || locked || viewOnly || !deviceTrusted || !clipboardSyncEnabled) return;
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) return;
        ClipData clip;
        try { clip = clipboardManager.getPrimaryClip(); }
        catch (Exception ignored) { return; }
        if (clip == null || clip.getItemCount() == 0) return;

        ClipData.Item item = clip.getItemAt(0);
        final String clipboardSession = session;
        final RdpSession activeRdp = rdp;
        CharSequence textSeq = item.getText();
        Uri imageUri = textSeq == null || textSeq.length() == 0 ? clipboardImageUri(item) : null;
        if (imageUri == null && (textSeq == null || textSeq.length() == 0)) textSeq = coerceClipboardText(item);
        if (textSeq != null && textSeq.length() > 0) {
            final String text = textSeq.toString();
            final byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
            if (utf8.length > MAX_CLIPBOARD_TEXT_BYTES) {
                if (force) toast(getString(R.string.clipboard_text_too_large));
                return;
            }
            final String hash = sha256Hex("text:", utf8);
            clipboardWork.execute(() -> {
                try {
                    boolean sent = clipboardDelivery.sendIfChanged(clipboardSession, hash, force, () -> {
                        if (!canSendClipboard(clipboardSession, activeRdp)) return false;
                        if (activeRdp != null) return activeRdp.sendClipboardText(text);
                        postClipboard(clipboardSession, Remote.object("kind", "text", "text", text));
                        return true;
                    });
                    if (force && sent) ui.post(() -> toast(getString(R.string.text_sent_to_computer_clipboard)));
                } catch (Exception err) {
                    if (force) ui.post(() -> toast(Remote.explain(this, err)));
                }
            });
            return;
        }

        if (imageUri != null) {
            clipboardWork.execute(() -> {
                try {
                    byte[] png = readImageUriAsPng(imageUri);
                    if (png == null || png.length == 0 || png.length > MAX_CLIPBOARD_IMAGE_BYTES) {
                        if (force) ui.post(() -> toast(getString(R.string.clipboard_image_invalid_or_large)));
                        return;
                    }
                    String hash = sha256Hex("img:", png);
                    boolean sent = clipboardDelivery.sendIfChanged(clipboardSession, hash, force, () -> {
                        if (!canSendClipboard(clipboardSession, activeRdp)) return false;
                        if (activeRdp != null) return activeRdp.sendClipboardImage(png);
                        String b64 = Base64.encodeToString(png, Base64.NO_WRAP);
                        postClipboard(clipboardSession, Remote.object("kind", "image", "mime", "image/png", "imageBase64", b64));
                        return true;
                    });
                    if (force && sent) ui.post(() -> toast(getString(R.string.image_sent_to_computer_clipboard)));
                } catch (Exception err) {
                    if (force) ui.post(() -> toast(Remote.explain(this, err)));
                }
            });
        }
    }

    private boolean canSendClipboard(String clipboardSession, RdpSession activeRdp) {
        return clipboardSession.equals(session) && activeRdp == rdp && !stopped && !locked &&
                !viewOnly && deviceTrusted && clipboardSyncEnabled;
    }

    private void postClipboard(String clipboardSession, JSONObject payload) throws Exception {
        String reply = remote.desktop("POST", "clipboard", key, payload);
        long seq = new JSONObject(reply).optLong("seq", 0);
        if (seq > 0 && clipboardSession.equals(session)) lastRemoteClipSeq = seq;
    }

    private Uri clipboardImageUri(ClipData.Item item) {
        Uri uri = item.getUri();
        if (uri == null) return null;
        try {
            String mime = getContentResolver().getType(uri);
            return mime != null && mime.startsWith("image/") ? uri : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private CharSequence coerceClipboardText(ClipData.Item item) {
        try { return item.coerceToText(this); }
        catch (RuntimeException ignored) { return null; }
    }

    private byte[] readImageUriAsPng(Uri uri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (bmp == null) return null;
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                return out.toByteArray();
            } finally {
                bmp.recycle();
            }
        }
    }

    private void fetchRemoteClipboard(long notifySeq, boolean force) {
        if (session.isEmpty() || stopped || !deviceTrusted || !clipboardSyncEnabled) return;
        if (!force && notifySeq > 0 && notifySeq == lastRemoteClipSeq) return;
        final String clipboardSession = session;
        clipboardWork.execute(() -> {
            try {
                if (!clipboardSession.equals(session) || !clipboardSyncEnabled) return;
                if (!force && notifySeq > 0 && notifySeq == lastRemoteClipSeq) return;
                long since = force ? 0 : lastRemoteClipSeq;
                String suffix = since > 0 ? "clipboard?since=" + since : "clipboard";
                JSONObject data = new JSONObject(remote.desktop("GET", suffix, key, null));
                if (!clipboardSession.equals(session) || !clipboardSyncEnabled) return;
                long seq = data.optLong("seq", 0);
                if (seq > 0) lastRemoteClipSeq = seq;
                if (data.optBoolean("unchanged", false)) return;
                String kind = data.optString("kind", "empty");
                if ("text".equals(kind)) {
                    String text = data.optString("text", "");
                    if (!text.isEmpty()) applyRemoteClipboardText(text);
                } else if ("image".equals(kind)) {
                    String b64 = data.optString("imageBase64", "");
                    if (!b64.isEmpty()) {
                        byte[] png = Base64.decode(b64, Base64.DEFAULT);
                        if (png.length > 0 && png.length <= MAX_CLIPBOARD_IMAGE_BYTES) {
                            applyRemoteClipboardImage(png);
                        }
                    }
                }
            } catch (Exception err) {
                if (force) ui.post(() -> toast(Remote.explain(this, err)));
            }
        });
    }

    private void applyRemoteClipboardText(String text) {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        if (utf8.length > MAX_CLIPBOARD_TEXT_BYTES) return;
        String hash = sha256Hex("text:", utf8);
        String clipboardSession = session;
        if (!clipboardDelivery.received(clipboardSession, hash)) return;
        ui.post(() -> {
            if (isDestroyed() || clipboardManager == null || !clipboardSession.equals(session) || !clipboardSyncEnabled) return;
            suppressNextLocalClip = true;
            clipboardManager.setPrimaryClip(ClipData.newPlainText("Private Remote Control", text));
            toast(getString(R.string.computer_clipboard_text_synced));
        });
    }

    private void applyRemoteClipboardImage(byte[] png) {
        if (png == null || png.length == 0 || png.length > MAX_CLIPBOARD_IMAGE_BYTES) return;
        String hash = sha256Hex("img:", png);
        String clipboardSession = session;
        if (!clipboardDelivery.received(clipboardSession, hash)) return;
        ui.post(() -> {
            if (isDestroyed() || clipboardManager == null || !clipboardSession.equals(session) || !clipboardSyncEnabled) return;
            suppressNextLocalClip = true;
            Uri uri = SharedPreview.createClipboardImage(this, png);
            clipboardManager.setPrimaryClip(ClipData.newUri(getContentResolver(), getString(R.string.image_from_computer), uri));
            toast(getString(R.string.computer_clipboard_image_synced));
        });
    }

    private static String sha256Hex(String prefix, byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(prefix.getBytes(StandardCharsets.UTF_8));
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(data.length);
        }
    }

    // ==================== P1.2 In-Session Bidirectional File Transfer ====================

    private void fileTransferMenu() {
        String[] options = {
            viewOnly ? getString(R.string.send_file_view_only) : getString(R.string.send_phone_file_to_computer),
            getString(R.string.get_file_from_computer),
            getString(R.string.show_transfer_progress),
        };
        new AlertDialog.Builder(this).setTitle(getString(R.string.session_file_transfer)).setItems(options, (d, idx) -> {
            if (idx == 0) {
                if (viewOnly) { toast(getString(R.string.session_view_only)); return; }
                pickUploadRootAndFile();
            } else if (idx == 1) {
                pickDownloadRoot();
            } else {
                showActiveTransfersDialog();
            }
        }).show();
    }

    private void pickUploadRootAndFile() {
        List<JSONObject> writable = new ArrayList<>();
        for (int i = 0; i < serverRoots.length(); i++) {
            JSONObject r = serverRoots.optJSONObject(i);
            if (r != null && r.optBoolean("writable", false)) writable.add(r);
        }
        if (writable.isEmpty()) { toast(getString(R.string.no_writable_folders)); return; }
        String[] labels = new String[writable.size()];
        for (int i = 0; i < writable.size(); i++) labels[i] = writable.get(i).optString("label", writable.get(i).optString("id"));
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose_save_folder_computer)).setItems(labels, (d, idx) -> {
            pendingUploadRoot = writable.get(idx).optString("id");
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(pick, REQ_SEND_FILE);
        }).show();
    }

    private void pickDownloadRoot() {
        if (serverRoots.length() == 0) { toast(getString(R.string.folders_loading_retry)); return; }
        String[] labels = new String[serverRoots.length()];
        for (int i = 0; i < serverRoots.length(); i++) {
            JSONObject r = serverRoots.optJSONObject(i);
            labels[i] = r.optString("label", r.optString("id"));
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose_computer_drive_or_folder)).setItems(labels, (d, idx) -> {
            JSONObject r = serverRoots.optJSONObject(idx);
            if (r != null) browseRemoteFolder(r.optString("id"), "", r.optString("label"));
        }).show();
    }

    private record RemoteChoice(String label, Runnable pick) {}

    private void browseRemoteFolder(String rootId, String relPath, String title) {
        network.execute(() -> {
            try {
                List<RemoteChoice> choices = remoteChoices(rootId, relPath, title);
                ui.post(() -> showRemoteChoices(relPath.isEmpty() ? title : getString(R.string.folder_path, title, relPath), choices));
            } catch (Exception err) {
                ui.post(() -> toast(Remote.explain(this, err)));
            }
        });
    }

    private List<RemoteChoice> remoteChoices(String rootId, String relPath, String title) throws Exception {
        List<RemoteChoice> choices = new ArrayList<>();
        if (!relPath.isEmpty()) {
            int slash = relPath.lastIndexOf('/');
            choices.add(new RemoteChoice(getString(R.string.up_to_previous_folder),
                () -> browseRemoteFolder(rootId, slash > 0 ? relPath.substring(0, slash) : "", title)));
            if (PhoneStorage.savesDirectly()) {
                JSONObject whole = Remote.object("root", rootId, "path", relPath, "name", relPath.substring(slash + 1), "kind", "folder");
                choices.add(new RemoteChoice("⬇ " + getString(R.string.download_folder_to_phone), () -> download(whole)));
            }
        }
        for (int cursor = 0; cursor >= 0; ) {
            JSONObject page = remote.listPage(rootId, relPath, "", "", "name", "asc", cursor, 500);
            JSONArray items = page.getJSONArray("items");
            for (int index = 0; index < items.length(); index++) {
                JSONObject item = items.getJSONObject(index);
                boolean folder = "folder".equals(item.optString("kind"));
                choices.add(new RemoteChoice((folder ? "📁 " : "📄 ") + item.optString("name"),
                    folder ? () -> browseRemoteFolder(rootId, item.optString("path"), title) : () -> download(item)));
            }
            cursor = page.isNull("nextCursor") ? -1 : page.getInt("nextCursor");
        }
        return choices;
    }

    private void showRemoteChoices(String title, List<RemoteChoice> choices) {
        if (isFinishing() || isDestroyed()) return;
        if (choices.isEmpty()) { toast(getString(R.string.folder_empty)); return; }
        String[] labels = new String[choices.size()];
        for (int index = 0; index < labels.length; index++) labels[index] = choices.get(index).label;
        new AlertDialog.Builder(this).setTitle(title).setItems(labels, (d, index) -> choices.get(index).pick.run())
            .setNegativeButton(getString(R.string.dismiss), null).show();
    }

    private void download(JSONObject item) {
        if (PhoneStorage.savesDirectly()) {
            Transfers.queue(this, Transfers.downloadJob(remote.base, item));
            toast(getString(R.string.saving_to_phone_downloads));
            return;
        }
        pendingDownloadItem = item;
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(PhoneStorage.mime(item.optString("name"))).putExtra(Intent.EXTRA_TITLE, item.optString("name")), REQ_RECV_FILE);
    }

    private void showActiveTransfersDialog() {
        JSONArray jobs = Transfers.read(this);
        if (jobs.length() == 0) { toast(getString(R.string.no_current_transfers)); return; }
        List<String> rows = new ArrayList<>();
        List<JSONObject> list = new ArrayList<>();
        for (int i = jobs.length() - 1; i >= Math.max(0, jobs.length() - 15); i--) {
            JSONObject job = jobs.optJSONObject(i);
            if (job == null) continue;
            long size = Math.max(1, job.optLong("size"));
            int pct = (int) Math.min(100, (job.optLong("offset") * 100) / size);
            String dir = Transfers.fromLaptop(job) ? "⬇" : "⬆";
            String state = job.optString("state");
            String label = switch (state) {
                case "running" -> getString(R.string.transfer_running);
                case "queued" -> getString(R.string.queued);
                case "waiting" -> getString(R.string.waiting_for_connection);
                case "paused" -> getString(R.string.paused);
                case "failed" -> getString(R.string.transfer_failed);
                case "done" -> getString(R.string.done);
                default -> state;
            };
            rows.add(getString(R.string.transfer_row, dir, job.optString("name"), pct, label));
            list.add(job);
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.file_transfer)).setItems(rows.toArray(new String[0]), (d, idx) -> {
            JSONObject job = list.get(idx);
            String state = job.optString("state");
            if (Transfers.isActive() && ("running".equals(state) || "queued".equals(state) || "waiting".equals(state))) {
                Transfers.pause(this, job.optString("id"));
                toast(getString(R.string.transfer_paused));
            } else if ("done".equals(state)) {
                if ("down".equals(job.optString("direction"))) PhoneStorage.open(this, Uri.parse(job.optString("uri")), job.optString("name"));
            } else {
                Transfers.queue(this, job);
                toast(getString(R.string.resuming_transfer));
            }
        }).setPositiveButton(getString(R.string.dismiss), null).show();
    }

    private void updateTransferNotice() {
        JSONArray jobs = Transfers.read(this);
        for (int i = jobs.length() - 1; i >= 0; i--) {
            JSONObject job = jobs.optJSONObject(i);
            if (job != null && "running".equals(job.optString("state"))) {
                long size = Math.max(1, job.optLong("size"));
                int pct = (int) Math.min(100, (job.optLong("offset") * 100) / size);
                if (status != null && !session.isEmpty()) {
                    status.setText(getString(Transfers.fromLaptop(job) ? R.string.downloading_progress : R.string.uploading_progress,
                        job.optString("name"), pct));
                }
                return;
            }
        }
    }

    // ==================== P1.5 Remote Audio (Low-Latency PCM) ====================

    private void toggleAudio() {
        audioEnabled = !audioEnabled;
        updateToggleButtons();
        if (rdp != null) {
            toast(getString(R.string.windows_audio_requires_reopen));
            return;
        }
        if (audioEnabled) {
            if (!session.isEmpty()) startAudioStream(session);
            toast(getString(R.string.computer_audio_enabled));
        } else {
            stopAudioStream();
            toast(getString(R.string.computer_audio_muted));
        }
    }

    private void startAudioStream(String activeSession) {
        stopAudioStream();
        if (!audioEnabled || activeSession.isEmpty() || rdp != null) return;
        final int myGen = ++audioGeneration;
        network.execute(() -> {
            HttpURLConnection conn = null;
            AudioTrack track = null;
            try {
                conn = remote.connection("GET", "/api/desktop/audio?session=" + Uri.encode(activeSession));
                conn.setRequestProperty("X-Desktop-Key", key);
                conn.setReadTimeout(0);
                if (myGen != audioGeneration) return;
                audioConnection = conn;
                Remote.requireOk(conn);
                try (DataInputStream in = new DataInputStream(conn.getInputStream())) {
                    int sampleRate = in.readInt();
                    int channels = in.readUnsignedShort();
                    int bits = in.readUnsignedShort();
                    if (sampleRate < 8000 || sampleRate > 192000 || (channels != 1 && channels != 2) || bits != 16) {
                        throw new AppError(R.string.audio_format_unsupported);
                    }
                    int channelMask = channels == 2 ? AudioFormat.CHANNEL_OUT_STEREO : AudioFormat.CHANNEL_OUT_MONO;
                    int minBuf = AudioTrack.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT);
                    int bufSize = Math.max(minBuf, sampleRate * channels * 2 / 25); // ~40ms buffer
                    track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                            .build())
                        .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelMask)
                            .build())
                        .setBufferSizeInBytes(bufSize)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                        .build();
                    track.play();
                    byte[] pcm = new byte[4096];
                    int read;
                    while (myGen == audioGeneration && audioEnabled && (read = in.read(pcm)) != -1) {
                        if (read > 0) track.write(pcm, 0, read);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) {}
                    try { track.release(); } catch (Exception ignored) {}
                }
                if (conn != null) conn.disconnect();
                if (audioConnection == conn) audioConnection = null;
            }
        });
    }

    private void stopAudioStream() {
        audioGeneration++;
        HttpURLConnection conn = audioConnection;
        audioConnection = null;
        if (conn != null && !network.isShutdown()) network.execute(conn::disconnect);
    }

    // ==================== P1.8 Remote Screenshot to Gallery ====================

    private void takeRemoteScreenshot() {
        if (session.isEmpty()) { toast(getString(R.string.connect_to_computer_first)); return; }
        toast(getString(R.string.saving_screenshot));
        final RdpSession activeRdp = rdp;
        final Bitmap rdpSnap = (activeRdp != null && surface != null && surface.frame != null)
            ? surface.frame.copy(Bitmap.Config.ARGB_8888, false) : null;
        final int mon = screenId;
        network.execute(() -> {
            try {
                byte[] png;
                if (rdpSnap != null) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    rdpSnap.compress(Bitmap.CompressFormat.PNG, 100, out);
                    rdpSnap.recycle();
                    png = out.toByteArray();
                } else {
                    png = remote.desktopBytes("GET", "screenshot?monitor=" + mon, key, 24 * 1024 * 1024);
                }
                savePngToGallery(png);
                ui.post(() -> toast(getString(R.string.screenshot_saved)));
            } catch (Exception err) {
                ui.post(() -> toast(Remote.explain(this, err)));
            }
        });
    }

    private void savePngToGallery(byte[] png) throws IOException {
        String name = "PrivateRemoteControl-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".png";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentResolver cr = getContentResolver();
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Private Remote Control");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new AppError(R.string.cannot_save_image_to_gallery);
            try (OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new AppError(R.string.cannot_open_image_file);
                out.write(png);
            }
            cv.clear();
            cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, cv, null, null);
        } else {
            File dir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Private Remote Control");
            if (!dir.exists()) dir.mkdirs();
            try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
                out.write(png);
            }
        }
    }

    // ==================== P1.6 Stats, Ping Keep-Alive & Auto-Reconnect ====================

    private void runStatsAndPing() {
        if (stopped || isDestroyed() || session.isEmpty()) return;
        long now = SystemClock.elapsedRealtime();
        if (!streamLease.isEmpty() && now - lastStreamPacket >= 3900) {
            handleConnectionFailure(new java.net.SocketTimeoutException("stream silent"), null, false, false);
            return;
        }
        if (lastStatsAt > 0 && now - lastStatsAt >= STATS_MIN_WINDOW_MS) {
            double secs = (now - lastStatsAt) / 1000.0;
            lastFps = (int) Math.round(framesInWindow.getAndSet(0) / secs);
            lastKbps = (int) Math.round((bytesInWindow.getAndSet(0) * 8.0 / 1000.0) / secs);
            lastSkippedPerSec = (int) Math.round(skippedInWindow.getAndSet(0) / secs);
            lastStatsAt = now;
        } else if (lastStatsAt == 0) {
            lastStatsAt = now;
        }
        updateStatsBadge();

        final int reqGen = generation;
        final String lease = streamLease, ticket = session;
        if (rdp == null && !pingPending) {
            pingPending = true;
            network.execute(() -> {
                long t0 = SystemClock.elapsedRealtime();
                try {
                    if (lease.isEmpty()) remote.desktop("GET", "ping", key, null);
                    else {
                        HttpURLConnection ping = remote.connection("GET", "/api/desktop/ping?session=" + ticket + "&lease=" + lease, 1200);
                        try { Remote.requireOk(ping); } finally { ping.disconnect(); }
                    }
                    long rtt = SystemClock.elapsedRealtime() - t0;
                    ui.post(() -> {
                        if (reqGen != generation) return;
                        lastRttMs = rtt;
                        updateStatsBadge();
                        adaptQualityIfAuto(rtt);
                    });
                } catch (Exception ignored) {}
                finally { ui.post(() -> { if (reqGen == generation) pingPending = false; }); }
            });
        }
        ui.postDelayed(statsAndPingWork, streamLease.isEmpty() ? 3000 : 750);
    }

    private void updateStatsBadge() {
        if (statsCard == null) return;
        boolean reconnecting = phoneRelay == null && (reconnectInFlight || reconnectPolicy.isActive());
        boolean active = !session.isEmpty() && phoneRelay == null;
        int width = surface != null ? surface.desktopWidth : 0;
        int height = surface != null ? surface.desktopHeight : 0;
        // Normal HTTPS/Tailscale sessions do not expose direct-vs-DERP route info, so omit route instead of guessing.
        StreamStats.Reading reading = new StreamStats.Reading(
            lastFps, lastRttMs, lastKbps, width, height, quality,
            StreamStats.Route.UNKNOWN, skippedTotal.get(), lastSkippedPerSec);
        statsCard.update(active, reconnecting, reading);
    }

    private void adaptQualityIfAuto(long rttMs) {
        if (!autoQuality || rdp != null || session.isEmpty()) return;
        int next = quality;
        if (rttMs > 280 && quality > 0) next = quality - 1;
        else if (rttMs < 75 && quality < 2) next = quality + 1;
        if (next != quality) {
            quality = next;
            updateStatsBadge();
            sendControl(Remote.object("session", session, "op", "quality", "quality", quality, "fps", customFps), null);
        }
    }

    private void showReconnectOverlay(CharSequence message, boolean compact) {
        if (phoneRelay != null || reconnectOverlay == null || reconnectMessage == null) return;
        updateStatsBadge();
        reconnectMessage.setText(message);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) reconnectOverlay.getLayoutParams();
        if (compact) {
            reconnectOverlay.setPadding(d(14), d(8), d(14), d(8));
            reconnectOverlay.setBackground(shape(this, 0xCC0B110B, 18, 0x66FFFFFF));
            if (reconnectButton != null) reconnectButton.setVisibility(View.GONE);
            if (params != null) {
                params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                params.setMargins(d(16), d(12), d(16), d(12));
                reconnectOverlay.setLayoutParams(params);
            }
        } else {
            reconnectOverlay.setPadding(d(16), d(12), d(16), d(12));
            reconnectOverlay.setBackground(shape(this, 0xFF0B110B, 10, 0x66FFFFFF));
            if (reconnectButton != null) reconnectButton.setVisibility(View.VISIBLE);
            if (params != null) {
                params.gravity = Gravity.CENTER;
                params.setMargins(d(20), d(20), d(20), d(20));
                reconnectOverlay.setLayoutParams(params);
            }
        }
        reconnectOverlay.setVisibility(View.VISIBLE);
    }

    private void showCompactReconnecting(CharSequence message) {
        if (status != null) status.setText(message);
        showReconnectOverlay(message, true);
    }

    private void showManualReconnectStatus(CharSequence message) {
        if (status != null) status.setText(message);
        showReconnectOverlay(message, false);
    }

    private void hideReconnectStatus(CharSequence message) {
        if (status != null) status.setText(message);
        if (reconnectOverlay != null) reconnectOverlay.setVisibility(View.GONE);
    }

    private void reconnectNow() {
        userDisconnected = false;
        hasConnectedOnce = false;
        reconnectPolicy.reset();
        loadScreens();
    }

    private boolean isAuthFailure(Exception error) {
        if (error instanceof AppError.ServerResponse response && (response.code == 401 || response.code == 403)) {
            return true;
        }
        if (error instanceof javax.net.ssl.SSLException) return true;
        if (error instanceof AppError appError && (appError.resource == R.string.server_identity_mismatch
                || appError.resource == R.string.request_signing_failed
                || appError.resource == R.string.certificate_validation_failed)) {
            return true;
        }
        return Remote.errorMatches(this, error, SERVER_CANCELLED, SERVER_DENIED, SERVER_PAIRING);
    }

    private void showAutoReconnectStatus(ReconnectPolicy.Decision decision) {
        String message = ReconnectPolicy.isConsoleReason(decision.reason, decision.category)
            ? getString(R.string.screen_reconnecting_console)
            : getString(R.string.screen_reconnecting);
        if (hasConnectedOnce) showCompactReconnecting(message);
        else showManualReconnectStatus(message);
    }

    private void handleConnectionFailure(Exception error, SessionEndEvent endEvent, boolean fromResume, boolean fromLoadScreens) {
        if (stopped || isDestroyed() || userDisconnected || (key.isEmpty() && !DeviceAuth.paired(remote.base))) return;
        String problem = error instanceof java.io.EOFException
            ? getString(R.string.session_closed_from_windows)
            : Remote.explain(this, error);
        if (fromLoadScreens && Remote.errorMatches(this, error, SERVER_PAIRING)) {
            reconnectPolicy.reset();
            DesktopKeys.remove(this, remote.base);
            key = "";
            showPair(problem);
            return;
        }

        int httpStatus = error instanceof AppError.ServerResponse sr ? sr.code : 0;
        String reason = endEvent != null ? endEvent.reason
            : (error instanceof AppError.ServerResponse sr ? sr.reason : "");
        String category = endEvent != null ? endEvent.category
            : (error instanceof AppError.ServerResponse sr ? sr.category : "");
        Boolean retryable = endEvent != null ? endEvent.retryable
            : (error instanceof AppError.ServerResponse sr ? sr.retryable : null);
        boolean sessionEndedOnServer = endEvent != null || (fromResume && httpStatus == 410);
        long now = SystemClock.elapsedRealtime();
        boolean canResume = !fromLoadScreens && !resumeSession.isEmpty() && now < resumeUntil;

        ReconnectPolicy.Failure failure = new ReconnectPolicy.Failure(
            userDisconnected, isAuthFailure(error), fromResume, fromLoadScreens,
            canResume, sessionEndedOnServer, httpStatus, reason, category, retryable
        );
        ReconnectPolicy.Decision decision = reconnectPolicy.onFailure(failure, now);

        switch (decision.action) {
            case STOP_TERMINAL -> {
                clearSessionState(!sessionEndedOnServer, true);
                String terminalMessage;
                if (ReconnectPolicy.isRevokedReason(decision.reason, decision.category)) {
                    terminalMessage = error instanceof AppError.ServerResponse ? problem : getString(R.string.session_access_revoked);
                } else if (ReconnectPolicy.isStoppedReason(decision.reason, decision.category)) {
                    terminalMessage = getString(R.string.session_stopped_from_computer);
                } else {
                    terminalMessage = problem;
                }
                showManualReconnectStatus(terminalMessage);
            }
            case STOP_MANUAL -> {
                clearSessionState(false, true);
                String manualMessage = hasConnectedOnce
                    ? getString(R.string.reconnect_failed_manual)
                    : getString(R.string.manual_reconnect_hint, problem);
                showManualReconnectStatus(manualMessage);
            }
            case RESUME_SESSION -> {
                suspendStream();
                pendingReconnectAction = ReconnectPolicy.Action.RESUME_SESSION;
                showAutoReconnectStatus(decision);
                ui.removeCallbacks(reconnectWork);
                ui.postDelayed(reconnectWork, decision.delayMs);
            }
            case OPEN_FRESH_STREAM -> {
                suspendStream();
                resumeSession = resumeToken = "";
                resumeUntil = 0;
                uacPrompt = null;
                pendingReconnectAction = ReconnectPolicy.Action.OPEN_FRESH_STREAM;
                showAutoReconnectStatus(decision);
                ui.removeCallbacks(reconnectWork);
                ui.postDelayed(reconnectWork, decision.delayMs);
            }
            case RELOAD_SCREENS -> {
                pendingReconnectAction = ReconnectPolicy.Action.RELOAD_SCREENS;
                long waitSeconds = Math.max(1L, (decision.delayMs + 500L) / 1000L);
                if (reconnectPolicy.isRebootMode()) {
                    showManualReconnectStatus(getString(R.string.reboot_wait_seconds, waitSeconds));
                } else if (hasConnectedOnce) {
                    showCompactReconnecting(getString(R.string.screen_reconnecting));
                } else {
                    showManualReconnectStatus(getString(R.string.reconnect_wait_seconds, waitSeconds));
                }
                ui.removeCallbacks(reconnectWork);
                ui.postDelayed(reconnectWork, decision.delayMs);
            }
        }
    }

    private void attemptReconnect() {
        if (stopped || isDestroyed() || userDisconnected || (key.isEmpty() && !DeviceAuth.paired(remote.base))) return;
        switch (pendingReconnectAction) {
            case RESUME_SESSION -> {
                if (resumeSession.isEmpty() || SystemClock.elapsedRealtime() >= resumeUntil) {
                    resumeSession = resumeToken = "";
                    resumeUntil = 0;
                    pendingReconnectAction = ReconnectPolicy.Action.OPEN_FRESH_STREAM;
                    if (!reconnectInFlight) beginStream(false);
                } else if (!reconnectInFlight) {
                    beginStream(true);
                }
            }
            case OPEN_FRESH_STREAM -> {
                if (!reconnectInFlight) beginStream(false);
            }
            case RELOAD_SCREENS -> loadScreens();
            default -> {}
        }
    }

    private void rememberResumeToken(String token) {
        if (token != null && token.length() == 43) {
            resumeToken = token;
            resumeUntil = SystemClock.elapsedRealtime() + 60_000;
        }
    }

    // ==================== Stream Lifecycle & Control ====================

    private void hideKeyboard() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(keyboard.getWindowToken(), 0);
        keyboard.clearFocus();
    }

    private void loadScreens() {
        clearSessionState(true, false);
        if (hasConnectedOnce && !reconnectPolicy.isRebootMode()) {
            showCompactReconnecting(getString(R.string.connecting_to_computer));
        } else {
            showManualReconnectStatus(getString(R.string.connecting_to_computer));
        }
        final int request = generation;
        network.execute(() -> {
            try {
                try {
                    JSONObject info = remote.details(AppSettings.timeout(Remote.CONNECT_CHECK_MS));
                    JSONArray roots = info.optJSONArray("roots");
                    boolean trusted = info.optBoolean("deviceTrusted", false);
                    ui.post(() -> {
                        if (request != generation) return;
                        if (roots != null) serverRoots = roots;
                        deviceTrusted = trusted;
                        if (!clipboardToggledExplicitly) clipboardSyncEnabled = deviceTrusted;
                        updateToggleButtons();
                        if (deviceTrusted) fetchLaptopTheme();
                    });
                } catch (AppError | AppError.ServerResponse ignored) {
                } catch (IOException unreachable) {
                    throw unreachable;
                } catch (Exception ignored) {}
                if (request != generation) return;
                try {
                    JSONObject settings = new JSONObject(remote.desktop("GET", "windows-sign-in", key, null));
                    DesktopKeys.put(this, remote.base + "#windows-server", settings.toString());
                    ui.post(() -> { if (request == generation) windows = settings; });
                } catch (Exception ignored) {}
                if (request != generation) return;
                JSONArray result = new JSONArray(remote.desktop("GET", "screens", key, null));
                ui.post(() -> {
                    if (request != generation || stopped || isDestroyed()) return;
                    screens = result;
                    if (screens.length() == 0) { hideReconnectStatus(getString(R.string.no_display_available)); return; }
                    if (screenId != -1) {
                        boolean selected = false;
                        for (int index = 0; index < screens.length(); index++) {
                            if (screenId == screens.optJSONObject(index).optInt("id")) selected = true;
                        }
                        if (!selected) screenId = screens.optJSONObject(0).optInt("id");
                    }
                    begin();
                });
            } catch (Exception error) {
                ui.post(() -> {
                    if (request != generation || stopped || isDestroyed()) return;
                    handleConnectionFailure(error, null, false, true);
                });
            }
        });
    }

    private void begin() {
        clearSessionState(true, false);
        if (screenId >= 0) {
            for (int index = 0; index < screens.length(); index++) {
                JSONObject display = screens.optJSONObject(index);
                if (display.optInt("id") == screenId) {
                    surface.desktopWidth = display.optInt("width");
                    surface.desktopHeight = display.optInt("height");
                    break;
                }
            }
        }
        String opening = getString(phoneRelay != null ? R.string.phone_view_waiting : R.string.opening_windows_screen);
        if (hasConnectedOnce && !reconnectPolicy.isRebootMode()) showCompactReconnecting(opening);
        else showManualReconnectStatus(opening);
        beginStream(false);
    }

    private void beginStream(boolean resume) {
        final boolean phone = phoneRelay != null;
        if (resume || reconnectPolicy.isActive()) reconnectInFlight = true;
        final String resumeId = resumeSession, proof = resumeToken;
        final int id = generation, monitor = screenId, mode = quality;
        final String prompt = uacPrompt;
        final boolean wantClip = clipboardToggledExplicitly ? clipboardSyncEnabled : true;
        final AtomicReference<SessionEndEvent> streamEndEvent = new AtomicReference<>();
        network.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String path = "/api/desktop/stream?monitor=" + monitor + "&quality=" + mode
                    + "&cursor=local&v=2&clipboard=" + (wantClip ? "1" : "0")
                    + (viewOnly ? "&viewOnly=1" : "") + "&resume=1" + (prompt == null ? "" : "&uac=" + Uri.encode(prompt));
                if (phone) {
                    connection = phoneRelay.viewer(phoneDevice, phoneViewOnly);
                } else if (resume) {
                    connection = remote.connection("GET", "/api/desktop/resume?session=" + resumeId, 1400);
                    connection.setRequestProperty("X-Desktop-Resume", proof);
                } else {
                    connection = remote.connection("GET", path);
                    connection.setRequestProperty("X-Desktop-Key", key);
                    connection.setReadTimeout(AppSettings.timeout(48000));
                }
                if (id != generation) return;
                streamConnection = connection;
                if (prompt != null && connection.getResponseCode() == 410) {
                    ui.post(() -> {
                        if (id != generation) return;
                        uacPrompt = null;
                        reconnectPolicy.reset();
                        hideReconnectStatus(getString(R.string.uac_alert_expired));
                    });
                    return;
                }
                if (phone) phoneRelay.requireOk(connection);
                else Remote.requireOk(connection);
                String ticket = connection.getHeaderField("X-Desktop-Session");
                if (ticket == null) throw new AppError(R.string.invalid_screen_session);
                boolean headerTrusted = "1".equals(connection.getHeaderField("X-Desktop-Trusted"));
                boolean headerClip = "1".equals(connection.getHeaderField("X-Desktop-Clipboard"));
                String lease = connection.getHeaderField("X-Desktop-Lease");
                String token = connection.getHeaderField("X-Desktop-Resume");
                String headerViewOnly = connection.getHeaderField("X-Desktop-View-Only");
                if (resume && (!resumeId.equals(ticket) || lease == null || token == null)) throw new AppError(R.string.invalid_screen_session);
                if (lease != null) connection.setReadTimeout(4100);
                lastStreamPacket = SystemClock.elapsedRealtime();
                ui.post(() -> {
                    if (id != generation) return;
                    uacPrompt = null;
                    if (!ticket.equals(session)) lastRemoteClipSeq = 0;
                    session = ticket;
                    if (phone) {
                        status.setText(R.string.phone_view_active);
                        return;
                    }
                    hasConnectedOnce = true;
                    deviceTrusted = headerTrusted;
                    clipboardSyncEnabled = headerClip;
                    if (deviceTrusted) fetchLaptopTheme();
                    if (headerViewOnly != null) viewOnly = "1".equals(headerViewOnly);
                    if (lease != null && token != null) {
                        resumeSession = ticket;
                        streamLease = lease;
                        rememberResumeToken(token);
                    }
                    reconnectPolicy.reset();
                    reconnectInFlight = false;
                    ui.removeCallbacks(reconnectWork);
                    if (reconnectOverlay != null) reconnectOverlay.setVisibility(View.GONE);
                    framesInWindow.set(0);
                    bytesInWindow.set(0);
                    skippedInWindow.set(0);
                    skippedTotal.set(0);
                    lastFps = StreamStats.UNKNOWN;
                    lastKbps = StreamStats.UNKNOWN;
                    lastRttMs = StreamStats.UNKNOWN;
                    lastSkippedPerSec = StreamStats.UNKNOWN;
                    lastStatsAt = SystemClock.elapsedRealtime();
                    updateStatsBadge();
                    updateToggleButtons();
                    status.setText(getString(R.string.screen_connected_live));
                    ui.removeCallbacks(statsAndPingWork);
                    ui.postDelayed(statsAndPingWork, lease == null ? 2000 : 0);
                    if (audioEnabled) startAudioStream(ticket);
                    if (clipboardSyncEnabled && deviceTrusted) syncPhoneClipboardToLaptop(false);
                });
                try (DataInputStream data = new DataInputStream(connection.getInputStream())) {
                    byte[] frame = new byte[256 * 1024];
                    StreamRegion region = null; // set by the laptop before the frames it applies to
                    while (id == generation) {
                        int length = data.readInt();
                        lastStreamPacket = SystemClock.elapsedRealtime();
                        if (!phone && length == -1) {
                            int x = data.readInt(), y = data.readInt(), width = data.readInt(), height = data.readInt();
                            if (width < 1 || height < 1) throw new AppError(R.string.invalid_desktop_size);
                            ui.post(() -> { if (id == generation) surface.seedCursor(x, y, width, height); });
                            continue;
                        }
                        if (length == -2) {
                            int jsonLen = data.readInt();
                            if (jsonLen < 2 || jsonLen > 65536) throw new AppError(R.string.invalid_control_packet);
                            byte[] jsonBuf = new byte[jsonLen];
                            data.readFully(jsonBuf);
                            if (phone) continue;
                            String eventText = new String(jsonBuf, StandardCharsets.UTF_8);
                            StreamRegion placed = frameRegion(eventText);
                            if (placed != null) region = placed;
                            else handleStreamEvent(id, eventText, streamEndEvent);
                            continue;
                        }
                        if (length == 0) {
                            nextFrame.set(null);
                            if (phone) {
                                ui.post(() -> {
                                    if (id != generation) return;
                                    session = "";
                                    surface.resetStream();
                                    status.setText(R.string.phone_view_locked);
                                });
                                return;
                            }
                            ui.post(() -> {
                                if (id == generation && !locked) {
                                    locked = true;
                                    events.clear();
                                    surface.setFrame(null);
                                    status.setText(getString(R.string.windows_locked_connected));
                                }
                            });
                            continue;
                        }
                        if (length < 0 || length > 8 * 1024 * 1024) throw new AppError(R.string.invalid_screen_frame);
                        if (frame.length < length) frame = new byte[length];
                        data.readFully(frame, 0, length);
                        framesInWindow.incrementAndGet();
                        bytesInWindow.addAndGet(length);
                        Bitmap bitmap = phone ? PhoneViewer.decode(frame, length)
                            : BitmapFactory.decodeByteArray(frame, 0, length);
                        if (bitmap == null) throw new AppError(R.string.cannot_read_screen_image);
                        if (nextFrame.getAndSet(new StreamFrame(bitmap, region)) == null) ui.post(() -> {
                            StreamFrame current = nextFrame.getAndSet(null);
                            if (current != null && id == generation && surface != null) {
                                if (locked) {
                                    locked = false;
                                    status.setText(getString(R.string.screen_connected_live));
                                }
                                surface.setFrame(current.bitmap, current.region);
                            }
                        });
                        else {
                            skippedInWindow.incrementAndGet();
                            skippedTotal.incrementAndGet();
                        }
                    }
                }
            } catch (Exception error) {
                final SessionEndEvent endEvent = streamEndEvent.get();
                ui.post(() -> {
                    if (id == generation) {
                        session = "";
                        reconnectInFlight = false;
                        if (phone) {
                            nextFrame.set(null);
                            surface.resetStream();
                            status.setText(error instanceof AppError || error instanceof AppError.ServerResponse
                                ? Remote.explain(this, error)
                                : getString(R.string.phone_view_ended));
                            return;
                        }
                        handleConnectionFailure(error, endEvent, resume, false);
                    }
                });
            } finally {
                if (connection != null) connection.disconnect();
                if (streamConnection == connection) streamConnection = null;
            }
        });
    }

    /** The region a frame-region event announces, or null for any other event. */
    private static StreamRegion frameRegion(String jsonText) {
        try {
            JSONObject evt = new JSONObject(jsonText);
            if (!"frame-region".equals(evt.optString("type"))) return null;
            return StreamRegion.of(evt.optInt("x"), evt.optInt("y"), evt.optInt("width"), evt.optInt("height"),
                evt.optInt("desktopWidth"), evt.optInt("desktopHeight"));
        } catch (JSONException error) {
            return null;
        }
    }

    /** Asks the laptop to stream only the zoomed part; an older laptop refuses and keeps whole frames. */
    private void sendStreamView(double[] view) {
        if (session.isEmpty() || rdp != null || phoneRelay != null) return;
        final JSONObject payload = view == null
            ? Remote.object("session", session, "op", "view", "x", 0d, "y", 0d, "width", 1d, "height", 1d)
            : Remote.object("session", session, "op", "view", "x", view[0], "y", view[1], "width", view[2], "height", view[3]);
        network.execute(() -> {
            try { remote.desktop("POST", "control", key, payload); } catch (Exception ignored) { }
        });
    }

    private void handleStreamEvent(int reqGen, String jsonText, AtomicReference<SessionEndEvent> streamEndEvent) {
        try {
            JSONObject evt = new JSONObject(jsonText);
            String type = evt.optString("type");
            if ("session-ended".equals(type)) {
                Boolean retryable = evt.has("retryable") && !evt.isNull("retryable")
                    ? evt.optBoolean("retryable") : null;
                streamEndEvent.set(new SessionEndEvent(evt.optString("reason"), evt.optString("category"), retryable));
            } else if ("heartbeat".equals(type)) {
                ui.post(() -> { if (reqGen == generation) rememberResumeToken(evt.optString("resume")); });
            } else if ("text-focus".equals(type)) {
                // The laptop says a text field got focus (PIN box, search…): open the keyboard.
                ui.post(() -> { if (reqGen == generation) showKeyboard(); });
            } else if ("clipboard-changed".equals(type)) {
                long seq = evt.optLong("seq", 0);
                ui.post(() -> {
                    if (reqGen == generation) fetchRemoteClipboard(seq, false);
                });
            } else if ("monitor-changed".equals(type)) {
                int w = evt.optInt("width"), h = evt.optInt("height");
                ui.post(() -> {
                    if (reqGen == generation && surface != null && w > 0 && h > 0) {
                        surface.desktopWidth = w;
                        surface.desktopHeight = h;
                    }
                });
            } else if ("privacy-state".equals(type)) {
                boolean active = evt.optBoolean("active");
                boolean supported = evt.optBoolean("supported", true);
                ui.post(() -> {
                    if (reqGen != generation) return;
                    privacyActive = active;
                    if (!supported) toast(getString(R.string.privacy_unsupported_windows));
                });
            } else if ("sas-result".equals(type)) {
                boolean ok = evt.optBoolean("ok");
                if (!ok) {
                    ui.post(() -> {
                        if (reqGen != generation) return;
                        new AlertDialog.Builder(this).setTitle(R.string.ctrl_alt_del)
                            .setMessage(getString(R.string.secure_attention_unavailable))
                            .setNegativeButton(getString(R.string.cancel), null)
                            .setPositiveButton(getString(R.string.open_task_manager), (d, w) -> press(27, 1 | 2))
                            .show();
                    });
                }
            } else if ("chat".equals(type)) {
                String text = evt.optString("text");
                if (!text.isEmpty()) {
                    ui.post(() -> {
                        if (reqGen == generation) toast(getString(R.string.message_from_computer, text));
                    });
                }
            }
        } catch (Exception ignored) {}
    }

    private void sendControl(JSONObject payload, java.util.function.Consumer<Boolean> callback) {
        network.execute(() -> {
            boolean ok = false;
            String errMsg = "";
            try {
                remote.desktop("POST", "control", key, payload);
                ok = true;
            } catch (Exception err) {
                errMsg = Remote.explain(this, err);
            }
            final boolean success = ok;
            final String finalErr = errMsg;
            ui.post(() -> {
                if (!success && !finalErr.isEmpty()) toast(finalErr);
                if (callback != null) callback.accept(success);
            });
        });
    }

    private void endStream() {
        clearSessionState(true, true);
    }

    private void clearSessionState(boolean notifyServer, boolean resetPolicy) {
        final String id = resumeSession;
        resumeSession = resumeToken = "";
        resumeUntil = 0;
        if (resetPolicy) reconnectPolicy.reset();
        ui.removeCallbacks(reconnectWork);
        if (reconnectOverlay != null) reconnectOverlay.setVisibility(View.GONE);
        if (notifyServer && !id.isEmpty() && !network.isShutdown()) network.execute(() -> {
            try {
                HttpURLConnection end = remote.connection("POST", "/api/desktop/end?session=" + id, 1400);
                try { Remote.requireOk(end); } finally { end.disconnect(); }
            } catch (Exception ignored) {}
        });
        suspendStream();
        locked = false;
        privacyActive = false;
        if (surface != null) surface.resetStream();
        RdpSession desktop = rdp;
        rdp = null;
        if (desktop != null && !network.isShutdown()) network.execute(desktop::close);
    }

    private void suspendStream() {
        generation++;
        session = "";
        streamLease = "";
        reconnectInFlight = pingPending = false;
        privacyActive = false;
        nextFrame.set(null);
        stopAudioStream();
        ui.removeCallbacks(statsAndPingWork);
        lastFps = StreamStats.UNKNOWN;
        lastKbps = StreamStats.UNKNOWN;
        lastRttMs = StreamStats.UNKNOWN;
        lastSkippedPerSec = StreamStats.UNKNOWN;
        lastStatsAt = 0;
        if (statsCard != null) updateStatsBadge();
        events.clear();
        ui.removeCallbacks(flushWork);
        flushScheduled = false;
        HttpURLConnection active = streamConnection;
        streamConnection = null;
        if (active != null && !network.isShutdown()) network.execute(active::disconnect);
    }

    private void monitors() {
        if (rdp != null) { status.setText(getString(R.string.windows_session_one_display)); return; }
        if (screens.length() < 1) { loadScreens(); return; }
        int count = screens.length();
        boolean offerAll = count > 1;
        String[] values = new String[count + (offerAll ? 1 : 0)];
        int[] ids = new int[values.length];
        for (int index = 0; index < count; index++) {
            JSONObject screen = screens.optJSONObject(index);
            values[index] = getString(screen.optBoolean("primary") ? R.string.primary_display_dimensions : R.string.display_dimensions,
                index + 1, screen.optInt("width"), screen.optInt("height"));
            ids[index] = screen.optInt("id");
        }
        if (offerAll) {
            values[count] = getString(R.string.all_displays);
            ids[count] = -1;
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.choose_display)).setItems(values, (dialog, index) -> {
            int chosen = ids[index];
            if (screenId != chosen || session.isEmpty()) {
                screenId = chosen;
                if (!session.isEmpty()) {
                    sendControl(Remote.object("session", session, "op", "monitor", "monitor", chosen), ok -> {
                        if (!ok) changeStream();
                    });
                } else {
                    changeStream();
                }
            }
        }).show();
    }

    private void qualities() {
        if (rdp != null) { status.setText(getString(R.string.windows_quality_automatic)); return; }
        String[] options = {
            getString(R.string.quality_auto),
            getString(R.string.quality_low),
            getString(R.string.quality_balanced),
            getString(R.string.quality_clear),
            getString(R.string.quality_high),
            getString(R.string.frame_rate_setting, customFps == 0 ? getString(R.string.automatic) : getString(R.string.frames_per_second, customFps)),
        };
        int checked = autoQuality ? 0 : (quality + 1);
        new AlertDialog.Builder(this).setTitle(getString(R.string.stream_quality_performance)).setSingleChoiceItems(options, checked, (dialog, index) -> {
            dialog.dismiss();
            if (index == 5) {
                chooseFps();
                return;
            }
            if (index == 0) {
                autoQuality = true;
                toast(getString(R.string.auto_quality_enabled));
                return;
            }
            autoQuality = false;
            int nextQ = index - 1;
            if (quality != nextQ || session.isEmpty()) {
                quality = nextQ;
                updateStatsBadge();
                if (!session.isEmpty()) {
                    sendControl(Remote.object("session", session, "op", "quality", "quality", quality, "fps", customFps), ok -> {
                        if (!ok) changeStream();
                    });
                } else changeStream();
            }
        }).show();
    }

    private void chooseFps() {
        final int[] vals = { 0, 8, 15, 24, 30 };
        String[] labels = new String[vals.length];
        labels[0] = getString(R.string.automatic);
        for (int index = 1; index < vals.length; index++) {
            labels[index] = getString(R.string.frames_per_second, vals[index]);
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.frame_rate)).setItems(labels, (d, idx) -> {
            customFps = vals[idx];
            if (!session.isEmpty() && rdp == null) {
                sendControl(Remote.object("session", session, "op", "quality", "quality", quality, "fps", customFps), null);
            }
        }).show();
    }

    private void changeStream() {
        endStream();
        status.setText(getString(R.string.changing_stream));
        final int request = generation;
        ui.postDelayed(() -> { if (request == generation && !stopped && !isDestroyed()) begin(); }, 350);
    }

    private void showKeyboard() {
        if (session.isEmpty() || locked || viewOnly) return;
        keyboard.requestFocus();
        getSystemService(InputMethodManager.class).showSoftInput(keyboard, InputMethodManager.SHOW_IMPLICIT);
    }

    // ==================== Windows Sign-In (RDP / NLA / FreeRDP Clipboard & Audio) ====================

    private void windowsSignIn() {
        if (windows == null) { status.setText(getString(R.string.windows_sign_in_setup_needed)); return; }
        if (!com.freerdp.freerdpcore.services.LibFreeRDP.supported()) {
            status.setText(getString(R.string.windows_sign_in_android_required));
            return;
        }
        if (DesktopKeys.hasWindowsPassword(this, remote.base)) {
            new AlertDialog.Builder(this).setTitle(getString(R.string.windows_sign_in))
                .setItems(new String[]{ getString(R.string.use_saved_sign_in), getString(R.string.use_other_credentials), getString(R.string.clear_saved_credentials) }, (dialog, index) -> {
                    if (index == 0) phoneUnlock(REQ_UNLOCK_USE);
                    else if (index == 1) windowsCredentials();
                    else DesktopKeys.remove(this, remote.base + "#windows-credentials");
                }).show();
        } else windowsCredentials();
    }

    private void windowsCredentials() {
        LinearLayout form = layout(LinearLayout.VERTICAL);
        form.setPadding(d(15), d(6), d(15), d(6));
        EditText user = new EditText(this), secret = new EditText(this);
        user.setSingleLine(true); user.setHint(getString(R.string.windows_username));
        secret.setSingleLine(true); secret.setHint(getString(R.string.windows_password));
        secret.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        user.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        secret.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        form.addView(user, -1, d(53)); form.addView(secret, -1, d(53));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(getString(R.string.windows_sign_in_locked)).setView(form)
            .setNegativeButton(getString(R.string.cancel), null).setNeutralButton(getString(R.string.sign_in), (window, which) -> {
                startWindows(user.getText().toString().trim(), secret.getText().toString(), false);
            }).setPositiveButton(getString(R.string.sign_in_and_save), (window, which) -> {
                pendingWindowsUser = user.getText().toString().trim();
                pendingWindowsPassword = secret.getText().toString();
                phoneUnlock(REQ_UNLOCK_SAVE);
            }).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    private void phoneUnlock(int request) {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        Intent confirmation = keyguard.createConfirmDeviceCredentialIntent("Private Remote Control", getString(R.string.confirm_phone_lock_windows));
        if (confirmation == null) {
            pendingWindowsUser = pendingWindowsPassword = null;
            status.setText(getString(R.string.enable_phone_lock_windows));
            return;
        }
        startActivityForResult(confirmation, request);
    }

    @Override protected void onActivityResult(int request, int result, Intent value) {
        super.onActivityResult(request, result, value);
        if (request == REQ_SEND_FILE && result == RESULT_OK && value != null) {
            uploadPickedFiles(value);
            return;
        }
        if (request == REQ_RECV_FILE && result == RESULT_OK && value != null && value.getData() != null) {
            handlePickedDownloadDestination(value.getData());
            return;
        }
        if (request != REQ_UNLOCK_USE && request != REQ_UNLOCK_SAVE) return;
        if (result != RESULT_OK) { pendingWindowsUser = pendingWindowsPassword = null; return; }
        stopped = false;
        try {
            if (request == REQ_UNLOCK_USE) {
                JSONObject saved = new JSONObject(DesktopKeys.windowsPassword(this, remote.base));
                startWindows(saved.getString("account"), saved.getString("password"), false);
            } else startWindows(pendingWindowsUser, pendingWindowsPassword, true);
        } catch (Exception error) { status.setText(getString(R.string.cannot_open_saved_windows_sign_in)); }
        finally { pendingWindowsUser = pendingWindowsPassword = null; }
    }

    private void uploadPickedFiles(Intent picked) {
        if (pendingUploadRoot.isEmpty() || viewOnly) return;
        List<Uri> files = new ArrayList<>();
        if (picked.getClipData() == null) files.add(picked.getData());
        else for (int index = 0; index < picked.getClipData().getItemCount(); index++) files.add(picked.getClipData().getItemAt(index).getUri());
        String root = pendingUploadRoot;
        network.execute(() -> {
            for (Uri file : files) {
                try {
                    getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    JSONObject job = PhoneFiles.uploadJob(this, remote.base, root, "", file);
                    ui.post(() -> {
                        Transfers.queue(this, job);
                        toast(getString(R.string.upload_started, job.optString("name")));
                    });
                } catch (Exception err) { ui.post(() -> toast(Remote.explain(this, err))); }
            }
        });
    }

    private void handlePickedDownloadDestination(Uri uri) {
        JSONObject item = pendingDownloadItem;
        pendingDownloadItem = null;
        if (item == null) return;
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION); } catch (Exception ignored) {}
        Transfers.queue(this, Transfers.job("down", remote.base, item.optString("root"), item.optString("path"),
            item.optString("name"), item.optLong("size"), uri));
        toast(getString(R.string.download_started, item.optString("name")));
    }

    private void startWindows(String account, String password, boolean save) {
        if (account == null || account.isEmpty() || password == null || password.isEmpty()) {
            status.setText(getString(R.string.enter_windows_credentials)); return;
        }
        endStream();
        status.setText(getString(R.string.signing_in_windows));
        int request = generation;
        boolean enableClip = deviceTrusted && clipboardSyncEnabled;
        try {
            RdpSession login = new RdpSession(this, windows, account, password, enableClip, audioEnabled, new RdpSession.Display() {
                private String saveable = save ? password : "";
                public void ready() {
                    if (!saveable.isEmpty()) {
                        String current = saveable;
                        saveable = "";
                        network.execute(() -> {
                            try { DesktopKeys.putWindowsPassword(DesktopActivity.this, remote.base, Remote.object("account", account, "password", current).toString()); }
                            catch (Exception ignored) { ui.post(() -> {
                                if (request == generation) status.setText(getString(R.string.windows_connected_confirm_lock));
                            }); }
                        });
                    }
                    ui.post(() -> {
                        if (request != generation || stopped) return;
                        session = "windows";
                        status.setText(getString(R.string.windows_connected_private));
                        if (clipboardSyncEnabled && deviceTrusted) syncPhoneClipboardToLaptop(false);
                    });
                }
                public void frame(Bitmap bitmap) {
                    framesInWindow.incrementAndGet();
                    ui.post(() -> { if (request == generation && surface != null) surface.setFrame(bitmap); });
                }
                public void ended(boolean failure) {
                    saveable = "";
                    ui.post(() -> {
                        if (request != generation) return;
                        endStream();
                        status.setText(failure ? getString(R.string.windows_sign_in_stopped) : getString(R.string.windows_session_closed));
                    });
                }
                @Override public void clipboardText(String value) {
                    if (request == generation && deviceTrusted && clipboardSyncEnabled) applyRemoteClipboardText(value);
                }
                @Override public void clipboardImage(byte[] png) {
                    if (request == generation && deviceTrusted && clipboardSyncEnabled) applyRemoteClipboardImage(png);
                }
            });
            rdp = login;
            network.execute(() -> {
                if (!login.start()) ui.post(() -> {
                    if (request == generation) {
                        endStream();
                        status.setText(getString(R.string.cannot_start_windows_sign_in));
                    }
                });
            });
        } catch (Exception error) { status.setText(Remote.explain(this, error)); }
    }

    // ==================== P1.3 Shortcuts & Keyboard Completeness ====================

    private void shortcuts() {
        final String[] labels = {
            getString(R.string.shortcut_secure_attention), getString(R.string.shortcut_switch_window), getString(R.string.shortcut_lock_windows), getString(R.string.shortcut_task_manager),
            getString(R.string.key_enter), getString(R.string.key_escape), getString(R.string.key_tab), getString(R.string.key_backspace), getString(R.string.key_delete), getString(R.string.key_insert), getString(R.string.key_print_screen),
            getString(R.string.key_home), getString(R.string.key_end), getString(R.string.key_page_up), getString(R.string.key_page_down),
            getString(R.string.shortcut_select_all), getString(R.string.shortcut_copy), getString(R.string.shortcut_paste), getString(R.string.shortcut_cut), getString(R.string.shortcut_undo),
            getString(R.string.shortcut_explorer), getString(R.string.shortcut_desktop), getString(R.string.shortcut_run), getString(R.string.shortcut_close_window), getString(R.string.key_f2), getString(R.string.key_f5), getString(R.string.key_f11),
            getString(R.string.key_win), getString(R.string.paste_phone_clipboard),
        };
        final int[][] values = {
            { -1, 0 }, { 9, 4 }, { -2, 0 }, { 27, 1 | 2 },
            { 13, 0 }, { 27, 0 }, { 9, 0 }, { 8, 0 }, { 46, 0 }, { 45, 0 }, { 44, 0 },
            { 36, 0 }, { 35, 0 }, { 33, 0 }, { 34, 0 },
            { 65, 2 }, { 67, 2 }, { 86, 2 }, { 88, 2 }, { 90, 2 },
            { 69, 8 }, { 68, 8 }, { 82, 8 }, { 115, 4 }, { 113, 0 }, { 116, 0 }, { 122, 0 }, { 91, 0 },
        };
        new AlertDialog.Builder(this).setTitle(getString(R.string.windows_shortcuts)).setItems(labels, (dialog, index) -> {
            if (index < values.length) {
                int vk = values[index][0], mods = values[index][1];
                if (vk == -1) {
                    if (rdp != null) rdp.sendCtrlAltDel();
                    else if (!session.isEmpty() && !viewOnly) sendControl(Remote.object("session", session, "op", "sas"), null);
                } else if (vk == -2) {
                    sendLockNow();
                } else {
                    press(vk, mods);
                }
            } else {
                if (clipboardManager != null) {
                    ClipData clip = clipboardManager.getPrimaryClip();
                    if (clip != null && clip.getItemCount() > 0) {
                        ClipData.Item item = clip.getItemAt(0);
                        CharSequence value = item.getText();
                        if ((value == null || value.length() == 0) && clipboardImageUri(item) == null)
                            value = coerceClipboardText(item);
                        if (value != null) type(value);
                    }
                }
            }
        }).show();
    }

    private void toast(String msg) {
        if (!isFinishing() && !isDestroyed()) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void pointer(String operation) { queue(Remote.object("op", operation)); }
    private void press(int value, int mods) { queue(Remote.object("op", "key", "key", value, "mod", mods)); }

    private final DesktopKeyboard.Sink keyboardSink = new DesktopKeyboard.Sink() {
        @Override public void onTextChunk(String chunk) {
            queue(Remote.object("op", "text", "text", chunk));
        }

        @Override public void onKey(int vk, int modifiers) {
            press(vk, modifiers);
        }
    };

    private void type(CharSequence value) {
        if (value == null || value.length() == 0) return;
        if (stickyMods != 0 && value.length() == 1) {
            char ch = Character.toUpperCase(value.charAt(0));
            if (ch >= 'A' && ch <= 'Z') {
                pressWithStickyMods((int) ch, 0);
                return;
            }
            if (ch >= '0' && ch <= '9') {
                pressWithStickyMods((int) ch, 0);
                return;
            }
        }
        DesktopKeyboard.emitText(value, keyboardSink);
    }

    private void queue(JSONObject command) {
        if (session.isEmpty() || stopped || locked || viewOnly) return;
        JSONObject previous = events.peekLast();
        String operation = command.optString("op");
        if (previous != null && operation.equals(previous.optString("op"))) {
            if ("move".equals(operation)) events.removeLast();
            if ("text".equals(operation)) {
                String earlier = previous.optString("text");
                String later = command.optString("text");
                if (DesktopKeyboard.canCoalesceText(earlier, later)) {
                    events.removeLast();
                    command = Remote.object("op", "text", "text", earlier + later);
                }
            }
        }
        if (events.size() >= 800) {
            handleConnectionFailure(new java.net.SocketTimeoutException("input backlog"), null, false, false);
            return;
        }
        events.add(command);
        if (!sending && !flushScheduled) {
            flushScheduled = true;
            ui.postDelayed(flushWork, 12);
        }
    }

    private void flush() {
        flushScheduled = false;
        if (sending || events.isEmpty() || session.isEmpty()) return;
        JSONArray outgoing = new JSONArray();
        int characters = 0;
        while (!events.isEmpty() && outgoing.length() < 40) {
            JSONObject head = events.peekFirst();
            int length = head.toString().length();
            if (outgoing.length() > 0 && length + characters > 10000) break;
            outgoing.put(events.removeFirst());
            characters += length;
        }
        sending = true;
        final int request = generation;
        final String ticket = session;
        final RdpSession windowsSession = rdp;
        network.execute(() -> {
            Exception failedError = null;
            boolean viewOnlyError = false;
            try {
                if (windowsSession == null) remote.desktop("POST", "input", key, Remote.object("session", ticket, "events", outgoing));
                else windowsSession.send(outgoing);
            } catch (Exception error) {
                failedError = error;
                viewOnlyError = Remote.errorMatches(this, error, SERVER_VIEW_ONLY);
            }
            final Exception failure = failedError;
            final boolean deniedInViewOnly = viewOnlyError;
            ui.post(() -> {
                sending = false;
                if (request == generation && failure != null) {
                    if (deniedInViewOnly) {
                        viewOnly = true;
                        toast(Remote.explain(this, failure));
                    } else {
                        handleConnectionFailure(failure, null, false, false);
                    }
                }
                flush();
            });
        });
    }

    private final class ScreenView extends View {
        private static final long LONG_PRESS_MS = 470;
        private static final long TOUCH_LONG_PRESS_MS = 450;
        private static final long QUICK_TAP_MS = 180;
        private static final long FLING_RELEASE_MS = 80;
        /** Three fingers landing this soon after the first, and lifting this soon, paste from the phone. */
        private static final long THREE_FINGER_GATHER_MS = 250;
        private static final long THREE_FINGER_TAP_MS = 450;
        private static final float FLING_DECAY_SECONDS = .18f;
        private enum TwoFinger { UNDECIDED, PINCH, PAN, WHEEL }

        /** Zoom changes are sent at most this often; each one is a small control request. */
        private static final long VIEW_SYNC_MS = 150;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF frameRect = new RectF();
        final RectF detailRect = new RectF();
        Bitmap detail;
        StreamRegion detailRegion;
        double[] sentView;
        boolean viewSyncPending, regionsSeen;
        final Runnable viewSync = this::syncView;
        final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path arrow = new Path();
        final int touchSlop, doubleTapSlop;
        Bitmap frame;
        int desktopWidth, desktopHeight;
        double cursorX = .5, cursorY = .5, tapX, tapY;
        boolean localCursor;
        float firstX, firstY, lastX, lastY, scrollAt, tapFingerX, tapFingerY;
        float zoom = 1, centerX = .5f, centerY = .5f;
        float startSpan, lastSpan, focusX, focusY, startFocusX, startFocusY;
        float startOtherX, startOtherY;
        long downAt, tapAt;
        boolean tracking, dragging, moved, multiTouch, twoFingerTap, threeFingerTap, longPressed, secondTap, tapPending;
        float threeFingerX, threeFingerY;
        TwoFinger twoFinger = TwoFinger.UNDECIDED;
        VelocityTracker touchVelocity;
        float touchWheelX, touchWheelY, touchMenuX, touchMenuY;
        float flingX, flingY;
        long scrollXAt, scrollYAt, flingAt;
        final Runnable longPress = () -> {
            if (!tracking || moved || multiTouch || secondTap) return;
            if (pointerMode == PointerMode.TOUCH) {
                if (!canPoint()) return;
                move(lastX, lastY);
            }
            longPressed = true;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            if (pointerMode == PointerMode.TOUCH) pressButton("right");
            else click("right");
        };
        final Runnable singleTap = () -> sendPendingTap(false);
        final Runnable touchFling = this::advanceTouchFling;

        ScreenView(Context context) {
            super(context);
            setBackgroundColor(0xff090d0a);
            ViewConfiguration configuration = ViewConfiguration.get(context);
            touchSlop = configuration.getScaledTouchSlop();
            doubleTapSlop = configuration.getScaledDoubleTapSlop();
            arrow.moveTo(0, 0);
            arrow.lineTo(d(4), d(18));
            arrow.lineTo(d(8), d(13));
            arrow.lineTo(d(13), d(12));
            arrow.close();
            cursorPaint.setStrokeJoin(Paint.Join.ROUND);
            cursorPaint.setStrokeWidth(d(2));
        }

        void resetStream() {
            setFrame(null);
            cursorX = cursorY = .5;
            desktopWidth = desktopHeight = 0;
            localCursor = false;
            syncStatsCursor();
        }

        void seedCursor(int x, int y, int width, int height) {
            localCursor = true;
            desktopWidth = width;
            desktopHeight = height;
            cursorX = x < 0 ? .5 : DesktopPointer.fromPixel(x, width);
            cursorY = y < 0 ? .5 : DesktopPointer.fromPixel(y, height);
            syncStatsCursor();
            invalidate();
        }

        void setFrame(Bitmap bitmap) { setFrame(bitmap, null); }

        void setFrame(Bitmap bitmap, StreamRegion region) {
            boolean first = frame == null;
            if (bitmap == null) {
                cancelGesture();
                discardPendingTap(); // The next picture may show something else under the finger.
                frame = detail = null;
                detailRegion = null;
                sentView = null; // A new stream starts with the whole monitor.
            } else if (region == null || region.whole()) {
                frame = bitmap;
                detail = null;
                detailRegion = null;
                // Whole frames while zoomed after the laptop has sent parts: it lost the zoom (new helper).
                if (regionsSeen && zoom > 1.01f && sentView != null) sentView = null;
            } else {
                regionsSeen = true;
                if (frame == null) frame = blankMonitor(region);
                if (desktopWidth == 0) {
                    desktopWidth = region.desktopWidth;
                    desktopHeight = region.desktopHeight;
                }
                detail = bitmap;
                detailRegion = region;
            }
            if (first && frame != null) sentView = null;
            updateFrameRect();
            syncStatsCursor();
            invalidate();
        }

        void syncStatsCursor() {
            if (statsCard == null) return;
            if (frame == null || frameRect.isEmpty() || viewOnly || (!localCursor && rdp == null)) {
                statsCard.cursor(Float.NaN, Float.NaN);
                return;
            }
            statsCard.cursor(
                DesktopPointer.project(cursorX, frameRect.left, frameRect.width(), pixelsX()),
                DesktopPointer.project(cursorY, frameRect.top, frameRect.height(), pixelsY()));
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            cancelGesture();
            updateFrameRect();
            syncStatsCursor();
        }

        private void updateFrameRect() {
            if (frame == null || getWidth() == 0 || getHeight() == 0) {
                frameRect.setEmpty();
                return;
            }
            float scale = zoom * Math.min(getWidth() / (float) frame.getWidth(), getHeight() / (float) frame.getHeight());
            float width = scale * frame.getWidth(), height = scale * frame.getHeight();
            centerX = boundCenter(centerX, getWidth() / width / 2);
            centerY = boundCenter(centerY, getHeight() / height / 2);
            float left = getWidth() / 2f - centerX * width, top = getHeight() / 2f - centerY * height;
            frameRect.set(left, top, left + width, top + height);
            scheduleViewSync();
        }

        /** Stands in for the whole monitor until a whole frame arrives, so the geometry is right. */
        private Bitmap blankMonitor(StreamRegion region) {
            return Bitmap.createBitmap(Math.max(1, region.desktopWidth / 8), Math.max(1, region.desktopHeight / 8),
                Bitmap.Config.RGB_565);
        }

        private void scheduleViewSync() {
            if (viewSyncPending) return;
            viewSyncPending = true;
            postDelayed(viewSync, VIEW_SYNC_MS);
        }

        /** Tells the laptop which part is on screen, so it sends that part at its own pixels. */
        private void syncView() {
            viewSyncPending = false;
            if (frame == null || frameRect.isEmpty()) return;
            double[] view = zoom <= 1.01f ? null : StreamRegion.visible(
                frameRect.left, frameRect.top, frameRect.width(), frameRect.height(), getWidth(), getHeight());
            if (StreamRegion.sameView(view, sentView)) return;
            sentView = view;
            sendStreamView(view);
        }

        private float boundCenter(float value, float margin) {
            return margin >= .5f ? .5f : Math.max(margin, Math.min(1 - margin, value));
        }

        void fit() {
            stopTouchFling();
            zoom = 1;
            centerX = centerY = .5f;
            updateFrameRect();
            invalidate();
        }

        void zoomBy(float factor) {
            stopTouchFling();
            float x = getWidth() / 2f, y = getHeight() / 2f;
            adjustZoom(factor, x, y, x, y);
        }

        private void adjustZoom(float factor, float previousX, float previousY, float x, float y) {
            if (frameRect.isEmpty()) return;
            float next = Math.max(1, Math.min(5, zoom * factor));
            float relative = next / zoom;
            centerX = (previousX - frameRect.left + (getWidth() / 2f - x) / relative) / frameRect.width();
            centerY = (previousY - frameRect.top + (getHeight() / 2f - y) / relative) / frameRect.height();
            zoom = next;
            updateFrameRect();
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (frame == null) {
                paint.setColor(MUTED);
                paint.setTextSize(d(15));
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(getString(phoneRelay == null ? R.string.computer_desktop : R.string.phone_view_title),
                    getWidth() / 2f, getHeight() / 2f, paint);
                return;
            }
            canvas.drawBitmap(frame, null, frameRect, paint);
            if (detail != null && detailRegion != null) {
                float[] place = detailRegion.place(frameRect.left, frameRect.top, frameRect.width(), frameRect.height());
                detailRect.set(place[0], place[1], place[2], place[3]);
                canvas.drawBitmap(detail, null, detailRect, paint);
            }
            if ((localCursor || rdp != null) && !viewOnly) {
                canvas.save();
                canvas.clipRect(frameRect);
                canvas.translate(DesktopPointer.project(cursorX, frameRect.left, frameRect.width(), pixelsX()),
                    DesktopPointer.project(cursorY, frameRect.top, frameRect.height(), pixelsY()));
                cursorPaint.setStyle(Paint.Style.STROKE);
                cursorPaint.setColor(0xff111911);
                canvas.drawPath(arrow, cursorPaint);
                cursorPaint.setStyle(Paint.Style.FILL);
                cursorPaint.setColor(0xffffffff);
                canvas.drawPath(arrow, cursorPaint);
                canvas.restore();
            }
        }

        private int pixelsX() { return desktopWidth > 0 ? desktopWidth : frame.getWidth(); }
        private int pixelsY() { return desktopHeight > 0 ? desktopHeight : frame.getHeight(); }

        private boolean canPoint() { return !viewOnly && !locked && !session.isEmpty(); }

        private void sendPosition(double x, double y) {
            queue(Remote.object("op", "move", "x", x, "y", y));
        }

        private void move(float x, float y) {
            if (pointerMode == PointerMode.MOUSE) {
                cursorX = DesktopPointer.relative(cursorX, x - lastX, frameRect.width(), pixelsX());
                cursorY = DesktopPointer.relative(cursorY, y - lastY, frameRect.height(), pixelsY());
            } else {
                cursorX = DesktopPointer.absolute(x, frameRect.left, frameRect.width(), pixelsX());
                cursorY = DesktopPointer.absolute(y, frameRect.top, frameRect.height(), pixelsY());
            }
            lastX = x; lastY = y;
            if (pointerMode == PointerMode.MOUSE) followCursor();
            sendPosition(cursorX, cursorY);
            syncStatsCursor();
            invalidate();
        }

        /** Zoomed in, touchpad mode: the view pans with the cursor so it never leaves the screen. */
        private void followCursor() {
            if (zoom <= 1.01f || frameRect.isEmpty()) return;
            float margin = d(36);
            float px = DesktopPointer.project(cursorX, frameRect.left, frameRect.width(), pixelsX());
            float py = DesktopPointer.project(cursorY, frameRect.top, frameRect.height(), pixelsY());
            float shiftX = px < margin ? px - margin : px > getWidth() - margin ? px - (getWidth() - margin) : 0;
            float shiftY = py < margin ? py - margin : py > getHeight() - margin ? py - (getHeight() - margin) : 0;
            if (shiftX == 0 && shiftY == 0) return;
            centerX += shiftX / frameRect.width();
            centerY += shiftY / frameRect.height();
            updateFrameRect();
        }

        private void click(String button) {
            sendPosition(cursorX, cursorY);
            pressButton(button);
        }

        private void pressButton(String button) {
            pointer(button + "-down");
            pointer(button + "-up");
            performClick();
        }

        private void releaseDrag() {
            if (dragging) pointer("left-up");
            dragging = false;
        }

        /** Ends the gesture in progress. A tap that already finished still clicks. */
        void cancelGesture() {
            threeFingerTap = false;
            removeCallbacks(longPress);
            stopTouchFling();
            recycleTouchVelocity();
            restoreFirstTap();
            sendPendingTap(true);
            releaseDrag();
            tracking = multiTouch = secondTap = false;
        }

        private void discardPendingTap() {
            removeCallbacks(singleTap);
            tapPending = false;
        }

        /** The second touch turned out not to be a double tap, so the first tap is a click of its own. */
        private void restoreFirstTap() {
            if (secondTap && !dragging) tapPending = true;
            secondTap = false;
        }

        private void sendPendingTap(boolean restorePosition) {
            removeCallbacks(singleTap);
            if (!tapPending) return;
            tapPending = false;
            sendPosition(tapX, tapY);
            pressButton("left");
            if (restorePosition) sendPosition(cursorX, cursorY);
        }

        private void deferTap(float x, float y, long time) {
            tapX = cursorX;
            tapY = cursorY;
            tapFingerX = x;
            tapFingerY = y;
            tapAt = time;
            tapPending = true;
            postDelayed(singleTap, ViewConfiguration.getDoubleTapTimeout());
        }

        private boolean beyondSlop(float x, float y, float originX, float originY, int slop) {
            float dx = x - originX, dy = y - originY;
            return dx * dx + dy * dy > slop * slop;
        }

        /** A quick poke rolls further than a careful tap. The touchpad keeps short, fast cursor moves. */
        private boolean leftTapArea(float x, float y, long time) {
            boolean quickPoke = pointerMode != PointerMode.MOUSE && !secondTap && time - downAt < QUICK_TAP_MS;
            return beyondSlop(x, y, firstX, firstY, quickPoke ? 2 * touchSlop : touchSlop);
        }

        private void moveSingle(float x, float y, long time) {
            if (!tracking) return;
            if (pointerMode == PointerMode.TOUCH) {
                moveTouch(x, y, time);
                return;
            }
            // Finger jitter must not shift the cursor off the target before the click.
            if (!moved && !leftTapArea(x, y, time)) return;
            if (!moved) {
                moved = true;
                removeCallbacks(longPress);
                if (!longPressed && secondTap) {
                    sendPosition(cursorX, cursorY);
                    pointer("left-down");
                    dragging = true;
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                }
            }
            if (x != lastX || y != lastY) move(x, y);
        }

        private void moveTouch(float x, float y, long time) {
            if (longPressed) return;
            float dx = x - (moved ? lastX : firstX), dy = y - (moved ? lastY : firstY);
            if (!moved && leftTapArea(x, y, time)) {
                moved = true;
                removeCallbacks(longPress);
                if (secondTap) {
                    move(firstX, firstY);
                    pointer("left-down");
                    dragging = true;
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                }
            }
            if (dragging) {
                if (x != lastX || y != lastY) move(x, y);
                return;
            }
            lastX = x; lastY = y;
            if (!moved || (dx == 0 && dy == 0)) return;
            if (zoom > 1) {
                // Consume only the travel the viewport can actually pan on each axis.
                float left = frameRect.left, top = frameRect.top;
                centerX -= dx / frameRect.width();
                centerY -= dy / frameRect.height();
                updateFrameRect();
                invalidate();
                dx -= frameRect.left - left;
                dy -= frameRect.top - top;
            }
            if (Math.abs(dx) < .01f) dx = 0;
            if (Math.abs(dy) < .01f) dy = 0;
            scrollXAt = dx != 0 ? time : 0;
            scrollYAt = dy != 0 ? time : 0;
            sendTouchWheel(x, y, dx, dy);
        }

        private void sendTouchWheel(float x, float y, float dx, float dy) {
            float step = d(24);
            touchWheelX -= dx;
            touchWheelY += dy;
            int deltaX = Math.max(-12, Math.min(12, (int) (touchWheelX / step)));
            int delta = Math.max(-12, Math.min(12, (int) (touchWheelY / step)));
            if (deltaX == 0 && delta == 0) return;
            touchWheelX -= deltaX * step;
            touchWheelY -= delta * step;
            move(x, y);
            queue(Remote.object("op", "wheel", "delta", delta, "deltaX", deltaX));
        }

        private void startTouchFling(long time) {
            if (touchVelocity == null) return;
            touchVelocity.computeCurrentVelocity(1000, d(2400));
            flingX = scrollXAt != 0 && time - scrollXAt <= FLING_RELEASE_MS ? touchVelocity.getXVelocity() : 0;
            flingY = scrollYAt != 0 && time - scrollYAt <= FLING_RELEASE_MS ? touchVelocity.getYVelocity() : 0;
            if (Math.abs(flingX) < d(200)) flingX = 0;
            if (Math.abs(flingY) < d(200)) flingY = 0;
            if (flingX == 0 && flingY == 0) return;
            flingAt = SystemClock.uptimeMillis();
            postOnAnimation(touchFling);
        }

        private void advanceTouchFling() {
            if (pointerMode != PointerMode.TOUCH || !canPoint() || frameRect.isEmpty()) {
                stopTouchFling();
                return;
            }
            long now = SystemClock.uptimeMillis();
            float decay = (float) Math.exp(-(now - flingAt) / (1000 * FLING_DECAY_SECONDS));
            float travel = FLING_DECAY_SECONDS * (1 - decay);
            flingAt = now;
            sendTouchWheel(lastX, lastY, flingX * travel, flingY * travel);
            flingX *= decay;
            flingY *= decay;
            if (Math.max(Math.abs(flingX), Math.abs(flingY)) >= d(35)) postOnAnimation(touchFling);
            else stopTouchFling();
        }

        private void stopTouchFling() {
            removeCallbacks(touchFling);
            touchWheelX = touchWheelY = flingX = flingY = 0;
            scrollXAt = scrollYAt = 0;
        }

        private void recycleTouchVelocity() {
            if (touchVelocity == null) return;
            touchVelocity.recycle();
            touchVelocity = null;
        }

        private void finishTouch(float x, float y, long time) {
            moveTouch(x, y, time);
            if (dragging) releaseDrag();
            else if (moved) startTouchFling(time);
            else if (!longPressed && canPoint()) {
                // Click where the finger landed, not where it rolled to.
                if (secondTap) {
                    move(firstX, firstY);
                    pressButton("left");
                    pressButton("left");
                } else if (time - downAt >= TOUCH_LONG_PRESS_MS) longPress.run();
                else {
                    move(firstX, firstY);
                    deferTap(firstX, firstY, time);
                }
            }
            recycleTouchVelocity();
        }

        private float span(MotionEvent event) {
            return (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
        }

        private float fingerCenterY(MotionEvent event) {
            float sum = 0;
            for (int i = 0; i < event.getPointerCount(); i++) sum += event.getY(i);
            return sum / event.getPointerCount();
        }

        private void wheel(float y) {
            int delta = Math.max(-8, Math.min(8, (int) ((y - scrollAt) / d(30))));
            if (delta != 0) {
                queue(Remote.object("op", "wheel", "delta", delta));
                scrollAt += delta * d(30);
            }
        }

        private void moveGesture(MotionEvent event) {
            int count = event.getPointerCount();
            if (count >= 3) { wheel(fingerCenterY(event)); return; }
            if (count != 2 || lastSpan <= 0) return;
            float currentSpan = Math.max(1, span(event));
            float x = (event.getX(0) + event.getX(1)) / 2;
            float y = (event.getY(0) + event.getY(1)) / 2;
            if (beyondSlop(event.getX(0), event.getY(0), 2 * startFocusX - startOtherX, 2 * startFocusY - startOtherY, touchSlop)
                    || beyondSlop(event.getX(1), event.getY(1), startOtherX, startOtherY, touchSlop)) twoFingerTap = false;
            if (Math.abs(currentSpan - startSpan) > touchSlop) twoFinger = TwoFinger.PINCH;
            if (twoFinger == TwoFinger.UNDECIDED
                    && beyondSlop(x, y, startFocusX, startFocusY, touchSlop)) {
                boolean vertical = Math.abs(y - startFocusY) > 2 * Math.abs(x - startFocusX);
                twoFinger = pointerMode == PointerMode.MOUSE && vertical ? TwoFinger.WHEEL : TwoFinger.PAN;
            }
            if (twoFinger == TwoFinger.UNDECIDED) return;
            twoFingerTap = false;
            if (twoFinger == TwoFinger.PINCH) adjustZoom(currentSpan / lastSpan, focusX, focusY, x, y);
            else if (twoFinger == TwoFinger.PAN) adjustZoom(1, focusX, focusY, x, y);
            else wheel(y);
            lastSpan = currentSpan;
            focusX = x; focusY = y;
        }

        // ---- phone viewer: gestures map 1:1 to the other phone; two fingers zoom/pan locally ----
        private float phoneDownX, phoneDownY, phoneSpan, phoneFocusX, phoneFocusY;
        private long phoneDownAt;
        private boolean phoneMoved, phoneMulti;

        private double phoneUnitX(float x) { return Math.max(0, Math.min(1, (x - frameRect.left) / frameRect.width())); }
        private double phoneUnitY(float y) { return Math.max(0, Math.min(1, (y - frameRect.top) / frameRect.height())); }

        private boolean phoneTouch(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    phoneDownX = x; phoneDownY = y; phoneDownAt = event.getEventTime();
                    phoneMoved = phoneMulti = false;
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    phoneMulti = true;
                    if (event.getPointerCount() == 2) {
                        phoneSpan = Math.max(1, span(event));
                        phoneFocusX = (event.getX(0) + event.getX(1)) / 2;
                        phoneFocusY = (event.getY(0) + event.getY(1)) / 2;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (phoneMulti && event.getPointerCount() == 2 && phoneSpan > 0) {
                        float current = Math.max(1, span(event));
                        float fx = (event.getX(0) + event.getX(1)) / 2, fy = (event.getY(0) + event.getY(1)) / 2;
                        adjustZoom(current / phoneSpan, phoneFocusX, phoneFocusY, fx, fy);
                        phoneSpan = current; phoneFocusX = fx; phoneFocusY = fy;
                    } else if (!phoneMulti && beyondSlop(x, y, phoneDownX, phoneDownY, touchSlop)) {
                        phoneMoved = true;
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    phoneSpan = 0;
                    return true;
                case MotionEvent.ACTION_UP: {
                    if (phoneMulti || frameRect.isEmpty()) return true;
                    long held = event.getEventTime() - phoneDownAt;
                    double fromX = phoneUnitX(phoneDownX), fromY = phoneUnitY(phoneDownY);
                    if (!phoneMoved) {
                        phoneSend(Remote.object("type", held >= 500 ? "long" : "tap", "x", fromX, "y", fromY));
                    } else {
                        int ms = (int) Math.max(60, Math.min(3000, held));
                        phoneSend(Remote.object("type", held >= 700 ? "drag" : "swipe", "x", fromX, "y", fromY,
                            "x2", phoneUnitX(x), "y2", phoneUnitY(y), "ms", ms));
                    }
                    return true;
                }
                default:
                    return true;
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (frameRect.isEmpty()) return false;
            if (phoneRelay != null) return phoneTouch(event);
            float x = event.getX(), y = event.getY();
            boolean touch = pointerMode == PointerMode.TOUCH;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (touch) {
                        stopTouchFling();
                        recycleTouchVelocity();
                    }
                    firstX = lastX = x; firstY = lastY = y;
                    downAt = event.getEventTime();
                    moved = multiTouch = longPressed = threeFingerTap = false;
                    tracking = canPoint() && (pointerMode == PointerMode.MOUSE || frameRect.contains(x, y));
                    secondTap = tracking && tapPending && downAt - tapAt <= ViewConfiguration.getDoubleTapTimeout()
                        && !beyondSlop(x, y, tapFingerX, tapFingerY, doubleTapSlop);
                    if (secondTap) {
                        removeCallbacks(singleTap);
                        tapPending = false;
                    } else sendPendingTap(false);
                    if (tracking && touch) {
                        touchVelocity = VelocityTracker.obtain();
                        touchVelocity.addMovement(event);
                    }
                    if (tracking && pointerMode == PointerMode.BOTH) move(x, y);
                    if (tracking && !secondTap) postDelayed(longPress, touch ? TOUCH_LONG_PRESS_MS : LONG_PRESS_MS);
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    removeCallbacks(longPress);
                    recycleTouchVelocity();
                    restoreFirstTap();
                    sendPendingTap(true);
                    releaseDrag();
                    twoFingerTap = !multiTouch && tracking && !moved
                        && (pointerMode == PointerMode.MOUSE || touch && !longPressed) && event.getPointerCount() == 2;
                    multiTouch = true;
                    scrollAt = fingerCenterY(event);
                    if (event.getPointerCount() == 2) {
                        startSpan = lastSpan = Math.max(1, span(event));
                        startOtherX = event.getX(1); startOtherY = event.getY(1);
                        startFocusX = focusX = (x + startOtherX) / 2;
                        startFocusY = focusY = scrollAt;
                        twoFinger = TwoFinger.UNDECIDED;
                    }
                    if (event.getPointerCount() == 3) {
                        threeFingerTap = event.getEventTime() - downAt < THREE_FINGER_GATHER_MS;
                        threeFingerX = centroid(event, true);
                        threeFingerY = centroid(event, false);
                    } else if (event.getPointerCount() > 3) threeFingerTap = false;
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    moveGesture(event);
                    if (event.getPointerCount() >= 3) {
                        twoFingerTap = false;
                        lastSpan = 0;
                    }
                    if (event.getPointerCount() == 2) {
                        lastSpan = 0;
                        touchMenuX = (event.getX(0) + event.getX(1)) / 2;
                        touchMenuY = (event.getY(0) + event.getY(1)) / 2;
                        int remaining = 1 - event.getActionIndex();
                        lastX = event.getX(remaining);
                        lastY = event.getY(remaining);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (touchVelocity != null) touchVelocity.addMovement(event);
                    if (threeFingerTap && event.getPointerCount() >= 3 && beyondSlop(centroid(event, true),
                            centroid(event, false), threeFingerX, threeFingerY, 2 * touchSlop)) threeFingerTap = false;
                    if (!multiTouch) moveSingle(x, y, event.getEventTime());
                    else if (event.getPointerCount() > 1 && !threeFingerTap) moveGesture(event);
                    else if (beyondSlop(x, y, lastX, lastY, touchSlop)) twoFingerTap = false;
                    return true;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(longPress);
                    long elapsed = event.getEventTime() - downAt;
                    if (multiTouch) {
                        if (threeFingerTap && elapsed < THREE_FINGER_TAP_MS) pasteFromPhone();
                        else if (twoFingerTap && elapsed < (touch ? TOUCH_LONG_PRESS_MS : LONG_PRESS_MS)
                                && !beyondSlop(x, y, lastX, lastY, touchSlop)) {
                            if (touch) {
                                move(touchMenuX, touchMenuY);
                                pressButton("right");
                            } else click("right");
                        }
                    } else if (tracking) {
                        if (touch) {
                            if (touchVelocity != null) touchVelocity.addMovement(event);
                            finishTouch(x, y, event.getEventTime());
                        } else {
                            moveSingle(x, y, event.getEventTime());
                            if (dragging) releaseDrag();
                            else if (!moved && !longPressed) {
                                if (secondTap) {
                                    tapPending = true;
                                    sendPendingTap(true);
                                    click("left");
                                } else if (elapsed < LONG_PRESS_MS) deferTap(x, y, event.getEventTime());
                                else if (pointerMode == PointerMode.BOTH) click("right");
                            }
                        }
                    }
                    tracking = multiTouch = threeFingerTap = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    cancelGesture();
                    return true;
                default: return true;
            }
        }

        private float centroid(MotionEvent event, boolean horizontal) {
            float sum = 0;
            for (int i = 0; i < event.getPointerCount(); i++) sum += horizontal ? event.getX(i) : event.getY(i);
            return sum / event.getPointerCount();
        }

        @Override public boolean performClick() { super.performClick(); return true; }
    }

    private final class Keyboard extends View {
        Keyboard(Context context) { super(context); setFocusableInTouchMode(true); }
        @Override public boolean onCheckIsTextEditor() { return true; }
        @Override public InputConnection onCreateInputConnection(EditorInfo info) {
            info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            info.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_NONE;
            final DesktopKeyboard state = new DesktopKeyboard();
            return new BaseInputConnection(this, true) {
                private void syncEditable() {
                    Editable editable = getEditable();
                    editable.clear();
                    removeComposingSpans(editable);
                    if (state.hasComposing()) {
                        editable.append(state.composingText());
                        setComposingSpans(editable);
                        android.text.Selection.setSelection(editable, editable.length());
                    }
                }

                @Override public boolean setComposingText(CharSequence text, int newCursorPosition) {
                    state.setComposingText(text);
                    syncEditable();
                    return true;
                }

                @Override public boolean commitText(CharSequence value, int cursor) {
                    // The IME owns provisional text locally. Only the final replacement goes to Windows.
                    if (stickyMods != 0 && value != null && value.length() == 1) {
                        state.clearComposing();
                        syncEditable();
                        type(value);
                        return true;
                    }
                    state.commitText(value, keyboardSink);
                    syncEditable();
                    return true;
                }

                @Override public boolean finishComposingText() {
                    // Some keyboards finalize a composition without a commitText call.
                    state.finishComposingText(keyboardSink);
                    syncEditable();
                    return true;
                }

                @Override public void closeConnection() {
                    // Closing an obsolete connection must never forward its unfinished composition.
                    state.clearComposing();
                    syncEditable();
                    super.closeConnection();
                }

                @Override public boolean deleteSurroundingText(int left, int right) {
                    state.deleteSurroundingText(left, right, keyboardSink);
                    syncEditable();
                    return true;
                }

                @Override public boolean deleteSurroundingTextInCodePoints(int left, int right) {
                    state.deleteSurroundingTextInCodePoints(left, right, keyboardSink);
                    syncEditable();
                    return true;
                }

                @Override public boolean sendKeyEvent(KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_MULTIPLE) {
                        if (event.getKeyCode() == KeyEvent.KEYCODE_UNKNOWN && event.getCharacters() != null && !event.getCharacters().isEmpty()) {
                            state.finishComposingText(keyboardSink);
                            syncEditable();
                            type(event.getCharacters());
                        }
                        return true;
                    }
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
                    if (event.getKeyCode() == KeyEvent.KEYCODE_DEL && state.consumeBackspaceFromComposing()) {
                        syncEditable();
                        return true;
                    }
                    if (state.hasComposing() && !KeyEvent.isModifierKey(event.getKeyCode())) {
                        state.finishComposingText(keyboardSink);
                        syncEditable();
                    }
                    return keyEvent(event);
                }
            };
        }
    }

    @Override public boolean onKeyDown(int code, KeyEvent event) {
        return keyEvent(event) || super.onKeyDown(code, event);
    }

    private boolean keyEvent(KeyEvent event) {
        if (session.isEmpty() || viewOnly) return false;
        int code = event.getKeyCode(), vk = 0;
        int modifiers = (event.isShiftPressed() ? 1 : 0) | (event.isCtrlPressed() ? 2 : 0)
            | (event.isAltPressed() ? 4 : 0) | (event.isMetaPressed() ? 8 : 0);
        switch (code) {
            case KeyEvent.KEYCODE_DEL: vk = 8; break;
            case KeyEvent.KEYCODE_FORWARD_DEL: vk = 46; break;
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: vk = 13; break;
            case KeyEvent.KEYCODE_TAB: vk = 9; break;
            case KeyEvent.KEYCODE_ESCAPE: vk = 27; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: vk = 37; break;
            case KeyEvent.KEYCODE_DPAD_UP: vk = 38; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: vk = 39; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: vk = 40; break;
            case KeyEvent.KEYCODE_MOVE_HOME: vk = 36; break;
            case KeyEvent.KEYCODE_MOVE_END: vk = 35; break;
            case KeyEvent.KEYCODE_PAGE_UP: vk = 33; break;
            case KeyEvent.KEYCODE_PAGE_DOWN: vk = 34; break;
            case KeyEvent.KEYCODE_INSERT: vk = 45; break;
            case KeyEvent.KEYCODE_SYSRQ: vk = 44; break;
            case KeyEvent.KEYCODE_CAPS_LOCK: vk = 20; break;
            case KeyEvent.KEYCODE_BREAK: vk = 19; break;
            case KeyEvent.KEYCODE_MENU: vk = 93; break;
            default:
                if (code >= KeyEvent.KEYCODE_F1 && code <= KeyEvent.KEYCODE_F12) vk = 112 + code - KeyEvent.KEYCODE_F1;
                else if (((modifiers | stickyMods) & 14) != 0 && code >= KeyEvent.KEYCODE_A && code <= KeyEvent.KEYCODE_Z) vk = 65 + code - KeyEvent.KEYCODE_A;
                else if (((modifiers | stickyMods) & 14) != 0 && code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) vk = 48 + code - KeyEvent.KEYCODE_0;
        }
        if (vk > 0) { pressWithStickyMods(vk, modifiers); return true; }
        int unicode = event.getUnicodeChar();
        if (unicode > 0 && Character.isValidCodePoint(unicode)) { type(new String(Character.toChars(unicode))); return true; }
        return false;
    }
}
