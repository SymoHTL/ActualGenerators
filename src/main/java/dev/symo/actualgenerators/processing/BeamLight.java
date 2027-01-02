package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import net.minecraft.util.Mth;

/**
 * The arithmetic of a Particle Collider's light, without a class of the client in it: how fast the one light goes, how bright a spot of
 * the ring is, how often it may flash and how hard it shakes. Looks and no balance numbers, so none of it is in the config.
 *
 * <p>There is one light, the particle that rides. What it is shot at is let in when that is as fast as it has to be, and they meet in the detector in
 * the same moment, so nothing runs the other way and no second light is seen.
 *
 * <p>The light goes at the particle's speed, one measure for every ring ({@link #LIGHT}): a small ring's comes round more often. What is
 * seen goes by how often that is and by nothing else, since that is what an eye has to do with: up to {@link #ONE_LIGHT} times a second one light
 * on a dark ring, from {@link #STAYS_LIT} on a ring that stays lit behind it and gets the brighter the faster it goes, from {@link #EVEN} on
 * one even light all the way round. Three flashes a second at one place are the most that is held to be safe for people who get fits from them, and a
 * flash is a tenth of a screen's whole luminance: where the light comes by more often it is less than that over what it leaves behind.
 *
 * <p>A place on the way round is its distance in blocks from the middle of the box they meet in, the way the light goes.
 */
public final class BeamLight {
    /** Blocks a second at the speed of light: as many as light goes metres, divided by this. */
    static final double LIGHT = 299_792_458 / 130_000.0;
    /** Rounds a second up to which it is one light on a dark ring, from which on the ring stays lit behind it, and from which on it is lit evenly. */
    public static final double ONE_LIGHT = 2;
    public static final double STAYS_LIT = 3;
    public static final double EVEN = 20;
    /** From so many rounds a second up to where the ring stays lit the light's own passes are all the flashes a place may have in a second. */
    private static final double BUSY = 1.9;
    /** What is left of a collision's waves then. */
    static final float HUSHED = 0.1F;
    /** A ring that runs down is as much slower after a second. */
    private static final double SLOWS = 1.1;
    /** How bright the ring is where the light is not when it begins to stay lit, and how much brighter the light is there: less and less from then on. */
    private static final double LIT = 0.55;
    private static final double OVER = 0.06;
    /** Rounds a second from which on a light that starts has all its strength. */
    private static final double FULL_STRENGTH = 0.3;
    /** Rounds a second the light is shown to go at most for who has the game's own flashes hidden. */
    public static final double CALM = 1;
    /** Where the glass of the tube begins, in blocks from the middle of the detector: a light is there when its particle starts. */
    public static final double DOOR = 1.5;
    public static final double AHEAD = 0.5;

    /** Ticks and blocks of the camera's shake, and its degrees right at the detector. */
    public static final int SHAKE_TICKS = 8;
    public static final double SHAKE_REACH = 16;
    private static final double SHAKE_DEGREES = 0.4;
    /** A collision this many ticks after the last one shakes with all it has, a sooner one less by as much. */
    private static final double SHAKE_APART = 60;

    private BeamLight() {
    }

    /** How often a second the light comes round at a share of the speed of light, on a way round of so many blocks. */
    public static double rounds(double speed, double round) {
        return LIGHT * speed / round;
    }

    /** Blocks a tick the light goes at a share of the speed of light, in every ring. */
    public static double pace(double speed) {
        return LIGHT * speed / 20;
    }

    /** The same as it is shown: {@code calm} for who has flashes hidden. */
    public static double pace(double speed, double round, boolean calm) {
        return calm ? Math.min(pace(speed), CALM * round / 20) : pace(speed);
    }

    /** How strong the whole light is at so many rounds a second: none at rest. */
    public static float strength(double rounds) {
        return smooth(0, FULL_STRENGTH, rounds);
    }

    /** How bright the ring is where the light has been and is not, 0 to 1, at so many rounds a second. */
    public static float behind(double rounds) {
        return smooth(ONE_LIGHT, STAYS_LIT, rounds) * (float) Mth.lerp(on(rounds), LIT, 1);
    }

    /** How bright the light itself is at so many rounds a second. */
    public static float head(double rounds) {
        float stays = smooth(ONE_LIGHT, STAYS_LIT, rounds);
        return behind(rounds) + Mth.lerp(stays, 1, (float) (OVER * (1 - on(rounds))));
    }

    /**
     * Whether the light flashes as often as it may at so many rounds a second, or will within a second: if nothing drives it any more, or if it is
     * {@code more} a second faster each second and the next one starts as that did.
     */
    static boolean busy(double rounds, double more) {
        return rounds > BUSY && rounds < SLOWS * STAYS_LIT || more > BUSY;
    }

    /** From nought where the ring begins to stay lit to one where it is lit evenly. */
    private static double on(double rounds) {
        return Math.clamp((rounds - STAYS_LIT) / (EVEN - STAYS_LIT), 0.0, 1.0);
    }

    /** How long the tail of the light is, in blocks: three ticks of its way, and no longer than where the ring stays lit. */
    public static double tail(Moment moment) {
        return 1.2 + 3 * Math.min(pace(moment.speed()), STAYS_LIT * moment.round() / 20);
    }

    /** How bright the tube is at a place, 0 to 1. */
    public static float tube(double place, Moment moment) {
        double round = moment.round();
        double rounds = moment.rounds();
        float head = head(rounds);
        if (moment.even()) {
            return head;
        }
        double behind = Mth.positiveModulo(moment.phase() - place, round);
        // It starts in the detector: before its first round is over nothing of it is on the other side of that.
        boolean been = moment.hasBeen(behind);
        double left = been ? Math.max(0, 1 - behind / tail(moment)) : 0;
        double coming = Math.max(0, 1 - (round - behind) / AHEAD);
        return Mth.lerp((float) Math.max(left * left, coming), been ? behind(rounds) : 0, head);
    }

    /**
     * How bright the wave is that runs from the detector both ways round when the other particle is let in and they collide. It comes up in the tube where the
     * two shock waves end ({@link CollisionLight#REACH}), so that no place sees both: that would be two flashes.
     */
    public static float wave(double place, double round, double ticks) {
        double front = ticks / WAVE_TICKS * (round / 2 + 3);
        double away = Math.min(place, round - place);
        double off = (away - front) / 2.5;
        return ticks < 0 || ticks >= WAVE_TICKS ? 0
                : (float) (Math.exp(-off * off) * (1 - ticks / WAVE_TICKS * 0.6)) * smooth(CollisionLight.REACH, CollisionLight.REACH + 3, away);
    }

    public static final int WAVE_TICKS = 12;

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
