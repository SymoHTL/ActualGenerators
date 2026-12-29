package dev.symo.actualgenerators.item.gear;

import com.google.common.collect.MapMaker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What the suit remembers of the player who wears it from one event to the next. Nothing of it is saved: whoever respawns or
 * comes back starts with a clean one.
 */
final class Wearer {
    /** By the player itself and not by its number, which whoever respawns takes over. */
    private static final Map<ServerPlayer, Wearer> WEARERS = new MapMaker().weakKeys().makeMap();

    /** How many of the player's yellow half hearts are the Shield's. */
    float shield;
    /** Those of them that step aside for an Absorption, until the next tick ({@link Shield#onEffect}). */
    float aside;
    /** When something last hurt the player. */
    long hurtAt;
    /** The last fire the Heat Guard was paid for: when, and how much of it. */
    long burnedAt = Long.MIN_VALUE / 2;
    float burned;
    /** When Fins last took away something that slows. */
    long finsAt = Long.MIN_VALUE / 2;
    /** Blocks the Spring added to the jump the player is in. */
    double leapt;
    /** The block the player clicked last, where only the Long Reach reaches it, and when. */
    @Nullable BlockPos far;
    long farAt;

    private Wearer() {
    }

    static Wearer of(ServerPlayer player) {
        return WEARERS.computeIfAbsent(player, who -> new Wearer());
    }

    /** What is remembered of this player, or null. */
    static @Nullable Wearer known(ServerPlayer player) {
        return WEARERS.get(player);
    }
}
