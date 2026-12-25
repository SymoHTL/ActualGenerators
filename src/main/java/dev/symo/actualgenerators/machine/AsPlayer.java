package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A block of the world set or taken for a player, asked about as that player: spawn protection and
 * the world border, then the event every claim mod answers. Nothing else in the mod fires either
 * event (gate {@code checkTheClaimIsAskedOneWay} in {@code ./gradlew build}).
 *
 * <p>The place event is asked with the block already standing. So it is set without a word to its
 * neighbours or a client, and only a block the claim lets stand is told about: a refused one fired
 * an observer, and a piston on it, in the very base whose claim had refused it (the acceptance
 * judge, 2026-12-23). Gates {@code WrenchOnMachinesTests.aRefusedTurnIsToldToNoNeighbour},
 * {@code AnnihilationFurnaceTests.aBuildAsksPermissionForEveryBlock} and
 * {@code HatchTierTests.aHatchSwapTheClaimRefusesToPlaceGivesTheOldHatchBack}.
 */
public final class AsPlayer {
    /** Nothing told: no neighbour, no client, no shape update. */
    private static final int QUIET = Block.UPDATE_KNOWN_SHAPE;
    /** The game's own depth of neighbours telling neighbours. */
    private static final int UPDATE_LIMIT = 512;

    /** What asking to break a block came to. */
    public enum Break {
        /** It may not be broken, and stands. */
        REFUSED,
        /** Whoever heard the question took it down there and then, and has what it gave. */
        GONE,
        /** It stands, and is the asker's to take down now. */
        MINE;

        /** Every press answers: why the block does not come down, and nothing where it does. */
        public void sayWhyNot(ServerPlayer player) {
            if (this != MINE) {
                player.displayClientMessage(Component.translatable(this == REFUSED
                        ? "message.actualgenerators.wrench.refused" : "message.actualgenerators.break.gone"), true);
            }
        }
    }

    private AsPlayer() {
    }

    /**
     * Whether the block stands; where it may not, what stood there stands as it was. Past the
     * world's top or bottom nothing ever does.
     */
    public static boolean place(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted) {
        if (!level.mayInteract(player, pos)) {
            return false;
        }
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState was = before.getState();
        if (!level.setBlock(pos, wanted, QUIET)) {
            return false;
        }
        if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
            // As the game's own undoing of a hand's placing: a block that drops something when a part of it goes
            // (a pad on a block of pads) was never paid for here, and drops nothing.
            boolean restoring = level.restoringBlockSnapshots;
            level.restoringBlockSnapshots = true;
            try {
                if (was.is(wanted.getBlock())) {
                    // The same block entity stood through it all: a restore would load it again.
                    level.setBlock(pos, was, QUIET);
                } else {
                    before.restore(QUIET);
                }
            } finally {
                level.restoringBlockSnapshots = restoring;
            }
            return false;
        }
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), was, wanted, Block.UPDATE_ALL, UPDATE_LIMIT);
        return true;
    }

    /**
     * Another block in the place of one that is {@link Break#MINE}. Where the new one may not
     * stand the old one is gone all the same, as a pickaxe leaves it, and that is what the
     * neighbours hear; a spot that is empty only until the next line is told to nobody, or a pad
     * on the old block would come off.
     */
    public static boolean swap(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted) {
        BlockState was = level.getBlockState(pos);
        BlockState empty = Blocks.AIR.defaultBlockState();
        level.setBlock(pos, empty, QUIET);
        if (place(level, player, pos, wanted)) {
            return true;
        }
        level.markAndNotifyBlock(pos, level.getChunkAt(pos), was, empty, Block.UPDATE_ALL, UPDATE_LIMIT);
        return false;
    }

    /** Asked right before the block goes, never as a question without a break. */
    public static Break breaking(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState there) {
        return breaking(level, player, player.gameMode.getGameModeForPlayer(), pos, there);
    }

    /** The same for a stand-in, which has no game mode of its own. */
    public static Break breaking(ServerLevel level, ServerPlayer player, GameType mode, BlockPos pos, BlockState there) {
        if (!level.mayInteract(player, pos) || CommonHooks.fireBlockBreak(level, mode, player, pos, there).isCanceled()) {
            return Break.REFUSED;
        }
        return level.getBlockState(pos).is(there.getBlock()) ? Break.MINE : Break.GONE;
    }
}
