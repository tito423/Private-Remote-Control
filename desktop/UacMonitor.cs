using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Linq;
using System.Management;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

internal sealed class UacMonitor : IDisposable
{
    private const int JournalSize = 128;
    private const string StartTraceQuery = "SELECT * FROM Win32_ProcessStartTrace WHERE ProcessName = 'consent.exe'";
    private const string StopTraceQuery = "SELECT * FROM Win32_ProcessStopTrace WHERE ProcessName = 'consent.exe'";
    // The phone offers Yes / No only with a picture of the prompt, so keep trying while the prompt is open.
    private static readonly TimeSpan FirstRetry = TimeSpan.FromMilliseconds(300);
    private static readonly TimeSpan SlowestRetry = TimeSpan.FromSeconds(5);
    // Independent safety-net poll so prompts are caught even if WMI stops delivering or no pipe poll arrives immediately.
    internal static readonly TimeSpan SafetyPollInterval = TimeSpan.FromSeconds(1);
    // Cooldown between WMI re-subscription attempts so an unavailable WMI service never spins or floods the Event Log.
    internal static readonly TimeSpan WatcherRetryInterval = TimeSpan.FromSeconds(15);
    // A prompt raised by a background program waits minimized in the taskbar. Try to open it for about a minute.
    private const int MaxOpenAttempts = 12;
    private static readonly DateTime UnixEpoch = new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc);
    private static readonly SecurityIdentifier SystemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);

    internal interface ITraceWatcher : IDisposable
    {
        void Start();
    }

    internal struct ConsentProcessInfo
    {
        internal uint Pid;
        internal uint Session;
        internal DateTime StartTimeUtc;
    }

    private sealed class ManagementTraceWatcher : ITraceWatcher
    {
        private readonly ManagementEventWatcher watcher;
        private readonly Action<ManagementBaseObject> onEvent;
        private readonly Action<string> onStopped;

        internal ManagementTraceWatcher(string query, Action<ManagementBaseObject> onEvent, Action<string> onStopped)
        {
            this.onEvent = onEvent;
            this.onStopped = onStopped;
            watcher = new ManagementEventWatcher(query);
            watcher.EventArrived += HandleEventArrived;
            watcher.Stopped += HandleStopped;
        }

        public void Start()
        {
            watcher.Start();
        }

        private void HandleEventArrived(object sender, EventArrivedEventArgs args)
        {
            if (args == null || args.NewEvent == null) return;
            onEvent(args.NewEvent);
        }

        private void HandleStopped(object sender, StoppedEventArgs args)
        {
            string status = "unknown";
            if (args != null)
            {
                try { status = args.Status.ToString(); }
                catch (Exception) { }
            }
            onStopped(status);
        }

        public void Dispose()
        {
            watcher.EventArrived -= HandleEventArrived;
            watcher.Stopped -= HandleStopped;
            try { watcher.Stop(); }
            catch (ManagementException) { }
            catch (COMException) { }
            catch (InvalidOperationException) { } // also covers ObjectDisposedException
            try { watcher.Dispose(); }
            catch (ManagementException) { }
            catch (COMException) { }
            catch (InvalidOperationException) { }
        }
    }

    private readonly Func<uint, bool> isOwnerConsole;
    private readonly Func<uint, bool> isUnlocked;
    private readonly Action<string> logWarning;
    private readonly Action<string> logInfo;
    private readonly Func<uint, uint, long, bool, Task<UacPrompt.Snapshot>> capture;
    private readonly Func<uint, uint, long> processCreation;
    private readonly Func<string, Action<ManagementBaseObject>, Action<string>, ITraceWatcher> watcherFactory;
    private readonly Func<ConsentProcessInfo[]> listConsentProcesses;
    private readonly Func<TimeSpan> elapsed;
    private readonly object gate = new object();
    private readonly string generation = Guid.NewGuid().ToString("N");
    private readonly Queue<PromptEvent> events = new Queue<PromptEvent>();
    private readonly Dictionary<uint, LivePrompt> active = new Dictionary<uint, LivePrompt>();
    private readonly Timer safetyTimer;
    private ITraceWatcher started;
    private ITraceWatcher stopped;
    private bool watchersHealthy;
    private TimeSpan? lastWatcherAttempt;
    private int watcherEpoch;
    private bool watcherBusy;
    private int pollBusy;
    private int sequence;
    private bool disposed;

    internal UacMonitor(Func<uint, bool> isOwnerConsole, Func<uint, bool> isUnlocked, Action<string> logWarning,
        Func<uint, uint, long, bool, Task<UacPrompt.Snapshot>> capture, Action<string> logInfo = null)
        : this(isOwnerConsole, isUnlocked, logWarning, capture, logInfo, UacPrompt.ProcessCreation,
            CreateManagementWatcher, ListLiveConsentProcesses, SafetyPollInterval, CreateClock())
    {
    }

    internal UacMonitor(Func<uint, bool> isOwnerConsole, Func<uint, bool> isUnlocked, Action<string> logWarning,
        Func<uint, uint, long, bool, Task<UacPrompt.Snapshot>> capture, Action<string> logInfo,
        Func<uint, uint, long> processCreation,
        Func<string, Action<ManagementBaseObject>, Action<string>, ITraceWatcher> watcherFactory,
        Func<ConsentProcessInfo[]> listConsentProcesses, TimeSpan pollInterval, Func<TimeSpan> elapsed)
    {
        this.isOwnerConsole = isOwnerConsole;
        this.isUnlocked = isUnlocked;
        this.logWarning = logWarning ?? delegate { };
        this.logInfo = logInfo ?? delegate { };
        this.capture = capture;
        this.processCreation = processCreation ?? UacPrompt.ProcessCreation;
        this.watcherFactory = watcherFactory ?? CreateManagementWatcher;
        this.listConsentProcesses = listConsentProcesses ?? ListLiveConsentProcesses;
        this.elapsed = elapsed;

        if (pollInterval > TimeSpan.Zero)
            safetyTimer = new Timer(OnSafetyTick, null, TimeSpan.Zero, pollInterval);
    }

    private static Func<TimeSpan> CreateClock()
    {
        var clock = Stopwatch.StartNew();
        return () => clock.Elapsed;
    }

    private void DisposeWatcher(ITraceWatcher watcher)
    {
        try { if (watcher != null) watcher.Dispose(); }
        catch (Exception error) { logWarning("Could not dispose a UAC process trace (" + error.GetType().Name + ")."); }
    }

    private static ITraceWatcher CreateManagementWatcher(string query, Action<ManagementBaseObject> onEvent,
        Action<string> onStopped)
    {
        return new ManagementTraceWatcher(query, onEvent, onStopped);
    }

    private static ConsentProcessInfo[] ListLiveConsentProcesses()
    {
        Process[] processes;
        try { processes = Process.GetProcessesByName("consent"); }
        catch (InvalidOperationException) { return new ConsentProcessInfo[0]; }
        catch (Win32Exception) { return new ConsentProcessInfo[0]; }
        if (processes == null || processes.Length == 0) return new ConsentProcessInfo[0];

        var list = new List<ConsentProcessInfo>(processes.Length);
        foreach (var process in processes)
        {
            if (process == null) continue;
            using (process)
            {
                try
                {
                    if (process.HasExited || process.Id <= 0 || process.SessionId < 0) continue;
                    list.Add(new ConsentProcessInfo {
                        Pid = (uint)process.Id,
                        Session = (uint)process.SessionId,
                        StartTimeUtc = process.StartTime.ToUniversalTime(),
                    });
                }
                catch (InvalidOperationException) { }
                catch (Win32Exception) { }
                catch (NotSupportedException) { }
            }
        }
        return list.ToArray();
    }

    internal static bool TryReadUInt32(object raw, out uint value)
    {
        value = 0;
        if (raw == null) return false;
        if (raw is uint) { value = (uint)raw; return true; }
        if (raw is int && (int)raw >= 0) { value = (uint)(int)raw; return true; }
        if (raw is ulong && (ulong)raw <= UInt32.MaxValue) { value = (uint)(ulong)raw; return true; }
        if (raw is long && (long)raw >= 0 && (long)raw <= UInt32.MaxValue) { value = (uint)(long)raw; return true; }
        return false;
    }

    /// <summary>
    /// Rejects non-SYSTEM SIDs fast on the WMI trace path. When WMI omits Sid (null/empty),
    /// returns true so Begin -> UacPrompt.ProcessCreation validates the live process token and System32 path.
    /// </summary>
    internal static bool IsAcceptableTraceSid(byte[] sid)
    {
        if (sid == null || sid.Length == 0) return true;
        try { return SystemSid.Equals(new SecurityIdentifier(sid, 0)); }
        catch (ArgumentException) { return false; }
    }

    internal bool WatchersHealthy
    {
        get { lock (gate) return watchersHealthy; }
    }

    private void ScheduleWatcherRetry()
    {
        lock (gate)
        {
            if (disposed || watcherBusy || watchersHealthy ||
                (lastWatcherAttempt.HasValue && elapsed() - lastWatcherAttempt.Value < WatcherRetryInterval)) return;
            watcherBusy = true;
            lastWatcherAttempt = elapsed();
        }
        // WMI can block in Start or Stop. Keep the process poll independent of subscription work.
        Task.Run((Action)RefreshWatchers);
    }

    private void RefreshWatchers()
    {
        ITraceWatcher oldStarted, oldStopped, newStarted = null, newStopped = null;
        int epoch;
        lock (gate)
        {
            epoch = ++watcherEpoch;
            oldStarted = started;
            oldStopped = stopped;
            started = stopped = null;
        }
        try
        {
            DisposeWatcher(oldStarted);
            DisposeWatcher(oldStopped);
            lock (gate) { if (disposed) return; }

            newStopped = watcherFactory(StopTraceQuery, item => OnStopped(epoch, item),
                status => OnWatcherStopped(epoch, status));
            newStarted = watcherFactory(StartTraceQuery, item => OnStarted(epoch, item),
                status => OnWatcherStopped(epoch, status));
            newStopped.Start();
            newStarted.Start();
            lock (gate)
            {
                // WMI can signal Stopped before Start returns.
                if (disposed || epoch != watcherEpoch) return;
                started = newStarted;
                stopped = newStopped;
                newStarted = newStopped = null;
                watchersHealthy = true;
            }
            logInfo("UAC process trace watchers active.");
        }
        catch (Exception error)
        {
            logWarning("The UAC process trace is unavailable (" + error.GetType().Name + ").");
        }
        finally
        {
            DisposeWatcher(newStarted);
            DisposeWatcher(newStopped);
            lock (gate) watcherBusy = false;
        }
    }

    private void OnWatcherStopped(int epoch, string status)
    {
        lock (gate)
        {
            if (disposed || epoch != watcherEpoch) return;
            watcherEpoch++;
            watchersHealthy = false;
        }
        logWarning("UAC process trace stopped (" + status + "); will re-subscribe.");
    }

    private void OnSafetyTick(object unused)
    {
        PollAndMaintain();
    }

    internal void PollAndMaintain()
    {
        if (Interlocked.Exchange(ref pollBusy, 1) != 0) return;
        try
        {
            ScheduleWatcherRetry();
            lock (gate) { if (disposed) return; }
            ConsentProcessInfo[] candidates = listConsentProcesses();
            lock (gate)
            {
                if (disposed) return;
                SweepClosedPromptsLocked();
                foreach (var candidate in candidates)
                    Begin(candidate.Pid, candidate.Session, Milliseconds(candidate.StartTimeUtc), true);
            }
        }
        catch (Exception error)
        {
            logWarning("Could not poll for UAC prompts (" + error.GetType().Name + ").");
        }
        finally
        {
            Volatile.Write(ref pollBusy, 0);
        }
    }

    private void SweepClosedPromptsLocked()
    {
        long at = Milliseconds(DateTime.UtcNow);
        foreach (var item in active.ToArray())
        {
            if (!IsOpen(item.Key, item.Value))
                Complete(item.Key, item.Value.Event, at);
        }
    }

    private void OnStarted(int epoch, ManagementBaseObject item)
    {
        if (item == null) return;
        try
        {
            using (item)
            {
                var sid = item["Sid"] as byte[];
                if (!IsAcceptableTraceSid(sid)) return;
                uint session;
                uint pid;
                if (!TryReadUInt32(item["SessionID"], out session) || !TryReadUInt32(item["ProcessID"], out pid))
                {
                    logWarning("Ignored a UAC process trace with missing session or process id.");
                    return;
                }
                lock (gate)
                {
                    if (epoch == watcherEpoch) Begin(pid, session, TraceTime(item), false);
                }
            }
        }
        catch (Exception error) { logWarning("Could not read a UAC start trace (" + error.GetType().Name + ")."); }
    }

    private static long TraceTime(ManagementBaseObject item)
    {
        var created = item["TIME_CREATED"];
        if (created is ulong && (ulong)created <= Int64.MaxValue)
        {
            try { return Milliseconds(DateTime.FromFileTimeUtc((long)(ulong)created)); }
            catch (ArgumentOutOfRangeException) { }
        }
        return Milliseconds(DateTime.UtcNow);
    }

    private static long Milliseconds(DateTime time) { return (long)(time - UnixEpoch).TotalMilliseconds; }

    private void Begin(uint pid, uint session, long at, bool fromPoll)
    {
        if (disposed || active.ContainsKey(pid) || !isOwnerConsole(session)) return;
        long created = processCreation(pid, session);
        if (created == 0) return;
        var prompt = new PromptEvent {
            id = Guid.NewGuid().ToString("N"),
            phase = "start",
            session = session,
            seq = ++sequence,
            at = at,
        };
        var live = new LivePrompt { Event = prompt, Created = created };
        active.Add(pid, live);
        Append(prompt);
        if (fromPoll)
        {
            logWarning("UAC prompt detected by consent.exe poll safety net (id=" + prompt.id +
                ", pid=" + pid + ", session=" + session + ").");
        }
        else
        {
            logInfo("UAC prompt detected via WMI trace (id=" + prompt.id +
                ", pid=" + pid + ", session=" + session + ").");
        }
        Task.Run(() => Capture(pid, live));
    }

    private async Task Capture(uint pid, LivePrompt live)
    {
        int openAttempts = 0;
        var image = await CaptureUntilReady(() => {
                // Behind the lock screen there is nothing to read, and nothing may be opened.
                if (!isUnlocked(live.Event.session)) return Task.FromResult<UacPrompt.Snapshot>(null);
                return capture(pid, live.Event.session, live.Created, openAttempts++ < MaxOpenAttempts);
            },
            () => { lock (gate) return StillOpen(pid, live); }, logWarning, FirstRetry).ConfigureAwait(false);
        lock (gate)
        {
            if (StillOpen(pid, live)) live.Image = image;
        }
    }

    private bool StillOpen(uint pid, LivePrompt live)
    {
        LivePrompt current;
        return !disposed && active.TryGetValue(pid, out current) && current == live && IsOpen(pid, live);
    }

    internal static async Task<UacPrompt.Snapshot> CaptureUntilReady(Func<Task<UacPrompt.Snapshot>> capture,
        Func<bool> isOpen, Action<string> logWarning, TimeSpan pause)
    {
        for (int attempt = 1; isOpen(); attempt++)
        {
            string problem = "the prompt was not readable";
            try
            {
                var image = await capture().ConfigureAwait(false);
                if (image != null)
                {
                    if (attempt > 1) logWarning("UAC prompt snapshot ready on attempt " + attempt + ".");
                    return image;
                }
            }
            catch (Exception error) { problem = SessionService.FormatFailure("capture failed", error); }
            if (attempt == 1) logWarning("No UAC prompt snapshot yet, retrying: " + problem + ".");
            await Task.Delay(pause).ConfigureAwait(false);
            pause = TimeSpan.FromTicks(Math.Min(pause.Ticks * 2, SlowestRetry.Ticks));
        }
        return null;
    }

    private void OnStopped(int epoch, ManagementBaseObject item)
    {
        if (item == null) return;
        try
        {
            using (item)
            {
                uint pid;
                uint session;
                if (!TryReadUInt32(item["ProcessID"], out pid) || !TryReadUInt32(item["SessionID"], out session))
                {
                    logWarning("Ignored a UAC stop trace with missing session or process id.");
                    return;
                }
                lock (gate)
                {
                    LivePrompt live;
                    if (!disposed && epoch == watcherEpoch && active.TryGetValue(pid, out live) &&
                        live.Event.session == session && !IsOpen(pid, live))
                        Complete(pid, live.Event, TraceTime(item));
                }
            }
        }
        catch (Exception error) { logWarning("Could not read a UAC stop trace (" + error.GetType().Name + ")."); }
    }

    internal void ClearSession(uint sessionId)
    {
        lock (gate)
        {
            if (disposed) return;
            long now = Milliseconds(DateTime.UtcNow);
            foreach (var item in active.ToArray())
            {
                if (item.Value != null && item.Value.Event != null && item.Value.Event.session == sessionId)
                    Complete(item.Key, item.Value.Event, now);
            }
        }
    }

    private void Complete(uint pid, PromptEvent prompt, long at)
    {
        active.Remove(pid);
        Append(new PromptEvent { id = prompt.id, phase = "stop", session = prompt.session, seq = ++sequence, at = at });
        logInfo("UAC prompt closed (id=" + prompt.id + ", pid=" + pid + ", session=" + prompt.session + ").");
    }

    private void Append(PromptEvent item)
    {
        events.Enqueue(item);
        if (events.Count > JournalSize) events.Dequeue();
    }

    internal string Snapshot()
    {
        lock (gate)
        {
            if (!disposed) SweepClosedPromptsLocked();
            // Only the current visible prompt has a screenshot. Journal entries carry metadata only.
            // A locked laptop still announces its prompts, without their picture or buttons.
            bool locked = active.Values.Any(live => live != null && live.Event != null && !isUnlocked(live.Event.session));
            var visible = locked ? null : active.Values
                .Where(live => live != null && live.Event != null && live.Image != null)
                .OrderByDescending(live => live.Event.seq).FirstOrDefault();
            var image = visible == null ? null : new {
                id = visible.Event.id, jpeg = visible.Image.jpeg, program = visible.Image.program, publisher = visible.Image.publisher,
            };
            return new JavaScriptSerializer().Serialize(new { generation = generation, events = events.ToArray(), locked = locked, image = image });
        }
    }

    private bool IsOpen(uint pid, LivePrompt live)
    {
        return live != null && live.Event != null &&
            isOwnerConsole(live.Event.session) && processCreation(pid, live.Event.session) == live.Created;
    }

    internal byte BeginAnswer(string id, out uint pid, out uint session, out long created, out long window)
    {
        pid = session = 0;
        created = window = 0;
        if (id == null) return 2;
        lock (gate)
        {
            var match = active.FirstOrDefault(item => item.Value != null && item.Value.Event != null && item.Value.Event.id == id);
            if (match.Value == null || !IsOpen(match.Key, match.Value) || match.Value.AnswerStarted) return 2;
            if (match.Value.Image == null || !isUnlocked(match.Value.Event.session)) return 0;
            match.Value.AnswerStarted = true;
            pid = match.Key;
            session = match.Value.Event.session;
            created = match.Value.Created;
            window = match.Value.Image.window;
            return 1;
        }
    }

    public void Dispose()
    {
        ITraceWatcher oldStarted;
        ITraceWatcher oldStopped;
        lock (gate)
        {
            if (disposed) return;
            disposed = true;
            watchersHealthy = false;
            watcherEpoch++;
            active.Clear();
            oldStarted = started;
            oldStopped = stopped;
            started = null;
            stopped = null;
        }
        if (safetyTimer != null) safetyTimer.Dispose();
        DisposeWatcher(oldStarted);
        DisposeWatcher(oldStopped);
    }

    private sealed class PromptEvent
    {
        public string id { get; set; }
        public string phase { get; set; }
        public uint session { get; set; }
        public int seq { get; set; }
        public long at { get; set; }
    }

    private sealed class LivePrompt
    {
        internal PromptEvent Event;
        internal long Created;
        internal UacPrompt.Snapshot Image;
        internal bool AnswerStarted;
    }
}
