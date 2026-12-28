package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;


/**
 * How wide a line of text is, without a font.
 *
 * <p>Windows are built server-side so a gametest can check them ({@link MachineLayout.Box}), and a
 * dedicated server has no {@code Font}: the client's glyphs come out of a texture it loads and the
 * test machine never loads one. So the advances of vanilla's default font live here as a table.
 * The client still measures with the real font — this is only what the test measures with, and
 * being a pixel out on a rare glyph costs at worst one character of a line the client would then
 * shorten by itself.
 *
 * <p>Every language file the mod ships is measured, not just English: the test walks
 * {@code assets/actualgenerators/lang} and checks each line in each of them, so a translation is
 * covered the day it lands. A language nobody has translated yet still cannot be measured, which
 * is why {@code MachineScreen} shrinks a line that does not fit and shortens one that still does
 * not: the test keeps what we ship honest, the drawing keeps everyone else's readable.
 */
public final class TextWidth {
    /**
     * What a test puts in place of a number, so a line is measured at its widest.
     *
     * <p>Two widths, because a line's numbers say what kind they are by how many there are: a
     * line with ONE number is the one that carries FE, and FE reaches millions (the array makes
     * 3,408,000 FE/t), while a line with two or more is always a pair of counts — held and batch,
     * water and its cap, a size and its limit — which are small by construction. Measuring every
     * number at nine characters would make any two-number line impossible to fit in a window
     * 176 pixels wide, and measuring them all at five would let a rate overflow.
     */
    public static final String WIDEST_NUMBER = "8,888,888";
    public static final String WIDEST_PAIRED_NUMBER = "88,888";
    /** A number with a percent sign after it: three digits and no more, ever. */
    public static final String WIDEST_PERCENTAGE = "888";

    private static final int DEFAULT_ADVANCE = 6;
    private static final int[] ASCII = new int[128];

    static {
        for (int c = 0; c < ASCII.length; c++) {
            ASCII[c] = DEFAULT_ADVANCE;
        }
        // Vanilla's default font: most glyphs are five pixels and a space, these are not.
        narrow(' ', 4);
        narrow('!', 2);
        narrow('"', 5);
        narrow('\'', 3);
        narrow('(', 5);
        narrow(')', 5);
        narrow('*', 5);
        narrow(',', 2);
        narrow('.', 2);
        narrow(':', 2);
        narrow(';', 2);
        narrow('<', 5);
        narrow('>', 5);
        narrow('@', 7);
        narrow('[', 4);
        narrow(']', 4);
        narrow('`', 3);
        narrow('f', 5);
        narrow('i', 2);
        narrow('k', 5);
        narrow('l', 3);
        narrow('t', 4);
        narrow('{', 5);
        narrow('}', 5);
        narrow('|', 2);
        narrow('~', 7);
    }

    private TextWidth() {
    }

    private static void narrow(char c, int advance) {
        ASCII[c] = advance;
    }

    /** What a full-width glyph takes: vanilla draws CJK out of the unicode font, not the ASCII one. */
    private static final int WIDE_ADVANCE = 9;

    /** The pixels a string takes at normal scale, the way the client's font would lay it out. */
    public static int width(String text) {
        int total = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            total += switch (c) {
                case '·' -> 4;   // the middle dot every readout separates facts with
                case '×' -> 6;   // the multiplication sign
                case '‰' -> 8;   // per mille
                default -> c < ASCII.length ? ASCII[c] : wide(c) ? WIDE_ADVANCE : DEFAULT_ADVANCE;
            };
        }
        return total;
    }

    /**
     * Whether a character is drawn full width.
     *
     * <p>Chinese, Japanese and Korean are half again as wide as a Latin letter and carry far more
     * meaning per glyph, so a translated line can be shorter in characters and still wider in
     * pixels. Every language file we ship is measured, so this is what keeps one honest.
     */
    private static boolean wide(char c) {
        return (c >= 0x1100 && c <= 0x115F)      // Hangul jamo
                || (c >= 0x2E80 && c <= 0x303E)  // CJK radicals and punctuation
                || (c >= 0x3041 && c <= 0x33FF)  // kana, Hangul compatibility jamo, CJK squares
                || (c >= 0x3400 && c <= 0x4DBF)  // CJK extension A
                || (c >= 0x4E00 && c <= 0x9FFF)  // CJK unified
                || (c >= 0xA000 && c <= 0xA4CF)  // Yi
                || (c >= 0xAC00 && c <= 0xD7A3)  // Hangul syllables
                || (c >= 0xF900 && c <= 0xFAFF)  // CJK compatibility
                || (c >= 0xFE30 && c <= 0xFE6F)  // CJK compatibility forms
                || (c >= 0xFF00 && c <= 0xFF60)  // full-width forms
                || (c >= 0xFFE0 && c <= 0xFFE6);
    }

    /**
     * A component as English text, with every number in it swapped for the widest one a machine
     * could ever show.
     *
     * <p>A readout overflows on the day the number gets long — the array reads "512 coil" in a
     * test box and "3,408 coil" on a mountain — so measuring what a machine happens to say right
     * now proves very little. {@code lang} is the generated {@code en_us.json}, since the server
     * never loads a mod's translations.
     */
    public static String worstCase(Component component, java.util.Map<String, String> lang) {
        StringBuilder out = new StringBuilder();
        append(component, lang, out, numbersIn(component) > 1 ? WIDEST_PAIRED_NUMBER : WIDEST_NUMBER);
        return out.toString();
    }

    /**
     * A component in the language given with its arguments as they are written: for a line
     * whose figures have a ceiling a test sweeps itself (the upgrade panel's counts and
     * factors), where the widest number a machine could show would measure a line nobody
     * will ever see.
     */
    public static String asWritten(Component component, java.util.Map<String, String> lang) {
        StringBuilder out = new StringBuilder();
        append(component, lang, out, null);
        return out.toString();
    }

    /** How many of the line's arguments are numbers, siblings and nested components included. */
    private static int numbersIn(Component component) {
        int found = 0;
        if (component.getContents() instanceof TranslatableContents translatable) {
            for (Object arg : translatable.getArgs()) {
                if (isNumber(arg)) {
                    found++;
                } else if (arg instanceof Component nested) {
                    found += numbersIn(nested);
                }
            }
        }
        for (Component sibling : component.getSiblings()) {
            found += numbersIn(sibling);
        }
        return found;
    }

    private static void append(Component component, java.util.Map<String, String> lang, StringBuilder out,
                               String widest) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            String pattern = lang.get(translatable.getKey());
            if (pattern == null) {
                // A name of the game's own ("Nether Star") is in none of our files: the English one, which is all a
                // server has. A key of ours that is missing comes back as the key, and is measured as that.
                pattern = translatable.getFallback() != null ? translatable.getFallback()
                        : Language.getInstance().getOrDefault(translatable.getKey());
            }
            Object[] args = translatable.getArgs();
            int used = 0;
            int index = 0;
            while (index < pattern.length()) {
                char c = pattern.charAt(index);
                if (c == '%' && index + 1 < pattern.length() && pattern.charAt(index + 1) == 's') {
                    boolean percentage = pattern.startsWith("%%", index + 2);
                    out.append(argument(used < args.length ? args[used] : "", lang,
                            widest == null ? null : percentage ? WIDEST_PERCENTAGE : widest));
                    used++;
                    index += 2;
                    continue;
                }
                if (c == '%' && index + 3 < pattern.length() && Character.isDigit(pattern.charAt(index + 1)) && pattern.startsWith("$s", index + 2)) {
                    // One that names its argument: a translation turns a sentence round, and "3x3" says the same one twice.
                    int named = pattern.charAt(index + 1) - '1';
                    boolean percentage = pattern.startsWith("%%", index + 4);
                    out.append(argument(named < args.length ? args[named] : "", lang,
                            widest == null ? null : percentage ? WIDEST_PERCENTAGE : widest));
                    index += 4;
                    continue;
                }
                if (c == '%' && index + 1 < pattern.length() && pattern.charAt(index + 1) == '%') {
                    // Two in the pattern are one on the screen.
                    out.append('%');
                    index += 2;
                    continue;
                }
                out.append(c);
                index++;
            }
        } else {
            // The contents only: getString() would bring the siblings along, and they follow below.
            component.getContents().visit(text -> {
                out.append(text);
                return java.util.Optional.empty();
            });
        }
        for (Component sibling : component.getSiblings()) {
            append(sibling, lang, out, widest);
        }
    }

    /** A number is measured at its widest (as written when there is no widest); anything else says what it says. */
    private static String argument(Object arg, java.util.Map<String, String> lang, String widest) {
        if (widest != null && arg instanceof Numbers.Brief) {
            return Numbers.Brief.WIDEST;
        }
        if (widest != null && arg instanceof Numbers.Part) {
            return Numbers.Part.WIDEST;
        }
        if (widest != null && isNumber(arg)) {
            return widest;
        }
        if (arg instanceof Component component) {
            StringBuilder nested = new StringBuilder();
            append(component, lang, nested, widest);
            return nested.toString();
        }
        return String.valueOf(arg);
    }

    /** A number bare, written, or as {@code Numbers.sent} sends it: an empty line with digits and marks for its parts. */
    private static boolean isNumber(Object arg) {
        if (arg instanceof Component component) {
            return component.getContents() == PlainTextContents.EMPTY && isNumeric(component.getString());
        }
        return arg instanceof Number || isNumeric(String.valueOf(arg));
    }

    /**
     * Whether an argument is a number that could grow.
     *
     * <p>A minus sign only counts at the front: "3-7" is a range a window writes out whole — the
     * sizes a multiblock takes — and widening it to a million made the size hint fail a test it
     * had no way to pass.
     */
    private static boolean isNumeric(String text) {
        if (text.isEmpty()) {
            return false;
        }
        boolean digits = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c)) {
                digits = true;
            } else if (c == '-' ? i != 0 : c != ',' && c != '.' && c != '%') {
                return false;
            }
        }
        return digits;
    }

    /** Numbers in a readout are grouped, so a million reads as one. */
    public static String number(long value) {
        return Numbers.grouped(value);
    }
}
