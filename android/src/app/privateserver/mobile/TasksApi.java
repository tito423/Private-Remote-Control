package app.privateserver.mobile;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Signed API client and immutable data models for the Windows Task Manager
 * and one-tap laptop theme endpoints under {@code /api/desktop/}.
 * All network methods block and must run on a background executor.
 */
final class TasksApi {
    static final int MAX_COMMAND_LENGTH = 1024;
    static final int MAX_ARGUMENTS_LENGTH = 2048;
    private static final int MAX_BODY_BYTES = 4096;
    private static final long SAFETY_RETURN_MS = 120_000L;
    static final int THEME_TIMEOUT_MS = 8000;

    static final String MODE_DARK = "dark";
    static final String MODE_LIGHT = "light";
    static final String MODE_TOGGLE = "toggle";

    static final String KIND_APP = "app";
    static final String KIND_BACKGROUND = "background";
    static final String KIND_WINDOWS = "windows";

    static final String[] PRIORITIES = { "idle", "below", "normal", "above", "high" };

    static final String SERVICE_START = "start";
    static final String SERVICE_STOP = "stop";
    static final String SERVICE_RESTART = "restart";

    static final String SERVICE_RUNNING = "running";
    static final String SERVICE_PAUSED = "paused";
    static final String SERVICE_STOPPED = "stopped";
    static final String ROLLBACK_KEEP = "keep";
    static final String ROLLBACK_NOW = "now";

    enum Guard {
        NONE, CONNECTION, CRITICAL;

        static Guard from(JSONObject item) {
            // A missing or unknown guard cannot authorize a destructive action.
            return switch (optString(item, "guard")) {
                case "none" -> NONE;
                case "connection" -> CONNECTION;
                default -> CRITICAL;
            };
        }
    }

    private final Remote remote;

    TasksApi(String address) {
        this.remote = new Remote(address);
    }

    TasksApi(Remote remote) {
        this.remote = remote;
    }

    // ==================== Theme ====================

    static final class ThemeState {
        final String apps;
        final String system;

        ThemeState(String apps, String system) {
            this.apps = apps == null ? "" : apps;
            this.system = system == null ? "" : system;
        }

        boolean isDark() { return MODE_DARK.equals(apps); }
        boolean isLight() { return MODE_LIGHT.equals(apps); }
        boolean isKnown() { return isDark() || isLight(); }
    }

    ThemeState getTheme() throws Exception {
        JSONObject body = new JSONObject(remote.desktop("GET", "theme", null, AppSettings.timeout(THEME_TIMEOUT_MS)));
        return parseTheme(body);
    }

    ThemeState setTheme(String mode) throws Exception {
        JSONObject body = new JSONObject(remote.desktop("POST", "theme",
            Remote.object("mode", mode), AppSettings.timeout(THEME_TIMEOUT_MS)));
        ThemeState state = parseTheme(body);
        if (!body.optBoolean("ok") || !state.isKnown()) throw new AppError(R.string.operation_failed);
        return state;
    }

    ThemeState toggleTheme() throws Exception {
        return setTheme(MODE_TOGGLE);
    }

    private static ThemeState parseTheme(JSONObject json) {
        return new ThemeState(optString(json, "apps"), optString(json, "system"));
    }

    // ==================== Processes ====================

    static final class ProcessItem {
        final int pid;
        final int parentPid;
        final String name;
        final String title;
        final String path;
        final String kind;
        final Double cpuPercent;
        final Long memoryBytes;
        final int sessionId;
        final String user;
        final boolean elevated;
        final boolean responding;
        final Guard guard;
        final boolean selfProcess;

        ProcessItem(int pid, int parentPid, String name, String title, String path, String kind,
                Double cpuPercent, Long memoryBytes, int sessionId, String user,
                boolean elevated, boolean responding, Guard guard, boolean selfProcess) {
            this.pid = pid;
            this.parentPid = parentPid;
            this.name = name;
            this.title = title;
            this.path = path;
            this.kind = kind;
            this.cpuPercent = cpuPercent;
            this.memoryBytes = memoryBytes;
            this.sessionId = sessionId;
            this.user = user;
            this.elevated = elevated;
            this.responding = responding;
            this.guard = guard;
            this.selfProcess = selfProcess;
        }

    }

    static final class ProcessSnapshot {
        final long time;
        final int cpuCount;
        final Double totalCpuPercent;
        final Long memoryUsedBytes;
        final Long memoryTotalBytes;
        final List<ProcessItem> processes;

        ProcessSnapshot(long time, int cpuCount, Double totalCpuPercent,
                Long memoryUsedBytes, Long memoryTotalBytes, List<ProcessItem> processes) {
            this.time = time;
            this.cpuCount = cpuCount;
            this.totalCpuPercent = totalCpuPercent;
            this.memoryUsedBytes = memoryUsedBytes;
            this.memoryTotalBytes = memoryTotalBytes;
            this.processes = Collections.unmodifiableList(processes);
        }
    }

    ProcessSnapshot getProcesses() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/processes", null, null));
        JSONObject totals = json.optJSONObject("totals");
        JSONArray list = json.optJSONArray("processes");
        List<ProcessItem> items = new ArrayList<>(list == null ? 0 : list.length());
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject p = list.optJSONObject(i);
                if (p == null || p.isNull("pid")) continue;
                String kind = optString(p, "kind");
                if (!KIND_APP.equals(kind) && !KIND_WINDOWS.equals(kind)) kind = KIND_BACKGROUND;
                items.add(new ProcessItem(
                    p.optInt("pid", 0),
                    p.optInt("parentPid", 0),
                    optString(p, "name"),
                    optString(p, "title"),
                    optString(p, "path"),
                    kind,
                    optNullableDouble(p, "cpuPercent"),
                    optNullableLong(p, "memoryBytes"),
                    p.optInt("sessionId", 0),
                    optString(p, "user"),
                    p.optBoolean("elevated", false),
                    p.optBoolean("responding", true),
                    Guard.from(p),
                    p.optBoolean("self", false)
                ));
            }
        }
        return new ProcessSnapshot(
            json.optLong("time", System.currentTimeMillis()),
            json.optInt("cpuCount", 0),
            optNullableDouble(totals, "cpuPercent"),
            optNullableLong(totals, "memoryUsedBytes"),
            optNullableLong(totals, "memoryTotalBytes"),
            items
        );
    }

    ActionResult killProcess(ProcessItem item, boolean tree, boolean acceptRisk) throws Exception {
        return writeAction("kill", Remote.object("pid", item.pid, "name", item.name,
            "tree", tree, "confirm", true), acceptRisk);
    }

    ActionResult setPriority(ProcessItem item, String priority, boolean acceptRisk) throws Exception {
        return writeAction("priority", Remote.object("pid", item.pid, "name", item.name,
            "priority", priority, "confirm", true), acceptRisk);
    }

    static final class InstalledApp {
        final String name;
        final String command;

        InstalledApp(String name, String command) {
            this.name = name;
            this.command = command;
        }
    }

    Integer startTask(String command, String arguments, boolean admin) throws Exception {
        String rawCommand = command == null ? "" : command;
        String rawArguments = arguments == null ? "" : arguments;
        String cleanCommand = rawCommand.trim();
        String cleanArgs = rawArguments.trim();
        if (cleanCommand.isEmpty() || cleanCommand.length() > MAX_COMMAND_LENGTH
                || rawCommand.indexOf('\n') >= 0 || rawCommand.indexOf('\r') >= 0) {
            throw new AppError.InvalidInput(R.string.tasks_invalid_command);
        }
        if (cleanArgs.length() > MAX_ARGUMENTS_LENGTH
                || rawArguments.indexOf('\n') >= 0 || rawArguments.indexOf('\r') >= 0) {
            throw new AppError.InvalidInput(R.string.tasks_invalid_arguments);
        }
        JSONObject body = Remote.object("command", cleanCommand, "arguments", cleanArgs, "admin", admin);
        if (body.toString().getBytes(StandardCharsets.UTF_8).length > MAX_BODY_BYTES) {
            throw new AppError.InvalidInput(R.string.tasks_run_payload_too_large);
        }
        JSONObject json = new JSONObject(remote.desktop("POST", "tasks/start", null, body));
        return optNullableInt(json, "pid");
    }

    List<InstalledApp> getApps() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/apps", null, null));
        JSONArray arr = json.optJSONArray("apps");
        List<InstalledApp> items = new ArrayList<>(arr == null ? 0 : arr.length());
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = optString(item, "name");
                String command = optString(item, "command");
                if (!name.isEmpty() && !command.isEmpty()) items.add(new InstalledApp(name, command));
            }
        }
        return items;
    }

    // ==================== Open windows ====================

    static final String WINDOW_FOCUS = "focus";
    static final String WINDOW_MINIMIZE = "minimize";
    static final String WINDOW_MAXIMIZE = "maximize";
    static final String WINDOW_RESTORE = "restore";
    static final String WINDOW_CLOSE = "close";
    static final String WINDOW_MINIMIZED = "minimized";
    static final String WINDOW_MAXIMIZED = "maximized";

    /** A window the owner can switch to, in the laptop's Alt+Tab order. */
    static final class OpenWindow {
        final String id, title, process, state;
        final boolean foreground;

        OpenWindow(String id, String title, String process, String state, boolean foreground) {
            this.id = id;
            this.title = title;
            this.process = process;
            this.state = state;
            this.foreground = foreground;
        }
    }

    List<OpenWindow> getWindows() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/window", null, null));
        JSONArray arr = json.optJSONArray("windows");
        List<OpenWindow> items = new ArrayList<>(arr == null ? 0 : arr.length());
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String id = optString(item, "id");
                if (id.isEmpty()) continue;
                items.add(new OpenWindow(id, optString(item, "title"), optString(item, "process"),
                    optString(item, "state"), item.optBoolean("foreground")));
            }
        }
        return items;
    }

    void changeWindow(String id, String action) throws Exception {
        remote.desktop("POST", "tasks/window", null, Remote.object("id", id, "action", action));
    }

    // ==================== Performance ====================

    static final class CpuInfo {
        final Double percent;
        final String name;
        final Integer cores;
        final Integer threads;
        final Integer speedMHz;

        CpuInfo(Double percent, String name, Integer cores, Integer threads, Integer speedMHz) {
            this.percent = percent;
            this.name = name;
            this.cores = cores;
            this.threads = threads;
            this.speedMHz = speedMHz;
        }
    }

    static final class MemoryInfo {
        final Long usedBytes;
        final Long totalBytes;
        final Long committedBytes;

        MemoryInfo(Long usedBytes, Long totalBytes, Long committedBytes) {
            this.usedBytes = usedBytes;
            this.totalBytes = totalBytes;
            this.committedBytes = committedBytes;
        }

        Double usedPercent() {
            if (usedBytes == null || totalBytes == null || totalBytes <= 0L) return null;
            return Math.min(100.0, Math.max(0.0, (usedBytes * 100.0) / totalBytes));
        }
    }

    static final class DiskInfo {
        final String name;
        final Double activePercent;
        final Long readBps;
        final Long writeBps;
        final Long freeBytes;
        final Long totalBytes;

        DiskInfo(String name, Double activePercent, Long readBps, Long writeBps, Long freeBytes, Long totalBytes) {
            this.name = name;
            this.activePercent = activePercent;
            this.readBps = readBps;
            this.writeBps = writeBps;
            this.freeBytes = freeBytes;
            this.totalBytes = totalBytes;
        }
    }

    static final class NetworkInfo {
        final String name;
        final Long sendBps;
        final Long receiveBps;

        NetworkInfo(String name, Long sendBps, Long receiveBps) {
            this.name = name;
            this.sendBps = sendBps;
            this.receiveBps = receiveBps;
        }
    }

    static final class GpuInfo {
        final String name;
        final Double percent;

        GpuInfo(String name, Double percent) {
            this.name = name;
            this.percent = percent;
        }
    }

    static final class BatteryInfo {
        final Integer percent;
        final Boolean charging;

        BatteryInfo(Integer percent, Boolean charging) {
            this.percent = percent;
            this.charging = charging;
        }
    }

    static final class PerformanceSnapshot {
        final CpuInfo cpu;
        final MemoryInfo memory;
        final List<DiskInfo> disks;
        final List<NetworkInfo> network;
        final List<GpuInfo> gpu;
        final BatteryInfo battery;
        final Long uptimeSeconds;

        PerformanceSnapshot(CpuInfo cpu, MemoryInfo memory, List<DiskInfo> disks,
                List<NetworkInfo> network, List<GpuInfo> gpu, BatteryInfo battery, Long uptimeSeconds) {
            this.cpu = cpu;
            this.memory = memory;
            this.disks = Collections.unmodifiableList(disks);
            this.network = Collections.unmodifiableList(network);
            this.gpu = Collections.unmodifiableList(gpu);
            this.battery = battery;
            this.uptimeSeconds = uptimeSeconds;
        }
    }

    PerformanceSnapshot getPerformance() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/performance", null, null));
        JSONObject cpuObj = json.optJSONObject("cpu");
        CpuInfo cpu = cpuObj == null ? null : new CpuInfo(
            optNullableDouble(cpuObj, "percent"),
            optString(cpuObj, "name"),
            optNullableInt(cpuObj, "cores"),
            optNullableInt(cpuObj, "threads"),
            optNullableInt(cpuObj, "speedMHz")
        );
        JSONObject memObj = json.optJSONObject("memory");
        MemoryInfo memory = memObj == null ? null : new MemoryInfo(
            optNullableLong(memObj, "usedBytes"),
            optNullableLong(memObj, "totalBytes"),
            optNullableLong(memObj, "committedBytes")
        );
        List<DiskInfo> disks = new ArrayList<>();
        JSONArray diskArr = json.optJSONArray("disks");
        if (diskArr != null) {
            for (int i = 0; i < diskArr.length(); i++) {
                JSONObject d = diskArr.optJSONObject(i);
                if (d == null) continue;
                disks.add(new DiskInfo(
                    optString(d, "name"),
                    optNullableDouble(d, "activePercent"),
                    optNullableLong(d, "readBps"),
                    optNullableLong(d, "writeBps"),
                    optNullableLong(d, "freeBytes"),
                    optNullableLong(d, "totalBytes")
                ));
            }
        }
        List<NetworkInfo> network = new ArrayList<>();
        JSONArray netArr = json.optJSONArray("network");
        if (netArr != null) {
            for (int i = 0; i < netArr.length(); i++) {
                JSONObject n = netArr.optJSONObject(i);
                if (n == null) continue;
                network.add(new NetworkInfo(
                    optString(n, "name"),
                    optNullableLong(n, "sendBps"),
                    optNullableLong(n, "receiveBps")
                ));
            }
        }
        List<GpuInfo> gpu = new ArrayList<>();
        JSONArray gpuArr = json.optJSONArray("gpu");
        if (gpuArr != null) {
            for (int i = 0; i < gpuArr.length(); i++) {
                JSONObject g = gpuArr.optJSONObject(i);
                if (g == null) continue;
                gpu.add(new GpuInfo(optString(g, "name"), optNullableDouble(g, "percent")));
            }
        }
        JSONObject batObj = json.isNull("battery") ? null : json.optJSONObject("battery");
        BatteryInfo battery = batObj == null ? null : new BatteryInfo(
            optNullableInt(batObj, "percent"),
            optNullableBoolean(batObj, "charging")
        );
        return new PerformanceSnapshot(cpu, memory, disks, network, gpu, battery,
            optNullableLong(json, "uptimeSeconds"));
    }

    // ==================== Startup ====================

    static final class StartupItem {
        final String id;
        final String name;
        final String command;
        final String location;
        final boolean enabled;

        StartupItem(String id, String name, String command, String location, boolean enabled) {
            this.id = id;
            this.name = name;
            this.command = command;
            this.location = location;
            this.enabled = enabled;
        }
    }

    List<StartupItem> getStartup() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/startup", null, null));
        JSONArray arr = json.optJSONArray("items");
        List<StartupItem> items = new ArrayList<>(arr == null ? 0 : arr.length());
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                items.add(new StartupItem(
                    optString(item, "id"),
                    optString(item, "name"),
                    optString(item, "command"),
                    optString(item, "location"),
                    item.optBoolean("enabled", true)
                ));
            }
        }
        return items;
    }

    void setStartupEnabled(String id, boolean enabled) throws Exception {
        remote.desktop("POST", "tasks/startup", null, Remote.object("id", id, "enabled", enabled));
    }

    // ==================== Services ====================

    static final class ServiceItem {
        final String name;
        final String displayName;
        final String status;
        final String startType;
        final Guard guard;

        ServiceItem(String name, String displayName, String status, String startType, Guard guard) {
            this.name = name;
            this.displayName = displayName;
            this.status = status;
            this.startType = startType;
            this.guard = guard;
        }
    }

    List<ServiceItem> getServices() throws Exception {
        JSONObject json = new JSONObject(remote.desktop("GET", "tasks/services", null, null));
        JSONArray arr = json.optJSONArray("services");
        List<ServiceItem> items = new ArrayList<>(arr == null ? 0 : arr.length());
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = optString(item, "name");
                if (name.isEmpty()) continue;
                String display = optString(item, "displayName");
                items.add(new ServiceItem(
                    name,
                    display.isEmpty() ? name : display,
                    optString(item, "status"),
                    optString(item, "startType"),
                    Guard.from(item)
                ));
            }
        }
        return items;
    }

    ActionResult controlService(String name, String action, boolean acceptRisk) throws Exception {
        return writeAction("services", Remote.object("name", name, "action", action, "confirm", true), acceptRisk);
    }

    static final class ActionResult {
        final Rollback rollback;
        final int endedCount;

        ActionResult(JSONObject reply, Remote.TimedResponse timed) {
            rollback = Rollback.parse(reply, timed);
            JSONArray ended = reply.optJSONArray("ended");
            endedCount = ended == null ? 0 : ended.length();
        }
    }

    private ActionResult writeAction(String endpoint, JSONObject body, boolean acceptRisk) throws Exception {
        if (acceptRisk) body.put("acceptRisk", true);
        Remote.TimedResponse timed = remote.desktopTimed("POST", "tasks/" + endpoint, body, 0);
        JSONObject reply = new JSONObject(timed.body);
        if (!reply.optBoolean("ok")) throw new AppError(R.string.operation_failed);
        return new ActionResult(reply, timed);
    }

    static final class Rollback {
        final String id;
        final long dueAt;
        final long elapsedDeadline;

        private Rollback(String id, long dueAt, long elapsedDeadline) {
            this.id = id;
            this.dueAt = dueAt;
            this.elapsedDeadline = elapsedDeadline;
        }

        static Rollback parse(JSONObject json, Remote.TimedResponse timed) {
            String id = optString(json, "rollbackId");
            long dueAt = json.optLong("rollbackAt");
            if (id.isEmpty() || dueAt <= 0) return null;
            // The deadline belongs to the laptop clock. Use the HTTP date to
            // estimate the remaining time and count it down on Android's elapsed clock.
            long remaining = Math.min(SAFETY_RETURN_MS, dueAt - timed.serverTime);
            return new Rollback(id, dueAt, timed.receivedElapsed + remaining);
        }
    }

    List<Rollback> getRollbacks() throws Exception {
        Remote.TimedResponse timed = remote.desktopTimed("GET", "tasks/rollback", null,
            AppSettings.timeout(THEME_TIMEOUT_MS));
        JSONObject json = new JSONObject(timed.body);
        JSONArray list = json.getJSONArray("rollbacks");
        List<Rollback> result = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            Rollback rollback = item == null ? null : Rollback.parse(item, timed);
            if (rollback != null) result.add(rollback);
        }
        return result;
    }

    void resolveRollback(String id, String action) throws Exception {
        JSONObject body = Remote.object("rollbackId", id, "action", action);
        JSONObject response = new JSONObject(remote.desktop("POST", "tasks/rollback", body, AppSettings.timeout(THEME_TIMEOUT_MS)));
        if (!response.optBoolean("ok")) throw new AppError(R.string.operation_failed);
    }

    static String formatMemory(Context context, Long bytes) {
        return bytes == null ? "—" : Design.fileSize(context, bytes);
    }

    // ==================== Formatting & JSON helpers ====================

    static String formatPercent(Double value) {
        if (value == null) return "—";
        double clamped = Math.max(0.0, Math.min(100.0, value));
        if (clamped >= 10.0 || Math.abs(clamped - Math.rint(clamped)) < 0.05) {
            return String.format(Locale.US, "%.0f%%", clamped);
        }
        return String.format(Locale.US, "%.1f%%", clamped);
    }

    static String formatRate(Context context, Long bytesPerSecond) {
        if (bytesPerSecond == null) return "—";
        return context.getString(R.string.tasks_rate_per_second, Design.fileSize(context, Math.max(0L, bytesPerSecond)));
    }

    static String formatUptime(Context context, Long seconds) {
        if (seconds == null || seconds < 0L) return "—";
        long days = seconds / 86_400L;
        long hours = (seconds % 86_400L) / 3_600L;
        long minutes = (seconds % 3_600L) / 60L;
        if (days > 0) return context.getString(R.string.tasks_uptime_days, days, hours, minutes);
        if (hours > 0) return context.getString(R.string.tasks_uptime_hours, hours, minutes);
        return context.getString(R.string.tasks_uptime_minutes, minutes);
    }

    private static String optString(JSONObject obj, String key) {
        if (obj == null || obj.isNull(key)) return "";
        return obj.optString(key, "").trim();
    }

    private static Double optNullableDouble(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null;
        double value = obj.optDouble(key, Double.NaN);
        return Double.isNaN(value) || Double.isInfinite(value) ? null : value;
    }

    private static Long optNullableLong(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null;
        try {
            Object raw = obj.get(key);
            if (raw instanceof Number number) return number.longValue();
            return Long.parseLong(raw.toString());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Integer optNullableInt(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null;
        try {
            Object raw = obj.get(key);
            if (raw instanceof Number number) return number.intValue();
            return Integer.parseInt(raw.toString());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Boolean optNullableBoolean(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null;
        return obj.optBoolean(key);
    }
}
