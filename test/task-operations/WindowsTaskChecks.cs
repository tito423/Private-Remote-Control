using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Web.Script.Serialization;
using Microsoft.Win32;

internal static class WindowsTaskChecks
{
    private static int passed;

    private static int Main()
    {
        try
        {
            Check("owner operations work without a relay, stay in the owner console and enforce pipe bounds", Pipe);
            Check("input validates types, choices, confirmation, identifiers and lengths", Parsing);
            Check("connection seeds include own binaries, fixed core and network names", Seeds);
            Check("transitive and group dependencies are expanded with cycles", Dependencies);
            Check("shared hosts are added without recursively promoting their unrelated dependencies", SharedHosts);
            Check("Schedule, dependencies and shared hosts are critical for stop even when Windows accepts stop", SchedulerGuard);
            Check("critical Windows names, connection hosts and ordinary processes have distinct guards", Processes);
            Check("rollback definition uses the installed helper and only the rollback ID", RollbackCommand);
            Check("rollback ACL abstraction restricts directories and files to SYSTEM and Administrators", RollbackAcl);
            Check("rollback plan round-trips with SCM names and preserves the deadline", RollbackPlan);
            Check("rollback rejects tampered IDs, service names, actions and process targets", TamperedPlan);
            Check("theme reads, toggles, normalizes and broadcasts with an isolated registry key", Theme);
            Check("theme restores both original registry values if notification throws", ThemeFailure);
            Console.WriteLine("Windows task helper: {0} passed, 0 failed", passed);
            return 0;
        }
        catch (Exception error) { Console.Error.WriteLine(error); return 1; }
    }

    private static void Check(string name, Action test)
    {
        test();
        passed++;
        Console.WriteLine("PASS: " + name);
    }
    private static void Assert(bool condition)
    {
        if (!condition) throw new InvalidOperationException("Windows task helper assertion failed.");
    }
    private static void Reject(Action act, string wanted)
    {
        try { act(); }
        catch (TaskOperationException error) { Assert(error.Category == wanted); return; }
        throw new InvalidOperationException("Expected rejection: " + wanted);
    }
    private static TaskRules.Service Service(string name, int pid = 0, string group = null, string[] deps = null,
        string binary = null, bool stop = true)
    {
        return new TaskRules.Service { Name = name, Pid = pid, Group = group, Dependencies = deps ?? new string[0],
            Binary = binary, CanStop = stop, ConfigKnown = true };
    }
    private static TaskRules.ServiceGuards Fixture()
    {
        return new TaskRules.ServiceGuards(new[] {
            Service("Schedule", 12, deps: new[] { "SchedulerDep", "+SchedulerGroup" }),
            Service("SchedulerDep", 13, deps: new[] { "Schedule" }),
            Service("SchedulerGroupMember", 14, "SchedulerGroup"),
            Service("SharedSchedulerHost", 13),
            Service("TaskCenterGuard"), Service("Appinfo"), Service("PrivateRemoteControlServer"),
            Service("ByInstall", binary: @"C:\PRC\app\helper.exe"),
            Service("OutsideInstall", binary: @"C:\PRC-old\app\helper.exe"),
            Service("WlanSvc", 22, deps: new[] { "First", "+NetworkGroup" }),
            Service("First", 23, deps: new[] { "Second" }),
            Service("Second", 24, deps: new[] { "WlanSvc" }),
            Service("NetworkGroupMember", 25, "NetworkGroup", new[] { "GroupDependency" }),
            Service("GroupDependency"), Service("SharedNetworkHost", 22, deps: new[] { "Unrelated" }),
            Service("Unrelated", 26), Service("CannotStop", 27, stop: false),
        }, @"C:\PRC");
    }
    private static void Pipe()
    {
        SessionService.Operation request;
        Assert(SessionService.Operation.TryParse("theme-get 0", "operation", out request));
        Assert(SessionService.MayRunOperation(request, true, SessionService.ConsoleUnlocked, false));
        Assert(!SessionService.MayRunOperation(request, false, SessionService.ConsoleUnlocked, true));
        Assert(!SessionService.MayRunOperation(request, true, -1, false));
        Assert(SessionService.MayRunOperation(request, true, SessionService.ConsoleLocked, false));
        Assert(!SessionService.MayRunOperation(request, false, SessionService.ConsoleLocked, true));
        Assert(SessionService.Operation.TryParse("theme-set 4096", "operation", out request));
        Assert(!SessionService.Operation.TryParse("theme-set 4097", "operation", out request));
        Assert(!SessionService.Operation.TryParse("theme-set 0", "operation", out request));
        Assert(!SessionService.Operation.TryParse("theme-get 1", "operation", out request));
        Assert(!SessionService.Operation.TryParse("task-kill 5", "operation", out request));
        Assert(SessionService.Operation.TryParse("task-start 102", "task-start", out request));
        Assert(!SessionService.Operation.TryParse("task-start 102", "operation", out request));
        Assert(!SessionService.Operation.TryParse("task-start 102 extra", "task-start", out request));
    }
    private static void Parsing()
    {
        var values = new Dictionary<string, object> { { "pid", 22 }, { "confirm", true },
            { "priority", "normal" }, { "command", "notepad" }, { "acceptRisk", "true" } };
        var input = new TaskRules.Input(values);
        Assert(input.Pid() == 22 && !input.Flag("acceptRisk", true));
        input.Confirm();
        Assert(input.Choice("priority", "normal", "high") == "normal");
        Reject(() => input.Choice("priority", "realtime"), "invalid");
        Reject(() => input.Line("command", 6), "invalid");
        values["command"] = "bad\nline";
        Reject(() => input.Line("command", 100), "invalid");
        values["pid"] = 22L;
        Reject(() => input.Pid(), "invalid");
        values["confirm"] = false;
        Reject(input.Confirm, "invalid");
        Assert(!TaskRules.IsRollbackId("../" + new String('0', 29)));
        Assert(TaskRules.IsRollbackId(new String('a', 32)));
    }
    private static void Seeds()
    {
        var set = Fixture();
        foreach (string name in new[] { "Schedule", "TaskCenterGuard", "Appinfo", "PrivateRemoteControlServer", "ByInstall", "WlanSvc" })
            Assert(set.ConnectionSet.Contains(name));
        Assert(!set.ConnectionSet.Contains("OutsideInstall"));
    }
    private static void Dependencies()
    {
        var set = Fixture();
        foreach (string name in new[] { "First", "Second", "NetworkGroupMember", "GroupDependency", "SchedulerGroupMember" })
            Assert(set.ConnectionSet.Contains(name));
    }
    private static void SharedHosts()
    {
        var set = Fixture();
        Assert(set.ConnectionSet.Contains("SharedNetworkHost") && set.ConnectionPids.Contains(22));
        Assert(!set.ConnectionSet.Contains("Unrelated") && !set.ConnectionPids.Contains(26));
        Assert(!set.ConnectionPids.Contains(0));
    }
    private static void SchedulerGuard()
    {
        var set = Fixture();
        foreach (string name in new[] { "Schedule", "SchedulerDep", "SchedulerGroupMember", "SharedSchedulerHost" })
            Assert(set.StopGuard(set.Services[name]) == "critical" && set.Services[name].CanStop);
        Assert(set.StopGuard(set.Services["CannotStop"]) == "critical");
        Assert(set.StopGuard(set.Services["SharedNetworkHost"]) == "connection");
        Assert(set.StopGuard(set.Services["Unrelated"]) == "none");
        TaskRollback.RequireKnownSafety(set);
        set.Services["SchedulerDep"].ConfigKnown = false;
        Reject(() => TaskRollback.RequireKnownSafety(set), "rollback-unavailable");
    }
    private static void Processes()
    {
        var set = Fixture();
        foreach (string name in new[] { "System", "Idle", "[System Process]", "Registry", "SMSS.EXE", "csrss.exe", "wininit.exe",
            "services.exe", "lsass.exe", "lsaiso.exe", "Secure System" })
            Assert(TaskRules.ProcessGuard(name, false, false, 500, set) == "critical");
        foreach (string name in new[] { "winlogon.exe", "dwm.exe", "explorer.exe", "MsMpEng.exe" })
            Assert(TaskRules.ProcessGuard(name, false, false, 500, set) == "none");
        Assert(TaskRules.ProcessGuard("arbitrary.exe", true, false, 500, set) == "critical");
        Assert(TaskRules.ProcessGuard("svchost.exe", false, false, 13, set) == "critical");
        Assert(TaskRules.ProcessGuard("svchost.exe", false, false, 22, set) == "connection");
        Assert(TaskRules.ProcessGuard("tailscaled.exe", false, false, 500, set) == "connection");
        Assert(TaskRules.ProcessGuard("node.exe", false, true, 500, set) == "connection");
        Reject(() => TaskRules.RequireRisk("connection", false), "accept-risk");
        Reject(() => TaskRules.RequireRisk("critical", true), "protected");
        TaskRules.RequireRisk("connection", true);
    }
    private static void RollbackCommand()
    {
        var id = new String('a', 32);
        const string root = @"C:\Program Files\PrivateRemoteControl\ServerHost";
        string[] command = TaskRollback.BuildCommand(root, id);
        Assert(command[0] == root + @"\app\PrivateRemoteControlDesktop.exe");
        Assert(command[1] == "task-rollback-run " + id);
        Reject(() => TaskRollback.BuildCommand(root, "../" + id), "invalid");
        Reject(() => TaskRollback.BuildCommand(@"C:ServerHost", id), "rollback-unavailable");

        // NewTask builds an in-memory COM definition. Do not call RegisterTaskDefinition.
        var at = DateTimeOffset.FromUnixTimeSeconds(1798646400);
        dynamic definition = TaskRollback.BuildDefinition(TaskRollback.Scheduler(), root, id, at);
        dynamic action = definition.Actions.Item(1);
        Assert(action.Path == command[0] && action.Arguments == command[1] && action.WorkingDirectory == root + @"\app");
        Assert(definition.Actions.Count == 1 && definition.Triggers.Count == 1);
        Assert(definition.XmlText.Contains("<UserId>S-1-5-18</UserId>") &&
            definition.Principal.LogonType == 5 && definition.Principal.RunLevel == 1);
        Assert(definition.Settings.MultipleInstances == 1 && definition.Settings.AllowDemandStart);
        Assert(!definition.Settings.DisallowStartIfOnBatteries && !definition.Settings.StopIfGoingOnBatteries &&
            !definition.Settings.RunOnlyIfNetworkAvailable);
        Assert(definition.Triggers.Item(1).StartBoundary == at.ToString("yyyy-MM-ddTHH:mm:ss'Z'"));
    }

    private static void RollbackAcl()
    {
        foreach (bool folder in new[] { true, false })
        {
            var acl = TaskRollbackFiles.Security(folder);
            TaskRollbackFiles.Verify(acl, folder);
            string access = acl.GetSecurityDescriptorSddlForm(AccessControlSections.Access | AccessControlSections.Owner);
            Assert(access == (folder ? "O:BAD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)" : "O:BAD:P(A;;FA;;;SY)(A;;FA;;;BA)"));
            var users = new SecurityIdentifier(WellKnownSidType.BuiltinUsersSid, null);
            acl.AddAccessRule(new FileSystemAccessRule(users, FileSystemRights.Read, AccessControlType.Allow));
            Denied(() => TaskRollbackFiles.Verify(acl, folder));

            acl = TaskRollbackFiles.Security(folder);
            acl.SetOwner(users);
            Denied(() => TaskRollbackFiles.Verify(acl, folder));
            acl = TaskRollbackFiles.Security(folder);
            acl.SetAccessRuleProtection(false, false);
            Denied(() => TaskRollbackFiles.Verify(acl, folder));
        }

        var store = new TaskRollbackFiles(@"C:\ProgramData");
        var id = new String('b', 32);
        Assert(store.PlanPath(id) == @"C:\ProgramData\Private Remote Control\rollback\" + id + ".json");
        Reject(() => store.PlanPath(".." + id), "invalid");
    }

    private static void Denied(Action action)
    {
        try { action(); }
        catch (UnauthorizedAccessException) { return; }
        throw new InvalidOperationException("Expected ACL rejection.");
    }

    private static TaskRollbackPlan Plan()
    {
        return new TaskRollbackPlan {
            rollbackId = new String('a', 32), rollbackAt = 1798646400000,
            device = "Phone'; & \"audit only\"", operation = "task-services-restart", target = "ByInstall",
            services = new[] { "ByInstall", "WlanSvc", "Schedule" },
            ownService = "ByInstall", ownAction = "restart",
        };
    }

    private static void RollbackPlan()
    {
        var plan = Plan();
        var read = TaskRollbackPlan.Read(plan.Serialize(), plan.rollbackId, Fixture());
        Assert(read.device == plan.device && read.services.SequenceEqual(plan.services) && read.ownAction == "restart");
        var at = DateTimeOffset.FromUnixTimeMilliseconds(plan.rollbackAt);
        Assert(TaskRollback.IsHandoffDue(read, at.AddMilliseconds(-1)));
        Assert(!TaskRollback.IsHandoffDue(read, at));
        plan.operation = "task-services-stop";
        plan.ownService = plan.ownAction = null;
        read = TaskRollbackPlan.Read(plan.Serialize(), plan.rollbackId, Fixture());
        Assert(!TaskRollback.IsHandoffDue(read, at.AddSeconds(-1)));

        plan.operation = "task-kill";
        plan.target = "node.exe";
        plan.kill = new[] { new TaskRollback.ProcessTarget { pid = 50, started = "134000000000000000", name = "node.exe" } };
        read = TaskRollbackPlan.Read(plan.Serialize(), plan.rollbackId, Fixture());
        Assert(read.kill.Single().StartTime() == 134000000000000000L && TaskRollback.IsHandoffDue(read, at.AddSeconds(-1)));
    }

    private static void TamperedPlan()
    {
        var plan = Plan();
        var guards = Fixture();
        string valid = plan.Serialize(), id = plan.rollbackId;
        Reject(() => TaskRollbackPlan.Read(valid, new String('b', 32), guards), "invalid");
        Reject(() => TaskRollbackPlan.Read(valid.Replace("\"WlanSvc\"", "\"MissingService\""), id, guards), "invalid");
        Reject(() => TaskRollbackPlan.Read(valid.Replace("\"ByInstall\"", "\"WlanSvc\""), id, guards), "invalid");
        Reject(() => TaskRollbackPlan.Read(valid.Replace("\"restart\"", "\"start\""), id, guards), "invalid");
        Reject(() => TaskRollbackPlan.Read(valid.Replace("\"Schedule\"", "\"WlanSvc\""), id, guards), "invalid");
        Reject(() => TaskRollbackPlan.Read(valid.Replace("\"ByInstall\",\"WlanSvc\"", "42,\"WlanSvc\""), id, guards), "invalid");
        guards.StopProtected.Add("ByInstall");
        Reject(() => TaskRollbackPlan.Read(valid, id, guards), "invalid");

        plan.operation = "task-kill";
        plan.ownService = plan.ownAction = null;
        plan.target = "node.exe";
        plan.kill = new[] { new TaskRollback.ProcessTarget { pid = 50, started = "bad", name = "node.exe" } };
        Reject(() => TaskRollbackPlan.Read(plan.Serialize(), id, guards), "invalid");
        plan.kill[0].started = "134000000000000000";
        plan.kill[0].name = plan.target = "lsass.exe";
        Reject(() => TaskRollbackPlan.Read(plan.Serialize(), id, guards), "invalid");
    }

    private static void WithKey(Action<string> run)
    {
        string path = @"Software\PRC-TaskTests-" + Guid.NewGuid().ToString("N");
        try
        {
            using (Registry.CurrentUser.CreateSubKey(path)) { }
            run(path);
        }
        finally { Registry.CurrentUser.DeleteSubKeyTree(path, false); }
    }
    private static void Theme()
    {
        WithKey(path =>
        {
            var json = new JavaScriptSerializer();
            Assert(json.Serialize(TaskTheme.Read(Registry.CurrentUser, path)) == "{\"apps\":\"light\",\"system\":\"light\"}");
            using (var key = Registry.CurrentUser.OpenSubKey(path, true))
                key.SetValue(TaskTheme.SystemTheme, 0, RegistryValueKind.DWord);
            int notifications = 0;
            var state = TaskTheme.Change(Registry.CurrentUser, path, "toggle", () => notifications++);
            Assert(json.Serialize(state) == "{\"ok\":true,\"apps\":\"dark\",\"system\":\"dark\"}");
            TaskTheme.Change(Registry.CurrentUser, path, "toggle", () => notifications++);
            using (var key = Registry.CurrentUser.OpenSubKey(path))
                Assert(Equals(key.GetValue(TaskTheme.Apps), 1) && Equals(key.GetValue(TaskTheme.SystemTheme), 1) &&
                    key.GetValueKind(TaskTheme.Apps) == RegistryValueKind.DWord);
            Assert(notifications == 2);
        });
    }
    private static void ThemeFailure()
    {
        WithKey(path =>
        {
            using (var key = Registry.CurrentUser.OpenSubKey(path, true))
                key.SetValue(TaskTheme.SystemTheme, 0, RegistryValueKind.DWord);
            try { TaskTheme.Change(Registry.CurrentUser, path, "light", () => { throw new IOException(); }); }
            catch (IOException) { }
            using (var key = Registry.CurrentUser.OpenSubKey(path))
                Assert(key.GetValue(TaskTheme.Apps) == null && Equals(key.GetValue(TaskTheme.SystemTheme), 0));
        });
    }
}
