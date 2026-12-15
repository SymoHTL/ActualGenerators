package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.config.ServerConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;
import java.util.List;

/**
 * What a machine that makes things draws: one of five figures, 20, 100, 500, 5,000 and 50,000
 * FE a tick for one operation, bare (Symo, 2026-12-15, {@code design/energy-tiers.md}; the
 * ladder came down that day from 20 / 200 / 2k / 20k / 200k, his "Smaller ladder", because the
 * smallest plants drew more than the early generators make). Every such machine names its tier
 * in its own config section and asks here; nothing else holds a price.
 */
public final class EnergyTier {
    /** The figures before the server config has loaded, and the shipped defaults. */
    private static final int[] DEFAULTS = {20, 100, 500, 5_000, 50_000};

    private EnergyTier() {
    }

    /** The shipped figures, tier 1 first: the server config's default list. */
    public static List<Integer> shipped() {
        return Arrays.stream(DEFAULTS).boxed().toList();
    }

    /** FE a tick of one operation at a tier, 1 to 5. */
    public static int perTick(int tier) {
        return Math.max(1, ServerConfig.tierValue(ServerConfig.ENERGY_TIER_PER_TICK, tier - 1, DEFAULTS));
    }

    /** FE a tick of one operation for the machine whose tier is this key. */
    public static int perTick(ModConfigSpec.IntValue machineTier, int fallbackTier) {
        return perTick(ServerConfig.valueOr(machineTier, fallbackTier));
    }
}
