package dev.symo.actualgenerators;

import java.util.Locale;

/**
 * How a number is written for a player, in one place. Grouped digits in {@code Locale.ROOT}: a
 * German client's default locale wrote 1,000 FE as "1.000", which reads as one. Gate
 * {@code checkNumbersAreWrittenOneWay} in {@code ./gradlew build}: no {@code "%,d"} anywhere else.
 */
public final class Numbers {
    private Numbers() {
    }

    /** Grouped digits, because six-figure FE numbers are unreadable without them. */
    public static String grouped(long value) {
        return String.format(Locale.ROOT, "%,d", value);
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
            text.append('.').append(decimals == 2 && part < 10 ? "0" : "").append(part);
        }
        return text.append(units[letter]).toString();
    }

    /** A factor as a player reads it: "2" rather than "2.0", "1.5" and "2.25" as they are. */
    public static String multiplier(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        String written = String.format(Locale.ROOT, "%.2f", value);
        int end = written.length();
        while (written.charAt(end - 1) == '0') {
            end--;
        }
        return written.substring(0, written.charAt(end - 1) == '.' ? end - 1 : end);
    }
}
