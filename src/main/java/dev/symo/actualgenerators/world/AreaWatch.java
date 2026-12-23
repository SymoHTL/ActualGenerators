package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.ActualGenerators;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tells a machine that works an area that something in it changed, so none of them walks its box
 * over and over to find out. The game says so itself, twice: every block that tells its
 * neighbours it changed, and every plant that grows.
 *
 * <p>Cost: a change anywhere costs two map reads. One inside a machine's box costs that machine one
 * look at one position ({@link SearchingMachineBlockEntity#noticed}).
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class AreaWatch {
    /** The machines whose box reaches into a chunk, by level and chunk. */
    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<List<SearchingMachineBlockEntity>>> WATCHED =
            new IdentityHashMap<>();

    private AreaWatch() {
    }

    static void add(SearchingMachineBlockEntity machine, LevelAccessor level, BoundingBox box) {
        Long2ObjectOpenHashMap<List<SearchingMachineBlockEntity>> chunks =
                WATCHED.computeIfAbsent(level, any -> new Long2ObjectOpenHashMap<>());
        forEachChunk(box, chunk -> {
            List<SearchingMachineBlockEntity> there = chunks.get(chunk);
            if (there == null) {
                there = new ArrayList<>(1);
                chunks.put(chunk, there);
            }
            there.add(machine);
        });
    }

    static void remove(SearchingMachineBlockEntity machine, LevelAccessor level, BoundingBox box) {
        Long2ObjectOpenHashMap<List<SearchingMachineBlockEntity>> chunks = WATCHED.get(level);
        if (chunks == null) {
            return;
        }
        forEachChunk(box, chunk -> {
            List<SearchingMachineBlockEntity> there = chunks.get(chunk);
            if (there != null && there.remove(machine) && there.isEmpty()) {
                chunks.remove(chunk);
            }
        });
        if (chunks.isEmpty()) {
            WATCHED.remove(level);
        }
    }

    private static void forEachChunk(BoundingBox box, java.util.function.LongConsumer each) {
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) {
                each.accept(ChunkPos.asLong(x, z));
            }
        }
    }

    /** In how many chunks a machine is told of a change: for a test that it lets go of the ones it had. */
    public static int chunksWatchedFor(SearchingMachineBlockEntity machine) {
        int chunks = 0;
        for (Long2ObjectOpenHashMap<List<SearchingMachineBlockEntity>> level : WATCHED.values()) {
            for (List<SearchingMachineBlockEntity> there : level.values()) {
                chunks += there.contains(machine) ? 1 : 0;
            }
        }
        return chunks;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        tell(event.getLevel(), event.getPos(), event.getState());
    }

    @SubscribeEvent
    public static void onCropGrown(CropGrowEvent.Post event) {
        tell(event.getLevel(), event.getPos(), event.getLevel().getBlockState(event.getPos()));
    }

    /** Bone meal grows a plant without a word: whatever it does is done by the machine's next tick. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBonemeal(BonemealEvent event) {
        tell(event.getLevel(), event.getPos(), null);
    }

    /** A level that is gone keeps no machine alive. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            WATCHED.remove(event.getLevel());
        }
    }

    private static void tell(LevelAccessor level, BlockPos pos, @Nullable BlockState state) {
        // Bone meal and a level's end are said on the client's thread too, in a world of one's own.
        if (level.isClientSide()) {
            return;
        }
        Long2ObjectOpenHashMap<List<SearchingMachineBlockEntity>> chunks = WATCHED.get(level);
        List<SearchingMachineBlockEntity> there = chunks == null ? null : chunks.get(ChunkPos.asLong(pos));
        if (there == null) {
            return;
        }
        // By index: what a machine is told never adds or takes one, it only notes a position.
        for (int index = 0; index < there.size(); index++) {
            there.get(index).noticed(pos, state);
        }
    }
}
