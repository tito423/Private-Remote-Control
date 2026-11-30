package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import static app.privateserver.mobile.Design.*;

final class FastScrollBar extends View {
    static final class Section {
        final String label;
        final int offset;
        Section(String label, int offset) { this.label = label; this.offset = offset; }
    }

    interface Callback {
        void onScrubOffset(int globalOffset);
        String labelForPosition(int adapterPosition);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF thumbRect = new RectF();
    private final RectF bubbleRect = new RectF();
    private final List<Section> sections = new ArrayList<>();
    private final Runnable autoFade = () -> { visible = false; invalidate(); };

    private RecyclerView recyclerView;
    private Callback callback;
    private int totalItems;
    private float fraction;
    private boolean dragging;
    private boolean visible;
    private String bubbleText = "";

    FastScrollBar(Context context) {
        super(context);
        textPaint.setColor(DARK);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(context, 14));
    }

    void attach(RecyclerView list, Callback cb) {
        this.recyclerView = list;
        this.callback = cb;
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (dragging) return;
                int range = rv.computeVerticalScrollRange() - rv.computeVerticalScrollExtent();
                if (range > 0) {
                    fraction = Math.max(0f, Math.min(1f, rv.computeVerticalScrollOffset() / (float) range));
                    if (Math.abs(dy) > 0) {
                        visible = true;
                        removeCallbacks(autoFade);
                        postDelayed(autoFade, 1600);
                    }
                    invalidate();
                }
            }
        });
    }

    void updateData(int totalCount, List<Section> indexSections) {
        this.totalItems = Math.max(0, totalCount);
        sections.clear();
        if (indexSections != null) sections.addAll(indexSections);
        setVisibility(totalItems > 30 ? VISIBLE : GONE);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (totalItems <= 30 || (!visible && !dragging)) return;
        int w = getWidth(), h = getHeight();
        int padY = dp(getContext(), 10);
        int thumbW = dp(getContext(), dragging ? 10 : 6);
        int thumbH = dp(getContext(), 48);
        float trackH = Math.max(1f, h - padY * 2 - thumbH);
        float top = padY + fraction * trackH;
        float left = dp(getContext(), 4);

        paint.setColor(0x33A9BCAD);
        canvas.drawRoundRect(left + thumbW / 4f, padY, left + thumbW * 0.75f, h - padY, thumbW / 2f, thumbW / 2f, paint);

        paint.setColor(dragging ? LIME : 0xCC9DC882);
        thumbRect.set(left, top, left + thumbW, top + thumbH);
        canvas.drawRoundRect(thumbRect, thumbW / 2f, thumbW / 2f, paint);

        if (dragging && !bubbleText.isEmpty()) {
            float textW = textPaint.measureText(bubbleText);
            float bubbleW = Math.max(dp(getContext(), 48), textW + dp(getContext(), 22));
            float bubbleH = dp(getContext(), 40);
            float bLeft = left + thumbW + dp(getContext(), 12);
            float bTop = Math.max(padY, Math.min(h - padY - bubbleH, top + (thumbH - bubbleH) / 2f));
            bubbleRect.set(bLeft, bTop, bLeft + bubbleW, bTop + bubbleH);
            paint.setColor(LIME);
            canvas.drawRoundRect(bubbleRect, dp(getContext(), 14), dp(getContext(), 14), paint);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textY = bubbleRect.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(bubbleText, bubbleRect.centerX(), textY, textPaint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (totalItems <= 30 || recyclerView == null) return false;
        int touchStrip = dp(getContext(), 34);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (event.getX() > touchStrip) return false;
                dragging = true;
                visible = true;
                removeCallbacks(autoFade);
                scrubTo(event.getY(), false);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                scrubTo(event.getY(), false);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!dragging) return false;
                scrubTo(event.getY(), true);
                dragging = false;
                postDelayed(autoFade, 1200);
                invalidate();
                return true;
            default:
                return false;
        }
    }

    private void scrubTo(float y, boolean commit) {
        int h = getHeight();
        int padY = dp(getContext(), 10);
        int thumbH = dp(getContext(), 48);
        float trackH = Math.max(1f, h - padY * 2 - thumbH);
        fraction = Math.max(0f, Math.min(1f, (y - padY - thumbH / 2f) / trackH));
        int targetGlobal = Math.min(Math.max(0, totalItems - 1), Math.round(fraction * Math.max(0, totalItems - 1)));

        String label = "";
        if (!sections.isEmpty()) {
            Section best = sections.get(0);
            for (Section s : sections) {
                if (s.offset <= targetGlobal) best = s;
                else break;
            }
            label = best.label;
        }

        int loadedCount = recyclerView.getAdapter() == null ? 0 : recyclerView.getAdapter().getItemCount();
        if (targetGlobal < loadedCount) {
            recyclerView.scrollToPosition(targetGlobal);
            if (label.isEmpty() && callback != null) label = callback.labelForPosition(targetGlobal);
        } else if (commit && callback != null) {
            callback.onScrubOffset(targetGlobal);
        }
        bubbleText = label;
        invalidate();
    }
}
