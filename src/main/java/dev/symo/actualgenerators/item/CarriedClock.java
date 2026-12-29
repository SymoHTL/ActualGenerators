package dev.symo.actualgenerators.item;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

/**
 * The clock of what a player wears and carries: the server's ticks. The world's own time stands still while the world is frozen
 * ({@code /tick freeze}) and its players go on. By that time the suit's pass of once a second came either with every tick or not
 * at all: a flight for twenty times its price or for none.
 */
public final class CarriedClock {
    private CarriedClock() {
    }

    /** Counted from the start of the server, so nothing of it is written down. On a client it stands. */
    public static long now(Player player) {
        MinecraftServer server = player.getServer();
        return server == null ? 0 : server.getTickCount();
    }
}
