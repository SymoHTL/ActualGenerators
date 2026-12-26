package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;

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

    public static boolean isThere(ServerLevel level, BlockPos pos) {
        return isThere(level, SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /**
     * The same of a block and everything that touches it. A block that is set or taken tells its
     * neighbours, and at the edge of what is loaded that made the server read, or generate, the
     * chunk next to it on the spot, every time a machine worked there.
     */
    public static boolean isThereAround(ServerLevel level, BlockPos pos) {
        int toX = SectionPos.blockToSectionCoord(pos.getX() + 1);
        int toZ = SectionPos.blockToSectionCoord(pos.getZ() + 1);
        for (int x = SectionPos.blockToSectionCoord(pos.getX() - 1); x <= toX; x++) {
            for (int z = SectionPos.blockToSectionCoord(pos.getZ() - 1); z <= toZ; z++) {
                if (!isThere(level, x, z)) {
                    return false;
                }
            }
        }
        return true;
    }
}
