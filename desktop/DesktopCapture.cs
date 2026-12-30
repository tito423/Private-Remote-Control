using System;
using System.Diagnostics;
using System.Drawing;
using System.Runtime.ExceptionServices;
using System.Runtime.InteropServices;
using System.Threading;

internal interface IDesktopDuplication : IDisposable
{
    bool DrawCursor { get; }
    CaptureUpdate Read(Bitmap target, uint timeout);
}

internal sealed class DesktopCapture : IDisposable
{
    private const int RetryMilliseconds = 2000;
    private const uint FirstFrameWaitMilliseconds = 16;
    private readonly Func<Rectangle, IDesktopDuplication> open;
    private readonly Action<Bitmap, Rectangle> copyGdi;
    private readonly Func<long> milliseconds;
    private IDesktopDuplication duplicate;
    private long retryAfter;
    private bool unsupported;
    private Rectangle duplicateBounds;
    internal bool DrawCursor { get; private set; }

    internal DesktopCapture()
        : this(area => new DesktopDuplicationThread(area), CopyGdi, MakeClock()) { }

    internal DesktopCapture(Func<Rectangle, IDesktopDuplication> open,
        Action<Bitmap, Rectangle> copyGdi, Func<long> milliseconds)
    {
        this.open = open;
        this.copyGdi = copyGdi;
        this.milliseconds = milliseconds;
    }

    internal CaptureUpdate Grab(Bitmap target, Rectangle area, bool allowDxgi)
    {
        if (!allowDxgi || area != duplicateBounds)
        {
            Reset();
            duplicateBounds = area;
        }

        if (allowDxgi && !unsupported && milliseconds() >= retryAfter)
        {
            try
            {
                if (duplicate == null) duplicate = open(area);
                CaptureUpdate update = duplicate.Read(target, FirstFrameWaitMilliseconds);
                if (update != CaptureUpdate.Pending)
                {
                    DrawCursor = duplicate.DrawCursor;
                    return update;
                }
            }
            catch (Exception error)
            {
                // A mode/desktop change, an unavailable adapter, or an older OS must
                // keep the same capture available through GDI. Programming errors propagate.
                if (!(error is COMException || error is NotSupportedException ||
                    error is DllNotFoundException || error is EntryPointNotFoundException)) throw;
                Dispose();
                unsupported = !(error is COMException);
                retryAfter = milliseconds() + RetryMilliseconds;
            }
        }

        copyGdi(target, area);
        DrawCursor = true;
        return CaptureUpdate.Updated;
    }

    internal void Reset()
    {
        Dispose();
        retryAfter = 0;
        unsupported = false;
    }

    public void Dispose()
    {
        if (duplicate == null) return;
        duplicate.Dispose();
        duplicate = null;
    }

    private static Func<long> MakeClock()
    {
        Stopwatch clock = Stopwatch.StartNew();
        return () => clock.ElapsedMilliseconds;
    }

    private static void CopyGdi(Bitmap target, Rectangle area)
    {
        using (var draw = Graphics.FromImage(target))
            draw.CopyFromScreen(area.Location, Point.Empty, area.Size, CopyPixelOperation.SourceCopy);
    }
}

// D3D/DXGI can create windows internally. Keep that work off the capture thread
// so the SYSTEM relay can still call SetThreadDesktop when Winlogon takes over.
internal sealed class DesktopDuplicationThread : IDesktopDuplication
{
    private readonly AutoResetEvent request = new AutoResetEvent(false);
    private readonly AutoResetEvent completed = new AutoResetEvent(false);
    private readonly Thread worker;
    private Bitmap target;
    private uint timeout;
    private CaptureUpdate update;
    private ExceptionDispatchInfo failure;
    internal bool DrawCursor { get; private set; }
    bool IDesktopDuplication.DrawCursor { get { return DrawCursor; } }

    internal DesktopDuplicationThread(Rectangle area)
    {
        worker = new Thread(() => Run(area)) { IsBackground = true, Name = "dxgi-capture" };
        worker.Start();
        completed.WaitOne();
        if (failure != null)
        {
            Dispose();
            failure.Throw();
        }
    }

    public CaptureUpdate Read(Bitmap bitmap, uint frameTimeout)
    {
        target = bitmap;
        timeout = frameTimeout;
        request.Set();
        completed.WaitOne();
        if (failure != null) failure.Throw();
        return update;
    }

    private void Run(Rectangle area)
    {
        DxgiCapture source;
        try { source = DxgiCapture.Open(area); }
        catch (Exception error)
        {
            failure = ExceptionDispatchInfo.Capture(error);
            completed.Set();
            return;
        }
        using (source)
        {
            completed.Set();
            while (request.WaitOne() && target != null)
            {
                try
                {
                    update = source.Read(target, timeout);
                    DrawCursor = source.DrawCursor;
                }
                catch (Exception error)
                {
                    failure = ExceptionDispatchInfo.Capture(error);
                    completed.Set();
                    return;
                }
                completed.Set();
            }
        }
    }

    public void Dispose()
    {
        target = null;
        request.Set();
        worker.Join();
        completed.Dispose();
        request.Dispose();
    }
}
