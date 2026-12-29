package app.privateserver.mobile;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

public final class ClipboardDeliveryTest {
    public static void main(String[] args) throws Exception {
        ClipboardDelivery delivery = new ClipboardDelivery();
        for (String hash : new String[]{"text-hash", "image-hash"}) {
            AtomicInteger attempts = new AtomicInteger();
            try {
                delivery.sendIfChanged("viewer", hash, false, () -> {
                    attempts.incrementAndGet();
                    throw new IOException("Temporary POST failure");
                });
                throw new AssertionError("The failed POST should propagate");
            } catch (IOException expected) {}
            check(delivery.sendIfChanged("viewer", hash, false, () -> attempts.incrementAndGet() > 0),
                    "A failed POST can be retried with the same clipboard");
            check(!delivery.sendIfChanged("viewer", hash, false, () -> attempts.incrementAndGet() > 0),
                    "A successful POST suppresses duplicates in the same session");
            check(attempts.get() == 2, "Exactly two network attempts");
            check(delivery.sendIfChanged("viewer", hash, true, () -> true), "Manual sending remains available");
            check(delivery.sendIfChanged("new-viewer", hash, false, () -> true), "A fresh viewer can sync identical content");
        }
        check(!delivery.sendIfChanged("rdp", "text-hash", false, () -> false), "RDP may refuse to send");
        check(delivery.sendIfChanged("rdp", "text-hash", false, () -> true), "RDP may retry its refusal");
        check(delivery.received("viewer", "received"), "Receive new content");
        check(!delivery.sendIfChanged("viewer", "received", false, () -> true), "Do not echo received content");
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
