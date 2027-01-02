package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.world.phys.Vec3;

/**
 * How what a Slingshot shot flies past a black hole: how fast it is shot, how its way is bent, and how near to the middle it came. Numbers
 * alone, the same on both sides of the game; what stands in its way is {@link ShotPebble}'s, and where a pebble splits is {@link HoleMass}'s.
 *
 * <p>It is pulled with {@code pebbleBent} times the ball's radius over the square of its distance, which is how anything falls: a fast one
 * goes nearly straight, a slow one round a corner, and one that is too slow to get away again falls in.
 */
public final class PebbleFlight {
    /** So near to a hole a tick is flown in parts: in a whole one it goes further than the ball is wide. In blocks. */
    public static final double FINE_WITHIN = 8;
    private static final int PARTS = 16;
    /** So near to a hole nothing else pulls at it, and no air slows it: what it does there is the hole's doing. In blocks. */
    public static final double WEIGHTLESS_WITHIN = 24;
    /** Once it is past it goes on under the hole until it is out of the corner of a cell, and then it falls down like any stone. */
    public static final double DONE_WITHIN = 5;

    /** What became of it in one part of a tick. */
    public enum Goes {
        ON,
        /** Into the ball. */
        IN,
        /** It was as near as it gets in this very moment, and flies away again. */
        PAST,
        /** The same, and it is too slow to get away: it would come back. */
        CAUGHT
    }

    /** Where it is, from the middle of the hole, and how many blocks it goes in a tick, after one part of it. */
    public record Step(Vec3 at, Vec3 way, Goes goes) {
    }

    private double nearest = Double.MAX_VALUE;
    private boolean cameNearer;
    private boolean over;

    /** How far it is drawn after so many ticks, from 0 to 1. */
    public static float drawn(float ticks) {
        return Math.clamp(ticks / ServerConfig.valueOr(ServerConfig.SLINGSHOT_DRAW_TICKS, 20), 0.0F, 1.0F);
    }

    /** How many blocks a tick it flies, shot with a Slingshot drawn that far. */
    public static double speed(float drawn) {
        double slowest = ServerConfig.valueOr(ServerConfig.SLINGSHOT_SLOWEST, 0.5);
        return slowest + drawn * (Math.max(slowest, ServerConfig.valueOr(ServerConfig.SLINGSHOT_FASTEST, 1.6)) - slowest);
    }

    /** In how many parts a tick is flown that far from the middle. */
    public static int parts(double far) {
        return far < FINE_WITHIN ? PARTS : 1;
    }

    /** It was as near as it gets, and what comes of that is settled. */
    public boolean isOver() {
        return over;
    }

    /** How near to the middle it came, in blocks. */
    public double nearest() {
        return nearest;
    }

    /**
     * One part of a tick.
     *
     * @param at     where it is, from the middle of the hole
     * @param way    how far it goes in a whole tick
     * @param radius of the black ball, in blocks
     * @param part   of a tick
     */
    public Step step(Vec3 at, Vec3 way, double radius, double part) {
        double pull = ServerConfig.valueOr(ServerConfig.PEBBLE_BENT, 2.0) * radius;
        double far = Math.max(at.length(), 1.0e-3);
        Vec3 bent = way.add(at.scale(-pull / (far * far * far) * part));
        Vec3 goes = bent.scale(part);
        Vec3 to = at.add(goes);
        cameNearer |= at.dot(bent) < 0;
        if (!cameNearer) {
            // Shot away from it: where it began is not how near it came.
            return new Step(to, bent, Goes.ON);
        }
        double length = goes.lengthSqr();
        double along = length > 0 ? Math.clamp(-at.dot(goes) / length, 0, 1) : 0;
        double passes = at.add(goes.scale(along)).length();
        if (passes < ServerConfig.valueOr(ServerConfig.PEBBLE_FALLS_IN, 1.9) * radius) {
            over = true;
            return new Step(to, bent, Goes.IN);
        }
        if (over) {
            return new Step(to, bent, Goes.ON);
        }
        nearest = Math.min(nearest, passes);
        over = to.dot(bent) >= 0;
        return new Step(to, bent, !over ? Goes.ON : bent.lengthSqr() < 2 * pull / Math.max(to.length(), 1.0e-3) ? Goes.CAUGHT : Goes.PAST);
    }

    // ------------------------------------------------------------------ persistence

    /** The three of them as one number for a save: nothing below zero is a distance. */
    double save() {
        return over ? -1 : cameNearer ? nearest : 0;
    }

    void load(double saved) {
        over = saved < 0;
        cameNearer = saved > 0 && Double.isFinite(saved);
        nearest = cameNearer ? saved : Double.MAX_VALUE;
    }
}
