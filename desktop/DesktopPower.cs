using System;
using System.ComponentModel;
using System.Linq;
using System.Net;
using System.Net.NetworkInformation;
using System.Runtime.InteropServices;
using System.Threading;
using Microsoft.Win32.SafeHandles;

internal sealed class DesktopPower : IDisposable
{
    private enum RequestType { SystemRequired = 1, ExecutionRequired = 3 }

    [StructLayout(LayoutKind.Sequential)]
    private struct ReasonContext
    {
        public uint Version;
        public uint Flags;
        public IntPtr SimpleReason;
        // The detailed form of the union also contains two ULONGs and a pointer.
        public uint ReasonId;
        public uint StringCount;
        public IntPtr Strings;
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern SafeWaitHandle PowerCreateRequest(ref ReasonContext context);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool PowerSetRequest(SafeWaitHandle request, RequestType type);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool PowerClearRequest(SafeWaitHandle request, RequestType type);

    private readonly SafeWaitHandle request;
    private bool systemRequired;
    private bool executionRequired;

    private DesktopPower(SafeWaitHandle request)
    {
        this.request = request;
    }

    internal static DesktopPower Acquire(string reason)
    {
        var context = new ReasonContext { Flags = 1, SimpleReason = Marshal.StringToHGlobalUni(reason) };
        SafeWaitHandle handle;
        try
        {
            handle = PowerCreateRequest(ref context);
            if (handle.IsInvalid)
            {
                var error = new Win32Exception();
                handle.Dispose();
                throw error;
            }
        }
        finally { Marshal.FreeHGlobal(context.SimpleReason); }

        var activity = new DesktopPower(handle);
        try
        {
            activity.systemRequired = PowerSetRequest(handle, RequestType.SystemRequired);
            if (!activity.systemRequired) throw new Win32Exception();
            activity.executionRequired = PowerSetRequest(handle, RequestType.ExecutionRequired);
            if (!activity.executionRequired) throw new Win32Exception();
            return activity;
        }
        catch
        {
            activity.Dispose();
            throw;
        }
    }

    public void Dispose()
    {
        if (request.IsClosed) return;
        if (executionRequired) PowerClearRequest(request, RequestType.ExecutionRequired);
        if (systemRequired) PowerClearRequest(request, RequestType.SystemRequired);
        request.Dispose();
    }

    internal static int WatchWindowsSignIn(string address, string portText)
    {
        var stopped = new ManualResetEvent(false);
        // The parent owns stdin. EOF also covers an unexpected Node exit.
        new Thread(() => {
            try { Console.OpenStandardInput().ReadByte(); }
            catch (System.IO.IOException) { }
            finally { stopped.Set(); }
        }) { IsBackground = true }.Start();
        return WatchWindowsSignIn(address, portText, stopped);
    }

    internal static bool TryParseEndpoint(string address, string portText, out IPAddress addressValue, out int port)
    {
        port = 0;
        return IPAddress.TryParse(address, out addressValue) && IsTailscaleIPv4(addressValue) &&
            Int32.TryParse(portText, System.Globalization.NumberStyles.None, System.Globalization.CultureInfo.InvariantCulture,
                out port) && port >= 1 && port <= 65535;
    }

    internal static int WatchWindowsSignIn(string address, string portText, WaitHandle stopped)
    {
        IPAddress addressValue;
        int port;
        if (!TryParseEndpoint(address, portText, out addressValue, out port)) return 4;
        addressValue = UnmapIPv4(addressValue);

        var network = IPGlobalProperties.GetIPGlobalProperties();
        DesktopPower power = null;
        try
        {
            while (!stopped.WaitOne(0))
            {
                bool connected = network.GetActiveTcpConnections().Any(connection =>
                    connection.State == TcpState.Established && connection.LocalEndPoint.Port == port &&
                    addressValue.Equals(UnmapIPv4(connection.LocalEndPoint.Address)) &&
                    IsTailscaleIPv4(connection.RemoteEndPoint.Address));
                if (connected && power == null)
                    power = Acquire("Private Remote Control: Windows Remote Desktop connection");
                else if (!connected && power != null)
                {
                    power.Dispose();
                    power = null;
                }
                stopped.WaitOne(500);
            }
            return 0;
        }
        finally
        {
            if (power != null) power.Dispose();
        }
    }

    private static bool IsTailscaleIPv4(IPAddress address)
    {
        byte[] octets = UnmapIPv4(address).GetAddressBytes();
        return octets.Length == 4 && octets[0] == 100 && octets[1] >= 64 && octets[1] <= 127;
    }

    private static IPAddress UnmapIPv4(IPAddress address)
    {
        return address.IsIPv4MappedToIPv6 ? address.MapToIPv4() : address;
    }
}
