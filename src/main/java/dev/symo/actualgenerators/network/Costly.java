package dev.symo.actualgenerators.network;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What a click may cost the server: one that looks through a whole box of blocks, or walks a wall of
 * pads, is answered a few times a tick for each player and not as often as a client sends it. No hand
 * is that quick. Server thread only.
 */
public final class Costly {
    /** So many such clicks of one player are answered in a tick. */
    public static final int A_TICK = 8;

    private static final Map<ServerPlayer, Asked> ASKED = new WeakHashMap<>();

    private record Asked(int tick, int times) {
    }

    private Costly() {
    }

    /** Whether this one is answered; asking counts. */
    public static boolean allows(ServerPlayer player) {
        int now = player.server.getTickCount();
        Asked before = ASKED.get(player);
        int times = before == null || before.tick != now ? 1 : before.times + 1;
        ASKED.put(player, new Asked(now, times));
        return times <= A_TICK;
    }
}
