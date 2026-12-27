package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * What a block hands out may reach over the edge of its chunk: a double chest's inventory is both halves. The game tells
 * whoever keeps such an inventory only when the block's own chunk goes. A chunk that goes therefore has everything kept
 * in the four beside it asked for anew, or a pad goes on with the half that is saved and gone: what it takes there is in
 * the world twice, and what it puts there is lost. Four look-ups a chunk, and nothing where nobody keeps anything.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ChunkEdgeEvents {
    private ChunkEdgeEvents() {
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ChunkPos gone = event.getChunk().getPos();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                level.invalidateCapabilities(new ChunkPos(gone.x + side.getStepX(), gone.z + side.getStepZ()));
            }
        }
    }
}
