package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static app.privateserver.mobile.Design.*;

final class FileListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    static final int TYPE_LIST = 1;
    static final int TYPE_GRID = 2;
    static final int TYPE_FOOTER = 3;

    interface Listener {
        void onItemClick(JSONObject item);
        void onItemAction(JSONObject item);
        void onItemDownload(JSONObject item);
        void onItemLongClick(JSONObject item);
    }

    private final Context context;
    private final FileThumbnails thumbnails;
    private final Listener listener;
    private final List<JSONObject> items = new ArrayList<>();
    private final Map<String, JSONObject> selected = new LinkedHashMap<>();
    private Remote remote;
    private boolean trash;
    private boolean gridMode;
    private boolean showFooter;

    FileListAdapter(Context context, FileThumbnails thumbnails, Listener listener) {
        this.context = context;
        this.thumbnails = thumbnails;
        this.listener = listener;
        setHasStableIds(true);
    }

    void configure(Remote remote, boolean trash, boolean gridMode) {
        boolean modeChanged = this.gridMode != gridMode;
        this.remote = remote;
        this.trash = trash;
        this.gridMode = gridMode;
        if (modeChanged) notifyDataSetChanged();
    }

    boolean isGridMode() { return gridMode; }

    boolean selecting() { return !selected.isEmpty(); }

    List<JSONObject> selection() { return new ArrayList<>(selected.values()); }

    void toggle(JSONObject item) {
        String key = itemKey(item);
        if (selected.remove(key) == null) selected.put(key, item);
        notifyDataSetChanged();
    }

    void select(List<JSONObject> chosen) {
        selected.clear();
        for (JSONObject item : chosen) selected.put(itemKey(item), item);
        notifyDataSetChanged();
    }

    List<JSONObject> snapshot() {
        return new ArrayList<>(items);
    }

    JSONObject getItemAt(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    void setShowFooter(boolean footer) {
        if (this.showFooter == footer) return;
        int pos = items.size();
        this.showFooter = footer;
        if (footer) notifyItemInserted(pos);
        else notifyItemRemoved(pos);
    }

    /** Whole-list swap without DiffUtil: O(n), safe for 12k+ entries. */
    void replaceAll(List<JSONObject> next) {
        showFooter = false;
        items.clear();
        items.addAll(next);
        notifyDataSetChanged();
    }

    /** Appends one page; only the new rows are bound. */
    void appendPage(List<JSONObject> page) {
        boolean hadFooter = showFooter;
        if (hadFooter) { showFooter = false; notifyItemRemoved(items.size()); }
        int start = items.size();
        items.addAll(page);
        notifyItemRangeInserted(start, page.size());
    }

    void applyDiff(List<JSONObject> next, DiffUtil.DiffResult diff) {
        boolean hadFooter = showFooter;
        if (hadFooter) {
            showFooter = false;
            notifyItemRemoved(items.size());
        }
        items.clear();
        items.addAll(next);
        diff.dispatchUpdatesTo(this);
        if (hadFooter) {
            showFooter = true;
            notifyItemInserted(items.size());
        }
    }

    static DiffUtil.DiffResult computeDiff(List<JSONObject> oldList, List<JSONObject> newList) {
        return DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return oldList.size(); }
            @Override public int getNewListSize() { return newList.size(); }
            @Override public boolean areItemsTheSame(int oldPos, int newPos) {
                return itemKey(oldList.get(oldPos)).equals(itemKey(newList.get(newPos)));
            }
            @Override public boolean areContentsTheSame(int oldPos, int newPos) {
                JSONObject a = oldList.get(oldPos), b = newList.get(newPos);
                return a.optString("name").equals(b.optString("name"))
                    && a.optLong("size") == b.optLong("size")
                    && a.optString("version").equals(b.optString("version"))
                    && a.optString("kind").equals(b.optString("kind"));
            }
        }, false);
    }

    static String itemKey(JSONObject item) {
        String id = item.optString("id");
        if (!id.isEmpty()) return "trash:" + id;
        return item.optString("root") + "\0" + item.optString("path");
    }

    private static long stableHash(String key) {
        long h = 1125899906842597L;
        for (int i = 0; i < key.length(); i++) h = 31L * h + key.charAt(i);
        return h == RecyclerView.NO_ID ? 1L : h;
    }

    @Override public long getItemId(int position) {
        if (position >= items.size()) return -2L;
        return stableHash(itemKey(items.get(position)));
    }

    @Override public int getItemViewType(int position) {
        if (position >= items.size()) return TYPE_FOOTER;
        return gridMode ? TYPE_GRID : TYPE_LIST;
    }

    @Override public int getItemCount() {
        return items.size() + (showFooter ? 1 : 0);
    }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (viewType == TYPE_FOOTER) return new FooterHolder(createFooterView());
        if (viewType == TYPE_GRID) return createGridHolder();
        return createListHolder();
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        if (position >= items.size()) return;
        JSONObject item = items.get(position);
        ItemHolder h = (ItemHolder) holder;
        String kind = item.optString("kind");
        String name = item.optString("name");
        int tint = tintFor(kind);

        h.title.setText(android.text.BidiFormatter.getInstance(false).unicodeWrap(name));
        if (h.subtitle != null) {
            h.subtitle.setText("folder".equals(kind)
                ? context.getString(R.string.folder)
                : context.getString(R.string.file_size_and_extension,
                    fileSize(context, item.optLong("size")), item.optString("extension").toUpperCase(Locale.ROOT)));
        }

        h.iconWrap.setBackground(shape(context, subtle(tint), gridMode ? 12 : 13, 0));
        h.iconWrap.removeAllViews();
        h.iconWrap.addView(new Icon(context, kind, tint),
            new FrameLayout.LayoutParams(dp(context, gridMode ? 28 : 20), dp(context, gridMode ? 28 : 20), Gravity.CENTER));

        if (("image".equals(kind) || "video".equals(kind)) && !trash) {
            int px = dp(context, gridMode ? 140 : 48);
            thumbnails.load(remote, item.optString("root"), item.optString("path"),
                item.optString("version"), item.optLong("size"), px, h.thumb, h.iconWrap);
        } else {
            thumbnails.cancel(h.thumb);
            h.thumb.setImageDrawable(null);
            h.thumb.setVisibility(View.GONE);
            h.iconWrap.setVisibility(View.VISIBLE);
        }

        if (h.actionButton != null) {
            h.actionButton.setContentDescription(context.getString(trash ? R.string.restore_item_action : R.string.item_options_action, name));
            h.actionButton.removeAllViews();
            h.actionButton.addView(new Icon(context, trash ? "transfer" : "more", INK),
                new FrameLayout.LayoutParams(dp(context, 20), dp(context, 20), Gravity.CENTER));
            h.actionButton.setOnClickListener(v -> listener.onItemAction(item));
        }
        if (h.badge != null) {
            boolean showBadge = "video".equals(kind) || "audio".equals(kind);
            h.badge.setVisibility(showBadge ? View.VISIBLE : View.GONE);
            if (showBadge) h.badge.setText(item.optString("extension").toUpperCase(Locale.ROOT));
        }

        boolean chosen = selected.containsKey(itemKey(item));
        if (h.downloadButton != null) {
            h.downloadButton.setVisibility(trash || selecting() ? View.GONE : View.VISIBLE);
            h.downloadButton.setContentDescription(context.getString(R.string.download_item_action, name));
            h.downloadButton.setOnClickListener(v -> listener.onItemDownload(item));
        }
        if (h.actionButton != null) h.actionButton.setVisibility(selecting() ? View.GONE : View.VISIBLE);
        h.itemView.setForeground(chosen ? shape(context, subtle(LIME), gridMode ? 14 : 15, LIME) : null);
        h.itemView.setSelected(chosen);

        h.itemView.setOnClickListener(v -> listener.onItemClick(item));
        h.itemView.setOnLongClickListener(v -> { listener.onItemLongClick(item); return true; });
    }

    @Override public void onViewRecycled(RecyclerView.ViewHolder holder) {
        if (holder instanceof ItemHolder) thumbnails.cancel(((ItemHolder) holder).thumb);
    }

    private ItemHolder createListHolder() {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(context, 8), dp(context, 6), dp(context, 8), dp(context, 6));
        button(card, SURFACE, 15, LINE);
        RecyclerView.LayoutParams rootParams = new RecyclerView.LayoutParams(-1, dp(context, 66));
        rootParams.bottomMargin = dp(context, 7);
        card.setLayoutParams(rootParams);

        FrameLayout mediaBox = new FrameLayout(context);
        FrameLayout iconWrap = new FrameLayout(context);
        ImageView thumb = new ImageView(context);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setClipToOutline(true);
        thumb.setBackground(shape(context, RAISED, 11, 0));
        thumb.setVisibility(View.GONE);
        mediaBox.addView(iconWrap, new FrameLayout.LayoutParams(-1, -1));
        mediaBox.addView(thumb, new FrameLayout.LayoutParams(-1, -1));
        card.addView(mediaBox, dp(context, 42), dp(context, 42));

        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
        words.setPadding(dp(context, 8), 0, dp(context, 8), 0);

        TextView title = new TextView(context);
        title.setTextSize(15);
        title.setTextColor(INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        title.setIncludeFontPadding(false);
        words.addView(title, -1, -2);

        TextView subtitle = new TextView(context);
        subtitle.setTextSize(12);
        subtitle.setTextColor(MUTED);
        subtitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        subtitle.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        subtitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        subtitle.setSingleLine(true);
        subtitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(-1, -2);
        subP.topMargin = dp(context, 4);
        words.addView(subtitle, subP);

        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));

        FrameLayout downloadBtn = new FrameLayout(context);
        button(downloadBtn, RAISED, 14, LINE);
        downloadBtn.setFocusable(true);
        downloadBtn.addView(new Icon(context, "download", LIME),
            new FrameLayout.LayoutParams(dp(context, 20), dp(context, 20), Gravity.CENTER));
        LinearLayout.LayoutParams downloadPlace = new LinearLayout.LayoutParams(dp(context, 48), dp(context, 48));
        downloadPlace.setMarginEnd(dp(context, 6));
        card.addView(downloadBtn, downloadPlace);

        FrameLayout actionBtn = new FrameLayout(context);
        button(actionBtn, RAISED, 14, LINE);
        actionBtn.setFocusable(true);
        card.addView(actionBtn, dp(context, 48), dp(context, 48));

        return new ItemHolder(card, iconWrap, thumb, title, subtitle, downloadBtn, actionBtn, null);
    }

    private ItemHolder createGridHolder() {
        FrameLayout tile = new FrameLayout(context);
        tile.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
        button(tile, SURFACE, 14, LINE);
        tile.setClipToOutline(true);
        int cellHeight = dp(context, 126);
        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(-1, cellHeight);
        int m = dp(context, 3);
        params.setMargins(m, m, m, m);
        tile.setLayoutParams(params);

        FrameLayout iconWrap = new FrameLayout(context);
        tile.addView(iconWrap, new FrameLayout.LayoutParams(-1, -1));

        ImageView thumb = new ImageView(context);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setVisibility(View.GONE);
        tile.addView(thumb, new FrameLayout.LayoutParams(-1, -1));

        TextView badge = new TextView(context);
        badge.setTextSize(10);
        badge.setTextColor(DARK);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2));
        badge.setBackground(shape(context, LIME, 8, 0));
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        bp.setMargins(dp(context, 6), dp(context, 6), dp(context, 6), 0);
        tile.addView(badge, bp);

        TextView title = new TextView(context);
        title.setTextSize(11);
        title.setTextColor(INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setPadding(dp(context, 7), dp(context, 6), dp(context, 7), dp(context, 5));
        title.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
            new int[]{0xdd0e1410, 0x880e1410, 0x000e1410}));
        tile.addView(title, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        return new ItemHolder(tile, iconWrap, thumb, title, null, null, null, badge);
    }

    private View createFooterView() {
        FrameLayout box = new FrameLayout(context);
        box.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(context, 56)));
        ProgressBar bar = new ProgressBar(context);
        box.addView(bar, new FrameLayout.LayoutParams(dp(context, 26), dp(context, 26), Gravity.CENTER));
        return box;
    }

    private static int tintFor(String kind) {
        if ("folder".equals(kind)) return GOLD;
        if ("image".equals(kind)) return SKY;
        if ("video".equals(kind)) return PINK;
        if ("audio".equals(kind)) return LAVENDER;
        return LIME;
    }

    private static int subtle(int tint) { return (tint & 0x00ffffff) | 0x24000000; }


    static final class ItemHolder extends RecyclerView.ViewHolder {
        final FrameLayout iconWrap, downloadButton, actionButton;
        final ImageView thumb;
        final TextView title, subtitle, badge;

        ItemHolder(View root, FrameLayout iconWrap, ImageView thumb, TextView title,
                   TextView subtitle, FrameLayout downloadButton, FrameLayout actionButton, TextView badge) {
            super(root);
            this.iconWrap = iconWrap;
            this.thumb = thumb;
            this.title = title;
            this.subtitle = subtitle;
            this.downloadButton = downloadButton;
            this.actionButton = actionButton;
            this.badge = badge;
        }
    }

    private static final class FooterHolder extends RecyclerView.ViewHolder {
        FooterHolder(View view) { super(view); }
    }
}
