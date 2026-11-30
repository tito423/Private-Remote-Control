package app.privateserver.probe;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class PointerProbe extends Instrumentation {
    private static final String[] MODES = {"لمس","ماوس","الاتنين"};
    private UiAutomation ui;
    private Activity activity;
    private Bundle arguments;
    private String address;
    private int left, top, width, height;
    private long down;
    private final StringBuilder result = new StringBuilder();

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        arguments = args;
        start();
    }

    @Override public void onStart() {
        Bundle output = new Bundle();
        int code = Activity.RESULT_CANCELED;
        try {
            ui = getUiAutomation();
            address = arguments.getString("address");
            need("http://127.0.0.1:24873".equals(address),"Use the isolated QA fixture");
            JSONObject setup = json("/qa/setup");
            left = setup.getInt("left"); top = setup.getInt("top");
            width = setup.getInt("width"); height = setup.getInt("height");
            Context target = getTargetContext();
            Class<?> keys = target.getClassLoader().loadClass("app.privateserver.mobile.DesktopKeys");
            Method put = keys.getDeclaredMethod("put",Context.class,String.class,String.class);
            put.setAccessible(true);
            put.invoke(null,target,address,setup.getString("key"));
            ui.setRotation(UiAutomation.ROTATION_FREEZE_0);
            openDesktop();
            for (double zoom : new double[]{1,2.5}) {
                if (zoom > 1) {
                    mode(0);
                    Rect bounds = viewport();
                    json("/qa/check");
                    pinch(bounds.centerX(),bounds.centerY());
                    operations();
                    tap(find("العرض",false));
                    find("العرض · 250%",false);
                    ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
                }
                for (int i = 0; i < MODES.length; i++) measure(i,zoom);
            }
            gestures();
            mode(2);
            runOnMainSync(activity::finish);
            SystemClock.sleep(1000);
            openDesktop();
            find("التحكم: الاتنين",false);
            takePicker("portrait");
            ui.setRotation(UiAutomation.ROTATION_FREEZE_90);
            long limit = SystemClock.uptimeMillis() + 7000;
            while (viewport().width() < viewport().height() && SystemClock.uptimeMillis() < limit) SystemClock.sleep(100);
            need(viewport().width() > viewport().height(),"Expected landscape");
            takePicker("landscape");
            output.putString("stream",result.toString());
            code = Activity.RESULT_OK;
        } catch (Throwable error) {
            output.putString("stream",result + "\n" + android.util.Log.getStackTraceString(error));
        } finally {
            if (activity != null) runOnMainSync(activity::finish);
            if (ui != null) ui.setRotation(UiAutomation.ROTATION_UNFREEZE);
            finish(code,output);
        }
    }

    private void openDesktop() throws Exception {
        Context target = getTargetContext();
        Intent intent = new Intent().setClassName(target,"app.privateserver.mobile.DesktopActivity");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("address",address);
        activity = startActivitySync(intent);
        find("الشاشة متصلة",false);
        SystemClock.sleep(350);
    }

    private Rect viewport() { return bounds(find("سطح مكتب ويندوز",true)); }

    private void measure(int mode,double zoom) throws Exception {
        Rect view = viewport();
        // Compare with a separate transform derived from viewport and source geometry.
        double captureScale = Math.min(1,Math.min(1200.0 / width,900.0 / height));
        int imageWidth = (int)(width * captureScale), imageHeight = (int)(height * captureScale);
        double scale = zoom * Math.min(view.width() / (double)imageWidth,view.height() / (double)imageHeight);
        double displayedWidth = imageWidth * scale, displayedHeight = imageHeight * scale;
        double startX = view.exactCenterX() - displayedWidth / 2;
        double startY = view.exactCenterY() - displayedHeight / 2;
        mode(2);
        float anchorX = (float)(startX + (width / 2 + .5) * displayedWidth / width);
        float anchorY = (float)(startY + (height / 2 + .5) * displayedHeight / height);
        begin(anchorX,anchorY);
        event(MotionEvent.ACTION_CANCEL,anchorX,anchorY);
        SystemClock.sleep(180);
        JSONObject baseline = json("/qa/check");
        need(baseline.getInt("x") == left + width / 2 && baseline.getInt("y") == top + height / 2,"Wrong initial hotspot");
        mode(mode);
        float x = view.centerX() - 73, y = view.centerY() - 47;
        float dx = 137.375f, dy = 63.625f;
        if (mode == 0) tap(x+dx,y+dy);
        else swipe(x,y,dx,dy);
        SystemClock.sleep(420);
        JSONObject actual = json("/qa/check");
        int expectedX = mode == 1 ? baseline.getInt("x") + (int)Math.round(dx * width / displayedWidth)
            : left + (int)Math.round((x + dx - startX) * width / displayedWidth - .5);
        int expectedY = mode == 1 ? baseline.getInt("y") + (int)Math.round(dy * height / displayedHeight)
            : top + (int)Math.round((y + dy - startY) * height / displayedHeight - .5);
        int errorX = Math.abs(actual.getInt("x") - expectedX), errorY = Math.abs(actual.getInt("y") - expectedY);
        result.append(String.format(java.util.Locale.ROOT,"%s %.1fx expected (%d,%d) actual (%d,%d) error (%d,%d) px\n",
            MODES[mode],zoom,expectedX,expectedY,actual.getInt("x"),actual.getInt("y"),errorX,errorY));
        need(Math.hypot(errorX,errorY) <= 1,"Windows pixel error exceeds target");
        assertOperations(actual,mode == 0 ? new String[]{"left-down","left-up"} : new String[]{});
    }

    private void gestures() throws Exception {
        Rect view = viewport();
        float x = view.centerX(), y = view.centerY();
        for (int i = 0; i < MODES.length; i++) {
            mode(i);
            json("/qa/check");
            tap(x,y); operations("left-down","left-up");
            if (i == 1) {
                twoFingers(x,y,0); operations("right-down","right-up");
                twoFingers(x,y,170); operations("wheel", "wheel");
            } else {
                begin(x,y);
                SystemClock.sleep(515);
                event(MotionEvent.ACTION_UP,x,y);
                operations("right-down","right-up");
            }
            if (i == 0) {
                twoFingers(x,y,0); operations("right-down","right-up");
                tap(x,y);
                SystemClock.sleep(80);
                tap(x,y);
                operations("left-down","left-up","left-down","left-up");
            }
            tap(x,y);
            SystemClock.sleep(80);
            swipe(x,y,110,55);
            operations("left-down","left-up");
            begin(x-90,y);
            event(MotionEvent.ACTION_POINTER_DOWN | 1 << 8,x-90,y,x+90,y);
            event(MotionEvent.ACTION_MOVE,x-170,y,x+10,y);
            event(MotionEvent.ACTION_POINTER_UP | 1 << 8,x-170,y,x+10,y);
            event(MotionEvent.ACTION_UP,x-170,y);
            operations();
            begin(x-90,y);
            event(MotionEvent.ACTION_POINTER_DOWN | 1 << 8,x-90,y,x+90,y);
            event(MotionEvent.ACTION_POINTER_DOWN | 2 << 8,x-90,y,x+90,y,x,y);
            event(MotionEvent.ACTION_MOVE,x-90,y+100,x+90,y+100,x,y+100);
            event(MotionEvent.ACTION_POINTER_UP | 2 << 8,x-90,y+100,x+90,y+100,x,y+100);
            event(MotionEvent.ACTION_POINTER_UP | 1 << 8,x-90,y+100,x+90,y+100);
            event(MotionEvent.ACTION_UP,x-90,y+100);
            operations("wheel");
        }
        tap(find("العرض",false));
        tap(find("عرض بس",false));
        json("/qa/check");
        swipe(x,y,110,55);
        operations();
        find("التحكم: الاتنين",false);
        tap(find("العرض",false));
        tap(find("تشغيل التحكم",false));
        tap(find("العرض",false));
        tap(find("ملء الشاشة",false));
        find("التحكم: الاتنين",false);
        tap(find("إظهار الأدوات",false));
        result.append("Single taps, right clicks, double-tap drags, pan, wheel, view-only, and fullscreen passed.\n");
    }

    private void twoFingers(float x,float y,float delta) {
        begin(x-90,y);
        event(MotionEvent.ACTION_POINTER_DOWN | 1 << 8,x-90,y,x+90,y);
        if (delta != 0) {
            event(MotionEvent.ACTION_MOVE,x-90,y+delta/2,x+90,y+delta/2);
            event(MotionEvent.ACTION_MOVE,x-90,y+delta,x+90,y+delta);
        }
        event(MotionEvent.ACTION_POINTER_UP | 1 << 8,x-90,y+delta,x+90,y+delta);
        event(MotionEvent.ACTION_UP,x-90,y+delta);
    }

    private void pinch(float x,float y) {
        begin(x-100,y);
        event(MotionEvent.ACTION_POINTER_DOWN | 1 << 8,x-100,y,x+100,y);
        event(MotionEvent.ACTION_MOVE,x-250,y,x+250,y);
        event(MotionEvent.ACTION_POINTER_UP | 1 << 8,x-250,y,x+250,y);
        event(MotionEvent.ACTION_UP,x-250,y);
    }

    private void operations(String... expected) throws Exception {
        SystemClock.sleep(390);
        assertOperations(json("/qa/check"),expected);
    }

    private void assertOperations(JSONObject sample,String... expected) throws Exception {
        JSONArray events = sample.getJSONArray("events");
        List<String> actual = new ArrayList<>();
        for (int i = 0; i < events.length(); i++) {
            String operation = events.getString(i);
            if (!operation.equals("move")) actual.add(operation);
        }
        need(actual.equals(Arrays.asList(expected)),"Expected " + Arrays.toString(expected) + ", got " + actual);
    }

    private void mode(int index) {
        for (String option : MODES) {
            AccessibilityNodeInfo picker = search(ui.getRootInActiveWindow(),"التحكم: " + option,false);
            if (picker != null) {
                if (option.equals(MODES[index])) return;
                tap(picker);
                tap(find(MODES[index],false));
                find("التحكم: " + MODES[index],false);
                return;
            }
        }
        throw new AssertionError("Mode picker missing");
    }

    private void takePicker(String orientation) throws Exception {
        tap(find("التحكم: الاتنين",false));
        find("اختار طريقة التحكم",false);
        for (String option : MODES) find(option,false);
        SystemClock.sleep(300);
        Bitmap screenshot = ui.takeScreenshot();
        need(screenshot != null,"Screenshot failed");
        HttpURLConnection connection = open("/qa/screenshot/" + orientation);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        try (java.io.OutputStream out = connection.getOutputStream()) { screenshot.compress(Bitmap.CompressFormat.PNG,100,out); }
        need(connection.getResponseCode() == 200,"Could not save screenshot");
        connection.disconnect();
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
    }

    private AccessibilityNodeInfo find(String value,boolean description) {
        long limit = SystemClock.uptimeMillis() + 8500;
        do {
            AccessibilityNodeInfo match = search(ui.getRootInActiveWindow(),value,description);
            if (match != null) return match;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < limit);
        throw new AssertionError("UI text missing: " + value);
    }

    private AccessibilityNodeInfo search(AccessibilityNodeInfo node,String value,boolean description) {
        if (node == null) return null;
        CharSequence label = description ? node.getContentDescription() : node.getText();
        if (label != null && (value.equals(label.toString())
                || value.equals("الشاشة متصلة") && label.toString().startsWith(value))) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = search(node.getChild(i),value,description);
            if (found != null) return found;
        }
        return null;
    }

    private void tap(AccessibilityNodeInfo node) {
        Rect box = bounds(node);
        tap(box.exactCenterX(),box.exactCenterY());
    }

    private Rect bounds(AccessibilityNodeInfo node) {
        Rect box = new Rect(); node.getBoundsInScreen(box); return box;
    }

    private void tap(float x,float y) { begin(x,y); event(MotionEvent.ACTION_UP,x,y); }

    private void swipe(float x,float y,float dx,float dy) {
        begin(x,y);
        for (int i = 1; i <= 10; i++) event(MotionEvent.ACTION_MOVE,x + dx * i / 12,y + dy * i / 12);
        event(MotionEvent.ACTION_UP,x+dx,y+dy);
    }

    private void begin(float x,float y) {
        down = SystemClock.uptimeMillis();
        event(MotionEvent.ACTION_DOWN,x,y);
    }

    private void event(int action,float... positions) {
        int count = positions.length / 2;
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = positions[2*i]; coords[i].y = positions[2*i+1];
            coords[i].pressure = coords[i].size = 1;
        }
        MotionEvent event = MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,count,properties,coords,
            0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        try { need(ui.injectInputEvent(event,true),"Synthetic input rejected"); }
        finally { event.recycle(); }
    }

    private HttpURLConnection open(String route) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)new URL(address + route).openConnection();
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(4000);
        return connection;
    }

    private JSONObject json(String route) throws Exception {
        HttpURLConnection connection = open(route);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (InputStream stream = connection.getInputStream()) {
            byte[] buffer = new byte[1024];
            for (int count; (count = stream.read(buffer)) != -1;) result.write(buffer,0,count);
        } finally { connection.disconnect(); }
        return new JSONObject(new String(result.toByteArray(),StandardCharsets.UTF_8));
    }

    private static void need(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
    }
}
