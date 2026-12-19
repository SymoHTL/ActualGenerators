package dev.symo.actualgenerators;

/**
 * The line for a count: a line that puts a number before the thing it counts has a second form
 * for exactly one, under the same key with {@code .one} behind it, and this picks between them,
 * so that no window says "1 pads" or "3048 coil".
 *
 * <p>Both forms take the same arguments, so a caller changes the key and nothing else. A line
 * with a {@code .one} form is named in the code only as the first argument of {@link #key}
 * (gate {@code checkCountsAreWrittenOneWay}); that every line that counts has the form is
 * {@code MachineFrameworkTests.everyLineThatCountsHasAFormForOne}.
 */
public final class Counted {
    public static final String ONE = ".one";

    private Counted() {
    }

    public static String key(String key, long count) {
        return count == 1 ? key + ONE : key;
    }
}
