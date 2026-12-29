using System;
using System.Collections.Generic;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;

// Phone microphone -> laptop microphone (owner request 2026-11-30).
// stdin carries raw PCM 16 kHz mono s16le from the trusted phone. It is played into the
// VB-Audio Virtual Cable ("CABLE Input"), whose recording side "CABLE Output" is made the
// Windows default microphone for the duration, then the previous default is restored.
internal static class PhoneMic
{
    private const int Rate = 16000, Channels = 1, Bits = 16;
    private static readonly string RestoreFile = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "PrivateRemoteControl", "mic-restore.txt");

    internal static int Run(Func<byte[], int, int, int> read, Func<bool> inputAllowed = null, Action started = null)
    {
        string cableOut = AudioEndpoints.Find(1, "CABLE Output");
        int device = WaveOutDevice("CABLE Input");
        if (cableOut == null || device < 0) { Console.Error.WriteLine("virtual-cable-missing"); return 5; }
        if (inputAllowed != null && !inputAllowed()) return 3;

        if (Restore() != 0) return 6;
        string previous = AudioEndpoints.DefaultId(1);
        if (previous != null && previous != cableOut)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(RestoreFile));
            File.WriteAllText(RestoreFile, previous, Encoding.UTF8);
        }
        int result, restored;
        try
        {
            if (inputAllowed != null && !inputAllowed()) return 3;
            AudioEndpoints.SetDefault(cableOut);
            result = Play(device, read, inputAllowed, started);
        }
        finally { restored = Restore(); }
        return result == 0 && restored != 0 ? 6 : result;
    }

    // Also run by the server at start, in case a previous mic session was killed.
    internal static int Restore()
    {
        try
        {
            if (!File.Exists(RestoreFile)) return 0;
            string id = File.ReadAllText(RestoreFile, Encoding.UTF8).Trim();
            if (id.Length > 0 && AudioEndpoints.Exists(1, id)) AudioEndpoints.SetDefault(id);
            File.Delete(RestoreFile);
        }
        catch (Exception) { return 1; }
        return 0;
    }

    private static int Play(int device, Func<byte[], int, int, int> read, Func<bool> inputAllowed, Action started)
    {
        var format = new WaveFormat {
            tag = 1, channels = Channels, rate = Rate, bits = Bits,
            align = (short)(Channels * Bits / 8), bytesPerSecond = Rate * Channels * Bits / 8, extra = 0,
        };
        IntPtr handle;
        if (waveOutOpen(out handle, (uint)device, ref format, IntPtr.Zero, IntPtr.Zero, 0) != 0) return 6;
        const int Slots = 8, Size = 1600 * 2; // 100 ms per buffer
        var headers = new IntPtr[Slots];
        var data = new IntPtr[Slots];
        int headerSize = Marshal.SizeOf(typeof(WaveHeader));
        try
        {
            for (int i = 0; i < Slots; i++)
            {
                data[i] = Marshal.AllocHGlobal(Size);
                headers[i] = Marshal.AllocHGlobal(headerSize);
                Marshal.StructureToPtr(new WaveHeader { data = data[i], length = Size, flags = 1 /* DONE */ }, headers[i], false);
            }
            var chunk = new byte[Size];
            int slot = 0;
            if (started != null) started();
            while (inputAllowed == null || inputAllowed())
            {
                int filled = 0;
                while (filled < Size)
                {
                    int count = read(chunk, filled, Size - filled);
                    if (count <= 0) break;
                    filled += count;
                }
                if (filled == 0) break;
                filled -= filled % 2;
                // Wait for this slot to be free (played).
                while ((((WaveHeader)Marshal.PtrToStructure(headers[slot], typeof(WaveHeader))).flags & 1) == 0) Thread.Sleep(5);
                if (inputAllowed != null && !inputAllowed()) return 3;
                waveOutUnprepareHeader(handle, headers[slot], headerSize);
                Marshal.Copy(chunk, 0, data[slot], filled);
                Marshal.StructureToPtr(new WaveHeader { data = data[slot], length = filled }, headers[slot], false);
                waveOutPrepareHeader(handle, headers[slot], headerSize);
                waveOutWrite(handle, headers[slot], headerSize);
                slot = (slot + 1) % Slots;
                if (filled < Size) break;
            }
            Thread.Sleep(300);
            return 0;
        }
        finally
        {
            waveOutReset(handle);
            for (int i = 0; i < Slots; i++)
            {
                if (headers[i] != IntPtr.Zero) { waveOutUnprepareHeader(handle, headers[i], headerSize); Marshal.FreeHGlobal(headers[i]); }
                if (data[i] != IntPtr.Zero) Marshal.FreeHGlobal(data[i]);
            }
            waveOutClose(handle);
        }
    }

    private static int WaveOutDevice(string prefix)
    {
        uint count = waveOutGetNumDevs();
        for (uint i = 0; i < count; i++)
        {
            WaveOutCaps caps;
            if (waveOutGetDevCaps((UIntPtr)i, out caps, (uint)Marshal.SizeOf(typeof(WaveOutCaps))) == 0 &&
                caps.name.StartsWith(prefix, StringComparison.OrdinalIgnoreCase)) return (int)i;
        }
        return -1;
    }

    [StructLayout(LayoutKind.Sequential, Pack = 2)]
    private struct WaveFormat { public short tag, channels; public int rate, bytesPerSecond; public short align, bits, extra; }
    [StructLayout(LayoutKind.Sequential)]
    private struct WaveHeader { public IntPtr data; public int length, recorded; public IntPtr user; public int flags, loops; public IntPtr next, reserved; }
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct WaveOutCaps
    {
        public short manufacturer, product; public int driverVersion;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string name;
        public int formats; public short channels, reserved; public int support;
    }
    [DllImport("winmm.dll")] private static extern uint waveOutGetNumDevs();
    [DllImport("winmm.dll", CharSet = CharSet.Unicode)] private static extern int waveOutGetDevCaps(UIntPtr id, out WaveOutCaps caps, uint size);
    [DllImport("winmm.dll")] private static extern int waveOutOpen(out IntPtr handle, uint device, ref WaveFormat format, IntPtr callback, IntPtr instance, int flags);
    [DllImport("winmm.dll")] private static extern int waveOutPrepareHeader(IntPtr handle, IntPtr header, int size);
    [DllImport("winmm.dll")] private static extern int waveOutUnprepareHeader(IntPtr handle, IntPtr header, int size);
    [DllImport("winmm.dll")] private static extern int waveOutWrite(IntPtr handle, IntPtr header, int size);
    [DllImport("winmm.dll")] private static extern int waveOutReset(IntPtr handle);
    [DllImport("winmm.dll")] private static extern int waveOutClose(IntPtr handle);
}

// Default audio endpoint control (IPolicyConfig, as the Windows sound panel uses).
internal static class AudioEndpoints
{
    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] private class MMDeviceEnumeratorCom {}
    [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IMMDeviceEnumerator
    {
        int EnumAudioEndpoints(int flow, int mask, out IMMDeviceCollection devices);
        int GetDefaultAudioEndpoint(int flow, int role, out IMMDevice device);
    }
    [Guid("0BD7A1BE-7A1A-44DB-8397-CC5392387B5E"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IMMDeviceCollection { int GetCount(out int count); int Item(int index, out IMMDevice device); }
    [Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IMMDevice
    {
        int Activate(ref Guid iid, int context, IntPtr parameters, out IntPtr result);
        int OpenPropertyStore(int access, out IPropertyStore store);
        int GetId([MarshalAs(UnmanagedType.LPWStr)] out string id);
    }
    [Guid("886d8eeb-8cf2-4446-8d02-cdba1dbdcf99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IPropertyStore { int GetCount(out int c); int GetAt(int i, out PropertyKey k); int GetValue(ref PropertyKey k, out PropVariant v); }
    [StructLayout(LayoutKind.Sequential)] private struct PropertyKey { public Guid fmtid; public int pid; }
    [StructLayout(LayoutKind.Explicit)] private struct PropVariant { [FieldOffset(0)] public short vt; [FieldOffset(8)] public IntPtr p; }
    [ComImport, Guid("870af99c-171d-4f9e-af0d-e63df40c2bc9")] private class PolicyConfigCom {}
    [Guid("f8679f50-850a-41cf-9c72-430f290290c8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IPolicyConfig
    {
        int GetMixFormat(); int GetDeviceFormat(); int ResetDeviceFormat(); int SetDeviceFormat();
        int GetProcessingPeriod(); int SetProcessingPeriod(); int GetShareMode(); int SetShareMode();
        int GetPropertyValue(); int SetPropertyValue();
        int SetDefaultEndpoint([MarshalAs(UnmanagedType.LPWStr)] string id, int role);
        int SetEndpointVisibility();
    }

    private static string Name(IMMDevice device)
    {
        IPropertyStore store;
        if (device.OpenPropertyStore(0, out store) != 0) return "";
        var key = new PropertyKey { fmtid = new Guid("a45c254e-df1c-4efd-8020-67d146a850e0"), pid = 14 };
        PropVariant value;
        if (store.GetValue(ref key, out value) != 0 || value.p == IntPtr.Zero) return "";
        return Marshal.PtrToStringUni(value.p) ?? "";
    }

    private static IEnumerable<KeyValuePair<string, string>> Active(int flow)
    {
        var enumerator = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom();
        IMMDeviceCollection all;
        if (enumerator.EnumAudioEndpoints(flow, 1, out all) != 0) yield break;
        int count; all.GetCount(out count);
        for (int i = 0; i < count; i++)
        {
            IMMDevice device; all.Item(i, out device);
            string id; device.GetId(out id);
            yield return new KeyValuePair<string, string>(id, Name(device));
        }
    }

    internal static string Find(int flow, string namePrefix)
    {
        foreach (var item in Active(flow))
            if (item.Value.StartsWith(namePrefix, StringComparison.OrdinalIgnoreCase)) return item.Key;
        return null;
    }

    internal static bool Exists(int flow, string id)
    {
        foreach (var item in Active(flow)) if (item.Key == id) return true;
        return false;
    }

    internal static string DefaultId(int flow)
    {
        var enumerator = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom();
        IMMDevice device;
        if (enumerator.GetDefaultAudioEndpoint(flow, 0, out device) != 0) return null;
        string id; device.GetId(out id);
        return id;
    }

    internal static void SetDefault(string id)
    {
        var policy = (IPolicyConfig)new PolicyConfigCom();
        for (int role = 0; role < 3; role++) Marshal.ThrowExceptionForHR(policy.SetDefaultEndpoint(id, role));
    }
}
