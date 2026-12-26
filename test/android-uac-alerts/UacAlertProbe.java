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
    private static final int MONITOR_ID = 6741;
    private Object poll;
    private Service service;
    private Method showAlerts;
    private boolean failed;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        try {
            prepare();
            check("buttons without the picture", this::buttonsWithoutPicture);
            check("late buttons pop up again", this::lateButtonsPopUpAgain);
            check("a repeated reply stays quiet", this::repeatedReplyIsQuiet);
            check("a locked laptop shows an alert without buttons", this::lockedLaptop);
            check("the alert closes with the prompt", this::closesWithPrompt);
            check("alerts come back after the phone restarts", this::comesBackAfterRestart);
            check("a swiped-away monitor comes back", this::monitorComesBack);
            check("the monitor says when the laptop went silent", this::monitorTellsTheTruth);
            check("the wake lock has a timeout and releases itself", this::wakeLockHasTimeout);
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
        service = (Service) type.getConstructor().newInstance();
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

    private void lockedLaptop() throws Exception {
        String id = id('e');
        reply(prompt(id, false).put("locked", true));
        String locked = alert(id).extras.getString(Notification.EXTRA_TEXT);
        require(alert(id).actions == null, "a locked laptop cannot be answered");
        require(popsUp(alert(id)), "a prompt on a locked laptop must pop up");
        reply(prompt(id, false).put("locked", false));
        require(!locked.equals(alert(id).extras.getString(Notification.EXTRA_TEXT)), "the alert must say the laptop is locked");
        reply(prompt(id, true).put("locked", false));
        requireButtons(alert(id));
        require(popsUp(alert(id)), "unlocking must bring the buttons to the owner's attention");
        reply(prompt(id, false).put("locked", true));
        require(alert(id).actions == null, "locking again must take the buttons away");
    }

    private void closesWithPrompt() throws Exception {
        reply(prompt(id('d'), true));
        reply();
        require(find(id('d')) == null, "the alert must close when the prompt does");
    }

    private void comesBackAfterRestart() throws Exception {
        Context app = getTargetContext().getApplicationContext();
        ClassLoader loader = app.getClassLoader();
        BroadcastReceiver receiver = (BroadcastReceiver) loader.loadClass("app.privateserver.mobile.UacAlerts$RestartReceiver")
            .getConstructor().newInstance();
        Intent restarted = new Intent(Intent.ACTION_BOOT_COMPLETED);
        receiver.onReceive(app, restarted);
        SystemClock.sleep(1000);
        require(!monitoring(), "a phone that is not paired has nothing to monitor");

        Class<?> auth = loader.loadClass("app.privateserver.mobile.DeviceAuth");
        Method prefs = auth.getDeclaredMethod("prefs"), key = auth.getDeclaredMethod("key", String.class);
        prefs.setAccessible(true);
        key.setAccessible(true);
        SharedPreferences pairing = (SharedPreferences) prefs.invoke(null);
        String laptop = (String) key.invoke(null, LAPTOP);
        pairing.edit().putString(laptop + "#id", "probe").putString(laptop + "#pin", "probe").putString(laptop + "#tls", "probe").commit();
        receiver.onReceive(app, restarted);
        SystemClock.sleep(2000);
        require(monitoring(), "the monitor did not start by itself");
    }

    private void monitorComesBack() throws Exception {
        Notification monitor = monitor();
        require(monitor.deleteIntent != null, "swiping the monitor away must be noticed");
        require((monitor.flags & Notification.FLAG_ONGOING_EVENT) != 0, "the monitor must be ongoing");
        monitor.deleteIntent.send();
        SystemClock.sleep(1500);
        require(monitoring(), "the monitor must survive being swiped away");
        monitor();
    }

    private void monitorTellsTheTruth() throws Exception {
        Method answered = service.getClass().getDeclaredMethod("laptopAnswered", String.class);
        answered.setAccessible(true);
        answered.invoke(service, LAPTOP);
        String connected = monitorText();
        Field contacts = service.getClass().getDeclaredField("lastContact");
        contacts.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String, Long> last = (Map<String, Long>) contacts.get(service);
        Method refresh = service.getClass().getDeclaredMethod("refreshMonitor");
        refresh.setAccessible(true);

        // Healthy long poll is not silent yet at 2 minutes (limit is WAIT + 60 s = 5 minutes).
        last.put(LAPTOP, System.currentTimeMillis() - 2 * 60_000L);
        refresh.invoke(service);
        String waiting = monitorText();
        require(state(connected).equals(state(waiting)), "a healthy waiting laptop must stay connected at 2 minutes");

        // A failing laptop turns silent after 60 seconds.
        Field pollsField = service.getClass().getDeclaredField("polls");
        pollsField.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String, Object> polls = (Map<String, Object>) pollsField.get(service);
        Object previousPoll = polls.put(LAPTOP, poll);
        Field loopField = poll.getClass().getDeclaredField("loop");
        loopField.setAccessible(true);
        Object loop = loopField.get(poll);
        Field failingField = loop.getClass().getDeclaredField("failing");
        failingField.setAccessible(true);
        failingField.setBoolean(loop, true);
        String failedSilent;
        try {
            last.put(LAPTOP, System.currentTimeMillis() - 65_000L);
            refresh.invoke(service);
            failedSilent = monitorText();
        } finally {
            failingField.setBoolean(loop, false);
            if (previousPoll == null) polls.remove(LAPTOP);
            else polls.put(LAPTOP, previousPoll);
        }

        // Healthy laptop turns silent once it passes WAIT + 60 s.
        last.put(LAPTOP, System.currentTimeMillis() - 6 * 60_000L);
        refresh.invoke(service);
        String silent = monitorText();
        report.append("connected: ").append(connected).append("\nsilent: ").append(silent).append('\n');
        require(connected.contains("Probe laptop") && silent.contains("Probe laptop"), "the monitor must name the laptop");
        require(!state(connected).equals(state(failedSilent)), "a failing laptop must look silent after 60 seconds");
        require(!state(connected).equals(state(silent)), "a silent laptop must not look connected");
    }

    private void wakeLockHasTimeout() throws Exception {
        for (Method method : service.getClass().getDeclaredMethods()) {
            require(!"stayAwake".equals(method.getName()), "permanent stayAwake wake lock must be removed");
        }
        Method pulse = service.getClass().getDeclaredMethod("pulseWakeLock");
        pulse.setAccessible(true);
        pulse.invoke(service);
        Field field = service.getClass().getDeclaredField("awake");
        field.setAccessible(true);
        PowerManager.WakeLock lock = (PowerManager.WakeLock) field.get(service);
        require(lock != null && lock.isHeld(), "pulseWakeLock must acquire the wake lock");
        long deadline = SystemClock.elapsedRealtime() + 10_500L;
        while (lock.isHeld() && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(250);
        }
        require(!lock.isHeld(), "wake lock must have a timeout and release itself");
    }

    private Notification monitor() {
        // Android may hold a new foreground notification back for ten seconds.
        for (int wait = 0; wait < 60; wait++) {
            for (StatusBarNotification shown : notifications.getActiveNotifications()) {
                if (shown.getId() == MONITOR_ID) return shown.getNotification();
            }
            SystemClock.sleep(200);
        }
        throw new AssertionError("the monitor is not shown");
    }

    private String monitorText() {
        SystemClock.sleep(500);
        return String.valueOf(monitor().extras.getCharSequence(Notification.EXTRA_TEXT));
    }

    /** What the monitor says before the laptop's name. The time after it differs whatever the state is. */
    private static String state(String text) { return text.substring(0, text.indexOf("Probe laptop")); }

    private boolean monitoring() {
        // Android may hold back the monitor's own notification for ten seconds, so ask for the service itself.
        ActivityManager manager = getTargetContext().getSystemService(ActivityManager.class);
        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(50)) {
            if (service.foreground && service.service.getClassName().equals("app.privateserver.mobile.UacAlerts")) return true;
        }
        return false;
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
