package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import com.freerdp.freerdpcore.services.LibFreeRDP;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

final class RdpSession implements LibFreeRDP.Callbacks {
    interface Display {
        void ready();
        void frame(Bitmap frame);
        void ended(boolean failure);
        default void clipboardText(String value) {}
        default void clipboardImage(byte[] png) {}
    }

    private final Context context;
    private final String host,pin,account;
    private final int port;
    private final boolean clipboardAllowed;
    private final boolean audioAllowed;
    private final Display display;
    private volatile String password;
    private volatile long handle;
    private volatile boolean clipboardActive;
    private Bitmap screen;
    private long lastFrame;
    private double mouseX = .5,mouseY = .5;

    RdpSession(Context context,JSONObject server,String account,String password,boolean clipboardEnabled,boolean audioEnabled,Display display) {
        this.context = context;
        this.host = server.optString("host");
        this.pin = server.optString("fingerprint");
        this.port = server.optInt("port");
        this.account = account;
        this.password = password;
        this.clipboardAllowed = clipboardEnabled;
        this.clipboardActive = clipboardEnabled;
        this.audioAllowed = audioEnabled;
        this.display = display;
        if (!host.matches("100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\.(25[0-5]|2[0-4][0-9]|1?[0-9]{1,2})\\.(25[0-5]|2[0-4][0-9]|1?[0-9]{1,2})")
                || !pin.matches("[a-fA-F0-9]{64}") || port < 1 || port > 65535) {
            throw new AppError.InvalidInput(R.string.unverified_windows_sign_in);
        }
    }

    synchronized boolean start() {
        if (!LibFreeRDP.supported()) return false;
        handle = LibFreeRDP.create(context,this);
        if (handle == 0) return false;
        List<String> args = new ArrayList<>();
        args.add("freerdp");
        args.add("/v:" + host + ":" + port);
        args.add("/sec:nla");
        args.add("/cert:fingerprint:sha256:" + pin);
        args.add("/size:1280x800");
        args.add("/bpp:32");
        args.add("/network:wan");
        args.add("/log-level:OFF");
        args.add(clipboardAllowed ? "+clipboard" : "-clipboard");
        args.add(audioAllowed ? "/audio-mode:0" : "/audio-mode:2");
        if (audioAllowed) args.add("/sound");
        return LibFreeRDP.connect(handle,args.toArray(new String[0]));
    }

    void close() {
        long active;
        synchronized (this) { active = handle; handle = 0; password = ""; }
        if (active != 0) LibFreeRDP.close(active);
    }

    void setClipboardActive(boolean enabled) {
        clipboardActive = clipboardAllowed && enabled;
    }

    synchronized boolean sendClipboardText(String value) {
        long id = handle;
        if (id == 0 || !clipboardActive || value == null) return false;
        return LibFreeRDP.sendClipboardText(id,value);
    }

    synchronized boolean sendClipboardImage(byte[] png) {
        long id = handle;
        if (id == 0 || !clipboardActive || png == null || png.length == 0) return false;
        return LibFreeRDP.sendClipboardImage(id,png);
    }

    synchronized void sendCtrlAltDel() {
        long id = handle;
        if (id == 0) return;
        chord(id,46,2 | 4);
    }

    @Override public boolean authenticate(StringBuilder user,StringBuilder domain,StringBuilder secret) {
        String current = password;
        if (handle == 0 || current.isEmpty()) return false;
        int separator = account.indexOf('\\');
        user.setLength(0); domain.setLength(0); secret.setLength(0);
        if (separator > 0) { domain.append(account,0,separator); user.append(account.substring(separator + 1)); }
        else user.append(account);
        secret.append(current);
        return true;
    }

    @Override public void ready() { password = ""; display.ready(); }
    @Override public void ended(boolean failure) { password = ""; display.ended(failure); }

    @Override public void clipboardText(String value) {
        if (handle != 0 && clipboardActive && value != null) display.clipboardText(value);
    }

    @Override public void clipboardImage(byte[] png) {
        if (handle != 0 && clipboardActive && png != null && png.length > 0) display.clipboardImage(png);
    }

    @Override public synchronized void size(int width,int height) {
        if (handle != 0 && width > 0 && height > 0 && width <= 4096 && height <= 4096) {
            screen = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            lastFrame = 0;
        }
    }

    @Override public synchronized void update(int x,int y,int width,int height) {
        long current = handle;
        if (current == 0 || screen == null || x < 0 || y < 0 || width <= 0 || height <= 0
            || width > screen.getWidth()-x || height > screen.getHeight()-y) return;
        LibFreeRDP.draw(current,screen,x,y,width,height);
        long now = SystemClock.elapsedRealtime();
        if (lastFrame == 0 || now - lastFrame >= 50) {
            lastFrame = now;
            display.frame(screen.copy(Bitmap.Config.ARGB_8888,false));
        }
    }

    synchronized void send(JSONArray events) {
        long id = handle;
        if (id == 0 || screen == null) return;
        for (int index = 0; index < events.length(); index++) {
            JSONObject event = events.optJSONObject(index);
            int px = DesktopPointer.pixel(mouseX,screen.getWidth()), py = DesktopPointer.pixel(mouseY,screen.getHeight());
            switch (event.optString("op")) {
                case "move":
                    mouseX = event.optDouble("x");
                    mouseY = event.optDouble("y");
                    LibFreeRDP.pointer(id,DesktopPointer.pixel(mouseX,screen.getWidth()),DesktopPointer.pixel(mouseY,screen.getHeight()),0x0800);
                    break;
                case "left-down": LibFreeRDP.pointer(id,px,py,0x9000); break;
                case "left-up": LibFreeRDP.pointer(id,px,py,0x1000); break;
                case "right-down": LibFreeRDP.pointer(id,px,py,0xa000); break;
                case "right-up": LibFreeRDP.pointer(id,px,py,0x2000); break;
                case "wheel":
                    wheel(id,px,py,0x0200,event.optInt("delta"));
                    wheel(id,px,py,0x0400,event.optInt("deltaX"));
                    break;
                case "key": chord(id,event.optInt("key"),event.optInt("mod")); break;
                case "text":
                    String text = event.optString("text");
                    for (int position = 0; position < text.length(); position++) {
                        char character = text.charAt(position);
                        if (character == '\n') chord(id,13,0);
                        else if (character == '\t') chord(id,9,0);
                        else if (!Character.isISOControl(character)) {
                            LibFreeRDP.unicode(id,character,true); LibFreeRDP.unicode(id,character,false);
                        }
                    }
                    break;
            }
        }
    }

    private static void wheel(long id,int x,int y,int flag,int delta) {
        int rotation = delta > 0 ? 120 : 0x0188;
        for (int count = 0; count < Math.abs(delta); count++) LibFreeRDP.pointer(id,x,y,flag | rotation);
    }

    private static void chord(long id,int key,int mask) {
        int[] modifiers = {16,17,18,91};
        for (int index = 0; index < modifiers.length; index++) if ((mask & (1 << index)) != 0) LibFreeRDP.key(id,modifiers[index],true);
        LibFreeRDP.key(id,key,true);
        LibFreeRDP.key(id,key,false);
        for (int index = modifiers.length-1; index >= 0; index--) if ((mask & (1 << index)) != 0) LibFreeRDP.key(id,modifiers[index],false);
    }
}
