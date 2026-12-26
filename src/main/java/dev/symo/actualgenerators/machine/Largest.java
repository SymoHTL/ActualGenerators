package dev.symo.actualgenerators.machine;

import java.util.function.IntPredicate;

/** The largest number that still does, for a question where whatever does for a number does for every smaller one. */
public final class Largest {
    private Largest() {
    }

    /** The largest number up to {@code most} that {@code fits}, found by halving; the most itself is asked first. */
    public static int thatFits(int most, IntPredicate fits) {
        if (most <= 0 || fits.test(most)) {
            return Math.max(0, most);
        }
        int can = 0;
        int cannot = most;
        while (cannot - can > 1) {
            int middle = (can + cannot) >>> 1;
            if (fits.test(middle)) {
                can = middle;
            } else {
                cannot = middle;
            }
        }
        return can;
    }
}
