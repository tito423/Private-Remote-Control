package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static app.privateserver.mobile.Design.*;

/**
 * Focused RecyclerView adapters for the Startup apps and Windows Services tabs in {@link TaskManagerActivity}.
 */
final class TaskManagerLists {
    private TaskManagerLists() {}

    static final class StartupAdapter extends RecyclerView.Adapter<StartupAdapter.Holder> {
        interface Listener {
            void onToggle(TasksApi.StartupItem item, boolean enabled);
        }

        private final Context context;
        private final Listener listener;
        private final List<TasksApi.StartupItem> items = new ArrayList<>();
        private final Set<String> pendingIds = new HashSet<>();

        StartupAdapter(Context context, Listener listener) {
            this.context = context;
            this.listener = listener;
            setHasStableIds(true);
        }

        void submit(List<TasksApi.StartupItem> next) {
            items.clear();
            items.addAll(next);
            notifyDataSetChanged();
        }

        void setPending(String id, boolean pending) {
            if (pending) pendingIds.add(id);
            else pendingIds.remove(id);
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return items.size(); }

        @Override public long getItemId(int position) {
            return items.get(position).id.hashCode();
        }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            return new Holder(context);
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            TasksApi.StartupItem item = items.get(position);
            holder.bind(item, pendingIds.contains(item.id), listener);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            private final Context context;
            private final TextView nameView;
            private final TextView locationView;
            private final TextView commandView;
            private final Switch toggle;

            Holder(Context context) {
                super(buildRoot(context));
                this.context = context;
                LinearLayout card = (LinearLayout) itemView;
                LinearLayout textCol = (LinearLayout) card.getChildAt(0);
                nameView = (TextView) textCol.getChildAt(0);
                locationView = (TextView) textCol.getChildAt(1);
                commandView = (TextView) textCol.getChildAt(2);
                toggle = (Switch) card.getChildAt(1);
            }

            private static LinearLayout buildRoot(Context context) {
                LinearLayout card = new LinearLayout(context);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
                card.setPadding(dp(context, 14), dp(context, 11), dp(context, 14), dp(context, 11));
                card.setBackground(shape(context, SURFACE, 15, LINE));
                RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                params.bottomMargin = dp(context, 8);
                card.setLayoutParams(params);

                LinearLayout col = new LinearLayout(context);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                colParams.setMarginEnd(dp(context, 10));

                TextView name = new TextView(context);
                name.setTextSize(15);
                name.setTextColor(INK);
                name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                name.setTextDirection(View.TEXT_DIRECTION_LOCALE);
                col.addView(name, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView location = new TextView(context);
                location.setTextSize(11.5f);
                location.setTextColor(light && !Design.themed ? android.graphics.Color.rgb(42, 112, 22) : LIME);
                location.setSingleLine(true);
                location.setEllipsize(TextUtils.TruncateAt.END);
                location.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                location.setTextDirection(View.TEXT_DIRECTION_LOCALE);
                location.setPadding(0, dp(context, 2), 0, 0);
                col.addView(location, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView command = new TextView(context);
                command.setTextSize(11.5f);
                command.setTextColor(MUTED);
                command.setSingleLine(true);
                command.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                command.setTextDirection(View.TEXT_DIRECTION_LTR);
                command.setGravity(Gravity.START);
                command.setPadding(0, dp(context, 3), 0, 0);
                col.addView(command, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                card.addView(col, colParams);

                Switch sw = new Switch(context);
                card.addView(sw, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return card;
            }

            void bind(TasksApi.StartupItem item, boolean busy, Listener listener) {
                nameView.setText(item.name);
                locationView.setText(item.location);
                locationView.setVisibility(item.location.isEmpty() ? View.GONE : View.VISIBLE);
                commandView.setText(item.command);
                commandView.setVisibility(item.command.isEmpty() ? View.GONE : View.VISIBLE);

                toggle.setOnCheckedChangeListener(null);
                toggle.setChecked(item.enabled);
                toggle.setEnabled(!busy);
                toggle.setContentDescription(context.getString(R.string.tasks_startup_toggle_desc, item.name));
                toggle.setOnCheckedChangeListener((btn, checked) -> listener.onToggle(item, checked));
            }
        }
    }

    static final class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.Holder> {
        interface Listener {
            void onServiceClick(TasksApi.ServiceItem item);
        }

        private final Context context;
        private final Listener listener;
        private final List<TasksApi.ServiceItem> items = new ArrayList<>();

        ServiceAdapter(Context context, Listener listener) {
            this.context = context;
            this.listener = listener;
            setHasStableIds(true);
        }

        void submit(List<TasksApi.ServiceItem> next) {
            items.clear();
            items.addAll(next);
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return items.size(); }

        @Override public long getItemId(int position) {
            return items.get(position).name.hashCode();
        }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            return new Holder(context);
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            holder.bind(items.get(position), listener);
        }

        static final class Holder extends RecyclerView.ViewHolder {
            private final Context context;
            private final TextView displayNameView;
            private final TextView metaView;
            private final TextView statusPill;
            private final TaskGuardBadge guardBadge;

            Holder(Context context) {
                super(buildRoot(context));
                this.context = context;
                LinearLayout card = (LinearLayout) itemView;
                LinearLayout col = (LinearLayout) card.getChildAt(0);
                displayNameView = (TextView) col.getChildAt(0);
                metaView = (TextView) col.getChildAt(1);
                statusPill = (TextView) card.getChildAt(1);
                guardBadge = (TaskGuardBadge) card.getChildAt(2);
            }

            private static LinearLayout buildRoot(Context context) {
                LinearLayout card = new LinearLayout(context);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setLayoutDirection(context.getResources().getConfiguration().getLayoutDirection());
                card.setPadding(dp(context, 14), dp(context, 11), dp(context, 14), dp(context, 11));
                button(card, SURFACE, 15, LINE);
                card.setFocusable(true);
                RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                params.bottomMargin = dp(context, 7);
                card.setLayoutParams(params);

                LinearLayout col = new LinearLayout(context);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                colParams.setMarginEnd(dp(context, 10));

                TextView display = new TextView(context);
                display.setTextSize(14.5f);
                display.setTextColor(INK);
                display.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                display.setSingleLine(true);
                display.setEllipsize(TextUtils.TruncateAt.END);
                display.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                display.setTextDirection(View.TEXT_DIRECTION_LOCALE);
                col.addView(display, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView meta = new TextView(context);
                meta.setTextSize(12);
                meta.setTextColor(MUTED);
                meta.setSingleLine(true);
                meta.setEllipsize(TextUtils.TruncateAt.END);
                meta.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                meta.setTextDirection(View.TEXT_DIRECTION_LOCALE);
                meta.setPadding(0, dp(context, 3), 0, 0);
                col.addView(meta, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                card.addView(col, colParams);

                TextView pill = new TextView(context);
                pill.setTextSize(11.5f);
                pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                pill.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
                card.addView(pill, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                TaskGuardBadge guard = new TaskGuardBadge(context);
                LinearLayout.LayoutParams guardParams = new LinearLayout.LayoutParams(dp(context, 19), dp(context, 19));
                guardParams.setMarginStart(dp(context, 8));
                card.addView(guard, guardParams);
                return card;
            }

            void bind(TasksApi.ServiceItem item, Listener listener) {
                displayNameView.setText(item.displayName);
                String startLabel = startTypeLabel(context, item.startType);
                android.text.BidiFormatter bidi = android.text.BidiFormatter.getInstance(
                    context.getResources().getConfiguration().getLocales().get(0));
                metaView.setText(context.getString(R.string.tasks_service_meta, bidi.unicodeWrap(item.name), startLabel));
                guardBadge.bind(item.guard);

                int statusColor = statusColor(item.status);
                statusPill.setText(statusLabel(context, item.status));
                statusPill.setTextColor(statusColor);
                statusPill.setBackground(shape(context, (statusColor & 0x00FFFFFF) | 0x24000000, 10, 0));

                itemView.setOnClickListener(v -> listener.onServiceClick(item));
            }
        }
    }

    static String statusLabel(Context context, String status) {
        return switch (status) {
            case "running" -> context.getString(R.string.tasks_service_status_running);
            case "stopped" -> context.getString(R.string.tasks_service_status_stopped);
            case "starting" -> context.getString(R.string.tasks_service_status_starting);
            case "stopping" -> context.getString(R.string.tasks_service_status_stopping);
            case "paused" -> context.getString(R.string.tasks_service_status_paused);
            default -> status.isEmpty() ? context.getString(R.string.unknown) : status;
        };
    }

    static int statusColor(String status) {
        return switch (status) {
            case "running" -> light && !Design.themed ? android.graphics.Color.rgb(42, 112, 22) : LIME;
            case "starting", "stopping", "paused" -> GOLD;
            default -> MUTED;
        };
    }

    static String startTypeLabel(Context context, String startType) {
        return switch (startType) {
            case "auto" -> context.getString(R.string.tasks_start_type_auto);
            case "delayed" -> context.getString(R.string.tasks_start_type_delayed);
            case "manual" -> context.getString(R.string.tasks_start_type_manual);
            case "disabled" -> context.getString(R.string.tasks_start_type_disabled);
            default -> startType.isEmpty() ? context.getString(R.string.unknown) : startType;
        };
    }
}
