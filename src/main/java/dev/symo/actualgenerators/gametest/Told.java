package dev.symo.actualgenerators.gametest;

import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * Whether a block is among what its chunk sends to the clients that watch it.
 *
 * <p>A block update ({@code Level.sendBlockUpdated}, and with it a block entity's whole update
 * tag) is not sent where it is asked for: the chunk's holder keeps the position, and the level
 * sends and forgets what its holders kept at the start of its next tick, before its block
 * entities tick. A gametest step runs after the level's tick, so at the START of a step a
 * holder holds exactly what this tick's own ticking asked for; what a rig asked for in the step
 * before is gone. No player is needed, and none is made: a holder keeps a position whether or
 * not anybody watches the chunk.
 */
final class Told {
    private Told() {
    }

    /** True when a block update for {@code at} (a position of the world, not of the test) waits to be sent. */
    static boolean queued(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        ChunkHolder holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(at));
        if (holder == null) {
            throw new GameTestAssertException("no chunk holder at " + at.toShortString()
                    + ": what its chunk sends cannot be read");
        }
        ShortSet[] sections;
        try {
            sections = ObfuscationReflectionHelper.getPrivateValue(ChunkHolder.class, holder, "changedBlocksPerSection");
        } catch (RuntimeException e) {
            throw new GameTestAssertException("ChunkHolder.changedBlocksPerSection cannot be read (" + e
                    + "): what a chunk sends cannot be read");
        }
        int section = level.getSectionIndex(at.getY());
        if (sections == null || section < 0 || section >= sections.length) {
            throw new GameTestAssertException("no section for " + at.toShortString()
                    + " in what its chunk sends");
        }
        return sections[section] != null && sections[section].contains(SectionPos.sectionRelativePos(at));
    }
}
