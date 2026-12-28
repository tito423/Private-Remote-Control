using System;
using System.ComponentModel;
using System.IO;
using System.IO.Pipes;
using System.Runtime.InteropServices;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Win32.SafeHandles;

// Node/libuv creates its own SYSTEM pipe. This local-only front end grants
// access to the installed owner's SID while preserving HTTP's per-launch secret.
internal sealed class ServerAdminPipe : IDisposable
{
    private const int Instances = 8;
    private const string Prefix = "PrivateRemoteControl-Admin-";
    private readonly NamedPipeServerStream[] listeners = new NamedPipeServerStream[Instances];
    private readonly CancellationTokenSource stopping = new CancellationTokenSource();
    private readonly Task[] relays = new Task[Instances];
    internal readonly string Frontend = "prc-" + Guid.NewGuid().ToString("N");
    internal readonly string Backend = "prc-" + Guid.NewGuid().ToString("N");

    internal ServerAdminPipe(SecurityIdentifier owner)
    {
        var system = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);
        var security = new PipeSecurity();
        security.SetOwner(system);
        security.SetAccessRuleProtection(true, false);
        security.AddAccessRule(new PipeAccessRule(system, PipeAccessRights.FullControl, AccessControlType.Allow));
        security.AddAccessRule(new PipeAccessRule(owner, (PipeAccessRights)0x12019B, AccessControlType.Allow));
        var descriptor = GCHandle.Alloc(security.GetSecurityDescriptorBinaryForm(), GCHandleType.Pinned);
        try
        {
            var attrs = new SecurityAttributes
            {
                Size = Marshal.SizeOf(typeof(SecurityAttributes)), Descriptor = descriptor.AddrOfPinnedObject(),
            };
            for (int i = 0; i < listeners.Length; i++)
            {
                const uint duplex = 3, overlapped = 0x40000000, first = 0x00080000, rejectRemote = 8;
                var handle = CreateNamedPipe(@"\\.\pipe\" + Prefix + Frontend, duplex | overlapped | (i == 0 ? first : 0),
                    rejectRemote, Instances, 65536, 65536, 0, ref attrs);
                if (handle.IsInvalid)
                {
                    int error = Marshal.GetLastWin32Error();
                    handle.Dispose();
                    throw new Win32Exception(error);
                }
                try { listeners[i] = new NamedPipeServerStream(PipeDirection.InOut, true, false, handle); }
                catch { handle.Dispose(); throw; }
                relays[i] = RelayConnections(listeners[i], stopping.Token);
            }
        }
        catch { Dispose(); throw; }
        finally { descriptor.Free(); }
    }

    private async Task RelayConnections(NamedPipeServerStream front, CancellationToken stop)
    {
        while (!stop.IsCancellationRequested)
        {
            try
            {
                await front.WaitForConnectionAsync(stop).ConfigureAwait(false);
                using (var backend = new NamedPipeClientStream(".", Prefix + Backend, PipeDirection.InOut,
                    PipeOptions.Asynchronous, TokenImpersonationLevel.Anonymous))
                using (stop.Register(backend.Dispose))
                {
                    backend.Connect(1000);
                    Task input = front.CopyToAsync(backend, 16384, stop);
                    Task output = backend.CopyToAsync(front, 16384, stop);
                    await Task.WhenAny(input, output).ConfigureAwait(false);
                    // Cancel the other direction before reusing this listener.
                    backend.Dispose();
                    CancelIoEx(front.SafePipeHandle, IntPtr.Zero);
                    await Task.WhenAll(input, output).ConfigureAwait(false);
                }
            }
            catch (IOException) { }
            catch (TimeoutException) { }
            catch (OperationCanceledException) { }
            catch (ObjectDisposedException) { }
            finally
            {
                if (!stop.IsCancellationRequested)
                    try { front.Disconnect(); }
                    catch (InvalidOperationException) { }
                    catch (IOException) { }
            }
        }
    }

    public void Dispose()
    {
        stopping.Cancel();
        foreach (var listener in listeners)
            if (listener != null) listener.Dispose();
        for (int i = 0; i < relays.Length; i++)
            if (relays[i] != null)
                try { relays[i].Wait(50); }
                catch (AggregateException) { }
        stopping.Dispose();
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct SecurityAttributes
    {
        internal int Size;
        internal IntPtr Descriptor;
        internal int Inherit;
    }

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern SafePipeHandle CreateNamedPipe(string name, uint flags, uint mode, uint instances,
        uint outputBuffer, uint inputBuffer, uint timeout, ref SecurityAttributes security);

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool CancelIoEx(SafePipeHandle handle, IntPtr overlapped);
}
