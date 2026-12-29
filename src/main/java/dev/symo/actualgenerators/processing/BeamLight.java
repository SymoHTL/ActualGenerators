package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import net.minecraft.util.Mth;

/**
 * The arithmetic of a Particle Collider's light, without a class of the client in it: how fast the one light goes, how bright a spot of
 * the ring is, how often it may flash and how hard it shakes. Looks and no balance numbers, so none of it is in the config.
 *
 * <p>There is one light, the particle that rides. What it is shot at is let in and waits in the detector, so nothing
 * runs the other way and no second light is seen at low speed.
 *
 * <p>A place on the way round is its distance in blocks from the middle of the box they meet in, the way the light goes.
 */
public final class BeamLight {
    /** Blocks a tick the light would go at the speed of light, before its insertion. */
    private static final double FASTEST = 6.75;
    /** From which share of light's speed on the light has all its strength. */
    private static final double FULL_STRENGTH = 0.12;
    /**
     * How often a second a spot may light up while the light is seen by itself: three flashes a second are the most that is held to be safe for
     * people who get fits from them. By so many it is passed at most when it is one band.
     */
    private static final double SAFE = 3;
    /** The same up to a second after the insertion, whose wave lights up every spot once more. */
    static final double CALM = 1.95;
    /** Ticks after the insertion until that second is over, and those after them in which it comes to go as fast as it may. */
    private static final int CALM_TICKS = 24;
    private static final int LET_GO = 20;
    /** How much faster the light goes once its particle is let in, and the ticks it takes to come to that. */
    static final double QUICKER = 1.35;
    static final int QUICKER_TICKS = 6;
    /**
     * Over which share of the way from the insertion to the collision the light comes to leave all of itself behind, and which share of it at most
     * is one round more, until the last dark place is gone. A band that came everywhere at once would light up every spot between two passes.
     */
    static final double RACES = 0.45;
    static final double LAYS = 0.4;
    /** How bright the closed band is beside the head of the light, and by how much of that the one brighter place gliding round in it is brighter. */
    static final float BAND = 0.88F;
    private static final float SHIMMER = 0.07F;
    /** Ticks the brighter place takes once round. */
    private static final int GLIDE_TICKS = 90;
    private static final double AHEAD = 0.5;

    /** Ticks and blocks of the camera's shake, and its degrees right at the detector. */
    public static final int SHAKE_TICKS = 8;
    public static final double SHAKE_REACH = 16;
    private static final double SHAKE_DEGREES = 0.4;
    /** A collision this many ticks after the last one shakes with all it has, a sooner one less by as much. */
    private static final double SHAKE_APART = 60;

    private BeamLight() {
    }

    /** Blocks a tick at a share of the speed of light before the insertion: never so many that it would flash too often, nor right after it. */
    public static double pace(double speed, double round) {
        return Math.min(FASTEST * speed * speed, CALM / QUICKER * round / 20);
    }

    /** Blocks a tick the light comes to while it becomes a band, if there is time for it. */
    public static double fastest(double round) {
        return SAFE * round / 20;
    }

    /** How much of a band the light leaves behind it after a share of the way from the insertion to the collision. */
    static float laid(double share) {
        return smooth(0, RACES, share);
    }

    /** How much of its last haste the light may have so many ticks after the insertion. */
    static float haste(double ticks) {
        return smooth(CALM_TICKS, CALM_TICKS + LET_GO, ticks);
    }

    /** How strong the whole light is: none at rest. */
    public static float strength(double speed) {
        return smooth(0, FULL_STRENGTH, speed);
    }

    /** How long the tail of the light is, in blocks. */
    public static double tail(double pace) {
        return 1.2 + 3 * pace;
    }

    /** Blocks the brighter place in the band goes in a tick. */
    static double glide(double round) {
        return round / GLIDE_TICKS;
    }

    /** How bright the tube is at a place, 0 to 1. */
    public static float tube(double place, Moment moment) {
        return spot(place, moment, 0, BAND);
    }

    /** How bright a magnet at a place is: it glows a little longer than the light takes to pass it, and by two fifths in a closed ring. */
    public static float magnet(double place, Moment moment) {
        return spot(place, moment, 1.5, 0.42F);
    }

    private static float spot(double place, Moment moment, double more, float band) {
        double round = moment.round();
        // One hill of light as long as the ring, so that no place is seen to be brighter than the next.
        float closed = band * (1 + SHIMMER * Mth.cos((float) (Mth.TWO_PI * Mth.positiveModulo(place - moment.glide(), round) / round)));
        if (moment.closed()) {
            return closed;
        }
        double behind = Mth.positiveModulo(moment.phase() - place, round);
        double left = Math.max(0, 1 - behind / (tail(moment.pace()) + more));
        double coming = Math.max(0, 1 - (round - behind) / (AHEAD + more / 2));
        return Mth.lerp(moment.laid(behind), (float) Math.max(left * left, coming), closed);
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
