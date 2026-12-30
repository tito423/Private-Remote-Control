using System;
using System.ComponentModel;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Security;
using System.Text;
using System.Web.Script.Serialization;

internal static class TaskOperations
{
    internal static void Write(string command, Stream stream, int length, TextWriter output,
        string install = null, int serverPid = 0, string device = "")
    {
        var json = new JavaScriptSerializer { MaxJsonLength = TaskRules.OutputLimit, RecursionLimit = 24 };
        object result;
        try
        {
            var input = TaskRules.HasInput(command) ? ReadInput(json, stream, length) : null;
            result = TaskRules.IsOwnerCommand(command) ? TaskOwner.Run(command, input) :
                RunMachine(command, input, install, serverPid, device);
        }
        catch (TaskOperationException error) { result = new { category = error.Category }; }
        catch (Win32Exception error) { result = new { category = NativeError(error.NativeErrorCode) }; }
        catch (COMException error) { result = new { category = NativeError(error.ErrorCode & 0xffff) }; }
        catch (UnauthorizedAccessException) { result = new { category = "denied" }; }
        catch (SecurityException) { result = new { category = "denied" }; }
        catch (Exception) { result = new { category = "unavailable" }; }
        output.WriteLine(json.Serialize(result));
    }

    private static TaskRules.Input ReadInput(JavaScriptSerializer json, Stream stream, int length)
    {
        var bytes = new byte[TaskRules.InputLimit + 1];
        int count = 0, read, wanted = length < 0 ? bytes.Length : length;
        if (wanted < 1 || wanted > bytes.Length) throw new TaskOperationException("invalid");
        while (count < wanted && (read = stream.Read(bytes, count, wanted - count)) != 0) count += read;
        if (count > TaskRules.InputLimit) throw new TaskOperationException("body-limit");
        if (length >= 0 && count != length) throw new TaskOperationException("invalid");
        try { return new TaskRules.Input(json.DeserializeObject(new UTF8Encoding(false, true).GetString(bytes, 0, count))
            as System.Collections.Generic.IDictionary<string, object>); }
        catch (ArgumentException) { throw new TaskOperationException("invalid"); }
        catch (InvalidOperationException) { throw new TaskOperationException("invalid"); }
    }

    private static object RunMachine(string command, TaskRules.Input input, string install, int serverPid, string device)
    {
        switch (command)
        {
            case "task-performance": return TaskPerformance.Read();
            case "task-rollback-get": return TaskRollback.List();
            case "task-rollback-set": return TaskRollback.Change(input, device);
            case "task-startup-machine-set":
                return TaskOwner.SetStartup(input.Line("id", TaskRules.InputLimit), input.Flag("enabled"), true);
        }
        using (var scm = new TaskServices())
        {
            switch (command)
            {
                case "task-kill": case "task-priority":
                    return TaskProcesses.Change(command, input, scm, install, serverPid, device);
                case "task-processes":
                    return TaskProcesses.List(scm.Snapshot(install), install, serverPid);
                case "task-services-get":
                    var snapshot = scm.Snapshot(install);
                    return new { services = snapshot.Services.Values.Where(service => !service.Driver)
                        .OrderBy(service => service.DisplayName, StringComparer.CurrentCultureIgnoreCase)
                        .Select(service => new { name = service.Name, displayName = service.DisplayName, status = service.Status,
                            startType = service.StartType, canStop = service.CanStop, guard = snapshot.StopGuard(service) }).ToArray() };
                case "task-services-set":
                    return ChangeService(scm, input, install, device);
                default: throw new TaskOperationException("invalid");
            }
        }
    }

    private static object ChangeService(TaskServices scm, TaskRules.Input input, string install, string device)
    {
        string name = input.Line("name", 256), action = input.Choice("action", "start", "stop", "restart");
        input.Confirm();
        var guards = scm.Snapshot(install);
        TaskRules.Service row;
        if (!guards.Services.TryGetValue(name, out row) || row.Driver) throw new TaskOperationException("not-found");
        if (action == "stop")
        {
            TaskRollback.RequireKnownSafety(guards);
            if (guards.StopProtected.Contains(row.Name)) throw new TaskOperationException("safety-protected");
            if (!row.CanStop) throw new TaskOperationException("cannot-stop");
            TaskRules.RequireRisk(guards.StopGuard(row), input.Flag("acceptRisk", true));
        }
        if (row.Own && action != "start")
        {
            var handoff = TaskRollback.Arm(guards, device, "task-services-" + action, row.Name,
                ownService: row.Name, ownAction: action);
            return new { ok = true, rollbackId = handoff.Id, rollbackAt = handoff.At };
        }
        var rollback = action == "stop" && guards.ConnectionSet.Contains(row.Name) ?
            TaskRollback.Arm(guards, device, "task-services-stop", row.Name) : null;
        scm.Change(row.Name, action);
        return rollback == null ? (object)new { ok = true } : new { ok = true, rollbackId = rollback.Id, rollbackAt = rollback.At };
    }

    private static string NativeError(int code)
    {
        switch (code)
        {
            case 2: case 3: case 1060: case 1168: return "not-found";
            case 5: case 740: case 1314: return "denied";
            case 1051: case 1052: case 1061: return "cannot-stop";
            case 1223: return "cancelled";
            default: return "unavailable";
        }
    }

    internal static int RunDirect(string[] args, Func<bool> ownerAvailable)
    {
        string command = args[0];
        bool owner = TaskRules.IsOwnerCommand(command);
        int serverPid = 0;
        if (owner && args.Length != 1) return 4;
        if (!owner && (args.Length != 4 || !Int32.TryParse(args[2], NumberStyles.None, CultureInfo.InvariantCulture,
            out serverPid) || serverPid <= 0)) return 4;
        if (owner && (TaskRollback.IsSystem() || !ownerAvailable())) return 3;
        using (var input = Console.OpenStandardInput())
            Write(command, input, -1, Console.Out, owner ? null : args[1], serverPid, owner ? "" : args[3]);
        return 0;
    }
}
