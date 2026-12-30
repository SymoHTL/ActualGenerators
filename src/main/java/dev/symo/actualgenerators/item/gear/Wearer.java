package dev.symo.actualgenerators.item.gear;

import com.google.common.collect.MapMaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What the suit remembers of the player who wears it from one event to the next. Nothing of it is saved: whoever respawns or
 * comes back starts with a clean one.
 */
final class Wearer {
    /** By the player itself and not by its number, which whoever respawns takes over. */
    private static final Map<ServerPlayer, Wearer> WEARERS = new MapMaker().weakKeys().makeMap();

    /** No entity has this number. */
    static final int NOBODY = -1;

    /** When the Purifier was last paid for keeping one of these off. */
    final Map<Holder<MobEffect>, Long> keptOffAt = new HashMap<>();
    /** The last fire the Heat Guard was paid for: when, and how much of it. */
    long burnedAt = Long.MIN_VALUE / 2;
    float burned;
    /** When Fins last took away something that slows. */
    long finsAt = Long.MIN_VALUE / 2;
    /** When a blow last reached the player: a death in the same tick came of it. */
    long struckAt = Long.MIN_VALUE / 2;
    /** Blocks the Spring added to the jump the player is in. */
    double leapt;
    /** The block the player clicked last, where only the Long Reach reaches it, and when. */
    @Nullable BlockPos far;
    long farAt;
    /** Whom the player hit or used last, by the entity's number, where only the Long Reach reaches them, and when. */
    int farMob = NOBODY;
    long farMobAt;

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
