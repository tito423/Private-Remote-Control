package app.privateserver.mobile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import javax.imageio.ImageIO;

public final class PhoneHostFramesTest {
    public static void main(String[] args) throws Exception {
        testJpegRoundTrip();
        testPacketLimits();
        testScaling();
        testQuality();
        testPaddedRows();
        System.out.println("5 phone host frame tests passed");
    }

    private static void testJpegRoundTrip() throws Exception {
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        BufferedImage source = new BufferedImage(24, 56, BufferedImage.TYPE_INT_RGB);
        check(ImageIO.write(source, "jpeg", image), "JPEG writer should be available");
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        PhoneHostFrames.writeJpeg(new DataOutputStream(wire), image.toByteArray());
        DataInputStream viewer = new DataInputStream(new ByteArrayInputStream(wire.toByteArray()));
        check(viewer.readInt() == image.size(), "desktop packet uses a big-endian length");
        byte[] payload = new byte[image.size()];
        viewer.readFully(payload);
        check(Arrays.equals(payload, image.toByteArray()), "JPEG bytes round-trip unchanged");
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(payload));
        check(decoded.getWidth() == 24 && decoded.getHeight() == 56, "JPEG decodes with its original size");
        check(viewer.read() == -1, "viewer consumes exactly the packet");
    }

    private static void testPacketLimits() throws Exception {
        ByteArrayOutputStream wire = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(wire);
        for (int invalid : new int[]{0, PhoneHostFrames.MAX_JPEG_BYTES + 1}) {
            try {
                PhoneHostFrames.writeJpeg(output, new byte[invalid]);
                throw new AssertionError("invalid packet was accepted: " + invalid);
            } catch (IllegalArgumentException expected) {
                check(wire.size() == 0, "invalid packet must leave the wire untouched");
            }
        }
        PhoneHostFrames.writeJpeg(output, new byte[PhoneHostFrames.MAX_JPEG_BYTES]);
        check(wire.size() == 4 + PhoneHostFrames.MAX_JPEG_BYTES, "viewer maximum is inclusive");
    }

    private static void testScaling() {
        check(PhoneHostFrames.scaledEdge(800, 1200) == 800, "do not upscale a small display");
        check(PhoneHostFrames.scaledEdge(2400, 2400) == 1280, "bound the long edge");
        check(PhoneHostFrames.scaledEdge(1080, 2400) == 576, "preserve portrait or landscape aspect ratio");
        check(PhoneHostFrames.scaledEdge(1, Integer.MAX_VALUE) == 1, "dimensions remain positive");
    }

    private static void testQuality() {
        check(PhoneHostFrames.nextQuality(75, 245_761) == 70, "reduce quality after a large frame");
        check(PhoneHostFrames.nextQuality(46, 245_761) == 45, "bound the quality decrease");
        check(PhoneHostFrames.nextQuality(75, 102_399) == 76, "raise quality after a small frame");
        check(PhoneHostFrames.nextQuality(85, 102_399) == 85, "bound the quality increase");
        check(PhoneHostFrames.nextQuality(75, 150_000) == 75, "hold quality within the target band");
    }

    private static void testPaddedRows() {
        ByteBuffer rows = ByteBuffer.wrap(new byte[]{0, 1, 2, 3, 4, 0, 0, 5, 6, 7, 8});
        rows.position(1);
        ByteBuffer packed = ByteBuffer.allocateDirect(8);
        PhoneHostFrames.packRows(rows, packed, 6, 4, 2);
        byte[] actual = new byte[packed.remaining()];
        packed.get(actual);
        check(Arrays.equals(actual, new byte[]{1, 2, 3, 4, 5, 6, 7, 8}), "skip padding between rows");
        check(rows.position() == 1 && rows.limit() == 11, "leave the image plane buffer unchanged");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
