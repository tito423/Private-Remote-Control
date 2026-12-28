using System;
using System.ComponentModel;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using Microsoft.Win32.SafeHandles;

internal sealed class ServerNodeProcess : WaitHandle
{
    private readonly SafeFileHandle job;
    private readonly SafeFileHandle stdinWriter;

    private ServerNodeProcess(SafeFileHandle job, SafeFileHandle stdinWriter, IntPtr process)
    {
        this.job = job;
        this.stdinWriter = stdinWriter;
        SafeWaitHandle = new SafeWaitHandle(process, true);
    }

    internal void RequestStop() { stdinWriter.Dispose(); }

    internal uint ExitCode
    {
        get { uint code; Check(GetExitCodeProcess(SafeWaitHandle, out code)); return code; }
    }

    protected override void Dispose(bool explicitDisposing)
    {
        if (explicitDisposing)
        {
            stdinWriter.Dispose();
            job.Dispose();
        }
        base.Dispose(explicitDisposing);
    }

    internal static ServerNodeProcess Start(ServerServiceOptions options, string frontend, string backend)
    {
        string node = Path.Combine(options.Root, "node.exe");
        string entry = Path.Combine(options.Root, "app", "server.mjs");
        SafeFileHandle reader, writer;
        var attrs = new SecurityAttributes { Size = Marshal.SizeOf(typeof(SecurityAttributes)), Inherit = 1 };
        Check(CreatePipe(out reader, out writer, ref attrs, 0));
        var job = CreateJobObject(IntPtr.Zero, null);
        try
        {
            using (reader)
            using (var nul = CreateFile("NUL", 0x40000000, 3, ref attrs, 3, 0, IntPtr.Zero))
            {
                Check(!job.IsInvalid && !nul.IsInvalid && SetHandleInformation(writer, 1, 0));
                var limits = new JobLimits { Basic = new BasicLimits { Flags = 0x2000 } }; // KILL_ON_JOB_CLOSE
                Check(SetInformationJobObject(job, 9, ref limits, Marshal.SizeOf(typeof(JobLimits))));

                var startup = new StartupInfoEx
                {
                    Startup = new StartupInfo
                    {
                        Size = Marshal.SizeOf(typeof(StartupInfoEx)), Flags = 0x100,
                        Input = reader.DangerousGetHandle(), Output = nul.DangerousGetHandle(), Error = nul.DangerousGetHandle(),
                    },
                };
                // Use Windows' atomic job assignment and inherit only the I/O
                // handles. The job handle and the stdin writer stay in the host.
                using (var attributes = new ProcessAttributes(new[] { startup.Startup.Input, startup.Startup.Output },
                    job.DangerousGetHandle()))
                {
                    startup.Attributes = attributes.Handle;
                    ProcessInfo process;
                    var command = new StringBuilder(Quote(node) + " " + Quote(entry) + " --service " + Quote(options.Configuration));
                    var environment = BuildEnvironment(options, frontend, backend);
                    var pinned = GCHandle.Alloc(environment, GCHandleType.Pinned);
                    try
                    {
                        const uint extendedStartup = 0x00080000, noWindow = 0x08000000, unicodeEnvironment = 0x400;
                        Check(CreateProcess(node, command, IntPtr.Zero, IntPtr.Zero, true, extendedStartup | noWindow | unicodeEnvironment,
                            pinned.AddrOfPinnedObject(), Path.GetDirectoryName(entry), ref startup, out process));
                    }
                    finally { pinned.Free(); }
                    using (var thread = new SafeFileHandle(process.Thread, true))
                        return new ServerNodeProcess(job, writer, process.Process);
                }
            }
        }
        catch
        {
            writer.Dispose();
            job.Dispose();
            throw;
        }
    }

    private static string BuildEnvironment(ServerServiceOptions options, string frontend, string backend)
    {
        string system = Environment.GetFolderPath(Environment.SpecialFolder.System);
        string windows = Path.GetDirectoryName(system);
        string programData = Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData);
        string programFiles = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles);
        // A narrow allowlist prevents inherited NODE_OPTIONS, user PATH, or provider overrides.
        return String.Join("\0", new[]
        {
            "PATH=" + system + ";" + Path.Combine(programFiles, "Tailscale"),
            "PRC_ADMIN_BACKEND=" + backend, "PRC_ADMIN_FRONTEND=" + frontend,
            "PRC_SERVICE_DATA=" + options.Data, "PRC_SERVICE_OWNER=" + options.Owner.Value, "PRC_SERVICE_ROOT=" + options.Root,
            "ProgramData=" + programData, "ProgramFiles=" + programFiles,
            "SystemRoot=" + windows, "TEMP=" + Path.Combine(options.Data, "temp"),
            "TMP=" + Path.Combine(options.Data, "temp"), "WINDIR=" + windows,
        }) + "\0\0";
    }

    internal static string Quote(string argument) { return "\"" + ServerServiceOptions.CanonicalPath(argument) + "\""; }

    private static void Check(bool success)
    {
        if (!success) throw new Win32Exception(Marshal.GetLastWin32Error());
    }

    private sealed class ProcessAttributes : IDisposable
    {
        internal readonly IntPtr Handle;
        private readonly GCHandle handles, jobs;

        internal ProcessAttributes(IntPtr[] inherited, IntPtr job)
        {
            IntPtr size = IntPtr.Zero;
            InitializeProcThreadAttributeList(IntPtr.Zero, 2, 0, ref size);
            Handle = Marshal.AllocHGlobal(size);
            if (!InitializeProcThreadAttributeList(Handle, 2, 0, ref size))
            {
                int error = Marshal.GetLastWin32Error();
                Marshal.FreeHGlobal(Handle);
                throw new Win32Exception(error);
            }
            handles = GCHandle.Alloc(inherited, GCHandleType.Pinned);
            jobs = GCHandle.Alloc(new[] { job }, GCHandleType.Pinned);
            try
            {
                Check(UpdateProcThreadAttribute(Handle, 0, (IntPtr)0x20002, handles.AddrOfPinnedObject(),
                    (IntPtr)(inherited.Length * IntPtr.Size), IntPtr.Zero, IntPtr.Zero));
                Check(UpdateProcThreadAttribute(Handle, 0, (IntPtr)0x2000D, jobs.AddrOfPinnedObject(),
                    (IntPtr)IntPtr.Size, IntPtr.Zero, IntPtr.Zero));
            }
            catch { Dispose(); throw; }
        }

        public void Dispose()
        {
            DeleteProcThreadAttributeList(Handle);
            Marshal.FreeHGlobal(Handle);
            jobs.Free();
            handles.Free();
        }
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct SecurityAttributes { internal int Size; internal IntPtr Descriptor; internal int Inherit; }

    [StructLayout(LayoutKind.Sequential)]
    private struct BasicLimits
    {
        internal long ProcessTime, JobTime;
        internal uint Flags;
        internal UIntPtr MinWorkingSet, MaxWorkingSet;
        internal uint MaxProcessCount;
        internal UIntPtr Affinity;
        internal uint Priority, SchedulingClass;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct JobLimits
    {
        internal BasicLimits Basic;
        internal ulong ReadOperations, WriteOperations, OtherOperations, ReadBytes, WriteBytes, OtherBytes;
        internal UIntPtr ProcessMemoryLimit, JobMemoryLimit, PeakProcessMemory, PeakJobMemory;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct StartupInfo
    {
        internal int Size;
        internal string Reserved, Desktop, Title;
        internal int X, Y, XSize, YSize, XChars, YChars, Fill, Flags;
        internal short Show, ReservedCount;
        internal IntPtr ReservedData, Input, Output, Error;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct StartupInfoEx { internal StartupInfo Startup; internal IntPtr Attributes; }

    [StructLayout(LayoutKind.Sequential)]
    private struct ProcessInfo { internal IntPtr Process, Thread; internal uint ProcessId, ThreadId; }

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool CreatePipe(out SafeFileHandle reader, out SafeFileHandle writer, ref SecurityAttributes attrs, uint size);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool SetHandleInformation(SafeFileHandle handle, uint mask, uint flags);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern SafeFileHandle CreateFile(string name, uint access, uint share, ref SecurityAttributes attrs,
        uint create, uint flags, IntPtr template);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern SafeFileHandle CreateJobObject(IntPtr attrs, string name);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool SetInformationJobObject(SafeFileHandle job, int kind, ref JobLimits limits, int length);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool InitializeProcThreadAttributeList(IntPtr list, int count, int flags, ref IntPtr size);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool UpdateProcThreadAttribute(IntPtr list, int flags, IntPtr attribute, IntPtr value, IntPtr size,
        IntPtr previous, IntPtr returned);
    [DllImport("kernel32.dll")]
    private static extern void DeleteProcThreadAttributeList(IntPtr list);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool CreateProcess(string application, StringBuilder command, IntPtr processAttrs, IntPtr threadAttrs,
        bool inherit, uint flags, IntPtr environment, string directory, ref StartupInfoEx startup, out ProcessInfo info);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool GetExitCodeProcess(SafeWaitHandle process, out uint code);
}
