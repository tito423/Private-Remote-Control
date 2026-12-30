package app.privateserver.mobile;

/**
 * The part of the laptop monitor one stream frame shows. While the phone is zoomed in, the
 * laptop sends only the visible part at its own pixels, so text stays sharp; a region with
 * no width is the whole monitor.
 */
final class StreamRegion {
    /** A view this close to the whole monitor is the whole monitor. */
    private static final double WHOLE_SPAN = .995;
    /** Smaller view changes than this are not worth a new request. */
    private static final double SAME_VIEW = .005;

    final int x, y, width, height, desktopWidth, desktopHeight;

    StreamRegion(int x, int y, int width, int height, int desktopWidth, int desktopHeight) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.desktopWidth = desktopWidth;
        this.desktopHeight = desktopHeight;
    }

    /** Null when the laptop sent a region that does not fit its own monitor. */
    static StreamRegion of(int x, int y, int width, int height, int desktopWidth, int desktopHeight) {
        if (desktopWidth < 1 || desktopHeight < 1) return null;
        if (width <= 0 || height <= 0) return new StreamRegion(0, 0, 0, 0, desktopWidth, desktopHeight);
        if (x < 0 || y < 0 || x + width > desktopWidth || y + height > desktopHeight) return null;
        return new StreamRegion(x, y, width, height, desktopWidth, desktopHeight);
    }

    boolean whole() { return width <= 0 || height <= 0; }

    /** Left, top, right and bottom of this region when the whole monitor is drawn at the given rectangle. */
    float[] place(float left, float top, float monitorWidth, float monitorHeight) {
        float scaleX = monitorWidth / desktopWidth, scaleY = monitorHeight / desktopHeight;
        return new float[]{left + x * scaleX, top + y * scaleY,
            left + (x + width) * scaleX, top + (y + height) * scaleY};
    }

    /**
     * The monitor fractions {x, y, width, height} a view of the given size shows when the monitor
     * is drawn at left/top with the given size; null when it shows the whole monitor.
     */
    static double[] visible(float left, float top, float monitorWidth, float monitorHeight, int viewWidth, int viewHeight) {
        if (monitorWidth <= 0 || monitorHeight <= 0) return null;
        double x0 = clamp(-left / monitorWidth), y0 = clamp(-top / monitorHeight);
        double x1 = clamp((viewWidth - left) / monitorWidth), y1 = clamp((viewHeight - top) / monitorHeight);
        if (x1 - x0 >= WHOLE_SPAN && y1 - y0 >= WHOLE_SPAN) return null;
        return new double[]{x0, y0, x1 - x0, y1 - y0};
    }

    static boolean sameView(double[] first, double[] second) {
        if (first == null || second == null) return first == second;
        for (int i = 0; i < 4; i++) if (Math.abs(first[i] - second[i]) > SAME_VIEW) return false;
        return true;
    }

    private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }
}
