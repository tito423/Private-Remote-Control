package com.freerdp.freerdpcore.services;

import android.content.Context;
import android.graphics.Bitmap;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

/** Minimal JNI binding for the upstream Apache-licensed FreeRDP Android core. */
public final class LibFreeRDP {
    public static final int MAX_CLIPBOARD_TEXT_BYTES = 1024 * 1024;
    public static final int MAX_CLIPBOARD_IMAGE_BYTES = 10 * 1024 * 1024;

    public interface Callbacks {
        boolean authenticate(StringBuilder user,StringBuilder domain,StringBuilder password);
        void size(int width,int height);
        void update(int x,int y,int width,int height);
        void ready();
        void ended(boolean failure);
        default void clipboardText(String value) {}
        default void clipboardImage(byte[] png) {}
    }

    private static final ConcurrentHashMap<Long,Callbacks> sessions = new ConcurrentHashMap<>();
    private static boolean loaded;

    public static synchronized boolean supported() {
        if (loaded) return true;
        if (android.os.Build.VERSION.SDK_INT < 29) return false;
        try {
            System.loadLibrary("freerdp-android");
            System.loadLibrary("freerdp-client3");
            System.loadLibrary("freerdp3");
            System.loadLibrary("winpr3");
            loaded = freerdp_get_jni_version().startsWith("3.");
            return loaded;
        } catch (LinkageError failure) { return false; }
    }

    public static long create(Context context,Callbacks callbacks) {
        long id = freerdp_new(context.getApplicationContext());
        if (id != 0) sessions.put(id,callbacks);
        return id;
    }

    public static boolean connect(long id,String[] arguments) {
        return freerdp_parse_arguments(id,arguments) && freerdp_connect(id);
    }

    public static void close(long id) {
        sessions.remove(id);
        freerdp_disconnect(id);
        freerdp_free(id);
    }

    public static void draw(long id,Bitmap bitmap,int x,int y,int width,int height) {
        freerdp_update_graphics(id,bitmap,x,y,width,height);
    }

    public static void pointer(long id,int x,int y,int flags) { freerdp_send_cursor_event(id,x,y,flags); }
    public static void key(long id,int value,boolean down) { freerdp_send_key_event(id,value,down); }
    public static void unicode(long id,char value,boolean down) { freerdp_send_unicodekey_event(id,value,down); }

    public static boolean sendClipboardText(long id,String value) {
        if (id == 0 || value == null) return false;
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_CLIPBOARD_TEXT_BYTES) return false;
        try { return freerdp_send_clipboard_data(id,value); }
        catch (UnsatisfiedLinkError ignored) { return false; }
    }

    public static boolean sendClipboardImage(long id,byte[] png) {
        if (id == 0 || png == null || png.length == 0 || png.length > MAX_CLIPBOARD_IMAGE_BYTES) return false;
        try { return freerdp_send_clipboard_image(id,png); }
        catch (UnsatisfiedLinkError ignored) { return false; }
    }

    private static native String freerdp_get_jni_version();
    private static native long freerdp_new(Context context);
    private static native void freerdp_free(long id);
    private static native boolean freerdp_parse_arguments(long id,String[] args);
    private static native boolean freerdp_connect(long id);
    private static native boolean freerdp_disconnect(long id);
    private static native boolean freerdp_update_graphics(long id,Bitmap bitmap,int x,int y,int width,int height);
    private static native boolean freerdp_send_cursor_event(long id,int x,int y,int flags);
    private static native boolean freerdp_send_key_event(long id,int key,boolean down);
    private static native boolean freerdp_send_unicodekey_event(long id,int key,boolean down);
    private static native boolean freerdp_send_clipboard_data(long id,String data);
    private static native boolean freerdp_send_clipboard_image(long id,byte[] data);

    private static boolean OnAuthenticate(long id,StringBuilder user,StringBuilder domain,StringBuilder password) {
        Callbacks handler = sessions.get(id);
        return handler != null && handler.authenticate(user,domain,password);
    }
    private static boolean OnGatewayAuthenticate(long id,StringBuilder user,StringBuilder domain,StringBuilder password) { return false; }
    private static int OnVerifyCertificateEx(long id,String host,long port,String cn,String subject,String issuer,String fingerprint,long flags) { return 0; }
    private static int OnVerifyChangedCertificateEx(long id,String host,long port,String cn,String subject,String issuer,String fingerprint,
            String oldSubject,String oldIssuer,String oldFingerprint,long flags) { return 0; }
    private static boolean OnExperimentalFeature(long id,int feature) { return false; }
    private static void OnPreConnect(long id) {}
    private static void OnConnectionSuccess(long id) { Callbacks handler = sessions.get(id); if (handler != null) handler.ready(); }
    private static void OnConnectionFailure(long id) { Callbacks handler = sessions.get(id); if (handler != null) handler.ended(true); }
    private static void OnDisconnecting(long id) {}
    private static void OnDisconnected(long id) { Callbacks handler = sessions.get(id); if (handler != null) handler.ended(false); }
    private static void OnSettingsChanged(long id,int width,int height,int bpp) { OnGraphicsResize(id,width,height,bpp); }
    private static void OnGraphicsResize(long id,int width,int height,int bpp) {
        Callbacks handler = sessions.get(id); if (handler != null) handler.size(width,height);
    }
    private static void OnGraphicsUpdate(long id,int x,int y,int width,int height) {
        Callbacks handler = sessions.get(id); if (handler != null) handler.update(x,y,width,height);
    }
    private static void OnRemoteClipboardChanged(long id,String value) {
        if (value == null || value.getBytes(StandardCharsets.UTF_8).length > MAX_CLIPBOARD_TEXT_BYTES) return;
        Callbacks handler = sessions.get(id);
        if (handler != null) handler.clipboardText(value);
    }
    private static void OnRemoteClipboardImageChanged(long id,byte[] value) {
        if (value == null || value.length == 0 || value.length > MAX_CLIPBOARD_IMAGE_BYTES) return;
        Callbacks handler = sessions.get(id);
        if (handler != null) handler.clipboardImage(value);
    }
    private static void OnPointerSet(long id,int[] pixels,int width,int height,int hotX,int hotY) {}
    private static void OnPointerSetNull(long id) {}
    private static void OnPointerSetDefault(long id) {}
    private static void OnReconnecting(long id) {}
    private static void OnRailWindowUpdate(long id,long window,int width,int height,int[] pixels) {}
    private static void OnRailWindowMove(long id,long window,int x,int y,int w,int h) {}
    private static void OnRailWindowHide(long id,long window) {}
    private static void OnRailWindowDestroy(long id,long window) {}
    private static void OnRailSessionEnd(long id) {}
    private static void OnRailMonitoredDesktop(long id,long[] windows,long active) {}
}
