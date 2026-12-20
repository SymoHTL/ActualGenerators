package dev.symo.actualgenerators.machine;

import java.util.Arrays;

/**
 * What moved over the last twenty ticks: a count a tick, the tick's number its place. Twenty
 * longs and no ticker; a count is forgotten when its tick is looked at again. Never saved: it
 * is a reading of the last second, counted again from the first FE after a load.
 *
 * <p>Two kinds of reading are kept this way. What an Energy Injector paid is the whole
 * second of it, a tick (Symo, 2026-12-17: "the energy injector should show the energy usage
 * over the last 20 ticks per tick"): {@link #sum}. The FE/t a machine's window shows is ONE
 * tick of it, the last whole one (Symo, 2026-12-19: "FE/t number should be per tick like
 * every other mod does it i think not per second aggregated"): {@link #at}.
 */
public final class EnergyMeter {
    /** How far back a reading looks: a second. */
    public static final int TICKS = 20;

    @NotSaved("a reading of the last second: counted again from the first FE after a load")
    private final long[] counts = new long[TICKS];
    @NotSaved("the tick the newest count of the reading is for")
    private long countedAt;

    /** Counts {@code fe} (made above nought, spent below) under the tick {@code now}. */
    public void add(long now, long fe) {
        if (fe != 0) {
            forgetBefore(now);
            counts[(int) Math.floorMod(now, (long) TICKS)] += fe;
        }
    }

    /** All that was counted in the last {@link #TICKS} ticks, {@code now} included. */
    public long sum(long now) {
        forgetBefore(now);
        long sum = 0;
        for (long count : counts) {
            sum += count;
        }
        return sum;
    }

    /** What was counted under {@code tick}: one of the last {@link #TICKS} ticks up to {@code now}, nought for any other. */
    public long at(long now, long tick) {
        forgetBefore(now);
        return tick <= now && tick > now - TICKS ? counts[(int) Math.floorMod(tick, (long) TICKS)] : 0;
    }

    /** Empties the counts of every tick since the last look, all of them after a second or a clock set back. */
    private void forgetBefore(long now) {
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
