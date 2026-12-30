package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Multiblocks with the same casing going on beside them: a second one wall to wall, a floor of it, a ceiling of it.
 *
 * <p>Found on 2026-12-30 by a rig that would not stand. The Crude Blast Furnace and the Annihilation Furnace measured their box
 * by the row of casing through the controller, and that row went on along the front of the furnace beside it. Two in one line
 * with their walls touching never both stood, and neither did one on a floor of its own casing.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BoxesSideBySideTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 2, 2);
    /** What "field" has room for: from {@link #CORNER} on, with one block to spare all round. */
    private static final int ACROSS = 22;
    private static final int TALL = 19;
    private static final int DEEP = 20;

    private BoxesSideBySideTests() {
    }

    /** Every multiblock there is, at the size its hologram starts with, two of them edge to edge with their fronts in one line. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void twoOfOneKindStandWallToWall(GameTestHelper helper) {
        standWallToWall(helper, false);
    }

    /** The same with both laid before either was looked at, as two are that an explosion took and somebody mended. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void twoOfOneKindLaidAtOnceStandWallToWall(GameTestHelper helper) {
        standWallToWall(helper, true);
    }

    private static void standWallToWall(GameTestHelper helper, boolean atOnce) {
        List<String> wrong = new ArrayList<>();
        int[] played = {0};
        var sequence = helper.startSequence();
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            var box = plan.box();
            if (2 * box.sizeX() > ACROSS || box.sizeY() > TALL || box.sizeZ() > DEEP) {
                continue;
            }
            played[0]++;
            BlockPos beside = CORNER.offset(box.sizeX(), 0, 0);
            sequence.thenExecute(() -> MultiblockRigs.buildShape(helper, CORNER, plan, pos -> true))
                    .thenExecuteAfter(atOnce ? 0 : 4, () -> MultiblockRigs.buildShape(helper, beside, plan, pos -> true))
                    .thenExecuteAfter(4, () -> {
                        boolean first = stands(helper, CORNER, plan);
                        boolean second = stands(helper, beside, plan);
                        if (!first || !second) {
                            wrong.add(plan.block().getName().getString() + " (the first " + first + ", the one beside it " + second + ")");
                        }
                        clear(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> {
                    helper.assertTrue(played[0] >= 8, "the rig: only " + played[0] + " kinds have room");
                    helper.assertTrue(wrong.isEmpty(), "two wall to wall do not both stand: " + wrong);
                })
                .thenSucceed();
    }

    /** The same with one box, and a coat of its own casing on every side but in front of the controller. A plate of a tap with more round it is a bigger plate. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aBoxStandsInACoatOfItsOwnCasing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] played = {0};
        var sequence = helper.startSequence();
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            var box = plan.box();
            if (plan.block() == ModBlocks.GEOTHERMAL_TAP.get()
                    || box.sizeX() + 1 > ACROSS || box.sizeY() + 1 > TALL || box.sizeZ() + 1 > DEEP) {
                continue;
            }
            played[0]++;
            sequence.thenExecute(() -> {
                        BlockPos far = CORNER.offset(box.sizeX(), box.sizeY(), box.sizeZ());
                        Block casing = MultiblockRigs.shellOf(plan.block());
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, -1, 0), far)) {
                            helper.setBlock(pos, casing);
                        }
                        MultiblockRigs.buildShape(helper, CORNER, plan, pos -> true);
                    })
                    .thenExecuteAfter(4, () -> {
                        if (!stands(helper, CORNER, plan)) {
                            wrong.add(plan.block().getName().getString());
                        }
                        clear(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> {
                    helper.assertTrue(played[0] >= 8, "the rig: only " + played[0] + " kinds have room");
                    helper.assertTrue(wrong.isEmpty(), "with more of its casing round it does not stand: " + wrong);
                })
                .thenSucceed();
    }

    /** A plate is the bore of one tap: a second cap on the plate of a tap that stands is none, and stands on all of it once the first is gone. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aPlateIsTheBoreOfOneTap(GameTestHelper helper) {
        BlockPos corner = CORNER.offset(0, 0, 4);
        BlockPos tap = MultiblockRigs.tapPos(corner, 7, 7);
        BlockPos other = MultiblockRigs.tapPos(corner, 13, 7);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildTap(helper, corner, 7, 7, pos -> true))
                .thenExecuteAfter(4, () -> {
                    helper.assertTrue(at(helper, tap).isFormed(), "the rig: a tap on a plate of seven stands");
                    // The same plate made thirteen long, and a second cap in the middle of that, beside the first.
                    MultiblockRigs.buildTap(helper, corner, 13, 7, pos -> true);
                })
                .thenExecuteAfter(4, () -> {
                    helper.assertTrue(at(helper, tap).isFormed(), "the rig: the first tap still stands");
                    helper.assertFalse(at(helper, other).isFormed(), "a second tap stands on the plate of the first");
                    helper.setBlock(tap, Blocks.AIR);
                })
                .thenExecuteAfter(4, () -> helper.assertTrue(at(helper, other).isFormed(), "the second tap stands once the first is gone"))
                .thenSucceed();
    }

    /** Taps in a row on one long plate, their caps laid before any was looked at, the middle one first: each stands on a plate of its own. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void tapsLaidInARowEachHaveAPlate(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence();
        for (int[] row : new int[][]{{5, 9}, {9, 5}, {7, 7}, {7, 7, 7}}) {
            List<BlockPos> taps = new ArrayList<>();
            sequence.thenExecute(() -> {
                        for (int middleFirst = row.length - 1; middleFirst >= 0; middleFirst--) {
                            int which = (middleFirst + row.length / 2) % row.length;
                            BlockPos corner = CORNER.east(java.util.Arrays.stream(row, 0, which).sum());
                            MultiblockRigs.buildTap(helper, corner, row[which], 9, pos -> true);
                            taps.add(MultiblockRigs.tapPos(corner, row[which], 9));
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        List<MultiblockControllerBlockEntity.Structure> plates = new ArrayList<>();
                        for (BlockPos tap : taps) {
                            var plate = at(helper, tap).structure();
                            if (plate == null) {
                                wrong.add("one of " + java.util.Arrays.toString(row) + " does not stand");
                            } else if (plates.stream().anyMatch(plate::touches)) {
                                wrong.add("two of " + java.util.Arrays.toString(row) + " share a part of the plate");
                            } else {
                                plates.add(plate);
                            }
                        }
                        int[] wide = plates.stream().sorted(java.util.Comparator.comparingInt(plate -> plate.min().getX())).mapToInt(plate -> plate.sizeX()).toArray();
                        if (row.length == 2 && !java.util.Arrays.equals(wide, row)) {
                            wrong.add(java.util.Arrays.toString(row) + " stand " + java.util.Arrays.toString(wide) + " wide");
                        }
                        clear(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), "taps in a row: " + wrong))
                .thenSucceed();
    }

    /** A plate that reaches over the corner of another tap's, which neither cap's own row shows: none where the smallest would, and what is free of it elsewhere. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void noTapStandsOnTheCornerOfAnothersPlate(GameTestHelper helper) {
        BlockPos first = CORNER.offset(5, 0, 5);
        BlockPos second = CORNER.offset(7, 0, 7);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildTap(helper, CORNER, 9, 9, pos -> true))
                .thenExecuteAfter(4, () -> {
                    helper.assertTrue(at(helper, MultiblockRigs.tapPos(CORNER, 9, 9)).isFormed(), "the rig: a tap on a plate of nine stands");
                    MultiblockRigs.buildTap(helper, first, 9, 9, pos -> true);
                })
                .thenExecuteAfter(4, () -> {
                    helper.assertFalse(at(helper, MultiblockRigs.tapPos(first, 9, 9)).isFormed(), "a tap stands whose smallest plate reaches over another's corner");
                    helper.setBlock(MultiblockRigs.tapPos(first, 9, 9), Blocks.AIR);
                    MultiblockRigs.buildTap(helper, second, 9, 9, pos -> true);
                })
                .thenExecuteAfter(4, () -> {
                    var standing = at(helper, MultiblockRigs.tapPos(CORNER, 9, 9)).structure();
                    var beside = at(helper, MultiblockRigs.tapPos(second, 9, 9)).structure();
                    helper.assertTrue(standing != null && beside != null, "a tap further off stands on what is free of the plate");
                    helper.assertFalse(standing.touches(beside), "its plate reaches over the other's corner");
                    helper.assertValueEqual(beside.sizeX() * beside.sizeZ(), 45, "the blocks of the largest plate that does not");
                })
                .thenSucceed();
    }

    /** A Resize onto the plate of the tap beside it says how much of it is in the way, and lays nothing: until then it took the casings and never stood. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aTapIsNotResizedOntoAnothersPlate(GameTestHelper helper) {
        BlockPos corner = CORNER.offset(3, 0, 3);
        BlockPos tap = MultiblockRigs.tapPos(corner, 5, 5);
        ServerPlayer player = LogicPadTests.withAConnection(helper, LogicPadTests.testPlayer(helper, "borer"));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(tap.north())));
        player.getInventory().add(new ItemStack(ModBlocks.GEOTHERMAL_CASING.get(), 64));
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, corner, 5, 5, pos -> true);
                    MultiblockRigs.buildTap(helper, corner.east(5), 5, 5, pos -> true);
                })
                .thenExecuteAfter(4, () -> {
                    MultiblockControllerBlockEntity controller = at(helper, tap);
                    helper.assertTrue(controller.isFormed(), "the rig: the first tap stands");
                    helper.assertTrue(at(helper, tap.east(5)).isFormed(), "the rig: the second tap stands");
                    controller.setPreviewSize(Extent.WIDTH, 9);
                    controller.setPreviewSize(Extent.DEPTH, 9);
                    controller.planRebuild(player);
                    helper.assertValueEqual(controller.planBlocked(), 10, "blocks of the other's plate in the way of a plate of nine");
                    helper.assertValueEqual(controller.needs(9, 2, 9).stream().mapToInt(MultiblockControllerBlockEntity.Need::lay).sum(), 56,
                            "blocks the list says are missing");
                    controller.startRebuild(player);
                    helper.assertFalse(controller.isBuilding(), "it resizes onto the other's plate");
                })
                .thenExecuteAfter(4, () -> helper.assertValueEqual(player.getInventory().countItem(ModBlocks.GEOTHERMAL_CASING.get().asItem()), 64,
                        "casings the player has left"))
                .thenSucceed();
    }

    /**
     * Every multiblock with a second controller where its wall should be: it does not stand, so Build and the list say the wall is
     * short of a block there. Said to be whole, a Resize took the old walls down, laid the new ones and stood no more.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aWallWithAnotherControllerInItIsShortOfABlock(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] played = {0};
        var sequence = helper.startSequence();
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            var box = plan.box();
            if (box.sizeX() > ACROSS || box.sizeY() > TALL || box.sizeZ() > DEEP) {
                continue;
            }
            sequence.thenExecute(() -> {
                        MultiblockRigs.buildShape(helper, CORNER, plan, pos -> true);
                        MultiblockControllerBlockEntity controller = controllerOf(helper, CORNER, plan);
                        BlockPos min = helper.absolutePos(CORNER);
                        BlockPos max = min.offset(box.sizeX() - 1, box.sizeY() - 1, box.sizeZ() - 1);
                        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                            if (!pos.equals(controller.getBlockPos()) && controller.requirementAt(min, max, pos) == MultiblockControllerBlockEntity.Requirement.SHELL) {
                                helper.getLevel().setBlockAndUpdate(pos, plan.block().defaultBlockState());
                                played[0]++;
                                break;
                            }
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        MultiblockControllerBlockEntity controller = controllerOf(helper, CORNER, plan);
                        BlockPos min = helper.absolutePos(CORNER);
                        BlockPos max = min.offset(box.sizeX() - 1, box.sizeY() - 1, box.sizeZ() - 1);
                        int missing = 0;
                        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                            if (!pos.equals(controller.getBlockPos()) && !controller.isRight(min, max, pos, helper.getLevel().getBlockState(pos), List.of())) {
                                missing++;
                            }
                        }
                        if (controller.isFormed() || missing != 1) {
                            wrong.add(plan.block().getName().getString() + (controller.isFormed() ? " stands" : " is said to miss " + missing));
                        }
                        clear(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> {
                    helper.assertTrue(played[0] >= 8, "the rig: only " + played[0] + " kinds have room");
                    helper.assertTrue(wrong.isEmpty(), "with another controller in the wall: " + wrong);
                })
                .thenSucceed();
    }

    /** A box that stands stays where it is when another of its size is whole under it, its ceiling the first one's floor and the controller in both fronts. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aStandingBoxIsNotLeftForAnotherUnderIt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence();
        for (Block block : List.of(ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.ANNIHILATION_FURNACE.get())) {
            int tall = block == ModBlocks.CRUDE_BLAST_FURNACE.get() ? 3 : AnnihilationFurnaceTests.HEIGHT;
            BlockPos corner = CORNER.above(tall - 1);
            BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
            sequence.thenExecute(() -> MultiblockRigs.buildBox(helper, corner, block, 3, tall, 3, pos -> true))
                    .thenExecuteAfter(4, () -> {
                        helper.assertTrue(at(helper, controller).isFormed(), "the rig: the upper box stands");
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, corner.offset(2, 0, 2))) {
                            boolean inside = pos.getX() == CORNER.getX() + 1 && pos.getZ() == CORNER.getZ() + 1 && pos.getY() > CORNER.getY() && pos.getY() < corner.getY();
                            if (!inside && helper.getBlockState(pos).isAir()) {
                                helper.setBlock(pos, MultiblockRigs.shellOf(block));
                            }
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        var box = at(helper, controller).structure();
                        if (box == null || !box.min().equals(helper.absolutePos(corner))) {
                            wrong.add(block.getName().getString() + (box == null ? " stands no more" : " went to the box under it"));
                        }
                        clear(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), "with a box under it: " + wrong))
                .thenSucceed();
    }

    private static boolean stands(GameTestHelper helper, BlockPos corner, MultiblockPlan plan) {
        return controllerOf(helper, corner, plan).isFormed();
    }

    /** The controller of a shape that was laid from {@code corner} on. */
    private static MultiblockControllerBlockEntity controllerOf(GameTestHelper helper, BlockPos corner, MultiblockPlan plan) {
        var box = plan.box();
        for (BlockPos at : BlockPos.betweenClosed(box.min(), box.max())) {
            if (plan.blockAt(box, at) == plan.block()) {
                return at(helper, corner.offset(at.subtract(box.min())));
            }
        }
        throw new GameTestAssertException("the rig: no controller in " + plan.block().getName().getString());
    }

    private static MultiblockControllerBlockEntity at(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, MultiblockControllerBlockEntity.class);
    }

    private static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(23, 21, 23))) {
            if (!helper.getBlockState(pos).isAir()) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
