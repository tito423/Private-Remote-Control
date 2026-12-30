using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using System.Threading;
using Microsoft.Win32;
using Microsoft.Win32.SafeHandles;

internal sealed class TaskServices : IDisposable
{
    private const uint ScmConnect = 1, ScmEnumerate = 4;
    private const uint QueryConfig = 1, QueryStatus = 4, StartAccess = 16, StopAccess = 32;
    private const uint Win32ServicesAndDrivers = 0x3f, AllStates = 3, AcceptStop = 1;
    private const int MoreData = 234, InsufficientBuffer = 122;
    private const int ServiceWaitMs = 40000; // Keep stop + start within the HTTP helper deadline.
    private const uint Stopped = 1, Starting = 2, Stopping = 3, Running = 4, Paused = 7;
    private readonly ServiceHandle manager;

    internal TaskServices()
    {
        manager = OpenSCManager(null, null, ScmConnect | ScmEnumerate);
        if (manager.IsInvalid) throw new Win32Exception();
    }

    public void Dispose() { manager.Dispose(); }

    internal TaskRules.ServiceGuards Snapshot(string install)
    {
        var rows = new List<TaskRules.Service>();
        // SCM caps each response at 256 KiB and returns a resume handle when more rows exist.
        const int capacity = 256 * 1024;
        IntPtr buffer = Marshal.AllocHGlobal(capacity);
        try
        {
            uint resume = 0;
            do
            {
                int required, count;
                bool complete = EnumServicesStatusEx(manager, 0, Win32ServicesAndDrivers, AllStates,
                    buffer, capacity, out required, out count, ref resume, null);
                if (!complete && (Marshal.GetLastWin32Error() != MoreData || count == 0)) throw new Win32Exception();
                int size = Marshal.SizeOf(typeof(EnumeratedService));
                for (int i = 0; i < count; i++)
                {
                    var item = (EnumeratedService)Marshal.PtrToStructure(IntPtr.Add(buffer, i * size), typeof(EnumeratedService));
                    rows.Add(ReadService(item));
                }
                if (complete) break;
            } while (resume != 0);
        }
        finally { Marshal.FreeHGlobal(buffer); }
        return new TaskRules.ServiceGuards(rows, install);
    }

    private TaskRules.Service ReadService(EnumeratedService item)
    {
        var service = new TaskRules.Service {
            Name = Marshal.PtrToStringUni(item.Name), DisplayName = Marshal.PtrToStringUni(item.DisplayName),
            Pid = item.Status.Pid, CanStop = (item.Status.ControlsAccepted & AcceptStop) != 0,
            Status = StateName(item.Status.State), Driver = (item.Status.Type & 0x30) == 0,
        };
        using (var handle = OpenService(manager, service.Name, QueryConfig))
        {
            int needed;
            if (!handle.IsInvalid)
            {
                QueryServiceConfig(handle, IntPtr.Zero, 0, out needed);
                if (Marshal.GetLastWin32Error() == InsufficientBuffer && needed > 0)
                {
                    IntPtr buffer = Marshal.AllocHGlobal(needed);
                    try
                    {
                        if (QueryServiceConfig(handle, buffer, needed, out needed))
                        {
                            var config = (ServiceConfig)Marshal.PtrToStructure(buffer, typeof(ServiceConfig));
                            service.Group = Marshal.PtrToStringUni(config.Group);
                            service.Dependencies = MultiString(config.Dependencies);
                            service.Binary = BinaryPath(Marshal.PtrToStringUni(config.Binary));
                            service.StartType = StartType(config.Start, config.Start == 2 && IsDelayed(handle));
                            service.ConfigKnown = true;
                        }
                    }
                    finally { Marshal.FreeHGlobal(buffer); }
                }
            }
        }
        if (!service.ConfigKnown) ReadRegistryConfig(service);
        return service;
    }

    private static string StateName(uint state)
    {
        switch (state)
        {
            case Starting: case 5: return "starting"; // Continue pending.
            case Stopping: return "stopping";
            case Running: return "running";
            case Paused: case 6: return "paused";
            default: return "stopped";
        }
    }

    private static string StartType(uint start, bool delayed)
    {
        switch (start)
        {
            case 0: case 1: case 2: return delayed ? "delayed" : "auto";
            case 3: return "manual";
            case 4: return "disabled";
            default: return null;
        }
    }

    private static bool IsDelayed(ServiceHandle service)
    {
        int required, delayed;
        return QueryServiceConfig2(service, 3, out delayed, sizeof(int), out required) && delayed != 0;
    }

    private static void ReadRegistryConfig(TaskRules.Service service)
    {
        // Some service DACLs hide configuration from the plain app. SCM's backing configuration
        // still describes their dependencies and path when the current Windows token can read it.
        try
        {
            using (var key = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Services\" + service.Name))
            {
                if (key == null) return;
                service.Group = key.GetValue("Group") as string;
                service.Dependencies = (key.GetValue("DependOnService") as string[] ?? new string[0])
                    .Concat((key.GetValue("DependOnGroup") as string[] ?? new string[0]).Select(group => "+" + group.TrimStart('+')))
                    .ToArray();
                service.Binary = BinaryPath(key.GetValue("ImagePath") as string);
                object start = key.GetValue("Start");
                if (!(start is int)) return;
                service.StartType = StartType((uint)(int)start, Equals(key.GetValue("DelayedAutoStart"), 1));
                service.ConfigKnown = true;
            }
        }
        catch (UnauthorizedAccessException) { }
        catch (System.Security.SecurityException) { }
    }

    internal static string BinaryPath(string command)
    {
        if (String.IsNullOrWhiteSpace(command)) return null;
        string expanded = Environment.ExpandEnvironmentVariables(command.Trim());
        if (expanded[0] == '"')
        {
            int end = expanded.IndexOf('"', 1);
            return end > 1 ? expanded.Substring(1, end - 1) : null;
        }
        // SCM accepts legacy unquoted ImagePath values, including directories containing spaces.
        var executable = Regex.Match(expanded, @"^.*?\.(?:exe|com|sys)(?=\s|$)", RegexOptions.IgnoreCase);
        return executable.Success ? executable.Value : expanded.Split(' ')[0];
    }

    private static string[] MultiString(IntPtr pointer)
    {
        var result = new List<string>();
        if (pointer != IntPtr.Zero)
        {
            string value;
            while (!String.IsNullOrEmpty(value = Marshal.PtrToStringUni(pointer)))
            {
                result.Add(value);
                pointer = IntPtr.Add(pointer, (value.Length + 1) * sizeof(char));
            }
        }
        return result.ToArray();
    }

    internal void Change(string name, string action)
    {
        uint access = QueryStatus | (action == "stop" ? StopAccess : action == "start" ? StartAccess : StopAccess | StartAccess);
        using (var service = OpenService(manager, name, access))
        {
            if (service.IsInvalid) throw new Win32Exception();
            if (action != "start") Stop(service);
            if (action != "stop") Start(service);
        }
    }

    internal void StopForRollback(string name, int timeoutMs)
    {
        using (var service = OpenService(manager, name, QueryStatus | StopAccess))
        {
            if (service.IsInvalid) throw new Win32Exception();
            Stop(service, timeoutMs);
        }
    }

    internal string RestoreForRollback(string name, int timeoutMs)
    {
        using (var service = OpenService(manager, name, QueryStatus))
        {
            if (service.IsInvalid) throw new Win32Exception();
            uint state = Status(service).State;
            if (state == Stopping)
            {
                WaitFor(service, Stopped, timeoutMs);
                state = Status(service).State;
            }
            if (state == Stopped)
            {
                using (var start = OpenService(manager, name, QueryStatus | StartAccess))
                {
                    if (start.IsInvalid) throw new Win32Exception();
                    Start(start, timeoutMs);
                }
            }
            else if (state == Starting) WaitFor(service, Running, timeoutMs);
            return ((System.ServiceProcess.ServiceControllerStatus)Status(service).State).ToString();
        }
    }

    private static void Stop(ServiceHandle service, int timeoutMs = ServiceWaitMs)
    {
        var status = Status(service);
        if (status.State == Stopped) return;
        if (status.State != Stopping)
        {
            // Do not use ServiceController.Stop(), which can stop dependent services recursively.
            ServiceStatus ignored;
            if (!ControlService(service, 1, out ignored)) throw new Win32Exception();
        }
        WaitFor(service, Stopped, timeoutMs);
    }

    private static void Start(ServiceHandle service, int timeoutMs = ServiceWaitMs)
    {
        var status = Status(service);
        if (status.State == Running) return;
        if (status.State != Starting && !StartService(service, 0, IntPtr.Zero))
        {
            int code = Marshal.GetLastWin32Error();
            if (code != 1056) throw new Win32Exception(code); // Already running (or a concurrent start).
        }
        WaitFor(service, Running, timeoutMs);
    }

    private static void WaitFor(ServiceHandle service, uint wanted, int timeoutMs)
    {
        var watch = Stopwatch.StartNew();
        do
        {
            var status = Status(service);
            if (status.State == wanted) return;
            if (wanted == Running && status.State == Stopped && status.Win32ExitCode != 0)
                throw new Win32Exception((int)status.Win32ExitCode);
            Thread.Sleep(200);
        } while (watch.ElapsedMilliseconds < timeoutMs);
        throw new TaskOperationException("unavailable");
    }

    private static ProcessStatus Status(ServiceHandle service)
    {
        ProcessStatus status;
        int unused;
        if (!QueryServiceStatusEx(service, 0, out status, Marshal.SizeOf(typeof(ProcessStatus)), out unused))
            throw new Win32Exception();
        return status;
    }

    private sealed class ServiceHandle : SafeHandleZeroOrMinusOneIsInvalid
    {
        private ServiceHandle() : base(true) { }
        protected override bool ReleaseHandle() { return CloseServiceHandle(handle); }
    }
    [StructLayout(LayoutKind.Sequential)]
    private struct ProcessStatus
    {
        internal uint Type, State, ControlsAccepted, Win32ExitCode, ServiceExitCode, CheckPoint, WaitHint;
        internal int Pid;
        internal uint Flags;
    }
    [StructLayout(LayoutKind.Sequential)]
    private struct ServiceStatus
    {
        internal uint Type, State, ControlsAccepted, Win32ExitCode, ServiceExitCode, CheckPoint, WaitHint;
    }
    [StructLayout(LayoutKind.Sequential)]
    private struct EnumeratedService
    {
        internal IntPtr Name, DisplayName;
        internal ProcessStatus Status;
    }
    [StructLayout(LayoutKind.Sequential)]
    private struct ServiceConfig
    {
        internal uint Type, Start, Error;
        internal IntPtr Binary, Group;
        internal uint Tag;
        internal IntPtr Dependencies, Account, DisplayName;
    }
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern ServiceHandle OpenSCManager(string machine, string database, uint access);
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern ServiceHandle OpenService(ServiceHandle manager, string name, uint access);
    [DllImport("advapi32.dll")] private static extern bool CloseServiceHandle(IntPtr handle);
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool EnumServicesStatusEx(ServiceHandle manager, int infoLevel, uint type, uint state,
        IntPtr buffer, int size, out int needed, out int count, ref uint resume, string group);
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool QueryServiceConfig(ServiceHandle service, IntPtr buffer, int size, out int needed);
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool QueryServiceConfig2(ServiceHandle service, int level, out int data, int size, out int needed);
    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool QueryServiceStatusEx(ServiceHandle service, int level, out ProcessStatus status, int size, out int needed);
    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool ControlService(ServiceHandle service, uint command, out ServiceStatus status);
    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool StartService(ServiceHandle service, uint count, IntPtr args);
}
