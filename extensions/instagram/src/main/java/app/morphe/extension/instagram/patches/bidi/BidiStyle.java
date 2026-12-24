/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.bidi;

import android.text.Editable;
import android.text.TextDirectionHeuristics;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import java.util.regex.Pattern;

public final class BidiStyle {
    // Values of Compose's TextDirection.
    private static final int LTR = 1;
    private static final int RTL = 2;
    private static final int CONTENT = 3;

    /** Share of RTL letters that makes a text RTL, whatever word it opens with. */
    private static final double RTL_SHARE = 0.3;

    /** Links, mentions and hashtags say nothing about the language around them. */
    private static final Pattern ENTITIES = Pattern.compile("(?i:https?://|www\\.)\\S+|[@#][\\p{L}\\p{M}\\p{N}_.]+");

    /** A Latin name and one RTL word, such as "Sam سام". Names look like messages here, and this one opens LTR. */
    private static final Pattern MIXED_NAME =
            Pattern.compile("\\P{L}*+\\p{IsLatin}[\\p{IsLatin}\\P{L}]*\\s[\\p{L}\\p{M}]+\\P{L}*+");

    private BidiStyle() {}

    /** Changes only LTR text that has RTL letters. If they are few, each paragraph follows its first letter. */
    public static int textDirection(int direction, String text) {
        // Isolated text is skipped, so the preview below stays LTR.
        if (direction != LTR || !TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length())) return direction;
        return isRtl(text) && !MIXED_NAME.matcher(withoutEntities(text)).matches() ? RTL : CONTENT;
    }

    /** Isolates an inbox preview that has RTL letters, so that the dot after it stays before its time. */
    public static String inboxPreview(String preview) {
        int direction = preview == null ? LTR : textDirection(LTR, preview);
        if (direction == LTR) return preview;
        int dot = preview.endsWith(" ·") ? preview.length() - 2 : preview.length();
        return (direction == RTL ? "\u2067" : "\u2068") + preview.substring(0, dot) + "\u2069" + preview.substring(dot);
    }

    /** Gives the whole text of a message box one direction, so that an empty or emoji line doesn't move the cursor. */
    public static void followText(TextView box) {
        int gap = Math.round(8 * box.getResources().getDisplayMetrics().density);
        box.setPaddingRelative(box.getPaddingStart(), box.getPaddingTop(), box.getPaddingEnd() + gap, box.getPaddingBottom());
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                box.setTextDirection(isRtl(text) ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG);
            }
        });
    }

    private static String withoutEntities(CharSequence text) {
        return ENTITIES.matcher(text).replaceAll("");
    }

    private static boolean isRtl(CharSequence text) {
        String words = withoutEntities(text);
        int rtlLetters = 0;
        for (int i = 0; i < words.length(); i++) {
            byte direction = Character.getDirectionality(words.charAt(i));
            if (direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                    || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) {
                rtlLetters++;
            }
        }
        return rtlLetters > 0 && rtlLetters >= RTL_SHARE * words.length();
    }
}
