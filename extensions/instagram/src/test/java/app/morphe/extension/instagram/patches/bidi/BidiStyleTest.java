/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.bidi;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30, manifest = Config.NONE)
public class BidiStyleTest {
    private static final int LTR = 1;
    private static final int RTL = 2;
    private static final int CONTENT = 3;

    @Test
    public void mostlyRtlTextIsRtl() {
        for (String text : Arrays.asList("مرحبا", "minecraft هي لعبتي المفضلة", "minecraft הוא משחק טוב",
                "minecraft بازی خوبی است", "minecraft بہترین کھیل ہے", "OpenAI تنهي دعم", "@user.name بالضبط",
                "https://example.com/a/long/path شوف هذا", "👏 مرحبا\n\n123",
                "🚨 OpenAI تنهي دعم أجهزة Mac بمعالجات Intel لتطبيقَي ChatGPT وCodex.\n\n💻")) {
            assertEquals(text, RTL, BidiStyle.textDirection(LTR, text));
        }
    }

    @Test
    public void fewRtlLettersFollowTheFirstLetter() {
        for (String text : Arrays.asList("hello my friend قال", "I like the word مرحبا a lot", "مرحبا\nhello my friend",
                "#مرحبا")) {
            assertEquals(text, CONTENT, BidiStyle.textDirection(LTR, text));
        }
        // 3 and 2 RTL letters out of 10.
        assertEquals(RTL, BidiStyle.textDirection(LTR, "قال abcdef"));
        assertEquals(CONTENT, BidiStyle.textDirection(LTR, "قل abcdefg"));
    }

    @Test
    public void mixedNamesKeepTheirOrder() {
        for (String name : Arrays.asList("Sam سام", "Sam سام 🖤", "🖤 José سام", "M. Ali علي", "Dana דנה")) {
            assertEquals(name, CONTENT, BidiStyle.textDirection(LTR, name));
        }
        assertEquals(RTL, BidiStyle.textDirection(LTR, "Sam سام هنا"));
    }

    @Test
    public void inboxPreviewKeepsItsDotLast() {
        String preview = BidiStyle.inboxPreview("انا احب minecraft ·");
        assertEquals("\u2067انا احب minecraft\u2069 ·", preview);
        assertEquals(LTR, BidiStyle.textDirection(LTR, preview));
        assertEquals("\u2067مرحبا\u2069", BidiStyle.inboxPreview("مرحبا"));
        assertEquals("\u2068مرحبا hello there my friend\u2069 ·", BidiStyle.inboxPreview("مرحبا hello there my friend ·"));
        assertEquals("hello ·", BidiStyle.inboxPreview("hello ·"));
    }

    @Test
    public void otherTextIsLeftAlone() {
        for (String text : Arrays.asList("", "hello world", "@user 123 😀", "https://example.com")) {
            assertEquals(text, LTR, BidiStyle.textDirection(LTR, text));
        }
        for (int direction = RTL; direction <= 5; direction++) {
            assertEquals(direction, BidiStyle.textDirection(direction, "مرحبا"));
        }
    }
}
