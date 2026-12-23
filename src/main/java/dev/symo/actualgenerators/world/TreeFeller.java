package dev.symo.actualgenerators.world;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What belongs to a tree, found from the lowest block of its trunk: logs of one kind that touch,
 * corners included, one of which stands on earth, and the leaves that live off them.
 *
 * <p>Leaves say how far their next log is ({@link LeavesBlock#DISTANCE}), so the ones of this
 * tree are those reached from its logs in as many steps as they say. Leaves a player set never
 * count, and logs without leaves of their own are a house and not a tree.
 */
final class TreeFeller {
    /** Leaves of its own a tree has at least, on its logs. */
    private static final int LEAVES_OF_A_TREE = 4;
    /** Leaves of one tree that come down with it at most; the largest jungle trees have about a thousand. */
    private static final int MOST_LEAVES = 4096;

    /** @param feet the logs that stand on earth, in a fixed order; the first of them stands for the tree */
    record Tree(List<BlockPos> logs, List<BlockPos> feet, List<BlockPos> leaves, @Nullable Block leaf) {
        boolean isGrown() {
            return !feet.isEmpty() && leaves.size() >= LEAVES_OF_A_TREE;
        }

        /** From the top down: the logs, the leaves, and last the ones a new tree stands in the place of. */
        List<BlockPos> inOrder() {
            List<BlockPos> all = new ArrayList<>(logs);
            all.removeAll(feet);
            all.sort((one, other) -> Integer.compare(other.getY(), one.getY()));
            all.addAll(leaves);
            all.addAll(feet);
            return all;
        }
    }

    private TreeFeller() {
    }

    static boolean isFoot(ServerLevel level, BlockPos pos, BlockState state) {
        return state.is(BlockTags.LOGS) && level.getBlockState(pos.below()).is(BlockTags.DIRT);
    }

    static Tree treeAt(ServerLevel level, BlockPos foot, int mostLogs) {
        Block log = level.getBlockState(foot).getBlock();
        List<BlockPos> logs = new ArrayList<>();
        List<BlockPos> feet = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue edge = new LongArrayFIFOQueue();
        seen.add(foot.asLong());
        edge.enqueue(foot.asLong());
        while (!edge.isEmpty() && logs.size() < mostLogs) {
            BlockPos at = BlockPos.of(edge.dequeueLong());
            logs.add(at);
            if (isFoot(level, at, level.getBlockState(at))) {
                feet.add(at);
            }
            for (BlockPos beside : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (!seen.contains(beside.asLong()) && level.isLoaded(beside) && level.getBlockState(beside).is(log)) {
                    seen.add(beside.asLong());
                    edge.enqueue(beside.asLong());
                }
            }
        }
        feet.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparing(BlockPos::getX).thenComparing(BlockPos::getZ));
        List<BlockPos> leaves = new ArrayList<>();
        Block leaf = leavesOf(level, logs, leaves);
        return new Tree(logs, feet, leaves, leaf);
    }

    /** Every leaf that lives off these logs, the nearest first; the kind of the first one. */
    private static @Nullable Block leavesOf(ServerLevel level, List<BlockPos> logs, List<BlockPos> leaves) {
        LongOpenHashSet seen = new LongOpenHashSet();
        List<BlockPos> ring = logs;
        Block kind = null;
        for (int steps = 1; steps < LeavesBlock.DECAY_DISTANCE && !ring.isEmpty(); steps++) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos from : ring) {
                for (Direction side : Direction.values()) {
                    BlockPos at = from.relative(side);
                    if (!level.isLoaded(at) || leaves.size() >= MOST_LEAVES) {
                        continue;
                    }
                    BlockState state = level.getBlockState(at);
                    if (isLeafAt(state, steps) && seen.add(at.asLong())) {
                        next.add(at);
                        leaves.add(at);
                        kind = kind == null ? state.getBlock() : kind;
                    }
                }
            }
            ring = next;
        }
        return kind;
    }

    private static boolean isLeafAt(BlockState state, int steps) {
        return state.getBlock() instanceof LeavesBlock && state.hasProperty(LeavesBlock.DISTANCE)
                && state.getValue(LeavesBlock.DISTANCE) == steps
                && !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT));
    }

    /**
     * The block a tree with these leaves grows from, by its name: {@code oak_leaves} from
     * {@code oak_sapling}, {@code azalea_leaves} from {@code azalea}. No tag and no recipe ties
     * the two together, in the game or in any mod.
     */
    static @Nullable Block saplingOf(@Nullable Block leaf) {
        if (leaf == null) {
            return null;
        }
        ResourceLocation name = BuiltInRegistries.BLOCK.getKey(leaf);
        String tree = name.getPath().replace("_leaves", "");
        for (String path : List.of(tree + "_sapling", tree)) {
            Block found = BuiltInRegistries.BLOCK.getOptional(name.withPath(path)).orElse(null);
            if (found instanceof BushBlock && found != leaf) {
                return found;
            }
        }
        return null;
    }
}
