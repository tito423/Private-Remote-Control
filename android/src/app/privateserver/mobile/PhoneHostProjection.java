package app.privateserver.mobile;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/** Owns one Android-approved projection. Run on a worker handler for the entire session. */
final class PhoneHostProjection implements AutoCloseable {
    interface Listener {
        // Return promptly. The transport is responsible for its own bounded queue and revocation.
        void onJpeg(byte[] jpeg);
        void onStopped();
    }

    private static final long FRAME_INTERVAL_MS = 80;

    private final Context context;
    private final MediaProjection projection;
    private final Handler worker;
    private final Listener listener;
    private final DisplayManager displays;
    private final KeyguardManager keyguard;
    private final PowerManager power;
    private final int density;
    private final ByteArrayOutputStream jpeg = new ByteArrayOutputStream(128 * 1024);
    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() { close(); }

        @Override public void onCapturedContentResize(int width, int height) {
            resizeOrStop(width, height);
        }
    };
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) {}

        @Override public void onDisplayChanged(int id) {
            if (id != Display.DEFAULT_DISPLAY || closed) return;
            try {
                Point size = displaySize();
                resizeOrStop(size.x, size.y);
            } catch (RuntimeException error) {
                close();
            }
        }
    };
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) close();
        }
    };

    private VirtualDisplay display;
    private ImageReader reader;
    private Bitmap bitmap;
    private ByteBuffer packedPixels;
    private boolean closed;
    private boolean callbackRegistered;
    private boolean displayListenerRegistered;
    private boolean screenReceiverRegistered;
    private long nextFrameAt;
    private int quality = PhoneHostFrames.INITIAL_QUALITY;

    private PhoneHostProjection(Context context, MediaProjection projection, Handler worker,
                                Listener listener) {
        this.context = context.getApplicationContext();
        this.projection = projection;
        this.worker = worker;
        this.listener = listener;
        displays = this.context.getSystemService(DisplayManager.class);
        keyguard = this.context.getSystemService(KeyguardManager.class);
        power = this.context.getSystemService(PowerManager.class);
        density = context.getResources().getDisplayMetrics().densityDpi;
    }

    /** Call after fresh Android consent and after the service enters mediaProjection foreground mode. */
    static PhoneHostProjection start(Context context, MediaProjection projection, Handler worker,
                                     Listener listener) {
        PhoneHostProjection capture = new PhoneHostProjection(context, projection, worker, listener);
        capture.requireWorker();
        try {
            capture.begin();
            return capture;
        } catch (RuntimeException error) {
            capture.release();
            throw error;
        }
    }

    private void begin() {
        if (!canCapture()) throw new IllegalStateException("Phone is locked or screen is off");
        projection.registerCallback(projectionCallback, worker);
        callbackRegistered = true;
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(screenOff, filter, null, worker, Context.RECEIVER_NOT_EXPORTED);
        } else {
            context.registerReceiver(screenOff, filter, null, worker);
        }
        screenReceiverRegistered = true;
        if (Build.VERSION.SDK_INT < 34) {
            displays.registerDisplayListener(displayListener, worker);
            displayListenerRegistered = true;
        }
        Point size = displaySize();
        reader = newReader(size.x, size.y);
        display = projection.createVirtualDisplay("Private Remote Control", reader.getWidth(), reader.getHeight(),
            density, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, worker);
        if (display == null) throw new IllegalStateException("Android did not create the capture display");
    }

    @SuppressWarnings("deprecation")
    private Point displaySize() {
        Display source = displays.getDisplay(Display.DEFAULT_DISPLAY);
        if (source == null) throw new IllegalStateException("Android display is unavailable");
        Point size = new Point();
        source.getRealSize(size);
        return size;
    }

    private ImageReader newReader(int width, int height) {
        int longest = Math.max(width, height);
        ImageReader result = ImageReader.newInstance(PhoneHostFrames.scaledEdge(width, longest),
            PhoneHostFrames.scaledEdge(height, longest), PixelFormat.RGBA_8888, 2);
        result.setOnImageAvailableListener(this::onImage, worker);
        return result;
    }

    private void resizeOrStop(int width, int height) {
        if (closed || display == null || width < 1 || height < 1) return;
        int longest = Math.max(width, height);
        if (reader.getWidth() == PhoneHostFrames.scaledEdge(width, longest)
                && reader.getHeight() == PhoneHostFrames.scaledEdge(height, longest)) return;
        try {
            ImageReader previous = reader;
            reader = newReader(width, height);
            try {
                display.resize(reader.getWidth(), reader.getHeight(), density);
                display.setSurface(reader.getSurface());
            } finally {
                previous.close();
                clearPixels();
            }
        } catch (RuntimeException error) {
            close();
        }
    }

    private void onImage(ImageReader source) {
        if (closed || source != reader) return;
        if (!canCapture()) {
            close();
            return;
        }
        byte[] frame;
        try (Image image = source.acquireLatestImage()) {
            long now = SystemClock.uptimeMillis();
            if (image == null || now < nextFrameAt) return;
            nextFrameAt = now + FRAME_INTERVAL_MS;
            frame = encode(image);
        } catch (RuntimeException error) {
            close();
            return;
        }
        if (!canCapture()) {
            close();
            return;
        }
        if (frame != null) {
            try {
                listener.onJpeg(frame);
            } catch (RuntimeException error) {
                close();
            }
        }
    }

    private byte[] encode(Image image) {
        Image.Plane plane = image.getPlanes()[0];
        int width = image.getWidth();
        int height = image.getHeight();
        int rowBytes = width * 4;
        if (plane.getPixelStride() != 4 || plane.getRowStride() < rowBytes) return null;
        ByteBuffer source = plane.getBuffer();
        if (plane.getRowStride() != rowBytes) {
            if (packedPixels == null) packedPixels = ByteBuffer.allocateDirect(rowBytes * height);
            PhoneHostFrames.packRows(source, packedPixels, plane.getRowStride(), rowBytes, height);
            source = packedPixels;
        }
        if (bitmap == null) bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.copyPixelsFromBuffer(source);
        jpeg.reset();
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, jpeg)) return null;
        quality = PhoneHostFrames.nextQuality(quality, jpeg.size());
        return jpeg.size() == 0 || jpeg.size() > PhoneHostFrames.MAX_JPEG_BYTES ? null : jpeg.toByteArray();
    }

    private boolean canCapture() {
        return power.isInteractive() && !keyguard.isKeyguardLocked();
    }

    private void requireWorker() {
        if (Looper.myLooper() != worker.getLooper()) {
            throw new IllegalStateException("Projection must run on its worker thread");
        }
    }

    @Override public void close() {
        requireWorker();
        if (closed) return;
        release();
        listener.onStopped();
    }

    private void release() {
        closed = true;
        if (screenReceiverRegistered) context.unregisterReceiver(screenOff);
        if (displayListenerRegistered) displays.unregisterDisplayListener(displayListener);
        if (callbackRegistered) projection.unregisterCallback(projectionCallback);
        projection.stop();
        if (display != null) display.release();
        if (reader != null) reader.close();
        clearPixels();
    }

    private void clearPixels() {
        if (bitmap != null) bitmap.recycle();
        bitmap = null;
        packedPixels = null;
    }
}
