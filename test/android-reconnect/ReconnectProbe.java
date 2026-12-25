package app.privateserver.probe;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.*;
import java.net.*;
import java.security.cert.Certificate;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/**
 * Presses Reconnect against a laptop that never answers, the way a frozen one behaves.
 * Run it with run-android-probe.ps1. Screenshots stay on the emulator in /data/local/tmp.
 */
public final class ReconnectProbe extends Instrumentation {
    private static final String APP = "app.privateserver.mobile.";
    private static final String LAPTOP = "https://probe.invalid-tailnet.ts.net:10000";
    private static final int TAPS = 8, TAP_ANSWER_MS = 2000, GIVE_UP_MS = 30_000;
    private final StringBuilder report = new StringBuilder();
    private Context app;
    private final FrozenLaptop laptop = new FrozenLaptop();
    private Activity screen;
    private boolean failed;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        try {
            app = getTargetContext().getApplicationContext();
            laptop.listen();
            saveLaptop();
            screen = open("MainActivity");
            check("the app says it is connecting and offers Reconnect meanwhile", this::homeShowsAttempt);
            check("every tap on the home screen starts a new attempt at once", this::everyTapCounts);
            check("Reconnect stays on every page", this::everyPageHasIt);
            check("a frozen laptop ends in an error with the button still there", this::homeGivesUp);
            runOnMainSync(screen::finish);
            allowDesktop();
            screen = open("DesktopActivity");
            check("the laptop screen offers Reconnect while it is connecting", this::desktopShowsAttempt);
            check("every tap on the laptop screen starts a new attempt at once", this::everyTapCounts);
            laptop.off = true;
            check("a laptop that is off still leaves the button", this::desktopKeepsButton);
            runOnMainSync(screen::finish);
        } catch (Throwable error) {
            failed = true;
            report.append(android.util.Log.getStackTraceString(error));
        }
        Bundle result = new Bundle();
        result.putString("stream", report.toString());
        finish(failed ? Activity.RESULT_CANCELED : Activity.RESULT_OK, result);
    }

    private void saveLaptop() throws Exception {
        JSONArray laptops = new JSONArray().put(new JSONObject().put("name", "Probe laptop").put("address", LAPTOP));
        app.getSharedPreferences("app-settings", Context.MODE_PRIVATE).edit()
            .putString("laptops", laptops.toString()).putString("current-laptop", LAPTOP).commit();
    }

    /** The laptop screen opens only with a saved key. */
    private void allowDesktop() throws Exception {
        Method put = app.getClassLoader().loadClass(APP + "DesktopKeys").getDeclaredMethod("put", Context.class, String.class, String.class);
        put.setAccessible(true);
        put.invoke(null, app, LAPTOP, "probe-key");
    }

    private Activity open(String name) {
        return startActivitySync(new Intent().setClassName(app, APP + name)
            .putExtra("address", LAPTOP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void homeShowsAttempt() throws Exception {
        waitFor(() -> visible(string("connecting_to_computer")) && button() != null, TAP_ANSWER_MS, "no connecting text or no button");
        picture("prc-home-connecting.png");
    }

    private void desktopShowsAttempt() throws Exception {
        waitFor(() -> visible(string("connecting_to_computer")) && button() != null, TAP_ANSWER_MS, "no connecting text or no button");
        picture("prc-desktop-connecting.png");
    }

    private void everyTapCounts() throws Exception {
        for (int tap = 1; tap <= TAPS; tap++) {
            int before = laptop.attempts.get();
            tap();
            int number = tap;
            waitFor(() -> laptop.attempts.get() > before, TAP_ANSWER_MS, "tap " + number + " started nothing");
        }
    }

    private void everyPageHasIt() throws Exception {
        for (String page : new String[]{"files", "jobs", "drive", "trash", "home"}) {
            Method go = screen.getClass().getDeclaredMethod("go", String.class);
            go.setAccessible(true);
            runOnMainSync(() -> {
                try { go.invoke(screen, page); } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
            });
            SystemClock.sleep(400);
            require(button() != null, "missing on " + page);
            picture("prc-page-" + page + ".png");
        }
    }

    private void homeGivesUp() throws Exception {
        waitFor(() -> !visible(string("connecting_to_computer")), GIVE_UP_MS, "it never gave up");
        require(button() != null, "the button disappeared after the error");
        require(visible(string("network_unavailable")), "no reason is shown");
        picture("prc-home-error.png");
    }

    private void desktopKeepsButton() throws Exception {
        tap();
        SystemClock.sleep(3000);
        require(button() != null, "the button disappeared");
        picture("prc-desktop-off.png");
    }

    private void tap() throws Exception {
        View target = button();
        require(target != null, "no Reconnect button");
        int[] corner = new int[2];
        runOnMainSync(() -> target.getLocationOnScreen(corner));
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action,
                corner[0] + target.getWidth() / 2f, corner[1] + target.getHeight() / 2f, 0);
            sendPointerSync(event);
            event.recycle();
        }
    }

    private String string(String name) {
        return screen.getString(app.getResources().getIdentifier(name, "string", app.getPackageName()));
    }

    private View button() {
        String caption = string("reconnect");
        return search(view -> view.isClickable() && (caption.contentEquals(orEmpty(view.getContentDescription()))
            || view instanceof TextView && caption.contentEquals(((TextView) view).getText())));
    }

    private boolean visible(String text) {
        return search(view -> view instanceof TextView && ((TextView) view).getText().toString().contains(text)) != null;
    }

    private static CharSequence orEmpty(CharSequence value) { return value == null ? "" : value; }

    private View search(java.util.function.Predicate<View> wanted) {
        View[] found = new View[1];
        runOnMainSync(() -> found[0] = search(screen.getWindow().getDecorView(), wanted));
        return found[0];
    }

    private static View search(View root, java.util.function.Predicate<View> wanted) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (wanted.test(root)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = search(group.getChildAt(index), wanted);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void waitFor(java.util.function.BooleanSupplier done, long limitMs, String message) {
        long end = SystemClock.uptimeMillis() + limitMs;
        while (!done.getAsBoolean()) {
            require(SystemClock.uptimeMillis() < end, message);
            SystemClock.sleep(50);
        }
    }

    private void picture(String name) throws IOException {
        SystemClock.sleep(300);
        try (InputStream done = new ParcelFileDescriptor.AutoCloseInputStream(
                getUiAutomation().executeShellCommand("screencap -p /data/local/tmp/" + name))) {
            while (done.read() >= 0) { }
        }
    }

    private interface Check { void run() throws Exception; }

    private void check(String name, Check body) {
        try {
            body.run();
            report.append("PASS: ").append(name).append("\n");
        } catch (Throwable error) {
            failed = true;
            report.append("FAIL: ").append(name).append(" - ").append(error).append("\n");
        }
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    /** Answers for the laptop address inside the app: each request waits out its own timeout, or is refused when off. */
    private static final class FrozenLaptop {
        final AtomicInteger attempts = new AtomicInteger();
        volatile boolean off;

        void listen() {
            URL.setURLStreamHandlerFactory(protocol -> !protocol.equals("https") ? null : new URLStreamHandler() {
                @Override protected URLConnection openConnection(URL url) { return new Request(url); }
                @Override protected URLConnection openConnection(URL url, java.net.Proxy proxy) { return new Request(url); }
                @Override protected int getDefaultPort() { return 443; }
            });
        }

        private final class Request extends HttpsURLConnection {
            Request(URL url) { super(url); }

            @Override public int getResponseCode() throws IOException {
                attempts.incrementAndGet();
                if (off) throw new ConnectException("the laptop is off");
                SystemClock.sleep(getReadTimeout());
                throw new SocketTimeoutException("the laptop is frozen");
            }

            @Override public void connect() { }
            @Override public void disconnect() { }
            @Override public boolean usingProxy() { return false; }
            @Override public String getCipherSuite() { return ""; }
            @Override public Certificate[] getLocalCertificates() { return null; }
            @Override public Certificate[] getServerCertificates() { return new Certificate[0]; }
        }
    }
}
