package dev.symo.actualgenerators.machine;

import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * What moved over the last twenty ticks: a count a tick, the tick's number its place. Twenty
 * longs and no ticker; a count is forgotten when its tick is looked at again. Never saved: it
 * is a reading of the last second, counted again from the first FE after a load.
 *
 * <p>Two kinds of reading are kept this way. What an Energy Injector paid is the whole
 * second of it, a tick: the last 20 ticks, as a figure per tick: {@link #sum}. The FE/t a
 * machine's window shows is ONE tick of it, the last whole one, as other mods show it, and
 * never a second added up: {@link #at}.
 */
public final class EnergyMeter {
    /** How far back a reading looks: a second. */
    public static final int TICKS = 20;

    /** Made with the first FE: most machines of a kind that could work one way and the other do one of them. */
    @NotSaved("a reading of the last second: counted again from the first FE after a load")
    private long @Nullable [] counts;
    @NotSaved("the tick the newest count of the reading is for")
    private long countedAt;

    /** Counts {@code fe} (made above nought, spent below) under the tick {@code now}. */
    public void add(long now, long fe) {
        if (fe != 0) {
            if (counts == null) {
                counts = new long[TICKS];
            }
            forgetBefore(counts, now);
            counts[(int) Math.floorMod(now, (long) TICKS)] += fe;
        }
    }

    /** All that was counted in the last {@link #TICKS} ticks, {@code now} included. */
    public long sum(long now) {
        if (counts == null) {
            return 0;
        }
        forgetBefore(counts, now);
        long sum = 0;
        for (long count : counts) {
            sum += count;
        }
        return sum;
    }

    /** What was counted under {@code tick}: one of the last {@link #TICKS} ticks up to {@code now}, nought for any other. */
    public long at(long now, long tick) {
        if (counts == null) {
            return 0;
        }
        forgetBefore(counts, now);
        return tick <= now && tick > now - TICKS ? counts[(int) Math.floorMod(tick, (long) TICKS)] : 0;
    }

    /** Empties the counts of every tick since the last look, all of them after a second or a clock set back. */
    private void forgetBefore(long[] counts, long now) {
        long gone = now - countedAt;
        if (gone < 0 || gone >= TICKS) {
            Arrays.fill(counts, 0);
        } else {
            for (long tick = countedAt + 1; tick <= now; tick++) {
                counts[(int) Math.floorMod(tick, (long) TICKS)] = 0;
            }
        }
        countedAt = now;
    }
}
