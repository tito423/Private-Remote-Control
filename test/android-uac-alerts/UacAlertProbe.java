package app.privateserver.probe;

import android.app.*;
import android.content.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

/**
 * Hands the app's alert service the replies a laptop would send and reads back the notifications it
 * posts. No laptop is involved: the picture download always fails, which is the case under test.
 * Run it with run-android-probe.ps1.
 */
public final class UacAlertProbe extends Instrumentation {
    private static final String LAPTOP = "https://probe.invalid-tailnet.ts.net:10000";
    private static final int ALERT_ID = 6742;
    private final StringBuilder report = new StringBuilder();
    private NotificationManager notifications;
    private Object poll;
    private Method showAlerts;
    private boolean failed;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        try {
            prepare();
            check("buttons without the picture", this::buttonsWithoutPicture);
            check("late buttons pop up again", this::lateButtonsPopUpAgain);
            check("a repeated reply stays quiet", this::repeatedReplyIsQuiet);
            check("the alert closes with the prompt", this::closesWithPrompt);
        } catch (Throwable error) {
            failed = true;
            report.append(android.util.Log.getStackTraceString(error));
        }
        Bundle result = new Bundle();
        result.putString("stream", report.toString());
        finish(failed ? Activity.RESULT_CANCELED : Activity.RESULT_OK, result);
    }

    private void prepare() throws Exception {
        Context app = getTargetContext().getApplicationContext();
        notifications = app.getSystemService(NotificationManager.class);
        JSONArray laptops = new JSONArray().put(new JSONObject().put("name", "Probe laptop").put("address", LAPTOP));
        app.getSharedPreferences("app-settings", Context.MODE_PRIVATE).edit().putString("laptops", laptops.toString()).commit();
        ClassLoader loader = app.getClassLoader();
        for (String owner : new String[]{"AppSettings", "DeviceAuth"}) {
            Method init = loader.loadClass("app.privateserver.mobile." + owner).getDeclaredMethod("init", Context.class);
            init.setAccessible(true);
            init.invoke(null, app);
        }
        Class<?> type = loader.loadClass("app.privateserver.mobile.UacAlerts");
        Service service = (Service) type.getConstructor().newInstance();
        Method attach = ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
        attach.setAccessible(true);
        attach.invoke(service, app);
        Method channels = type.getDeclaredMethod("updateChannels");
        channels.setAccessible(true);
        channels.invoke(service);
        Class<?> pollType = loader.loadClass(type.getName() + "$UacPoll");
        Constructor<?> create = pollType.getDeclaredConstructor(type, String.class);
        create.setAccessible(true);
        poll = create.newInstance(service, LAPTOP); // Its own polling stops at once: this laptop is not paired.
        showAlerts = pollType.getDeclaredMethod("showAlerts", JSONArray.class);
        showAlerts.setAccessible(true);
    }

    private void buttonsWithoutPicture() throws Exception {
        String id = id('a');
        reply(prompt(id, true));
        requireButtons(alert(id));
        require(popsUp(alert(id)), "a new prompt must pop up");
    }

    private void lateButtonsPopUpAgain() throws Exception {
        String id = id('b');
        reply(prompt(id, false));
        require(alert(id).actions == null, "no buttons before the laptop has read the prompt");
        reply(prompt(id, true));
        requireButtons(alert(id));
        require(popsUp(alert(id)), "the alert must pop up again when its buttons arrive");
    }

    private void repeatedReplyIsQuiet() throws Exception {
        String id = id('c');
        reply(prompt(id, true));
        long posted = find(id).getPostTime();
        SystemClock.sleep(50);
        reply(prompt(id, true));
        require(find(id).getPostTime() == posted, "the same reply must not post the alert again");
    }

    private void closesWithPrompt() throws Exception {
        reply(prompt(id('d'), true));
        reply();
        require(find(id('d')) == null, "the alert must close when the prompt does");
    }

    private void reply(JSONObject... prompts) throws Exception {
        showAlerts.invoke(poll, new JSONArray(Arrays.asList(prompts)));
        SystemClock.sleep(400);
    }

    private static JSONObject prompt(String id, boolean ready) throws JSONException {
        return new JSONObject().put("id", id)
            .put("program", ready ? "Probe program" : JSONObject.NULL)
            .put("publisher", ready ? "Probe publisher" : JSONObject.NULL)
            .put("image", ready ? "/api/desktop/uac-alerts/image?id=" + id : JSONObject.NULL);
    }

    private static String id(char digit) {
        char[] id = new char[32];
        Arrays.fill(id, digit);
        return new String(id);
    }

    private StatusBarNotification find(String id) {
        for (StatusBarNotification item : notifications.getActiveNotifications()) {
            if (item.getId() == ALERT_ID && (LAPTOP + "/" + id).equals(item.getTag())) return item;
        }
        return null;
    }

    private Notification alert(String id) {
        StatusBarNotification item = find(id);
        require(item != null, "the alert was not posted");
        return item.getNotification();
    }

    private static boolean popsUp(Notification alert) { return (alert.flags & Notification.FLAG_ONLY_ALERT_ONCE) == 0; }

    private static void requireButtons(Notification alert) {
        int count = alert.actions == null ? 0 : alert.actions.length;
        require(count == 2, "expected Yes and No, got " + count + " buttons");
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
