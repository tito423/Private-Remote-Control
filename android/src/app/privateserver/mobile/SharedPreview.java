package app.privateserver.mobile;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentProvider;
import android.content.Context;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.ProxyFileDescriptorCallback;
import android.os.storage.StorageManager;
import android.provider.OpenableColumns;
import android.system.ErrnoException;
import android.system.OsConstants;
import android.webkit.MimeTypeMap;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SharedPreview extends ContentProvider {
    private static final int WINDOW = 2 * 1024 * 1024;
    private static final long LIFETIME = 12L * 60 * 60 * 1000;
    private static final ConcurrentHashMap<String, Entry> grants = new ConcurrentHashMap<>();

    private static String mime(JSONObject item) {
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(item.optString("extension"));
        if (mime == null) {
            String kind = item.optString("kind");
            mime = "image".equals(kind) || "video".equals(kind) || "audio".equals(kind)
                ? kind + "/*" : "application/octet-stream";
        }
        return mime;
    }

    private static Uri uriFor(Context context,Remote remote,JSONObject item,String mime) {
        return create(context,remote,item.optString("root"),item.optString("path"),item.optString("name"),
            item.optLong("size"),item.optString("version"),mime);
    }

    /** Share a laptop file to any app (WhatsApp, Gmail…): the same signed, streamed grant as «Open with». */
    static void share(Activity activity,Remote remote,JSONObject item) {
        String mime = mime(item);
        Uri uri = uriFor(activity,remote,item,mime);
        Intent send = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newUri(activity.getContentResolver(),item.optString("name"),uri));
        try { activity.startActivity(Intent.createChooser(send,activity.getString(R.string.share))); }
        catch (ActivityNotFoundException error) {
            Toast.makeText(activity,R.string.no_app_for_file_type,Toast.LENGTH_SHORT).show();
        }
    }

    static void open(Activity activity,Remote remote,JSONObject item) {
        String mime = mime(item);
        Uri uri = uriFor(activity,remote,item,mime);
        Intent target = new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        target.setClipData(ClipData.newUri(activity.getContentResolver(),item.optString("name"),uri));
        try { activity.startActivity(Intent.createChooser(target,activity.getString(R.string.open_with))); }
        catch (ActivityNotFoundException error) {
            Toast.makeText(activity,R.string.no_app_for_file_type,Toast.LENGTH_SHORT).show();
        }
    }

    private static Uri create(Context context,Remote remote,String root,String path,String filename,long size,String etag,String mime) {
        long now = android.os.SystemClock.elapsedRealtime();
        grants.entrySet().removeIf(record -> record.getValue().until < now);
        String key = UUID.randomUUID().toString();
        grants.put(key,new Entry(remote,root,path,filename,size,etag,mime,now + LIFETIME,null));
        return new Uri.Builder().scheme("content").authority(context.getPackageName() + ".preview").appendPath(key).appendPath(filename).build();
    }

    static Uri createClipboardImage(Context context,byte[] png) {
        long now = android.os.SystemClock.elapsedRealtime();
        grants.entrySet().removeIf(record -> record.getValue().until < now);
        String key = UUID.randomUUID().toString();
        String name = "clipboard-" + key.substring(0,8) + ".png";
        grants.put(key,new Entry(null,"","",name,png.length,"","image/png",now + 2L * 60 * 60 * 1000,png));
        return new Uri.Builder().scheme("content").authority(context.getPackageName() + ".preview").appendPath(key).appendPath(name).build();
    }

    @Override public boolean onCreate() { return true; }

    private static Entry entry(Uri uri) {
        List<String> parts = uri.getPathSegments();
        if (parts.size() != 2) return null;
        Entry record = grants.get(parts.get(0));
        if (record == null || !record.name.equals(parts.get(1)) || record.until < android.os.SystemClock.elapsedRealtime()) return null;
        return record;
    }

    @Override public String getType(Uri uri) {
        Entry record = entry(uri);
        return record == null ? null : record.mime;
    }

    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort) {
        Entry record = entry(uri);
        if (record == null) return null;
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns,1);
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String column : columns) {
            switch (column) {
                case OpenableColumns.DISPLAY_NAME: row.add(record.name); break;
                case OpenableColumns.SIZE: row.add(record.size); break;
                default: row.add(null);
            }
        }
        return cursor;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        Entry record = entry(uri);
        if (record == null || !mode.equals("r") || getContext() == null) throw new FileNotFoundException();
        StorageManager storage = getContext().getSystemService(StorageManager.class);
        HandlerThread reader = new HandlerThread("private-server-media");
        reader.start();
        try {
            return storage.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY,new Stream(record,reader),new Handler(reader.getLooper()));
        } catch (IOException | RuntimeException error) {
            reader.quitSafely();
            throw new FileNotFoundException();
        }
    }

    @Override public Uri insert(Uri uri,ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri,String selection,String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri,ContentValues values,String selection,String[] args) { throw new UnsupportedOperationException(); }

    private static final class Entry {
        final Remote remote;
        final String root,path,name,etag,mime;
        final long size,until;
        final byte[] memory;
        Entry(Remote remote,String root,String path,String name,long size,String etag,String mime,long until,byte[] memory) {
            this.remote = remote; this.root = root; this.path = path; this.name = name;
            this.size = size; this.etag = etag; this.mime = mime; this.until = until; this.memory = memory;
        }
    }

    private static final class Stream extends ProxyFileDescriptorCallback {
        private final Entry entry;
        private final HandlerThread thread;
        private long start = -1;
        private byte[] cached = new byte[0];

        Stream(Entry entry,HandlerThread thread) { this.entry = entry; this.thread = thread; }

        @Override public long onGetSize() { return entry.size; }

        @Override public int onRead(long offset,int size,byte[] output) throws ErrnoException {
            if (offset < 0 || size < 0 || size > output.length) throw new ErrnoException("read",OsConstants.EINVAL);
            int requested = (int) Math.min(size,Math.max(0,entry.size - offset));
            if (entry.memory != null) {
                System.arraycopy(entry.memory,(int) offset,output,0,requested);
                return requested;
            }
            int written = 0;
            try {
                while (written < requested) {
                    long position = offset + written;
                    if (start < 0 || position < start || position >= start + cached.length) load(position);
                    int index = (int) (position - start);
                    int count = Math.min(requested - written,cached.length - index);
                    System.arraycopy(cached,index,output,written,count);
                    written += count;
                }
                return written;
            } catch (IOException error) { throw new ErrnoException("read",OsConstants.EIO); }
        }

        private void load(long position) throws IOException {
            long first = position - position % WINDOW;
            int length = (int) Math.min(WINDOW,entry.size - first);
            long last = first + length - 1;
            HttpURLConnection connection = entry.remote.connection("GET",entry.remote.link("file",entry.root,entry.path));
            connection.setRequestProperty("Range","bytes=" + first + "-" + last);
            if (!entry.etag.isEmpty()) connection.setRequestProperty("If-Range",entry.etag);
            try {
                Remote.requireOk(connection);
                if (connection.getResponseCode() != 206 || !("bytes " + first + "-" + last + "/" + entry.size).equals(connection.getHeaderField("Content-Range"))
                    || (!entry.etag.isEmpty() && !entry.etag.equals(connection.getHeaderField("ETag")))) throw new IOException();
                byte[] next = new byte[length];
                try (InputStream source = connection.getInputStream()) {
                    int read = 0;
                    while (read < length) {
                        int count = source.read(next,read,length - read);
                        if (count < 0) throw new IOException();
                        read += count;
                    }
                }
                start = first;
                cached = next;
            } finally { connection.disconnect(); }
        }

        @Override public void onRelease() { cached = new byte[0]; thread.quitSafely(); }
    }
}
