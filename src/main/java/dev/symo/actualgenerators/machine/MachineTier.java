package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadChannel;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The grade of a block itself: iron, gold, diamond, netherite, the ladder every pack already
 * teaches, and ultimate past it, made with a Nether Star. One item goes into the block and the block gets better at what it does, Mekanism's way,
 * rather than a row of upgrades that each buy one thing.
 *
 * <p>A tier is not an upgrade and does not behave like one. Upgrades are traded against energy:
 * speed costs power superlinearly, so a fast machine is an expensive machine. A tier raises the
 * base stats at the same price per operation, which is what makes the ladder worth climbing at all.
 *
 * <p>The same ladder serves the machines and the Logic Pads, because it is the same item and a
 * player should not have to learn two of them. On a machine it multiplies speed and batch size; on
 * a pad it is the rate: items a second, millibuckets or FE a tick, carried as one send every
 * {@link #linkDelayTicks} ticks (numbers set against the pipes of a modpack).
 *
 * <p>Every number is config, per tier, as a list read by ordinal.
 */
public enum MachineTier {
    NONE,
    IRON,
    GOLD,
    DIAMOND,
    NETHERITE,
    ULTIMATE;

    /** What each list means before the config has loaded, which is datagen and early startup. */
    public static final double[] SPEED = {1.0, 2.0, 4.0, 8.0, 12.0, 12.0};
    public static final int[] BATCH = {1, 1, 2, 2, 3, 6};
    /**
     * Items a second; millibuckets a tick; FE a tick: four times a step, energy sixteen. From iron
     * up the items are a whole number a TICK (2, 8, 32, 128, 512), so a pad set to send every tick
     * moves its whole rate and the tier's tooltip reads without a fraction such as 409.6.
     */
    public static final int[] LINK_ITEMS_PER_SECOND = {8, 40, 160, 640, 2_560, 10_240};
    public static final int[] LINK_MILLIBUCKETS_PER_TICK = {256, 1_024, 4_096, 16_384, 65_536, 262_144};
    public static final int[] LINK_ENERGY_PER_TICK = {2_048, 32_768, 524_288, 8_388_608, 134_217_728, Integer.MAX_VALUE};
    /**
     * The wait between sends a pad STARTS with: items in lots a fifth of a second apart, since few
     * big sends cost the server less than many small ones. Never under {@link #LINK_SHORTEST_DELAY}.
     */
    public static final int[] LINK_ITEM_DELAY = {10, 5, 5, 5, 5, 5};
    public static final int[] LINK_DELAY = {10, 8, 5, 2, 1, 1};
    /**
     * The shortest wait of a tier, for every kind: 20 ticks with no upgrade, 15 with iron, 10 with gold, 5 with
     * diamond, and only netherite goes down to 1. The rate stays what it is, so a send grows with the wait.
     * Until 2026-12-31 a pad of iron went down to one tick.
     */
    public static final int[] LINK_SHORTEST_DELAY = {20, 15, 10, 5, 1, 1};

    public static MachineTier byOrdinal(int ordinal) {
        MachineTier[] tiers = values();
        return tiers[Math.clamp(ordinal, 0, tiers.length - 1)];
    }

    public boolean isAbove(MachineTier other) {
        return ordinal() > other.ordinal();
    }

    /** "Iron", "Netherite", or "No tier". */
    public Component displayName() {
        return Component.translatable("gui.actualgenerators.tier." + name().toLowerCase(Locale.ROOT));
    }

    private static final double SLOWEST = 0.01;
    private static final double FASTEST = 1_000;
    private static final int LARGEST_BATCH = 1_000;

    /** How much faster a machine of this grade works, at the same energy per operation. */
    public double speedMultiplier() {
        double set = ServerConfig.tierValue(ServerConfig.MACHINE_TIER_SPEED_MULTIPLIER, ordinal(), SPEED);
        return within(set, SLOWEST, FASTEST);
    }

    /**
     * How much more a machine of this grade does in one operation.
     *
     * <p>Batch, never a second processing line: one operation a tick stays one operation a tick,
     * so a big machine costs the server exactly what a small one does.
     */
    public int batchMultiplier() {
        return (int) within(ServerConfig.tierValue(ServerConfig.MACHINE_TIER_BATCH_MULTIPLIER, ordinal(), BATCH), 1, LARGEST_BATCH);
    }

    /** A number out of the config, brought to what a machine still runs with: at none it stands still for good, and below none it pays. */
    public static double within(double set, double least, double most) {
        return set >= least ? Math.min(set, most) : least;
    }

    /**
     * What a pad of this grade moves of a kind at its fastest: items a SECOND, millibuckets or FE
     * a TICK, the units each kind's pipes are rated in. A chemical moves at a fluid's rate.
     * Redstone is not moved and reads as items.
     */
    public int linkRate(@Nullable TransferKind kind) {
        if (kind != null && kind.inMillibuckets()) {
            return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_MILLIBUCKETS_PER_TICK, ordinal(), LINK_MILLIBUCKETS_PER_TICK));
        }
        if (kind == TransferKind.ENERGY) {
            return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_ENERGY_PER_TICK, ordinal(), LINK_ENERGY_PER_TICK));
        }
        return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_ITEMS_PER_SECOND, ordinal(), LINK_ITEMS_PER_SECOND));
    }

    /** The wait between sends a pad of this grade starts with for a kind, in ticks: none its window can not set, longer or shorter. */
    public int linkDelayTicks(@Nullable TransferKind kind) {
        boolean items = kind == null || kind == TransferKind.ITEM;
        return Math.clamp(items
                ? ServerConfig.tierValue(ServerConfig.LINK_TIER_ITEM_DELAY_TICKS, ordinal(), LINK_ITEM_DELAY)
                : ServerConfig.tierValue(ServerConfig.LINK_TIER_DELAY_TICKS, ordinal(), LINK_DELAY), shortestDelay(), PadChannel.MAX_DELAY_TICKS);
    }

    private int shortestDelay() {
        return Math.clamp(ServerConfig.tierValue(ServerConfig.LINK_TIER_SHORTEST_DELAY_TICKS, ordinal(), LINK_SHORTEST_DELAY),
                1, PadChannel.MAX_DELAY_TICKS);
    }

    /**
     * The shortest wait a player may set: the tier's own ({@link #LINK_SHORTEST_DELAY}), or the first in which one unit of the kind
     * (an item, a bucket's worth of fluid, 1,000 FE, {@link PadChannel#unitFor}) fits the rate where a config makes that longer, so
     * the shortest wait still sends something. Never longer than the wait a pad starts with.
     */
    public int linkDelayFloor(@Nullable TransferKind kind) {
        long rate = linkRate(kind);
        long first = ((long) PadChannel.unitFor(kind) * ticksOfARate(kind) + rate - 1) / rate;
        return (int) Math.clamp(Math.max(first, shortestDelay()), 1, linkDelayTicks(kind));
    }

    /** The most one send of a pad of this grade carries at the wait it starts with. */
    public long linkAmount(@Nullable TransferKind kind) {
        return linkAmount(kind, linkDelayTicks(kind));
    }

    /**
     * The most one send carries at a wait of {@code delay} ticks: the rate over that wait in whole
     * units, so a pad at any wait from its shortest to the one it starts with moves {@link #linkRate} and no
     * more. A longer wait carries what the starting wait does (waiting longer is the player's way
     * to move less). Never under one unit of the kind.
     */
    public long linkAmount(@Nullable TransferKind kind, int delay) {
        long perWait = (long) linkRate(kind) * Math.clamp(delay, 1, linkDelayTicks(kind)) / ticksOfARate(kind);
        return Math.max(PadChannel.unitFor(kind), perWait);
    }

    /** Ticks the rate of a kind is counted over: a second for items, a tick for the rest. */
    private static int ticksOfARate(@Nullable TransferKind kind) {
        return kind == null || kind == TransferKind.ITEM ? 20 : 1;
    }
}
