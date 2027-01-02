package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Whether a chunk is there to be worked in: loaded, saved with the others, and asked for without
 * waiting for one that is still being read. A chunk that nobody is near any more stays in memory for
 * a while, its blocks with it, and is none.
 */
public final class LiveChunks {
    private LiveChunks() {
    }

    public static boolean isThere(ServerLevel level, int x, int z) {
        return level.getChunkSource().getChunkNow(x, z) != null;
    }

    /**
     * Whether a chunk is there with the ones around it, as the game asks before it ticks a block entity. The last
     * chunks of what is loaded are there alone, and a change to any container in one can read past the edge: it is
     * told to the comparators beside it, two blocks on through a solid one. For what works in places it does not tick in.
     */
    public static boolean isInside(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
        return chunk != null && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING);
    }

    public static boolean isThere(ServerLevel level, BlockPos pos) {
        return isThere(level, SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /** The same on either side: a client has the chunks it was sent. */
    public static boolean isThere(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? isThere(server, pos) : level.isLoaded(pos);
    }

    /**
     * The level a block entity stands in already, or null. A chunk loads into one that is in no world yet, and
     * its {@code onLoad} follows; data put into one that stands (a gadget's paste, a command) is followed by nothing.
     */
    public static @Nullable ServerLevel standsIn(BlockEntity entity) {
        return entity.getLevel() instanceof ServerLevel level && stands(entity) ? level : null;
    }

    /** Whether a block entity is the one its level has at its place, on either side of the game. */
    public static boolean stands(BlockEntity entity) {
        Level level = entity.getLevel();
        return level != null && !entity.isRemoved() && entityAt(level, entity.getBlockPos(), entity.getClass()) == entity;
    }

    /** The chunk a block entity stands in, or null: its chunk is not there, or something else stands in its place. */
    static @Nullable LevelChunk chunkOf(BlockEntity entity) {
        if (!(entity.getLevel() instanceof ServerLevel level) || entity.isRemoved()) {
            return null;
        }
        BlockPos pos = entity.getBlockPos();
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk != null && chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) == entity ? chunk : null;
    }

    /** The block entity of a kind at a place, or null: none of that kind stands there, or its chunk is not there. */
    public static <T extends BlockEntity> @Nullable T entityAt(Level level, BlockPos pos, Class<T> kind) {
        BlockEntity found = isThere(level, pos) ? level.getBlockEntity(pos) : null;
        return kind.isInstance(found) ? kind.cast(found) : null;
    }

    /**
     * The same of a block and everything that touches it. A block that is set or taken tells its
     * neighbours, and at the edge of what is loaded that made the server read, or generate, the
     * chunk next to it on the spot, every time a machine worked there.
     */
    public static boolean isThereAround(ServerLevel level, BlockPos pos) {
        return areThere(level, pos.getX() - 1, pos.getZ() - 1, pos.getX() + 1, pos.getZ() + 1);
    }

    /** The same of a box: every chunk it reaches into. */
    public static boolean isThereBetween(ServerLevel level, BlockPos min, BlockPos max) {
        return areThere(level, min.getX(), min.getZ(), max.getX(), max.getZ());
    }

    /**
     * Tells the blocks around a place that its redstone changed, as a lever does, unless what they look at then is
     * not all there: the block next to it, what powers that one, and what powers it through a block between. Read
     * past the edge of what is loaded, each of them loaded the chunk beyond on the spot. Then nobody is told, and
     * whoever asked says it again on a block tick: the game runs one only where the chunks around are there.
     *
     * @return whether they were told
     */
    public static boolean tellAround(ServerLevel level, BlockPos pos, Block block) {
        if (!isThereBetween(level, pos.offset(-3, 0, -3), pos.offset(3, 0, 3))) {
            return false;
        }
        level.updateNeighborsAt(pos, block);
        return true;
    }

    /** The same for a block that hears its own tick: where they are not all there, that tick asks here again. */
    public static void tellAroundNowOrLater(ServerLevel level, BlockPos pos, Block block) {
        if (!tellAround(level, pos, block)) {
            level.scheduleTick(pos, block, 1);
        }
    }

    private static boolean areThere(ServerLevel level, int minX, int minZ, int maxX, int maxZ) {
        int toX = SectionPos.blockToSectionCoord(maxX);
        int toZ = SectionPos.blockToSectionCoord(maxZ);
        for (int x = SectionPos.blockToSectionCoord(minX); x <= toX; x++) {
            for (int z = SectionPos.blockToSectionCoord(minZ); z <= toZ; z++) {
                if (!isThere(level, x, z)) {
                    return false;
                }
            }
        }
        return true;
    }
}
