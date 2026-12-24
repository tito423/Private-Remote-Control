package app.privateserver.mobile;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;
import android.widget.Toast;
import java.io.IOException;
import java.util.Locale;

/** Files the app saves in the phone's Downloads folder, and opening them in whichever app handles them. */
final class PhoneStorage {
    private static final String FOLDER = Environment.DIRECTORY_DOWNLOADS + "/Private Remote Control";
    private static final String UNKNOWN = "application/octet-stream";

    private PhoneStorage() {}

    /** Before Android 10 an app cannot add to Downloads without a storage permission, so the owner picks the place. */
    static boolean savesDirectly() { return Build.VERSION.SDK_INT >= 29; }

    static String mime(String name) {
        int dot = name.lastIndexOf('.');
        String mime = dot < 0 ? null
            : MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(Locale.ROOT));
        return mime == null ? UNKNOWN : mime;
    }

    /** The new file stays hidden from other apps until {@link #publish}. */
    @TargetApi(29) static Uri create(Context context, String name, String subfolder) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mime(name));
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, directory(subfolder));
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri created;
        try { created = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values); }
        catch (IllegalArgumentException | IllegalStateException refused) {
            throw new AppError(R.string.phone_save_location_unavailable, refused);
        }
        if (created == null) throw new AppError(R.string.phone_save_location_unavailable);
        return created;
    }

    @TargetApi(29) static void publish(Context context, Uri file) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.IS_PENDING, 0);
        context.getContentResolver().update(file, values, null, null);
    }

    /** True when an earlier run of a folder download already saved this file in full. */
    @TargetApi(29) static boolean saved(Context context, String name, String subfolder, long size) {
        String filter = MediaStore.MediaColumns.DISPLAY_NAME + "=? AND " + MediaStore.MediaColumns.RELATIVE_PATH + "=? AND "
            + MediaStore.MediaColumns.SIZE + "=?";
        try (Cursor match = context.getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.MediaColumns._ID}, filter,
                new String[]{name, directory(subfolder) + "/", Long.toString(size)}, null)) {
            return match != null && match.getCount() > 0;
        }
    }

    /** Android renames hidden folders, so use the name it will use. */
    private static String directory(String subfolder) {
        return subfolder.isEmpty() ? FOLDER : FOLDER + ("/" + subfolder).replace("/.", "/_");
    }

    static void delete(Context context, Uri file) {
        ContentResolver resolver = context.getContentResolver();
        try {
            if (DocumentsContract.isDocumentUri(context, file)) DocumentsContract.deleteDocument(resolver, file);
            else resolver.delete(file, null, null);
        } catch (Exception alreadyGone) { /* Nothing is left to delete. */ }
    }

    static void open(Activity activity, Uri file, String name) {
        if (missing(activity, file)) return;
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(file, mime(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { activity.startActivity(view); }
        catch (ActivityNotFoundException none) {
            Toast.makeText(activity, R.string.no_app_for_file_type, Toast.LENGTH_LONG).show();
        }
    }

    static void share(Activity activity, Uri file, String name) {
        if (missing(activity, file)) return;
        Intent send = new Intent(Intent.ACTION_SEND).setType(mime(name)).putExtra(Intent.EXTRA_STREAM, file)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newUri(activity.getContentResolver(), name, file));
        activity.startActivity(Intent.createChooser(send, activity.getString(R.string.share)));
    }

    private static boolean missing(Activity activity, Uri file) {
        try (android.os.ParcelFileDescriptor there = activity.getContentResolver().openFileDescriptor(file, "r")) {
            if (there != null) return false;
        } catch (Exception gone) { /* Deleted or moved on the phone since the download. */ }
        Toast.makeText(activity, R.string.phone_file_gone, Toast.LENGTH_LONG).show();
        return true;
    }
}
