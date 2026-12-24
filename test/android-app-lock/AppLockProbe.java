package app.privateserver.probe;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.lang.reflect.*;

/**
 * Drives the app lock the way its owner would: locked start, password, pattern, wrong attempts.
 * Run it with run-android-probe.ps1. Screenshots stay on the emulator in /data/local/tmp.
 */
public final class AppLockProbe extends Instrumentation {
    private static final String APP = "app.privateserver.mobile.";
    private static final String PASSWORD = "probe-1448", CORNERS = "0124678";
    private final StringBuilder report = new StringBuilder();
    private Context app;
    private Class<?> lock;
    private Class<?> secret;
    private boolean failed;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        try {
            app = getTargetContext().getApplicationContext();
            lock = app.getClassLoader().loadClass(APP + "AppLock");
            secret = app.getClassLoader().loadClass(APP + "AppLock$Secret");
            check("the lock is off until a password is set", () -> require(!enabled(), "already on"));
            check("no secret is stored as typed", this::storesNoSecret);
            check("a locked app shows only the lock screen, and the password opens it", this::passwordOpens);
            check("the pattern opens it, and a wrong one does not", this::patternOpens);
            check("five wrong attempts pause even the right password", this::wrongAttemptsPause);
            check("turning the lock off opens the app", this::turnsOff);
        } catch (Throwable error) {
            failed = true;
            report.append(android.util.Log.getStackTraceString(error));
        }
        Bundle result = new Bundle();
        result.putString("stream", report.toString());
        finish(failed ? Activity.RESULT_CANCELED : Activity.RESULT_OK, result);
    }

    private Object call(String name, Class<?>[] types, Object... values) throws Exception {
        Method method = lock.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, values);
    }

    private Object kind(String name) throws Exception { return secret.getField(name).get(null); }
    private boolean enabled() throws Exception { return (boolean) call("enabled", new Class<?>[]{Context.class}, app); }
    private long delay() throws Exception { return (long) call("retryDelay", new Class<?>[]{Context.class}, app); }

    private void save(String kind, String value) throws Exception {
        call("save", new Class<?>[]{Context.class, secret, String.class}, app, kind(kind), value);
    }

    private boolean verify(String kind, String value) throws Exception {
        return (boolean) call("check", new Class<?>[]{Context.class, secret, String.class}, app, kind(kind), value);
    }

    private void relock() throws Exception {
        Field unlocked = lock.getDeclaredField("unlocked");
        unlocked.setAccessible(true);
        unlocked.set(null, false);
    }

    private void storesNoSecret() throws Exception {
        save("PASSWORD", PASSWORD);
        save("PATTERN", CORNERS);
        require(enabled(), "a password must turn the lock on");
        String stored = app.getSharedPreferences("app-lock", Context.MODE_PRIVATE).getAll().toString();
        require(!stored.contains(PASSWORD) && !stored.contains(CORNERS), "a secret is readable in storage");
        require(verify("PASSWORD", PASSWORD) && !verify("PASSWORD", PASSWORD + "x"), "wrong password decision");
        require(!verify("PATTERN", PASSWORD), "a password must not pass as a pattern");
        call("clearFailures", new Class<?>[]{Context.class}, app);
    }

    private Activity[] openLocked() throws Exception {
        relock();
        ActivityMonitor locks = addMonitor(APP + "AppLockActivity", null, false);
        Activity main = startActivitySync(new Intent().setClassName(app, APP + "MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Activity screen = locks.waitForActivityWithTimeout(5000);
        removeMonitor(locks);
        require(screen != null, "the lock screen did not open");
        waitForIdleSync();
        SystemClock.sleep(700);
        require(main.findViewById(android.R.id.content).getVisibility() == View.INVISIBLE, "the app is visible behind the lock");
        return new Activity[]{main, screen};
    }

    private void requireOpened(Activity[] pair) {
        SystemClock.sleep(2500);
        require(pair[1].isFinishing() || pair[1].isDestroyed(), "the lock screen stayed");
        require(pair[0].findViewById(android.R.id.content).getVisibility() == View.VISIBLE, "the app stayed hidden");
        runOnMainSync(pair[0]::finish);
        waitForIdleSync();
    }

    private void passwordOpens() throws Exception {
        Activity[] pair = openLocked();
        picture(pair[1], "prc-lock.png");
        enter(pair[1], "wrong-one");
        SystemClock.sleep(2000);
        require(!pair[1].isFinishing(), "a wrong password opened the app");
        enter(pair[1], PASSWORD);
        requireOpened(pair);
    }

    private void enter(Activity screen, String value) {
        runOnMainSync(() -> {
            EditText field = find(screen.getWindow().getDecorView(), EditText.class);
            field.setText(value);
            field.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        });
    }

    private void patternOpens() throws Exception {
        Activity[] pair = openLocked();
        draw(pair[1], 0, 1, 2, 5, 8);
        SystemClock.sleep(2000);
        require(!pair[1].isFinishing(), "a wrong pattern opened the app");
        // Straight lines 0-2, 2-6 and 6-8 pass over 1, 4 and 7.
        draw(pair[1], 0, 2, 6, 8);
        requireOpened(pair);
    }

    private void draw(Activity screen, int... dots) throws Exception {
        Class<?> type = app.getClassLoader().loadClass(APP + "PatternView");
        View view = find(screen.getWindow().getDecorView(), type.asSubclass(View.class));
        int[] corner = new int[2];
        runOnMainSync(() -> view.getLocationOnScreen(corner));
        float cell = view.getWidth() / 3f, x = 0, y = 0;
        long down = SystemClock.uptimeMillis();
        for (int index = 0; index < dots.length; index++) {
            float toX = corner[0] + (dots[index] % 3 + .5f) * cell, toY = corner[1] + (dots[index] / 3 + .5f) * cell;
            int steps = index == 0 ? 1 : 12;
            for (int step = 1; step <= steps; step++) {
                float atX = index == 0 ? toX : x + (toX - x) * step / steps, atY = index == 0 ? toY : y + (toY - y) * step / steps;
                pointer(down, index == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_MOVE, atX, atY);
            }
            x = toX; y = toY;
        }
        picture(screen, "prc-pattern.png");
        pointer(down, MotionEvent.ACTION_UP, x, y);
    }

    private void pointer(long down, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        sendPointerSync(event);
        event.recycle();
    }

    private void wrongAttemptsPause() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            require(delay() == 0, "paused too early");
            require(!verify(attempt % 2 == 0 ? "PASSWORD" : "PATTERN", "bad" + attempt), "a wrong secret passed");
        }
        long wait = delay();
        require(wait > 25_000 && wait <= 30_000, "unexpected pause: " + wait);
        require(!verify("PASSWORD", PASSWORD), "the pause must refuse the right password too");
        Activity[] pair = openLocked();
        picture(pair[1], "prc-wait.png");
        runOnMainSync(() -> { pair[1].finish(); pair[0].finish(); });
        call("clearFailures", new Class<?>[]{Context.class}, app);
        require(verify("PASSWORD", PASSWORD), "the right password must work after the pause");
    }

    private void turnsOff() throws Exception {
        call("disable", new Class<?>[]{Context.class}, app);
        relock();
        ActivityMonitor locks = addMonitor(APP + "AppLockActivity", null, false);
        Activity main = startActivitySync(new Intent().setClassName(app, APP + "MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        SystemClock.sleep(1000);
        require(locks.getHits() == 0, "the lock screen opened while the lock is off");
        require(main.findViewById(android.R.id.content).getVisibility() == View.VISIBLE, "the app is hidden");
        runOnMainSync(main::finish);
    }

    /** The lock screen forbids screenshots, so the probe lifts that for its own picture. */
    private void picture(Activity screen, String name) throws Exception {
        runOnMainSync(() -> screen.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE));
        SystemClock.sleep(500);
        try (InputStream done = new ParcelFileDescriptor.AutoCloseInputStream(
                getUiAutomation().executeShellCommand("screencap -p /data/local/tmp/" + name))) {
            while (done.read() >= 0) { }
        }
    }

    private static <T extends View> T find(View root, Class<T> type) {
        if (type.isInstance(root)) return type.cast(root);
        if (root instanceof ViewGroup) {
            for (int index = 0; index < ((ViewGroup) root).getChildCount(); index++) {
                T found = find(((ViewGroup) root).getChildAt(index), type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private interface Check { void run() throws Exception; }

    private void check(String name, Check body) {
        try {
            body.run();
            report.append("PASS: ").append(name).append("\n");
        } catch (Throwable error) {
            failed = true;
            Throwable cause = error instanceof InvocationTargetException ? error.getCause() : error;
            report.append("FAIL: ").append(name).append(" - ").append(cause).append("\n");
        }
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
