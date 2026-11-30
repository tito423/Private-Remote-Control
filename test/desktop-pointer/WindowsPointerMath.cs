using System;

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
    }

    private static void Equal(int actual,int expected)
    {
        if (actual != expected) throw new Exception(actual + " != " + expected);
    }
}
