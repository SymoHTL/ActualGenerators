package dev.symo.actualgenerators.stats;

import java.util.Arrays;

/**
 * One line of a graph, over every {@link Range} at once: a ring of numbers for each, all of a fixed size.
 *
 * <p>Nothing ticks for it. The second that is running is one number, so whatever arrives within it is
 * one addition; what arrives in another second first closes the old one into the rings. A gap, however
 * long, costs at the most one pass over them. So a line nobody writes to costs nothing.
 *
 * <p>There are two sorts. A flow adds up what went by, and a second nobody wrote in is nought. A level
 * is what something held: a column is the last figure of its time, and a second nobody wrote in is as
 * the one before it.
 *
 * <p>Seconds are its {@link Ledger}'s own, from nought up. One that is before the last begins anew.
 */
public final class Series {
    /** Columns of every range. */
    public static final int COLUMNS = 60;
    /** The most one column of a flow holds. Sixty of them add up to less than a long's end, so no sum here overflows. A level is never summed. */
    public static final long MOST = 1L << 57;

    private static final Range[] RANGES = Range.values();

    private final long[] rings;
    private final int ranges;
    private final int columns;
    private final boolean level;
    /** The second that is running, and what it has so far. */
    private long at;
    private long open;
    /** All that lies in the longest ring. Of a level it means nothing. */
    private long sum;

    private Series(int ranges, int columns, boolean level) {
        this.ranges = ranges;
        this.columns = columns;
        this.level = level;
        this.rings = new long[ranges * columns];
    }

    /** What goes by, over every range. */
    public static Series flow() {
        return new Series(RANGES.length, COLUMNS, false);
    }

    /** What something holds, over every range. */
    public static Series level() {
        return new Series(RANGES.length, COLUMNS, true);
    }

    /** What went by in the last few seconds and no longer ago: {@link #last} is all there is to ask it. */
    public static Series brief(int seconds) {
        return new Series(1, seconds, false);
    }

    // ------------------------------------------------------------------ writing

    /** So much more went by. */
    public void add(long now, long amount) {
        if (amount <= 0) {
            return;
        }
        roll(now);
        open = Math.min(MOST, open + Math.min(MOST, amount));
    }

    /** It holds this much now. */
    public void set(long now, long amount) {
        roll(now);
        open = Math.max(amount, 0);
    }

    /** Closes the second that was running and goes on to this one; within the same second there is nothing to do. */
    private void roll(long now) {
        if (now == at) {
            return;
        }
        if (now < at) {
            clear();
            at = now;
            return;
        }
        for (int ring = 0; ring < ranges; ring++) {
            int width = RANGES[ring].columnSeconds();
            boolean longest = ring == ranges - 1;
            long newest = Math.floorDiv(now - 1, width);
            for (long column = Math.max(Math.floorDiv(at - 1, width), newest - columns) + 1; column <= newest; column++) {
                int slot = slot(ring, column);
                if (longest) {
                    sum -= rings[slot];
                }
                rings[slot] = level ? open : 0;
            }
            long column = Math.floorDiv(at, width);
            if (newest - column < columns) {
                put(slot(ring, column), open, longest);
            }
        }
        at = now;
        open = level ? open : 0;
    }

    private void put(int slot, long amount, boolean longest) {
        long before = rings[slot];
        rings[slot] = level ? amount : Math.min(MOST, before + amount);
        if (longest) {
            sum += rings[slot] - before;
        }
    }

    private int slot(int ring, long column) {
        return ring * columns + (int) Math.floorMod(column, (long) columns);
    }

    /** Takes over all another flow has counted. */
    void absorb(Series other, long now) {
        roll(now);
        other.roll(now);
        for (int slot = 0; slot < rings.length; slot++) {
            put(slot, other.rings[slot], slot >= (ranges - 1) * columns);
        }
        open = Math.min(MOST, open + other.open);
    }

    void clear() {
        Arrays.fill(rings, 0);
        open = 0;
        sum = 0;
    }

    // ------------------------------------------------------------------ reading: whole seconds only, the running one is in no column

    /**
     * The newest columns of a range, the oldest of them first. The newest one of a wide range is not over
     * yet: it has {@link #covered} seconds in it.
     */
    public long[] columns(Range range, long now, int count) {
        roll(now);
        long newest = Math.floorDiv(now - 1, range.columnSeconds());
        long[] shown = new long[count];
        for (int index = 0; index < count; index++) {
            shown[index] = rings[slot(range.ordinal(), newest - (count - 1 - index))];
        }
        return shown;
    }

    /** All that went by within a range. */
    public long sum(Range range, long now) {
        roll(now);
        if (range.ordinal() == ranges - 1) {
            return sum;
        }
        long all = 0;
        for (int slot = range.ordinal() * columns; slot < (range.ordinal() + 1) * columns; slot++) {
            all += rings[slot];
        }
        return all;
    }

    /** All that went by in the last few seconds. */
    public long last(int seconds, long now) {
        roll(now);
        long all = 0;
        for (int ago = 1; ago <= Math.min(seconds, columns); ago++) {
            all += rings[slot(0, now - ago)];
        }
        return all;
    }

    /** All it still knows of, the running second as well: a full book lets go of what has the least of this. */
    public long known(long now) {
        roll(now);
        return sum + open;
    }

    /** How many seconds the newest column of a range covers. */
    public static int covered(Range range, long now) {
        return now <= 0 ? 0 : (int) Math.floorMod(now - 1, (long) range.columnSeconds()) + 1;
    }

    /** How many columns of a range lie after the beginning; an older one was never counted, which is not the same as nought. */
    public static int counted(Range range, long now) {
        return now <= 0 ? 0 : (int) Math.min(COLUMNS, Math.floorDiv(now - 1, range.columnSeconds()) + 1);
    }

    /** What it weighs, in bytes: its numbers, and the two objects they lie in. */
    int weight() {
        return rings.length * Long.BYTES + 16 + 56;
    }
}
