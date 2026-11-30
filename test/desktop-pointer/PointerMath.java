package app.privateserver.mobile;

public final class PointerMath {
    public static void main(String[] args) {
        for (double zoom : new double[]{1, 2.5}) {
            for (double size : new double[]{1080 * zoom, 623.5 * zoom}) {
                int pixels = 1920;
                double left = 35 - size / 2;
                double point = 66.125;
                double position = DesktopPointer.absolute(point,left,size,pixels);
                near(DesktopPointer.project(position,left,size,pixels),point,0.00001);
                for (int step = 0; step < 101; step++) position = DesktopPointer.relative(position,.0625,size,pixels);
                near(DesktopPointer.project(position,left,size,pixels),point + 101 * .0625,0.00001);
                near(DesktopPointer.pixel(position,pixels),Math.round((point + 101 * .0625 - left) * pixels / size - .5),0);
                near(DesktopPointer.absolute(left - 1,left,size,pixels),0,0);
                near(DesktopPointer.absolute(left + size + 1,left,size,pixels),1,0);
                near(DesktopPointer.relative(1,10,size,pixels),1,0);
                near(DesktopPointer.relative(0,-10,size,pixels),0,0);
            }
        }
        near(DesktopPointer.fromPixel(1919,1920),1,0);
        near(DesktopPointer.pixel(.5,1920),960,0);
        near(DesktopPointer.absolute(12,0,20,1),0,0);
    }

    private static void near(double actual,double expected,double tolerance) {
        if (Math.abs(actual - expected) > tolerance) throw new AssertionError(actual + " != " + expected);
    }
}
