using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Web.Script.Serialization;

internal sealed class TaskRollbackPlan
{
    internal const int MaxBytes = 256 * 1024;
    public string rollbackId { get; set; }
    public long rollbackAt { get; set; }
    public string device { get; set; }
    public string operation { get; set; }
    public string target { get; set; }
    public string[] services { get; set; }
    public TaskRollback.ProcessTarget[] kill { get; set; }
    public string ownService { get; set; }
    public string ownAction { get; set; }

    internal bool HasHandoff { get { return ownService != null || kill != null; } }

    private static JavaScriptSerializer Serializer()
    {
        return new JavaScriptSerializer { MaxJsonLength = MaxBytes, RecursionLimit = 8 };
    }

    internal string Serialize() { return Serializer().Serialize(this); }

    internal static TaskRollbackPlan Read(string json, string id, TaskRules.ServiceGuards guards)
    {
        try
        {
            var data = Fields(Serializer().DeserializeObject(json), "rollbackId", "rollbackAt", "device",
                "operation", "target", "services", "kill", "ownService", "ownAction");
            var plan = new TaskRollbackPlan {
                rollbackId = Text(data["rollbackId"]),
                rollbackAt = data["rollbackAt"] is long ? (long)data["rollbackAt"] : 0,
                device = Text(data["device"]),
                operation = Text(data["operation"]),
                target = Text(data["target"]),
                services = Array(data["services"]).Select(Text).ToArray(),
                kill = data["kill"] == null ? null : Array(data["kill"]).Select(Process).ToArray(),
                ownService = data["ownService"] == null ? null : Text(data["ownService"]),
                ownAction = data["ownAction"] == null ? null : Text(data["ownAction"]),
            };
            plan.Validate(id, guards);
            return plan;
        }
        catch (ArgumentException) { throw Invalid(); }
        catch (InvalidOperationException) { throw Invalid(); }
    }

    internal void Validate(string id, TaskRules.ServiceGuards guards)
    {
        if (!TaskRules.IsRollbackId(id) || rollbackId != id || rollbackAt <= 0 ||
            rollbackAt > DateTimeOffset.MaxValue.ToUnixTimeMilliseconds() ||
            device == null || device.Length > 4096 || String.IsNullOrWhiteSpace(target) || target.Length > 260 ||
            !new[] { "task-services-stop", "task-services-restart", "task-kill", "task-priority" }.Contains(operation) ||
            services == null || services.Length != services.Distinct(TaskRules.Names).Count())
            throw Invalid();

        foreach (string service in services) KnownService(service, guards);
        if (operation.StartsWith("task-services-", StringComparison.Ordinal) && KnownService(target, guards).Driver)
            throw Invalid();
        if (ownService != null)
        {
            var own = KnownService(ownService, guards);
            if (kill != null || !own.Own || own.Driver || guards.StopProtected.Contains(own.Name) ||
                !TaskRules.Names.Equals(ownService, target) ||
                (ownAction != "stop" && ownAction != "restart") || operation != "task-services-" + ownAction)
                throw Invalid();
        }
        else if (ownAction != null || operation == "task-services-restart") throw Invalid();

        if (kill == null) return;
        if (operation != "task-kill" || kill.Length == 0 || !TaskRules.Names.Equals(kill[kill.Length - 1].name, target))
            throw Invalid();
        var pids = new HashSet<int>();
        foreach (var entry in kill)
        {
            if (entry.pid <= 0 || !pids.Add(entry.pid) || String.IsNullOrWhiteSpace(entry.name) ||
                entry.name.Length > 260 || entry.name.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0 ||
                TaskRules.IsCriticalProcess(entry.name, false))
                throw Invalid();
            entry.StartTime();
        }
    }

    private static TaskRules.Service KnownService(string name, TaskRules.ServiceGuards guards)
    {
        TaskRules.Service row;
        if (String.IsNullOrWhiteSpace(name) || name.Length > 256 || !guards.Services.TryGetValue(name, out row))
            throw Invalid();
        return row;
    }

    private static Dictionary<string, object> Fields(object value, params string[] keys)
    {
        var fields = value as Dictionary<string, object>;
        if (fields == null || fields.Count != keys.Length || keys.Any(key => !fields.ContainsKey(key)))
            throw Invalid();
        return fields;
    }

    private static string Text(object value)
    {
        var text = value as string;
        if (text == null) throw Invalid();
        return text;
    }

    private static object[] Array(object value)
    {
        var array = value as object[];
        if (array == null) throw Invalid();
        return array;
    }

    private static TaskRollback.ProcessTarget Process(object value)
    {
        var fields = Fields(value, "pid", "name", "started");
        if (!(fields["pid"] is int)) throw Invalid();
        return new TaskRollback.ProcessTarget {
            pid = (int)fields["pid"], name = Text(fields["name"]), started = Text(fields["started"]),
        };
    }

    internal static TaskOperationException Invalid() { return new TaskOperationException("invalid"); }
}
