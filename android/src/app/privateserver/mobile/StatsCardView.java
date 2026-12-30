package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.BidiFormatter;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextDirectionHeuristics;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import static app.privateserver.mobile.StreamStats.*;

/** Interactive overlay, positioned in the desktop viewport above the picture. */
final class StatsCardView extends TextView {
    private static final int INSET_DP = 8;
    // Allow space for the full pointer and for taps near its tip.
    private static final int CURSOR_CLEARANCE_DP = 26;
    private static final int TEXT_COLOR = 0xFFF4F8EF;

    private final StreamStats.Visibility autoVisibility = new StreamStats.Visibility();
    private final Runnable hideAfterRecovery = this::refresh;
    private final GradientDrawable background;
    private final GestureDetector gestures;
    private Reading reading = new Reading(UNKNOWN, UNKNOWN, UNKNOWN, 0, 0, UNKNOWN, Route.UNKNOWN, UNKNOWN, UNKNOWN);
    private Options options;
    private boolean active, reconnecting, requestedVisible, dragging;
    private int topClearance;
    private float cursorX = Float.NaN, cursorY = Float.NaN;
    private float dragStartX, dragStartY;

    StatsCardView(Context context, Runnable openOptions) {
        super(context);
        background = Design.shape(context, 0xFF0B110B, 10, 0x66FFFFFF);
        setBackground(background);
        setTextColor(TEXT_COLOR);
        setTextDirection(TEXT_DIRECTION_LOCALE);
        setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        setEllipsize(TextUtils.TruncateAt.END);
        setPadding(dp(10), dp(5), dp(10), dp(5));
        setShadowLayer(dp(2), 0, 0, Color.BLACK);
        setFocusable(true);
        setContentDescription(context.getString(R.string.stats_card_desc));
        setVisibility(GONE);
        setOnClickListener(view -> {
            AppSettings.statsStyle(options.style() == Style.COMPACT ? Style.DETAILED : Style.COMPACT);
            refresh();
        });
        setOnLongClickListener(view -> { openOptions.run(); return true; });
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) {
                dragStartX = getX();
                dragStartY = getY();
                return true;
            }

            @Override public boolean onSingleTapUp(MotionEvent event) { return performClick(); }

            @Override public void onLongPress(MotionEvent event) { performLongClick(); }

            @Override public boolean onScroll(MotionEvent start, MotionEvent end, float dx, float dy) {
                if (start == null) return false;
                dragTo(dragStartX + end.getRawX() - start.getRawX(), dragStartY + end.getRawY() - start.getRawY());
                return true;
            }
        });
    }

    void update(boolean active, boolean reconnecting, Reading reading) {
        this.active = active;
        this.reconnecting = reconnecting;
        this.reading = reading;
        refresh();
    }

    void refresh() {
        Options previous = options;
        options = AppSettings.streamStats();
        long now = SystemClock.elapsedRealtime();
        requestedVisible = autoVisibility.update(options.mode(), active, reconnecting, reading, now);
        removeCallbacks(hideAfterRecovery);
        long hideAt = autoVisibility.hideAt();
        if (options.mode() == Mode.AUTO && requestedVisible && hideAt > now) {
            postDelayed(hideAfterRecovery, hideAt - now);
        }
        if (previous == null || previous.corner() != options.corner()) anchor();
        if (requestedVisible) render();
        updateOcclusion();
    }

    void topClearance(int pixels) {
        if (topClearance == pixels) return;
        topClearance = pixels;
        if (options != null) anchor();
    }

    void cursor(float x, float y) {
        boolean same = (Float.isNaN(cursorX) && Float.isNaN(x) && Float.isNaN(cursorY) && Float.isNaN(y))
            || (Math.round(cursorX) == Math.round(x) && Math.round(cursorY) == Math.round(y));
        if (same) return;
        cursorX = x;
        cursorY = y;
        updateOcclusion();
    }

    private void updateOcclusion() {
        int clearance = dp(CURSOR_CLEARANCE_DP);
        boolean laidOut = getWidth() > 0 && getHeight() > 0;
        boolean covered = laidOut && !Float.isNaN(cursorX) && !Float.isNaN(cursorY)
            && cursorX >= getX() - clearance && cursorX <= getX() + getWidth() + clearance
            && cursorY >= getY() - clearance && cursorY <= getY() + getHeight() + clearance;
        // A hidden card lets the existing screen gestures reach the pointer and its surroundings.
        setVisibility(!requestedVisible ? GONE : covered && !dragging ? INVISIBLE : VISIBLE);
        setAlpha(1f);
    }

    private void anchor() {
        Corner corner = options.corner();
        int vertical = corner == Corner.TOP_LEFT || corner == Corner.TOP_RIGHT ? Gravity.TOP : Gravity.BOTTOM;
        int horizontal = corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_LEFT ? Gravity.LEFT : Gravity.RIGHT;
        int inset = dp(INSET_DP);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, vertical | horizontal);
        params.setMargins(inset, inset + topClearance, inset, inset);
        setLayoutParams(params);
    }

    private void dragTo(float x, float y) {
        if (!(getParent() instanceof FrameLayout viewport)) return;
        dragging = true;
        int inset = dp(INSET_DP);
        float maxX = Math.max(inset, viewport.getWidth() - getWidth() - inset);
        int minY = inset + topClearance;
        float maxY = Math.max(minY, viewport.getHeight() - getHeight() - inset);
        setX(Math.max(inset, Math.min(x, maxX)));
        setY(Math.max(minY, Math.min(y, maxY)));
        updateOcclusion();
    }

    private void finishDrag(boolean save) {
        dragging = false;
        if (save && getParent() instanceof FrameLayout viewport) {
            boolean left = getX() + getWidth() / 2f <= viewport.getWidth() / 2f;
            boolean top = getY() + getHeight() / 2f <= (viewport.getHeight() + topClearance) / 2f;
            AppSettings.statsCorner(top ? (left ? Corner.TOP_LEFT : Corner.TOP_RIGHT)
                : (left ? Corner.BOTTOM_LEFT : Corner.BOTTOM_RIGHT));
        }
        setTranslationX(0f);
        setTranslationY(0f);
        refresh();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        gestures.onTouchEvent(event);
        int action = event.getActionMasked();
        if (dragging && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            finishDrag(action == MotionEvent.ACTION_UP);
        }
        return true;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        updateOcclusion();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(hideAfterRecovery);
        super.onDetachedFromWindow();
    }

    private record Metric(int label, String value, Tone tone) {}

    private void render() {
        boolean detailed = options.style() == Style.DETAILED;
        int textSp = switch (options.size()) { case SMALL -> 10; case NORMAL -> 12; case LARGE -> 16; };
        setTextSize(textSp);
        setMaxLines(detailed ? Item.values().length : 1);
        int alpha = Math.round(255 * options.opacity() / 100f);
        background.setColor((alpha << 24) | 0x0B110B);
        SpannableStringBuilder text = new SpannableStringBuilder();
        List<Metric> metrics = metrics();
        for (Metric metric : metrics) {
            if (text.length() > 0) text.append(detailed ? "\n" : "  •  ");
            if (detailed) {
                int start = text.length();
                text.append("●  ");
                text.setSpan(new ForegroundColorSpan(color(metric.tone())), start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.append(metric.label() == 0 ? metric.value() : str(R.string.stats_item_value, str(metric.label()), metric.value()));
            } else {
                text.append(metric.value());
            }
        }
        if (text.length() == 0) text.append(str(R.string.stats_no_data));
        setText(text);
    }

    private List<Metric> metrics() {
        List<Metric> values = new ArrayList<>(Item.values().length);
        if (reconnecting) {
            values.add(new Metric(0, str(R.string.stats_reconnecting), Tone.WEAK));
            return values;
        }
        BidiFormatter bidi = BidiFormatter.getInstance(getResources().getConfiguration().getLocales().get(0));
        if (options.includes(Item.FPS) && reading.fps() >= 0) {
            values.add(new Metric(R.string.stats_fps, bidi.unicodeWrap(str(R.string.stats_fps_value, reading.fps()), TextDirectionHeuristics.LTR), fpsTone(reading.fps())));
        }
        if (options.includes(Item.LATENCY) && reading.rtt() >= 0) {
            values.add(new Metric(R.string.stats_latency, bidi.unicodeWrap(str(R.string.stream_latency, reading.rtt()), TextDirectionHeuristics.LTR), latencyTone(reading.rtt())));
        }
        if (options.includes(Item.BITRATE) && reading.kbps() >= 0) {
            String rate = reading.kbps() >= 1000 ? str(R.string.stream_megabits, reading.kbps() / 1000.0)
                : str(R.string.stream_kilobits, reading.kbps());
            values.add(new Metric(R.string.stats_bitrate, bidi.unicodeWrap(rate, TextDirectionHeuristics.LTR), Tone.NEUTRAL));
        }
        if (options.includes(Item.QUALITY) && (reading.width() > 0 || reading.quality() >= 0)) {
            String resolution = reading.width() > 0
                ? bidi.unicodeWrap(str(R.string.stats_resolution_value, reading.width(), reading.height()), TextDirectionHeuristics.LTR) : "";
            String quality = shortQuality(switch (reading.quality()) {
                case 0 -> str(R.string.quality_low);
                case 1 -> str(R.string.quality_balanced);
                case 2 -> str(R.string.quality_clear);
                case 3 -> str(R.string.quality_high);
                default -> "";
            });
            String value = resolution.isEmpty() ? quality : quality.isEmpty() ? resolution
                : str(R.string.stats_resolution_quality_value, resolution, quality);
            values.add(new Metric(R.string.stats_quality, value, Tone.NEUTRAL));
        }
        if (options.includes(Item.CONNECTION) && reading.route() != Route.UNKNOWN) {
            int label = reading.route() == Route.DIRECT ? R.string.stats_direct : R.string.stats_relay;
            values.add(new Metric(R.string.stats_connection, str(label), Tone.NEUTRAL));
        }
        if (options.includes(Item.SKIPPED) && reading.skipped() >= 0) {
            values.add(new Metric(R.string.stats_skipped, str(R.string.stats_skipped_value, reading.skipped()), skippedTone(reading.skippedPerSecond())));
        }
        return values;
    }

    /** Drop preset hint "(1200p · 20 FPS)" so the live card only shows measured numbers. */
    private static String shortQuality(String label) {
        int paren = label.indexOf(" (");
        return paren > 0 ? label.substring(0, paren).trim() : label;
    }

    private static int color(Tone tone) {
        return switch (tone) {
            case GOOD -> 0xFF8DE29F;
            case CAUTION -> 0xFFFFD276;
            case WEAK -> 0xFFFF8E85;
            case NEUTRAL -> 0xFFCFD8D2;
        };
    }

    private int dp(int value) { return Math.round(getResources().getDisplayMetrics().density * value); }
    private String str(int id, Object... arguments) { return getResources().getString(id, arguments); }
}
