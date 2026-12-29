using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Management;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

internal sealed class UacMonitor : IDisposable
{
    private const int JournalSize = 128;
    // The phone offers Yes / No only with a picture of the prompt, so keep trying while the prompt is open.
    private static readonly TimeSpan FirstRetry = TimeSpan.FromMilliseconds(300);
    private static readonly TimeSpan SlowestRetry = TimeSpan.FromSeconds(5);
    // A prompt raised by a background program waits minimized in the taskbar. Try to open it for about a minute.
    private const int MaxOpenAttempts = 12;
    private static readonly DateTime UnixEpoch = new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc);
    private static readonly SecurityIdentifier SystemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);

    private readonly Func<uint, bool> isOwnerConsole;
    private readonly Func<uint, bool> isUnlocked;
    private readonly Action<string> logWarning;
    private readonly Func<uint, uint, long, bool, Task<UacPrompt.Snapshot>> capture;
    private readonly object gate = new object();
    private readonly string generation = Guid.NewGuid().ToString("N");
    private readonly Queue<PromptEvent> events = new Queue<PromptEvent>();
    private readonly Dictionary<uint, LivePrompt> active = new Dictionary<uint, LivePrompt>();
    private readonly ManagementEventWatcher started;
    private readonly ManagementEventWatcher stopped;
    private int sequence;
    private bool disposed;

    internal UacMonitor(Func<uint, bool> isOwnerConsole, Func<uint, bool> isUnlocked, Action<string> logWarning,
        Func<uint, uint, long, bool, Task<UacPrompt.Snapshot>> capture)
    {
        this.isOwnerConsole = isOwnerConsole;
        this.isUnlocked = isUnlocked;
        this.logWarning = logWarning;
        this.capture = capture;
        started = new ManagementEventWatcher("SELECT * FROM Win32_ProcessStartTrace WHERE ProcessName = 'consent.exe'");
        stopped = new ManagementEventWatcher("SELECT * FROM Win32_ProcessStopTrace WHERE ProcessName = 'consent.exe'");
        started.EventArrived += OnStarted;
        stopped.EventArrived += OnStopped;
        try
        {
            stopped.Start();
            started.Start();
        }
        catch (ManagementException) { logWarning("The UAC process trace is unavailable."); }
        catch (COMException) { logWarning("The UAC process trace is unavailable."); }
        catch (UnauthorizedAccessException) { logWarning("The UAC process trace is unavailable."); }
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

    private void OnStarted(object sender, EventArrivedEventArgs args)
    {
        if (args == null || args.NewEvent == null) return;
        using (var item = args.NewEvent)
        {
            try
            {
                var sid = item["Sid"] as byte[];
                if (sid == null || !SystemSid.Equals(new SecurityIdentifier(sid, 0))) return;
                uint session;
                uint pid;
                if (!TryReadUInt32(item["SessionID"], out session) || !TryReadUInt32(item["ProcessID"], out pid))
                {
                    logWarning("Ignored a UAC process trace with missing session or process id.");
                    return;
                }
                if (!isOwnerConsole(session)) return;
                lock (gate) Begin(pid, session, TraceTime(item));
            }
            catch (ArgumentException) { logWarning("Ignored an invalid UAC process trace."); }
            catch (ManagementException) { logWarning("Could not read a UAC process trace."); }
        }
    }

    private static long TraceTime(ManagementBaseObject item)
    {
        if (item == null) return Milliseconds(DateTime.UtcNow);
        var created = item["TIME_CREATED"];
        if (created is ulong && (ulong)created <= Int64.MaxValue)
        {
            try { return Milliseconds(DateTime.FromFileTimeUtc((long)(ulong)created)); }
            catch (ArgumentOutOfRangeException) { }
        }
        return Milliseconds(DateTime.UtcNow);
    }

    private static long Milliseconds(DateTime time) { return (long)(time - UnixEpoch).TotalMilliseconds; }

    private void Begin(uint pid, uint session, long at)
    {
        if (disposed || active.ContainsKey(pid)) return;
        long created = UacPrompt.ProcessCreation(pid, session);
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

    private void OnStopped(object sender, EventArrivedEventArgs args)
    {
        if (args == null || args.NewEvent == null) return;
        using (var item = args.NewEvent)
        {
            try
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
                    if (!disposed && active.TryGetValue(pid, out live) && live != null && live.Event != null &&
                        live.Event.session == session &&
                        TraceTime(item) >= Milliseconds(DateTime.FromFileTimeUtc(live.Created)))
                        Complete(pid, live.Event, TraceTime(item));
                }
            }
            catch (ManagementException) { logWarning("Could not read a UAC process trace."); }
        }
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
            foreach (var item in active.ToArray())
            {
                if (item.Value != null && item.Value.Event != null && !IsOpen(item.Key, item.Value))
                    Complete(item.Key, item.Value.Event, Milliseconds(DateTime.UtcNow));
            }
            // Recover an already-open prompt or a missed trace. The token and system path
            // prevent a user's unrelated executable named consent.exe from raising alerts.
            foreach (var process in Process.GetProcessesByName("consent"))
            {
                if (process == null) continue;
                using (process)
                {
                    try
                    {
                        uint pid = (uint)process.Id, session = (uint)process.SessionId;
                        if (active.ContainsKey(pid) || process.HasExited || !isOwnerConsole(session)) continue;
                        Begin(pid, session, Milliseconds(process.StartTime.ToUniversalTime()));
                    }
                    catch (InvalidOperationException) { }
                    catch (System.ComponentModel.Win32Exception) { }
                }
            }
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
            isOwnerConsole(live.Event.session) && UacPrompt.ProcessCreation(pid, live.Event.session) == live.Created;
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
        lock (gate)
        {
            disposed = true;
            active.Clear();
        }
        if (started != null) started.Dispose();
        if (stopped != null) stopped.Dispose();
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
