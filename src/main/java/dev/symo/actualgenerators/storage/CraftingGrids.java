package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The crafting grid every player has at every Depot they crafted at, for as long as they are online: what is marked is
 * there again when the window is opened again. None of it is saved. Server thread only.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class CraftingGrids {
    /** At so many Depots one player has one; at another one more the one used longest ago is empty again. */
    private static final int MOST = 16;

    private static final Map<UUID, Map<GlobalPos, CraftingGrid>> OF = new HashMap<>();

    private CraftingGrids() {
    }

    public static CraftingGrid of(Player player, DepotBlockEntity depot) {
        Map<GlobalPos, CraftingGrid> own = OF.computeIfAbsent(player.getUUID(), id -> new LinkedHashMap<>(MOST, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<GlobalPos, CraftingGrid> eldest) {
                return size() > MOST;
            }
        });
        return own.computeIfAbsent(GlobalPos.of(player.level().dimension(), depot.getBlockPos()), at -> new CraftingGrid());
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        OF.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        OF.clear();
    }
}
