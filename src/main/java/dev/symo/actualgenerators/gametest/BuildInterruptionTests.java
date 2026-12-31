package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A build, and a resize, that loses its player part-way: the player leaves while it runs, or is
 * kicked from the team.
 *
 * <p>Seven ways to lose the player (a logout, a death, another dimension, walking off, the
 * controller saved and loaded, a claim that starts saying no, a second press) against three
 * jobs: a build of the smallest furnace, a resize of it to 5x7x5 stopped while the old walls
 * come down, and the same resize stopped while the new ones go up. For each of the twenty-one:
 * the job stops, nothing is laid or taken down after the loss, no casing is made or lost
 * (standing, carried and on the ground add up to what there was), the player is told why where
 * there is a player to tell, and the next press of the window's tab finishes the box.
 *
 * <p>The claim here is a listener standing in for a claim mod; the real one, a builder kicked
 * out of an FTB team mid-build, is {@code FtbChunksClaimTests} under {@code -Pcompat}. The other
 * dimension is the player's level changed under them, not a trip through a portal.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BuildInterruptionTests {
    private static final String ARENA = AnnihilationFurnaceTests.ARENA;
    private static final BlockPos CORNER = AnnihilationFurnaceTests.CORNER;
    private static final BlockPos CONTROLLER = MultiblockRigs.controllerPos(CORNER, AnnihilationFurnaceTests.WIDTH);

    private static final String STOPPED = "message.actualgenerators.build.stopped";
    private static final String TOO_FAR = "message.actualgenerators.build.tooFar";
    private static final String REFUSED = "message.actualgenerators.build.refused";

    /** The small shell and the big one, each without its controller. */
    private static final int SMALL = 57;
    private static final int BIG = 129;
    /** What a resize from the small box to the big one takes down, and lays. */
    private static final int DOWN = 25;
    private static final int UP = 97;

    private BuildInterruptionTests() {
    }

    /** What the controller is doing when its player is lost. */
    private enum Job {
        /** The smallest furnace out of the inventory, one tick in: sixteen of 57 laid. */
        BUILD("a build", 1, 64, 0, SMALL),
        /** A resize one tick in: sixteen of the 25 old casings down, nothing new laid. */
        COMING_DOWN("a resize taking the old walls down", 1, 128, SMALL, BIG),
        /** The same resize three ticks in: the old walls are down, 23 of the 97 new casings laid. */
        GOING_UP("a resize laying the new walls", 3, 128, SMALL, BIG);

        private final String name;
        private final int ticksIn;
        private final int given;
        private final int standsFirst;
        private final int standsLast;

        Job(String name, int ticksIn, int given, int standsFirst, int standsLast) {
            this.name = name;
            this.ticksIn = ticksIn;
            this.given = given;
            this.standsFirst = standsFirst;
            this.standsLast = standsLast;
        }

        boolean resizes() {
            return this != BUILD;
        }
    }

    /** One way a build loses its player. A fresh one a test: some keep what they dropped or shut. */
    private abstract static class Loss {
        private final String name;

        Loss(String name) {
            this.name = name;
        }

        /** The key the player is told as the job stops, or null where nobody is there to be told. */
        abstract @Nullable String told();

        abstract void happens(GameTestHelper helper, ServerPlayer player);

        /** Whoever presses again, carrying all the lost player still had. */
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            return player;
        }

        /** Casings of the player's that lie on the ground. */
        int onTheGround() {
            return 0;
        }

        void over() {
        }
    }

    private static final class Logout extends Loss {
        Logout() {
            super("the player logged out");
        }

        @Override
        @Nullable String told() {
            return null;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            // What the player list does with a player who leaves.
            player.disconnect();
            player.remove(Entity.RemovalReason.UNLOADED_WITH_PLAYER);
        }

        @Override
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            ServerPlayer again = builder(helper);
            again.getInventory().replaceWith(player.getInventory());
            return again;
        }
    }

    private static final class Death extends Loss {
        private final List<ItemEntity> dropped = new ArrayList<>();

        Death() {
            super("the player died");
        }

        @Override
        String told() {
            return STOPPED;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            Vec3 eye = player.getEyePosition();
            int carried = carried(player);
            if (!player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE) || player.isAlive()) {
                throw new GameTestAssertException("the rig: the test player does not die");
            }
            // A death throws what was carried about; held here, so none of it leaves the test.
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(eye, eye).inflate(1.0),
                    item -> item.getItem().is(ModItems.EXTREME_TEMPERATURE_CASING.get()))) {
                item.setDeltaMovement(Vec3.ZERO);
                item.setNoGravity(true);
                dropped.add(item);
            }
            if (onTheGround() != carried || carried(player) != 0) {
                throw new GameTestAssertException("the rig: a death drops what is carried: " + carried + " carried, "
                        + onTheGround() + " on the ground, " + carried(player) + " kept");
            }
        }

        @Override
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            ServerPlayer again = builder(helper);
            for (ItemEntity item : dropped) {
                if (item.isAlive()) {
                    again.getInventory().add(item.getItem().copy());
                    item.discard();
                }
            }
            return again;
        }

        @Override
        int onTheGround() {
            int found = 0;
            for (ItemEntity item : dropped) {
                if (item.isAlive()) {
                    found += item.getItem().getCount();
                }
            }
            return found;
        }
    }

    private static final class OtherDimension extends Loss {
        OtherDimension() {
            super("the player went to another dimension");
        }

        @Override
        String told() {
            return TOO_FAR;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
                if (level != helper.getLevel()) {
                    player.setServerLevel(level);
                    return;
                }
            }
            throw new GameTestAssertException("the rig: the test server has one dimension only");
        }

        @Override
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            player.setServerLevel(helper.getLevel());
            return player;
        }
    }

    private static final class WalksOff extends Loss {
        WalksOff() {
            super("the player walked two hundred blocks off");
        }

        @Override
        String told() {
            return TOO_FAR;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            player.setPos(player.position().add(200, 0, 0));
        }

        @Override
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            player.setPos(helper.absoluteVec(Vec3.atCenterOf(CONTROLLER)));
            return player;
        }
    }

    private static final class SavedAndLoaded extends Loss {
        SavedAndLoaded() {
            super("the controller was saved and loaded");
        }

        @Override
        @Nullable String told() {
            return null;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            Saves.reload(helper, CONTROLLER);
        }
    }

    /** A claim that starts refusing this player every block, laid or taken down, and stops again. */
    private static final class ClaimSaysNo extends Loss {
        private @Nullable ServerPlayer shutOut;
        private final Consumer<BlockEvent.EntityPlaceEvent> places = event -> {
            if (event.getEntity() == shutOut) {
                event.setCanceled(true);
            }
        };
        private final Consumer<BlockEvent.BreakEvent> breaks = event -> {
            if (event.getPlayer() == shutOut) {
                event.setCanceled(true);
            }
        };

        ClaimSaysNo() {
            super("the claim began refusing the player");
        }

        @Override
        String told() {
            return REFUSED;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            shutOut = player;
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, places);
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, breaks);
        }

        @Override
        ServerPlayer comesBack(GameTestHelper helper, ServerPlayer player) {
            shutOut = null;
            return player;
        }

        @Override
        void over() {
            NeoForge.EVENT_BUS.unregister(places);
            NeoForge.EVENT_BUS.unregister(breaks);
        }
    }

    private static final class SecondPress extends Loss {
        SecondPress() {
            super("the tab was pressed again");
        }

        @Override
        String told() {
            return STOPPED;
        }

        @Override
        void happens(GameTestHelper helper, ServerPlayer player) {
            pressTheTab(helper, player);
        }
    }

    // ------------------------------------------------------------------ a build

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhosePlayerLogsOutStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new Logout());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhosePlayerDiesStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new Death());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhosePlayerLeavesTheDimensionStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new OtherDimension());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhosePlayerWalksOffStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new WalksOff());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhoseControllerIsSavedAndLoadedStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new SavedAndLoaded());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildTheClaimStartsRefusingStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.BUILD, new ClaimSaysNo());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildStoppedByASecondPressIsFinishedByTheNext(GameTestHelper helper) {
        run(helper, Job.BUILD, new SecondPress());
    }

    // ------------------------------------------------------------------ a resize, the old walls coming down

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownWhosePlayerLogsOutStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new Logout());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownWhosePlayerDiesStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new Death());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownWhosePlayerLeavesTheDimensionStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new OtherDimension());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownWhosePlayerWalksOffStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new WalksOff());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownWhoseControllerIsSavedAndLoadedStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new SavedAndLoaded());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownTheClaimStartsRefusingStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new ClaimSaysNo());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeComingDownStoppedByASecondPressIsFinishedByTheNext(GameTestHelper helper) {
        run(helper, Job.COMING_DOWN, new SecondPress());
    }

    // ------------------------------------------------------------------ a resize, the new walls going up

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpWhosePlayerLogsOutStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new Logout());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpWhosePlayerDiesStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new Death());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpWhosePlayerLeavesTheDimensionStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new OtherDimension());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpWhosePlayerWalksOffStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new WalksOff());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpWhoseControllerIsSavedAndLoadedStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new SavedAndLoaded());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpTheClaimStartsRefusingStopsAndTheNextPressFinishesIt(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new ClaimSaysNo());
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeGoingUpStoppedByASecondPressIsFinishedByTheNext(GameTestHelper helper) {
        run(helper, Job.GOING_UP, new SecondPress());
    }

    // ------------------------------------------------------------------ the one test they all are

    private static void run(GameTestHelper helper, Job job, Loss loss) {
        ServerPlayer player = builder(helper);
        String what = job.name + ", and " + loss.name;
        int everyCasing = job.given + job.standsFirst;
        int[] stoodAtTheLoss = new int[1];
        ServerPlayer[] back = new ServerPlayer[1];
        helper.startSequence()
                .thenExecute(() -> layOut(helper, job, player))
                .thenExecuteAfter(5, () -> begin(helper, job, player))
                .thenExecuteAfter(job.ticksIn, () -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    int left = machine.buildLeft();
                    boolean midWay = switch (job) {
                        case BUILD -> left > 0 && left < SMALL;
                        case COMING_DOWN -> left > UP && left < UP + DOWN;
                        case GOING_UP -> left > 0 && left < UP;
                    };
                    helper.assertTrue(midWay, "the rig: " + job.name + " is mid-way " + job.ticksIn
                            + " ticks in, with " + left + " blocks left");
                    loss.happens(helper, player);
                    stoodAtTheLoss[0] = standing(helper);
                    helper.assertValueEqual(stoodAtTheLoss[0] + carried(player) + loss.onTheGround(), everyCasing,
                            "the rig: casings standing, carried and on the ground as " + loss.name);
                })
                .thenExecuteAfter(3, () -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(!machine.isBuilding(), what + ": three ticks on it is still at work");
                    helper.assertValueEqual(standing(helper), stoodAtTheLoss[0],
                            what + ": casings standing three ticks on (nothing is laid or taken down without the player)");
                    helper.assertValueEqual(standing(helper) + carried(player) + loss.onTheGround(), everyCasing,
                            what + ": casings standing, carried and on the ground (none made, none lost)");
                    List<String> heard = LogicPadTests.heard(player);
                    if (loss.told() != null && (heard.isEmpty() || !heard.get(heard.size() - 1).equals(loss.told()))) {
                        throw new GameTestAssertException(what + ": the last thing the player is told is "
                                + (heard.isEmpty() ? "nothing" : heard.get(heard.size() - 1)) + ", not " + loss.told());
                    }
                    back[0] = loss.comesBack(helper, player);
                    pressTheTab(helper, back[0]);
                })
                .thenExecuteAfter(40, () -> {
                    loss.over();
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(machine.isFormed(), what + ": the next press of the tab does not finish the box ("
                            + standing(helper) + " of " + job.standsLast + " casings stand, " + machine.buildBlocked()
                            + " in the way, " + machine.buildRefused() + " refused)");
                    if (job.resizes()) {
                        helper.assertValueEqual(machine.structure().sizeX(), 5, what + ": the box's width after the next press");
                        helper.assertValueEqual(machine.structure().sizeZ(), 5, what + ": the box's depth after the next press");
                    }
                    helper.assertValueEqual(standing(helper), job.standsLast, what + ": casings standing in the finished box");
                    helper.assertValueEqual(carried(back[0]), everyCasing - job.standsLast,
                            what + ": casings the player is left with (none made, none lost)");
                    if (back[0] == player && loss.onTheGround() == 0) {
                        helper.assertValueEqual(LogicPadTests.newsOf(player, ModItems.EXTREME_TEMPERATURE_CASING.get()), carried(player) - job.given,
                                what + ": casings the player was told went out of the inventory and came back into it");
                    }
                })
                .thenSucceed();
    }

    /** What stands before the press, and the casings in the player's hands. */
    private static void layOut(GameTestHelper helper, Job job, ServerPlayer player) {
        // The floor under the bigger box is dug out first, as a player has to.
        for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, 0, 4))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        AnnihilationFurnaceTests.clearBox(helper);
        if (job.resizes()) {
            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                    AnnihilationFurnaceTests.WIDTH, AnnihilationFurnaceTests.HEIGHT, AnnihilationFurnaceTests.DEPTH,
                    pos -> true);
        } else {
            helper.setBlock(CONTROLLER, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        }
        player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), job.given));
    }

    /** The press that starts the job, a few ticks after {@link #layOut}. */
    private static void begin(GameTestHelper helper, Job job, ServerPlayer player) {
        AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
        if (job.resizes()) {
            helper.assertTrue(machine.isFormed(), "the rig: the small box stands");
            machine.setPreviewSize(Extent.WIDTH, 5);
            machine.setPreviewSize(Extent.DEPTH, 5);
        }
        helper.assertValueEqual(standing(helper), job.standsFirst, "the rig: casings standing before the press");
        pressTheTab(helper, player);
        helper.assertTrue(machine.isBuilding(), "the rig: the press started " + job.name);
    }

    // ------------------------------------------------------------------ others at work on the same spot

    /**
     * While a build is on its way somebody lays one of its blocks by hand and something else in another of its spots: the
     * first is not laid again nor paid for, the second is left standing, and once it is gone the next press closes the box.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatOthersLayUnderABuildIsNeitherLaidAgainNorBroken(GameTestHelper helper) {
        ServerPlayer player = builder(helper);
        BlockPos byHand = CORNER.above(AnnihilationFurnaceTests.HEIGHT - 1);
        BlockPos foreign = byHand.east();
        helper.startSequence()
                .thenExecute(() -> layOut(helper, Job.BUILD, player))
                .thenExecuteAfter(5, () -> begin(helper, Job.BUILD, player))
                .thenExecuteAfter(Job.BUILD.ticksIn, () -> {
                    helper.assertTrue(helper.getBlockState(byHand).isAir() && helper.getBlockState(foreign).isAir(), "the rig: the build is not up there yet");
                    helper.setBlock(byHand, ModBlocks.EXTREME_TEMPERATURE_CASING.get());
                    helper.setBlock(foreign, Blocks.OBSIDIAN);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(!machine.isBuilding() && !machine.isFormed(), "the rig: the build has ended with a hole in it");
                    helper.assertTrue(helper.getBlockState(foreign).is(Blocks.OBSIDIAN), "a block somebody laid under a build is broken by it");
                    helper.assertValueEqual(standing(helper), SMALL - 1, "casings standing beside what was in the way");
                    helper.assertValueEqual(machine.buildBlocked(), 1, "spots the window says something is in the way of");
                    helper.assertValueEqual(carried(player), Job.BUILD.given - (SMALL - 2), "casings carried, one of the box was laid by somebody else");
                    helper.setBlock(foreign, Blocks.AIR);
                    pressTheTab(helper, player);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isFormed(), "the next press leaves the hole");
                    helper.assertValueEqual(carried(player), Job.BUILD.given - (SMALL - 1), "casings carried with the box whole");
                })
                .thenSucceed();
    }

    /** A bucket emptied where a running Build has a wall to lay is a block in the way as any other: the source was laid over and gone. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSourcePouredUnderABuildIsNotLaidOver(GameTestHelper helper) {
        ServerPlayer player = builder(helper);
        BlockPos poured = CORNER.above(AnnihilationFurnaceTests.HEIGHT - 1).east();
        helper.startSequence()
                .thenExecute(() -> layOut(helper, Job.BUILD, player))
                .thenExecuteAfter(5, () -> begin(helper, Job.BUILD, player))
                .thenExecuteAfter(Job.BUILD.ticksIn, () -> {
                    helper.assertTrue(helper.getBlockState(poured).isAir(), "the rig: the build is not up there yet");
                    helper.setBlock(poured, ModBlocks.CORIUM.get());
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(poured)).isSource(), "a source of Corium poured under a build is laid over");
                    helper.assertTrue(!machine.isBuilding() && !machine.isFormed(), "the rig: the build has ended with a hole in it");
                    helper.assertValueEqual(machine.buildBlocked(), 1, "spots the window says something is in the way of");
                })
                .thenSucceed();
    }

    /** While a Resize takes the old walls down one of their blocks is swapped by hand: what stands there now is not the box's, and stays. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBlockSwappedUnderAResizeIsNotTakenDownWithTheWalls(GameTestHelper helper) {
        ServerPlayer player = builder(helper);
        BlockPos[] swapped = new BlockPos[1];
        int[] before = new int[1];
        helper.startSequence()
                .thenExecute(() -> layOut(helper, Job.COMING_DOWN, player))
                .thenExecuteAfter(5, () -> {
                    before[0] = standing(helper) + carried(player);
                    begin(helper, Job.COMING_DOWN, player);
                    // The lowest wall of the old box that is inside the new one: the last to come down.
                    swapped[0] = CORNER.offset(0, 1, 1);
                    helper.assertTrue(helper.getBlockState(swapped[0]).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get()), "the rig: a wall stands there");
                    helper.setBlock(swapped[0], Blocks.OBSIDIAN);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(!machine.isBuilding(), "the rig: the resize has ended");
                    helper.assertTrue(helper.getBlockState(swapped[0]).is(Blocks.OBSIDIAN), "a block swapped under a resize is taken down with the old walls");
                    helper.assertValueEqual(standing(helper) + carried(player), before[0] - 1, "casings standing and carried, all but the one that was swapped");
                    helper.setBlock(swapped[0], Blocks.AIR);
                    pressTheTab(helper, player);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isFormed(), "with it gone the bigger box does not stand");
                    helper.assertValueEqual(standing(helper), BIG, "casings of the bigger box");
                    helper.assertValueEqual(standing(helper) + carried(player), before[0] - 1, "casings standing and carried in the end");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a wrench on a controller at work

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aControllerThatIsBuildingIsNotTurnedAndSaysSo(GameTestHelper helper) {
        clickTheControllerWithAWrench(helper, Job.BUILD);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aControllerHalfTakenDownIsNotTurnedAndSaysWhatToDo(GameTestHelper helper) {
        clickTheControllerWithAWrench(helper, Job.COMING_DOWN);
    }

    /**
     * A click of the Wrench on a controller part-way through its job, and one after a second press
     * has stopped it: not turned while it is at work, whichever way round it works; stopped, a
     * build has nothing that hangs on the front and is turned, a resize has half its old walls up
     * and is not. Each refusal names its own reason (a stopped resize said "its multiblock stands").
     */
    private static void clickTheControllerWithAWrench(GameTestHelper helper, Job job) {
        ServerPlayer player = builder(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
        helper.startSequence()
                .thenExecute(() -> layOut(helper, job, player))
                .thenExecuteAfter(5, () -> begin(helper, job, player))
                .thenExecuteAfter(job.ticksIn, () -> {
                    LogicPadTests.rightClick(helper, player, CONTROLLER, false);
                    assertFrontAndWord(helper, player, job.name + " under way", Direction.NORTH, "message.actualgenerators.wrench.building");
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isBuilding(),
                            job.name + " goes on after the click");
                    pressTheTab(helper, player);
                    helper.assertTrue(!AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isBuilding(),
                            "the rig: a second press stops " + job.name);
                    LogicPadTests.rightClick(helper, player, CONTROLLER, false);
                    if (job.resizes()) {
                        assertFrontAndWord(helper, player, job.name + " stopped", Direction.NORTH, "message.actualgenerators.wrench.half_down");
                    } else {
                        assertFrontAndWord(helper, player, job.name + " stopped", Direction.EAST, STOPPED);
                    }
                })
                .thenSucceed();
    }

    private static void assertFrontAndWord(GameTestHelper helper, ServerPlayer player, String when, Direction front, String word) {
        helper.assertValueEqual(helper.getBlockState(CONTROLLER).getValue(MultiblockControllerBlock.FACING), front,
                "the front after a click of the wrench, " + when);
        List<String> heard = LogicPadTests.heard(player);
        helper.assertValueEqual(heard.isEmpty() ? "nothing" : heard.get(heard.size() - 1), word,
                "the last thing the player was told, " + when);
    }

    /** A player at the controller, with a connection: a death sends its player a packet. */
    private static ServerPlayer builder(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.withAConnection(helper, LogicPadTests.testPlayer(helper, "builder"));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(CONTROLLER)));
        return player;
    }

    private static int carried(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get());
    }

    /** Casings standing anywhere the small box or the big one has a block. */
    private static int standing(GameTestHelper helper) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0),
                CORNER.offset(3, AnnihilationFurnaceTests.HEIGHT - 1, 4))) {
            if (helper.getBlockState(pos).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get())) {
                found++;
            }
        }
        return found;
    }

    /**
     * The window's build tab as the client presses it ({@code MultiblockPreviewRow.clickBuildTab}
     * and its popover's Rebuild): Build while nothing stands, Rebuild while a box does.
     */
    private static void pressTheTab(GameTestHelper helper, ServerPlayer player) {
        AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
        if (!(helper.getBlockEntity(CONTROLLER) instanceof MenuProvider provider)) {
            throw new GameTestAssertException("the rig: no window on the controller");
        }
        AbstractContainerMenu window = provider.createMenu(1, player.getInventory(), player);
        int button = machine.isFormed() ? MultiblockControllerMenu.BUTTON_REBUILD : MultiblockControllerMenu.BUTTON_BUILD;
        if (window == null || !window.clickMenuButton(player, button)) {
            throw new GameTestAssertException("the rig: the controller's window does not answer button " + button);
        }
    }

    /** Dug out by hand instead of by the next press, the old walls went on holding the controller to its front. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aControllerWhoseOldWallsWereDugOutByHandIsTurned(GameTestHelper helper) {
        ServerPlayer player = builder(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
        helper.startSequence()
                .thenExecute(() -> layOut(helper, Job.COMING_DOWN, player))
                .thenExecuteAfter(5, () -> begin(helper, Job.COMING_DOWN, player))
                .thenExecuteAfter(Job.COMING_DOWN.ticksIn, () -> {
                    pressTheTab(helper, player);
                    helper.assertTrue(!AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isBuilding() && standing(helper) > 0,
                            "the rig: half of the old walls are up");
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, AnnihilationFurnaceTests.HEIGHT - 1, 4))) {
                        if (!pos.equals(CONTROLLER)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                })
                .thenExecuteAfter(3, () -> {
                    LogicPadTests.rightClick(helper, player, CONTROLLER, false);
                    helper.assertValueEqual(helper.getBlockState(CONTROLLER).getValue(MultiblockControllerBlock.FACING), Direction.EAST,
                            "the front after a click of the wrench, with none of the old walls left");
                })
                .thenSucceed();
    }

    /** Somebody walks into a build: the block that would close round them is left out and counted, and laid by the next press. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBuildWallsNobodyIn(GameTestHelper helper) {
        ServerPlayer player = builder(helper);
        BlockPos spot = CORNER.above(AnnihilationFurnaceTests.HEIGHT - 1).east();
        Chicken[] there = new Chicken[1];
        helper.startSequence()
                .thenExecute(() -> layOut(helper, Job.BUILD, player))
                .thenExecuteAfter(5, () -> begin(helper, Job.BUILD, player))
                .thenExecuteAfter(Job.BUILD.ticksIn, () -> {
                    helper.assertTrue(helper.getBlockState(spot).isAir(), "the rig: the build is not up there yet");
                    there[0] = helper.spawnWithNoFreeWill(EntityType.CHICKEN, spot);
                    there[0].setNoGravity(true);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, CONTROLLER);
                    helper.assertTrue(!machine.isBuilding(), "the rig: the build has ended");
                    helper.assertTrue(helper.getBlockState(spot).isAir(), "a wall is built through the chicken that stands there");
                    helper.assertValueEqual(there[0].getHealth(), there[0].getMaxHealth(), "the chicken's health");
                    helper.assertValueEqual(machine.buildBlocked(), 1, "spots the window says something is in the way of");
                    helper.assertValueEqual(carried(player), Job.BUILD.given - (SMALL - 1), "casings carried with one spot open");
                    there[0].discard();
                    pressTheTab(helper, player);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, CONTROLLER).isFormed(), "the next press leaves the hole");
                    helper.assertValueEqual(carried(player), Job.BUILD.given - SMALL, "casings carried with the box whole");
                })
                .thenSucceed();
    }
}
