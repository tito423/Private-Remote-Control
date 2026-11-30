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
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.channels.FileChannel;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Transfers extends Service {
    static final String CHANGED = "app.privateserver.mobile.TRANSFERS";
    private static final Object STORE = new Object();
    private static final String CHANNEL = "private-server-transfer";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static volatile boolean active;
    private boolean running;
    private int latest;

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

    static void queue(Context context, JSONObject job) {
        put(job, "state", "queued");
        put(job, "error", "");
        job.remove("errorEnglish");
        set(context, job);
        context.startForegroundService(new Intent(context, Transfers.class));
    }

    static void pause(Context context, String id) {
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
        if (Build.VERSION.SDK_INT >= 29) startForeground(14, notice(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(14, notice(null));
        if (!running) {
            running = true;
            worker.execute(this::run);
        }
        return START_NOT_STICKY;
    }

    private void run() {
        JSONObject job;
        while ((job = next()) != null) {
            put(job, "state", "running");
            set(this, job);
            try {
                switch (job.optString("direction")) {
                    case "up": upload(job); break;
                    case "down": download(job); break;
                    case "drive-up": drivePhone(job); break;
                    case "drive-lab": driveLaptop(job); break;
                    default: throw new AppError(R.string.invalid_transfer);
                }
                put(job, "state", "done");
            } catch (Paused error) { put(job, "state", "paused"); }
            catch (Exception error) {
                if (paused(job)) put(job, "state", "paused");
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
        }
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

    private boolean paused(JSONObject job) {
        JSONArray jobs = read(this);
        for (int index = 0; index < jobs.length(); index++) {
            JSONObject current = jobs.optJSONObject(index);
            if (current.optString("id").equals(job.optString("id"))) return "paused".equals(current.optString("state"));
        }
        return false;
    }

    private void interruptIfPaused(JSONObject job) throws Paused { if (paused(job)) throw new Paused(); }

    private void progress(JSONObject job, long offset) throws Paused {
        synchronized (STORE) {
            put(job, "offset", offset);
            interruptIfPaused(job);
            set(this, job);
        }
        getSystemService(NotificationManager.class).notify(14, notice(job));
    }

    private Notification notice(JSONObject job) {
        Intent screen = new Intent(this, MainActivity.class).putExtra("transfers", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(this, 1, screen, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Context localized = AppSettings.localizedContext(this);
        boolean upload = job != null && job.optString("direction").endsWith("up");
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

    private void upload(JSONObject job) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        String id = job.optString("id");
        long total = job.optLong("size");
        JSONObject started = remote.post("upload/start", Remote.object("id", id, "root", job.optString("root"),
            "path", job.optString("path"), "name", job.optString("name"), "size", total));
        long offset = started.getLong("offset");
        progress(job, offset);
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
                progress(job, offset);
            }
        }
        interruptIfPaused(job);
        remote.post("upload/finish", Remote.object("id", id));
    }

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

    private void download(JSONObject job) throws Exception {
        Remote remote = new Remote(job.optString("address"));
        Uri destination = Uri.parse(job.optString("uri"));
        long total = job.optLong("size");
        long offset = job.optLong("offset");
        String url = remote.link("file", job.optString("root"), job.optString("path")) + "&download";
        if (total > 0 && offset == total) return;
        HttpURLConnection connection = remote.connection("GET", url);
        String previousTag = job.optString("etag");
        if (offset > 0) {
            connection.setRequestProperty("Range", "bytes=" + offset + "-");
            if (!previousTag.isEmpty()) connection.setRequestProperty("If-Range", previousTag);
        }
        try {
            Remote.requireOk(connection);
            String tag = connection.getHeaderField("ETag");
            if ((offset > 0 && connection.getResponseCode() != 206)
                || (!previousTag.isEmpty() && !previousTag.equals(tag))
                || connection.getContentLengthLong() != total - offset) {
                throw new AppError(R.string.computer_file_changed);
            }
            put(job, "etag", tag == null ? "" : tag);
            try (InputStream input = connection.getInputStream()) {
                ParcelFileDescriptor descriptor = getContentResolver().openFileDescriptor(destination, "rw");
                if (descriptor == null) throw new AppError(R.string.phone_save_location_unavailable);
                try (FileOutputStream output = new ParcelFileDescriptor.AutoCloseOutputStream(descriptor)) {
                    FileChannel channel = output.getChannel();
                    if (channel.size() < offset) throw new AppError(R.string.destination_file_changed);
                    channel.truncate(offset);
                    channel.position(offset);
                    byte[] buffer = new byte[256 * 1024];
                    long reported = offset;
                    try {
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            interruptIfPaused(job);
                            output.write(buffer, 0, count);
                            offset += count;
                            if (offset - reported >= 2 * 1024 * 1024) {
                                progress(job, offset);
                                reported = offset;
                            }
                        }
                    } finally {
                        channel.force(false);
                        put(job, "offset", offset);
                    }
                    if (offset != total) throw new AppError(R.string.incomplete_download);
                }
            }
            progress(job, offset);
        } finally { connection.disconnect(); }
    }

    static void put(JSONObject object, String key, Object value) {
        try { object.put(key, value); }
        catch (Exception error) { throw new IllegalArgumentException(error); }
    }

    private static final class Paused extends IOException {}
}
