using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Threading;
using System.Web.Script.Serialization;

internal static class TaskRollback
{
    internal const string Prefix = "PrivateRemoteControl-Return-";
    internal const string RunCommand = "task-rollback-run";
    private const string SystemSid = "S-1-5-18";
    private const int TaskCreate = 2, ServiceAccount = 5, HighestRunLevel = 1;
    private const int ReturnSeconds = 120;
    private const int HandoffDelayMs = 3000, HandoffStopTimeoutMs = 30000, RestoreTimeoutMs = 20000;

    internal sealed class Ticket
    {
        internal string Id;
        internal long At;
    }

    internal sealed class ProcessTarget
    {
        public int pid { get; set; }
        public string started { get; set; }
        public string name { get; set; }

        internal long StartTime()
        {
            long value;
            if (!Int64.TryParse(started, NumberStyles.None, CultureInfo.InvariantCulture, out value) || value <= 0 ||
                value > DateTime.MaxValue.ToFileTimeUtc())
                throw TaskRollbackPlan.Invalid();
            return value;
        }
    }

    private static string InstallRoot
    {
        get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
            "PrivateRemoteControl", "ServerHost"); }
    }

    private static TaskRollbackFiles PlanFiles()
    {
        return new TaskRollbackFiles(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData));
    }

    internal static bool IsSystem()
    {
        using (var identity = WindowsIdentity.GetCurrent()) return identity.IsSystem;
    }

    internal static dynamic Scheduler()
    {
        dynamic scheduler = Activator.CreateInstance(Type.GetTypeFromProgID("Schedule.Service", true));
        scheduler.Connect();
        return scheduler;
    }

    internal static void RequireKnownSafety(TaskRules.ServiceGuards guards)
    {
        if (guards.SchedulerDependencies.Any(name =>
            !guards.Services.ContainsKey(name) || !guards.Services[name].ConfigKnown))
            throw new TaskOperationException("rollback-unavailable");
    }

    internal static Ticket Arm(TaskRules.ServiceGuards guards, string device, string operation, string target,
        ProcessTarget[] kill = null, string ownService = null, string ownAction = null)
    {
        RequireKnownSafety(guards);
        if (guards.Services[TaskRules.Scheduler].Status != "running")
            throw new TaskOperationException("rollback-unavailable");

        // Trigger boundaries have one-second precision. Never run before the full return interval.
        var utc = DateTimeOffset.UtcNow;
        var at = DateTimeOffset.FromUnixTimeSeconds((utc.ToUnixTimeMilliseconds() + 999) / 1000 + ReturnSeconds);
        string id = Guid.NewGuid().ToString("N");
        var plan = new TaskRollbackPlan {
            rollbackId = id, rollbackAt = at.ToUnixTimeMilliseconds(),
            device = device, operation = operation, target = target, kill = kill,
            ownService = ownService, ownAction = ownAction,
            // A service intentionally stopped before the request is never started by the return task.
            services = guards.Services.Values.Where(row => row.Status == "running" && guards.ConnectionSet.Contains(row.Name))
                .Select(row => row.Name).OrderBy(name => name, TaskRules.Names).ToArray(),
        };
        var files = PlanFiles();
        bool written = false, registered = false;
        try
        {
            plan.Validate(id, guards);
            string helper = BuildCommand(InstallRoot, id)[0];
            // A portable or older installed copy may not understand the scheduled command.
            if (!TaskRules.Names.Equals(helper, typeof(TaskRollback).Assembly.Location))
                throw new TaskOperationException("rollback-unavailable");
            TaskRollbackFiles.RejectReparsePoints(helper);
            files.Write(plan);
            written = true;
            dynamic scheduler = Scheduler();
            dynamic folder = scheduler.GetFolder("\\");
            dynamic definition = BuildDefinition(scheduler, InstallRoot, id, at);
            dynamic task = folder.RegisterTaskDefinition(Prefix + id, definition, TaskCreate,
                SystemSid, null, ServiceAccount, "D:P(A;;FA;;;SY)(A;;FA;;;BA)");
            registered = true;
            Audit(device, operation, target, id, "armed");
            if (plan.HasHandoff)
            {
                task.Run(null);
                Audit(device, operation, target, id, "handoff-queued");
            }
            return new Ticket { Id = id, At = plan.rollbackAt };
        }
        catch (Exception)
        {
            // A registered deadline must survive a failed or ambiguous demand-run response.
            if (written && !registered)
            {
                try { files.Delete(id); }
                catch (SystemException) { Audit(device, operation, target, id, "plan-cleanup-failed"); }
            }
            Audit(device, operation, target, id, "arm-failed");
            throw new TaskOperationException("rollback-unavailable");
        }
    }

    internal static string[] BuildCommand(string installRoot, string id)
    {
        if (!TaskRules.IsRollbackId(id)) throw TaskRollbackPlan.Invalid();
        if (String.IsNullOrEmpty(installRoot) || installRoot.Length < 3 || !Char.IsLetter(installRoot[0]) ||
            installRoot[1] != ':' || installRoot[2] != '\\')
            throw new TaskOperationException("rollback-unavailable");
        return new[] { Path.GetFullPath(Path.Combine(installRoot, "app", "PrivateRemoteControlDesktop.exe")),
            RunCommand + " " + id };
    }

    internal static dynamic BuildDefinition(dynamic scheduler, string installRoot, string id, DateTimeOffset at)
    {
        string[] command = BuildCommand(installRoot, id);
        dynamic definition = scheduler.NewTask(0);
        definition.RegistrationInfo.Description = at.ToUnixTimeMilliseconds().ToString(CultureInfo.InvariantCulture);
        definition.Principal.UserId = SystemSid;
        definition.Principal.LogonType = ServiceAccount;
        definition.Principal.RunLevel = HighestRunLevel;
        definition.Settings.Enabled = true;
        definition.Settings.AllowDemandStart = true;
        definition.Settings.DisallowStartIfOnBatteries = false;
        definition.Settings.StopIfGoingOnBatteries = false;
        definition.Settings.StartWhenAvailable = true;
        definition.Settings.RunOnlyIfNetworkAvailable = false;
        definition.Settings.MultipleInstances = 1; // Queue a return behind a handoff.
        definition.Settings.ExecutionTimeLimit = "PT5M";
        definition.Settings.DeleteExpiredTaskAfter = "PT1H";
        dynamic trigger = definition.Triggers.Create(1); // TASK_TRIGGER_TIME.
        trigger.StartBoundary = at.UtcDateTime.ToString("yyyy-MM-ddTHH:mm:ssZ", CultureInfo.InvariantCulture);
        trigger.EndBoundary = at.AddDays(1).UtcDateTime.ToString("yyyy-MM-ddTHH:mm:ssZ", CultureInfo.InvariantCulture);
        dynamic action = definition.Actions.Create(0); // TASK_ACTION_EXEC.
        action.Path = command[0];
        action.Arguments = command[1];
        action.WorkingDirectory = Path.GetDirectoryName(command[0]);
        return definition;
    }

    internal static object List()
    {
        dynamic folder = Scheduler().GetFolder("\\");
        var rows = new List<object>();
        foreach (dynamic task in folder.GetTasks(1))
        {
            string name = task.Name;
            long at;
            if (!name.StartsWith(Prefix, StringComparison.Ordinal) || !TaskRules.IsRollbackId(name.Substring(Prefix.Length)) ||
                !Int64.TryParse((string)task.Definition.RegistrationInfo.Description, NumberStyles.None,
                    CultureInfo.InvariantCulture, out at)) continue;
            rows.Add(new { rollbackId = name.Substring(Prefix.Length), rollbackAt = at });
        }
        return new { rollbacks = rows };
    }

    internal static object Change(TaskRules.Input input, string device)
    {
        string id = input.Line("rollbackId", 32), action = input.Choice("action", "keep", "now");
        if (!TaskRules.IsRollbackId(id)) throw TaskRollbackPlan.Invalid();
        string name = Prefix + id;
        var files = PlanFiles();
        dynamic folder = Scheduler().GetFolder("\\");
        try
        {
            dynamic task = folder.GetTask(name);
            int state = task.State;
            bool active = state == 2 || state == 4; // Queued or running.
            if (action == "keep")
            {
                if (active) throw new TaskOperationException("unavailable");
                using (files.Open(id))
                {
                    folder.DeleteTask(name, 0);
                    files.Delete(id);
                }
            }
            else
            {
                // A queued/running handoff gets to finish first. With no active instance,
                // mark it claimed so a demand run is a return, even before the deadline.
                if (!active)
                    using (files.Open(id)) files.ClaimHandoff(id);
                task.Run(null);
            }
            Audit(device, "task-rollback-" + action, name, id, "ok");
        }
        catch (COMException error)
        {
            if ((uint)error.ErrorCode == 0x80070002 || (uint)error.ErrorCode == 0x8004130f)
                throw new TaskOperationException("not-found");
            throw;
        }
        catch (FileNotFoundException) { throw new TaskOperationException("not-found"); }
        return new { ok = true };
    }

    internal static int Run(string id)
    {
        if (!TaskRules.IsRollbackId(id)) return 4;
        if (!IsSystem()) return 3;
        var files = PlanFiles();
        using (var file = files.Open(id))
        using (var scm = new TaskServices())
        {
            var guards = scm.Snapshot(InstallRoot);
            TaskRollbackPlan plan;
            try { plan = TaskRollbackPlan.Read(TaskRollbackFiles.Read(file), id, guards); }
            catch (TaskOperationException)
            {
                WriteAudit(null, null, null, id, "validation", Prefix + id, "invalid");
                Cleanup(files, id, null);
                return 4;
            }

            if (IsHandoffDue(plan, DateTimeOffset.UtcNow) && files.ClaimHandoff(id))
            {
                // Let the HTTP response leave before stopping PRC or one of its hosts.
                Thread.Sleep(HandoffDelayMs);
                guards = scm.Snapshot(InstallRoot);
                if (IsHandoffDue(plan, DateTimeOffset.UtcNow))
                {
                    try
                    {
                        RequireKnownSafety(guards);
                        plan.Validate(id, guards);
                        Handoff(plan, scm, guards);
                        return 0;
                    }
                    catch (TaskOperationException error)
                    {
                        Log(plan, "handoff", plan.target, error.Category);
                        return 4; // The timed task can still restore the original running services.
                    }
                }
            }

            try
            {
                foreach (string service in plan.services) Restore(plan, scm, service);
            }
            finally { Cleanup(files, id, plan); }
            return 0;
        }
    }

    internal static bool IsHandoffDue(TaskRollbackPlan plan, DateTimeOffset now)
    {
        // A missed demand run must never turn the timed recovery into a late shutdown.
        return plan.HasHandoff && now.ToUnixTimeMilliseconds() < plan.rollbackAt;
    }

    private static void Restore(TaskRollbackPlan plan, TaskServices scm, string service)
    {
        try { Log(plan, "restore", service, scm.RestoreForRollback(service, RestoreTimeoutMs)); }
        catch (Exception error) { Log(plan, "restore", service, error.Message); }
    }

    private static void Handoff(TaskRollbackPlan plan, TaskServices scm, TaskRules.ServiceGuards guards)
    {
        if (plan.ownService != null)
        {
            try
            {
                scm.StopForRollback(plan.ownService, HandoffStopTimeoutMs);
                Log(plan, "handoff-stop", plan.ownService, "stopped");
                if (plan.ownAction == "restart") Restore(plan, scm, plan.ownService);
            }
            catch (Exception error) { Log(plan, "handoff", plan.ownService, error.Message); }
        }
        foreach (var target in plan.kill ?? new ProcessTarget[0])
        {
            try
            {
                TaskProcesses.EndForRollback(target, guards);
                Log(plan, "handoff-kill", target.name, "ended");
            }
            catch (Exception error) { Log(plan, "handoff-kill", target.name, error.Message); }
        }
    }

    private static void Cleanup(TaskRollbackFiles files, string id, TaskRollbackPlan plan)
    {
        string name = Prefix + id;
        string result;
        try
        {
            files.Delete(id);
            Scheduler().GetFolder("\\").DeleteTask(name, 0);
            result = "deleted";
        }
        catch (Exception error) { result = error.Message; }
        WriteAudit(plan == null ? null : plan.device, plan == null ? null : plan.operation,
            plan == null ? null : plan.target, id, "cleanup", name, result);
    }

    internal static void Audit(string device, string operation, string target, string id, string result)
    {
        WriteAudit(device, operation, target, id, null, null, result);
    }

    private static void Log(TaskRollbackPlan plan, string stage, string item, string result)
    {
        WriteAudit(plan.device, plan.operation, plan.target, plan.rollbackId, stage, item, result);
    }

    private static void WriteAudit(string device, string operation, string target, string id,
        string stage, string item, string result)
    {
        // Windows retains these events across the server's own restart.
        try
        {
            var value = new JavaScriptSerializer().Serialize(new {
                device, operation, target, rollbackId = id, task = Prefix + id, stage, item, result,
            });
            EventLog.WriteEntry("Private Remote Control", value, EventLogEntryType.Information, 2500);
        }
        catch (SystemException) { }
    }
}
