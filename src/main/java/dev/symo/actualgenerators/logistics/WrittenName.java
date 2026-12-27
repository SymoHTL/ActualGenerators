package dev.symo.actualgenerators.logistics;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringUtil;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

/**
 * A name somebody wrote (a label, a channel's, a network's, a filter's), as it is kept: no formatting codes and no control
 * signs, no space at either end, no longer than its place. Cleaned again, as a load does, it is the same.
 */
public final class WrittenName {
    /** The control signs behind the first 128, which the game's own filter leaves in. */
    private static final Pattern FURTHER_CONTROLS = Pattern.compile("[\\x80-\\x9f]");

    private WrittenName() {
    }

    public static String of(@Nullable String text, int longest) {
        String clean = text == null ? null : ChatFormatting.stripFormatting(text);
        // What is left of a code inside a code goes with the control signs.
        clean = clean == null ? "" : FURTHER_CONTROLS.matcher(StringUtil.filterText(clean)).replaceAll("").strip();
        if (clean.length() <= longest) {
            return clean;
        }
        // Never half of a sign that is two long.
        int end = Character.isHighSurrogate(clean.charAt(longest - 1)) ? longest - 1 : longest;
        return clean.substring(0, end).strip();
    }
}
