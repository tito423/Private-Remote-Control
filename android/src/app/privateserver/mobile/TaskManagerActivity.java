package app.privateserver.mobile;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.BidiFormatter;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static app.privateserver.mobile.Design.*;

/**
 * Full-control Windows Task Manager screen with four tabs:
 * Processes (auto-refresh 2s, grouping, search, sort, bottom-sheet actions, Run new task FAB),
 * Performance (live 60s CPU/memory graphs, disks, network, GPU, battery, uptime),
 * Startup apps (toggle switches), and Services (search + start/stop/restart with confirmation).
 */
public final class TaskManagerActivity extends LocalizedActivity {
    static final String EXTRA_ADDRESS = "address";
    static final String EXTRA_TAB = "tab";

    private static final int TAB_PROCESSES = 0;
    private static final int TAB_PERFORMANCE = 1;
    private static final int TAB_STARTUP = 2;
    private static final int TAB_SERVICES = 3;

    private static final String SORT_CPU = "cpu";
    private static final String SORT_MEMORY = "memory";
    private static final String SORT_NAME = "name";

    private static final long REFRESH_INTERVAL_MS = 2_000L;

    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private String address = "";
    private TasksApi api;
    private TaskRollbackPanel rollbacks;
    private int currentTab = TAB_PROCESSES;
    private boolean screenVisible;
    private boolean loadingTab;
    private boolean reloadRequested;
    private boolean taskActionPending;
    private int loadGeneration;

    // Tab views & navigation
    private final TextView[] tabButtons = new TextView[4];
    private final View[] tabPanels = new View[4];
    private TextView errorBanner;

    // Tab 0: Processes
    private String processQuery = "";
    private String processSort = SORT_CPU;
    private boolean processSortDesc = true;
    private TasksApi.ProcessSnapshot lastProcesses;
    private ProcessListAdapter processAdapter;
    private TextView processSummaryView;
    private TextView processEmptyView;
    private final TextView[] sortPills = new TextView[3];
    private final String[] sortKeys = { SORT_CPU, SORT_MEMORY, SORT_NAME };

    // Tab 1: Performance
    private MiniGraphView cpuGraph;
    private MiniGraphView memoryGraph;
    private TextView cpuPercentLabel;
    private TextView cpuDetailLabel;
    private TextView memoryPercentLabel;
    private TextView memoryDetailLabel;
    private LinearLayout disksContainer;
    private LinearLayout networkContainer;
    private LinearLayout gpuCard;
    private LinearLayout gpuContainer;
    private LinearLayout systemCard;
    private LinearLayout systemContainer;
    private TextView performanceEmptyView;

    // Tab 2: Startup
    private String startupQuery = "";
    private List<TasksApi.StartupItem> allStartup = new ArrayList<>();
    private TaskManagerLists.StartupAdapter startupAdapter;
    private TextView startupEmptyView;
    private boolean startupLoaded;

    // Tab 3: Services
    private String serviceQuery = "";
    private List<TasksApi.ServiceItem> allServices = new ArrayList<>();
    private TaskManagerLists.ServiceAdapter serviceAdapter;
    private TextView serviceEmptyView;
    private boolean servicesLoaded;

    private final Runnable autoRefreshTick = new Runnable() {
        @Override public void run() {
            refreshCurrentTab(true);
            scheduleAutoRefresh();
        }
    };

    static Intent intent(Context context, String address) {
        return new Intent(context, TaskManagerActivity.class).putExtra(EXTRA_ADDRESS, address);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        DeviceAuth.init(this);
        Design.applyTheme(this);

        address = getIntent().getStringExtra(EXTRA_ADDRESS);
        if (address == null || address.isEmpty()) address = AppSettings.currentLaptop();
        if (saved != null) {
            currentTab = saved.getInt("tab", TAB_PROCESSES);
            processSort = saved.getString("sort", SORT_CPU);
            processSortDesc = saved.getBoolean("sortDesc", true);
        } else {
            int requestedTab = getIntent().getIntExtra(EXTRA_TAB, TAB_PROCESSES);
            if (requestedTab >= TAB_PROCESSES && requestedTab <= TAB_SERVICES) currentTab = requestedTab;
        }
        if (address == null || address.isEmpty()) {
            toast(getString(R.string.set_computer_address_first));
            finish();
            return;
        }
        try {
            api = new TasksApi(address);
        } catch (Exception invalid) {
            toast(Remote.explain(this, invalid));
            finish();
            return;
        }

        rollbacks = new TaskRollbackPanel(this, api, workers, this::toast, this::refreshAfterAction);
        buildUi();
        selectTab(currentTab, false);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", currentTab);
        out.putString("sort", processSort);
        out.putBoolean("sortDesc", processSortDesc);
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing() || rollbacks == null) return;
        screenVisible = true;
        if (!AppLock.locked(this)) {
            rollbacks.resume();
            refreshCurrentTab(false);
            scheduleAutoRefresh();
        }
    }

    @Override protected void onPause() {
        screenVisible = false;
        loadGeneration++;
        reloadRequested = false;
        if (rollbacks != null) rollbacks.pause();
        ui.removeCallbacks(autoRefreshTick);
        super.onPause();
    }

    @Override protected void onDestroy() {
        screenVisible = false;
        if (rollbacks != null) rollbacks.close();
        ui.removeCallbacksAndMessages(null);
        workers.shutdownNow();
        super.onDestroy();
    }

    // ==================== Layout ====================

    private void buildUi() {
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.setFocusableInTouchMode(true);

        // Top app bar
        LinearLayout bar = row();
        pad(bar, 14, 10);
        bar.addView(iconButton("back", getString(R.string.back), this::finish), d(48), d(48));

        LinearLayout titleBox = column();
        titleBox.setPaddingRelative(d(10), 0, d(8), 0);
        TextView title = label(getString(R.string.task_manager), 20, INK, true);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(title, new LinearLayout.LayoutParams(-1, -2));

        AppSettings.Laptop laptop = AppSettings.laptop(address);
        String subtitle = laptop != null ? laptop.name : address;
        TextView sub = label(subtitle, 12, MUTED, false);
        sub.setMaxLines(1);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        weighted(bar, titleBox, -2, 6);

        bar.addView(iconButton("refresh", getString(R.string.refresh), () -> {
            rollbacks.refresh();
            refreshCurrentTab(false);
        }), d(48), d(48));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        // Four tabs strip
        LinearLayout tabStrip = row();
        pad(tabStrip, 12, 4);
        int[] tabLabels = {
            R.string.tasks_tab_processes,
            R.string.tasks_tab_performance,
            R.string.tasks_tab_startup,
            R.string.tasks_tab_services
        };
        for (int i = 0; i < tabLabels.length; i++) {
            final int tabIndex = i;
            TextView tab = label(getString(tabLabels[i]), 13, MUTED, true);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setEllipsize(TextUtils.TruncateAt.END);
            tab.setPadding(d(6), d(9), d(6), d(9));
            tab.setMinHeight(d(48));
            tab.setFocusable(true);
            tab.setOnClickListener(v -> selectTab(tabIndex, true));
            tabButtons[i] = tab;
            weighted(tabStrip, tab, -2, i < tabLabels.length - 1 ? 6 : 0);
        }
        root.addView(tabStrip, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams rollbackParams = new LinearLayout.LayoutParams(-1, -2);
        rollbackParams.setMargins(d(14), 0, d(14), d(4));
        root.addView(rollbacks.buildView(), rollbackParams);

        // Error banner (hidden when healthy)
        errorBanner = label("", 13, RED, false);
        errorBanner.setPadding(d(14), d(9), d(14), d(9));
        errorBanner.setBackground(shape(this, (RED & 0x00FFFFFF) | 0x20000000, 12, RED));
        LinearLayout.LayoutParams errParams = new LinearLayout.LayoutParams(-1, -2);
        errParams.setMargins(d(14), d(6), d(14), d(4));
        errorBanner.setVisibility(View.GONE);
        errorBanner.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(errorBanner, errParams);

        // Tab content host
        FrameLayout host = new FrameLayout(this);
        tabPanels[TAB_PROCESSES] = buildProcessesTab();
        tabPanels[TAB_PERFORMANCE] = buildPerformanceTab();
        tabPanels[TAB_STARTUP] = buildStartupTab();
        tabPanels[TAB_SERVICES] = buildServicesTab();
        for (View panel : tabPanels) {
            panel.setVisibility(View.GONE);
            host.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        }
        root.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        root.requestFocus();
    }

    private View buildProcessesTab() {
        FrameLayout frame = new FrameLayout(this);
        LinearLayout body = column();
        body.setPadding(d(14), d(6), d(14), 0);

        processSummaryView = label(getString(R.string.tasks_loading), 12.5f, MUTED, false);
        processSummaryView.setPadding(d(2), d(2), d(2), d(6));
        body.addView(processSummaryView, new LinearLayout.LayoutParams(-1, -2));

        EditText search = searchField(getString(R.string.tasks_search_processes), query -> {
            processQuery = query;
            applyProcessFilterAndSort();
        });
        body.addView(search, new LinearLayout.LayoutParams(-1, d(44)));
        space(body, 8);

        LinearLayout sortRow = row();
        int[] sortLabels = { R.string.tasks_sort_cpu, R.string.tasks_sort_memory, R.string.tasks_sort_name };
        for (int i = 0; i < sortKeys.length; i++) {
            final String key = sortKeys[i];
            TextView pill = label(getString(sortLabels[i]), 12.5f, MUTED, true);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(d(10), d(7), d(10), d(7));
            pill.setFocusable(true);
            pill.setOnClickListener(v -> {
                if (processSort.equals(key)) processSortDesc = !processSortDesc;
                else {
                    processSort = key;
                    processSortDesc = !SORT_NAME.equals(key);
                }
                updateSortPills();
                applyProcessFilterAndSort();
            });
            sortPills[i] = pill;
            weighted(sortRow, pill, -2, i < sortKeys.length - 1 ? 6 : 0);
        }
        updateSortPills();
        body.addView(sortRow, new LinearLayout.LayoutParams(-1, -2));
        space(body, 6);

        FrameLayout listHost = new FrameLayout(this);
        RecyclerView recycler = new RecyclerView(this);
        recycler.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setItemAnimator(null);
        recycler.setClipToPadding(false);
        recycler.setPadding(0, 0, 0, d(82));
        processAdapter = new ProcessListAdapter(this, this::showProcessSheet);
        recycler.setAdapter(processAdapter);
        listHost.addView(recycler, new FrameLayout.LayoutParams(-1, -1));

        processEmptyView = emptyText(getString(R.string.tasks_loading));
        listHost.addView(processEmptyView, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        body.addView(listHost, new LinearLayout.LayoutParams(-1, 0, 1f));
        frame.addView(body, new FrameLayout.LayoutParams(-1, -1));

        // Floating Action Button: Run new task
        LinearLayout fab = row();
        fab.setGravity(Gravity.CENTER);
        fab.setPadding(d(16), d(12), d(18), d(12));
        button(fab, LIME, 24, 0);
        fab.setElevation(d(6));
        fab.addView(new Icon(this, "plus", DARK), d(18), d(18));
        TextView fabText = label(getString(R.string.tasks_run_new), 13.5f, DARK, true);
        fabText.setPaddingRelative(d(8), 0, 0, 0);
        fab.addView(fabText);
        fab.setContentDescription(getString(R.string.tasks_run_new));
        fab.setFocusable(true);
        fab.setOnClickListener(v -> showRunTaskDialog());
        FrameLayout.LayoutParams fabParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        fabParams.setMargins(d(16), d(16), d(16), d(16));
        frame.addView(fab, fabParams);
        return frame;
    }

    private View buildPerformanceTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = column();
        body.setPadding(d(14), d(6), d(14), d(20));

        performanceEmptyView = emptyText(getString(R.string.tasks_loading));
        body.addView(performanceEmptyView, new LinearLayout.LayoutParams(-1, -2));

        // CPU Card
        LinearLayout cpuCard = card();
        LinearLayout cpuHeader = row();
        weighted(cpuHeader, label(getString(R.string.tasks_perf_cpu), 16, INK, true), -2, 6);
        cpuPercentLabel = label("—", 18, accentInk(), true);
        cpuPercentLabel.setTextDirection(View.TEXT_DIRECTION_LTR);
        cpuHeader.addView(cpuPercentLabel);
        cpuCard.addView(cpuHeader, new LinearLayout.LayoutParams(-1, -2));
        cpuDetailLabel = label("", 12.5f, MUTED, false);
        cpuDetailLabel.setPadding(0, d(4), 0, d(8));
        cpuCard.addView(cpuDetailLabel, new LinearLayout.LayoutParams(-1, -2));
        cpuGraph = new MiniGraphView(this, accentInk());
        cpuCard.addView(cpuGraph, new LinearLayout.LayoutParams(-1, d(116)));
        body.addView(cpuCard, cardParams());

        // Memory Card
        LinearLayout memCard = card();
        LinearLayout memHeader = row();
        weighted(memHeader, label(getString(R.string.tasks_perf_memory), 16, INK, true), -2, 6);
        memoryPercentLabel = label("—", 18, SKY, true);
        memoryPercentLabel.setTextDirection(View.TEXT_DIRECTION_LTR);
        memHeader.addView(memoryPercentLabel);
        memCard.addView(memHeader, new LinearLayout.LayoutParams(-1, -2));
        memoryDetailLabel = label("", 12.5f, MUTED, false);
        memoryDetailLabel.setPadding(0, d(4), 0, d(8));
        memCard.addView(memoryDetailLabel, new LinearLayout.LayoutParams(-1, -2));
        memoryGraph = new MiniGraphView(this, SKY);
        memCard.addView(memoryGraph, new LinearLayout.LayoutParams(-1, d(116)));
        body.addView(memCard, cardParams());

        // Disks Card
        LinearLayout diskCard = card();
        diskCard.addView(label(getString(R.string.tasks_perf_disks), 16, INK, true), new LinearLayout.LayoutParams(-1, -2));
        space(diskCard, 8);
        disksContainer = column();
        diskCard.addView(disksContainer, new LinearLayout.LayoutParams(-1, -2));
        body.addView(diskCard, cardParams());

        // Network Card
        LinearLayout netCard = card();
        netCard.addView(label(getString(R.string.tasks_perf_network), 16, INK, true), new LinearLayout.LayoutParams(-1, -2));
        space(netCard, 8);
        networkContainer = column();
        netCard.addView(networkContainer, new LinearLayout.LayoutParams(-1, -2));
        body.addView(netCard, cardParams());

        // GPU Card (shown only when GPUs are reported)
        gpuCard = card();
        gpuCard.addView(label(getString(R.string.tasks_perf_gpu), 16, INK, true), new LinearLayout.LayoutParams(-1, -2));
        space(gpuCard, 8);
        gpuContainer = column();
        gpuCard.addView(gpuContainer, new LinearLayout.LayoutParams(-1, -2));
        gpuCard.setVisibility(View.GONE);
        body.addView(gpuCard, cardParams());

        // Battery & Uptime Card
        systemCard = card();
        systemCard.addView(label(getString(R.string.tasks_perf_system), 16, INK, true), new LinearLayout.LayoutParams(-1, -2));
        space(systemCard, 8);
        systemContainer = column();
        systemCard.addView(systemContainer, new LinearLayout.LayoutParams(-1, -2));
        body.addView(systemCard, cardParams());

        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        return scroll;
    }

    private View buildStartupTab() {
        LinearLayout body = column();
        body.setPadding(d(14), d(6), d(14), 0);

        EditText search = searchField(getString(R.string.tasks_search_startup), query -> {
            startupQuery = query;
            applyStartupFilter();
        });
        body.addView(search, new LinearLayout.LayoutParams(-1, d(44)));
        space(body, 8);

        FrameLayout listHost = new FrameLayout(this);
        RecyclerView recycler = new RecyclerView(this);
        recycler.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setItemAnimator(null);
        recycler.setClipToPadding(false);
        recycler.setPadding(0, 0, 0, d(18));
        startupAdapter = new TaskManagerLists.StartupAdapter(this, this::toggleStartupItem);
        recycler.setAdapter(startupAdapter);
        listHost.addView(recycler, new FrameLayout.LayoutParams(-1, -1));

        startupEmptyView = emptyText(getString(R.string.tasks_loading));
        listHost.addView(startupEmptyView, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        body.addView(listHost, new LinearLayout.LayoutParams(-1, 0, 1f));
        return body;
    }

    private View buildServicesTab() {
        LinearLayout body = column();
        body.setPadding(d(14), d(6), d(14), 0);

        EditText search = searchField(getString(R.string.tasks_search_services), query -> {
            serviceQuery = query;
            applyServicesFilter();
        });
        body.addView(search, new LinearLayout.LayoutParams(-1, d(44)));
        space(body, 8);

        FrameLayout listHost = new FrameLayout(this);
        RecyclerView recycler = new RecyclerView(this);
        recycler.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setItemAnimator(null);
        recycler.setClipToPadding(false);
        recycler.setPadding(0, 0, 0, d(18));
        serviceAdapter = new TaskManagerLists.ServiceAdapter(this, this::showServiceSheet);
        recycler.setAdapter(serviceAdapter);
        listHost.addView(recycler, new FrameLayout.LayoutParams(-1, -1));

        serviceEmptyView = emptyText(getString(R.string.tasks_loading));
        listHost.addView(serviceEmptyView, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        body.addView(listHost, new LinearLayout.LayoutParams(-1, 0, 1f));
        return body;
    }

    private void selectTab(int tab, boolean loadNow) {
        if (currentTab != tab) loadGeneration++;
        currentTab = tab;
        for (int i = 0; i < tabButtons.length; i++) {
            boolean selected = i == tab;
            tabButtons[i].setTextColor(selected ? DARK : INK);
            button(tabButtons[i], selected ? LIME : RAISED, 12, selected ? 0 : LINE);
            tabButtons[i].setSelected(selected);
            tabPanels[i].setVisibility(selected ? View.VISIBLE : View.GONE);
        }
        hideError();
        if (loadNow) {
            refreshCurrentTab(false);
            scheduleAutoRefresh();
        }
    }

    private void scheduleAutoRefresh() {
        ui.removeCallbacks(autoRefreshTick);
        if (canUpdate() && (currentTab == TAB_PROCESSES || currentTab == TAB_PERFORMANCE)) {
            ui.postDelayed(autoRefreshTick, REFRESH_INTERVAL_MS);
        }
    }

    private boolean canUpdate() {
        return screenVisible && !isFinishing() && !isDestroyed() && !AppLock.locked(this);
    }

    private void refreshCurrentTab(boolean auto) {
        if (!canUpdate()) return;
        if (loadingTab) {
            reloadRequested |= !auto;
            return;
        }
        switch (currentTab) {
            case TAB_PROCESSES -> loadTab(api::getProcesses, snapshot -> {
                lastProcesses = snapshot;
                updateProcessSummary(snapshot);
                applyProcessFilterAndSort();
            }, lastProcesses == null ? processEmptyView : null);
            case TAB_PERFORMANCE -> loadTab(api::getPerformance, snapshot -> {
                performanceEmptyView.setVisibility(View.GONE);
                renderPerformance(snapshot, System.currentTimeMillis());
            }, performanceEmptyView);
            case TAB_STARTUP -> loadTab(api::getStartup, items -> {
                startupLoaded = true;
                allStartup = items;
                applyStartupFilter();
            }, startupLoaded ? null : startupEmptyView);
            case TAB_SERVICES -> loadTab(api::getServices, items -> {
                servicesLoaded = true;
                allServices = items;
                applyServicesFilter();
            }, servicesLoaded ? null : serviceEmptyView);
        }
    }

    private <T> void loadTab(Callable<T> read, Consumer<T> render, TextView emptyView) {
        loadingTab = true;
        int generation = loadGeneration;
        workers.execute(() -> {
            try {
                T result = read.call();
                ui.post(() -> finishLoad(generation, () -> {
                    hideError();
                    render.accept(result);
                }));
            } catch (Exception error) {
                ui.post(() -> finishLoad(generation, () -> {
                    showError(Remote.explain(this, error));
                    if (emptyView != null) emptyView.setVisibility(View.GONE);
                }));
            }
        });
    }

    private void finishLoad(int generation, Runnable update) {
        loadingTab = false;
        if (!canUpdate()) return;
        if (generation == loadGeneration) update.run();
        if (reloadRequested) {
            reloadRequested = false;
            refreshCurrentTab(false);
        }
    }

    private void refreshAfterAction() {
        loadGeneration++;
        refreshCurrentTab(false);
    }

    private void runTaskAction(Callable<TasksApi.ActionResult> operation, Consumer<TasksApi.ActionResult> success) {
        if (!canUpdate() || taskActionPending) return;
        taskActionPending = true;
        workers.execute(() -> {
            try {
                TasksApi.ActionResult result = operation.call();
                ui.post(() -> {
                    taskActionPending = false;
                    if (isFinishing() || isDestroyed()) return;
                    rollbacks.show(result.rollback);
                    if (canUpdate()) success.accept(result);
                    refreshAfterAction();
                });
            } catch (Exception error) {
                ui.post(() -> {
                    taskActionPending = false;
                    if (!canUpdate()) return;
                    toast(Remote.explain(this, error));
                    rollbacks.refresh();
                    refreshAfterAction();
                });
            }
        });
    }

    // ==================== Tab 0: Processes Logic ====================

    private void updateProcessSummary(TasksApi.ProcessSnapshot snapshot) {
        BidiFormatter bidi = bidi();
        String cpu = bidi.unicodeWrap(TasksApi.formatPercent(snapshot.totalCpuPercent));
        String mem;
        if (snapshot.memoryUsedBytes != null && snapshot.memoryTotalBytes != null && snapshot.memoryTotalBytes > 0) {
            mem = bidi.unicodeWrap(getString(R.string.progress_fraction,
                Design.fileSize(this, snapshot.memoryUsedBytes),
                Design.fileSize(this, snapshot.memoryTotalBytes)));
        } else if (snapshot.memoryUsedBytes != null) {
            mem = bidi.unicodeWrap(Design.fileSize(this, snapshot.memoryUsedBytes));
        } else {
            mem = "—";
        }
        processSummaryView.setText(getString(R.string.tasks_process_summary,
            cpu, mem, snapshot.processes.size()));
    }

    private void updateSortPills() {
        int[] sortLabels = { R.string.tasks_sort_cpu, R.string.tasks_sort_memory, R.string.tasks_sort_name };
        String arrow = processSortDesc ? " ↓" : " ↑";
        for (int i = 0; i < sortPills.length; i++) {
            boolean active = sortKeys[i].equals(processSort);
            sortPills[i].setText(getString(sortLabels[i]) + (active ? arrow : ""));
            sortPills[i].setTextColor(active ? DARK : INK);
            button(sortPills[i], active ? LIME : RAISED, 11, active ? 0 : LINE);
        }
    }

    private void applyProcessFilterAndSort() {
        if (lastProcesses == null) return;
        String q = processQuery.trim().toLowerCase(Locale.ROOT);
        List<TasksApi.ProcessItem> apps = new ArrayList<>();
        List<TasksApi.ProcessItem> background = new ArrayList<>();
        List<TasksApi.ProcessItem> windows = new ArrayList<>();

        for (TasksApi.ProcessItem item : lastProcesses.processes) {
            if (!q.isEmpty() && !matchesProcess(item, q)) continue;
            switch (item.kind) {
                case TasksApi.KIND_APP -> apps.add(item);
                case TasksApi.KIND_WINDOWS -> windows.add(item);
                default -> background.add(item);
            }
        }

        Comparator<TasksApi.ProcessItem> comparator = processComparator();
        apps.sort(comparator);
        background.sort(comparator);
        windows.sort(comparator);

        List<ProcessListAdapter.Row> rows = new ArrayList<>();
        appendGroup(rows, TasksApi.KIND_APP, getString(R.string.tasks_group_apps), apps);
        appendGroup(rows, TasksApi.KIND_BACKGROUND, getString(R.string.tasks_group_background), background);
        appendGroup(rows, TasksApi.KIND_WINDOWS, getString(R.string.tasks_group_windows), windows);
        processAdapter.submitRows(rows);

        if (rows.isEmpty()) {
            processEmptyView.setText(R.string.tasks_no_matching_processes);
            processEmptyView.setVisibility(View.VISIBLE);
        } else {
            processEmptyView.setVisibility(View.GONE);
        }
    }

    private static boolean matchesProcess(TasksApi.ProcessItem item, String q) {
        return item.name.toLowerCase(Locale.ROOT).contains(q)
            || item.title.toLowerCase(Locale.ROOT).contains(q)
            || item.path.toLowerCase(Locale.ROOT).contains(q)
            || String.valueOf(item.pid).contains(q);
    }

    private Comparator<TasksApi.ProcessItem> processComparator() {
        Comparator<TasksApi.ProcessItem> cmp = switch (processSort) {
            case SORT_MEMORY -> Comparator.comparingLong(p -> p.memoryBytes == null ? -1 : p.memoryBytes);
            case SORT_NAME -> Comparator.comparing(p -> p.name.toLowerCase(Locale.ROOT));
            default -> Comparator.comparingDouble(p -> p.cpuPercent == null ? -1 : p.cpuPercent);
        };
        if (processSortDesc) cmp = cmp.reversed();
        return cmp.thenComparing(p -> p.name.toLowerCase(Locale.ROOT)).thenComparingInt(p -> p.pid);
    }

    private static void appendGroup(List<ProcessListAdapter.Row> out, String key, String title,
            List<TasksApi.ProcessItem> group) {
        if (group.isEmpty()) return;
        out.add(ProcessListAdapter.Row.groupHeader(key, title, group.size()));
        for (TasksApi.ProcessItem item : group) out.add(ProcessListAdapter.Row.item(item));
    }

    // ==================== Process Bottom Sheet & Actions ====================

    private void showProcessSheet(TasksApi.ProcessItem item) {
        Dialog sheet = createBottomSheet();
        LinearLayout box = column();
        pad(box, 18, 16);
        box.setBackground(shape(this, SURFACE, 22, LINE));

        // Handle bar
        View handle = new View(this);
        handle.setBackground(shape(this, LINE, 3, 0));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(d(42), d(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = d(14);
        box.addView(handle, handleParams);

        // Header
        LinearLayout header = row();
        TextView title = label(item.name.isEmpty() ? "PID " + item.pid : item.name, 18, INK, true);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        weighted(header, title, -2, 8);
        TaskGuardBadge badge = new TaskGuardBadge(this);
        badge.bind(item.guard);
        header.addView(badge, d(20), d(20));
        box.addView(header, new LinearLayout.LayoutParams(-1, -2));

        String metaLine = !item.title.isEmpty()
            ? bidi().unicodeWrap(item.title) + " · " + getString(R.string.tasks_pid_only, item.pid)
            : getString(R.string.tasks_pid_only, item.pid);
        TextView meta = label(metaLine, 13, MUTED, false);
        meta.setMaxLines(2);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setPadding(0, d(4), 0, d(12));
        box.addView(meta, new LinearLayout.LayoutParams(-1, -2));

        if (item.guard == TasksApi.Guard.CRITICAL) {
            addGuardNotice(box, R.string.tasks_protected_notice);
        } else {
            box.addView(sheetAction(getString(R.string.tasks_end_task), RED, () -> {
                sheet.dismiss();
                confirmKill(item, false);
            }), sheetActionParams());
            box.addView(sheetAction(getString(R.string.tasks_end_tree), RED, () -> {
                sheet.dismiss();
                confirmKill(item, true);
            }), sheetActionParams());
            box.addView(sheetAction(getString(R.string.tasks_set_priority), INK, () -> {
                sheet.dismiss();
                showPriorityDialog(item);
            }), sheetActionParams());
        }

        box.addView(sheetAction(getString(R.string.details), INK, () -> {
            sheet.dismiss();
            showProcessDetails(item);
        }), sheetActionParams());

        sheet.setContentView(box);
        showBottomSheet(sheet);
    }

    private void confirmKill(TasksApi.ProcessItem item, boolean tree) {
        String title = getString(tree ? R.string.tasks_end_tree : R.string.tasks_end_task);
        String name = bidi().unicodeWrap(item.name);
        String message = getString(tree ? R.string.tasks_confirm_end_tree : R.string.tasks_confirm_end_task,
            name, item.pid);
        TasksApi.Guard guard = tree ? treeGuard(item) : item.guard;
        if (guard == TasksApi.Guard.CRITICAL) {
            toast(getString(R.string.tasks_critical_tree));
            return;
        }
        confirmGuardedAction(title, message, guard, acceptRisk -> runTaskAction(
            () -> api.killProcess(item, tree, acceptRisk),
            result -> toast(result.endedCount == 0 ? getString(R.string.tasks_process_ended_named, name)
                : getString(R.string.tasks_process_ended, name, result.endedCount))));
    }

    private TasksApi.Guard treeGuard(TasksApi.ProcessItem root) {
        if (lastProcesses == null) return root.guard;
        Map<Integer, List<TasksApi.ProcessItem>> children = new HashMap<>();
        for (TasksApi.ProcessItem process : lastProcesses.processes) {
            children.computeIfAbsent(process.parentPid, key -> new ArrayList<>()).add(process);
        }
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<TasksApi.ProcessItem> remaining = new ArrayDeque<>();
        remaining.add(root);
        TasksApi.Guard guard = root.guard;
        while (!remaining.isEmpty()) {
            TasksApi.ProcessItem process = remaining.remove();
            if (!seen.add(process.pid)) continue;
            if (process.guard == TasksApi.Guard.CRITICAL) return TasksApi.Guard.CRITICAL;
            if (process.guard == TasksApi.Guard.CONNECTION) guard = TasksApi.Guard.CONNECTION;
            List<TasksApi.ProcessItem> direct = children.get(process.pid);
            if (direct != null) remaining.addAll(direct);
        }
        return guard;
    }

    private void showPriorityDialog(TasksApi.ProcessItem item) {
        String[] labels = {
            getString(R.string.tasks_priority_idle),
            getString(R.string.tasks_priority_below),
            getString(R.string.tasks_priority_normal),
            getString(R.string.tasks_priority_above),
            getString(R.string.tasks_priority_high)
        };
        AlertDialog picker = dialogBuilder()
            .setTitle(getString(R.string.tasks_priority_title, bidi().unicodeWrap(item.name)))
            .setItems(labels, (dialog, which) -> {
                String priority = TasksApi.PRIORITIES[which];
                String priorityLabel = labels[which];
                String name = bidi().unicodeWrap(item.name);
                Consumer<Boolean> update = acceptRisk -> runTaskAction(
                    () -> api.setPriority(item, priority, acceptRisk),
                    result -> toast(getString(R.string.tasks_priority_updated, name, priorityLabel)));
                if (item.guard == TasksApi.Guard.CONNECTION) {
                    confirmGuardedAction(getString(R.string.tasks_set_priority),
                        getString(R.string.tasks_confirm_priority, name, priorityLabel), item.guard, update);
                } else {
                    update.accept(false);
                }
            })
            .setNegativeButton(R.string.cancel, null)
            .create();
        styleDialog(picker);
    }

    private void showProcessDetails(TasksApi.ProcessItem item) {
        StringBuilder details = new StringBuilder();
        details.append(getString(R.string.tasks_detail_pid, item.pid)).append('\n');
        details.append(getString(R.string.tasks_detail_parent_pid, item.parentPid)).append('\n');
        details.append(getString(R.string.tasks_detail_path, item.path.isEmpty() ? "—" : item.path)).append('\n');
        details.append(getString(R.string.tasks_detail_user, item.user.isEmpty() ? "—" : item.user)).append('\n');
        details.append(getString(R.string.tasks_detail_session, item.sessionId)).append('\n');
        details.append(getString(R.string.tasks_detail_cpu, TasksApi.formatPercent(item.cpuPercent))).append('\n');
        details.append(getString(R.string.tasks_detail_memory, TasksApi.formatMemory(this, item.memoryBytes))).append('\n');
        details.append(getString(R.string.tasks_detail_elevated,
            getString(item.elevated ? R.string.tasks_yes : R.string.tasks_no))).append('\n');
        details.append(getString(R.string.tasks_detail_responding,
            getString(item.responding ? R.string.tasks_yes : R.string.tasks_no)));
        if (item.guard == TasksApi.Guard.CRITICAL) {
            details.append('\n').append(getString(R.string.tasks_protected_process));
        }
        if (item.selfProcess) {
            details.append('\n').append(getString(R.string.tasks_self_process));
        }
        AlertDialog dialog = dialogBuilder()
            .setTitle(item.name.isEmpty() ? "PID " + item.pid : item.name)
            .setMessage(details.toString())
            .setPositiveButton(R.string.close, null)
            .create();
        styleDialog(dialog);
    }

    // ==================== Run New Task Dialog + Installed Apps Picker ====================

    private void showRunTaskDialog() {
        LinearLayout container = column();
        pad(container, 16, 10);

        TextView cmdCaption = label(getString(R.string.tasks_command_label), 13, MUTED, true);
        container.addView(cmdCaption, new LinearLayout.LayoutParams(-1, -2));
        space(container, 4);
        EditText commandInput = textField(getString(R.string.tasks_command_hint));
        commandInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        container.addView(commandInput, new LinearLayout.LayoutParams(-1, d(46)));
        space(container, 10);

        TextView argsCaption = label(getString(R.string.tasks_arguments_label), 13, MUTED, true);
        container.addView(argsCaption, new LinearLayout.LayoutParams(-1, -2));
        space(container, 4);
        EditText argsInput = textField(getString(R.string.tasks_arguments_hint));
        argsInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        container.addView(argsInput, new LinearLayout.LayoutParams(-1, d(44)));
        space(container, 10);

        LinearLayout adminRow = row();
        pad(adminRow, 12, 8);
        adminRow.setBackground(shape(this, RAISED, 12, LINE));
        LinearLayout adminText = column();
        adminText.addView(label(getString(R.string.tasks_run_as_admin), 14.5f, INK, true), new LinearLayout.LayoutParams(-1, -2));
        adminText.addView(label(getString(R.string.tasks_run_as_admin_hint), 11.5f, MUTED, false), new LinearLayout.LayoutParams(-1, -2));
        weighted(adminRow, adminText, -2, 8);
        Switch adminSwitch = new Switch(this);
        adminSwitch.setContentDescription(getString(R.string.tasks_run_as_admin));
        adminRow.addView(adminSwitch, new LinearLayout.LayoutParams(-2, -2));
        adminRow.setOnClickListener(v -> adminSwitch.toggle());
        container.addView(adminRow, new LinearLayout.LayoutParams(-1, -2));
        space(container, 12);

        TextView appsTitle = label(getString(R.string.tasks_installed_apps), 13.5f, INK, true);
        container.addView(appsTitle, new LinearLayout.LayoutParams(-1, -2));
        space(container, 6);

        EditText appSearch = textField(getString(R.string.tasks_search_apps));
        container.addView(appSearch, new LinearLayout.LayoutParams(-1, d(42)));
        space(container, 6);

        TextView appsStatus = label(getString(R.string.tasks_loading), 12.5f, MUTED, false);
        appsStatus.setPadding(d(4), d(6), d(4), d(6));
        container.addView(appsStatus, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout appsList = column();
        ScrollView appsScroll = new ScrollView(this);
        appsScroll.addView(appsList, new FrameLayout.LayoutParams(-1, -2));
        container.addView(appsScroll, new LinearLayout.LayoutParams(-1, d(180)));

        final List<TasksApi.InstalledApp> loadedApps = new ArrayList<>();
        Runnable renderApps = () -> {
            appsList.removeAllViews();
            String q = appSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
            int shown = 0;
            for (TasksApi.InstalledApp app : loadedApps) {
                if (!q.isEmpty() && !app.name.toLowerCase(Locale.ROOT).contains(q)
                        && !app.command.toLowerCase(Locale.ROOT).contains(q)) continue;
                LinearLayout itemRow = column();
                pad(itemRow, 10, 8);
                button(itemRow, RAISED, 10, LINE);
                TextView n = label(app.name, 14, INK, true);
                n.setSingleLine(true);
                n.setEllipsize(TextUtils.TruncateAt.END);
                itemRow.addView(n, new LinearLayout.LayoutParams(-1, -2));
                TextView c = label(app.command, 11, MUTED, false);
                c.setSingleLine(true);
                c.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                c.setTextDirection(View.TEXT_DIRECTION_LTR);
                itemRow.addView(c, new LinearLayout.LayoutParams(-1, -2));
                itemRow.setOnClickListener(v -> {
                    commandInput.setText(app.command);
                    commandInput.setSelection(app.command.length());
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = d(5);
                appsList.addView(itemRow, lp);
                shown++;
                if (shown >= 60) break;
            }
            appsStatus.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
            if (shown == 0 && !loadedApps.isEmpty()) {
                appsStatus.setText(R.string.tasks_no_matching_apps);
            }
        };

        appSearch.addTextChangedListener(new SimpleWatcher(query -> renderApps.run()));

        ScrollView outerScroll = new ScrollView(this);
        outerScroll.addView(container, new FrameLayout.LayoutParams(-1, -2));

        AlertDialog dialog = dialogBuilder()
            .setTitle(R.string.tasks_run_new)
            .setView(outerScroll)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.tasks_run_button, null)
            .create();
        styleDialog(dialog);

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String cmd = commandInput.getText().toString();
            String args = argsInput.getText().toString();
            boolean admin = adminSwitch.isChecked();
            if (cmd.trim().isEmpty()) {
                commandInput.setError(getString(R.string.tasks_invalid_command));
                return;
            }
            btn.setEnabled(false);
            workers.execute(() -> {
                try {
                    Integer pid = api.startTask(cmd, args, admin);
                    ui.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        dialog.dismiss();
                        toast(pid != null
                            ? getString(R.string.tasks_started_with_pid, pid)
                            : getString(R.string.tasks_started));
                        refreshAfterAction();
                    });
                } catch (Exception error) {
                    ui.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        btn.setEnabled(true);
                        toast(Remote.explain(this, error));
                    });
                }
            });
        });

        workers.execute(() -> {
            try {
                List<TasksApi.InstalledApp> apps = api.getApps();
                ui.post(() -> {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    loadedApps.clear();
                    loadedApps.addAll(apps);
                    if (apps.isEmpty()) {
                        appsStatus.setText(R.string.tasks_no_apps_found);
                        appsStatus.setVisibility(View.VISIBLE);
                    } else {
                        renderApps.run();
                    }
                });
            } catch (Exception error) {
                ui.post(() -> {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    appsStatus.setText(Remote.explain(this, error));
                    appsStatus.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    // ==================== Tab 1: Performance Logic ====================

    private void renderPerformance(TasksApi.PerformanceSnapshot snap, long now) {
        BidiFormatter bidi = bidi();
        // CPU
        if (snap.cpu != null) {
            cpuPercentLabel.setText(TasksApi.formatPercent(snap.cpu.percent));
            if (snap.cpu.percent != null) cpuGraph.addSample(now, snap.cpu.percent);
            List<String> parts = new ArrayList<>();
            if (!snap.cpu.name.isEmpty()) parts.add(bidi.unicodeWrap(snap.cpu.name));
            if (snap.cpu.cores != null && snap.cpu.threads != null) {
                parts.add(getString(R.string.tasks_cpu_cores_threads, snap.cpu.cores, snap.cpu.threads));
            } else if (snap.cpu.cores != null) {
                parts.add(getString(R.string.tasks_cpu_cores_only, snap.cpu.cores));
            }
            if (snap.cpu.speedMHz != null && snap.cpu.speedMHz > 0) {
                parts.add(bidi.unicodeWrap(String.format(Locale.US, "%.2f GHz", snap.cpu.speedMHz / 1000.0)));
            }
            cpuDetailLabel.setText(TextUtils.join(" · ", parts));
        } else {
            cpuPercentLabel.setText("—");
            cpuDetailLabel.setText("");
        }

        // Memory
        if (snap.memory != null) {
            Double memPct = snap.memory.usedPercent();
            memoryPercentLabel.setText(TasksApi.formatPercent(memPct));
            if (memPct != null) memoryGraph.addSample(now, memPct);
            List<String> parts = new ArrayList<>();
            if (snap.memory.usedBytes != null && snap.memory.totalBytes != null) {
                parts.add(bidi.unicodeWrap(getString(R.string.progress_fraction,
                    Design.fileSize(this, snap.memory.usedBytes),
                    Design.fileSize(this, snap.memory.totalBytes))));
            }
            if (snap.memory.committedBytes != null) {
                parts.add(getString(R.string.tasks_memory_committed,
                    bidi.unicodeWrap(Design.fileSize(this, snap.memory.committedBytes))));
            }
            memoryDetailLabel.setText(TextUtils.join(" · ", parts));
        } else {
            memoryPercentLabel.setText("—");
            memoryDetailLabel.setText("");
        }

        // Disks
        disksContainer.removeAllViews();
        if (snap.disks.isEmpty()) {
            disksContainer.addView(label("—", 13, MUTED, false));
        } else {
            for (int i = 0; i < snap.disks.size(); i++) {
                TasksApi.DiskInfo disk = snap.disks.get(i);
                LinearLayout rowBox = column();
                if (i > 0) rowBox.setPadding(0, d(10), 0, 0);

                LinearLayout top = row();
                String diskTitle = disk.name.isEmpty() ? getString(R.string.disk) : bidi.unicodeWrap(disk.name);
                weighted(top, label(diskTitle, 14.5f, INK, true), -2, 6);
                if (disk.activePercent != null) {
                    TextView active = label(getString(R.string.tasks_disk_active,
                        bidi.unicodeWrap(TasksApi.formatPercent(disk.activePercent))), 12.5f, GOLD, true);
                    top.addView(active);
                }
                rowBox.addView(top, new LinearLayout.LayoutParams(-1, -2));

                String rw = getString(R.string.tasks_disk_rw,
                    bidi.unicodeWrap(TasksApi.formatRate(this, disk.readBps)),
                    bidi.unicodeWrap(TasksApi.formatRate(this, disk.writeBps)));
                rowBox.addView(label(rw, 12, MUTED, false), new LinearLayout.LayoutParams(-1, -2));

                if (disk.freeBytes != null && disk.totalBytes != null && disk.totalBytes > 0) {
                    long used = Math.max(0L, disk.totalBytes - disk.freeBytes);
                    int usedPct = (int) Math.round((used * 100.0) / disk.totalBytes);
                    String cap = getString(R.string.tasks_disk_free,
                        bidi.unicodeWrap(Design.fileSize(this, disk.freeBytes)),
                        bidi.unicodeWrap(Design.fileSize(this, disk.totalBytes)));
                    TextView capLabel = label(cap, 12, MUTED, false);
                    capLabel.setPadding(0, d(2), 0, d(4));
                    rowBox.addView(capLabel, new LinearLayout.LayoutParams(-1, -2));
                    rowBox.addView(meterBar(usedPct, usedPct >= 90 ? RED : LIME), new LinearLayout.LayoutParams(-1, d(6)));
                }
                disksContainer.addView(rowBox, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        // Network
        networkContainer.removeAllViews();
        if (snap.network.isEmpty()) {
            networkContainer.addView(label("—", 13, MUTED, false));
        } else {
            for (int i = 0; i < snap.network.size(); i++) {
                TasksApi.NetworkInfo net = snap.network.get(i);
                LinearLayout rowBox = column();
                if (i > 0) rowBox.setPadding(0, d(8), 0, 0);
                rowBox.addView(label(net.name.isEmpty() ? getString(R.string.tasks_perf_network) : bidi.unicodeWrap(net.name),
                    14, INK, true), new LinearLayout.LayoutParams(-1, -2));
                String rates = getString(R.string.tasks_network_rates,
                    bidi.unicodeWrap(TasksApi.formatRate(this, net.sendBps)),
                    bidi.unicodeWrap(TasksApi.formatRate(this, net.receiveBps)));
                rowBox.addView(label(rates, 12.5f, SKY, false), new LinearLayout.LayoutParams(-1, -2));
                networkContainer.addView(rowBox, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        // GPU
        gpuContainer.removeAllViews();
        if (snap.gpu.isEmpty()) {
            gpuCard.setVisibility(View.GONE);
        } else {
            gpuCard.setVisibility(View.VISIBLE);
            for (int i = 0; i < snap.gpu.size(); i++) {
                TasksApi.GpuInfo g = snap.gpu.get(i);
                LinearLayout rowBox = column();
                if (i > 0) rowBox.setPadding(0, d(8), 0, 0);
                LinearLayout top = row();
                weighted(top, label(g.name.isEmpty() ? "GPU" : g.name, 14, INK, true), -2, 6);
                top.addView(label(TasksApi.formatPercent(g.percent), 13.5f, LAVENDER, true));
                rowBox.addView(top, new LinearLayout.LayoutParams(-1, -2));
                if (g.percent != null) {
                    space(rowBox, 4);
                    rowBox.addView(meterBar((int) Math.round(g.percent), LAVENDER), new LinearLayout.LayoutParams(-1, d(6)));
                }
                gpuContainer.addView(rowBox, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        // Battery & Uptime
        systemContainer.removeAllViews();
        boolean anySystem = false;
        if (snap.battery != null && snap.battery.percent != null) {
            anySystem = true;
            String chargeText = Boolean.TRUE.equals(snap.battery.charging)
                ? getString(R.string.tasks_battery_charging)
                : getString(R.string.tasks_battery_on_battery);
            LinearLayout batRow = row();
            weighted(batRow, label(getString(R.string.tasks_perf_battery), 14, MUTED, false), -2, 8);
            batRow.addView(label(getString(R.string.tasks_battery_value, snap.battery.percent, chargeText),
                14, INK, true));
            systemContainer.addView(batRow, new LinearLayout.LayoutParams(-1, -2));
        }
        if (snap.uptimeSeconds != null) {
            if (anySystem) space(systemContainer, 8);
            anySystem = true;
            LinearLayout upRow = row();
            weighted(upRow, label(getString(R.string.tasks_perf_uptime), 14, MUTED, false), -2, 8);
            upRow.addView(label(TasksApi.formatUptime(this, snap.uptimeSeconds), 14, INK, true));
            systemContainer.addView(upRow, new LinearLayout.LayoutParams(-1, -2));
        }
        systemCard.setVisibility(anySystem ? View.VISIBLE : View.GONE);
    }

    private View meterBar(int percent, int fillColor) {
        int clamped = Math.max(0, Math.min(100, percent));
        FrameLayout track = new FrameLayout(this);
        track.setBackground(shape(this, RAISED, 3, LINE));
        View fill = new View(this);
        fill.setBackground(shape(this, fillColor, 3, 0));
        LinearLayout inner = row();
        if (clamped > 0) inner.addView(fill, new LinearLayout.LayoutParams(0, -1, clamped));
        if (clamped < 100) inner.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 100 - clamped));
        track.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        return track;
    }

    // ==================== Tab 2: Startup Logic ====================

    private void applyStartupFilter() {
        String q = startupQuery.trim().toLowerCase(Locale.ROOT);
        List<TasksApi.StartupItem> filtered = new ArrayList<>();
        for (TasksApi.StartupItem item : allStartup) {
            if (q.isEmpty() || item.name.toLowerCase(Locale.ROOT).contains(q)
                    || item.command.toLowerCase(Locale.ROOT).contains(q)
                    || item.location.toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(item);
            }
        }
        startupAdapter.submit(filtered);
        if (filtered.isEmpty()) {
            startupEmptyView.setText(allStartup.isEmpty()
                ? R.string.tasks_no_startup_items : R.string.tasks_no_matching_startup);
            startupEmptyView.setVisibility(View.VISIBLE);
        } else {
            startupEmptyView.setVisibility(View.GONE);
        }
    }

    private void toggleStartupItem(TasksApi.StartupItem item, boolean enabled) {
        if (!canUpdate()) return;
        loadGeneration++;
        startupAdapter.setPending(item.id, true);
        workers.execute(() -> {
            try {
                api.setStartupEnabled(item.id, enabled);
                ui.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    startupAdapter.setPending(item.id, false);
                    List<TasksApi.StartupItem> updated = new ArrayList<>(allStartup.size());
                    for (TasksApi.StartupItem entry : allStartup) {
                        if (entry.id.equals(item.id)) {
                            updated.add(new TasksApi.StartupItem(entry.id, entry.name, entry.command, entry.location, enabled));
                        } else {
                            updated.add(entry);
                        }
                    }
                    allStartup = updated;
                    applyStartupFilter();
                    refreshAfterAction();
                    toast(getString(enabled ? R.string.tasks_startup_enabled : R.string.tasks_startup_disabled, item.name));
                });
            } catch (Exception error) {
                ui.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    startupAdapter.setPending(item.id, false);
                    applyStartupFilter();
                    toast(Remote.explain(this, error));
                });
            }
        });
    }

    // ==================== Tab 3: Services Logic ====================

    private void applyServicesFilter() {
        String q = serviceQuery.trim().toLowerCase(Locale.ROOT);
        List<TasksApi.ServiceItem> filtered = new ArrayList<>();
        for (TasksApi.ServiceItem item : allServices) {
            if (q.isEmpty() || item.displayName.toLowerCase(Locale.ROOT).contains(q)
                    || item.name.toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(item);
            }
        }
        serviceAdapter.submit(filtered);
        if (filtered.isEmpty()) {
            serviceEmptyView.setText(allServices.isEmpty()
                ? R.string.tasks_no_services : R.string.tasks_no_matching_services);
            serviceEmptyView.setVisibility(View.VISIBLE);
        } else {
            serviceEmptyView.setVisibility(View.GONE);
        }
    }

    private void showServiceSheet(TasksApi.ServiceItem item) {
        Dialog sheet = createBottomSheet();
        LinearLayout box = column();
        pad(box, 18, 16);
        box.setBackground(shape(this, SURFACE, 22, LINE));

        View handle = new View(this);
        handle.setBackground(shape(this, LINE, 3, 0));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(d(42), d(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = d(14);
        box.addView(handle, handleParams);

        LinearLayout header = row();
        weighted(header, label(item.displayName, 17, INK, true), -2, 8);
        TaskGuardBadge badge = new TaskGuardBadge(this);
        badge.bind(item.guard);
        header.addView(badge, d(20), d(20));
        box.addView(header, new LinearLayout.LayoutParams(-1, -2));
        String meta = getString(R.string.tasks_service_sheet_meta,
            bidi().unicodeWrap(item.name),
            TaskManagerLists.statusLabel(this, item.status),
            TaskManagerLists.startTypeLabel(this, item.startType));
        TextView metaView = label(meta, 13, MUTED, false);
        metaView.setPadding(0, d(4), 0, d(14));
        box.addView(metaView, new LinearLayout.LayoutParams(-1, -2));

        boolean stopped = TasksApi.SERVICE_STOPPED.equals(item.status);
        boolean paused = TasksApi.SERVICE_PAUSED.equals(item.status);
        boolean running = TasksApi.SERVICE_RUNNING.equals(item.status);
        if (stopped || paused) {
            addServiceAction(box, sheet, item, TasksApi.SERVICE_START, R.string.tasks_service_start, INK);
        }
        if (item.guard == TasksApi.Guard.CRITICAL) {
            if (!stopped) addGuardNotice(box, R.string.tasks_service_cannot_stop);
        } else if (running || paused) {
            addServiceAction(box, sheet, item, TasksApi.SERVICE_STOP, R.string.tasks_service_stop, RED);
        }
        addServiceAction(box, sheet, item, TasksApi.SERVICE_RESTART, R.string.tasks_service_restart, INK);
        box.addView(sheetAction(getString(R.string.cancel), MUTED, sheet::dismiss), sheetActionParams());

        sheet.setContentView(box);
        showBottomSheet(sheet);
    }

    private void addServiceAction(LinearLayout box, Dialog sheet, TasksApi.ServiceItem item,
            String action, int label, int color) {
        box.addView(sheetAction(getString(label), color, () -> {
            sheet.dismiss();
            confirmServiceAction(item, action, label);
        }), sheetActionParams());
    }

    private void confirmServiceAction(TasksApi.ServiceItem item, String action, int actionLabelRes) {
        String label = getString(actionLabelRes);
        String displayName = bidi().unicodeWrap(item.displayName);
        String message = getString(R.string.tasks_service_confirm, label, displayName, bidi().unicodeWrap(item.name));
        TasksApi.Guard guard = TasksApi.SERVICE_STOP.equals(action) ? item.guard : TasksApi.Guard.NONE;
        confirmGuardedAction(label, message, guard, acceptRisk -> runTaskAction(
            () -> api.controlService(item.name, action, acceptRisk),
            result -> toast(getString(R.string.tasks_service_action_done, displayName))));
    }

    private void addGuardNotice(LinearLayout box, int message) {
        TextView notice = label(getString(message), 13.5f, INK, false);
        notice.setPadding(d(12), d(10), d(12), d(10));
        notice.setBackground(shape(this, (GOLD & 0x00FFFFFF) | 0x20000000, 12, GOLD));
        box.addView(notice, sheetActionParams());
    }

    private void confirmGuardedAction(String label, String message, TasksApi.Guard guard,
            Consumer<Boolean> onConfirm) {
        if (guard == TasksApi.Guard.CONNECTION) {
            confirmDialog(getString(R.string.tasks_guard_connection), message + "\n\n"
                + getString(R.string.tasks_connection_warning), getString(R.string.tasks_accept_risk),
                () -> onConfirm.accept(true));
        } else {
            confirmDialog(label, message, label, () -> onConfirm.accept(false));
        }
    }

    // ==================== Shared UI Helpers ====================

    private int d(float amount) { return dp(this, amount); }

    private LinearLayout column() { return container(LinearLayout.VERTICAL); }
    private LinearLayout row() { return container(LinearLayout.HORIZONTAL); }
    private LinearLayout container(int orientation) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(orientation);
        layout.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        if (orientation == LinearLayout.HORIZONTAL) layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private void pad(View view, int x, int y) { view.setPadding(d(x), d(y), d(x), d(y)); }
    private void space(LinearLayout group, int height) { group.addView(new View(this), -1, d(height)); }

    private void weighted(LinearLayout group, View view, int height, int endMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, height < 0 ? height : d(height), 1f);
        params.setMarginEnd(d(endMargin));
        group.addView(view, params);
    }

    private BidiFormatter bidi() {
        return BidiFormatter.getInstance(getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
    }

    private int accentInk() {
        return light && !Design.themed ? Color.rgb(42, 112, 22) : LIME;
    }

    private TextView label(String value, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        tv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        tv.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(d(3), 1f);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return tv;
    }

    private TextView emptyText(String value) {
        TextView tv = label(value, 14, MUTED, false);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(d(20), d(24), d(20), d(24));
        return tv;
    }

    private View iconButton(String iconName, String description, Runnable onClick) {
        FrameLayout frame = new FrameLayout(this);
        button(frame, RAISED, 13, LINE);
        frame.addView(new Icon(this, iconName, INK), new FrameLayout.LayoutParams(d(20), d(20), Gravity.CENTER));
        frame.setContentDescription(description);
        frame.setFocusable(true);
        frame.setOnClickListener(v -> onClick.run());
        return frame;
    }

    private EditText textField(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setTextSize(14.5f);
        input.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        pad(input, 12, 8);
        input.setBackground(shape(this, RAISED, 12, LINE));
        return input;
    }

    private EditText searchField(String hint, TextConsumer onChange) {
        EditText input = textField(hint);
        input.addTextChangedListener(new SimpleWatcher(onChange));
        return input;
    }

    private LinearLayout card() {
        LinearLayout box = column();
        pad(box, 14, 13);
        box.setBackground(shape(this, SURFACE, 16, LINE));
        return box;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = d(10);
        return lp;
    }

    private View sheetAction(String title, int textColor, Runnable onClick) {
        TextView btn = label(title, 15, textColor, true);
        btn.setGravity(Gravity.CENTER);
        pad(btn, 14, 13);
        button(btn, RAISED, 13, LINE);
        btn.setFocusable(true);
        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    private LinearLayout.LayoutParams sheetActionParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = d(8);
        return lp;
    }

    private Dialog createBottomSheet() {
        Dialog sheet = new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return sheet;
    }

    private void showBottomSheet(Dialog sheet) {
        sheet.show();
        Window window = sheet.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            window.getDecorView().setPadding(d(10), 0, d(10), d(10));
            window.getDecorView().setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        }
    }

    private AlertDialog.Builder dialogBuilder() {
        return new AlertDialog.Builder(this, light ? R.style.PrivateDialogLight : R.style.PrivateDialogDark);
    }

    private void confirmDialog(String title, String message, String confirmLabel, Runnable onConfirm) {
        AlertDialog dialog = dialogBuilder()
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(confirmLabel, (d, w) -> onConfirm.run())
            .create();
        styleDialog(dialog);
    }

    private void styleDialog(AlertDialog dialog) {
        dialog.show();
        int titleId = getResources().getIdentifier("alertTitle", "id", "android");
        TextView title = titleId == 0 ? null : dialog.findViewById(titleId);
        if (title != null) title.setTextColor(INK);
        TextView body = dialog.findViewById(android.R.id.message);
        if (body != null) body.setTextColor(INK);
        int buttonColor = Design.themed ? (light ? INK : LIME) : light ? Color.rgb(58, 110, 22) : LIME;
        for (int which : new int[]{ AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL }) {
            Button button = dialog.getButton(which);
            if (button != null) button.setTextColor(buttonColor);
        }
        Window window = dialog.getWindow();
        if (window != null) {
            window.getDecorView().setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
            window.setBackgroundDrawable(shape(this, SURFACE, 20, LINE));
        }
    }

    private void showError(String message) {
        errorBanner.setText(message);
        errorBanner.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorBanner.setVisibility(View.GONE);
    }

    private void toast(String message) {
        if (!isFinishing() && !isDestroyed()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private interface TextConsumer {
        void onText(String value);
    }

    private static final class SimpleWatcher implements TextWatcher {
        private final TextConsumer consumer;

        SimpleWatcher(TextConsumer consumer) { this.consumer = consumer; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            consumer.onText(s == null ? "" : s.toString());
        }
        @Override public void afterTextChanged(Editable s) {}
    }
}
