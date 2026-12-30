using System;
using System.Drawing;

internal static class WindowsPointerMath
{
    public static void Main()
    {
        Equal(DesktopHost.MapCoordinate(0,-2560,2560),-2560);
        Equal(DesktopHost.MapCoordinate(0.5,-2560,2560),-1280);
        Equal(DesktopHost.MapCoordinate(1,-2560,2560),-1);
        Equal(DesktopHost.MapCoordinate(0.5,1920,1920),2880);
        Equal(DesktopHost.MapCoordinate(0.5,-1200,1200),-600);
        Equal(DesktopHost.MapCoordinate(0.25,-1200,1200),-900);
        Equal(DesktopHost.MapCoordinate(-0.5,20,10),20);
        Equal(DesktopHost.MapCoordinate(1.5,20,10),29);
        Equal(DesktopHost.MapCoordinate(0.5,20,1),20);
        AbsoluteInputLandsOnTheRequestedPixel();
        ZoomedViewCropsTheMonitor();
        SwitchableWindowsFollowAltTab();
    }

    // Windows turns absolute input back into a pixel as value * size / 65536.
    private static void AbsoluteInputLandsOnTheRequestedPixel()
    {
        foreach (int size in new[] { 1280, 1920, 2560, 2880, 3840, 4480 })
            for (int origin = -size; origin <= size; origin += size)
                for (int pixel = origin; pixel < origin + size; pixel++)
                {
                    long value = DesktopHost.Native.AbsoluteAxis(pixel, origin, size);
                    if (value < 0 || value > 65535) throw new Exception("absolute value out of range: " + value);
                    Equal((int)(origin + value * size / 65536), pixel);
                }
        Equal(DesktopHost.Native.AbsoluteAxis(-50, 0, 1920), 0);
        Equal(DesktopHost.Native.AbsoluteAxis(5000, 0, 1920), DesktopHost.Native.AbsoluteAxis(1919, 0, 1920));
    }

    private static void SwitchableWindowsFollowAltTab()
    {
        if (!TaskWindows.Switchable(true, 0, false, false, "Notepad")) throw new Exception("plain window hidden");
        if (TaskWindows.Switchable(true, 0x80, false, false, "Tool")) throw new Exception("tool window listed");
        if (TaskWindows.Switchable(true, 0, false, true, "Owned dialog")) throw new Exception("owned window listed");
        if (!TaskWindows.Switchable(true, 0x40000 | 0x80, false, true, "App window")) throw new Exception("app window hidden");
        if (TaskWindows.Switchable(true, 0, true, false, "Cloaked")) throw new Exception("cloaked window listed");
        if (TaskWindows.Switchable(false, 0, false, false, "Hidden")) throw new Exception("hidden window listed");
        if (TaskWindows.Switchable(true, 0, false, false, " ")) throw new Exception("untitled window listed");
    }

    private static void ZoomedViewCropsTheMonitor()
    {
        if (StreamView.Parse(0, 0, 1, 1).HasValue) throw new Exception("whole monitor must be no view");
        if (StreamView.Parse(double.NaN, 0, .2, .2).HasValue || StreamView.Parse(0, 0, 1.2, .2).HasValue)
            throw new Exception("invalid view accepted");
        RectangleF view = StreamView.Parse(.9, .9, .2, .2).Value;
        if (Math.Abs(view.Right - 1) > 1e-6 || Math.Abs(view.Bottom - 1) > 1e-6) throw new Exception("view not kept inside");
        RectangleF tiny = StreamView.Parse(.5, .5, .001, .001).Value;
        if (tiny.Width < StreamView.MinSpan - 1e-6) throw new Exception("degenerate view accepted");

        var monitor = new Size(2880, 1800);
        Rectangle crop = StreamView.Crop(monitor, new RectangleF(.25f, .5f, .2f, .5f));
        Equal(crop.X, 720); Equal(crop.Y, 900); Equal(crop.Width, 576); Equal(crop.Height, 900);
        Rectangle edge = StreamView.Crop(monitor, new RectangleF(.95f, .95f, .05f, .05f));
        if (edge.Right > monitor.Width || edge.Bottom > monitor.Height) throw new Exception("crop leaves the monitor");

        // A 5x zoom keeps its own pixels; a big view is shrunk to the whole-frame size.
        Size small = StreamView.Output(new Rectangle(0, 0, 576, 360), new Size(1920, 1080));
        Equal(small.Width, 576); Equal(small.Height, 360);
        Size big = StreamView.Output(new Rectangle(0, 0, 2400, 1800), new Size(1920, 1080));
        Equal(big.Height, 1080); Equal(big.Width, 1440);
    }

    private static void Equal(int actual,int expected)
    {
        if (actual != expected) throw new Exception(actual + " != " + expected);
    }
}
