package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.config.ServerConfig;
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
 * <p>The same ladder serves the machines and the Logic Port pads, because it is the same item and a
 * player should not have to learn two of them. On a machine it multiplies speed and batch size; on
 * a pad it is the rate: items a second, millibuckets or FE a tick, carried as one send every
 * {@link #linkDelayTicks} ticks (Symo's numbers, 2026-12-11, set against the pipes of his pack).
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
    /** Items a second; millibuckets a tick; FE a tick: four times a step, energy sixteen. */
    public static final int[] LINK_ITEMS_PER_SECOND = {8, 32, 128, 512, 2_048, 8_192};
    public static final int[] LINK_MILLIBUCKETS_PER_TICK = {256, 1_024, 4_096, 16_384, 65_536, 262_144};
    public static final int[] LINK_ENERGY_PER_TICK = {2_048, 32_768, 524_288, 8_388_608, 134_217_728, Integer.MAX_VALUE};
    /**
     * The shortest wait between sends. Items go in lots a fifth of a second apart, so every rate
     * above is a whole number of items a send; fluids and energy go every tick at the top.
     */
    public static final int[] LINK_ITEM_DELAY = {10, 5, 5, 5, 5, 5};
    public static final int[] LINK_DELAY = {10, 8, 5, 2, 1, 1};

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

    /** How much faster a machine of this grade works, at the same energy per operation. */
    public double speedMultiplier() {
        return ServerConfig.tierValue(ServerConfig.MACHINE_TIER_SPEED_MULTIPLIER, ordinal(), SPEED);
    }

    /**
     * How much more a machine of this grade does in one operation.
     *
     * <p>Batch, never a second processing line: one operation a tick stays one operation a tick,
     * so a big machine costs the server exactly what a small one does.
     */
    public int batchMultiplier() {
        return ServerConfig.tierValue(ServerConfig.MACHINE_TIER_BATCH_MULTIPLIER, ordinal(), BATCH);
    }

    /**
     * What a pad of this grade moves of a kind at its fastest: items a SECOND, millibuckets or FE
     * a TICK, the units each kind's pipes are rated in. Redstone is not moved and reads as items.
     */
    public int linkRate(@Nullable TransferKind kind) {
        if (kind == TransferKind.FLUID) {
            return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_MILLIBUCKETS_PER_TICK, ordinal(), LINK_MILLIBUCKETS_PER_TICK));
        }
        if (kind == TransferKind.ENERGY) {
            return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_ENERGY_PER_TICK, ordinal(), LINK_ENERGY_PER_TICK));
        }
        return Math.max(1, ServerConfig.tierValue(ServerConfig.LINK_TIER_ITEMS_PER_SECOND, ordinal(), LINK_ITEMS_PER_SECOND));
    }

    /** The shortest wait between sends a pad of this grade allows for a kind, in ticks. */
    public int linkDelayTicks(@Nullable TransferKind kind) {
        boolean items = kind == null || kind == TransferKind.ITEM;
        return Math.max(1, items
                ? ServerConfig.tierValue(ServerConfig.LINK_TIER_ITEM_DELAY_TICKS, ordinal(), LINK_ITEM_DELAY)
                : ServerConfig.tierValue(ServerConfig.LINK_TIER_DELAY_TICKS, ordinal(), LINK_DELAY));
    }

    /**
     * The most one send of a pad of this grade carries: the rate over the shortest wait, so a pad
     * sending as often as its grade lets it moves exactly {@link #linkRate}. Never under one.
     */
    public long linkAmount(@Nullable TransferKind kind) {
        long perWait = (long) linkRate(kind) * linkDelayTicks(kind);
        boolean items = kind == null || kind == TransferKind.ITEM;
        return Math.max(1, items ? perWait / 20 : perWait);
    }
}
