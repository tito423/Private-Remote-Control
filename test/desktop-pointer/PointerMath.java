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
        streamRegions();
    }

    // The zoomed view requested from the laptop and where its sharp frame is drawn back.
    private static void streamRegions() {
        if (StreamRegion.visible(0, 0, 1080, 675, 1080, 2000) != null) throw new AssertionError("fit view must be whole");
        // 4x zoom centred: the monitor is drawn 4320 wide starting 1620 left of the view.
        double[] view = StreamRegion.visible(-1620, -337.5f, 4320, 2700, 1080, 2025);
        near(view[0], .375, 1e-6); near(view[2], .25, 1e-6);
        near(view[1], .125, 1e-6); near(view[3], .75, 1e-6);
        if (!StreamRegion.sameView(view, new double[]{.376, .125, .25, .75})) throw new AssertionError("tiny change resent");
        if (StreamRegion.sameView(view, null)) throw new AssertionError("zoom out not sent");
        StreamRegion region = StreamRegion.of(720, 150, 480, 900, 1920, 1200);
        if (region == null || region.whole()) throw new AssertionError("valid region rejected");
        float[] place = region.place(-1620, -337.5f, 4320, 2700);
        near(place[0], 0, 1e-3); near(place[2], 1080, 1e-3);
        if (StreamRegion.of(1800, 0, 480, 100, 1920, 1200) != null) throw new AssertionError("region outside the monitor accepted");
        StreamRegion whole = StreamRegion.of(0, 0, 0, 0, 1920, 1200);
        if (whole == null || !whole.whole()) throw new AssertionError("whole monitor not recognised");
    }

    private static void near(double actual,double expected,double tolerance) {
        if (Math.abs(actual - expected) > tolerance) throw new AssertionError(actual + " != " + expected);
    }
}
