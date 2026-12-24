package app.privateserver.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Transfers extends Service {
    static final String CHANGED = "app.privateserver.mobile.TRANSFERS";
    private static final Object STORE = new Object();
    private static final String CHANNEL = "private-server-transfer";
    private static final String DONE_CHANNEL = "finished-transfers";
    private static final int RUNNING_ID = 14, DONE_ID = 15, FAILED_ID = 16;
    private static final long REPORT_EVERY_MS = 500;
    /** A lost connection is retried for about nine minutes, so a tunnel or a Wi-Fi change does not end a transfer. */
    private static final int MOST_RETRIES = 20;
    private static final long LONGEST_WAIT_MS = 30_000;
    private static final int HTTP_CONFLICT = 409;
    /** Transfers the owner paused or removed. The worker checks these between blocks. */
    private static final Set<String> stopped = ConcurrentHashMap.newKeySet(), removed = ConcurrentHashMap.newKeySet();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static volatile boolean active;
    private boolean running;
    private int latest;
    private long reportedAt;
    private int finishedCount, failedCount;
    /** Android drops updates that follow each other quickly, so results are posted together after a short pause. */
    private static final long ANNOUNCE_AFTER_MS = 1_000;
    private final Object doneNotice = new Object(), failedNotice = new Object();
    private final android.os.Handler announcer = new android.os.Handler(android.os.Looper.getMainLooper());

    static JSONArray read(Context context) {
        synchronized (STORE) {
            try { return new JSONArray(prefs(context).getString("jobs", "[]")); }
            catch (Exception error) { return new JSONArray(); }
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("transfer-jobs", MODE_PRIVATE);
    }

    static void set(Context context, JSONObject job) {
        synchronized (STORE) {
            if (removed.contains(job.optString("id"))) return;
            JSONArray jobs = read(context);
            int index = 0;
            while (index < jobs.length() && !jobs.optJSONObject(index).optString("id").equals(job.optString("id"))) index++;
            try { jobs.put(index, job); }
            catch (Exception error) { throw new IllegalStateException(error); }
            for (int row = 0; jobs.length() > 100 && row < jobs.length(); row++) {
                if (jobs.optJSONObject(row).optString("state").equals("done")) jobs.remove(row--);
            }
            prefs(context).edit().putString("jobs", jobs.toString()).commit();
        }
        context.sendBroadcast(new Intent(CHANGED).setPackage(context.getPackageName()));
    }

    static JSONObject job(String direction, String address, String root, String relative, String name, long size, Uri uri) {
        return Remote.object("id", UUID.randomUUID().toString(), "direction", direction, "address", address,
            "root", root, "path", relative, "name", name, "size", size, "uri", uri.toString(),
            "offset", 0, "state", "queued", "error", "");
    }

    /** Saves a laptop file or folder in the phone's Downloads. Needs {@link PhoneStorage#savesDirectly}. */
    static JSONObject downloadJob(String address, JSONObject item) {
        boolean folder = "folder".equals(item.optString("kind"));
        JSONObject job = job(folder ? "down-tree" : "down", address, item.optString("root"), item.optString("path"),
            item.optString("name"), item.optLong("size"), Uri.EMPTY);
        put(job, "etag", folder ? "" : item.optString("version"));
        return job;
    }

    static boolean fromLaptop(JSONObject job) { return job.optString("direction").startsWith("down"); }

    /** Continues what was running when Android closed the app. Call it while the app is on screen. */
    static void recover(Context context) {
        if (active) return;
        JSONArray jobs = read(context);
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject job = jobs.optJSONObject(index);
            String state = job.optString("state");
            if (state.equals("running") || state.equals("waiting") || state.equals("queued")) queue(context, job);
        }
    }

    static void remove(Context context, JSONObject job) {
        String id = job.optString("id");
        boolean running;
        synchronized (STORE) {
            running = active && ("running".equals(state(context, id)) || "waiting".equals(state(context, id)));
            removed.add(id);
            JSONArray kept = new JSONArray(), jobs = read(context);
            for (int index = 0; index < jobs.length(); index++) {
                if (!id.equals(jobs.optJSONObject(index).optString("id"))) kept.put(jobs.optJSONObject(index));
            }
            prefs(context).edit().putString("jobs", kept.toString()).commit();
        }
        // The worker cleans up after a transfer it is still writing.
        if (!running) discardPartial(context, job);
        context.sendBroadcast(new Intent(CHANGED).setPackage(context.getPackageName()));
    }

    static void clearFinished(Context context) {
        synchronized (STORE) {
            JSONArray kept = new JSONArray(), jobs = read(context);
            for (int index = 0; index < jobs.length(); index++) {
                if (!"done".equals(jobs.optJSONObject(index).optString("state"))) kept.put(jobs.optJSONObject(index));
            }
            prefs(context).edit().putString("jobs", kept.toString()).commit();
        }
        context.sendBroadcast(new Intent(CHANGED).setPackage(context.getPackageName()));
    }

    private static void discardPartial(Context context, JSONObject job) {
        if (!"down".equals(job.optString("direction")) || "done".equals(job.optString("state"))) return;
        String partial = job.optString("uri");
        if (!partial.isEmpty()) PhoneStorage.delete(context, Uri.parse(partial));
    }

    private static String state(Context context, String id) {
        JSONArray jobs = read(context);
        for (int index = 0; index < jobs.length(); index++) {
            if (id.equals(jobs.optJSONObject(index).optString("id"))) return jobs.optJSONObject(index).optString("state");
        }
        return "";
    }

    static void queue(Context context, JSONObject job) {
        stopped.remove(job.optString("id"));
        put(job, "state", "queued");
        put(job, "error", "");
        job.remove("errorEnglish");
        set(context, job);
        context.startForegroundService(new Intent(context, Transfers.class));
    }

    static void pause(Context context, String id) {
        stopped.add(id);
        synchronized (STORE) {
            JSONArray jobs = read(context);
            for (int index = 0; index < jobs.length(); index++) {
                JSONObject job = jobs.optJSONObject(index);
                if (job != null && id.equals(job.optString("id")) && !"done".equals(job.optString("state"))) {
                    put(job, "state", "paused");
                    set(context, job);
                    return;
                }
            }
        }
    }

    static boolean isActive() { return active; }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppSettings.localizedContext(base));
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        DeviceAuth.init(this);
        latest = startId;
        active = true;
        NotificationManager manager = getSystemService(NotificationManager.class);
        Context localized = AppSettings.localizedContext(this);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, localized.getString(R.string.transfer_notification_channel),
            NotificationManager.IMPORTANCE_LOW));
        manager.createNotificationChannel(new NotificationChannel(DONE_CHANNEL, localized.getString(R.string.transfer_done_channel),
            NotificationManager.IMPORTANCE_DEFAULT));
        if (Build.VERSION.SDK_INT >= 29) startForeground(RUNNING_ID, notice(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(RUNNING_ID, notice(null));
        if (!running) {
            running = true;
            worker.execute(this::run);
        }
        return START_NOT_STICKY;
    }

    private void run() {
        PowerManager.WakeLock awake = getSystemService(PowerManager.class)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PrivateRemoteControl:transfers");
        awake.acquire();
        try { runQueue(); }
        finally { awake.release(); }
        new android.os.Handler(getMainLooper()).post(() -> {
            if (next() != null) worker.execute(this::run);
            else {
                running = false;
                active = false;
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelfResult(latest);
            }
        });
    }

    private void runQueue() {
        JSONObject job;
        while ((job = next()) != null) {
            put(job, "state", "running");
            set(this, job);
            try {
                transfer(job);
                put(job, "state", "done");
            } catch (Exception error) {
                if (stopRequested(job)) put(job, "state", "paused");
                else {
                    put(job, "state", "failed");
                    if (error instanceof AppError.ServerResponse) {
                        put(job, "error", error.getMessage());
                        job.remove("errorEnglish");
                    } else {
                        put(job, "error", Remote.explain(AppSettings.withLocale(this, AppSettings.ARABIC), error));
                        put(job, "errorEnglish", Remote.explain(AppSettings.withLocale(this, AppSettings.ENGLISH), error));
                    }
                }
            }
            set(this, job);
            if (removed.contains(job.optString("id"))) discardPartial(this, job);
            else announce(job);
        }
    }

    private void transfer(JSONObject job) throws Exception {
        switch (job.optString("direction")) {
            case "up": retrying(job, () -> upload(job, job.optString("id"), offset -> progress(job, offset))); break;
            case "down": retrying(job, () -> download(job, offset -> progress(job, offset))); break;
            case "up-tree": uploadFolder(job); break;
            case "down-tree": downloadFolder(job); break;
            case "drive-up": retrying(job, () -> drivePhone(job)); break;
            case "drive-lab": retrying(job, () -> driveLaptop(job)); break;
            default: throw new AppError(R.string.invalid_transfer);
        }
    }

    /** Repeats a step after a lost connection. Each step continues from the bytes that already arrived. */
    private void retrying(JSONObject job, Step step) throws Exception {
        long reached = job.optLong("offset");
        for (int failures = 0; ; ) {
            try {
                step.run();
                return;
            } catch (AppError | AppError.ServerResponse | FileNotFoundException | Paused noRetry) {
                throw noRetry;
            } catch (IOException lost) {
                if (phoneIsFull(lost)) throw new AppError(R.string.phone_storage_full, lost);
                failures = job.optLong("offset") > reached ? 1 : failures + 1;
                reached = job.optLong("offset");
                if (failures > MOST_RETRIES) throw lost;
                put(job, "state", "waiting");
                set(this, job);
                waitUnlessStopped(job, Math.min(LONGEST_WAIT_MS, 2_000L << Math.min(failures, 4)));
                put(job, "state", "running");
                set(this, job);
            }
        }
    }

    private static boolean phoneIsFull(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof android.system.ErrnoException errno && errno.errno == android.system.OsConstants.ENOSPC) return true;
        }
        return false;
    }

    private void waitUnlessStopped(JSONObject job, long time) throws Paused, InterruptedException {
        for (long until = SystemClock.elapsedRealtime() + time; SystemClock.elapsedRealtime() < until; Thread.sleep(250)) {
            interruptIfPaused(job);
        }
    }

    /** The running notification goes away when the queue ends, so the result gets one of its own. Tapping it opens the file. */
    private void announce(JSONObject job) {
        boolean done = "done".equals(job.optString("state"));
        if (!done && !"failed".equals(job.optString("state"))) return;
        int count = done ? ++finishedCount : ++failedCount;
        int id = done ? DONE_ID : FAILED_ID;
        Notification result = result(job, done, count);
        Object earlier = done ? doneNotice : failedNotice;
        announcer.removeCallbacksAndMessages(earlier);
        announcer.postAtTime(() -> getSystemService(NotificationManager.class).notify(id, result), earlier,
            SystemClock.uptimeMillis() + ANNOUNCE_AFTER_MS);
    }

    private Notification result(JSONObject job, boolean done, int count) {
        Context strings = AppSettings.localizedContext(this);
        boolean single = count == 1;
        boolean opens = done && single && "down".equals(job.optString("direction"));
        Intent screen = new Intent(this, MainActivity.class).putExtra("transfers", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (opens) screen.putExtra(MainActivity.OPEN_TRANSFER, job.optString("id"));
        String title = !single ? strings.getResources().getQuantityString(done ? R.plurals.transfers_done : R.plurals.transfers_failed, count, count)
            : strings.getString(!done ? R.string.transfer_failed_title : fromLaptop(job) ? R.string.transfer_saved_title : R.string.transfer_sent_title,
                job.optString("name"));
        String detail = !done && single ? errorText(strings, job)
            : strings.getString(opens ? R.string.transfer_tap_to_open : R.string.transfer_tap_for_list);
        return new Notification.Builder(this, DONE_CHANNEL)
            .setSmallIcon(done ? android.R.drawable.stat_sys_download_done : android.R.drawable.stat_notify_error)
            .setContentTitle(title).setContentText(detail).setAutoCancel(true).setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, done ? DONE_ID : FAILED_ID, screen,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
            .build();
    }

    @Override public void onDestroy() {
        active = false;
        worker.shutdownNow();
        super.onDestroy();
    }

    private JSONObject next() {
        JSONArray jobs = read(this);
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject job = jobs.optJSONObject(index);
            if ("queued".equals(job.optString("state"))) return job;
        }
        return null;
    }

    private static boolean stopRequested(JSONObject job) {
        return stopped.contains(job.optString("id")) || removed.contains(job.optString("id"));
    }

    private static void interruptIfPaused(JSONObject job) throws Paused { if (stopRequested(job)) throw new Paused(); }

    private void progress(JSONObject job, long offset) throws Paused {
        interruptIfPaused(job);
        put(job, "offset", offset);
        long now = SystemClock.elapsedRealtime();
        if (now - reportedAt < REPORT_EVERY_MS && offset != job.optLong("size")) return;
        reportedAt = now;
        set(this, job);
        getSystemService(NotificationManager.class).notify(RUNNING_ID, notice(job));
    }

    private Notification notice(JSONObject job) {
        Intent screen = new Intent(this, MainActivity.class).putExtra("transfers", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(this, 1, screen, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Context localized = AppSettings.localizedContext(this);
        boolean upload = job != null && !fromLaptop(job);
        String title = job == null ? localized.getString(R.string.app_brand)
            : localized.getString(upload ? R.string.transfer_to_laptop : R.string.transfer_to_phone, job.optString("name"));
        String detail = job == null ? localized.getString(R.string.preparing_transfer)
            : localized.getString(R.string.transfer_progress_detail, percent(job),
                Design.fileSize(localized, job.optLong("offset")), Design.fileSize(localized, job.optLong("size")));
        Notification.Builder notice = new Notification.Builder(this, CHANNEL).setContentTitle(title)
            .setContentText(detail).setContentIntent(pending)
            .setOnlyAlertOnce(true).setOngoing(true)
            .setSmallIcon(upload ? android.R.drawable.stat_sys_upload : android.R.drawable.stat_sys_download);
        if (job != null) notice.setProgress(100, percent(job), false);
        return notice.build();
    }

    static String errorText(Context context, JSONObject job) {
        String original = job.optString("error");
        return AppSettings.ENGLISH.equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage())
            ? job.optString("errorEnglish", original) : original;
    }

    static int percent(JSONObject job) {
        long size = job.optLong("size");
        return size <= 0 ? 0 : (int) Math.min(100, 100.0 * job.optLong("offset") / size);
    }

    private void upload(JSONObject job, String id, Progress progress) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        long total = job.optLong("size");
        JSONObject started = startUpload(remote, job, id);
        long offset = started.getLong("offset");
        progress.reached(offset);
        if (started.optBoolean("complete")) return;
        Uri source = Uri.parse(job.optString("uri"));
        byte[] buffer = new byte[8 * 1024 * 1024];
        try (InputStream stream = getContentResolver().openInputStream(source)) {
            if (stream == null) throw new AppError(R.string.phone_file_unavailable);
            long skipped = 0;
            while (skipped < offset) {
                interruptIfPaused(job);
                long count = stream.skip(offset - skipped);
                if (count == 0) {
                    if (stream.read() < 0) throw new AppError(R.string.phone_file_changed);
                    count = 1;
                }
                skipped += count;
            }
            while (offset < total) {
                interruptIfPaused(job);
                int length = (int) Math.min(buffer.length, total - offset);
                int used = 0;
                while (used < length) {
                    int count = stream.read(buffer, used, length - used);
                    if (count < 0) throw new AppError(R.string.phone_file_changed);
                    used += count;
                }
                offset = remote.part(id, offset, buffer, used).getLong("offset");
                progress.reached(offset);
            }
        }
        interruptIfPaused(job);
        remote.post("upload/finish", Remote.object("id", id));
    }

    /** The laptop never overwrites, so a taken name becomes "name (1)", as Windows does it. */
    private static JSONObject startUpload(Remote remote, JSONObject job, String id) throws Exception {
        String wanted = job.optString("name");
        for (int copy = 1; ; copy++) {
            try {
                return remote.post("upload/start", Remote.object("id", id, "root", job.optString("root"),
                    "path", job.optString("path"), "name", job.optString("name"), "size", job.optLong("size")));
            } catch (AppError.ServerResponse refused) {
                if (refused.code != HTTP_CONFLICT || job.optBoolean("keepName") || copy > 99) throw refused;
                put(job, "name", numbered(wanted, copy));
            }
        }
    }

    static String numbered(String name, int copy) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name + " (" + copy + ")" : name.substring(0, dot) + " (" + copy + ")" + name.substring(dot);
    }

    /** Sends a phone folder with everything in it. Files that are already on the laptop are left as they are. */
    private void uploadFolder(JSONObject job) throws Exception {
        Uri tree = Uri.parse(job.optString("uri"));
        List<JSONObject> files = new ArrayList<>();
        List<String> folders = new ArrayList<>();
        folders.add(job.optString("name"));
        listPhoneFolder(job, tree, DocumentsContract.getTreeDocumentId(tree), job.optString("name"), folders, files);
        put(job, "size", totalSize(files));
        Remote remote = new Remote(job.optString("address"));
        for (String folder : folders) retrying(job, () -> makeFolder(remote, job, folder));
        long done = 0;
        int skipped = 0;
        for (JSONObject file : files) {
            String id = UUID.nameUUIDFromBytes((job.optString("id") + "/" + file.optString("path") + "/" + file.optString("name"))
                .getBytes(StandardCharsets.UTF_8)).toString();
            long before = done;
            try { retrying(job, () -> upload(file, id, offset -> progress(job, before + offset))); }
            catch (AppError.ServerResponse refused) {
                if (refused.code != HTTP_CONFLICT) throw refused;
                skipped++;
            }
            done += file.optLong("size");
            progress(job, done);
        }
        put(job, "skipped", skipped);
    }

    private void makeFolder(Remote remote, JSONObject job, String folder) throws Exception {
        interruptIfPaused(job);
        String path = join(job.optString("path"), folder);
        int slash = path.lastIndexOf('/');
        try {
            remote.post("mkdir", Remote.object("root", job.optString("root"), "path", slash < 0 ? "" : path.substring(0, slash),
                "name", path.substring(slash + 1)));
        } catch (AppError.ServerResponse refused) {
            if (refused.code != HTTP_CONFLICT) throw refused;
        }
    }

    private void listPhoneFolder(JSONObject job, Uri tree, String document, String folder, List<String> folders, List<JSONObject> files)
            throws IOException {
        interruptIfPaused(job);
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE};
        try (Cursor rows = getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, document), columns, null, null, null)) {
            if (rows == null) throw new AppError(R.string.phone_file_unavailable);
            while (rows.moveToNext()) {
                String name = rows.getString(1);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(rows.getString(2))) {
                    folders.add(folder + "/" + name);
                    listPhoneFolder(job, tree, rows.getString(0), folder + "/" + name, folders, files);
                } else {
                    JSONObject file = job("up", job.optString("address"), job.optString("root"), join(job.optString("path"), folder),
                        name, rows.getLong(3), DocumentsContract.buildDocumentUriUsingTree(tree, rows.getString(0)));
                    put(file, "id", job.optString("id"));
                    put(file, "keepName", true);
                    files.add(file);
                }
            }
        }
    }

    /** Saves a laptop folder with everything in it. A resumed job skips the files it already saved. */
    private void downloadFolder(JSONObject job) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        List<JSONObject> files = new ArrayList<>();
        listLaptopFolder(remote, job, job.optString("path"), job.optString("name"), files);
        put(job, "size", totalSize(files));
        long done = 0;
        for (JSONObject file : files) {
            interruptIfPaused(job);
            long before = done, size = file.optLong("size");
            if (!PhoneStorage.saved(this, file.optString("name"), file.optString("folder"), size)) {
                try { retrying(job, () -> download(file, offset -> progress(job, before + offset))); }
                catch (Exception error) {
                    discardPartial(this, file);
                    throw error;
                }
            }
            done += size;
            progress(job, done);
        }
    }

    private void listLaptopFolder(Remote remote, JSONObject job, String path, String folder, List<JSONObject> files) throws Exception {
        List<JSONObject> inside = new ArrayList<>();
        for (int cursor = 0; cursor >= 0; ) {
            int from = cursor;
            JSONObject[] page = new JSONObject[1];
            retrying(job, () -> {
                interruptIfPaused(job);
                page[0] = remote.listPage(job.optString("root"), path, "", "", "name", "asc", from, 500);
            });
            JSONArray items = page[0].getJSONArray("items");
            for (int index = 0; index < items.length(); index++) inside.add(items.getJSONObject(index));
            cursor = page[0].isNull("nextCursor") ? -1 : page[0].getInt("nextCursor");
        }
        for (JSONObject item : inside) {
            if ("folder".equals(item.optString("kind"))) {
                listLaptopFolder(remote, job, item.optString("path"), folder + "/" + item.optString("name"), files);
            } else {
                JSONObject file = downloadJob(job.optString("address"), item);
                put(file, "id", job.optString("id"));
                put(file, "folder", folder);
                files.add(file);
            }
        }
    }

    private static long totalSize(List<JSONObject> files) {
        long total = 0;
        for (JSONObject file : files) total += file.optLong("size");
        return total;
    }

    private static String join(String parent, String child) { return parent.isEmpty() ? child : parent + "/" + child; }

    private void driveLaptop(JSONObject job) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        JSONObject args = Remote.object("id",job.optString("id"),"name",job.optString("name"),
            "size",job.optLong("size"),"root",job.optString("root"),"path",job.optString("path"),"version",job.optString("version"));
        while (true) {
            interruptIfPaused(job);
            JSONObject state = remote.post("drive/laptop",args);
            long offset = state.getLong("offset");
            if (state.optBoolean("complete")) { put(job,"offset",offset); return; }
            progress(job,offset);
        }
    }

    private void drivePhone(JSONObject job) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        long total = job.optLong("size");
        JSONObject state = remote.post("drive/phone",Remote.object("id",job.optString("id"),"name",job.optString("name"),"size",total));
        long offset = state.getLong("offset");
        if (state.optBoolean("complete")) { put(job,"offset",offset); return; }
        java.net.URL endpoint = new java.net.URL(state.getString("session"));
        if (!endpoint.getProtocol().equals("https") || !endpoint.getHost().equals("www.googleapis.com")
            || (endpoint.getPort() != -1 && endpoint.getPort() != 443) || endpoint.getUserInfo() != null
            || !endpoint.getPath().equals("/upload/drive/v3/files")) throw new AppError(R.string.invalid_google_upload_url);
        progress(job,offset);
        byte[] buffer = new byte[8 * 1024 * 1024];
        try (InputStream source = getContentResolver().openInputStream(Uri.parse(job.optString("uri")))) {
            if (source == null) throw new AppError(R.string.phone_file_unavailable);
            long skipped = 0;
            while (skipped < offset) {
                interruptIfPaused(job);
                long count = source.skip(offset - skipped);
                if (count == 0) {
                    if (source.read() < 0) throw new AppError(R.string.phone_file_changed);
                    count = 1;
                }
                skipped += count;
            }
            while (offset < total) {
                interruptIfPaused(job);
                int length = (int) Math.min(buffer.length,total - offset), used = 0;
                while (used < length) {
                    int count = source.read(buffer,used,length - used);
                    if (count < 0) throw new AppError(R.string.phone_file_changed);
                    used += count;
                }
                HttpURLConnection connection = (HttpURLConnection) endpoint.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(15000); connection.setReadTimeout(90000);
                connection.setRequestMethod("PUT");
                connection.setRequestProperty("Content-Type","application/octet-stream");
                connection.setRequestProperty("Content-Range","bytes " + offset + "-" + (offset + used - 1) + "/" + total);
                connection.setFixedLengthStreamingMode(used);
                connection.setDoOutput(true);
                try {
                    try (java.io.OutputStream output = connection.getOutputStream()) { output.write(buffer,0,used); }
                    int code = connection.getResponseCode();
                    if (code == 200 || code == 201) {
                        JSONObject finalState = remote.post("drive/phone",Remote.object("id",job.optString("id"),"name",job.optString("name"),"size",total));
                        if (!finalState.optBoolean("complete")) throw new AppError(R.string.google_upload_unconfirmed);
                        put(job,"offset",total);
                        return;
                    }
                    if (code == 308) {
                        String range = connection.getHeaderField("Range");
                        if (!("bytes=0-" + (offset + used - 1)).equals(range)) {
                            throw new AppError(R.string.google_partial_upload);
                        }
                    } else if (code == 404 || code == 410) throw new AppError(R.string.google_upload_expired);
                    else if (code == 403 || code == 507) throw new AppError(R.string.google_upload_rejected);
                    else throw new AppError(R.string.google_connection_stopped);
                } finally { connection.disconnect(); }
                offset += used;
                progress(job,offset);
            }
        }
        throw new AppError(R.string.google_upload_unconfirmed);
    }

    private void download(JSONObject job, Progress progress) throws Exception {
        boolean direct = job.optString("uri").isEmpty() || job.optBoolean("direct");
        if (job.optString("uri").isEmpty()) {
            put(job, "uri", PhoneStorage.create(this, job.optString("name"), job.optString("folder")).toString());
            put(job, "direct", true);
        }
        Uri destination = Uri.parse(job.optString("uri"));
        if (job.optLong("size") == 0 || job.optLong("offset") != job.optLong("size")) receive(job, destination, progress);
        if (direct) PhoneStorage.publish(this, destination);
    }

    private void receive(JSONObject job, Uri destination, Progress progress) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        long offset = job.optLong("offset");
        HttpURLConnection connection = remote.connection("GET",
            remote.link("file", job.optString("root"), job.optString("path")) + "&download");
        String previousTag = job.optString("etag");
        if (offset > 0) {
            connection.setRequestProperty("Range", "bytes=" + offset + "-");
            if (!previousTag.isEmpty()) connection.setRequestProperty("If-Range", previousTag);
        }
        try {
            Remote.requireOk(connection);
            // The laptop answers with the whole file when it changed since the last attempt.
            if (connection.getResponseCode() != HttpURLConnection.HTTP_PARTIAL) offset = 0;
            String tag = connection.getHeaderField("ETag");
            long total = offset + connection.getContentLengthLong();
            put(job, "etag", tag == null ? "" : tag);
            put(job, "size", total);
            put(job, "offset", offset);
            try (InputStream input = connection.getInputStream()) {
                ParcelFileDescriptor descriptor = getContentResolver().openFileDescriptor(destination, "rw");
                if (descriptor == null) throw new AppError(R.string.phone_save_location_unavailable);
                try (FileOutputStream output = new ParcelFileDescriptor.AutoCloseOutputStream(descriptor)) {
                    FileChannel channel = output.getChannel();
                    if (channel.size() < offset) throw new AppError(R.string.destination_file_changed);
                    channel.truncate(offset);
                    channel.position(offset);
                    byte[] buffer = new byte[256 * 1024];
                    try {
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            output.write(buffer, 0, count);
                            offset += count;
                            put(job, "offset", offset);
                            progress.reached(offset);
                        }
                    } finally { channel.force(false); }
                    if (offset != total) throw new java.io.EOFException();
                }
            }
        } finally { connection.disconnect(); }
    }

    static void put(JSONObject object, String key, Object value) {
        try { object.put(key, value); }
        catch (Exception error) { throw new IllegalArgumentException(error); }
    }

    private interface Step { void run() throws Exception; }

    private interface Progress { void reached(long offset) throws Paused; }

    private static final class Paused extends IOException {}
}
