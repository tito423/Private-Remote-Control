package app.privateserver.mobile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DesktopKeyboardTest {
    private static final int FIXTURE_LINES = 25;

    private static final class Recorder implements DesktopKeyboard.Sink {
        final List<String> textChunks = new ArrayList<>();
        final List<int[]> keys = new ArrayList<>();
        final List<String> timeline = new ArrayList<>();

        @Override public void onTextChunk(String chunk) {
            textChunks.add(chunk);
            timeline.add("text:" + chunk);
        }

        @Override public void onKey(int vk, int modifiers) {
            keys.add(new int[]{ vk, modifiers });
            timeline.add("key:" + vk + ":" + modifiers);
        }

        String joinedText() {
            StringBuilder out = new StringBuilder();
            for (String chunk : textChunks) out.append(chunk);
            return out.toString();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static String buildLongMixedFixture() {
        StringBuilder text = new StringBuilder();
        for (int line = 1; line <= FIXTURE_LINES; line++) {
            text.append(String.format(Locale.US,
                "%02d PRC-241 keyboard test: \u0645\u0631\u062d\u0628\u0627 \u0628\u0627\u0644\u0639\u0627\u0644\u0645 | English text 0123456789",
                line));
            if (line != FIXTURE_LINES) text.append('\n');
        }
        return text.toString();
    }

    public static void main(String[] args) {
        testLongMixedArabicEnglishCommit();
        testComposingAndCommitNoDuplicates();
        testFinishComposingIdempotent();
        testDeleteSurroundingConsumesComposingFirst();
        testDeleteCodePointsAndBackspaceWithEmoji();
        testCloseConnectionDiscardsProvisionalText();
        testSurrogatePairNeverSplitAtBoundaries();
        testCoalescingRespectsEventLimit();
    }

    private static void testLongMixedArabicEnglishCommit() {
        String fixture = buildLongMixedFixture();
        check(fixture.length() == 1649, "fixture should be 1649 chars, got " + fixture.length());
        check(fixture.split("\n", -1).length == FIXTURE_LINES, "fixture should have 25 lines");

        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("\u0645\u0631");
        keyboard.commitText(fixture, recorder);

        check(!keyboard.hasComposing(), "composing cleared after commit");
        check(recorder.textChunks.size() == 4, "expected 4 bounded chunks for 1649 chars");
        for (String chunk : recorder.textChunks) {
            check(chunk.length() > 0 && chunk.length() <= DesktopKeyboard.MAX_TEXT_EVENT_UNITS,
                "chunk within server-safe limit: " + chunk.length());
        }
        check(fixture.equals(recorder.joinedText()), "reassembled text must match 1649-char fixture verbatim");
        check(recorder.keys.isEmpty(), "commitText emits text chunks only");
    }

    private static void testComposingAndCommitNoDuplicates() {
        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("\u0645");
        keyboard.setComposingText("\u0645\u0631");
        keyboard.setComposingText("\u0645\u0631\u062d\u0628\u0627");
        check(recorder.textChunks.isEmpty(), "provisional composing text must not be sent");
        keyboard.commitText("\u0645\u0631\u062d\u0628\u0627 ", recorder);
        keyboard.finishComposingText(recorder);
        check("\u0645\u0631\u062d\u0628\u0627 ".equals(recorder.joinedText()), "committed text sent exactly once");
        check(recorder.textChunks.size() == 1, "no duplicate chunk after finishComposingText");
    }

    private static void testFinishComposingIdempotent() {
        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("hello");
        keyboard.finishComposingText(recorder);
        keyboard.finishComposingText(recorder);
        check("hello".equals(recorder.joinedText()), "finishComposingText sends once");
        check(recorder.textChunks.size() == 1, "second finishComposingText is a no-op");
    }

    private static void testDeleteSurroundingConsumesComposingFirst() {
        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("abc");
        keyboard.deleteSurroundingText(1, 0, recorder);
        check("ab".equals(keyboard.composingText()), "local composing trimmed by 1");
        check(recorder.keys.isEmpty(), "no remote backspace while composing absorbs delete");

        keyboard.deleteSurroundingText(4, 2, recorder);
        check(!keyboard.hasComposing(), "remaining composing cleared");
        check(recorder.keys.size() == 4, "2 excess backspaces + 2 forward deletes sent");
        check(recorder.keys.get(0)[0] == DesktopKeyboard.VK_BACK && recorder.keys.get(1)[0] == DesktopKeyboard.VK_BACK,
            "excess left deletes send VK_BACK");
        check(recorder.keys.get(2)[0] == DesktopKeyboard.VK_DELETE && recorder.keys.get(3)[0] == DesktopKeyboard.VK_DELETE,
            "right deletes send VK_DELETE");
    }

    private static void testDeleteCodePointsAndBackspaceWithEmoji() {
        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("a\uD83D\uDE00");
        check(keyboard.consumeBackspaceFromComposing(), "backspace consumes emoji code point locally");
        check("a".equals(keyboard.composingText()), "whole surrogate pair removed without orphan high surrogate");
        keyboard.deleteSurroundingTextInCodePoints(2, 0, recorder);
        check(!keyboard.hasComposing(), "composing emptied");
        check(recorder.keys.size() == 1 && recorder.keys.get(0)[0] == DesktopKeyboard.VK_BACK,
            "only 1 remote backspace after consuming remaining local char");
    }

    private static void testCloseConnectionDiscardsProvisionalText() {
        DesktopKeyboard keyboard = new DesktopKeyboard();
        Recorder recorder = new Recorder();
        keyboard.setComposingText("unsent");
        keyboard.clearComposing();
        keyboard.finishComposingText(recorder);
        check(recorder.textChunks.isEmpty(), "closed connection never flushes unfinished composition");
    }

    private static void testSurrogatePairNeverSplitAtBoundaries() {
        String boundary = "x".repeat(DesktopKeyboard.MAX_TEXT_EVENT_UNITS - 1) + "\uD83D\uDE00y";
        List<String> chunks = DesktopKeyboard.chunkText(boundary);
        check(chunks.size() == 2, "expected 2 chunks around surrogate boundary");
        check(!Character.isHighSurrogate(chunks.get(0).charAt(chunks.get(0).length() - 1)),
            "first chunk must not end on high surrogate");
        check(boundary.equals(chunks.get(0) + chunks.get(1)), "text intact across surrogate boundary");

        String cap = "a".repeat(DesktopKeyboard.MAX_TYPED_UNITS - 1) + "\uD83D\uDE00z";
        List<String> cappedChunks = DesktopKeyboard.chunkText(cap);
        String joined = String.join("", cappedChunks);
        check(joined.length() == DesktopKeyboard.MAX_TYPED_UNITS - 1, "cap does not leave orphan high surrogate");
    }

    private static void testCoalescingRespectsEventLimit() {
        String a = "a".repeat(250);
        String b = "b".repeat(250);
        String c = "c";
        check(DesktopKeyboard.canCoalesceText(a, b), "250 + 250 fits within 500");
        check(!DesktopKeyboard.canCoalesceText(a + b, c), "500 + 1 does not coalesce past 500");
    }
}
