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
}
