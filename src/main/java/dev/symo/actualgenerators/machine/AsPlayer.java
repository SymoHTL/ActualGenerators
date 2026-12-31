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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;

/**
 * A block of the world set or taken for a player, asked about as that player: spawn protection and
 * the world border, then the event every claim mod answers. Nothing else in the mod fires either
 * event (gate {@code checkTheClaimIsAskedOneWay} in {@code ./gradlew build}).
 *
 * <p>The place event is asked with the block already standing. So it is set as the game sets one out
 * of a hand: noted and told to nobody, neither to its neighbours nor to a client nor to the block
 * itself, and only what the claim lets stand is told about. A refused one fired an observer, and a
 * piston on it, in the very base whose claim had refused it (the acceptance judge, 2026-12-23), a
 * refused sponge had drunk the lake by then and refused TNT beside a torch was lit. What a block
 * brings with it, such as the other half of a bed, is asked about with it, every position of it, and
 * goes with it. Gates {@code AsPlayerTests},
 * {@code WrenchOnMachinesTests.aRefusedTurnIsToldToNoNeighbour},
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

    /** Whether nobody stands in the way of this block there, which the game asks a hand and nobody else. */
    public static boolean hasRoom(ServerLevel level, BlockPos pos, BlockState wanted) {
        return level.isUnobstructed(wanted, pos, CollisionContext.empty());
    }

    /**
     * Whether the block stands; where it may not, what stood there stands as it was. Past the
     * world's top or bottom nothing ever does.
     */
    public static boolean place(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted) {
        return place(level, player, pos, wanted, () -> {
        });
    }

    /**
     * The same for a block that is not all there with its state.
     *
     * @param rest what its item does once it stands: what was written on it, and
     *             {@link Block#setPlacedBy}, which sets the head of a bed
     */
    public static boolean place(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted, Runnable rest) {
        if (!level.mayInteract(player, pos)) {
            return false;
        }
        // A click that is placing something of its own may be what asks: its list is none of ours.
        boolean noting = level.captureBlockSnapshots;
        List<BlockSnapshot> noted = List.copyOf(level.capturedBlockSnapshots);
        level.capturedBlockSnapshots.clear();
        level.captureBlockSnapshots = false;
        try {
            List<BlockSnapshot> changed = set(level, pos, wanted, rest);
            if (changed.isEmpty()) {
                return false;
            }
            boolean stands = false;
            try {
                stands = mayStand(level, player, changed);
            } finally {
                // One that throws instead of answering has allowed nothing.
                if (!stands) {
                    undo(level, pos, changed);
                }
            }
            if (!stands) {
                return false;
            }
            for (BlockSnapshot before : changed) {
                BlockPos at = before.getPos();
                BlockState now = level.getBlockState(at);
                now.onPlace(level, at, before.getState(), false);
                level.markAndNotifyBlock(at, level.getChunkAt(at), before.getState(), now, before.getFlags(), UPDATE_LIMIT);
            }
            return true;
        } finally {
            level.capturedBlockSnapshots.clear();
            level.capturedBlockSnapshots.addAll(noted);
            level.captureBlockSnapshots = noting;
        }
    }

    /** Everything that is another block now, as it was before, in the order it changed; none where the block does not go. */
    private static List<BlockSnapshot> set(ServerLevel level, BlockPos pos, BlockState wanted, Runnable rest) {
        level.captureBlockSnapshots = true;
        try {
            if (level.setBlock(pos, wanted, Block.UPDATE_ALL)) {
                rest.run();
            }
            return List.copyOf(level.capturedBlockSnapshots);
        } finally {
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
        }
    }

    private static boolean mayStand(ServerLevel level, ServerPlayer player, List<BlockSnapshot> changed) {
        for (BlockSnapshot before : changed) {
            if (!level.mayInteract(player, before.getPos())) {
                return false;
            }
        }
        return changed.size() == 1 ? !EventHooks.onBlockPlace(player, changed.getFirst(), Direction.UP)
                : !EventHooks.onMultiBlockPlace(player, changed, Direction.UP);
    }

    /**
     * As the game's own undoing of a hand's placing: a block that drops something when a part of it goes
     * (a pad on a block of pads) was never paid for here, and drops nothing.
     */
    private static void undo(ServerLevel level, BlockPos pos, List<BlockSnapshot> changed) {
        boolean restoring = level.restoringBlockSnapshots;
        level.restoringBlockSnapshots = true;
        try {
            for (BlockSnapshot before : changed.reversed()) {
                if (before.getPos().equals(pos) && before.getState().is(level.getBlockState(pos).getBlock())) {
                    // The same block entity stood through it all: a restore would load it again.
                    level.setBlock(pos, before.getState(), QUIET);
                } else {
                    // What its item brought along (a chest with things in it) is in the item still, and is not to lie about.
                    level.removeBlockEntity(before.getPos());
                    before.restore(QUIET);
                }
            }
        } finally {
            level.restoringBlockSnapshots = restoring;
        }
    }

    /**
     * Another block in the place of one that is {@link Break#MINE}. Where the new one may not
     * stand the old one is gone all the same, as a pickaxe leaves it, and that is what the
     * neighbours hear; a spot that is empty only until the next line is told to nobody, or a pad
     * on the old block would come off.
     */
    public static boolean swap(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted) {
        return swap(level, player, pos, wanted, () -> {
        });
    }

    /** @param rest as for {@link #place(ServerLevel, ServerPlayer, BlockPos, BlockState, Runnable)} */
    public static boolean swap(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState wanted, Runnable rest) {
        BlockState was = level.getBlockState(pos);
        BlockState empty = Blocks.AIR.defaultBlockState();
        level.setBlock(pos, empty, QUIET);
        try {
            return place(level, player, pos, wanted, rest);
        } finally {
            // Also where somebody threw instead of answering: nobody had heard yet that the old one went.
            if (level.getBlockState(pos).isAir()) {
                level.markAndNotifyBlock(pos, level.getChunkAt(pos), was, empty, Block.UPDATE_ALL, UPDATE_LIMIT);
            }
        }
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
