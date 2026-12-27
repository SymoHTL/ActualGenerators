package dev.symo.actualgenerators.compat.advancedrocketry;

import dev.symo.actualgenerators.compat.StructurePorts;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.LiveChunks;
import advRocketry.processing.MultiblockMachine;
import advRocketry.processing.PortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Advanced Rocketry's processing machines, whose items and fluids go in through hatches of their
 * own. A hatch does not know its controller there; the controller lists its hatches. So the
 * controller of a hatch is looked for once, among the block entities of the chunks round it, and
 * kept for as long as it still lists the hatch. A hatch no machine has claimed is never searched
 * for. Loaded only behind {@code ModList.isLoaded("adv_rocketry")}.
 */
public final class AdvancedRocketryCompat extends StructurePorts {
    private final Map<Level, Map<BlockPos, BlockPos>> found = new WeakHashMap<>();

    private AdvancedRocketryCompat() {
        super("Advanced Rocketry");
    }

    public static void init() {
        WholePush.ask(new AdvancedRocketryCompat());
    }

    @Override
    protected boolean port(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PortBlockEntity;
    }

    @Override
    protected @Nullable BlockPos structure(Level level, BlockPos port) {
        if (!(level.getBlockEntity(port) instanceof PortBlockEntity) || !MultiblockMachine.isPartClaimed(level, port)) {
            return null;
        }
        Map<BlockPos, BlockPos> known = found.computeIfAbsent(level, key -> new HashMap<>());
        BlockPos controller = known.get(port);
        if (controller != null && LiveChunks.isThere(level, controller) && lists(level.getBlockEntity(controller), port)) {
            return controller;
        }
        controller = search(level, port);
        if (controller == null) {
            known.remove(port);
        } else {
            known.put(port.immutable(), controller);
        }
        return controller;
    }

    private static @Nullable BlockPos search(Level level, BlockPos port) {
        int chunkX = SectionPos.blockToSectionCoord(port.getX());
        int chunkZ = SectionPos.blockToSectionCoord(port.getZ());
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (lists(entity, port)) {
                        return entity.getBlockPos();
                    }
                }
            }
        }
        return null;
    }

    private static boolean lists(@Nullable BlockEntity entity, BlockPos port) {
        return entity instanceof MultiblockMachine machine && machine.menuPorts().contains(port);
    }
}
