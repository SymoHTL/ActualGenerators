package dev.symo.actualgenerators.processing;

import net.minecraft.util.Mth;

/**
 * The arithmetic of a Particle Collider's light, without a class of the client in it: where the two bunches are, how bright a spot of
 * the ring is, how often it may flash and how hard it shakes. Looks and no balance numbers, so none of it is in the config.
 *
 * <p>A place on the way round is its distance in blocks from the middle of the box the beams meet in, the way the first bunch goes. The
 * second is always as far on the other side, so they meet in the detector and once more across the ring.
 */
public final class BeamLight {
    /** Blocks a tick a bunch would go at the speed of light. A tenth of it by the eye is slow, and half of it fast. */
    private static final double FASTEST = 12;
    /** From which share of light's speed on the light has all its strength. */
    private static final double FULL_STRENGTH = 0.12;
    /**
     * How often a second a spot may light up. Up to {@link #SEEN} bunches are seen as bunches, from {@link #CLOSED} on the ring is one
     * band of light: three flashes a second are the most that is held to be safe for people who get fits from them, and an eye makes a line of it anyway.
     */
    static final double SEEN = 1.5;
    static final double CLOSED = 3;
    /** How bright the closed band is beside the head of a bunch. */
    static final float BAND = 0.88F;
    private static final double AHEAD = 0.5;

    /** Ticks and blocks of the camera's shake, and its degrees right at the detector. */
    public static final int SHAKE_TICKS = 8;
    public static final double SHAKE_REACH = 16;
    private static final double SHAKE_DEGREES = 0.4;
    /** A collision this many ticks after the last one shakes with all it has, a sooner one less by as much. */
    private static final double SHAKE_APART = 60;

    private BeamLight() {
    }

    /** Blocks a tick at a share of the speed of light. */
    public static double pace(double speed) {
        return FASTEST * speed * speed;
    }

    /** How often a second a spot of a way of so many blocks is passed, by either bunch. */
    public static double passes(double pace, double round) {
        return 2 * 20 * pace / round;
    }

    /** 0 while the bunches are seen one by one, 1 once they are one band of light. */
    public static float closure(double pace, double round) {
        return smooth(SEEN, CLOSED, passes(pace, round));
    }

    /** How strong the whole light is: none at rest. */
    public static float strength(double speed) {
        return smooth(0, FULL_STRENGTH, speed);
    }

    /** How long the tail of a bunch is, in blocks. */
    public static double tail(double pace) {
        return 1.2 + 3 * pace;
    }

    /** How bright a bunch is at a spot so many blocks behind it, on a way of so many blocks. */
    private static float bunch(double behind, double round, double tail, double ahead) {
        double back = Mth.positiveModulo(behind, round);
        double left = Math.max(0, 1 - back / tail);
        double coming = Math.max(0, 1 - (round - back) / ahead);
        return (float) Math.max(left * left, coming);
    }

    /** How bright the tube is at a place, 0 to 1. {@code phase} is where the first bunch is. */
    public static float tube(double place, double phase, double round, double pace) {
        return spot(place, phase, round, pace, 0, BAND);
    }

    /** How bright a magnet at a place is: it glows a little longer than a bunch takes to pass it, and by a third in a closed ring. */
    public static float magnet(double place, double phase, double round, double pace) {
        return spot(place, phase, round, pace, 1.5, 0.36F);
    }

    private static float spot(double place, double phase, double round, double pace, double more, float band) {
        float closed = closure(pace, round);
        if (closed >= 1) {
            return band;
        }
        double tail = tail(pace) + more;
        float one = bunch(phase - place, round, tail, AHEAD + more / 2);
        float other = bunch(phase + place, round, tail, AHEAD + more / 2);
        return Mth.lerp(closed, 1 - (1 - one) * (1 - other), band);
    }

    /** How bright the wave is that runs from the detector both ways round when a particle is let in. */
    public static float wave(double place, double round, double ticks) {
        double front = ticks / WAVE_TICKS * (round / 2 + 3);
        double off = (Math.min(place, round - place) - front) / 2.5;
        return ticks < 0 || ticks >= WAVE_TICKS ? 0 : (float) (Math.exp(-off * off) * (1 - ticks / WAVE_TICKS * 0.6));
    }

    static final int WAVE_TICKS = 12;

    // ------------------------------------------------------------------ the flash

    /**
     * How bright the flashes of a client may be, over every ring it sees: two full ones in any second, and those between them at a
     * quarter. A ring by itself never comes to it, since its strikes are a second apart; three in a hall would.
     */
    public static final class Flashes {
        static final int WITHIN = 20;
        public static final float FAINT = 0.25F;
        private long last = Long.MIN_VALUE / 2;
        private long secondLast = Long.MIN_VALUE / 2;

        /** How bright one that comes at this tick is. */
        public float next(long tick) {
            if (tick - secondLast < WITHIN) {
                return FAINT;
            }
            secondLast = last;
            last = tick;
            return 1;
        }
    }

    // ------------------------------------------------------------------ the shake

    /** Degrees the camera is off by at most, so many ticks after a collision and blocks from the detector. */
    public static double shake(double ticks, double blocks) {
        if (ticks < 0 || ticks >= SHAKE_TICKS || blocks >= SHAKE_REACH) {
            return 0;
        }
        double dying = 1 - ticks / SHAKE_TICKS;
        return SHAKE_DEGREES * dying * dying * (1 - blocks / SHAKE_REACH);
    }

    /** What of the shake is left for a collision so many ticks after the last: nobody is to be shaken all day long. */
    public static float shakeAfter(long ticks) {
        return (float) Math.min(1, ticks / SHAKE_APART);
    }

    /** 0 up to {@code from}, 1 from {@code to} on, and no edge between. */
    static float smooth(double from, double to, double at) {
        double share = Math.clamp((at - from) / (to - from), 0.0, 1.0);
        return (float) (share * share * (3 - 2 * share));
    }
}
