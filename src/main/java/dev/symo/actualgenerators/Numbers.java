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
