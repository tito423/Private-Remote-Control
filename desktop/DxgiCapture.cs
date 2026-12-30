using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;

internal sealed class DxgiCapture : IDesktopDuplication
{
    private IntPtr device, context, duplication, staging;
    private readonly DxgiNative.Acquire acquire;
    private readonly DxgiNative.ReleaseFrame releaseFrame;
    private readonly DxgiNative.CopyResource copy;
    private readonly DxgiNative.Map map;
    private readonly DxgiNative.Unmap unmap;
    private bool hasPixels;
    private readonly int textureWidth, textureHeight, rotation;
    private readonly int[] reversedRow;

    private DxgiCapture(IntPtr adapter, IntPtr output, Rectangle bounds, int rotation)
    {
        this.rotation = rotation;
        bool sideways = rotation == DxgiNative.Rotate90 || rotation == DxgiNative.Rotate270;
        textureWidth = sideways ? bounds.Height : bounds.Width;
        textureHeight = sideways ? bounds.Width : bounds.Height;
        if (rotation == DxgiNative.Rotate180) reversedRow = new int[textureWidth];
        try
        {
            DxgiNative.Check(DxgiNative.CreateDevice(adapter, 0, IntPtr.Zero, DxgiNative.SingleThreaded,
                IntPtr.Zero, 0, DxgiNative.SdkVersion, out device, IntPtr.Zero, out context));
            IntPtr output1 = DxgiNative.Query(output, DxgiNative.Output1);
            try
            {
                var duplicate = DxgiNative.Method<DxgiNative.Duplicate>(output1, DxgiNative.Output1DuplicateOutput);
                DxgiNative.Check(duplicate(output1, device, out duplication));
            }
            finally { DxgiNative.Release(ref output1); }

            var desc = new DxgiNative.TextureDescription
            {
                Width = textureWidth, Height = textureHeight, MipLevels = 1, ArraySize = 1,
                Format = DxgiNative.Bgra8, SampleCount = 1,
                Usage = DxgiNative.Staging, CpuAccess = DxgiNative.CpuRead,
            };
            var create = DxgiNative.Method<DxgiNative.CreateTexture>(device, DxgiNative.DeviceCreateTexture2D);
            DxgiNative.Check(create(device, ref desc, IntPtr.Zero, out staging));
            acquire = DxgiNative.Method<DxgiNative.Acquire>(duplication, DxgiNative.DuplicationAcquire);
            releaseFrame = DxgiNative.Method<DxgiNative.ReleaseFrame>(duplication, DxgiNative.DuplicationReleaseFrame);
            copy = DxgiNative.Method<DxgiNative.CopyResource>(context, DxgiNative.ContextCopyResource);
            map = DxgiNative.Method<DxgiNative.Map>(context, DxgiNative.ContextMap);
            unmap = DxgiNative.Method<DxgiNative.Unmap>(context, DxgiNative.ContextUnmap);
        }
        catch
        {
            Dispose();
            throw;
        }
    }

    internal static DxgiCapture Open(Rectangle bounds)
    {
        Guid factoryId = DxgiNative.Factory1;
        IntPtr factory;
        DxgiNative.Check(DxgiNative.CreateFactory(ref factoryId, out factory));
        try
        {
            var enumerate = DxgiNative.Method<DxgiNative.Enumerate>(factory, DxgiNative.Factory1EnumAdapters1);
            IntPtr adapter;
            for (uint index = 0; DxgiNative.More(enumerate(factory, index, out adapter)); index++)
            {
                try
                {
                    var capture = OpenOutput(adapter, bounds);
                    if (capture != null) return capture;
                }
                finally { DxgiNative.Release(ref adapter); }
            }
        }
        finally { DxgiNative.Release(ref factory); }
        throw new NotSupportedException("DXGI requires one attached output matching the capture bounds.");
    }

    private static DxgiCapture OpenOutput(IntPtr adapter, Rectangle bounds)
    {
        var enumerate = DxgiNative.Method<DxgiNative.Enumerate>(adapter, DxgiNative.AdapterEnumOutputs);
        IntPtr output;
        for (uint index = 0; DxgiNative.More(enumerate(adapter, index, out output)); index++)
        {
            try
            {
                var get = DxgiNative.Method<DxgiNative.GetOutputDesc>(output, DxgiNative.OutputGetDesc);
                DxgiNative.OutputDescription desc;
                DxgiNative.Check(get(output, out desc));
                if (desc.Attached != 0 && desc.Rotation >= DxgiNative.IdentityRotation &&
                    desc.Rotation <= DxgiNative.Rotate270 && desc.Bounds == bounds)
                    return new DxgiCapture(adapter, output, bounds, desc.Rotation);
            }
            finally { DxgiNative.Release(ref output); }
        }
        return null;
    }

    // GDI does not contain the hardware cursor. DXGI reports when that pointer is
    // supplied separately, which lets the stream avoid drawing it twice.
    private bool drawCursor = true;
    public bool DrawCursor { get { return drawCursor; } }

    public CaptureUpdate Read(Bitmap target, uint timeout)
    {
        DxgiNative.FrameInfo info;
        IntPtr resource;
        int result = acquire(duplication, timeout, out info, out resource);
        if (result == DxgiNative.WaitTimeout) return hasPixels ? CaptureUpdate.Unchanged : CaptureUpdate.Pending;
        DxgiNative.Check(result);
        try
        {
            if (info.LastMouseUpdate != 0) drawCursor = info.PointerVisible != 0;
            if (info.LastPresent == 0) return hasPixels ? CaptureUpdate.Unchanged : CaptureUpdate.Pending;
            CopyPixels(resource, target);
            hasPixels = true;
            return CaptureUpdate.Updated;
        }
        finally
        {
            DxgiNative.Release(ref resource);
            DxgiNative.Check(releaseFrame(duplication));
        }
    }

    private void CopyPixels(IntPtr resource, Bitmap target)
    {
        IntPtr texture = DxgiNative.Query(resource, DxgiNative.Texture2D);
        try { copy(context, staging, texture); }
        finally { DxgiNative.Release(ref texture); }

        DxgiNative.MappedResource mapped;
        DxgiNative.Check(map(context, staging, 0, DxgiNative.MapRead, 0, out mapped));
        try
        {
            if (rotation == DxgiNative.Rotate90 || rotation == DxgiNative.Rotate270)
            {
                CopyRotated(mapped, target);
                return;
            }
            var data = target.LockBits(new Rectangle(Point.Empty, target.Size), ImageLockMode.WriteOnly,
                PixelFormat.Format32bppRgb);
            try
            {
                int bytes = target.Width * sizeof(int);
                for (int y = 0; y < target.Height; y++)
                {
                    IntPtr destination = IntPtr.Add(data.Scan0, y * data.Stride);
                    if (reversedRow == null)
                    {
                        DxgiNative.CopyMemory(destination, IntPtr.Add(mapped.Data, y * mapped.Pitch), new UIntPtr((uint)bytes));
                    }
                    else
                    {
                        IntPtr source = IntPtr.Add(mapped.Data, (target.Height - 1 - y) * mapped.Pitch);
                        Marshal.Copy(source, reversedRow, 0, reversedRow.Length);
                        Array.Reverse(reversedRow);
                        Marshal.Copy(reversedRow, 0, destination, reversedRow.Length);
                    }
                }
            }
            finally { target.UnlockBits(data); }
        }
        finally { unmap(context, staging, 0); }
    }

    private void CopyRotated(DxgiNative.MappedResource mapped, Bitmap target)
    {
        int w = target.Width, h = target.Height;
        Point[] corners;
        switch (rotation)
        {
            case DxgiNative.Rotate90:
                corners = new[] { new Point(w, 0), new Point(w, h), Point.Empty };
                break;

            default:
                corners = new[] { new Point(0, h), Point.Empty, new Point(w, h) };
                break;
        }
        using (var surface = new Bitmap(textureWidth, textureHeight, mapped.Pitch, PixelFormat.Format32bppRgb, mapped.Data))
        using (var draw = Graphics.FromImage(target))
        {
            draw.CompositingMode = System.Drawing.Drawing2D.CompositingMode.SourceCopy;
            draw.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.NearestNeighbor;
            draw.PixelOffsetMode = System.Drawing.Drawing2D.PixelOffsetMode.Half;
            draw.DrawImage(surface, corners, new Rectangle(0, 0, textureWidth, textureHeight), GraphicsUnit.Pixel);
        }
    }

    public void Dispose()
    {
        DxgiNative.Release(ref staging);
        DxgiNative.Release(ref duplication);
        DxgiNative.Release(ref context);
        DxgiNative.Release(ref device);
    }
}

internal enum CaptureUpdate { Pending, Unchanged, Updated }
