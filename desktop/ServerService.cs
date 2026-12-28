using System;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Security.AccessControl;
using System.Security.Principal;
using System.ServiceProcess;
using System.Threading;

internal sealed class ServerService : ServiceBase
{
    internal const string Name = "PrivateRemoteControlServer";
    private readonly ServerServiceOptions options;
    private readonly ManualResetEvent stopping = new ManualResetEvent(false);
    private Thread supervisor;
    private readonly ServiceLog log;

    private ServerService(ServerServiceOptions options)
    {
        this.options = options;
        ServiceName = Name;
        CanStop = true;
        CanShutdown = true;
        AutoLog = false;
        log = new ServiceLog(Path.Combine(options.Data, "logs"));
    }

    internal static int Main(string[] args)
    {
        try
        {
            ServerServiceOptions options = ServerServiceOptions.Parse(args,
                Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
                Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData));
            options.ValidateInstallation();
            if (options.DryRun)
            {
                Console.WriteLine("Validated configuration, protected installation, and service paths.");
                return 0;
            }
            using (var identity = WindowsIdentity.GetCurrent())
                if (!identity.IsSystem) throw new InvalidOperationException("The service requires LocalSystem.");
            using (var service = new ServerService(options)) Run(service);
            return 0;
        }
        catch (Exception error)
        {
            // Only fixed diagnostics and the numeric status leave the service.
            Console.Error.WriteLine("Server service validation or startup failed ({0}, 0x{1:X8}).",
                error.GetType().Name, error.HResult);
            return 1;
        }
    }

    protected override void OnStart(string[] args)
    {
        supervisor = new Thread(Supervise) { IsBackground = true, Name = "PRC Node supervisor" };
        supervisor.Start();
    }

    protected override void OnStop() { StopChild(8000); }

    protected override void OnShutdown() { StopChild(3500); }

    private void StopChild(int milliseconds)
    {
        stopping.Set();
        if (supervisor != null) supervisor.Join(milliseconds);
    }

    private void Supervise()
    {
        try
        {
            var acl = new MutexSecurity();
            foreach (WellKnownSidType sid in new[] { WellKnownSidType.LocalSystemSid, WellKnownSidType.BuiltinAdministratorsSid })
                acl.AddAccessRule(new MutexAccessRule(new SecurityIdentifier(sid, null), MutexRights.FullControl, AccessControlType.Allow));
            bool created;
            using (var mutex = new Mutex(false, @"Global\PrivateRemoteControlServer", out created, acl))
            {
                try { if (!mutex.WaitOne(0)) { Environment.Exit(1); return; } }
                catch (AbandonedMutexException) { }
                try { RunChildren(); }
                finally { mutex.ReleaseMutex(); }
            }
        }
        catch (Exception error)
        {
            log.Write("Supervisor failed: 0x" + error.HResult.ToString("X8", CultureInfo.InvariantCulture));
            if (!stopping.WaitOne(0)) Environment.Exit(1);
        }
    }

    private void RunChildren()
    {
        int delay = 0;
        while (!stopping.WaitOne(0))
        {
            Stopwatch uptime = null;
            try
            {
                using (var proxy = new ServerAdminPipe(options.Owner))
                using (var node = ServerNodeProcess.Start(options, proxy.Frontend, proxy.Backend))
                {
                    uptime = Stopwatch.StartNew();
                    log.Write("Node server started.");
                    if (WaitHandle.WaitAny(new WaitHandle[] { stopping, node }) == 0)
                    {
                        node.RequestStop();
                        log.Write(node.WaitOne(2400) ? "Node server stopped." : "Node stop deadline reached; closing its job.");
                        return;
                    }
                    log.Write("Node exited with code " + node.ExitCode.ToString(CultureInfo.InvariantCulture) + ".");
                }
            }
            catch (Exception error)
            {
                log.Write("Could not launch Node: 0x" + error.HResult.ToString("X8", CultureInfo.InvariantCulture));
            }
            delay = ServerServiceOptions.NextDelay(delay, uptime == null ? TimeSpan.Zero : uptime.Elapsed);
            if (stopping.WaitOne(delay)) return;
        }
    }

    private sealed class ServiceLog
    {
        private const int MaxBytes = 5 * 1024 * 1024;
        private readonly string directory;

        internal ServiceLog(string directory) { this.directory = directory; }

        internal void Write(string message)
        {
            try
            {
                DateTime now = DateTime.Now;
                string file = Path.Combine(directory, "server-service-" + now.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture) + ".log");
                var info = new FileInfo(file);
                if (info.Exists && info.Length >= MaxBytes - 256)
                {
                    string previous = file + ".previous";
                    if (File.Exists(previous)) File.Replace(file, previous, null);
                    else File.Move(file, previous);
                }
                File.AppendAllText(file, now.ToString("O", CultureInfo.InvariantCulture) + " " + message + Environment.NewLine);
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }
    }
}
