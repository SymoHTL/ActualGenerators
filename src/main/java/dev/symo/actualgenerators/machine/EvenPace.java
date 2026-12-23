package dev.symo.actualgenerators.machine;

/**
 * How much a machine whose only limit is its buffer moves a tick, so that what reaches it in
 * jumps leaves it evenly. A pad sends every tenth, fifth or second tick; a Crystal Charger that
 * took all there was each time worked one tick and stood idle the next (Symo, 2026-12-23: "the
 * crystal charger swaps between -90k to idle every other tick with a max crystal inside").
 *
 * <p>Every {@link #PERIOD} ticks it lays down one pace for the next as many: what came in over
 * the last ones, and a share of what is held past a reserve of as much again. A supply that is
 * regular within the period is matched exactly from the second period on, with two seconds of it
 * kept in the buffer. A buffer more than three quarters full is no supply problem, and there the
 * machine runs at its full rate.
 *
 * <p>The same sum the other way round for a machine that fills its buffer: "held" is then the
 * room in it, and what comes in is what somebody takes out.
 *
 * <p>Cost: an addition and two comparisons a tick, one division every two seconds.
 * Gate: {@code CrystalChargerTests.fedInJumpsItWorksEvenly} and
 * {@code CrystalChargerTests.emptiedInJumpsItWorksEvenly}.
 */
public final class EvenPace {
    /** The least common multiple of a pad's intervals, 1, 2, 5, 8 and 10 ticks: every period sees whole sends of each. */
    public static final int PERIOD = 40;

    @NotSaved("two seconds of pace, laid down again by the first tick after a load")
    private long endsAt;
    @NotSaved("two seconds of pace, laid down again by the first tick after a load")
    private long pace;
    @NotSaved("two seconds of pace, laid down again by the first tick after a load")
    private long heldThen;
    @NotSaved("two seconds of pace, laid down again by the first tick after a load")
    private long movedSince;

    /**
     * FE to move this tick.
     *
     * @param held     what there is to move: the charge, or for a machine that fills its buffer the room
     * @param capacity the most that can be
     * @param rate     the most it moves in a tick
     */
    public long next(long now, long held, long capacity, long rate) {
        if (now >= endsAt || now < endsAt - PERIOD) {
            // Ticks it slept through are no reading of what comes in.
            long came = now == endsAt ? Math.max(0, held - heldThen + movedSince) : 0;
            long reserve = Math.min(came, capacity / 2);
            pace = Math.max(1, Math.ceilDiv(came + held - reserve, (long) PERIOD));
            heldThen = held;
            movedSince = 0;
            endsAt = now + PERIOD;
        }
        return held >= capacity - capacity / 4 ? rate : Math.min(rate, pace);
    }

    /** What it did move, which is not always what it was told: a crystal can be full before. */
    public void moved(long fe) {
        movedSince += fe;
    }

    /** It ran dry, or was told to work the other way round: the next tick with anything lays down a new pace. */
    public void startOver() {
        endsAt = 0;
    }
}
