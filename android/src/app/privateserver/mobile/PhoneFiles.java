package app.privateserver.mobile;

import android.content.Context;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Turns what the owner picked or shared on the phone into upload jobs. Copies files, so call it off the main thread. */
final class PhoneFiles {
    private static final long KEEP_COPIES_MS = 3L * 24 * 60 * 60 * 1000;
    private static final int LONGEST_NAME = 120;

    private PhoneFiles() {}

    static JSONObject uploadJob(Context context, String address, String root, String path, Uri uri) throws IOException {
        String name = null;
        long size = -1;
        String[] columns = {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        try (Cursor cursor = context.getContentResolver().query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0);
                if (!cursor.isNull(1)) size = cursor.getLong(1);
            }
        }
        name = safeName(name);
        if (size >= 0 && keepsAccess(context, uri)) return Transfers.job("up", address, root, path, name, size, uri);
        // Access ends with this screen, or the size is unknown: upload from a private copy instead.
        File copy = newCopy(context, name);
        try (InputStream in = context.getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(copy)) {
            if (in == null) throw new AppError(R.string.phone_file_unavailable);
            byte[] buffer = new byte[256 * 1024];
            for (int read; (read = in.read(buffer)) > 0; ) out.write(buffer, 0, read);
        }
        return Transfers.job("up", address, root, path, name, copy.length(), Uri.fromFile(copy));
    }

    static JSONObject textJob(Context context, String address, String root, String path, String text) throws IOException {
        File note = newCopy(context, "shared-text-" + System.currentTimeMillis() + ".txt");
        try (FileOutputStream out = new FileOutputStream(note)) { out.write(text.getBytes(StandardCharsets.UTF_8)); }
        return Transfers.job("up", address, root, path, note.getName(), note.length(), Uri.fromFile(note));
    }

    static void deleteOldCopies(Context context) {
        File[] old = new File(context.getCacheDir(), "incoming").listFiles();
        if (old == null) return;
        long cutoff = System.currentTimeMillis() - KEEP_COPIES_MS;
        for (File folder : old) {
            if (folder.lastModified() > cutoff) continue;
            File[] inside = folder.listFiles();
            if (inside != null) for (File file : inside) file.delete();
            folder.delete();
        }
    }

    private static boolean keepsAccess(Context context, Uri uri) {
        for (UriPermission held : context.getContentResolver().getPersistedUriPermissions()) {
            if (held.getUri().equals(uri) && held.isReadPermission()) return true;
        }
        return false;
    }

    private static File newCopy(Context context, String name) {
        File folder = new File(context.getCacheDir(), "incoming/" + UUID.randomUUID());
        folder.mkdirs();
        return new File(folder, name);
    }

    private static String safeName(String name) {
        String clean = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").replaceAll("^[.\\s]+", "").trim();
        if (clean.isEmpty()) clean = "shared-" + System.currentTimeMillis();
        return clean.length() > LONGEST_NAME ? clean.substring(clean.length() - LONGEST_NAME) : clean;
    }
}
