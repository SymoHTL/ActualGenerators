package dev.symo.actualgenerators.machine;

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
import java.util.Objects;

/**
 * Tells a block entity that something changed in the box it watches, so none of them walks that box
 * over and over to find out: a machine that works an area, and the controller of a multiblock. The
 * game says so itself, twice: every block that tells its neighbours it changed, and every plant
 * that grows.
 *
 * <p>Cost: a change anywhere costs two map reads. One in a chunk that a watched box reaches into
 * costs that watcher one look at one position ({@link Watcher#noticed}).
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class AreaWatch {
    /** The watchers whose box reaches into a chunk, by level and chunk. */
    private static final Map<LevelAccessor, Long2ObjectOpenHashMap<List<Watcher>>> WATCHED = new IdentityHashMap<>();

    /** Who is told. */
    public interface Watcher {
        /**
         * Something in a chunk the watched box reaches into is another block now, or about to be (no state: a plant
         * somebody just gave bone meal). Said in the middle of setting that block: noted, and nothing more.
         */
        void noticed(BlockPos pos, @Nullable BlockState state);
    }

    /** What one watcher is told of: a box, one at a time, or nothing. Never saved: it starts over after a load. */
    public static final class Watch {
        private final Watcher watcher;
        private @Nullable LevelAccessor level;
        private @Nullable BoundingBox box;
        /** The box and what lies around it: whose chunks it is told of. */
        private @Nullable BoundingBox told;

        public Watch(Watcher watcher) {
            this.watcher = watcher;
        }

        /** Watches this box from now on, or nothing for null; whether that is another one than before. */
        public boolean over(LevelAccessor level, @Nullable BoundingBox now) {
            return over(level, now, 0);
        }

        /** Told as well of the blocks this far around the box, which {@link #covers} does not count in. */
        public boolean over(LevelAccessor level, @Nullable BoundingBox now, int around) {
            BoundingBox all = now == null ? null : now.inflatedBy(around);
            if (Objects.equals(now, box) && Objects.equals(all, told)) {
                return false;
            }
            stop();
            if (all != null) {
                add(watcher, level, all);
                this.level = level;
                box = now;
                told = all;
            }
            return true;
        }

        public void stop() {
            if (told != null) {
                remove(watcher, level, told);
            }
            level = null;
            box = null;
            told = null;
        }

        public boolean covers(BlockPos pos) {
            return box != null && box.isInside(pos);
        }

        public boolean isOn() {
            return box != null;
        }
    }

    private AreaWatch() {
    }

    private static void add(Watcher watcher, LevelAccessor level, BoundingBox box) {
        Long2ObjectOpenHashMap<List<Watcher>> chunks = WATCHED.computeIfAbsent(level, any -> new Long2ObjectOpenHashMap<>());
        forEachChunk(box, chunk -> {
            List<Watcher> there = chunks.get(chunk);
            if (there == null) {
                there = new ArrayList<>(1);
                chunks.put(chunk, there);
            }
            there.add(watcher);
        });
    }

    private static void remove(Watcher watcher, LevelAccessor level, BoundingBox box) {
        Long2ObjectOpenHashMap<List<Watcher>> chunks = WATCHED.get(level);
        if (chunks == null) {
            return;
        }
        forEachChunk(box, chunk -> {
            List<Watcher> there = chunks.get(chunk);
            if (there != null && there.remove(watcher) && there.isEmpty()) {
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

    /** In how many chunks a watcher is told of a change: for a test that it lets go of the ones it had. */
    public static int chunksWatchedFor(Watcher watcher) {
        int chunks = 0;
        for (Long2ObjectOpenHashMap<List<Watcher>> level : WATCHED.values()) {
            for (List<Watcher> there : level.values()) {
                chunks += there.contains(watcher) ? 1 : 0;
            }
        }
        return chunks;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        tell(event.getLevel(), event.getPos(), event.getState());
    }

    /** Last of all: a mod may grow the plant on while it is told that it grew, and says nothing of that. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCropGrown(CropGrowEvent.Post event) {
        tell(event.getLevel(), event.getPos(), event.getLevel().getBlockState(event.getPos()));
    }

    /** Bone meal grows a plant without a word: whatever it does is done by the machine's next tick. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBonemeal(BonemealEvent event) {
        tell(event.getLevel(), event.getPos(), null);
    }

    /** A level that is gone keeps no watcher alive. */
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
        Long2ObjectOpenHashMap<List<Watcher>> chunks = WATCHED.get(level);
        List<Watcher> there = chunks == null ? null : chunks.get(ChunkPos.asLong(pos));
        if (there == null) {
            return;
        }
        // By index: what a watcher is told never adds or takes one, it only makes a note.
        for (int index = 0; index < there.size(); index++) {
            there.get(index).noticed(pos, state);
        }
    }
}
