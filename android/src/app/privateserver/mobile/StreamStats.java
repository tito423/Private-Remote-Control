package app.privateserver.mobile;

/** Settings and display rules shared by the stream card and its options. */
final class StreamStats {
    static final int UNKNOWN = -1;
    static final int MIN_OPACITY = 40, MAX_OPACITY = 100, DEFAULT_OPACITY = 85;

    // Below 15 FPS movement looks choppy; 24 FPS is the next fluid capture preset.
    static final int WEAK_FPS = 15, GOOD_FPS = 24;
    // Above 200 ms remote input feels delayed; up to 100 ms stays responsive.
    static final int WEAK_RTT_MS = 200, GOOD_RTT_MS = 100;
    // Give recovery time to settle and avoid flashing the card on brief improvements.
    static final long RECOVERY_MS = 5_000;
    // Occasional local replacements can be harmless; three per second indicate sustained loss.
    private static final int WEAK_LOCAL_DROPS_PER_SECOND = 3;

    enum Mode { OFF, ALWAYS, AUTO }
    enum Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }
    enum Style { COMPACT, DETAILED }
    enum Size { SMALL, NORMAL, LARGE }
    enum Tone { NEUTRAL, GOOD, CAUTION, WEAK }
    enum Route { UNKNOWN, DIRECT, RELAY }

    enum Item {
        FPS(1), LATENCY(2), BITRATE(4), QUALITY(8), CONNECTION(16), SKIPPED(32);

        final int bit;
        Item(int bit) { this.bit = bit; }
    }

    static final int DEFAULT_ITEMS = Item.FPS.bit | Item.LATENCY.bit | Item.BITRATE.bit;

    record Options(Mode mode, Corner corner, Style style, Size size, int opacity, int items) {
        boolean includes(Item item) { return (items & item.bit) != 0; }
    }

    record Reading(int fps, long rtt, int kbps, int width, int height, int quality,
                   Route route, int skipped, int skippedPerSecond) {}

    static Tone fpsTone(int fps) {
        return fps < 0 ? Tone.NEUTRAL : fps < WEAK_FPS ? Tone.WEAK : fps < GOOD_FPS ? Tone.CAUTION : Tone.GOOD;
    }

    static Tone latencyTone(long rtt) {
        return rtt < 0 ? Tone.NEUTRAL : rtt > WEAK_RTT_MS ? Tone.WEAK : rtt > GOOD_RTT_MS ? Tone.CAUTION : Tone.GOOD;
    }

    static Tone skippedTone(int rate) {
        return rate < 0 ? Tone.NEUTRAL : rate == 0 ? Tone.GOOD
            : rate < WEAK_LOCAL_DROPS_PER_SECOND ? Tone.CAUTION : Tone.WEAK;
    }

    static final class Visibility {
        private boolean weak;
        private long hideAt;

        boolean update(Mode mode, boolean active, boolean reconnecting, Reading reading, long now) {
            if (!active && !reconnecting) {
                weak = false;
                hideAt = 0;
                return false;
            }
            if (reconnecting || fpsTone(reading.fps()) == Tone.WEAK || latencyTone(reading.rtt()) == Tone.WEAK) {
                weak = true;
                hideAt = 0;
            } else if (weak && reading.fps() >= 0) {
                // After reconnecting, wait for the first frame-rate sample before starting the timer.
                weak = false;
                hideAt = now + RECOVERY_MS;
            }
            return mode == Mode.ALWAYS || (mode == Mode.AUTO && (weak || now < hideAt));
        }

        long hideAt() { return hideAt; }
    }
}
