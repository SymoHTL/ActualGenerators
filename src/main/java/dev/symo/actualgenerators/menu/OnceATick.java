package dev.symo.actualgenerators.menu;

import net.minecraft.server.level.ServerPlayer;

/**
 * What an open window looks up and tells once a tick. The game calls {@code broadcastChanges} every tick, and again after
 * every click it answers: a client that sends a thousand clicks in a tick is not told a thousand times. Server thread only.
 */
final class OnceATick {
    private int last = -1;

    /** Whether this is the first time in this tick; asking counts. */
    boolean now(ServerPlayer viewer) {
        int tick = viewer.server.getTickCount();
        if (tick == last) {
            return false;
        }
        last = tick;
        return true;
    }
}
