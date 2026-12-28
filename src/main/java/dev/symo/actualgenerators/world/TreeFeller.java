package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.machine.AsPlayer;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What belongs to a tree, found from the lowest block of its trunk: logs of one wood that touch,
 * corners included, and grew with each other ({@link #ownLogs}), one of which stands on earth or on
 * roots, the leaves that live off them, and the roots ({@link #rootsOf}).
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
     * So far from the trunk the logs that stick out of it are its own, a foot that spreads or a stump of a branch.
     * How many they are says nothing: a redwood's foot has 58, more than a bench around an oak.
     */
    private static final int MOST_STICKING_OUT = 2;
    /** The same for a piece that stands on the earth, where the tree has no other foot: a trunk that bends. */
    private static final int MOST_TO_A_FOOT = 6;
    /** So far under a tree's lowest foot its sapling may have stood: a mangrove's trunk begins above its roots. */
    static final int DEEPEST_SAPLING = 8;
    /** How far to the side of a trunk its roots go: a mangrove's go no farther in the game. */
    private static final int MOST_ROOTS_ASIDE = 8;
    /** {@code oak} out of {@code oak_log}, {@code oak_wood} and {@code oak_branch}, {@code stripped_oak} out of a wall's. */
    private static final Pattern WOOD = Pattern.compile("(.+?)_(?:log|wood|stem|hyphae|branch)(?:_.*)?");
    private static final Map<Block, String> WOODS = new ConcurrentHashMap<>();
    private static final Comparator<BlockPos> IN_ORDER =
            Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparing(BlockPos::getX).thenComparing(BlockPos::getZ);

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

        /**
         * From the top down: the logs, the leaves, the feet, where the next tree stands, and the roots under
         * them. The one foot that stands for the tree is the very last: a tree begun is found again by it.
         */
        List<BlockPos> inOrder(List<BlockPos> roots) {
            List<BlockPos> all = new ArrayList<>(logs);
            all.removeAll(feet);
            all.sort((one, other) -> Integer.compare(other.getY(), one.getY()));
            all.addAll(leaves);
            all.addAll(feet.reversed());
            all.addAll(all.size() - 1, roots);
            return all;
        }
    }

    private TreeFeller() {
    }

    static boolean isFoot(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS)) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.DIRT) || isRoot(below);
    }

    /** What a mangrove stands on, and many a tree of another mod: roots, by their name, since no tag has them. */
    public static boolean isRoot(BlockState state) {
        if (state.isAir() || state.is(BlockTags.LOGS) || !state.blocksMotion()) {
            return false;
        }
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return name.equals("root") || name.equals("roots") || name.endsWith("_root") || name.endsWith("_roots");
    }

    /**
     * The roots a tree stands on, the farthest first and the one under its first foot last. They fall with it,
     * since they are part of the tree. Where the roots of two trees
     * touch, each has the ones that are nearer to it, and the last to fall takes what is left. Roots in the ground
     * stay, since the ground would have holes: the game counts roots in mud as earth, and others have earth around
     * them.
     */
    public static List<BlockPos> rootsOf(ServerLevel level, Tree tree, int most) {
        List<BlockPos> feet = tree.feet();
        BoundingBox trunk = BoundingBox.encapsulatingPositions(feet).orElse(null);
        if (trunk == null || feet.stream().noneMatch(foot -> isRoot(level.getBlockState(foot.below())))) {
            return List.of();
        }
        BoundingBox reach = new BoundingBox(trunk.minX() - MOST_ROOTS_ASIDE, level.getMinBuildHeight(), trunk.minZ() - MOST_ROOTS_ASIDE,
                trunk.maxX() + MOST_ROOTS_ASIDE, trunk.maxY(), trunk.maxZ() + MOST_ROOTS_ASIDE);
        Long2IntOpenHashMap near = steps(feet, at -> reach.isInside(at) && LiveChunks.isThereAround(level, at) && isFreeRoot(level, at), most);
        feet.forEach(foot -> near.remove(foot.asLong()));
        Set<BlockPos> own = new HashSet<>(tree.logs());
        List<BlockPos> others = near.keySet().longStream().mapToObj(root -> BlockPos.of(root).above())
                .filter(at -> !own.contains(at) && level.getBlockState(at).is(BlockTags.LOGS)).toList();
        Long2IntOpenHashMap nearOthers = steps(others, at -> near.containsKey(at.asLong()), most);
        BlockPos last = feet.getFirst().below();
        return near.keySet().longStream().filter(root -> nearOthers.getOrDefault(root, Integer.MAX_VALUE) > near.get(root))
                .mapToObj(BlockPos::of)
                .sorted(Comparator.<BlockPos>comparingInt(root -> root.equals(last) ? 0 : near.get(root.asLong())).reversed().thenComparing(IN_ORDER))
                .toList();
    }

    /** Roots that are not in the ground: earth or stone beside them or over them, and nothing open there. */
    private static boolean isFreeRoot(ServerLevel level, BlockPos pos) {
        BlockState root = level.getBlockState(pos);
        if (!isRoot(root) || root.is(BlockTags.DIRT)) {
            return false;
        }
        boolean inTheGround = false;
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (side == Direction.DOWN || !LiveChunks.isThere(level, at)) {
                continue;
            }
            BlockState beside = level.getBlockState(at);
            if (!beside.blocksMotion() || beside.is(BlockTags.LEAVES)) {
                return true;
            }
            inTheGround |= !beside.is(BlockTags.LOGS) && !isRoot(beside);
        }
        return !inTheGround;
    }

    /** How many steps it is from these blocks to each one that hangs together with them, corners included. The blocks themselves are none away. */
    private static Long2IntOpenHashMap steps(Collection<BlockPos> from, Predicate<BlockPos> through, int most) {
        Long2IntOpenHashMap steps = new Long2IntOpenHashMap();
        LongArrayFIFOQueue edge = new LongArrayFIFOQueue();
        for (BlockPos at : from) {
            steps.put(at.asLong(), 0);
            edge.enqueue(at.asLong());
        }
        while (!edge.isEmpty() && steps.size() < from.size() + most) {
            long reached = edge.dequeueLong();
            BlockPos at = BlockPos.of(reached);
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (!steps.containsKey(next.asLong()) && through.test(next)) {
                    steps.put(next.asLong(), steps.get(reached) + 1);
                    edge.enqueue(next.asLong());
                }
            }
        }
        return steps;
    }

    /**
     * The wood a log is of, by its name, and no tag ties them together either: a trunk may have logs, bark all
     * round and branches in it. Stripped wood is another one, because nothing grows stripped.
     */
    private static String woodOf(Block log) {
        return WOODS.computeIfAbsent(log, block -> {
            ResourceLocation name = BuiltInRegistries.BLOCK.getKey(block);
            Matcher wood = WOOD.matcher(name.getPath());
            return name.getNamespace() + ':' + (wood.matches() ? wood.group(1) : name.getPath());
        });
    }

    private static boolean isOfOneWood(BlockState state, Block log) {
        return state.is(log) || state.is(BlockTags.LOGS) && woodOf(state.getBlock()).equals(woodOf(log));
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
                if (!seen.contains(beside.asLong()) && LiveChunks.isThere(level, beside) && isOfOneWood(level.getBlockState(beside), log)) {
                    seen.add(beside.asLong());
                    edge.enqueue(beside.asLong());
                }
            }
        }
        List<BlockPos> logs = ownLogs(level, touching);
        List<BlockPos> feet = new ArrayList<>(logs);
        feet.removeIf(at -> !isFoot(level, at, level.getBlockState(at)));
        feet.sort(IN_ORDER);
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
     * is never reached, and a roof that slopes away from the leaves ends as a beam does. What little is
     * left over then and touches nothing built is the tree's as well ({@link #whatSticksOut}).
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
        whatSticksOut(level, touching, cluster, own);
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

    /**
     * The logs no way down from the leaves comes to: the foot of a trunk that spreads, or that bends under
     * its crown. They are the tree's when none of their piece is far from it and the piece touches nothing
     * that was built, so that a beam between two posts stays, and so does whatever a wall begins with.
     */
    private static void whatSticksOut(ServerLevel level, List<BlockPos> touching, LongOpenHashSet cluster, Long2IntOpenHashMap own) {
        if (own.isEmpty() || own.size() == cluster.size()) {
            return;
        }
        List<BlockPos> trunk = own.keySet().longStream().mapToObj(BlockPos::of).toList();
        boolean stands = trunk.stream().anyMatch(at -> isFoot(level, at, level.getBlockState(at)));
        Long2IntOpenHashMap steps = steps(trunk, at -> cluster.contains(at.asLong()), cluster.size());
        LongOpenHashSet left = new LongOpenHashSet();
        touching.stream().mapToLong(BlockPos::asLong).filter(log -> !own.containsKey(log)).forEach(left::add);
        while (!left.isEmpty()) {
            List<BlockPos> piece = pieceOf(left);
            int farthest = piece.stream().mapToInt(at -> steps.get(at.asLong())).max().orElse(0);
            boolean onEarth = !stands && piece.stream().anyMatch(at -> isFoot(level, at, level.getBlockState(at)));
            if (farthest <= (onEarth ? MOST_TO_A_FOOT : MOST_STICKING_OUT)
                    && piece.stream().noneMatch(at -> touchesSomethingBuilt(level, at, cluster))) {
                piece.forEach(at -> own.put(at.asLong(), MOST_ASIDE));
            }
        }
    }

    /** Takes one log out of the set, and every other one that hangs together with it. */
    private static List<BlockPos> pieceOf(LongOpenHashSet left) {
        List<BlockPos> piece = new ArrayList<>();
        long first = left.iterator().nextLong();
        left.remove(first);
        piece.add(BlockPos.of(first));
        for (int done = 0; done < piece.size(); done++) {
            BlockPos at = piece.get(done);
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (left.remove(next.asLong())) {
                    piece.add(next.immutable());
                }
            }
        }
        return piece;
    }

    /**
     * A solid block over it or beside it that is neither the ground nor of a tree. Another wood's log is
     * somebody's wall. What it stands on says nothing: a tree in a paved yard spreads its foot over the paving.
     */
    private static boolean touchesSomethingBuilt(ServerLevel level, BlockPos log, LongSet cluster) {
        for (Direction side : Direction.values()) {
            BlockPos at = log.relative(side);
            if (side == Direction.DOWN || cluster.contains(at.asLong()) || !LiveChunks.isThere(level, at)) {
                continue;
            }
            BlockState beside = level.getBlockState(at);
            if (beside.blocksMotion() && !beside.is(BlockTags.LEAVES) && !beside.is(BlockTags.DIRT)
                    && !beside.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) && !isRoot(beside)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where the saplings stood of what grew these feet, as far as the feet can say: of those that touch,
     * the four in a square nearest their middle, or the one nearest it. A foot that spreads has more logs
     * on the earth than it had saplings.
     */
    static List<BlockPos> sownAt(List<BlockPos> feet) {
        LongOpenHashSet left = new LongOpenHashSet();
        feet.forEach(foot -> left.add(foot.asLong()));
        List<BlockPos> sown = new ArrayList<>();
        while (!left.isEmpty()) {
            List<BlockPos> together = pieceOf(left);
            LongOpenHashSet all = new LongOpenHashSet();
            together.forEach(foot -> all.add(foot.asLong()));
            double x = together.stream().mapToInt(BlockPos::getX).average().orElse(0);
            double z = together.stream().mapToInt(BlockPos::getZ).average().orElse(0);
            together.stream().filter(corner -> squareOf(all, corner) == 4)
                    .min(Comparator.<BlockPos>comparingDouble(corner -> Mth.square(corner.getX() + 0.5 - x) + Mth.square(corner.getZ() + 0.5 - z))
                            .thenComparing(IN_ORDER))
                    .ifPresentOrElse(corner -> BlockPos.betweenClosed(corner, corner.offset(1, 0, 1)).forEach(at -> sown.add(at.immutable())),
                            () -> together.stream()
                                    .min(Comparator.<BlockPos>comparingDouble(foot -> Mth.square(foot.getX() - x) + Mth.square(foot.getZ() - z))
                                            .thenComparing(IN_ORDER))
                                    .ifPresent(sown::add));
        }
        return sown;
    }

    /** The same for a tree that still stands: under a trunk on roots it is the ground below them, since that is where it was planted. */
    public static List<BlockPos> sownUnder(ServerLevel level, Tree tree, List<BlockPos> roots) {
        List<BlockPos> sown = sownAt(tree.feet());
        return standsOnRoots(level, tree) ? sown.stream().map(foot -> groundUnder(level, foot, roots)).toList() : sown;
    }

    /** One that stands on the earth stands where it was planted, and what is deeper is a tree on the floor below. */
    static boolean standsOnRoots(ServerLevel level, Tree tree) {
        return tree.feet().stream().anyMatch(foot -> isRoot(level.getBlockState(foot.below())));
    }

    /** Down from a trunk, through the roots that fall with it and the air or water between them. */
    private static BlockPos groundUnder(ServerLevel level, BlockPos foot, List<BlockPos> roots) {
        BlockPos place = foot;
        for (int down = 0; down < DEEPEST_SAPLING; down++) {
            if (!roots.contains(place.below()) && !level.getBlockState(place.below()).canBeReplaced()) {
                return place;
            }
            place = place.below();
        }
        return foot;
    }

    /** A young tree in this place as this player, who is asked about it. False where something stands, where it would not live, and where a claim says no. */
    public static boolean plant(ServerLevel level, ServerPlayer player, BlockPos at, Block grows) {
        BlockState young = grows.defaultBlockState();
        if (young.hasProperty(BlockStateProperties.WATERLOGGED)) {
            young = young.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(at).is(Fluids.WATER));
        }
        return level.getBlockState(at).canBeReplaced() && young.canSurvive(level, at) && AsPlayer.place(level, player, at, young);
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
    public static @Nullable Block saplingOf(@Nullable Block leaf) {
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
