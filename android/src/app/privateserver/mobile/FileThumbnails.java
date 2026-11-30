package app.privateserver.mobile;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class FileThumbnails {
    private static final int THUMB_MAX_BYTES = 600 * 1024;
    private static final int FALLBACK_MAX_BYTES = 2 * 1024 * 1024;

    private static boolean isImage(String path) {
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
            || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp") || lower.endsWith(".heic");
    }
    private static final int TAG_KEY = 0x50535401;
    private static final int TAG_FUTURE = 0x50535402;

    private final LruCache<String, Bitmap> cache;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    FileThumbnails() {
        long maxMemory = Runtime.getRuntime().maxMemory();
        int bytes = (int) Math.min(18L * 1024 * 1024, Math.max(4L * 1024 * 1024, maxMemory / 8));
        cache = new LruCache<String, Bitmap>(bytes) {
            @Override protected int sizeOf(String key, Bitmap value) {
                return value.getAllocationByteCount();
            }
        };
    }

    void load(Remote remote, String root, String path, String version, long fileSize, int targetPx,
              ImageView imageView, View fallbackView) {
        cancel(imageView);
        if (remote == null || root == null || path == null || fileSize <= 0) {
            imageView.setImageDrawable(null);
            imageView.setVisibility(View.GONE);
            if (fallbackView != null) fallbackView.setVisibility(View.VISIBLE);
            return;
        }
        final String key = root + "\0" + path + "\0" + (version == null ? "" : version) + "\0" + targetPx;
        imageView.setTag(TAG_KEY, key);
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            imageView.setImageBitmap(cached);
            imageView.setVisibility(View.VISIBLE);
            if (fallbackView != null) fallbackView.setVisibility(View.GONE);
            return;
        }
        imageView.setImageDrawable(null);
        imageView.setVisibility(View.GONE);
        if (fallbackView != null) fallbackView.setVisibility(View.VISIBLE);

        Future<?> task = pool.submit(() -> {
            HttpURLConnection connection = null;
            try {
                if (Thread.currentThread().isInterrupted()) return;
                // Server-made 320 px JPEG (~15 KB). Only small photos fall back to the full file,
                // so a 12k-photo grid never pulls megabytes per cell or decodes huge bitmaps.
                byte[] raw = null;
                try {
                    connection = remote.connection("GET", remote.link("thumb", root, path));
                    Remote.requireOk(connection);
                    raw = readBounded(connection.getInputStream(), THUMB_MAX_BYTES);
                } catch (Exception thumbFailed) {
                    if (connection != null) { connection.disconnect(); connection = null; }
                    if (Thread.currentThread().isInterrupted() || fileSize > FALLBACK_MAX_BYTES
                        || !isImage(path)) return;
                    connection = remote.connection("GET", remote.link("file", root, path));
                    Remote.requireOk(connection);
                    if (connection.getContentLengthLong() > FALLBACK_MAX_BYTES) return;
                    raw = readBounded(connection.getInputStream(), FALLBACK_MAX_BYTES);
                }
                if (raw == null || raw.length == 0 || Thread.currentThread().isInterrupted()) return;

                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return;

                BitmapFactory.Options decode = new BitmapFactory.Options();
                decode.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, targetPx);
                decode.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap decoded = BitmapFactory.decodeByteArray(raw, 0, raw.length, decode);
                if (decoded == null || Thread.currentThread().isInterrupted()) return;
                cache.put(key, decoded);
                ui.post(() -> {
                    if (key.equals(imageView.getTag(TAG_KEY))) {
                        imageView.setImageBitmap(decoded);
                        imageView.setVisibility(View.VISIBLE);
                        if (fallbackView != null) fallbackView.setVisibility(View.GONE);
                    }
                });
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
        imageView.setTag(TAG_FUTURE, task);
    }

    void cancel(ImageView imageView) {
        if (imageView == null) return;
        Object existing = imageView.getTag(TAG_FUTURE);
        if (existing instanceof Future<?>) ((Future<?>) existing).cancel(true);
        imageView.setTag(TAG_FUTURE, null);
        imageView.setTag(TAG_KEY, null);
    }

    void trim() {
        cache.evictAll();
    }

    void shutdown() {
        pool.shutdownNow();
        cache.evictAll();
    }

    private static byte[] readBounded(InputStream stream, int maxBytes) throws Exception {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
            byte[] buf = new byte[8192];
            int count;
            while ((count = in.read(buf)) != -1) {
                if (Thread.currentThread().isInterrupted()) return null;
                if (out.size() + count > maxBytes) return null;
                out.write(buf, 0, count);
            }
            return out.toByteArray();
        }
    }

    private static int sampleSize(int width, int height, int targetPx) {
        int sample = 1;
        int req = Math.max(48, targetPx);
        while ((width / sample) >= req * 2 && (height / sample) >= req * 2) sample *= 2;
        return sample;
    }
}
