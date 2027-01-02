package dev.symo.actualgenerators;

import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * How a number is written for a player, in one place, with the two marks of the language the game
 * is in: "1,234.5" in English, "1.234,5" in German. The
 * marks are two lines of the language file. They are the GAME's language and never the computer's:
 * a German computer once wrote 1,000 FE as "1.000" into an English window, which reads as one.
 *
 * <p>Everything here but {@link #sent} is for text put together on the reader's own client: a
 * window, a tooltip, a recipe page. A line the server puts together and sends (over the hotbar, in
 * the chat) takes {@link #sent}, or it says its number the server's way. Gates:
 * {@code checkNumbersAreWrittenOneWay} in {@code ./gradlew build}, no {@code "%,d"}, {@code "%.1f"}
 * or decimal point put in by hand anywhere else; {@code NumberTests.noLineIsHandedABareNumber}, no
 * line given an int or a long that did not come through here; {@code LogicPadTests.testPlayer},
 * which throws on a message that brings a number already written.
 */
public final class Numbers {
    /** What stands between thousands, and what before the first decimal. */
    public static final String THOUSANDS = "number.actualgenerators.thousands";
    public static final String DECIMAL = "number.actualgenerators.decimal";

    private Numbers() {
    }

    /** The mark between thousands in the language the game is in; English where no language says. */
    public static String thousandsMark() {
        return Language.getInstance().getOrDefault(THOUSANDS, ",");
    }

    /** The mark before the first decimal in the language the game is in; English where no language says. */
    public static String decimalMark() {
        return Language.getInstance().getOrDefault(DECIMAL, ".");
    }

    /** Grouped digits, because six-figure FE numbers are unreadable without them. */
    public static String grouped(long value) {
        return isShort(value) ? Long.toString(value) : marked(String.format(Locale.ROOT, "%,d", value));
    }

    /** Three digits have no mark in any language, and most numbers of a window are that short in every frame. */
    private static boolean isShort(long value) {
        return value > -1000 && value < 1000;
    }

    /**
     * Without marks: a coordinate, as the game's own debug screen and commands write it; the number in a name that is
     * kept and compared; what a box for typing opens with, where a digit more or less would leave a mark in the wrong
     * place ("1,500" and a 0 is "1,5000", one and a half).
     */
    public static String unmarked(long value) {
        return Long.toString(value);
    }

    /** A place in the world: "-1204 64 2310". */
    public static String place(int x, int y, int z) {
        return unmarked(x) + " " + unmarked(y) + " " + unmarked(z);
    }

    public static String place(BlockPos pos) {
        return place(pos.getX(), pos.getY(), pos.getZ());
    }

    /** The sides of a box of blocks: "5×7×5". None is ever a thousand long. */
    public static String sides(int width, int height, int depth) {
        return width + "×" + height + "×" + depth;
    }

    /** A number with this many decimals, all of them written: "1.50". */
    public static String decimal(double value, int places) {
        return marked(plain(value, places));
    }

    /** A number with at most this many decimals and no zero at their end: "1.5", "2". */
    public static String trimmed(double value, int places) {
        String written = plain(value, places);
        int end = written.length();
        if (written.indexOf('.') >= 0) {
            while (written.charAt(end - 1) == '0') {
                end--;
            }
            if (written.charAt(end - 1) == '.') {
                end--;
            }
        }
        return marked(written.substring(0, end));
    }

    /** A number counted in tenths, all of it whole numbers: "1.2" for twelve. */
    public static String tenths(long tenths) {
        return tenths / 10 + decimalMark() + tenths % 10;
    }

    /**
     * A large amount in three figures and the letter of its size: "850", "3.12T", "45.6G". A minus
     * stays; nothing is rounded up to a figure it has not reached, so a vault that is not full
     * never reads as full.
     */
    public static String scaled(long value) {
        String[] units = {"", "k", "M", "G", "T", "P", "E"};
        long size = value == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(value);
        long unit = 1;
        int letter = 0;
        while (size / unit >= 1000) {
            unit *= 1000;
            letter++;
        }
        long whole = size / unit;
        int decimals = letter == 0 || whole >= 100 ? 0 : whole >= 10 ? 1 : 2;
        StringBuilder text = new StringBuilder(value < 0 ? "-" : "").append(whole);
        if (decimals > 0) {
            long part = decimals == 1 ? size % unit / (unit / 10) : size % unit / (unit / 100);
            text.append(decimalMark()).append(decimals == 2 && part < 10 ? "0" : "").append(part);
        }
        return text.append(units[letter]).toString();
    }

    /** A slot count past three digits, written short so it stays inside the slot: "1.2k", "16k". */
    public static String compact(long count) {
        if (count >= 1_000_000) {
            // "1.2M", "45M", "3.1G": never rounded up to an amount that is not there.
            String letters = "MGTPE";
            long unit = 1_000_000;
            int letter = 0;
            while (count / unit >= 1000) {
                unit *= 1000;
                letter++;
            }
            long tenths = count / (unit / 10);
            return (tenths < 100 ? tenths(tenths) : grouped(count / unit)) + letters.charAt(letter);
        }
        if (count < 1000) {
            return grouped(count);
        }
        if (count < 10_000) {
            return tenths(count / 100) + "k";
        }
        return grouped(count / 1000) + "k";
    }

    /**
     * A number for a line with little room, written as {@link #compact} does ("810", "1.2k", "12k").
     * It is an argument of its own kind so that a test measures the line at the widest this can get, and not at the
     * millions a plain number is measured at. A translation takes no other kinds than numbers and text.
     */
    public static final class Brief extends Number {
        /** The widest an {@code int} gets, and a rate a tick is one. */
        public static final String WIDEST = "888M";

        private final long value;

        public Brief(long value) {
            this.value = value;
        }

        @Override
        public int intValue() {
            return (int) value;
        }

        @Override
        public long longValue() {
            return value;
        }

        @Override
        public float floatValue() {
            return value;
        }

        @Override
        public double doubleValue() {
            return value;
        }

        @Override
        public String toString() {
            return compact(value);
        }
    }

    /**
     * What percent of a whole one of several is: never nought, for it is there, and never the hundred, for the others are too.
     * An argument of its own kind as {@link Brief} is, for a line with room for two digits.
     */
    public static final class Part extends Number {
        /** The widest two digits. */
        public static final String WIDEST = "88";

        private final int percent;

        public Part(double percent) {
            this.percent = (int) Math.max(1, Math.min(99, Math.round(percent)));
        }

        @Override
        public int intValue() {
            return percent;
        }

        @Override
        public long longValue() {
            return percent;
        }

        @Override
        public float floatValue() {
            return percent;
        }

        @Override
        public double doubleValue() {
            return percent;
        }

        @Override
        public String toString() {
            return grouped(percent);
        }
    }

    /** A factor as a player reads it: "2" rather than "2.0", "1.5" and "2.25" as they are. */
    public static String multiplier(double value) {
        return trimmed(value, 2);
    }

    /** Grouped digits for a line the server sends: the marks are put in by the client that reads it. */
    public static MutableComponent sent(long value) {
        return isShort(value) ? Component.empty().append(Long.toString(value)) : sentAs(String.format(Locale.ROOT, "%,d", value));
    }

    /** {@link #decimal} for a line the server sends. */
    public static MutableComponent sent(double value, int places) {
        return sentAs(plain(value, places));
    }

    private static MutableComponent sentAs(String written) {
        MutableComponent line = Component.empty();
        int from = 0;
        for (int at = 0; at < written.length(); at++) {
            char mark = written.charAt(at);
            if (mark == ',' || mark == '.') {
                line.append(written.substring(from, at)).append(mark == ','
                        ? Component.translatableWithFallback(THOUSANDS, ",")
                        : Component.translatableWithFallback(DECIMAL, "."));
                from = at + 1;
            }
        }
        return line.append(written.substring(from));
    }

    private static String plain(double value, int places) {
        return String.format(Locale.ROOT, "%,." + places + "f", value);
    }

    /** A number written the English way, with the marks of the language the game is in. */
    private static String marked(String written) {
        String thousands = thousandsMark();
        String decimal = decimalMark();
        if (thousands.equals(",") && decimal.equals(".")) {
            return written;
        }
        StringBuilder text = new StringBuilder(written.length() + 2);
        for (int at = 0; at < written.length(); at++) {
            char c = written.charAt(at);
            text.append(c == ',' ? thousands : c == '.' ? decimal : String.valueOf(c));
        }
        return text.toString();
    }
}
