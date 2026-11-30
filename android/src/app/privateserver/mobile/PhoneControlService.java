package app.privateserver.mobile;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Opt-in control of THIS phone by the owner's other paired phone (through the laptop relay).
 * Enabled by the owner in Android Settings → Accessibility; PhoneHostService only uses it while host mode is on.
 * Three jobs: unattended screenshots (API 30+), gestures/keys/text, and pressing «Start now» on the
 * screen-recording consent for OUR app only, only inside a short window armed by a trusted request.
 */
public final class PhoneControlService extends AccessibilityService {
    private static volatile PhoneControlService current;
    private static volatile long consentArmedUntil;

    static PhoneControlService active() { return current; }

    static boolean enabled(Context context) {
        String list = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) return false;
        String mine = new ComponentName(context, PhoneControlService.class).flattenToString();
        TextUtils.SimpleStringSplitter split = new TextUtils.SimpleStringSplitter(':');
        split.setString(list);
        for (String entry : split) if (entry.equalsIgnoreCase(mine)) return true;
        return false;
    }

    static boolean canScreenshot() { return Build.VERSION.SDK_INT >= 30 && current != null; }

    /** Allow one automatic press of the consent dialog in the next few seconds. */
    static void armConsent() { consentArmedUntil = SystemClock.elapsedRealtime() + 8000; }
    static void disarmConsent() { consentArmedUntil = 0; }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        current = this;
    }

    @Override public boolean onUnbind(android.content.Intent intent) {
        if (current == this) current = null;
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() {}

    // ---------- consent dialog ----------

    private static final String[] CONSENT_PACKAGES = {
        "com.android.systemui", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
    };
    private static final String[] START_WORDS = {
        "start now", "start", "ابدأ الآن", "البدء الآن", "بدء", "ابدأ",
    };

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || SystemClock.elapsedRealtime() > consentArmedUntil) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return;
        CharSequence source = event.getPackageName();
        if (source == null || !isConsentPackage(source.toString())) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null || !isConsentPackage(root.getPackageName().toString())) return;
        // The dialog must name THIS app; any other recording/permission dialog is left alone.
        String label = getApplicationInfo().loadLabel(getPackageManager()).toString();
        if (label.isEmpty() || root.findAccessibilityNodeInfosByText(label).isEmpty()) return;
        AccessibilityNodeInfo button = startButton(root);
        if (button != null && button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) disarmConsent();
    }

    private static boolean isConsentPackage(String name) {
        for (String candidate : CONSENT_PACKAGES) if (candidate.equals(name)) return true;
        return false;
    }

    private static AccessibilityNodeInfo startButton(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> positive = root.findAccessibilityNodeInfosByViewId("android:id/button1");
        for (AccessibilityNodeInfo node : positive) if (node.isClickable() && node.isEnabled()) return node;
        for (String word : START_WORDS) {
            for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText(word)) {
                CharSequence text = node.getText();
                if (text == null || !text.toString().trim().toLowerCase(Locale.ROOT).equals(word)) continue;
                AccessibilityNodeInfo target = node;
                while (target != null && !target.isClickable()) target = target.getParent();
                if (target != null && target.isEnabled()) return target;
            }
        }
        return null;
    }

    // ---------- screenshots (no per-session prompt, ~3 fps platform limit) ----------

    void screenshot(Executor executor, Consumer<Bitmap> done) {
        if (Build.VERSION.SDK_INT < 30) { done.accept(null); return; }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, executor, new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) {
                    Bitmap shot = null;
                    try {
                        Bitmap hardware = Bitmap.wrapHardwareBuffer(result.getHardwareBuffer(), result.getColorSpace());
                        if (hardware != null) {
                            shot = hardware.copy(Bitmap.Config.ARGB_8888, false);
                            hardware.recycle();
                        }
                    } finally {
                        result.getHardwareBuffer().close();
                    }
                    done.accept(shot);
                }

                @Override public void onFailure(int error) { done.accept(null); }
            });
        } catch (RuntimeException error) {
            done.accept(null);
        }
    }

    // ---------- input ----------

    @SuppressWarnings("deprecation")
    private Point screen() {
        Point size = new Point();
        getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size);
        return size;
    }

    /** Events were validated by the laptop relay; values are re-checked here before use. */
    void perform(JSONObject event) {
        Point size = screen();
        String type = event.optString("type");
        switch (type) {
            case "tap": stroke(point(event, "x", size.x), point(event, "y", size.y), -1, -1, 60); break;
            case "long": stroke(point(event, "x", size.x), point(event, "y", size.y), -1, -1, 700); break;
            case "swipe":
            case "drag": {
                long ms = Math.max(1, Math.min(10_000, event.optLong("ms", 250)));
                if ("drag".equals(type)) ms = Math.max(ms, 600);
                stroke(point(event, "x", size.x), point(event, "y", size.y),
                    point(event, "x2", size.x), point(event, "y2", size.y), ms);
                break;
            }
            case "pinch": pinch(point(event, "x", size.x), point(event, "y", size.y),
                (float) Math.max(0.2, Math.min(5, event.optDouble("scale", 1))), Math.min(size.x, size.y)); break;
            case "key": key(event.optString("key")); break;
            case "text": text(event.optString("text")); break;
            default: break;
        }
    }

    private static float point(JSONObject event, String name, int span) {
        double value = event.optDouble(name, -1);
        if (!(value >= 0 && value <= 1)) throw new IllegalArgumentException("coordinate");
        return (float) Math.min(span - 1, Math.max(0, value * span));
    }

    private void stroke(float x, float y, float x2, float y2, long ms) {
        Path path = new Path();
        path.moveTo(x, y);
        if (x2 >= 0) path.lineTo(x2, y2);
        dispatchGesture(new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, ms)).build(), null, null);
    }

    private void pinch(float x, float y, float scale, int span) {
        float start = span * 0.12f, end = Math.max(8, Math.min(span * 0.45f, start * scale));
        GestureDescription.Builder gesture = new GestureDescription.Builder();
        for (int sign : new int[]{-1, 1}) {
            Path path = new Path();
            path.moveTo(x + sign * start, y);
            path.lineTo(x + sign * end, y);
            gesture.addStroke(new GestureDescription.StrokeDescription(path, 0, 350));
        }
        dispatchGesture(gesture.build(), null, null);
    }

    private void key(String key) {
        switch (key) {
            case "back": performGlobalAction(GLOBAL_ACTION_BACK); break;
            case "home": performGlobalAction(GLOBAL_ACTION_HOME); break;
            case "recents": performGlobalAction(GLOBAL_ACTION_RECENTS); break;
            case "notifications": performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); break;
            case "quick": performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS); break;
            case "power": performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); break;
            case "lock": if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); break;
            case "screenshot": if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT); break;
            case "volume-up":
            case "volume-down":
                getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    "volume-up".equals(key) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                break;
            default: break;
        }
    }

    private void text(String value) {
        if (value.length() > 2000) return;
        AccessibilityNodeInfo focus = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focus == null) return;
        if (value.equals("\n")) {
            if (Build.VERSION.SDK_INT >= 30) focus.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
            return;
        }
        if (value.equals("\b")) {
            CharSequence now = focus.getText();
            if (now != null && now.length() > 0 && !focus.isShowingHintText()) setText(focus, now.subSequence(0, now.length() - 1));
            return;
        }
        if (focus.isPassword() || focus.getText() == null || focus.isShowingHintText()) {
            // Password fields hide their text; paste appends at the cursor without reading it.
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("", value));
            focus.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            if (Build.VERSION.SDK_INT >= 28) getSystemService(ClipboardManager.class).clearPrimaryClip();
            return;
        }
        setText(focus, focus.getText().toString() + value);
    }

    private static void setText(AccessibilityNodeInfo node, CharSequence value) {
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
    }
}
