package app.privateserver.mobile;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.BidiFormatter;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import static app.privateserver.mobile.Design.*;

/** Owns the pending safety returns for one laptop on a single screen. */
final class TaskRollbackPanel {
    private static final long RETRY_INTERVAL_MS = 5_000L;
    private static final long SECOND_MS = 1_000L;

    private final Context context;
    private final TasksApi api;
    private final Executor worker;
    private final Consumer<String> showError;
    private final Runnable onResolved;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, TasksApi.Rollback> pending = new LinkedHashMap<>();
    private final List<Countdown> countdowns = new ArrayList<>();
    private final Runnable poll = this::refresh;
    private final Runnable tick = this::updateCountdowns;

    private LinearLayout host;
    private boolean active;
    private boolean closed;
    private boolean reading;
    private String resolvingId;
    private int revision;

    TaskRollbackPanel(Context context, TasksApi api, Executor worker, Consumer<String> showError,
            Runnable onResolved) {
        this.context = context;
        this.api = api;
        this.worker = worker;
        this.showError = showError;
        this.onResolved = onResolved;
    }

    View buildView() {
        host = new LinearLayout(context);
        host.setOrientation(LinearLayout.VERTICAL);
        render();
        return host;
    }

    void releaseView() {
        host = null;
        countdowns.clear();
        ui.removeCallbacks(tick);
    }

    void resume() {
        active = true;
        if (reading) revision++;
        render();
        refresh();
    }

    void pause() {
        active = false;
        ui.removeCallbacks(poll);
        ui.removeCallbacks(tick);
    }

    void close() {
        closed = true;
        pause();
        releaseView();
        ui.removeCallbacksAndMessages(null);
    }

    void show(TasksApi.Rollback rollback) {
        if (rollback == null || closed) return;
        revision++;
        pending.put(rollback.id, rollback);
        render();
    }

    void refresh() {
        ui.removeCallbacks(poll);
        if (!active || closed || reading || resolvingId != null || AppLock.locked(context)) return;
        reading = true;
        int requestRevision = revision;
        worker.execute(() -> {
            List<TasksApi.Rollback> result;
            try {
                result = api.getRollbacks();
            } catch (Exception unavailable) {
                // Keep any deadline already received until it expires or the server confirms resolution.
                result = null;
            }
            List<TasksApi.Rollback> received = result;
            ui.post(() -> {
                reading = false;
                if (closed || !active) return;
                if (requestRevision == revision && received != null) {
                    boolean changed = pending.size() != received.size();
                    for (TasksApi.Rollback rollback : received) {
                        TasksApi.Rollback previous = pending.get(rollback.id);
                        changed |= previous == null || previous.dueAt != rollback.dueAt;
                    }
                    if (changed) {
                        pending.clear();
                        for (TasksApi.Rollback rollback : received) pending.put(rollback.id, rollback);
                        render();
                    }
                }
                ui.postDelayed(poll, requestRevision == revision ? RETRY_INTERVAL_MS : 0);
            });
        });
    }

    private void resolve(TasksApi.Rollback rollback, String action) {
        if (!active || closed || resolvingId != null || AppLock.locked(context)
                || rollback.elapsedDeadline <= SystemClock.elapsedRealtime()) return;
        resolvingId = rollback.id;
        revision++;
        updateCountdowns();
        worker.execute(() -> {
            String error = null;
            try {
                api.resolveRollback(rollback.id, action);
            } catch (Exception failure) {
                error = Remote.explain(context, failure);
            }
            String message = error;
            ui.post(() -> {
                if (closed) return;
                resolvingId = null;
                if (message == null) {
                    pending.remove(rollback.id);
                    if (active) onResolved.run();
                } else if (active) {
                    showError.accept(message);
                }
                render();
                refresh();
            });
        });
    }

    private void render() {
        if (host == null) return;
        host.removeAllViews();
        countdowns.clear();
        long now = SystemClock.elapsedRealtime();
        pending.values().removeIf(rollback -> rollback.elapsedDeadline <= now);
        for (TasksApi.Rollback rollback : pending.values()) addNotice(rollback);
        host.setVisibility(countdowns.isEmpty() ? View.GONE : View.VISIBLE);
        updateCountdowns();
    }

    private void addNotice(TasksApi.Rollback rollback) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 8));
        card.setBackground(shape(context, SURFACE, 14, GOLD));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = dp(context, 8);
        host.addView(card, cardParams);

        TextView deadline = new TextView(context);
        deadline.setTextColor(INK);
        deadline.setTextSize(15);
        deadline.setGravity(Gravity.START);
        card.addView(deadline, -1, -2);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        Button keep = addAction(actions, R.string.tasks_rollback_keep, () -> resolve(rollback, TasksApi.ROLLBACK_KEEP));
        Button now = addAction(actions, R.string.tasks_rollback_now, () -> resolve(rollback, TasksApi.ROLLBACK_NOW));
        card.addView(actions, -1, -2);
        countdowns.add(new Countdown(rollback, deadline, keep, now));
    }

    private Button addAction(LinearLayout row, int label, Runnable click) {
        Button button = new Button(context, null, android.R.attr.borderlessButtonStyle);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(INK);
        button.setMinHeight(dp(context, 48));
        button.setOnClickListener(view -> click.run());
        row.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private void updateCountdowns() {
        ui.removeCallbacks(tick);
        long now = SystemClock.elapsedRealtime();
        for (Countdown countdown : countdowns) {
            long remaining = countdown.rollback.elapsedDeadline - now;
            if (remaining <= 0) {
                render();
                return;
            }
            long seconds = (remaining + SECOND_MS - 1) / SECOND_MS;
            String time = BidiFormatter.getInstance(context.getResources().getConfiguration().getLocales().get(0))
                .unicodeWrap(DateUtils.formatElapsedTime(seconds));
            countdown.deadline.setText(context.getString(R.string.tasks_rollback_countdown, time));
            countdown.keep.setEnabled(active && resolvingId == null);
            countdown.now.setEnabled(active && resolvingId == null);
        }
        if (active && !countdowns.isEmpty()) ui.postDelayed(tick, SECOND_MS);
    }

    private record Countdown(TasksApi.Rollback rollback, TextView deadline, Button keep, Button now) {}
}
