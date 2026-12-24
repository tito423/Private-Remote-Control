package app.privateserver.probe;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.service.notification.StatusBarNotification;
import java.io.*;
import java.lang.reflect.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/**
 * Moves files between the app and a pretend laptop that answers inside this process, so a lost connection,
 * a changed file and a slow transfer happen exactly when a check needs them. Run it with run-android-probe.ps1.
 */
public final class TransferProbe extends Instrumentation {
    private static final String LAPTOP = "https://probe.invalid-tailnet.ts.net:10000";
    private static final long PATIENCE_MS = 20_000;
    private static final int SIZE = 3_000_000, CUT_AT = 1_000_000, DONE_ID = 15;
    private final StringBuilder report = new StringBuilder();
    private final PretendLaptop laptop = new PretendLaptop();
    private final List<Uri> saved = new ArrayList<>();
    private Context app;
    private Class<?> transfers;
    private boolean failed;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        try {
            prepare();
            check("a lost connection continues where it stopped", this::continuesAfterDrop);
            check("a file that changed meanwhile starts over", this::startsOverWhenChanged);
            check("pause keeps the transfer and resume completes it", this::pausesAndResumes);
            check("cancel leaves nothing behind", this::cancelCleansUp);
            check("a folder arrives with its folders", this::downloadsFolder);
            check("a taken name on the laptop gets a number", this::numbersTakenNames);
            check("a refusal fails at once and says why", this::reportsRefusal);
            check("the last of several quick transfers is announced", this::announcesTheLast);
        } catch (Throwable error) {
            failed = true;
            report.append(android.util.Log.getStackTraceString(error));
        }
        for (Uri file : saved) app.getContentResolver().delete(file, null, null);
        Bundle result = new Bundle();
        result.putString("stream", report.toString());
        finish(failed ? Activity.RESULT_CANCELED : Activity.RESULT_OK, result);
    }

    private void prepare() throws Exception {
        app = getTargetContext().getApplicationContext();
        URL.setURLStreamHandlerFactory(protocol -> !protocol.equals("https") ? null : new URLStreamHandler() {
            @Override protected URLConnection openConnection(URL url) { return laptop.new Request(url); }
            @Override protected URLConnection openConnection(URL url, java.net.Proxy proxy) { return laptop.new Request(url); }
            @Override protected int getDefaultPort() { return 443; }
        });
        JSONArray laptops = new JSONArray().put(new JSONObject().put("name", "Probe laptop").put("address", LAPTOP));
        app.getSharedPreferences("app-settings", Context.MODE_PRIVATE).edit()
            .putString("laptops", laptops.toString()).putString("current-laptop", LAPTOP).commit();
        // A visible screen, because Android lets only visible apps start a transfer.
        Class<?> screen = app.getClassLoader().loadClass("app.privateserver.mobile.MainActivity");
        startActivitySync(new Intent(app, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        transfers = app.getClassLoader().loadClass("app.privateserver.mobile.Transfers");
    }

    private void continuesAfterDrop() throws Exception {
        byte[] content = laptop.file("drop.bin", 1);
        laptop.cutAt = CUT_AT;
        JSONObject done = finish(download("drop.bin", "file"), "done");
        require(Arrays.equals(content, read(done)), "the saved file must equal the original");
        require(laptop.ranges.contains("bytes=" + CUT_AT + "-"), "it must ask only for the rest, asked " + laptop.ranges);
    }

    private void startsOverWhenChanged() throws Exception {
        laptop.file("changed.bin", 2);
        laptop.cutAt = CUT_AT;
        laptop.onCut = () -> laptop.file("changed.bin", 3);
        JSONObject done = finish(download("changed.bin", "file"), "done");
        require(Arrays.equals(laptop.files.get("changed.bin"), read(done)), "the saved file must be the new one, not a mixture");
    }

    private void pausesAndResumes() throws Exception {
        byte[] content = laptop.file("pause.bin", 4);
        laptop.slow = true;
        JSONObject job = download("pause.bin", "file");
        untilMoving(job);
        call("pause", new Class<?>[]{Context.class, String.class}, app, job.getString("id"));
        finish(job, "paused");
        SystemClock.sleep(700); // The block that was already on its way still counts.
        long reached = find(job).getLong("offset");
        require(reached < SIZE, "it must stop before the end");
        SystemClock.sleep(700);
        require(find(job).getLong("offset") == reached, "a paused transfer must not move");
        laptop.slow = false;
        queue(find(job));
        require(Arrays.equals(content, read(finish(job, "done"))), "the resumed file must equal the original");
    }

    private void cancelCleansUp() throws Exception {
        laptop.file("cancel.bin", 5);
        laptop.slow = true;
        JSONObject job = download("cancel.bin", "file");
        untilMoving(job);
        Uri partial = Uri.parse(find(job).getString("uri"));
        call("remove", new Class<?>[]{Context.class, JSONObject.class}, app, find(job));
        laptop.slow = false;
        until("the partial file is deleted", () -> !exists(partial));
        SystemClock.sleep(700);
        require(find(job) == null, "a cancelled transfer must not come back to the list");
    }

    private void downloadsFolder() throws Exception {
        byte[] top = laptop.file("Work/same.bin", 6), inner = laptop.file("Work/Inner/same.bin", 7);
        finish(download("Work", "folder"), "done");
        require(Arrays.equals(top, readSaved("same.bin", "Work/")), "the file in the folder");
        require(Arrays.equals(inner, readSaved("same.bin", "Work/Inner/")), "the file in the inner folder");
    }

    private void numbersTakenNames() throws Exception {
        laptop.file("note.txt", 8);
        File phone = new File(app.getCacheDir(), "note.txt");
        byte[] content = "from the phone".getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(phone)) { out.write(content); }
        JSONObject job = (JSONObject) call("job",
            new Class<?>[]{String.class, String.class, String.class, String.class, String.class, long.class, Uri.class},
            "up", LAPTOP, "files", "", "note.txt", (long) content.length, Uri.fromFile(phone));
        queue(job);
        finish(job, "done");
        require(Arrays.equals(content, laptop.files.get("note (1).txt")), "the laptop must hold note (1).txt");
        require(laptop.files.get("note.txt").length == SIZE, "the laptop's own file must stay as it was");
    }

    private void reportsRefusal() throws Exception {
        JSONObject job = finish(download("missing.bin", "file"), "failed");
        require(job.getString("error").equals("not here"), "the laptop's own reason must show, got " + job.getString("error"));
    }

    private void announcesTheLast() throws Exception {
        NotificationManager notifications = app.getSystemService(NotificationManager.class);
        until("the earlier transfers have ended", () -> !(boolean) call("isActive", new Class<?>[0]));
        notifications.cancel(DONE_ID);
        for (int index = 0; index < 6; index++) laptop.file("quick" + index + ".bin", 10 + index);
        JSONObject last = null;
        for (int index = 0; index < 6; index++) last = download("quick" + index + ".bin", "file");
        finish(last, "done");
        until("the notification counts all six", () -> {
            for (StatusBarNotification shown : notifications.getActiveNotifications()) {
                if (shown.getId() == DONE_ID && shown.getNotification().extras.getString(Notification.EXTRA_TITLE).matches(".*[6٦].*")) return true;
            }
            return false;
        });
    }

    // ==================== The app's own transfer list ====================

    private JSONObject download(String path, String kind) throws Exception {
        JSONObject item = new JSONObject().put("root", "files").put("path", path).put("kind", kind)
            .put("name", path.substring(path.lastIndexOf('/') + 1)).put("size", SIZE).put("version", laptop.tag(path));
        JSONObject job = (JSONObject) call("downloadJob", new Class<?>[]{String.class, JSONObject.class}, LAPTOP, item);
        queue(job);
        return job;
    }

    private void queue(JSONObject job) throws Exception { call("queue", new Class<?>[]{Context.class, JSONObject.class}, app, job); }

    private Object call(String name, Class<?>[] types, Object... values) throws Exception {
        Method method = transfers.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, values);
    }

    private JSONObject find(JSONObject job) throws Exception {
        JSONArray jobs = (JSONArray) call("read", new Class<?>[]{Context.class}, app);
        for (int index = 0; index < jobs.length(); index++) {
            if (jobs.getJSONObject(index).getString("id").equals(job.getString("id"))) return jobs.getJSONObject(index);
        }
        return null;
    }

    private JSONObject finish(JSONObject job, String state) throws Exception {
        until(job.getString("name") + " is " + state, () -> find(job) != null && find(job).getString("state").equals(state));
        JSONObject ended = find(job);
        if (state.equals("done") && ended.optString("uri").startsWith("content:")) saved.add(Uri.parse(ended.getString("uri")));
        return ended;
    }

    private void untilMoving(JSONObject job) throws Exception {
        until("bytes arrive", () -> find(job).getLong("offset") > 0 && !find(job).getString("uri").isEmpty());
    }

    private byte[] read(JSONObject job) throws Exception { return read(Uri.parse(job.getString("uri"))); }

    private byte[] read(Uri file) throws Exception {
        try (InputStream in = app.getContentResolver().openInputStream(file)) { return in.readAllBytes(); }
    }

    private byte[] readSaved(String name, String folder) throws Exception {
        Uri downloads = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (android.database.Cursor found = app.getContentResolver().query(downloads, new String[]{"_id"},
                "_display_name=? AND relative_path=?", new String[]{name, "Download/Private Remote Control/" + folder}, null)) {
            require(found.moveToFirst(), folder + name + " must be in Downloads");
            Uri file = ContentUris.withAppendedId(downloads, found.getLong(0));
            saved.add(file);
            return read(file);
        }
    }

    private boolean exists(Uri file) {
        try (ParcelFileDescriptor there = app.getContentResolver().openFileDescriptor(file, "r")) { return there != null; }
        catch (Exception gone) { return false; }
    }

    private void until(String what, Condition condition) throws Exception {
        for (long end = SystemClock.elapsedRealtime() + PATIENCE_MS; !condition.met(); SystemClock.sleep(50)) {
            require(SystemClock.elapsedRealtime() < end, "waited too long until " + what);
        }
    }

    private void check(String name, Check body) {
        try {
            laptop.reset();
            body.run();
            report.append("ok   ").append(name).append('\n');
        } catch (Throwable error) {
            failed = true;
            report.append("FAIL ").append(name).append(": ").append(error).append('\n');
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private interface Check { void run() throws Exception; }

    private interface Condition { boolean met() throws Exception; }

    // ==================== The pretend laptop ====================

    private static final class PretendLaptop {
        final Map<String, byte[]> files = new TreeMap<>();
        final List<String> ranges = Collections.synchronizedList(new ArrayList<>());
        private final Map<String, JSONObject> uploads = new HashMap<>();
        private final Map<String, ByteArrayOutputStream> parts = new HashMap<>();
        volatile boolean slow;
        volatile int cutAt;
        volatile Runnable onCut;

        void reset() { slow = false; cutAt = 0; onCut = null; ranges.clear(); }

        synchronized byte[] file(String path, int seed) {
            byte[] content = new byte[SIZE];
            new Random(seed).nextBytes(content);
            files.put(path, content);
            return content;
        }

        synchronized String tag(String path) {
            return files.containsKey(path) ? "\"" + Arrays.hashCode(files.get(path)) + "\"" : "";
        }

        private synchronized JSONObject list(String folder) throws JSONException {
            JSONArray items = new JSONArray();
            Set<String> seen = new HashSet<>();
            for (String path : files.keySet()) {
                if (!path.startsWith(folder + "/")) continue;
                String rest = path.substring(folder.length() + 1), name = rest.split("/")[0];
                if (!seen.add(name)) continue;
                items.put(new JSONObject().put("root", "files").put("path", folder + "/" + name).put("name", name)
                    .put("kind", rest.contains("/") ? "folder" : "file").put("size", SIZE).put("version", tag(folder + "/" + name)));
            }
            return new JSONObject().put("items", items).put("nextCursor", JSONObject.NULL);
        }

        /** One request. Everything is decided when the app asks for the status. */
        final class Request extends HttpsURLConnection {
            private final Map<String, String> headers = new HashMap<>(), answerHeaders = new HashMap<>();
            private final ByteArrayOutputStream body = new ByteArrayOutputStream();
            private InputStream answer;
            private long length;

            Request(URL url) { super(url); }

            @Override public void setRequestProperty(String name, String value) { headers.put(name, value); }
            @Override public void setRequestMethod(String name) { method = name; }
            @Override public OutputStream getOutputStream() { return body; }
            @Override public void connect() {}
            @Override public void disconnect() {}
            @Override public boolean usingProxy() { return false; }
            @Override public String getCipherSuite() { return "PROBE"; }
            @Override public Certificate[] getLocalCertificates() { return null; }
            @Override public Certificate[] getServerCertificates() { return new Certificate[0]; }
            @Override public String getHeaderField(String name) { return answerHeaders.get(name); }
            @Override public long getContentLengthLong() { return length; }
            @Override public InputStream getInputStream() { return answer; }
            @Override public InputStream getErrorStream() { return answer; }

            @Override public int getResponseCode() throws IOException {
                if (responseCode == -1) {
                    try { responseCode = respond(); }
                    catch (JSONException broken) { throw new IOException(broken); }
                }
                return responseCode;
            }

            private int respond() throws IOException, JSONException {
                Uri asked = Uri.parse(url.toString());
                switch (asked.getPath()) {
                    case "/api/file": return file(asked.getQueryParameter("path"));
                    case "/api/list": return json(200, list(asked.getQueryParameter("path")));
                    case "/api/upload/start": return startUpload(new JSONObject(body.toString("UTF-8")));
                    case "/api/upload/part":
                        ByteArrayOutputStream part = parts.get(asked.getQueryParameter("id"));
                        part.write(body.toByteArray());
                        return json(200, new JSONObject().put("offset", part.size()));
                    case "/api/upload/finish":
                        String id = new JSONObject(body.toString("UTF-8")).getString("id");
                        synchronized (PretendLaptop.this) { files.put(uploads.get(id).getString("name"), parts.get(id).toByteArray()); }
                        return json(200, new JSONObject());
                    default: return json(404, new JSONObject().put("error", "not here"));
                }
            }

            private int startUpload(JSONObject wanted) throws JSONException {
                if (files.containsKey(wanted.getString("name"))) return json(409, new JSONObject().put("error", "taken"));
                uploads.put(wanted.getString("id"), wanted);
                parts.put(wanted.getString("id"), new ByteArrayOutputStream());
                return json(200, new JSONObject().put("offset", 0));
            }

            private int json(int status, JSONObject value) {
                byte[] bytes = value.toString().getBytes(StandardCharsets.UTF_8);
                answer = new ByteArrayInputStream(bytes);
                length = bytes.length;
                return status;
            }

            private int file(String path) throws JSONException {
                byte[] content = files.get(path);
                if (content == null) return json(404, new JSONObject().put("error", "not here"));
                String range = headers.get("Range"), tag = tag(path);
                if (range != null) ranges.add(range);
                boolean rest = range != null && tag.equals(headers.get("If-Range"));
                int from = rest ? Integer.parseInt(range.replaceAll("\\D", "")) : 0;
                answerHeaders.put("ETag", tag);
                length = content.length - from;
                answer = new Bytes(content, from);
                return rest ? HttpURLConnection.HTTP_PARTIAL : HttpURLConnection.HTTP_OK;
            }
        }

        /** A file on its way to the phone: slow, or cut off, when a check asks for that. */
        private final class Bytes extends InputStream {
            private final byte[] content;
            private int at;

            Bytes(byte[] content, int from) { this.content = content; at = from; }

            @Override public int read() { throw new UnsupportedOperationException(); }

            @Override public int read(byte[] target, int offset, int wanted) throws IOException {
                if (slow) { SystemClock.sleep(100); wanted = Math.min(wanted, 60_000); }
                if (cutAt > 0 && at >= cutAt) {
                    cutAt = 0;
                    if (onCut != null) onCut.run();
                    throw new java.net.SocketException("Connection reset");
                }
                if (at == content.length) return -1;
                int count = Math.min(wanted, (cutAt > 0 ? cutAt : content.length) - at);
                System.arraycopy(content, at, target, offset, count);
                at += count;
                return count;
            }
        }
    }
}
