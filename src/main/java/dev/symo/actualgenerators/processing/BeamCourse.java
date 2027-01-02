package dev.symo.actualgenerators.processing;

/**
 * How fast the particle of a Particle Collider is on its way through one batch, from paid tick to paid tick. It starts at rest and speeds up over the whole
 * batch: {@link #climb} says how, and with the last tick it has the speed the batch asks for. The other one is let in then, and they collide.
 *
 * <p>As in a real collider the magnets hold more the faster the particle is, so nothing has to warm up beforehand: every batch takes
 * its own time and no more, from a cold ring as well. A particle that was not driven for a while is slower than its batch is far. It
 * climbs back to where that is within {@link #CATCHES_UP} ticks, and the batch goes on meanwhile.
 */
public final class BeamCourse {
    /** Paid ticks in which a particle is back at the speed its batch has come to, however slow it had become. */
    static final int CATCHES_UP = 40;

    private BeamCourse() {
    }

    /**
     * The climb: the share of its batch's speed a particle has on its way, which goes from nought at the start to one at the end, in ticks. Even steps.
     * The one place that says so: any curve from nought to one that never goes down can stand here.
     */
    static double climb(double way) {
        return way;
    }

    /**
     * How fast a particle is after one paid tick.
     *
     * @param speed  the share of the speed of light it has
     * @param asked  the one its batch asks for
     * @param before how far the batch was before this tick, from nought to one
     * @param after  how far it is with it
     */
    public static double next(double speed, double asked, double before, double after) {
        double from = climb(before);
        double to = after < 1 ? climb(after) : 1;
        // The curve from the speed it has to the one it is asked for, whatever it has: it is there at the end.
        double onward = speed + (asked - speed) * (from < 1 ? (to - from) / (1 - from) : 1);
        double back = Math.min(asked * to, speed + asked / CATCHES_UP);
        return to < 1 ? Math.min(asked, Math.max(onward, back)) : asked;
    }
}
