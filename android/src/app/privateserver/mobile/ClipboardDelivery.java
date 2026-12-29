package app.privateserver.mobile;

import java.util.concurrent.atomic.AtomicReference;

final class ClipboardDelivery {
    @FunctionalInterface
    interface Send {
        boolean run() throws Exception;
    }

    private record Content(String session, String hash) {}

    private final AtomicReference<Content> lastClipboardHash = new AtomicReference<>();

    synchronized boolean sendIfChanged(String session, String hash, boolean force, Send send) throws Exception {
        Content next = new Content(session, hash);
        if (!force && next.equals(lastClipboardHash.get())) return false;
        if (!send.run()) return false;
        lastClipboardHash.set(next);
        return true;
    }

    boolean received(String session, String hash) {
        Content next = new Content(session, hash);
        return !next.equals(lastClipboardHash.getAndSet(next));
    }
}
