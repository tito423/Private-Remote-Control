using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Management;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;

internal static class TaskPerformance
{
    internal static object Read()
    {
        var processor = Rows("Win32_Processor", "Name", "NumberOfCores", "NumberOfLogicalProcessors", "CurrentClockSpeed");
        var total = Rows("Win32_PerfFormattedData_PerfOS_Processor", "Name", "PercentProcessorTime")
            .FirstOrDefault(row => Text(row, "Name") == "_Total");
        var physical = TaskProcesses.Memory();
        var committed = Rows("Win32_PerfFormattedData_PerfOS_Memory", "CommittedBytes").FirstOrDefault();
        var disks = Rows("Win32_PerfFormattedData_PerfDisk_LogicalDisk",
            "Name", "PercentIdleTime", "PercentDiskTime", "DiskReadBytesPersec", "DiskWriteBytesPersec")
            .Where(row => !String.IsNullOrEmpty(Text(row, "Name"))).ToLookup(row => Text(row, "Name"), TaskRules.Names);
        var network = Rows("Win32_PerfFormattedData_Tcpip_NetworkInterface", "Name", "BytesSentPersec", "BytesReceivedPersec");
        return new {
            cpu = new {
                percent = Percent(Number(total, "PercentProcessorTime")),
                name = String.Join(" / ", processor.Select(row => Text(row, "Name")).Where(value => value != null)
                    .Select(value => value.Trim()).Distinct()).NullIfEmpty(),
                cores = Sum(processor, "NumberOfCores"),
                threads = TaskProcesses.CpuCount(),
                speedMHz = processor.Select(row => Number(row, "CurrentClockSpeed")).DefaultIfEmpty().Max(),
            },
            memory = new { usedBytes = physical.TotalPhysical - physical.AvailablePhysical,
                totalBytes = physical.TotalPhysical, committedBytes = Number(committed, "CommittedBytes") },
            disks = DriveInfo.GetDrives().Where(drive => drive.DriveType == DriveType.Fixed || drive.DriveType == DriveType.Removable)
                .Select(drive => Disk(drive, disks)).ToArray(),
            network = network.Where(row => Text(row, "Name") != "_Total").Select(row => new {
                name = Text(row, "Name"), sendBps = Number(row, "BytesSentPersec"), receiveBps = Number(row, "BytesReceivedPersec"),
            }).ToArray(),
            gpu = Gpu(), battery = Battery(), uptimeSeconds = GetTickCount64() / 1000,
        };
    }

    private static string NullIfEmpty(this string value) { return value.Length == 0 ? null : value; }

    private static object Disk(DriveInfo drive, ILookup<string, Dictionary<string, object>> counters)
    {
        string name = drive.Name.TrimEnd('\\');
        var row = counters[name].FirstOrDefault();
        long? free = null, size = null;
        try { if (drive.IsReady) { free = drive.TotalFreeSpace; size = drive.TotalSize; } }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
        var idle = Number(row, "PercentIdleTime");
        return new { name, activePercent = Percent(idle.HasValue ? 100 - idle : Number(row, "PercentDiskTime")),
            readBps = Number(row, "DiskReadBytesPersec"), writeBps = Number(row, "DiskWriteBytesPersec"),
            freeBytes = free, totalBytes = size };
    }

    private static object Battery()
    {
        PowerStatus status;
        if (!GetSystemPowerStatus(out status) || (status.Flags != 255 && (status.Flags & 128) != 0)) return null;
        return new { percent = status.Percent <= 100 ? (int?)status.Percent : null,
            charging = status.Flags == 255 ? (bool?)null : (status.Flags & 8) != 0 };
    }

    private static object[] Gpu()
    {
        var active = Rows("Win32_PerfFormattedData_GPUPerformanceCounters_GPUEngine", "Name", "UtilizationPercentage")
            .Select(row => new { instance = Regex.Match(Text(row, "Name") ?? "",
                @"_(luid_0x[0-9a-f]+_0x[0-9a-f]+)_(phys_\d+_eng_\d+)_", RegexOptions.IgnoreCase),
                usage = Number(row, "UtilizationPercentage") })
            .Where(row => row.instance.Success && row.usage.HasValue)
            .GroupBy(row => row.instance.Groups[1].Value, TaskRules.Names)
            .ToDictionary(group => group.Key, group => group.GroupBy(row => row.instance.Groups[2].Value)
                .Max(engine => Percent(engine.Sum(row => row.usage))), TaskRules.Names);

        var adapters = new List<object>();
        Guid iid = new Guid("770aae78-f26f-4dba-a829-253c83d1b387"); // IDXGIFactory1
        IntPtr factory;
        if (CreateDXGIFactory1(ref iid, out factory) == 0)
        {
            try
            {
                var enumerate = Function<EnumAdapters>(factory, 12); // IDXGIFactory1::EnumAdapters1.
                for (uint i = 0; ; i++)
                {
                    IntPtr adapter;
                    if (enumerate(factory, i, out adapter) != 0) break;
                    try
                    {
                        AdapterDescription desc;
                        if (Function<GetAdapterDescription>(adapter, 10)(adapter, out desc) != 0 || (desc.Flags & 2) != 0)
                            continue; // Skip the software rendering adapter.
                        string luid = String.Format(CultureInfo.InvariantCulture, "luid_0x{0:x8}_0x{1:x8}", desc.LuidHigh, desc.LuidLow);
                        double? percent;
                        active.TryGetValue(luid, out percent);
                        adapters.Add(new { name = desc.Description, percent });
                    }
                    finally { Marshal.Release(adapter); }
                }
            }
            finally { Marshal.Release(factory); }
        }
        if (adapters.Count == 0)
            adapters.AddRange(Rows("Win32_VideoController", "Name").Select(row => new { name = Text(row, "Name"), percent = (double?)null }));
        return adapters.ToArray();
    }

    private static T Function<T>(IntPtr instance, int slot) where T : class
    {
        var address = Marshal.ReadIntPtr(Marshal.ReadIntPtr(instance), slot * IntPtr.Size);
        return (T)(object)Marshal.GetDelegateForFunctionPointer(address, typeof(T));
    }

    private static List<Dictionary<string, object>> Rows(string table, params string[] fields)
    {
        var result = new List<Dictionary<string, object>>();
        try
        {
            var query = new ObjectQuery("SELECT " + String.Join(",", fields) + " FROM " + table);
            var options = new EnumerationOptions { Timeout = TimeSpan.FromSeconds(4), ReturnImmediately = true };
            using (var search = new ManagementObjectSearcher(new ManagementScope(@"root\cimv2"), query, options))
            using (var rows = search.Get())
                foreach (ManagementObject row in rows)
                    using (row) result.Add(fields.ToDictionary(field => field, field => row[field]));
        }
        catch (ManagementException) { }
        catch (COMException) { }
        catch (UnauthorizedAccessException) { }
        return result;
    }

    private static object Value(Dictionary<string, object> row, string name)
    {
        object value;
        return row != null && row.TryGetValue(name, out value) ? value : null;
    }
    private static string Text(Dictionary<string, object> row, string name) { return Value(row, name) as string; }
    private static double? Number(Dictionary<string, object> row, string name)
    {
        var value = Value(row, name);
        return value == null ? (double?)null : Convert.ToDouble(value, CultureInfo.InvariantCulture);
    }
    private static double? Sum(IEnumerable<Dictionary<string, object>> rows, string field)
    {
        var numbers = rows.Select(row => Number(row, field)).ToArray();
        return numbers.Length == 0 || numbers.Any(value => !value.HasValue) ? null : numbers.Sum();
    }
    private static double? Percent(double? number)
    {
        return number.HasValue ? Math.Max(0, Math.Min(100, number.Value)) : (double?)null;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct PowerStatus
    {
        internal byte Ac, Flags, Percent, Reserved;
        internal int LifeTime, FullLifeTime;
    }
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct AdapterDescription
    {
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] internal string Description;
        internal uint Vendor, Device, SubSys, Revision;
        internal UIntPtr Video, System, Shared;
        internal uint LuidLow, LuidHigh, Flags;
    }
    [UnmanagedFunctionPointer(CallingConvention.StdCall)] private delegate int EnumAdapters(IntPtr factory, uint index, out IntPtr adapter);
    [UnmanagedFunctionPointer(CallingConvention.StdCall)] private delegate int GetAdapterDescription(IntPtr adapter, out AdapterDescription info);
    [DllImport("dxgi.dll")] private static extern int CreateDXGIFactory1(ref Guid iid, out IntPtr result);
    [DllImport("kernel32.dll")] private static extern bool GetSystemPowerStatus(out PowerStatus status);
    [DllImport("kernel32.dll")] private static extern ulong GetTickCount64();
}
