using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Text;
using Microsoft.Win32.SafeHandles;

internal static class TaskProcesses
{
    private const uint Inspect = 0x1000, Terminate = 1, SetInformation = 0x0200, Synchronize = 0x00100000;
    private const uint Waiting = 258; // An unsignaled process handle still refers to a live process.
    private static readonly DateTime Epoch = new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc);
    private static readonly HashSet<string> OwnNames = new HashSet<string>(TaskRules.Names) {
        "node.exe", "PrivateRemoteControlServer.exe", "Private Remote Control Server.exe",
        "PrivateRemoteControlDesktop.exe", "PrivateRemoteControlSessionHost.exe"
    };
    internal sealed class Entry
    {
        internal int Pid, Parent;
        internal string Name;
        internal long Started;
    }

    internal static long Now() { return (long)(DateTime.UtcNow - Epoch).TotalMilliseconds; }

    private static Dictionary<int, Entry> Inventory()
    {
        var rows = new Dictionary<int, Entry>();
        using (var snapshot = CreateToolhelp32Snapshot(2, 0))
        {
            if (snapshot.IsInvalid) throw new Win32Exception();
            var entry = new ProcessEntry { Size = (uint)Marshal.SizeOf(typeof(ProcessEntry)) };
            if (!Process32First(snapshot, ref entry)) throw new Win32Exception();
            do
            {
                int pid = (int)entry.Pid;
                using (var handle = OpenProcess(Inspect, false, pid))
                {
                    long start, ticks;
                    Times(handle, out start, out ticks);
                    rows[pid] = new Entry { Pid = pid, Parent = (int)entry.Parent, Name = entry.Name, Started = start };
                }
            } while (Process32Next(snapshot, ref entry));
            if (Marshal.GetLastWin32Error() != 18) throw new Win32Exception(); // ERROR_NO_MORE_FILES.
        }
        return rows;
    }

    private static bool Self(Entry entry, string path, string install, int serverPid)
    {
        return entry.Pid == serverPid || (OwnNames.Contains(entry.Name) && TaskRules.UnderDirectory(path, install));
    }

    internal static object List(TaskRules.ServiceGuards services, string install, int serverPid)
    {
        long time = Now(), idle, kernel, user;
        if (!GetSystemTimes(out idle, out kernel, out user)) throw new Win32Exception();
        var memory = Memory();
        var rows = new List<object>();
        string windows = Environment.GetFolderPath(Environment.SpecialFolder.Windows);
        foreach (Entry entry in Inventory().Values)
        {
            using (var handle = OpenProcess(Inspect, false, entry.Pid))
            {
                long started, ticks;
                Times(handle, out started, out ticks);
                if (entry.Started != 0 && started != entry.Started) continue;
                string path = PathOf(handle), account;
                bool elevated;
                Token(handle, out account, out elevated);
                uint session;
                if (!ProcessIdToSessionId(entry.Pid, out session)) session = 0;
                bool critical;
                if (handle.IsInvalid || !IsProcessCritical(handle, out critical)) critical = false;
                bool self = Self(entry, path, install, serverPid);
                rows.Add(new {
                    pid = entry.Pid, parentPid = entry.Parent, name = entry.Name, path,
                    kind = session == 0 || TaskRules.UnderDirectory(path, windows) ? "windows" : "background",
                    memoryBytes = WorkingSet(handle), sessionId = session, user = account, elevated, self,
                    guard = TaskRules.ProcessGuard(entry.Name, critical, self, entry.Pid, services),
                    ticks, started = started.ToString(CultureInfo.InvariantCulture), // Preserve exact process identity over JSON.
                });
            }
        }
        return new { time, cpuCount = CpuCount(), idleTicks = idle, totalTicks = kernel + user,
            memoryUsedBytes = memory.TotalPhysical - memory.AvailablePhysical, memoryTotalBytes = memory.TotalPhysical, processes = rows };
    }

    internal static uint CpuCount() { return GetActiveProcessorCount(0xffff); }

    private static List<Entry> KillOrder(Entry root, Dictionary<int, Entry> snapshot, bool tree)
    {
        var order = new List<Entry>();
        var seen = new HashSet<int>();
        var queue = new Queue<Entry>();
        var children = snapshot.Values.Where(row => row.Pid != row.Parent).ToLookup(row => row.Parent);
        queue.Enqueue(root);
        while (queue.Count > 0)
        {
            Entry row = queue.Dequeue();
            if (!seen.Add(row.Pid)) continue;
            order.Add(row);
            if (!tree) continue;
            foreach (Entry child in children[row.Pid])
            {
                // Windows leaves orphaned parent PIDs in the process table. An earlier process
                // with the same parent PID does not belong to this instance of the parent.
                if (row.Started != 0 && child.Started != 0 && child.Started < row.Started) continue;
                queue.Enqueue(child);
            }
        }
        order.Reverse();
        return order;
    }

    internal static object Change(string command, TaskRules.Input input, TaskServices scm, string install, int serverPid, string device)
    {
        int pid = input.Pid();
        string name = input.Line("name", 260);
        input.Confirm();
        bool killing = command == "task-kill";
        bool tree = killing && input.Flag("tree");
        string priority = killing ? null : input.Choice("priority", "idle", "below", "normal", "above", "high");
        var snapshot = Inventory();
        Entry root;
        if (!snapshot.TryGetValue(pid, out root)) throw new TaskOperationException("not-found");
        if (!TaskRules.Names.Equals(name, root.Name)) throw new TaskOperationException("name-mismatch");
        var targets = KillOrder(root, snapshot, tree);
        // Validate all targets and acquire identity-bound handles before any mutation.
        var opened = new List<SafeProcessHandle>();
        try
        {
            var guards = scm.Snapshot(install);
            if (killing) TaskRollback.RequireKnownSafety(guards);
            bool connection = false, deferred = false, serverAffected = false;
            foreach (Entry target in targets)
            {
                if (TaskRules.IsCriticalProcess(target.Name, false)) throw new TaskOperationException("protected");
                if (guards.SchedulerPids.Contains(target.Pid)) throw new TaskOperationException("safety-protected");
                var handle = OpenProcess(Inspect | Synchronize | (killing ? Terminate : SetInformation), false, target.Pid);
                opened.Add(handle);
                if (handle.IsInvalid) throw new Win32Exception();
                long started, ticks;
                string path = PathOf(handle);
                Times(handle, out started, out ticks);
                if (started == 0 || target.Started == 0 || started != target.Started || path.Length == 0 ||
                    !TaskRules.Names.Equals(Path.GetFileName(path), target.Name))
                    throw new TaskOperationException("name-mismatch");
                bool critical;
                if (!IsProcessCritical(handle, out critical)) throw new Win32Exception();
                bool self = Self(target, path, install, serverPid);
                string guard = TaskRules.ProcessGuard(target.Name, critical, self, target.Pid, guards);
                if (guard == TaskRules.Critical) throw new TaskOperationException("protected");
                if (guard == TaskRules.Connection) connection = true;
                if (killing && self)
                {
                    bool hostsServer = target.Pid == serverPid || IsAncestor(target.Pid, serverPid, snapshot);
                    serverAffected |= hostsServer;
                    deferred |= hostsServer || guards.ConnectionPids.Contains(target.Pid);
                }
            }
            if (connection) TaskRules.RequireRisk(TaskRules.Connection, input.Flag("acceptRisk", true));
            if (serverAffected)
            {
                TaskRules.Service server;
                if (!TaskRollback.IsSystem() || !guards.Services.TryGetValue("PrivateRemoteControlServer", out server) ||
                    server.Status != "running" || !IsAncestor(server.Pid, serverPid, snapshot))
                    throw new TaskOperationException("safety-protected"); // This Node has no SCM recovery target.
            }
            // A delayed handoff cannot promise the same shared-host role three seconds later.
            if (deferred && targets.Any(row => guards.Services.Values.Any(service =>
                service.Pid == row.Pid && !service.Own)))
                throw new TaskOperationException("safety-protected");

            // Fail closed if a new child appeared while validating a tree that is still changing.
            if (tree)
            {
                var current = Inventory();
                Entry again;
                if (!current.TryGetValue(pid, out again) || again.Started != root.Started ||
                    !new HashSet<string>(KillOrder(again, current, true).Select(Identity))
                        .SetEquals(targets.Select(Identity)))
                    throw new TaskOperationException("name-mismatch");
            }

            var rollback = connection ? TaskRollback.Arm(guards, device, command, name,
                deferred ? targets.Select(row => new TaskRollback.ProcessTarget {
                    pid = row.Pid, started = row.Started.ToString(CultureInfo.InvariantCulture), name = row.Name,
                }).ToArray() : null) : null;
            if (!killing)
            {
                if (!SetPriorityClass(opened[0], PriorityValue(priority))) throw new Win32Exception();
                return rollback == null ? (object)new { ok = true } :
                    new { ok = true, rollbackId = rollback.Id, rollbackAt = rollback.At };
            }
            var ended = new List<int>();
            for (int i = 0; i < targets.Count; i++)
            {
                if (!deferred)
                {
                    bool critical;
                    if (WaitForSingleObject(opened[i], 0) == Waiting &&
                        (!IsProcessCritical(opened[i], out critical) || critical))
                        throw new TaskOperationException("protected");
                    if (WaitForSingleObject(opened[i], 0) == Waiting && !TerminateProcess(opened[i], 1))
                        throw new Win32Exception();
                    if (WaitForSingleObject(opened[i], 2000) != 0) throw new TaskOperationException("unavailable");
                }
                ended.Add(targets[i].Pid);
            }
            return rollback == null ? (object)new { ok = true, ended } :
                new { ok = true, ended, rollbackId = rollback.Id, rollbackAt = rollback.At };
        }
        finally { foreach (var handle in opened) handle.Dispose(); }
    }

    internal static void EndForRollback(TaskRollback.ProcessTarget target, TaskRules.ServiceGuards guards)
    {
        using (var handle = OpenProcess(Inspect | Terminate, false, target.pid))
        {
            if (handle.IsInvalid) throw new Win32Exception();
            long started, ticks;
            Times(handle, out started, out ticks);
            // Read and terminate through the same handle even if the PID is reused.
            if (started != target.StartTime() || !TaskRules.Names.Equals(Path.GetFileName(PathOf(handle)), target.name))
                throw new TaskOperationException("name-mismatch");
            bool critical;
            if (!IsProcessCritical(handle, out critical)) throw new Win32Exception();
            if (TaskRules.IsCriticalProcess(target.name, critical) || guards.SchedulerPids.Contains(target.pid) ||
                guards.Services.Values.Any(service => service.Pid == target.pid && !service.Own))
                throw new TaskOperationException("safety-protected");
            if (!TerminateProcess(handle, 1)) throw new Win32Exception();
        }
    }

    private static string Identity(Entry entry) { return entry.Pid + ":" + entry.Started; }

    private static bool IsAncestor(int ancestor, int child, Dictionary<int, Entry> snapshot)
    {
        var seen = new HashSet<int>();
        Entry row, parent;
        while (ancestor > 0 && seen.Add(child) && snapshot.TryGetValue(child, out row) &&
            snapshot.TryGetValue(row.Parent, out parent) && parent.Started > 0 && parent.Started <= row.Started)
        {
            if (parent.Pid == ancestor) return true;
            child = parent.Pid;
        }
        return false;
    }

    private static uint PriorityValue(string value)
    {
        switch (value)
        {
            case "idle": return 0x40;
            case "below": return 0x4000;
            case "above": return 0x8000;
            case "high": return 0x80;
            default: return 0x20;
        }
    }

    private static string PathOf(SafeProcessHandle handle)
    {
        if (handle.IsInvalid) return "";
        var path = new StringBuilder(32768);
        int size = path.Capacity;
        return QueryFullProcessImageName(handle, 0, path, ref size) ? path.ToString() : "";
    }

    private static void Times(SafeProcessHandle handle, out long started, out long ticks)
    {
        long ended, kernel, user;
        if (!handle.IsInvalid && GetProcessTimes(handle, out started, out ended, out kernel, out user))
        {
            ticks = kernel + user;
            return;
        }
        started = ticks = 0;
    }

    private static ulong WorkingSet(SafeProcessHandle handle)
    {
        if (handle.IsInvalid) return 0;
        var counters = new MemoryCounters { Size = Marshal.SizeOf(typeof(MemoryCounters)) };
        return K32GetProcessMemoryInfo(handle, ref counters, counters.Size) ? counters.WorkingSet.ToUInt64() : 0;
    }

    private static void Token(SafeProcessHandle handle, out string account, out bool elevated)
    {
        account = "";
        elevated = false;
        SafeFileHandle token;
        if (handle.IsInvalid || !OpenProcessToken(handle, 8, out token)) return; // TOKEN_QUERY
        using (token)
        {
            int value, needed;
            elevated = GetTokenInformation(token, 20, out value, sizeof(int), out needed) && value != 0;
            try
            {
                using (var identity = new WindowsIdentity(token.DangerousGetHandle())) account = identity.Name;
            }
            catch (SystemException) { }
        }
    }

    internal static MemoryStatus Memory()
    {
        var memory = new MemoryStatus { Size = Marshal.SizeOf(typeof(MemoryStatus)) };
        if (!GlobalMemoryStatusEx(ref memory)) throw new Win32Exception();
        return memory;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct MemoryStatus
    {
        internal int Size, Load;
        internal ulong TotalPhysical, AvailablePhysical, TotalPageFile, AvailablePageFile,
            TotalVirtual, AvailableVirtual, AvailableExtendedVirtual;
    }
    [StructLayout(LayoutKind.Sequential)]
    private struct MemoryCounters
    {
        internal int Size, Faults;
        internal UIntPtr PeakWorkingSet, WorkingSet, QuotaPeakPaged, QuotaPaged, QuotaPeakNonPaged,
            QuotaNonPaged, Pagefile, PeakPagefile;
    }
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct ProcessEntry
    {
        internal uint Size, Usage, Pid;
        internal UIntPtr Heap;
        internal uint Module, ThreadCount, Parent;
        internal int BasePriority;
        internal uint Flags;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)] internal string Name;
    }
    [DllImport("kernel32.dll", SetLastError = true)] private static extern SafeFileHandle CreateToolhelp32Snapshot(uint flags, uint pid);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool Process32First(SafeFileHandle snapshot, ref ProcessEntry entry);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool Process32Next(SafeFileHandle snapshot, ref ProcessEntry entry);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern SafeProcessHandle OpenProcess(uint access, bool inherit, int pid);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool IsProcessCritical(SafeProcessHandle process, out bool critical);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool TerminateProcess(SafeProcessHandle process, int code);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool SetPriorityClass(SafeProcessHandle process, uint priority);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern uint WaitForSingleObject(SafeProcessHandle process, uint milliseconds);
    [DllImport("kernel32.dll")] private static extern bool ProcessIdToSessionId(int pid, out uint session);
    [DllImport("kernel32.dll")] private static extern uint GetActiveProcessorCount(ushort group);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool GetSystemTimes(out long idle, out long kernel, out long user);
    [DllImport("kernel32.dll")] private static extern bool GetProcessTimes(SafeProcessHandle process, out long creation,
        out long exit, out long kernel, out long user);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern bool QueryFullProcessImageName(
        SafeProcessHandle process, uint flags, StringBuilder exe, ref int size);
    [DllImport("kernel32.dll")] private static extern bool K32GetProcessMemoryInfo(SafeProcessHandle process,
        ref MemoryCounters counters, int size);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool GlobalMemoryStatusEx(ref MemoryStatus memory);
    [DllImport("advapi32.dll", SetLastError = true)] private static extern bool OpenProcessToken(SafeProcessHandle process,
        uint access, out SafeFileHandle token);
    [DllImport("advapi32.dll")] private static extern bool GetTokenInformation(SafeFileHandle token, int type,
        out int data, int size, out int required);
}
