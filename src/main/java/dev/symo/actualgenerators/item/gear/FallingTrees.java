package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.world.TreeFeller;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The trees that Arc Cutters are taking down. All of them together lose {@code cutterBlocksPerTick} blocks a tick: a
 * tree of two thousand blocks in one tick held the whole server up, most of all among other mods, which look at every
 * single break. A tree of no more than that many falls whole in the tick it is cut in.
 *
 * <p>The logs go through the player's hands and are paid for one by one, from the top down, then the roots, then the leaves,
 * which drop what they drop when they decay. What drops lies at the log that was hit ({@link Swing}).
 *
 * <p>A cutter that runs dry or is put away leaves the rest standing, and so does a chunk that goes while the tree falls. The next
 * cut goes on with it: a trunk whose leaves are gone is no tree to {@link TreeFeller} any more, so what was left of it is
 * remembered for a while. Nothing is saved: a
 * tree half felled when the server stops is a smaller tree. Server thread only.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class FallingTrees {
    private static final List<Falling> FALLING = new ArrayList<>();
    /** What may still be taken before the tick ends: first by the cuts made in it, then by the trees already falling. */
    private static int left;
    /** What stands of trees that stopped halfway, the newest last. */
    private static final List<Half> HALF = new ArrayList<>();
    private static final int MOST_HALF = 32;
    /** Five minutes: whoever builds something of logs in the same place later wants one log at a time. */
    private static final int REMEMBERED_TICKS = 6_000;

    private record Half(ServerLevel level, List<BlockPos> wood, List<BlockPos> leaves, @Nullable Replanting replanting, long since) {
        boolean isOf(ServerLevel where, BlockPos log) {
            return level == where && where.getGameTime() - since <= REMEMBERED_TICKS && wood.contains(log);
        }
    }

    private static final class Falling {
        final ServerLevel level;
        final ServerPlayer player;
        final List<BlockPos> wood;
        final List<BlockPos> leaves;
        /** The log that was hit. */
        final BlockPos hit;
        /** The Seeder's, where one is at work. */
        final @Nullable Replanting replanting;
        /** The Magnet's: one for all the ticks it takes. */
        final Magnet.Pull pull = new Magnet.Pull();
        /** Wood whose chunk was not there when its turn came. */
        final List<BlockPos> outOfReach = new ArrayList<>();
        int next;

        Falling(ServerLevel level, ServerPlayer player, List<BlockPos> wood, List<BlockPos> leaves, BlockPos hit, @Nullable Replanting replanting) {
            this.level = level;
            this.player = player;
            this.wood = wood;
            this.leaves = leaves;
            this.hit = hit;
            this.replanting = replanting;
        }
    }

    private FallingTrees() {
    }

    /** Whether a tree is still on its way down. */
    public static boolean isAnyFalling() {
        return !FALLING.isEmpty();
    }

    /** Begins with a tree right now, but for the block that was hit: the game takes that one itself. */
    static void fell(ServerLevel level, ServerPlayer player, TreeFeller.Tree tree, BlockPos hit) {
        Set<BlockPos> wood = new LinkedHashSet<>(tree.logsFromTheTop());
        List<BlockPos> roots = TreeFeller.rootsOf(level, tree, GearStats.cutterMostLogs());
        wood.addAll(roots);
        // Felled halfway before, it has branches and leaves that hang from logs that are gone.
        Set<BlockPos> leaves = new LinkedHashSet<>(tree.leaves());
        for (Half half : List.copyOf(HALF)) {
            if (half.isOf(level, hit)) {
                wood.addAll(half.wood);
                leaves.addAll(half.leaves);
                HALF.remove(half);
            }
        }
        begin(level, player, new ArrayList<>(wood), List.copyOf(leaves), hit, GearModules.isOn(player.getMainHandItem(), GearModule.SEEDER)
                ? Replanting.of(level, tree, roots) : null);
    }

    /** Goes on with a tree that stopped halfway, where this log is of one; false where it is of none. */
    static boolean goOnWith(ServerLevel level, ServerPlayer player, BlockPos hit) {
        for (Half half : HALF) {
            if (half.isOf(level, hit)) {
                HALF.remove(half);
                begin(level, player, new ArrayList<>(half.wood), half.leaves, hit, half.replanting == null ? null : half.replanting.again());
                return true;
            }
        }
        return false;
    }

    private static void begin(ServerLevel level, ServerPlayer player, List<BlockPos> wood, List<BlockPos> leaves, BlockPos hit,
            @Nullable Replanting replanting) {
        wood.remove(hit);
        Falling falling = new Falling(level, player, wood, leaves, hit, replanting);
        Swing.with(level, player, hit, falling.pull, replanting, () -> {
            // Another mod's machine holds the cutter for this one call, and takes along what falls in it.
            boolean atOnce = player instanceof FakePlayer;
            int before = left;
            if (atOnce) {
                left = Integer.MAX_VALUE;
            }
            try {
                if (!goOn(falling) && !atOnce) {
                    FALLING.add(falling);
                }
            } catch (RuntimeException | Error thrown) {
                // The game has not taken the log that was hit yet, and will not now: it stands with the rest, and a hit on either goes on.
                falling.outOfReach.add(hit);
                remember(falling);
                throw thrown;
            } finally {
                if (atOnce) {
                    left = before;
                }
            }
        });
    }

    /** What stands of it, where something does. */
    private static void remember(Falling tree) {
        List<BlockPos> wood = new ArrayList<>(tree.outOfReach);
        wood.addAll(tree.wood.subList(Math.min(tree.next, tree.wood.size()), tree.wood.size()));
        if (tree.replanting != null) {
            if (wood.isEmpty()) {
                tree.replanting.felled();
            } else {
                tree.replanting.stopped();
            }
        }
        if (wood.isEmpty()) {
            return;
        }
        long now = tree.level.getGameTime();
        HALF.removeIf(half -> half.level == tree.level && now - half.since > REMEMBERED_TICKS);
        if (HALF.size() >= MOST_HALF) {
            HALF.removeFirst();
        }
        HALF.add(new Half(tree.level, wood, tree.leaves, tree.replanting, now));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!FALLING.isEmpty()) {
            FALLING.removeIf(FallingTrees::fallOn);
        }
        left = GearStats.cutterBlocksPerTick();
    }

    /** Before the players and the world are written down. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        stop();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        FALLING.clear();
        HALF.clear();
    }

    /** Every tree stops where it is: what a Seeder had kept of it is laid down, and nothing is remembered. */
    public static void stop() {
        for (Falling tree : FALLING) {
            Swing.after(tree.level, tree.player, tree.hit, tree.pull, tree.replanting, () -> remember(tree));
        }
        FALLING.clear();
        HALF.clear();
    }

    /** The ticks after the one it was cut in: what drops in them lies where the first of it does. */
    private static boolean fallOn(Falling tree) {
        boolean[] done = new boolean[1];
        Swing.after(tree.level, tree.player, tree.hit, tree.pull, tree.replanting, () -> done[0] = goOn(tree));
        return done[0];
    }

    /** As much of a tree as the tick has room for. True once nothing more is to be done about it. */
    private static boolean goOn(Falling tree) {
        if (left <= 0) {
            return false;
        }
        ServerPlayer player = tree.player;
        if (player.isRemoved() || !player.isAlive() || player.serverLevel() != tree.level) {
            remember(tree);
            return true;
        }
        int logs = tree.wood.size();
        for (; tree.next < logs && left > 0; tree.next++) {
            ItemStack cutter = player.getMainHandItem();
            if (!(cutter.getItem() instanceof ArcCutterItem) || !GearPower.canPay(player, cutter, GearPower.cost(cutter, GearCost.BLOCK))) {
                remember(tree);
                return true;
            }
            BlockPos at = tree.wood.get(tree.next);
            if (LiveChunks.isThereAround(tree.level, at)) {
                cut(tree.level, player, at);
            } else {
                tree.outOfReach.add(at);
            }
        }
        for (; tree.next >= logs && tree.next < logs + tree.leaves.size() && left > 0; tree.next++) {
            clear(tree.level, player, tree.leaves.get(tree.next - logs));
        }
        if (tree.next < logs + tree.leaves.size()) {
            return false;
        }
        remember(tree);
        return true;
    }

    /** What is gone by now costs nothing of the tick. */
    private static void cut(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.LOGS) || TreeFeller.isRoot(state)) {
            left--;
            if (level.mayInteract(player, pos)) {
                player.gameMode.destroyBlock(pos);
            }
        }
    }

    /** Leaves in a chunk that is gone decay there: no log holds them any more. */
    private static void clear(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockState leaf = LiveChunks.isThereAround(level, pos) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
        if (leaf.is(BlockTags.LEAVES)) {
            left--;
            if (AsPlayer.breaking(level, player, pos, leaf) == AsPlayer.Break.MINE) {
                if (!player.hasInfiniteMaterials()) {
                    Block.dropResources(leaf, level, pos);
                }
                level.removeBlock(pos, false);
            }
        }
    }
}
