/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.dm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
public class BidiStyleTest {
    private static final int RTL = 2;
    private static final int CONTENT = 3;

    @Test
    public void latinNameCanOpenAnRtlMessage() {
        assertEquals(RTL, BidiStyle.messageDirection("minecraft هي لعبتي المفضلة"));
        assertEquals(RTL, BidiStyle.messageDirection("minecraft הוא משחק טוב"));
        assertEquals(RTL, BidiStyle.messageDirection("minecraft بازی خوبی است"));
        assertEquals(RTL, BidiStyle.messageDirection("minecraft بہترین کھیل ہے"));
    }

    @Test
    public void otherMessagesFollowTheirFirstStrongCharacter() {
        for (String text : Arrays.asList("", "hello world", "مرحبا hello", "hello مرحبا",
                "one piece هي المفضلة عندي", "minecraft هي لعبتي\nالمفضلة", "123 😀")) {
            assertEquals(text, CONTENT, BidiStyle.messageDirection(text));
        }
        assertEquals(CONTENT, BidiStyle.messageDirection(null));
    }

    @Test
    public void namesInRtlCommentsAreIsolated() {
        assertIsolated("@user.name بالضبط", "@user.name");
        assertIsolated("شكرا @first و @second_", "@first", "@second_");
        assertIsolated("@user תודה רבה", "@user");
        assertIsolated("minecraft هي لعبتي المفضلة", "minecraft");
        assertIsolated("@user minecraft هي لعبتي @other", "minecraft", "@user", "@other");
    }

    @Test
    public void paragraphsAreResolvedSeparately() {
        assertIsolated("@first hello\n@second شكرا", "@second");
        assertIsolated("hello there\nminecraft هي لعبتي المفضلة", "minecraft");
    }

    @Test
    public void otherCommentsAreLeftAlone() {
        for (String text : Arrays.asList("", "hello @user", "@user 👏", "مرحبا بك", "mail@example.com hello")) {
            assertSame(text, BidiStyle.commentText(text));
        }
        assertNull(BidiStyle.commentText(null));
    }

    @Test
    public void buildersAreUpdatedInPlaceOnce() {
        SpannableStringBuilder text = new SpannableStringBuilder("@user بالضبط");
        assertSame(text, BidiStyle.commentText(text));
        assertSame(text, BidiStyle.commentText(text));
        assertEquals(Collections.singletonList("@user"), isolated(text));
        assertEquals("@user بالضبط", text.toString());
    }

    @Test
    public void existingReplacementsAreKept() {
        SpannableString text = new SpannableString("@user بالضبط");
        ReplacementSpan[] first = spans((Spanned) BidiStyle.commentText(text));
        ReplacementSpan[] second = spans((Spanned) BidiStyle.commentText(BidiStyle.commentText(text)));
        assertEquals(1, first.length);
        assertEquals(1, second.length);
    }

    private static void assertIsolated(String text, String... names) {
        Spanned result = (Spanned) BidiStyle.commentText(text);
        assertEquals(text, result.toString());
        List<String> expected = new ArrayList<>(Arrays.asList(names));
        List<String> actual = isolated(result);
        Collections.sort(expected);
        Collections.sort(actual);
        assertEquals(expected, actual);
    }

    private static List<String> isolated(Spanned text) {
        List<String> names = new ArrayList<>();
        for (ReplacementSpan span : spans(text)) {
            names.add(text.subSequence(text.getSpanStart(span), text.getSpanEnd(span)).toString());
        }
        return names;
    }

    private static ReplacementSpan[] spans(Spanned text) {
        return text.getSpans(0, text.length(), ReplacementSpan.class);
    }
}
