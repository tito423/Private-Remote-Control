package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static app.privateserver.mobile.Design.*;

/**
 * Grouped RecyclerView adapter for Windows processes: Apps, Background processes, Windows processes.
 */
final class ProcessListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_HEADER = 1;
    private static final int TYPE_PROCESS = 2;
    private static final double HIGH_CPU_THRESHOLD = 35.0;
    private static final double MEDIUM_CPU_THRESHOLD = 15.0;

    interface Listener {
        void onProcessClick(TasksApi.ProcessItem item);
    }

    static final class Row {
        final boolean header;
        final String headerKey;
        final String headerTitle;
        final int headerCount;
        final TasksApi.ProcessItem process;

        private Row(String headerKey, String headerTitle, int headerCount) {
            this.header = true;
            this.headerKey = headerKey;
            this.headerTitle = headerTitle;
            this.headerCount = headerCount;
            this.process = null;
        }

        private Row(TasksApi.ProcessItem process) {
            this.header = false;
            this.headerKey = null;
            this.headerTitle = null;
            this.headerCount = 0;
            this.process = process;
        }

        static Row groupHeader(String key, String title, int count) {
            return new Row(key, title, count);
        }

        static Row item(TasksApi.ProcessItem process) {
            return new Row(process);
        }
    }

    private final Context context;
    private final Listener listener;
    private final List<Row> rows = new ArrayList<>();

    ProcessListAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        setHasStableIds(true);
    }

    void submitRows(List<Row> next) {
        rows.clear();
        rows.addAll(next);
        notifyDataSetChanged();
    }

    @Override public int getItemCount() {
        return rows.size();
    }

    @Override public int getItemViewType(int position) {
        return rows.get(position).header ? TYPE_HEADER : TYPE_PROCESS;
    }

    @Override public long getItemId(int position) {
        Row row = rows.get(position);
        if (row.header) {
            return -100L - Math.abs((long) row.headerKey.hashCode());
        }
        return ((long) row.process.pid << 16) ^ (row.process.name.hashCode() & 0xFFFFL);
    }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(context);
        }
        return new ProcessHolder(context);
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (row.header) {
            ((HeaderHolder) holder).bind(row);
        } else {
            ((ProcessHolder) holder).bind(row.process, listener);
        }
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView count;

        HeaderHolder(Context context) {
            super(buildRoot(context));
            LinearLayout root = (LinearLayout) itemView;
            title = (TextView) root.getChildAt(0);
            count = (TextView) root.getChildAt(1);
        }

        private static LinearLayout buildRoot(Context context) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
            row.setPadding(dp(context, 4), dp(context, 12), dp(context, 4), dp(context, 6));
            row.setLayoutParams(new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView title = new TextView(context);
            title.setTextSize(13);
            title.setTextColor(MUTED);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            title.setTextDirection(View.TEXT_DIRECTION_LOCALE);
            title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView count = new TextView(context);
            count.setTextSize(12);
            count.setTextColor(MUTED);
            count.setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2));
            count.setBackground(shape(context, RAISED, 10, LINE));
            row.addView(count, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return row;
        }

        void bind(Row row) {
            title.setText(row.headerTitle);
            count.setText(String.valueOf(row.headerCount));
        }
    }

    private static final class ProcessHolder extends RecyclerView.ViewHolder {
        private final Context context;
        private final FrameLayout badgeFrame;
        private final TextView badgeLetter;
        private final TextView nameView;
        private final TextView tagView;
        private final TextView subtitleView;
        private final TextView cpuView;
        private final TextView memView;
        private final TaskGuardBadge guardBadge;

        ProcessHolder(Context context) {
            super(buildRoot(context));
            this.context = context;
            LinearLayout card = (LinearLayout) itemView;
            badgeFrame = (FrameLayout) card.getChildAt(0);
            badgeLetter = (TextView) badgeFrame.getChildAt(0);
            LinearLayout middle = (LinearLayout) card.getChildAt(1);
            LinearLayout nameRow = (LinearLayout) middle.getChildAt(0);
            nameView = (TextView) nameRow.getChildAt(0);
            tagView = (TextView) nameRow.getChildAt(1);
            subtitleView = (TextView) middle.getChildAt(1);
            LinearLayout metrics = (LinearLayout) card.getChildAt(2);
            cpuView = (TextView) metrics.getChildAt(0);
            memView = (TextView) metrics.getChildAt(1);
            guardBadge = (TaskGuardBadge) card.getChildAt(3);
        }

        private static LinearLayout buildRoot(Context context) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
            card.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
            button(card, SURFACE, 15, LINE);
            RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(context, 7);
            card.setLayoutParams(params);
            card.setFocusable(true);

            FrameLayout badge = new FrameLayout(context);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40));
            badgeParams.setMarginEnd(dp(context, 10));
            TextView letter = new TextView(context);
            letter.setTextSize(16);
            letter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            letter.setGravity(Gravity.CENTER);
            badge.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(badge, badgeParams);

            LinearLayout middle = new LinearLayout(context);
            middle.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams midParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            midParams.setMarginEnd(dp(context, 8));

            LinearLayout nameRow = new LinearLayout(context);
            nameRow.setOrientation(LinearLayout.HORIZONTAL);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = new TextView(context);
            name.setTextSize(14.5f);
            name.setTextColor(INK);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            name.setTextDirection(View.TEXT_DIRECTION_LOCALE);
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            nameRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tag = new TextView(context);
            tag.setTextSize(10.5f);
            tag.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tag.setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2));
            LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tagParams.setMarginStart(dp(context, 6));
            tag.setVisibility(View.GONE);
            nameRow.addView(tag, tagParams);

            middle.addView(nameRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView subtitle = new TextView(context);
            subtitle.setTextSize(12);
            subtitle.setTextColor(MUTED);
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            subtitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            subtitle.setTextDirection(View.TEXT_DIRECTION_LOCALE);
            subtitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            subtitle.setPadding(0, dp(context, 3), 0, 0);
            middle.addView(subtitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(middle, midParams);

            LinearLayout metrics = new LinearLayout(context);
            metrics.setOrientation(LinearLayout.VERTICAL);
            metrics.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            TextView cpu = new TextView(context);
            cpu.setTextSize(13);
            cpu.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            cpu.setTextDirection(View.TEXT_DIRECTION_LTR);
            cpu.setGravity(Gravity.END);
            metrics.addView(cpu, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView mem = new TextView(context);
            mem.setTextSize(11.5f);
            mem.setTextColor(MUTED);
            mem.setTextDirection(View.TEXT_DIRECTION_LTR);
            mem.setGravity(Gravity.END);
            mem.setPadding(0, dp(context, 2), 0, 0);
            metrics.addView(mem, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(metrics, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TaskGuardBadge guard = new TaskGuardBadge(context);
            LinearLayout.LayoutParams guardParams = new LinearLayout.LayoutParams(dp(context, 19), dp(context, 19));
            guardParams.setMarginStart(dp(context, 8));
            card.addView(guard, guardParams);
            return card;
        }

        void bind(TasksApi.ProcessItem item, Listener listener) {
            int accent = TasksApi.KIND_APP.equals(item.kind)
                ? (light && !Design.themed ? android.graphics.Color.rgb(42, 112, 22) : LIME)
                : TasksApi.KIND_WINDOWS.equals(item.kind) ? LAVENDER : SKY;
            badgeFrame.setBackground(shape(context, (accent & 0x00FFFFFF) | 0x26000000, 12, 0));
            badgeLetter.setTextColor(accent);
            badgeLetter.setText(initialLetter(item));

            nameView.setText(item.name.isEmpty() ? "PID " + item.pid : item.name);
            if (!item.responding) {
                tagView.setVisibility(View.VISIBLE);
                tagView.setText(R.string.tasks_not_responding);
                tagView.setTextColor(RED);
                tagView.setBackground(shape(context, (RED & 0x00FFFFFF) | 0x24000000, 8, 0));
            } else if (item.elevated) {
                tagView.setVisibility(View.VISIBLE);
                tagView.setText(R.string.tasks_admin_badge);
                tagView.setTextColor(GOLD);
                tagView.setBackground(shape(context, (GOLD & 0x00FFFFFF) | 0x24000000, 8, 0));
            } else {
                tagView.setVisibility(View.GONE);
            }

            if (!item.title.isEmpty()) {
                subtitleView.setText(item.title);
            } else if (!item.user.isEmpty()) {
                subtitleView.setText(context.getString(R.string.tasks_pid_and_user, item.pid, item.user));
            } else {
                subtitleView.setText(context.getString(R.string.tasks_pid_only, item.pid));
            }

            cpuView.setText(TasksApi.formatPercent(item.cpuPercent));
            cpuView.setTextColor(item.cpuPercent != null && item.cpuPercent >= HIGH_CPU_THRESHOLD ? RED
                : item.cpuPercent != null && item.cpuPercent >= MEDIUM_CPU_THRESHOLD ? GOLD : INK);
            memView.setText(TasksApi.formatMemory(context, item.memoryBytes));

            guardBadge.bind(item.guard);
            itemView.setOnClickListener(v -> listener.onProcessClick(item));
        }

        private static String initialLetter(TasksApi.ProcessItem item) {
            String source = !item.title.isEmpty() ? item.title : item.name;
            if (source == null || source.isEmpty()) return "?";
            for (int i = 0; i < source.length(); i++) {
                char c = source.charAt(i);
                if (Character.isLetterOrDigit(c)) {
                    return String.valueOf(Character.toUpperCase(c));
                }
            }
            return source.substring(0, 1).toUpperCase(Locale.ROOT);
        }
    }
}
