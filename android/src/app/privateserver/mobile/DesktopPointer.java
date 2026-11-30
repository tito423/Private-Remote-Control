package app.privateserver.mobile;

final class DesktopPointer {
    static double absolute(double position, double start, double size, int pixels) {
        return pixels <= 1 ? 0 : clamp(((position - start) / size * pixels - .5) / (pixels - 1));
    }

    static double relative(double current, double delta, double size, int pixels) {
        // Keep the fractional position until the receiver rounds to a Windows pixel.
        return pixels <= 1 ? 0 : clamp(current + delta / (size / pixels) / (pixels - 1));
    }

    static float project(double normalized, double start, double size, int pixels) {
        return (float)(start + (normalized * (pixels - 1) + .5) * size / pixels);
    }

    static double fromPixel(int index, int pixels) {
        return pixels <= 1 ? 0 : clamp(index / (double)(pixels - 1));
    }

    static int pixel(double normalized, int pixels) {
        return (int)Math.round(clamp(normalized) * (pixels - 1));
    }

    private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }
}
