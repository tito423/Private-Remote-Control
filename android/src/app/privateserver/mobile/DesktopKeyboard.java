package app.privateserver.mobile;

import java.util.ArrayList;
import java.util.List;

/**
 * Owns provisional IME composition state, bounded surrogate-safe text chunking,
 * and text-event coalescing rules for the remote desktop keyboard path.
 */
final class DesktopKeyboard {
    // Keep each text event below the server's 1000-unit limit and small enough to batch with other input.
    static final int MAX_TEXT_EVENT_UNITS = 500;
    static final int MAX_TYPED_UNITS = 8000;
    static final int MAX_DELETE_EVENTS = 20;
    static final int VK_BACK = 8;
    static final int VK_DELETE = 46;

    interface Sink {
        void onTextChunk(String chunk);
        void onKey(int vk, int modifiers);
    }

    private final StringBuilder composing = new StringBuilder();

    String composingText() {
        return composing.toString();
    }

    boolean hasComposing() {
        return composing.length() > 0;
    }

    void setComposingText(CharSequence text) {
        composing.setLength(0);
        if (text != null && text.length() > 0) composing.append(text);
    }

    void commitText(CharSequence value, Sink sink) {
        composing.setLength(0);
        if (value != null && value.length() > 0) emitText(value, sink);
    }

    void finishComposingText(Sink sink) {
        if (composing.length() == 0) return;
        String committed = composing.toString();
        composing.setLength(0);
        emitText(committed, sink);
    }

    void clearComposing() {
        composing.setLength(0);
    }

    void deleteSurroundingText(int left, int right, Sink sink) {
        int remainingLeft = Math.max(0, left);
        if (remainingLeft > 0 && composing.length() > 0) {
            int local = Math.min(remainingLeft, composing.length());
            composing.delete(composing.length() - local, composing.length());
            remainingLeft -= local;
        }
        sendDeletes(remainingLeft, right, sink);
    }

    void deleteSurroundingTextInCodePoints(int leftCodePoints, int rightCodePoints, Sink sink) {
        int remainingLeft = Math.max(0, leftCodePoints);
        while (remainingLeft > 0 && composing.length() > 0) {
            deleteLastCodePointFromComposing();
            remainingLeft--;
        }
        sendDeletes(remainingLeft, rightCodePoints, sink);
    }

    boolean consumeBackspaceFromComposing() {
        if (composing.length() == 0) return false;
        deleteLastCodePointFromComposing();
        return true;
    }

    private static void sendDeletes(int left, int right, Sink sink) {
        int backspaces = Math.min(MAX_DELETE_EVENTS, Math.max(0, left));
        for (int count = 0; count < backspaces; count++) sink.onKey(VK_BACK, 0);
        int forwardDeletes = Math.min(MAX_DELETE_EVENTS, Math.max(0, right));
        for (int count = 0; count < forwardDeletes; count++) sink.onKey(VK_DELETE, 0);
    }

    private void deleteLastCodePointFromComposing() {
        int length = composing.length();
        if (length == 0) return;
        int remove = (length >= 2 && Character.isLowSurrogate(composing.charAt(length - 1))
            && Character.isHighSurrogate(composing.charAt(length - 2))) ? 2 : 1;
        composing.delete(length - remove, length);
    }

    static List<String> chunkText(CharSequence value) {
        List<String> chunks = new ArrayList<>();
        if (value == null || value.length() == 0) return chunks;
        int safeLength = Math.min(MAX_TYPED_UNITS, value.length());
        if (safeLength > 0 && safeLength < value.length()
                && Character.isHighSurrogate(value.charAt(safeLength - 1))) {
            safeLength--;
        }
        int index = 0;
        while (index < safeLength) {
            int end = Math.min(safeLength, index + MAX_TEXT_EVENT_UNITS);
            if (end < safeLength && Character.isHighSurrogate(value.charAt(end - 1))) end--;
            if (end <= index) break;
            chunks.add(value.subSequence(index, end).toString());
            index = end;
        }
        return chunks;
    }

    static void emitText(CharSequence value, Sink sink) {
        for (String chunk : chunkText(value)) sink.onTextChunk(chunk);
    }

    static boolean canCoalesceText(String earlier, String later) {
        return earlier != null && later != null
            && earlier.length() + later.length() <= MAX_TEXT_EVENT_UNITS;
    }
}
