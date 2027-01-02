package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

/**
 * All there is to a black hole but the place it is in: how large it is, in per cent of the largest there is, how much of what it ate it has
 * yet to swallow, and how closely a pebble has to pass it to split. The same whether it is loose or in a cell, and handed from the one to
 * the other. The last of these no client is ever told: how the pebbles fly is all there is to go by.
 *
 * <p>It can only swallow so much in a tick, more the larger it is. What it eats faster than that piles up, and with too much of it piled up
 * it falls in on itself. The largest there is has no room left at all: what is thrown to it then lies on it for good, and it does not take
 * much of that.
 */
public final class HoleMass {
    public static final double LARGEST = 100;
    /** What a cell without a hole has in it. */
    public static final HoleMass NONE = new HoleMass(0);

    private static final String KEY_SIZE = "Size";
    private static final String KEY_PILED = "PiledUp";
    private static final String KEY_OVERFED = "Overfed";
    private static final String KEY_SPLITS = "SplitsAt";

    private double size;
    private double piled;
    /** What it was thrown and had no room for. */
    private double overfed;
    /** How far from the middle a pebble splits, in times the radius of the ball. */
    private double splitsAt = Double.NaN;

    public HoleMass(double size) {
        this.size = Math.clamp(size, 0, LARGEST);
    }

    /** As large as one is when it is born. */
    public static HoleMass born() {
        return new HoleMass(ServerConfig.valueOr(ServerConfig.HOLE_BORN_SIZE, 30.0));
    }

    public double size() {
        return size;
    }

    /** Blocks and items it ate and has not swallowed yet. */
    public double piled() {
        return piled;
    }

    /** What piles up past this makes it fall in on itself. */
    public static int piledAtMost() {
        return ServerConfig.valueOr(ServerConfig.HOLE_PILED_UP, 600);
    }

    /** So many blocks or items more in it. */
    public void eat(long things) {
        feed(things);
        piled += things;
    }

    /** What is thrown to it, or put into its reach once it has eaten that empty: what makes it no larger any more stays with it. */
    public void throwIn(long things) {
        double each = ServerConfig.valueOr(ServerConfig.HOLE_SIZE_PER_THING, 0.02);
        double room = LARGEST - size;
        eat(things);
        if (each > 0) {
            overfed += Math.clamp(things - room / each, 0, things);
        }
    }

    /** What the largest hole can be thrown before it falls in on itself. */
    public static int overfedAtMost() {
        return ServerConfig.valueOr(ServerConfig.HOLE_OVERFED, 256);
    }

    /** The same in a cell, which holds it together: nothing piles up. */
    public void feed(long things) {
        grow(things * ServerConfig.valueOr(ServerConfig.HOLE_SIZE_PER_THING, 0.02));
    }

    public void grow(double percent) {
        resize(size + percent);
    }

    public void resize(double percent) {
        size = Math.clamp(percent, 0, LARGEST);
        if (size < LARGEST - 1) {
            overfed = 0;
        }
    }

    /** One tick of swallowing. */
    public void swallow() {
        piled = Math.max(0, piled - size * ServerConfig.valueOr(ServerConfig.HOLE_SWALLOW_PER_PERCENT, 0.25));
    }

    /** What a hole loses by itself in so many ticks. */
    public void fade(int ticks) {
        grow(-(double) ticks / ServerConfig.valueOr(ServerConfig.HOLE_SHRINK_TICKS, 72_000));
    }

    public boolean ateTooFast() {
        return piled > piledAtMost() || overfed > overfedAtMost();
    }

    public boolean isTooSmall() {
        return size < ServerConfig.valueOr(ServerConfig.HOLE_FADE_SIZE, 5.0);
    }

    // ------------------------------------------------------------------ what a pebble does

    /** Where a pebble splits, drawn the first time anybody asks. Server only. */
    public double splitsAt(RandomSource random) {
        if (Double.isNaN(splitsAt)) {
            splitsAt = nearestSplit() + random.nextDouble() * (farthestSplit() - nearestSplit());
        }
        return splitsAt;
    }

    public void splitAt(double radii) {
        splitsAt = radii;
    }

    /** Whether a pebble splits that came as near as that, in times the radius of the ball. */
    public boolean splitsAt(double passed, RandomSource random) {
        return Math.abs(passed - splitsAt(random)) <= splitsWithin();
    }

    /** How far to either side of that place: the larger the hole, the further. */
    public double splitsWithin() {
        return ServerConfig.valueOr(ServerConfig.PEBBLE_SPLITS_HALF, 0.55)
                + ServerConfig.valueOr(ServerConfig.PEBBLE_SPLITS_HALF_PER_PERCENT, 0.006) * size;
    }

    /** After a pebble split: another place, and never one so near that the same shot hits again for sure. */
    public void moveSplit(RandomSource random) {
        double nearest = nearestSplit();
        double farthest = farthestSplit();
        double move = ServerConfig.valueOr(ServerConfig.PEBBLE_SPLITS_MOVE, 0.8);
        double was = splitsAt(random);
        double below = Math.max(0, was - move - nearest);
        double above = Math.max(0, farthest - was - move);
        if (below + above <= 0) {
            // Nowhere is as far away as that: as far as it goes.
            splitsAt = was - nearest > farthest - was ? nearest : farthest;
            return;
        }
        double at = random.nextDouble() * (below + above);
        splitsAt = at < below ? nearest + at : was + move + (at - below);
    }

    private static double nearestSplit() {
        return ServerConfig.valueOr(ServerConfig.PEBBLE_SPLITS_NEAREST, 2.8);
    }

    private static double farthestSplit() {
        return Math.max(nearestSplit(), ServerConfig.valueOr(ServerConfig.PEBBLE_SPLITS_FARTHEST, 6.0));
    }

    // ------------------------------------------------------------------ what is seen of it

    /** The black ball's radius in blocks, the same whether it is loose or in a cell: the largest is seen 1.48 blocks out, and a cell has room for 1.5. */
    public double radius() {
        return 0.25 + 0.0032 * size;
    }

    // ------------------------------------------------------------------ persistence

    /** All a client is told of it. */
    public CompoundTag told() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(KEY_SIZE, size);
        return tag;
    }

    /** For the disk. What a client is told is the size and nothing else. */
    public CompoundTag save(RandomSource random) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(KEY_SIZE, size);
        tag.putDouble(KEY_PILED, piled);
        tag.putDouble(KEY_OVERFED, overfed);
        tag.putDouble(KEY_SPLITS, splitsAt(random));
        return tag;
    }

    /** Any number may stand in a save: one that is none is the one of a hole just born. */
    public static HoleMass load(CompoundTag tag) {
        double saved = tag.getDouble(KEY_SIZE);
        HoleMass mass = Double.isFinite(saved) && saved > 0 ? new HoleMass(saved) : born();
        double piled = tag.getDouble(KEY_PILED);
        mass.piled = Double.isFinite(piled) ? Math.clamp(piled, 0, piledAtMost()) : 0;
        double overfed = tag.getDouble(KEY_OVERFED);
        mass.overfed = Double.isFinite(overfed) ? Math.clamp(overfed, 0, overfedAtMost()) : 0;
        double splits = tag.getDouble(KEY_SPLITS);
        mass.splitsAt = splits >= nearestSplit() && splits <= farthestSplit() ? splits : Double.NaN;
        return mass;
    }
}
