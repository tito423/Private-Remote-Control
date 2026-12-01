package app.privateserver.mobile;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Path;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONObject;


/**
 * Opt-in control of THIS phone by the owner's other paired phone (through the laptop relay).
 * Enabled by the owner in Android Settings → Accessibility; PhoneHostService only uses it while host mode is on.
 * Relays user-directed input only while the host has an approved screen-sharing session.
 */
public final class PhoneControlService extends AccessibilityService {
    private static volatile PhoneControlService current;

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

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}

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
        if (focus == null || focus.isPassword()) return;
        if (value.equals("\n")) {
            if (Build.VERSION.SDK_INT >= 30) focus.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
            return;
        }
        if (value.equals("\b")) {
            CharSequence now = focus.getText();
            if (now != null && now.length() > 0 && !focus.isShowingHintText()) setText(focus, now.subSequence(0, now.length() - 1));
            return;
        }
        if (focus.getText() == null || focus.isShowingHintText()) {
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
