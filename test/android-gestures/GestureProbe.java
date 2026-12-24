package app.privateserver.probe;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/**
 * Feeds touches to the app's own remote-screen view and reads the input it would send to Windows.
 * No server is involved. Run it with run-android-probe.ps1.
 */
public final class GestureProbe extends Instrumentation {
    private Activity host;
    private Object desktop;
    private View screen;
    private Class<?> type;
    private ArrayDeque<JSONObject> queue;
    private final List<JSONObject> events = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private final List<String> lostTaps = new ArrayList<>();
    private float w, h, dip;
    private long down;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        try {
            Intent launch = new Intent().setClassName(getTargetContext(), "app.privateserver.mobile.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host = startActivitySync(launch);
            ClassLoader app = getTargetContext().getClassLoader();
            main(() -> {
                Class<?> activity = app.loadClass("app.privateserver.mobile.DesktopActivity");
                desktop = activity.getConstructor().newInstance();
                Method attach = activity.getSuperclass().getDeclaredMethod("attachBaseContext", Context.class);
                attach.setAccessible(true);
                attach.invoke(desktop, host);
                type = app.loadClass(activity.getName() + "$ScreenView");
                Constructor<?> ctor = type.getDeclaredConstructor(activity, Context.class);
                ctor.setAccessible(true);
                screen = (View) ctor.newInstance(desktop, host);
                Field pending = field(activity, "events");
                queue = (ArrayDeque<JSONObject>) pending.get(desktop);
                field(activity, "sending").set(desktop, true);
                field(activity, "session").set(desktop, "fixture");
                invoke("setFrame", new Class<?>[]{Bitmap.class}, Bitmap.createBitmap(2, 2, Bitmap.Config.RGB_565));
                host.setContentView(screen);
            });
            waitForIdleSync();
            for (int orientation : new int[]{0, 1}) {
                // Sized by hand: rotating would recreate the host activity and drop this view.
                main(() -> {
                    int width = host.getWindow().getDecorView().getWidth(), height = host.getWindow().getDecorView().getHeight();
                    screen.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                        orientation == 0 ? width : height, orientation == 0 ? height : width));
                });
                SystemClock.sleep(500);
                waitForIdleSync();
                main(() -> {
                    w = screen.getWidth();
                    h = screen.getHeight();
                    dip = screen.getResources().getDisplayMetrics().density;
                    require(orientation == 0 ? h > w : w > h, "viewport orientation " + w + "x" + h);
                    Bitmap frame = Bitmap.createBitmap((int)w, (int)h, Bitmap.Config.RGB_565);
                    invoke("setFrame", new Class<?>[]{Bitmap.class}, frame);
                });
                checkImperfectTaps();
                checkGestures();
                report.append(orientation == 0 ? "Portrait" : "Landscape").append(" ").append((int)w)
                    .append("x").append((int)h).append(" passed.\n");
            }
            if (lostTaps.isEmpty()) code = Activity.RESULT_OK;
        } catch (Throwable err) {
            report.append(android.util.Log.getStackTraceString(err));
        } finally {
            for (String tap : lostTaps) report.append("LOST CLICK: ").append(tap).append("\n");
            if (host != null) runOnMainSync(host::finish);
            result.putString("stream", report.toString());
            finish(code, result);
        }
    }

    /** Real fingers roll, and the next touch often comes early. Each tap must stay one click where it landed. */
    private void checkImperfectTaps() throws Throwable {
        float x = w * .42f, y = h * .48f;
        float slop = ViewConfiguration.get(host).getScaledTouchSlop();
        for (String mode : new String[]{"TOUCH", "MOUSE", "BOTH"}) {
            boolean touchpad = mode.equals("MOUSE");
            double target = touchpad ? .5 : x / w;
            float roll = slop * (touchpad ? .8f : 1.5f); // The touchpad keeps short, fast cursor moves.

            reset(mode, 1);
            begin(x, y);
            event(MotionEvent.ACTION_MOVE, x + roll / 2, y);
            event(MotionEvent.ACTION_MOVE, x + roll, y);
            event(MotionEvent.ACTION_UP, x + roll, y);
            waitForTap();
            checkClick(mode + " rolling finger", target);

            reset(mode, 1);
            tap(x, y);
            SystemClock.sleep(40);
            two(x, y, 36 * dip, 0, 1);
            waitForTap();
            checkClick(mode + " tap, then two fingers", target);

            reset(mode, 1);
            tap(x, y);
            main(() -> invoke("cancelGesture", new Class<?>[]{}));
            waitForTap();
            checkClick(mode + " tap, then the layout changes", target);

            reset(mode, 1);
            tap(x, y);
            main(() -> {
                Object frame = field(type, "frame").get(screen);
                invoke("setFrame", new Class<?>[]{Bitmap.class}, (Object) null);
                invoke("setFrame", new Class<?>[]{Bitmap.class}, frame);
                queue.clear();
            });
            waitForTap();
            require(events().isEmpty(), mode + " a late click must not land on a new screen");
        }
    }

    private void checkClick(String name, double target) throws Throwable {
        List<String> clicks = new ArrayList<>();
        double position = target;
        boolean released = false;
        for (JSONObject event : events()) {
            String op = event.optString("op");
            if (op.equals("move")) { if (!released) position = event.optDouble("x"); }
            else clicks.add(op);
            released |= op.equals("left-up");
        }
        boolean clicked = clicks.equals(Arrays.asList("left-down", "left-up"));
        boolean inPlace = Math.abs(position - target) < .0015;
        if (clicked && inPlace) return;
        lostTaps.add(name + (clicked ? "" : " sent " + clicks) + (inPlace ? "" : " moved " + Math.round((position - target) * w) + " px"));
    }

    private void checkGestures() throws Throwable {
        float x = w * .42f, y = h * .48f;
        reset("TOUCH", 1);
        tap(x, y);
        waitForTap();
        requireOps("left-down", "left-up");
        requireNear(events.get(0).optDouble("x"), x / w, .004, "absolute tap");

        reset("TOUCH", 1);
        begin(x, y);
        event(MotionEvent.ACTION_MOVE, x + dip, y);
        SystemClock.sleep(320);
        requireOps();
        SystemClock.sleep(180);
        event(MotionEvent.ACTION_UP, x + dip, y);
        requireOps("right-down", "right-up");

        reset("TOUCH", 1);
        tap(x, y);
        SystemClock.sleep(70);
        tap(x + dip, y);
        waitForTap();
        requireOps("left-down", "left-up", "left-down", "left-up");

        reset("TOUCH", 1);
        tap(x, y);
        SystemClock.sleep(70);
        begin(x, y);
        event(MotionEvent.ACTION_MOVE, x + 46 * dip, y + 12 * dip);
        event(MotionEvent.ACTION_MOVE, x + 75 * dip, y + 20 * dip);
        event(MotionEvent.ACTION_UP, x + 75 * dip, y + 20 * dip);
        requireOps("left-down", "left-up");
        require(events.size() >= 4, "drag transports position while held");

        reset("TOUCH", 1);
        tap(x, y);
        SystemClock.sleep(70);
        begin(x, y);
        event(MotionEvent.ACTION_MOVE, x + 46 * dip, y + 12 * dip);
        event(MotionEvent.ACTION_CANCEL, x + 46 * dip, y + 12 * dip);
        requireOps("left-down", "left-up");

        reset("TOUCH", 1);
        two(x, y, 0, 0, 1);
        requireOps("right-down", "right-up");
        requireNear(events.get(0).optDouble("x"), (x + 30 * dip) / w, .004, "two-finger centroid");

        reset("TOUCH", 1);
        begin(x, y);
        event(MotionEvent.ACTION_MOVE, x + 72 * dip, y + 73 * dip);
        SystemClock.sleep(100);
        event(MotionEvent.ACTION_UP, x + 72 * dip, y + 73 * dip);
        requireOps("wheel");
        require(events.get(1).optInt("delta") > 0 && events.get(1).optInt("deltaX") < 0, "diagonal natural scroll");
        requireNear(events.get(0).optDouble("x"), (x + 72 * dip) / w, .004, "wheel target x");
        requireNear(events.get(0).optDouble("y"), (y + 73 * dip) / h, .004, "wheel target y");

        reset("TOUCH", 1);
        quickSwipe(x, y, 0, -120 * dip);
        events();
        // Wheel steps are whole numbers, too coarse to show the decay, so compare the speed itself.
        SystemClock.sleep(130);
        float early = Math.abs((float) value("flingY"));
        require(wheelDistance(events()) > 0, "fling scrolls after release");
        SystemClock.sleep(130);
        float late = Math.abs((float) value("flingY"));
        require(wheelDistance(events()) > 0, "fling keeps scrolling");
        require(early > late && late > 0, "fling decays: " + early + " then " + late);
        begin(x, y);
        events();
        SystemClock.sleep(220);
        requireOps();
        event(MotionEvent.ACTION_CANCEL, x, y);

        reset("TOUCH", 2);
        float centerLeft = rect().left;
        begin(w * .19f, y);
        event(MotionEvent.ACTION_MOVE, w * .50f, y);
        requireNear(rect().left - centerLeft, w * .31f, 1.2, "pan first");
        requireOps();
        event(MotionEvent.ACTION_MOVE, w * .91f, y);
        requireNear(rect().left, 0, 1.2, "viewport stops at its edge");
        events();
        require(events.size() == 2 && events.get(1).optInt("deltaX") < 0 && events.get(1).optInt("delta") == 0,
            "edge sends only residual horizontal scroll " + events);
        event(MotionEvent.ACTION_CANCEL, w * .91f, y);

        reset("TOUCH", 2);
        centerLeft = rect().left;
        two(x, y, 36 * dip, 40 * dip, 1);
        require(rect().left > centerLeft, "two-finger panning moves viewport");
        requireOps();
        reset("TOUCH", 1);
        two(x, y, 0, 0, 1.8f);
        requireNear(((Number) value("zoom")).floatValue(), 1.8, .04, "pinch zoom");
        requireOps();

        reset("MOUSE", 2);
        centerLeft = rect().left;
        begin(w * .28f, y);
        event(MotionEvent.ACTION_MOVE, w * .94f, y);
        event(MotionEvent.ACTION_UP, w * .94f, y);
        requireOps();
        require(events.size() > 0 && rect().left < centerLeft, "touchpad cursor follow");
        two(x, y, 0, 80 * dip, 1);
        events();
        require(wheelDistance(events) > 0 && events.stream().noneMatch(e -> e.has("deltaX")), "legacy vertical touchpad wheel");

        reset("BOTH", 1);
        quickSwipe(x, y, 46 * dip, 20 * dip);
        requireOps();
        require(!events.isEmpty(), "mixed mode pointer");
        reset("TOUCH", 1);
        main(() -> field(desktop.getClass(), "viewOnly").set(desktop, true));
        quickSwipe(x, y, 30 * dip, -84 * dip);
        tap(x, y);
        waitForTap();
        require(events().isEmpty(), "view only input");
        main(() -> field(desktop.getClass(), "viewOnly").set(desktop, false));
    }

    private void reset(String mode, float zoom) throws Throwable {
        main(() -> {
            invoke("cancelGesture", new Class<?>[]{});
            invoke("fit", new Class<?>[]{});
            invoke("seedCursor", new Class<?>[]{int.class, int.class, int.class, int.class},
                (int)w / 2, (int)h / 2, (int)w, (int)h);
            Field pointer = field(desktop.getClass(), "pointerMode");
            for (Object value : pointer.getType().getEnumConstants()) {
                if (value.toString().equals(mode)) pointer.set(desktop, value);
            }
            invoke("zoomBy", new Class<?>[]{float.class}, zoom);
            queue.clear();
        });
    }
    private void tap(float x, float y) throws Throwable { begin(x, y); event(MotionEvent.ACTION_UP, x, y); }
    private void waitForTap() { SystemClock.sleep(ViewConfiguration.getDoubleTapTimeout() + 55); }
    private void quickSwipe(float x, float y, float dx, float dy) throws Throwable {
        begin(x, y);
        for (int i = 1; i <= 8; i++) {
            SystemClock.sleep(10);
            event(MotionEvent.ACTION_MOVE, x + dx * i / 8, y + dy * i / 8);
        }
        event(MotionEvent.ACTION_UP, x + dx, y + dy);
    }
    private void two(float x, float y, float dx, float dy, float scale) throws Throwable {
        float span = 30 * dip, center = x + span;
        begin(x, y);
        event(MotionEvent.ACTION_POINTER_DOWN | 1 << 8, x, y, x + 2 * span, y);
        float first = center + dx - span * scale, second = center + dx + span * scale;
        if (dx != 0 || dy != 0 || scale != 1) event(MotionEvent.ACTION_MOVE, first, y + dy, second, y + dy);
        event(MotionEvent.ACTION_POINTER_UP | 1 << 8, first, y + dy, second, y + dy);
        event(MotionEvent.ACTION_UP, first, y + dy);
    }
    private void begin(float x, float y) throws Throwable {
        down = SystemClock.uptimeMillis();
        event(MotionEvent.ACTION_DOWN, x, y);
    }
    private void event(int action, float... points) throws Throwable {
        main(() -> {
            int count = points.length / 2;
            MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
            MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
            for (int i = 0; i < count; i++) {
                properties[i] = new MotionEvent.PointerProperties();
                properties[i].id = i;
                properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
                coords[i] = new MotionEvent.PointerCoords();
                coords[i].x = points[2 * i]; coords[i].y = points[2 * i + 1];
                coords[i].pressure = coords[i].size = 1;
            }
            MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, count,
                properties, coords, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
            try { require(screen.onTouchEvent(event), "gesture accepted " + action); }
            finally { event.recycle(); }
        });
    }
    private List<JSONObject> events() throws Throwable {
        main(() -> { events.clear(); events.addAll(queue); queue.clear(); });
        return events;
    }
    private void requireOps(String... expected) throws Throwable {
        List<String> actual = new ArrayList<>();
        for (JSONObject event : events()) {
            String op = event.optString("op");
            if (!op.equals("move")) actual.add(op);
        }
        require(actual.equals(Arrays.asList(expected)), "expected " + Arrays.toString(expected) + ", got " + actual);
    }
    private static int wheelDistance(List<JSONObject> events) {
        int sum = 0;
        for (JSONObject event : events) sum += Math.abs(event.optInt("delta")) + Math.abs(event.optInt("deltaX"));
        return sum;
    }
    private RectF rect() throws Throwable { return new RectF((RectF) value("frameRect")); }
    private Object value(String label) throws Throwable {
        AtomicReference<Object> result = new AtomicReference<>();
        main(() -> result.set(field(type, label).get(screen)));
        return result.get();
    }
    private void invoke(String name, Class<?>[] signature, Object... args) throws Exception {
        Method method = type.getDeclaredMethod(name, signature);
        method.setAccessible(true);
        method.invoke(screen, args);
    }
    private static Field field(Class<?> type, String label) throws Exception {
        Field field = type.getDeclaredField(label);
        field.setAccessible(true);
        return field;
    }
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static void requireNear(double actual, double expected, double tolerance, String message) {
        require(Math.abs(actual - expected) <= tolerance, message + " expected " + expected + ", got " + actual);
    }
    private interface Step { void run() throws Throwable; }
    private void main(Step step) throws Throwable {
        AtomicReference<Throwable> error = new AtomicReference<>();
        runOnMainSync(() -> { try { step.run(); } catch (Throwable err) { error.set(err); } });
        if (error.get() != null) throw error.get();
    }
}
