package app.privateserver.mobile;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

/** JPEG framing shared with the desktop viewer's DataInputStream. */
final class PhoneHostFrames {
    static final int MAX_EDGE = 1280;
    static final int MAX_JPEG_BYTES = 8 * 1024 * 1024;
    static final int INITIAL_QUALITY = 75;

    private PhoneHostFrames() {}

    static int scaledEdge(int edge, int longestEdge) {
        if (edge < 1 || longestEdge < edge) throw new IllegalArgumentException("Invalid screen size");
        if (longestEdge <= MAX_EDGE) return edge;
        return Math.max(1, (int) Math.round(edge * (double) MAX_EDGE / longestEdge));
    }

    static int nextQuality(int quality, int bytes) {
        if (bytes > 240 * 1024) return Math.max(45, quality - 5);
        if (bytes < 100 * 1024) return Math.min(85, quality + 1);
        return quality;
    }

    static void packRows(ByteBuffer source, ByteBuffer packed, int rowStride, int rowBytes, int height) {
        ByteBuffer rows = source.duplicate();
        int first = rows.position();
        int end = rows.limit();
        packed.clear();
        for (int row = 0; row < height; row++) {
            int start = first + row * rowStride;
            rows.limit(end).position(start).limit(start + rowBytes);
            packed.put(rows);
        }
        packed.flip();
    }

    static void writeJpeg(DataOutputStream output, byte[] jpeg) throws IOException {
        if (jpeg.length == 0 || jpeg.length > MAX_JPEG_BYTES) {
            throw new IllegalArgumentException("Invalid JPEG packet length");
        }
        output.writeInt(jpeg.length);
        output.write(jpeg);
    }
}
