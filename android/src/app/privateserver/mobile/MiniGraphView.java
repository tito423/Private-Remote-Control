package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import java.util.ArrayDeque;

/**
 * Lightweight 60-second live percentage line-and-area graph for CPU and Memory usage.
 * Draws using {@link Design} colors with zero external charting dependencies.
 */
final class MiniGraphView extends View {
    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_SAMPLES = 90;

    private static final class Sample {
        final long timeMs;
        final float percent;

        Sample(long timeMs, float percent) {
            this.timeMs = timeMs;
            this.percent = percent;
        }
    }

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private final RectF plotRect = new RectF();
    private int accentColor;
    private float density;

    MiniGraphView(Context context, int accentColor) {
        super(context);
        this.accentColor = accentColor;
        this.density = context.getResources().getDisplayMetrics().density;
        configurePaints();
    }

    void setAccentColor(int color) {
        this.accentColor = color;
        configurePaints();
        invalidate();
    }

    void addSample(long timestampMs, double percent) {
        float clamped = (float) Math.max(0.0, Math.min(100.0, percent));
        samples.addLast(new Sample(timestampMs, clamped));
        long cutoff = timestampMs - WINDOW_MS - 4_000L;
        while (samples.size() > MAX_SAMPLES || (samples.size() > 2 && samples.peekFirst().timeMs < cutoff)) {
            samples.pollFirst();
        }
        invalidate();
    }

    void clear() {
        samples.clear();
        invalidate();
    }

    private void configurePaints() {
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, density * 0.75f));
        gridPaint.setColor((Design.LINE & 0x00FFFFFF) | 0x80000000);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(1f, density));
        borderPaint.setColor(Design.LINE);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(density * 2.1f);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(accentColor);

        fillPaint.setStyle(Paint.Style.FILL);

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(accentColor);

        labelPaint.setTextSize(density * 10f);
        labelPaint.setColor(Design.MUTED);
        labelPaint.setTextAlign(Paint.Align.LEFT);
    }

    @Override protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float leftPad = density * 28f;
        float rightPad = density * 6f;
        float topPad = density * 8f;
        float bottomPad = density * 16f;
        plotRect.set(leftPad, topPad, Math.max(leftPad + 1f, width - rightPad), Math.max(topPad + 1f, height - bottomPad));

        float corner = density * 8f;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setStyle(Paint.Style.FILL);
        bg.setColor(Design.RAISED);
        canvas.drawRoundRect(plotRect, corner, corner, bg);

        // Horizontal grid lines at 25%, 50%, 75%.
        for (int step = 1; step <= 3; step++) {
            float y = plotRect.top + (plotRect.height() * step) / 4f;
            canvas.drawLine(plotRect.left, y, plotRect.right, y, gridPaint);
        }

        // Y-axis labels: 100%, 50%, 0%.
        float textOffset = (labelPaint.descent() + labelPaint.ascent()) / 2f;
        canvas.drawText("100%", density * 2f, plotRect.top - textOffset + density * 2f, labelPaint);
        canvas.drawText("50%", density * 4f, plotRect.centerY() - textOffset, labelPaint);
        canvas.drawText("0%", density * 8f, plotRect.bottom - textOffset - density, labelPaint);

        // X-axis labels: 60s window.
        float bottomLabelY = height - density * 3f;
        labelPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("60s", plotRect.left, bottomLabelY, labelPaint);
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("0s", plotRect.right, bottomLabelY, labelPaint);
        labelPaint.setTextAlign(Paint.Align.LEFT);

        if (!samples.isEmpty()) {
            long endMs = samples.peekLast().timeMs;
            long startMs = endMs - WINDOW_MS;
            linePath.reset();
            fillPath.reset();
            float firstX = plotRect.right;
            float lastX = plotRect.right;
            float lastY = plotRect.bottom;
            boolean started = false;
            int count = samples.size();

            for (Sample sample : samples) {
                float fraction;
                if (count == 1) {
                    fraction = 1f;
                } else {
                    fraction = (float) (sample.timeMs - startMs) / (float) WINDOW_MS;
                    if (fraction < 0f) fraction = 0f;
                    if (fraction > 1f) fraction = 1f;
                }
                float x = plotRect.left + fraction * plotRect.width();
                float y = plotRect.bottom - (sample.percent / 100f) * plotRect.height();
                if (!started) {
                    linePath.moveTo(x, y);
                    fillPath.moveTo(x, plotRect.bottom);
                    fillPath.lineTo(x, y);
                    firstX = x;
                    started = true;
                } else {
                    linePath.lineTo(x, y);
                    fillPath.lineTo(x, y);
                }
                lastX = x;
                lastY = y;
            }

            if (count == 1) {
                // Single point: draw a flat short segment at the right edge so the user sees the initial level.
                float segStart = Math.max(plotRect.left, plotRect.right - density * 14f);
                linePath.reset();
                linePath.moveTo(segStart, lastY);
                linePath.lineTo(lastX, lastY);
                fillPath.reset();
                fillPath.moveTo(segStart, plotRect.bottom);
                fillPath.lineTo(segStart, lastY);
                fillPath.lineTo(lastX, lastY);
                fillPath.lineTo(lastX, plotRect.bottom);
                fillPath.close();
            } else {
                fillPath.lineTo(lastX, plotRect.bottom);
                fillPath.lineTo(firstX, plotRect.bottom);
                fillPath.close();
            }

            int topColor = (accentColor & 0x00FFFFFF) | 0x48000000;
            int bottomColor = (accentColor & 0x00FFFFFF) | 0x05000000;
            fillPaint.setShader(new LinearGradient(0, plotRect.top, 0, plotRect.bottom,
                topColor, bottomColor, Shader.TileMode.CLAMP));

            canvas.save();
            Path clip = new Path();
            clip.addRoundRect(plotRect, corner, corner, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(linePath, linePaint);
            canvas.drawCircle(lastX, lastY, density * 3.2f, dotPaint);
            canvas.restore();
        }

        canvas.drawRoundRect(plotRect, corner, corner, borderPaint);
    }
}
