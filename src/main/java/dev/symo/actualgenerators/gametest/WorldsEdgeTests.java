package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlock;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.SearchingMachineBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Past the world border and in the spawn protection the game lets nobody click, break or place. A
 * tool of ours that does more than the one block that was clicked asks the same of every other
 * block ({@code mayInteract}). Each rig has one thing on either side of the border: the near one is
 * done, so the far one was left alone for the border and for nothing else.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WorldsEdgeTests {
    private static final String ARENA = "arena";
    /** Half as wide as the world is while a test looks. */
    private static final int HALF = 20;
    private static final BlockPos NEAR = new BlockPos(4, 2, 4);
    private static final BlockPos FAR = new BlockPos(4, 2, 6);

    private WorldsEdgeTests() {
    }

    /** Ends the world behind {@code last}, for as long as {@code what} runs: every other test stands in the same world. */
    private static void endingAt(GameTestHelper helper, BlockPos last, Direction outwards, Runnable what) {
        WorldBorder border = helper.getLevel().getWorldBorder();
        double x = border.getCenterX();
        double z = border.getCenterZ();
        double size = border.getSize();
        BlockPos at = helper.absolutePos(last);
        // A block's south and east faces are one further on than its own place.
        int face = outwards.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        boolean alongX = outwards.getAxis() == Direction.Axis.X;
        try {
            border.setCenter(at.getX() + (alongX ? face - outwards.getStepX() * HALF : 0), at.getZ() + (alongX ? 0 : face - outwards.getStepZ() * HALF));
            border.setSize(2 * HALF);
            helper.assertTrue(border.isWithinBounds(at) && !border.isWithinBounds(at.relative(outwards)), "the rig: the world ends behind " + last);
            what.run();
        } finally {
            border.setSize(size);
            border.setCenter(x, z);
        }
    }

    private static final String MACHINES = "worlds_edge_machines";
    /** Longer than the slowest of them takes for one more. */
    private static final int ONE_MORE = 300;
    /** Where the world ended before: its middle and how wide it is. */
    private static double[] ended;

    /** A machine with one thing on the last row of the world and the same on the first one past it, and what stands there untouched. */
    private record AtWork(String name, BlockPos near, BlockState untouched) {
        BlockPos past() {
            return near.south(2);
        }
    }

    /**
     * What works the world by itself asks as a hand does, for every block. They work by the world's own clock, so its edge is there
     * for as long as they take, and no other test beside it.
     */
    @GameTest(template = "field", batch = MACHINES, timeoutTicks = 1_600)
    public static void everyMachineStopsAtTheWorldsEdge(GameTestHelper helper) {
        List<AtWork> rigs = new ArrayList<>();
        List<AreaMachineBlockEntity> powered = new ArrayList<>();
        for (String mode : List.of("break", "swap", "place")) {
            BlockPos at = new BlockPos(2 + 4 * rigs.size(), 3, 11);
            BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, at, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
            if (mode.equals("place")) {
                WorldMachineRigs.setMode(shifter, mode);
            } else {
                shifter.applyLearned(List.of("mode=" + mode, "kind=minecraft:stone", "kind=minecraft:bricks"));
            }
            shifter.setArea(new WorkArea(1, 1, 3, 0, 2, 0));
            BlockState there = (mode.equals("place") ? Blocks.AIR : Blocks.STONE).defaultBlockState();
            if (!mode.equals("break")) {
                EnergyBalanceTests.fill(shifter.inputHandler(), Items.BRICKS);
            }
            rigs.add(both(helper, "a Block Shifter that is to " + mode, at.above(2).north(), there));
            powered.add(shifter);
        }
        BlockPos field = new BlockPos(14, 3, 11);
        helper.setBlock(field.below().north(), Blocks.FARMLAND);
        helper.setBlock(field.below().south(), Blocks.FARMLAND);
        rigs.add(both(helper, "a Harvester", field.north(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE)));
        powered.add(WorldMachineRigs.stand(helper, field, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class));
        BlockPos pools = new BlockPos(18, 3, 11);
        WorldMachineRigs.pool(helper, pools, List.of(pools.north()), Blocks.LAVA);
        WorldMachineRigs.pool(helper, pools, List.of(pools.south()), Blocks.LAVA);
        rigs.add(new AtWork("a Pump", pools.north(), Blocks.LAVA.defaultBlockState()));
        PumpBlockEntity pump = WorldMachineRigs.stand(helper, pools, ModBlocks.PUMP.get(), PumpBlockEntity.class);
        WorldMachineRigs.setMode(pump, "drain");
        powered.add(pump);
        powered.subList(3, 5).forEach(machine -> machine.setArea(new WorkArea(1, 1, 3, 0, 0, 0)));
        BlockPos lamps = new BlockPos(22, 3, 11);
        rigs.add(both(helper, "a Photovore", lamps.north(), Blocks.GLOWSTONE.defaultBlockState()));
        helper.setBlock(lamps, ModBlocks.PHOTOVORE.get());
        List<Block> without = ModBlocks.BLOCKS.getEntries().stream().<Block>map(entry -> entry.get())
                .filter(block -> block instanceof AreaMachineBlock area && area.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof SearchingMachineBlockEntity
                        && powered.stream().noneMatch(machine -> machine.getBlockState().is(block))).toList();
        helper.assertTrue(without.isEmpty(), "the rig: machines that work the world and are not tried here, " + without);

        WorldBorder border = helper.getLevel().getWorldBorder();
        ended = new double[]{border.getCenterX(), border.getCenterZ(), border.getSize()};
        BlockPos last = helper.absolutePos(new BlockPos(12, 3, 11));
        border.setCenter(last.getX(), last.getZ() + 1 - HALF);
        border.setSize(2 * HALF);
        for (AtWork rig : rigs) {
            helper.assertTrue(border.isWithinBounds(helper.absolutePos(rig.near())) && !border.isWithinBounds(helper.absolutePos(rig.past())),
                    "the rig: the world ends between the two of " + rig.name());
        }
        helper.onEachTick(() -> powered.forEach(WorldMachineRigs::power));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    List<String> idle = rigs.stream().filter(rig -> helper.getBlockState(rig.near()).equals(rig.untouched())).map(AtWork::name).toList();
                    helper.assertTrue(idle.isEmpty(), "the rig: these do nothing up to the edge, " + idle);
                })
                .thenExecuteAfter(ONE_MORE, () -> {
                    List<String> over = rigs.stream().filter(rig -> !helper.getBlockState(rig.past()).equals(rig.untouched())).map(AtWork::name).toList();
                    helper.assertTrue(over.isEmpty(), "these worked past the edge of the world: " + over);
                })
                .thenSucceed();
    }

    /** However the test over it ended, the world is as wide again as it was. */
    @AfterBatch(batch = MACHINES)
    public static void theWorldIsWideAgain(ServerLevel level) {
        if (ended != null) {
            level.getWorldBorder().setCenter(ended[0], ended[1]);
            level.getWorldBorder().setSize(ended[2]);
            ended = null;
        }
    }

    private static AtWork both(GameTestHelper helper, String name, BlockPos near, BlockState block) {
        AtWork rig = new AtWork(name, near, block);
        helper.setBlock(rig.near(), block);
        helper.setBlock(rig.past(), block);
        return rig;
    }

    @GameTest(template = ARENA)
    public static void aWrenchStopsAtTheWorldsEdge(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
        Block machine = ModBlocks.CRYSTAL_CHARGER.get();
        helper.setBlock(NEAR, machine.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(FAR, machine.defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        endingAt(helper, NEAR.south(), Direction.SOUTH, () -> {
            LogicPadTests.rightClick(helper, player, NEAR, false);
            LogicPadTests.rightClick(helper, player, FAR, false);
            helper.assertTrue(helper.getBlockState(NEAR).getValue(MachineBlock.FACING) != Direction.NORTH, "the rig: the near machine is turned");
            helper.assertValueEqual(helper.getBlockState(FAR).getValue(MachineBlock.FACING), Direction.NORTH, "the front of a machine past the edge, after a click of the Wrench");
            LogicPadTests.rightClick(helper, player, NEAR, true);
            LogicPadTests.rightClick(helper, player, FAR, true);
            helper.assertBlockPresent(Blocks.AIR, NEAR);
            helper.assertTrue(helper.getBlockState(FAR).is(machine), "a machine past the edge is taken down with the Wrench");
        });
        helper.succeed();
    }

    /** What every machine and tool of ours asks before it breaks a block for somebody. */
    @GameTest(template = ARENA)
    public static void aBreakIsRefusedPastTheWorldsEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(NEAR, Blocks.STONE);
        helper.setBlock(FAR, Blocks.STONE);
        endingAt(helper, NEAR.south(), Direction.SOUTH, () -> {
            helper.assertValueEqual(AsPlayer.breaking(level, player, helper.absolutePos(NEAR), helper.getBlockState(NEAR)), AsPlayer.Break.MINE, "the rig: the near block's break");
            helper.assertValueEqual(AsPlayer.breaking(level, player, helper.absolutePos(FAR), helper.getBlockState(FAR)), AsPlayer.Break.REFUSED, "a break past the edge");
        });
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aHatchIsSwappedInOnlyUpToTheWorldsEdge(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Block casing = ModBlocks.EXTREME_TEMPERATURE_CASING.get();
        Block hatch = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get();
        helper.setBlock(NEAR, casing);
        helper.setBlock(FAR, casing);
        // The game asks before it hands a click on, and this one is not asked: a hatch would be set on top.
        helper.setBlock(FAR.above(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(hatch, 4));
        endingAt(helper, NEAR.south(), Direction.SOUTH, () -> {
            LogicPadTests.rightClick(helper, player, NEAR, true);
            LogicPadTests.rightClick(helper, player, FAR, true);
        });
        helper.assertBlockPresent(hatch, NEAR);
        helper.assertTrue(helper.getBlockState(FAR).is(casing), "a casing past the edge is swapped for a hatch");
        helper.assertValueEqual(player.getInventory().countItem(hatch.asItem()), 3, "hatches left after one swap");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aConfigCardSetsPadsUpToTheWorldsEdge(GameTestHelper helper) {
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.barrel(helper, LogicPadTests.NEAR);
        BlockPos last = LogicPadTests.SOURCE_PAD;
        BlockPos past = LogicPadTests.NEAR_PAD;
        LogicPadTests.items(helper, last).setKeep(PadAction.IN, 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        LogicPadTests.rightClick(helper, player, last, true);
        LogicPadTests.items(helper, last).setKeep(PadAction.IN, 0);
        endingAt(helper, last, Direction.EAST, () -> {
            ConfigCardItem.applyPad(player, helper.absolutePos(last), Direction.NORTH, true);
            helper.assertValueEqual(LogicPadTests.items(helper, last).keep(PadAction.IN), 5, "the rig: Keep of the near pad");
            helper.assertValueEqual(LogicPadTests.items(helper, past).keep(PadAction.IN), 0, "Keep of a pad past the edge, beside the one the card was used on");
            ConfigCardItem.applyPad(player, helper.absolutePos(past), Direction.NORTH, false);
            helper.assertValueEqual(LogicPadTests.items(helper, past).keep(PadAction.IN), 0, "Keep of a pad past the edge the card was used on");
        });
        ConfigCardItem.applyPad(player, helper.absolutePos(past), Direction.NORTH, false);
        helper.assertValueEqual(LogicPadTests.items(helper, past).keep(PadAction.IN), 5, "Keep of the same pad with the world wide again");
        helper.succeed();
    }

    /** Three columns of the wall, and the third is past the edge. */
    @GameTest(template = ARENA)
    public static void aDrillStopsAtTheWorldsEdge(GameTestHelper helper) {
        ServerPlayer player = GearTests.atTheWall(helper, GearTests.drill(TuningDrillItem.Mode.FACE, GearRigs.full(GearRigs.NICKEL)));
        BlockPos wall = GearTests.WALL;
        endingAt(helper, wall, Direction.EAST, () -> GearRigs.breakBlock(helper, player, wall));
        helper.assertValueEqual(GearTests.gone(helper, wall.offset(-1, -1, 0), wall.offset(0, 1, 0)), 6, "the rig: blocks gone up to the edge");
        helper.assertValueEqual(GearTests.gone(helper, wall.offset(1, -1, 0), wall.offset(1, 1, 0)), 0, "blocks a drill took past the edge");
        GearRigs.sweep(helper);
        helper.succeed();
    }

    /** A branch and half of the crown hang over the edge. */
    @GameTest(template = ARENA)
    public static void aTreeFallsUpToTheWorldsEdge(GameTestHelper helper) {
        BlockPos foot = new BlockPos(4, 2, 4);
        GearTests.tree(helper, foot);
        BlockPos branch = foot.above(3).east();
        helper.setBlock(branch, Blocks.OAK_LOG);
        BlockPos leaf = foot.above(2).east();
        ServerPlayer player = GearTests.holding(helper, GearRigs.fitted(ModItems.ARC_CUTTER.toStack(), GearRigs.full(GearRigs.LITHIUM)));
        GearRigs.stand(helper, player, new Vec3(4.5, 2, 6.5), foot);
        endingAt(helper, foot, Direction.EAST, () -> GearTests.cut(helper, player, foot));
        helper.assertValueEqual(GearTests.gone(helper, foot, foot.above(3)), 4, "the rig: logs gone up to the edge");
        helper.assertTrue(helper.getBlockState(foot.above(2).west()).isAir(), "the rig: the leaves on the near side go");
        helper.assertTrue(helper.getBlockState(branch).is(Blocks.OAK_LOG), "a log past the edge falls with its tree");
        helper.assertTrue(helper.getBlockState(leaf).is(Blocks.OAK_LEAVES), "leaves past the edge go with their tree");
        GearRigs.sweep(helper);
        helper.succeed();
    }

    /** The furnace's third column would stand past the edge: it is told as in the way, and the other two are laid. */
    @GameTest(template = AnnihilationFurnaceTests.ARENA)
    public static void aBuildLaysNothingPastTheWorldsEdge(GameTestHelper helper) {
        BlockPos corner = AnnihilationFurnaceTests.CORNER;
        BlockPos controller = MultiblockRigs.controllerPos(corner, AnnihilationFurnaceTests.WIDTH);
        BlockPos top = corner.offset(AnnihilationFurnaceTests.WIDTH - 1, AnnihilationFurnaceTests.HEIGHT - 1, AnnihilationFurnaceTests.DEPTH - 1);
        AnnihilationFurnaceTests.clearBox(helper);
        BlockPos.betweenClosed(corner, corner.offset(2, 0, 2)).forEach(pos -> helper.setBlock(pos.immutable(), Blocks.AIR));
        helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
        player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
        AnnihilationFurnaceBlockEntity machine = AnnihilationFurnaceTests.furnace(helper, controller);
        endingAt(helper, new BlockPos(top.getX() - 1, corner.getY(), corner.getZ()), Direction.EAST, () -> {
            machine.startBuild(player);
            helper.assertTrue(machine.isBuilding(), "the rig: the build starts");
            for (int tick = 0; tick < 20 && machine.isBuilding(); tick++) {
                machine.serverTick(helper.getLevel(), machine.getBlockPos(), machine.getBlockState());
            }
        });
        helper.assertTrue(!machine.isBuilding(), "the rig: the build has ended");
        int near = 0;
        int past = 0;
        for (BlockPos pos : BlockPos.betweenClosed(corner, top)) {
            if (helper.getBlockState(pos).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get())) {
                if (pos.getX() == top.getX()) {
                    past++;
                } else {
                    near++;
                }
            }
        }
        helper.assertValueEqual(past, 0, "casings a build laid past the edge");
        helper.assertValueEqual(near, 57 - AnnihilationFurnaceTests.HEIGHT * AnnihilationFurnaceTests.DEPTH, "the rig: casings laid up to the edge");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), 64 - near, "casings still carried");
        helper.succeed();
    }
}
