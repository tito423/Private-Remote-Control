package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** A 3 x 3 grid to draw an unlock pattern on. Reports the dots in order, as the digits 0 to 8. */
final class PatternView extends View {
    interface Listener { void drawn(String pattern); }

    private static final int SIDE = 3;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Integer> dots = new ArrayList<>();
    private final Listener listener;
    private float fingerX, fingerY;
    private boolean drawing;

    PatternView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setContentDescription(context.getString(R.string.app_lock_draw_pattern));
    }

    @Override protected void onMeasure(int width, int height) {
        int limit = MeasureSpec.getMode(height) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(height);
        int side = Math.min(Design.dp(getContext(), 300), Math.min(MeasureSpec.getSize(width), limit));
        setMeasuredDimension(side, side);
    }

    private float cell() { return getWidth() / (float) SIDE; }
    private float centerX(int dot) { return (dot % SIDE + .5f) * cell(); }
    private float centerY(int dot) { return (dot / SIDE + .5f) * cell(); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                dots.clear();
                drawing = true;
                break;
            case MotionEvent.ACTION_MOVE: break;
            case MotionEvent.ACTION_UP:
                finish(true);
                return true;
            default:
                finish(false);
                return true;
        }
        if (!drawing) return true;
        for (int index = 0; index < event.getHistorySize(); index++) touch(event.getHistoricalX(index), event.getHistoricalY(index));
        touch(event.getX(), event.getY());
        invalidate();
        return true;
    }

    private void touch(float x, float y) {
        fingerX = x;
        fingerY = y;
        for (int dot = 0; dot < SIDE * SIDE; dot++) {
            if (!dots.contains(dot) && Math.hypot(x - centerX(dot), y - centerY(dot)) < cell() * .3f) add(dot);
        }
    }

    /** A straight line over a dot includes it, as on the phone's own lock screen. */
    private void add(int dot) {
        if (!dots.isEmpty()) {
            int last = dots.get(dots.size() - 1);
            int column = last % SIDE + dot % SIDE, row = last / SIDE + dot / SIDE;
            int middle = row / 2 * SIDE + column / 2;
            if (column % 2 == 0 && row % 2 == 0 && !dots.contains(middle)) dots.add(middle);
        }
        dots.add(dot);
    }

    private void finish(boolean complete) {
        if (!drawing) return;
        drawing = false;
        StringBuilder pattern = new StringBuilder();
        for (int dot : dots) pattern.append(dot);
        dots.clear();
        invalidate();
        if (complete && pattern.length() > 0) listener.drawn(pattern.toString());
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Design.dp(getContext(), 5));
        paint.setColor(Design.LIME);
        for (int index = 0; index < dots.size(); index++) {
            int dot = dots.get(index);
            boolean last = index == dots.size() - 1;
            float endX = last ? fingerX : centerX(dots.get(index + 1)), endY = last ? fingerY : centerY(dots.get(index + 1));
            canvas.drawLine(centerX(dot), centerY(dot), endX, endY, paint);
        }
        for (int dot = 0; dot < SIDE * SIDE; dot++) {
            boolean chosen = dots.contains(dot);
            paint.setColor(chosen ? Design.LIME : isEnabled() ? Design.MUTED : Design.LINE);
            canvas.drawCircle(centerX(dot), centerY(dot), Design.dp(getContext(), chosen ? 13 : 8), paint);
        }
    }
}
