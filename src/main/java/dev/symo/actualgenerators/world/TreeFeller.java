package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.machine.LiveChunks;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What belongs to a tree, found from the lowest block of its trunk: logs of one kind that touch,
 * corners included, and grew with each other ({@link #ownLogs}), one of which stands on earth, and
 * the leaves that live off them.
 *
 * <p>Leaves say how far their next log is ({@link LeavesBlock#DISTANCE}), so the ones of this
 * tree are those reached from its logs in as many steps as they say, or fewer: the leaves of a
 * tree that has just grown may say one too many, until something beside them changes. A leaf that
 * says less than the way to it is another tree's. Leaves a player set never count, and logs
 * without leaves of their own are a house and not a tree.
 */
public final class TreeFeller {
    /** Leaves of its own a tree has at least, on its logs. */
    private static final int LEAVES_OF_A_TREE = 4;
    /** Leaves of one tree that come down with it at most; the largest jungle trees have about a thousand. */
    private static final int MOST_LEAVES = 4096;

    /**
     * How far aside of the last log with leaves on it wood is still a branch. A log somebody laid into
     * the leaves looks like one, and without an end to it their whole house would come along.
     */
    private static final int MOST_ASIDE = 4;

    /**
     * @param feet     the logs that stand on earth, in a fixed order; the first of them stands for the tree
     * @param touching every log that was followed to find them, the ones that are no part of it included
     * @param cutOff   whether its wood reaches the edge of what is loaded: half of it may be behind
     */
    public record Tree(List<BlockPos> logs, List<BlockPos> feet, List<BlockPos> leaves, @Nullable Block leaf,
                       List<BlockPos> touching, boolean cutOff) {
        /** A whole tree, to be felled. */
        public boolean isGrown() {
            return !cutOff && !feet.isEmpty() && leaves.size() >= LEAVES_OF_A_TREE;
        }

        public List<BlockPos> logsFromTheTop() {
            List<BlockPos> all = new ArrayList<>(logs);
            all.sort((one, other) -> Integer.compare(other.getY(), one.getY()));
            return all;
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

    public static Tree treeAt(ServerLevel level, BlockPos foot, int mostLogs) {
        Block log = level.getBlockState(foot).getBlock();
        List<BlockPos> touching = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue edge = new LongArrayFIFOQueue();
        seen.add(foot.asLong());
        edge.enqueue(foot.asLong());
        boolean cutOff = false;
        while (!edge.isEmpty() && touching.size() < mostLogs) {
            BlockPos at = BlockPos.of(edge.dequeueLong());
            touching.add(at);
            cutOff |= !LiveChunks.isThereAround(level, at);
            for (BlockPos beside : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (!seen.contains(beside.asLong()) && LiveChunks.isThere(level, beside) && level.getBlockState(beside).is(log)) {
                    seen.add(beside.asLong());
                    edge.enqueue(beside.asLong());
                }
            }
        }
        List<BlockPos> logs = ownLogs(level, touching);
        List<BlockPos> feet = new ArrayList<>(logs);
        feet.removeIf(at -> !isFoot(level, at, level.getBlockState(at)));
        feet.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparing(BlockPos::getX).thenComparing(BlockPos::getZ));
        List<BlockPos> leaves = new ArrayList<>();
        Block leaf = leavesOf(level, logs, leaves);
        return new Tree(logs, feet, leaves, leaf, touching, cutOff);
    }

    /**
     * The logs that grew here, out of all that touch: a beam of a house against the trunk is wood of
     * the same kind and no part of the tree. A tree is read from its leaves down. From a log with
     * leaves on it the wood goes straight down and up as far as it stands. Every other step is one
     * of {@link #MOST_ASIDE}: sideways and up among the leaves, along a branch that lies, and
     * slantwise down where a trunk leans, which has nothing straight below it, neither wood nor
     * earth, and nothing straight above the other log. So what touches the bare trunk from the side
     * is never reached, and a roof that slopes away from the leaves ends as a beam does.
     */
    private static List<BlockPos> ownLogs(ServerLevel level, List<BlockPos> touching) {
        LongOpenHashSet cluster = new LongOpenHashSet(touching.size());
        touching.forEach(at -> cluster.add(at.asLong()));
        Long2IntOpenHashMap own = new Long2IntOpenHashMap();
        LongArrayFIFOQueue edge = new LongArrayFIFOQueue();
        int crown = Integer.MAX_VALUE;
        for (BlockPos at : touching) {
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (LiveChunks.isThere(level, beside) && isLeafAt(level.getBlockState(beside), 1)) {
                    crown = Math.min(crown, at.getY());
                    if (!own.containsKey(at.asLong())) {
                        own.put(at.asLong(), 0);
                        edge.enqueue(at.asLong());
                    }
                }
            }
        }
        while (!edge.isEmpty()) {
            while (!edge.isEmpty()) {
                BlockPos at = BlockPos.of(edge.dequeueLong());
                int aside = own.get(at.asLong());
                BlockState log = level.getBlockState(at);
                boolean lies = log.hasProperty(BlockStateProperties.AXIS) && log.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y;
                boolean stands = cluster.contains(at.below().asLong()) || isFoot(level, at, log);
                for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                    boolean straight = next.getX() == at.getX() && next.getZ() == at.getZ();
                    int up = next.getY() - at.getY();
                    boolean leans = up < 0 && !stands && !cluster.contains(next.above().asLong());
                    if (!straight && !leans && !lies && (up < 0 || at.getY() < crown)) {
                        continue;
                    }
                    int reached = straight ? aside : aside + 1;
                    if (reached <= MOST_ASIDE && cluster.contains(next.asLong()) && reached < own.getOrDefault(next.asLong(), Integer.MAX_VALUE)) {
                        own.put(next.asLong(), reached);
                        edge.enqueue(next.asLong());
                    }
                }
            }
            wholeTrunks(cluster, own, edge);
        }
        return touching.stream().filter(at -> own.containsKey(at.asLong())).toList();
    }

    /**
     * A trunk two logs wide that leans moves over by one from one layer to the next, and a column
     * that begins there has nothing above it to be reached from. Under a layer of four the next one
     * has four as well, one step aside. A layer with four straight below it does not lean: what
     * stands beside those is a wall.
     */
    private static void wholeTrunks(LongOpenHashSet cluster, Long2IntOpenHashMap own, LongArrayFIFOQueue edge) {
        for (long packed : own.keySet().toLongArray()) {
            BlockPos corner = BlockPos.of(packed);
            BlockPos below = corner.below();
            if (squareOf(own.keySet(), corner) < 4 || squareOf(cluster, below) == 4) {
                continue;
            }
            int aside = 1;
            for (BlockPos at : BlockPos.betweenClosed(corner, corner.offset(1, 0, 1))) {
                aside = Math.max(aside, own.get(at.asLong()) + 1);
            }
            if (aside > MOST_ASIDE) {
                continue;
            }
            for (BlockPos shifted : BlockPos.betweenClosed(below.offset(-1, 0, -1), below.offset(1, 0, 1))) {
                int reached = squareOf(own.keySet(), shifted);
                if (reached >= 2 && reached < 4 && squareOf(cluster, shifted) == 4) {
                    for (BlockPos at : BlockPos.betweenClosed(shifted.immutable(), shifted.offset(1, 0, 1))) {
                        if (!own.containsKey(at.asLong())) {
                            own.put(at.asLong(), aside);
                            edge.enqueue(at.asLong());
                        }
                    }
                    break;
                }
            }
        }
    }

    /** How many of the four places from this corner on, east and south, are in the set. */
    private static int squareOf(LongSet set, BlockPos corner) {
        int there = 0;
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                if (set.contains(BlockPos.asLong(corner.getX() + x, corner.getY(), corner.getZ() + z))) {
                    there++;
                }
            }
        }
        return there;
    }

    /** Every leaf that lives off these logs, the nearest first; the kind of the first one. Those at the edge of what is loaded rot. */
    private static @Nullable Block leavesOf(ServerLevel level, List<BlockPos> logs, List<BlockPos> leaves) {
        LongOpenHashSet seen = new LongOpenHashSet();
        List<BlockPos> ring = logs;
        Block kind = null;
        for (int steps = 1; steps < LeavesBlock.DECAY_DISTANCE && !ring.isEmpty(); steps++) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos from : ring) {
                for (Direction side : Direction.values()) {
                    BlockPos at = from.relative(side);
                    if (leaves.size() >= MOST_LEAVES || !LiveChunks.isThereAround(level, at)) {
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

    /** A leaf whose next log is no nearer than this many steps. */
    private static boolean isLeafAt(BlockState state, int steps) {
        return state.getBlock() instanceof LeavesBlock && state.hasProperty(LeavesBlock.DISTANCE)
                && state.getValue(LeavesBlock.DISTANCE) >= steps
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
