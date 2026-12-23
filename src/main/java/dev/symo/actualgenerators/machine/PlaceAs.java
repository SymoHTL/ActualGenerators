package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A block set into the world for a player, asked about before anybody hears of it.
 *
 * <p>A claim mod answers the place event, and that event is asked with the block already standing.
 * So it is set without a word to its neighbours or a client, and only a block the claim lets stand
 * is told about: a refused one fired an observer, and a piston on it, in the very base whose claim
 * had refused it (the acceptance judge, 2026-12-23). Gates {@code WrenchOnMachinesTests.
 * aRefusedTurnIsToldToNoNeighbour} and {@code AnnihilationFurnaceTests.aBuildAsksPermissionForEveryBlock}.
 */
public final class PlaceAs {
    /** Nothing told: no neighbour, no client, no shape update. */
    private static final int QUIET = Block.UPDATE_KNOWN_SHAPE;
    /** The game's own depth of neighbours telling neighbours. */
    private static final int UPDATE_LIMIT = 512;

    private PlaceAs() {
    }

    /** Whether the block stands; where it may not, what stood there stands as it was. */
    public static boolean player(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted) {
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState was = before.getState();
        level.setBlock(pos, wanted, QUIET);
        if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
            if (was.is(wanted.getBlock())) {
                // The same block entity stood through it all: a restore would load it again.
                level.setBlock(pos, was, QUIET);
            } else {
                before.restore(QUIET);
            }
            return false;
        }
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), was, wanted, Block.UPDATE_ALL, UPDATE_LIMIT);
        return true;
    }
}
