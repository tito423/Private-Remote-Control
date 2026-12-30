using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;

internal sealed class TaskOperationException : Exception
{
    internal readonly string Category;
    internal TaskOperationException(string category) : base(category) { Category = category; }
}

internal static class TaskRules
{
    internal const int InputLimit = 4096, OutputLimit = 8 * 1024 * 1024;
    internal const string None = "none", Connection = "connection", Critical = "critical";
    internal const string Scheduler = "Schedule";
    internal static readonly StringComparer Names = StringComparer.OrdinalIgnoreCase;
    private static readonly HashSet<string> CriticalProcesses = new HashSet<string>(Names) {
        "System", "Idle", "System Idle Process", "[System Process]", "Registry", "smss.exe", "csrss.exe", "wininit.exe",
        "services.exe", "lsass.exe", "lsaiso.exe", "Secure System"
    };
    private static readonly HashSet<string> ConnectionProcesses = new HashSet<string>(Names) {
        "tailscaled.exe", "tailscale-ipn.exe", "tailscale.exe"
    };
    private static readonly HashSet<string> CoreServices = new HashSet<string>(Names) {
        "TaskCenterGuard", "Tailscale", "RpcSs", "RpcEptMapper", "DcomLaunch", "LSM", "BrokerInfrastructure",
        "SamSs", "EventLog", "PlugPlay", "Power", "Winmgmt", "CryptSvc", "ProfSvc", "UserManager", "gpsvc",
        "SystemEventsBroker", "CoreMessagingRegistrar", Scheduler, "TermService", "SessionEnv",
        "UmRdpService", "Appinfo", "Audiosrv", "AudioEndpointBuilder"
    };
    private static readonly HashSet<string> NetworkServices = new HashSet<string>(Names) {
        "WlanSvc", "WwanSvc", "dot3svc", "Dhcp", "Dnscache", "NlaSvc", "nsi", "netprofm", "Netman", "Wcmsvc",
        "BFE", "mpssvc", "iphlpsvc", "WinHttpAutoProxySvc", "EapHost", "NcbService", "LanmanWorkstation"
    };

    internal static bool UnderDirectory(string binary, string directory)
    {
        if (String.IsNullOrEmpty(binary) || String.IsNullOrEmpty(directory)) return false;
        try {
            return Path.GetFullPath(binary).StartsWith(
                Path.GetFullPath(directory).TrimEnd(Path.DirectorySeparatorChar) + Path.DirectorySeparatorChar,
                StringComparison.OrdinalIgnoreCase);
        }
        catch (ArgumentException) { return false; }
        catch (NotSupportedException) { return false; }
        catch (PathTooLongException) { return false; }
    }

    internal static bool IsOwnService(string name, string binary, string install)
    {
        return Names.Equals(name, "PrivateRemoteControlServer") || Names.Equals(name, "PrivateRemoteControlSessionHost") ||
            UnderDirectory(binary, install);
    }

    internal sealed class Service
    {
        internal string Name, DisplayName, Binary, Group, StartType, Status;
        internal string[] Dependencies = new string[0];
        internal int Pid;
        internal bool CanStop, Driver, Own, ConfigKnown;
    }

    internal sealed class ServiceGuards
    {
        internal readonly HashSet<string> ConnectionSet, SchedulerDependencies, StopProtected;
        internal readonly HashSet<int> ConnectionPids, SchedulerPids;
        internal readonly Dictionary<string, Service> Services;

        internal ServiceGuards(IEnumerable<Service> services, string install)
        {
            Services = services.ToDictionary(service => service.Name, Names);
            var groups = services.Where(service => !String.IsNullOrEmpty(service.Group)).ToLookup(service => service.Group, Names);
            foreach (Service service in Services.Values)
                service.Own = IsOwnService(service.Name, service.Binary, install);
            ConnectionSet = Closure(Services.Values.Where(service =>
                service.Own || CoreServices.Contains(service.Name) || NetworkServices.Contains(service.Name))
                .Select(service => service.Name), groups);
            SchedulerDependencies = Closure(new[] { Scheduler }, groups);
            ConnectionPids = Hosts(ConnectionSet);
            SchedulerPids = Hosts(SchedulerDependencies);
            StopProtected = WithSharedHosts(SchedulerDependencies, SchedulerPids);
            ConnectionSet = WithSharedHosts(ConnectionSet, ConnectionPids);
        }

        internal string StopGuard(Service service)
        {
            if (StopProtected.Contains(service.Name) || !service.CanStop) return Critical;
            return ConnectionSet.Contains(service.Name) ? Connection : None;
        }

        private HashSet<int> Hosts(HashSet<string> members)
        {
            return new HashSet<int>(Services.Values.Where(row => members.Contains(row.Name) && row.Pid > 0)
                .Select(row => row.Pid));
        }

        private HashSet<string> WithSharedHosts(HashSet<string> members, HashSet<int> pids)
        {
            return new HashSet<string>(members.Concat(Services.Values.Where(row => pids.Contains(row.Pid))
                .Select(row => row.Name)), Names);
        }

        private HashSet<string> Closure(IEnumerable<string> roots, ILookup<string, Service> groups)
        {
            var seen = new HashSet<string>(Names);
            var todo = new Queue<string>(roots);
            while (todo.Count > 0)
            {
                string name = todo.Dequeue();
                Service row;
                if (!seen.Add(name) || !Services.TryGetValue(name, out row)) continue;
                foreach (string dependency in row.Dependencies)
                {
                    if (dependency.StartsWith("+", StringComparison.Ordinal))
                        foreach (Service member in groups[dependency.Substring(1)]) todo.Enqueue(member.Name);
                    else todo.Enqueue(dependency);
                }
            }
            return seen;
        }
    }

    internal static bool IsCriticalProcess(string name, bool windowsCritical)
    {
        return windowsCritical || CriticalProcesses.Contains(name);
    }

    internal static string ProcessGuard(string name, bool windowsCritical, bool self, int pid, ServiceGuards services)
    {
        if (IsCriticalProcess(name, windowsCritical) || services.SchedulerPids.Contains(pid)) return Critical;
        if (self || ConnectionProcesses.Contains(name) || services.ConnectionPids.Contains(pid)) return Connection;
        return None;
    }

    internal static void RequireRisk(string guard, bool accepted)
    {
        if (guard == Critical) throw new TaskOperationException("protected");
        if (guard == Connection && !accepted) throw new TaskOperationException("accept-risk");
    }

    internal static bool IsOwnerCommand(string command)
    {
        switch (command)
        {
            case "task-windows": case "task-window-list": case "task-window-set": case "task-apps": case "task-start":
            case "task-startup-get": case "task-startup-set": case "theme-get": case "theme-set": return true;
            default: return false;
        }
    }

    internal static bool IsMachineCommand(string command)
    {
        switch (command)
        {
            case "task-processes": case "task-kill": case "task-priority": case "task-performance":
            case "task-services-get": case "task-services-set": case "task-rollback-get": case "task-rollback-set":
            case "task-startup-machine-set": return true;
            default: return false;
        }
    }

    internal static bool HasInput(string command)
    {
        switch (command)
        {
            case "task-start": case "task-window-set": case "task-startup-set": case "theme-set": case "task-kill":
            case "task-priority": case "task-services-set": case "task-rollback-set": case "task-startup-machine-set": return true;
            default: return false;
        }
    }

    internal static bool IsRollbackId(string id)
    {
        return id != null && id.Length == 32 && id.All(ch => (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f'));
    }

    internal sealed class Input
    {
        private readonly IDictionary<string, object> values;
        internal Input(IDictionary<string, object> values)
        {
            if (values == null) throw new TaskOperationException("invalid");
            this.values = values;
        }
        internal string Line(string key, int max, bool allowEmpty = false)
        {
            object raw;
            string value = values.TryGetValue(key, out raw) ? raw as string : null;
            if (value == null || value.Length > max || (!allowEmpty && String.IsNullOrWhiteSpace(value)) ||
                value.IndexOfAny(new[] { '\0', '\r', '\n', '\u2028', '\u2029' }) >= 0)
                throw new TaskOperationException("invalid");
            return value;
        }
        internal string Choice(string key, params string[] choices)
        {
            string value = Line(key, 32);
            if (!choices.Contains(value)) throw new TaskOperationException("invalid");
            return value;
        }
        internal bool Flag(string key, bool optional = false)
        {
            object raw;
            if (values.TryGetValue(key, out raw) && raw is bool) return (bool)raw;
            if (optional) return false;
            throw new TaskOperationException("invalid");
        }
        internal void Confirm()
        {
            if (!Flag("confirm")) throw new TaskOperationException("invalid");
        }
        internal int Pid()
        {
            object raw;
            if (!values.TryGetValue("pid", out raw) || !(raw is int) || (int)raw < 0)
                throw new TaskOperationException("invalid");
            return (int)raw;
        }
    }
}
