// Named host for the background server: it shows a clear name and icon in
// Task Manager and never blocks Windows shutdown. Compiled by build-host.ps1
// with its title and icon. The exe has no window at all, starts the real work with
// CREATE_NO_WINDOW, and keeps the whole process tree in a job object, so ending
// this one entry in Task Manager ends everything it started.
//
// Usage: <Host>.exe [--cwd DIR] [--log FILE] TARGET [ARGS...]
//   TARGET *.ps1 -> powershell.exe -NoProfile -ExecutionPolicy Bypass -File TARGET ARGS
//   anything else -> started directly.
//   --log appends the child's stdout/stderr to FILE.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;

[assembly: AssemblyTitle(HostInfo.Title)]
[assembly: AssemblyProduct(HostInfo.Title)]
[assembly: AssemblyDescription(HostInfo.Title)]
[assembly: AssemblyCompany("Private Remote Control")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: AssemblyFileVersion("1.0.0.0")]

static class TaskHost
{
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] static extern IntPtr CreateJobObject(IntPtr a, string name);
    [DllImport("kernel32.dll")] static extern bool SetInformationJobObject(IntPtr job, int cls, ref JOBOBJECT_EXTENDED_LIMIT_INFORMATION info, int len);
    [DllImport("kernel32.dll")] static extern bool AssignProcessToJobObject(IntPtr job, IntPtr proc);

    [StructLayout(LayoutKind.Sequential)] struct JOBOBJECT_BASIC_LIMIT_INFORMATION {
        public long PerProcessUserTimeLimit, PerJobUserTimeLimit; public uint LimitFlags;
        public UIntPtr MinimumWorkingSetSize, MaximumWorkingSetSize; public uint ActiveProcessLimit;
        public UIntPtr Affinity; public uint PriorityClass, SchedulingClass; }
    [StructLayout(LayoutKind.Sequential)] struct IO_COUNTERS { public ulong a, b, c, d, e, f; }
    [StructLayout(LayoutKind.Sequential)] struct JOBOBJECT_EXTENDED_LIMIT_INFORMATION {
        public JOBOBJECT_BASIC_LIMIT_INFORMATION Basic; public IO_COUNTERS Io;
        public UIntPtr ProcessMemoryLimit, JobMemoryLimit, PeakProcessMemoryUsed, PeakJobMemoryUsed; }

    static string selfLog;
    static object logLock = new object();

    static void Note(string msg) {
        try { lock (logLock) File.AppendAllText(selfLog, DateTime.Now.ToString("s") + "  " + msg + Environment.NewLine); } catch { }
    }

    static string Quote(string a) {
        if (a.Length > 0 && a.IndexOfAny(new[] { ' ', '\t', '"' }) < 0) return a;
        var sb = new StringBuilder("\"");
        int slashes = 0;
        foreach (char c in a) {
            if (c == '\\') { slashes++; continue; }
            if (c == '"') { sb.Append('\\', slashes * 2 + 1); sb.Append('"'); slashes = 0; continue; }
            sb.Append('\\', slashes); slashes = 0; sb.Append(c);
        }
        sb.Append('\\', slashes * 2); sb.Append('"');
        return sb.ToString();
    }

    static int Main(string[] argv)
    {
        string exe = Assembly.GetEntryAssembly().Location;
        selfLog = Path.ChangeExtension(exe, ".log");
        try { if (File.Exists(selfLog) && new FileInfo(selfLog).Length > 512 * 1024) File.Delete(selfLog); } catch { }

        var args = new List<string>(argv);
        string cwd = null, log = null;
        while (args.Count >= 2 && (args[0] == "--cwd" || args[0] == "--log")) {
            if (args[0] == "--cwd") cwd = args[1]; else log = args[1];
            args.RemoveRange(0, 2);
        }
        if (args.Count == 0) { Note("no target given"); return 2; }

        string target = args[0];
        args.RemoveAt(0);
        string file, line;
        if (target.EndsWith(".ps1", StringComparison.OrdinalIgnoreCase)) {
            file = Path.Combine(Environment.SystemDirectory, @"WindowsPowerShell\v1.0\powershell.exe");
            var all = new List<string> { "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", target };
            all.AddRange(args);
            line = string.Join(" ", all.ConvertAll(Quote).ToArray());
            if (cwd == null) cwd = Path.GetDirectoryName(target);
        } else {
            file = target;
            line = string.Join(" ", args.ConvertAll(Quote).ToArray());
        }

        var psi = new ProcessStartInfo(file, line) {
            UseShellExecute = false, CreateNoWindow = true, WindowStyle = ProcessWindowStyle.Hidden,
            WorkingDirectory = cwd ?? Environment.CurrentDirectory };
        StreamWriter sink = null;
        if (log != null) {
            Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(log)));
            sink = new StreamWriter(new FileStream(log, FileMode.Append, FileAccess.Write, FileShare.ReadWrite), new UTF8Encoding(false)) { AutoFlush = true };
            psi.RedirectStandardOutput = true; psi.RedirectStandardError = true;
            psi.StandardOutputEncoding = Encoding.UTF8; psi.StandardErrorEncoding = Encoding.UTF8;
        }

        // Everything the child starts stays in this job and dies with this host.
        IntPtr job = CreateJobObject(IntPtr.Zero, null);
        var info = new JOBOBJECT_EXTENDED_LIMIT_INFORMATION();
        info.Basic.LimitFlags = 0x2000; // JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
        SetInformationJobObject(job, 9, ref info, Marshal.SizeOf(typeof(JOBOBJECT_EXTENDED_LIMIT_INFORMATION)));

        Process p;
        try { p = Process.Start(psi); }
        catch (Exception e) { Note("start failed: " + file + " " + line + " -> " + e.Message); return 3; }
        AssignProcessToJobObject(job, p.Handle);

        if (sink != null) {
            DataReceivedEventHandler h = (s, e) => { if (e.Data != null) lock (sink) sink.WriteLine(e.Data); };
            p.OutputDataReceived += h; p.ErrorDataReceived += h;
            p.BeginOutputReadLine(); p.BeginErrorReadLine();
        }
        p.WaitForExit();
        int code = p.ExitCode;
        if (sink != null) { lock (sink) sink.Dispose(); }
        if (code != 0) Note("exit " + code + ": " + Path.GetFileName(file) + " " + line);
        return code;
    }
}
