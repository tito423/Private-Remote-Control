using System;
using System.Drawing;
using System.Runtime.InteropServices;

internal static class DxgiNative
{
    internal static readonly Guid Factory1 = new Guid("770aae78-f26f-4dba-a829-253c83d1b387");
    internal static readonly Guid Output1 = new Guid("00cddea8-939b-4b83-a340-a685226666cc");
    internal static readonly Guid Texture2D = new Guid("6f15aaf2-d208-4e89-9ab4-489535d34f9c");

    // Slots from dxgi.h, dxgi1_2.h and d3d11.h, including the inherited COM methods.
    internal const int Factory1EnumAdapters1 = 12, AdapterEnumOutputs = 7, OutputGetDesc = 7,
        Output1DuplicateOutput = 22, DuplicationAcquire = 8, DuplicationReleaseFrame = 14,
        DeviceCreateTexture2D = 5, ContextCopyResource = 47, ContextMap = 14, ContextUnmap = 15;
    internal const int WaitTimeout = unchecked((int)0x887A0027), NotFound = unchecked((int)0x887A0002);
    internal const uint SingleThreaded = 1, SdkVersion = 7, MapRead = 1;
    internal const int IdentityRotation = 1, Rotate90 = 2, Rotate180 = 3, Rotate270 = 4, Bgra8 = 87, Staging = 3, CpuRead = 0x20000;

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    internal struct OutputDescription
    {
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] internal string Name;
        internal int Left, Top, Right, Bottom, Attached, Rotation;
        internal IntPtr Monitor;
        internal Rectangle Bounds { get { return Rectangle.FromLTRB(Left, Top, Right, Bottom); } }
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct FrameInfo
    {
        internal long LastPresent, LastMouseUpdate;
        internal uint AccumulatedFrames;
        internal int RectsCoalesced, ProtectedContentMaskedOut, PointerX, PointerY, PointerVisible;
        internal uint TotalMetadataBufferSize, PointerShapeBufferSize;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct TextureDescription
    {
        internal int Width, Height, MipLevels, ArraySize, Format, SampleCount, SampleQuality,
            Usage, BindFlags, CpuAccess, MiscFlags;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct MappedResource
    {
        internal IntPtr Data;
        internal int Pitch, DepthPitch;
    }

    [DllImport("dxgi.dll", ExactSpelling = true, EntryPoint = "CreateDXGIFactory1")]
    internal static extern int CreateFactory(ref Guid id, out IntPtr factory);

    [DllImport("d3d11.dll", ExactSpelling = true, EntryPoint = "D3D11CreateDevice")]
    internal static extern int CreateDevice(IntPtr adapter, uint driverType, IntPtr software,
        uint flags, IntPtr featureLevels, uint count, uint sdkVersion, out IntPtr device,
        IntPtr featureLevel, out IntPtr context);

    [DllImport("kernel32.dll", ExactSpelling = true, EntryPoint = "RtlMoveMemory")]
    internal static extern void CopyMemory(IntPtr destination, IntPtr source, UIntPtr count);

    internal delegate int Enumerate(IntPtr self, uint index, out IntPtr item);
    internal delegate int GetOutputDesc(IntPtr self, out OutputDescription description);
    internal delegate int Duplicate(IntPtr self, IntPtr device, out IntPtr duplication);
    internal delegate int Acquire(IntPtr self, uint timeout, out FrameInfo info, out IntPtr resource);
    internal delegate int ReleaseFrame(IntPtr self);
    internal delegate int CreateTexture(IntPtr self, ref TextureDescription desc, IntPtr initial, out IntPtr texture);
    internal delegate void CopyResource(IntPtr self, IntPtr destination, IntPtr source);
    internal delegate int Map(IntPtr self, IntPtr resource, uint subresource, uint type, uint flags, out MappedResource mapped);
    internal delegate void Unmap(IntPtr self, IntPtr resource, uint subresource);

    internal static T Method<T>(IntPtr instance, int slot) where T : class
    {
        IntPtr address = Marshal.ReadIntPtr(Marshal.ReadIntPtr(instance), slot * IntPtr.Size);
        return (T)(object)Marshal.GetDelegateForFunctionPointer(address, typeof(T));
    }

    internal static IntPtr Query(IntPtr instance, Guid id)
    {
        IntPtr result;
        Check(Marshal.QueryInterface(instance, ref id, out result));
        return result;
    }

    internal static void Release(ref IntPtr instance)
    {
        if (instance == IntPtr.Zero) return;
        Marshal.Release(instance);
        instance = IntPtr.Zero;
    }

    internal static bool More(int result)
    {
        if (result == NotFound) return false;
        Check(result);
        return true;
    }

    internal static void Check(int result)
    {
        if (result < 0) throw new COMException("Desktop duplication failed.", result);
    }
}
