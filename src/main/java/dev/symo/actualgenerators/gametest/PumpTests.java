package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The Pump: which pools it draws from for ever, which it takes away, and whom it asks. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PumpTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos MACHINE = FLOOR.above();
    /** Over a hole in the floor's stead: what it drains is two below it. */
    private static final BlockPos RAISED = MACHINE.above(2);
    /** Three buckets at eighteen ticks each, and the look before them. */
    private static final int THREE = 68;

    private PumpTests() {
    }

    private static PumpBlockEntity pump(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, PumpBlockEntity.class);
    }

    private static PumpBlockEntity stand(GameTestHelper helper, BlockPos at, String mode, WorkArea area) {
        PumpBlockEntity pump = WorldMachineRigs.stand(helper, at, ModBlocks.PUMP.get(), PumpBlockEntity.class);
        WorldMachineRigs.setMode(pump, mode);
        pump.setArea(area);
        return pump;
    }

    /** Three by three on the floor, under a pump two over it. */
    private static List<BlockPos> puddle() {
        List<BlockPos> puddle = new ArrayList<>();
        BlockPos.betweenClosed(MACHINE.offset(-1, 0, -1), MACHINE.offset(1, 0, 1)).forEach(pos -> puddle.add(pos.immutable()));
        return puddle;
    }

    private static void assertHolds(GameTestHelper helper, PumpBlockEntity pump, Fluid fluid, int amount) {
        helper.assertTrue(pump.tank().getFluidAmount() == amount && (amount == 0 || pump.tank().getFluid().is(fluid)),
                "it holds " + pump.tank().getFluid() + ", and should " + amount + " mB of " + fluid.getFluidType());
    }

    // ------------------------------------------------------------------ Pump: the pools that come back

    /** The pump works on an infinite pool of 2x2 and of 3x1 water too. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTwoByTwoOfWaterNeverRunsDry(GameTestHelper helper) {
        endless(helper, List.of(MACHINE.north(), MACHINE.north().east(), MACHINE.north(2), MACHINE.north(2).east()));
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void threeWatersInARowNeverRunDry(GameTestHelper helper) {
        endless(helper, List.of(MACHINE.north().west(), MACHINE.north(), MACHINE.north().east()));
    }

    /** The pool is there for every tick of it: not a block of it so much as flickers. */
    private static void endless(GameTestHelper helper, List<BlockPos> pool) {
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, MACHINE, pool, Blocks.WATER);
                    stand(helper, MACHINE, "pump", WorldMachineRigs.sheet(0));
                })
                .thenExecuteFor(THREE, () -> pool.forEach(pos -> helper.assertTrue(
                        helper.getBlockState(pos).getFluidState().isSource(), "the source at " + pos + " went")))
                .thenExecute(() -> assertHolds(helper, pump(helper, MACHINE), Fluids.WATER, 3_000))
                .thenSucceed();
    }

    /** Two in a row do not come back, and lava does not in any shape: it leaves them and says why. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aPoolThatWouldRunDryIsLeftAlone(GameTestHelper helper) {
        List<BlockPos> two = List.of(MACHINE.north(), MACHINE.north().east());
        List<BlockPos> square = List.of(MACHINE.north(), MACHINE.north().east(), MACHINE.north(2), MACHINE.north(2).east());
        var steps = helper.startSequence();
        for (Block fluid : List.of(Blocks.WATER, Blocks.LAVA)) {
            List<BlockPos> pool = fluid == Blocks.WATER ? two : square;
            steps.thenExecute(() -> {
                WorldMachineRigs.pool(helper, MACHINE, pool, fluid);
                stand(helper, MACHINE, "pump", WorldMachineRigs.sheet(0));
            }).thenIdle(THREE).thenExecute(() -> {
                assertHolds(helper, pump(helper, MACHINE), Fluids.EMPTY, 0);
                WorldMachineRigs.assertHalt(helper, pump(helper, MACHINE), Halt.NOT_ENDLESS, "over a pool of " + pool.size() + " " + fluid);
                pool.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
            });
        }
        steps.thenIdle(10).thenSucceed();
    }

    /**
     * Lava of any amount past the config's is a pool nobody sees the end of: 9,792 sources are
     * not, another layer of them is. The sources go into the chunk's sections as they are, or
     * ten thousand of them would flow, light up and be told of one another.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aPoolOfTenThousandSourcesNeverRunsDry(GameTestHelper helper) {
        BlockPos at = new BlockPos(12, 21, 12);
        helper.startSequence()
                .thenExecute(() -> {
                    lake(helper, 2, 18, Blocks.LAVA.defaultBlockState());
                    stand(helper, at, "pump", new WorkArea(5, 1, 5, 0, -3, 0));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    assertHolds(helper, pump(helper, at), Fluids.EMPTY, 0);
                    WorldMachineRigs.assertHalt(helper, pump(helper, at), Halt.NOT_ENDLESS, "over 9,792 sources");
                    lake(helper, 19, 19, Blocks.LAVA.defaultBlockState());
                    pump(helper, at).setArea(new WorkArea(5, 1, 5, 0, -2, 0));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    int pumped = pump(helper, at).tank().getFluidAmount();
                    lake(helper, 2, 19, Blocks.AIR.defaultBlockState());
                    helper.assertTrue(pumped >= 2_000 && pump(helper, at).tank().getFluid().is(Fluids.LAVA),
                            "over 10,368 sources it pumped " + pumped + " mB");
                })
                .thenSucceed();
    }

    private static void lake(GameTestHelper helper, int from, int to, BlockState block) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, from, 0)), helper.absolutePos(new BlockPos(23, to, 23)))) {
            LevelChunk chunk = level.getChunkAt(pos);
            chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, block, false);
        }
    }

    // ------------------------------------------------------------------ Drain: the pool goes

    /**
     * Every source into the tank, and nothing of the pool runs into its own hole. What ran out of it
     * beforehand, here through a gap in its edge, is left flowing by nobody.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void drainTakesThePoolAway(GameTestHelper helper) {
        BlockPos gap = MACHINE.east(2);
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, puddle(), Blocks.WATER);
                    helper.setBlock(gap, Blocks.AIR);
                    helper.setBlock(gap.east(), Blocks.STONE);
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
                })
                .thenIdle(15)
                .thenExecute(() -> helper.assertTrue(!helper.getBlockState(gap).getFluidState().isEmpty(), "the rig: nothing runs into the gap"))
                .thenIdle(225)
                .thenExecute(() -> {
                    helper.assertTrue(helper.getBlockState(gap).isAir(), "what ran out of the pool is still there: " + helper.getBlockState(gap));
                    puddle().forEach(pos -> helper.assertTrue(helper.getBlockState(pos).isAir(),
                            "in the hole at " + pos + " there is " + helper.getBlockState(pos)));
                    assertHolds(helper, pump(helper, RAISED), Fluids.WATER, 9_000);
                    WorldMachineRigs.assertHalt(helper, pump(helper, RAISED), Halt.NO_SOURCE, "over an empty hole");
                })
                .thenSucceed();
    }

    /** A block out of its slot where each source was, and only as many as there were sources. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void drainFillsTheHoleOutOfItsSlot(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, puddle(), Blocks.LAVA);
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2))
                            .fillHandler().insertItem(0, new ItemStack(Items.BRICKS, 12), false);
                })
                .thenIdle(240)
                .thenExecute(() -> {
                    puddle().forEach(pos -> helper.assertBlockPresent(Blocks.BRICKS, pos));
                    assertHolds(helper, pump(helper, RAISED), Fluids.LAVA, 9_000);
                    helper.assertValueEqual(pump(helper, RAISED).fillHandler().getStackInSlot(0).getCount(), 3, "the bricks it has left");
                })
                .thenSucceed();
    }

    /**
     * Powder snow fills a hole out of its bucket, and the empty bucket is handed on: out of a face that gives items, else into the slot
     * that shows for it. While sixteen lie there the source stays, for the seventeenth would have nowhere to go.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aBucketThatFillsAHoleComesBackEmpty(GameTestHelper helper) {
        BlockPos hole = MACHINE;
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, List.of(hole), Blocks.LAVA);
                    PumpBlockEntity pump = stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
                    EnergyBalanceTests.fill(pump.outputHandler(), Items.BUCKET);
                    helper.assertTrue(pump.fillHandler().insertItem(0, new ItemStack(Items.POWDER_SNOW_BUCKET), false).isEmpty(),
                            "a Powder Snow Bucket does not go in");
                })
                .thenIdle(THREE)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.LAVA, hole);
                    assertHolds(helper, pump(helper, RAISED), Fluids.LAVA, 0);
                    helper.assertTrue(pump(helper, RAISED).fillHandler().getStackInSlot(0).is(Items.POWDER_SNOW_BUCKET), "the full bucket waits");
                    WorldMachineRigs.assertHalt(helper, pump(helper, RAISED), Halt.NO_ROOM, "with no room for the bucket");
                    EnergyBalanceTests.empty(pump(helper, RAISED).outputHandler());
                })
                .thenIdle(THREE)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.POWDER_SNOW, hole);
                    assertHolds(helper, pump(helper, RAISED), Fluids.LAVA, 1_000);
                    helper.assertTrue(pump(helper, RAISED).fillHandler().getStackInSlot(0).isEmpty(), "the full bucket is used up");
                    helper.assertValueEqual(WorldMachineRigs.count(pump(helper, RAISED).outputHandler(), Items.BUCKET), 1, "empty buckets it has");
                    helper.setBlock(RAISED.east(), Blocks.CHEST);
                    pump(helper, RAISED).sideConfig().setAll(TransferKind.ITEM, IoMode.OUTPUT);
                    pump(helper, RAISED).sideConfig().setAuto(TransferKind.ITEM, true, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(WorldMachineRigs.count(pump(helper, RAISED).outputHandler(), Items.BUCKET) == 0,
                        "the bucket stays in the Pump, with a chest at a face that gives items"))
                .thenExecute(() -> helper.assertValueEqual(LogicPadTests.count(helper, RAISED.east(), Items.BUCKET), 1, "empty buckets in the chest"))
                .thenSucceed();
    }

    /** A torch stands in the lowest holes and in none over another hole: there it stays in the slot, where a hand could not set it either. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatCannotStandInAHoleStaysInItsSlot(GameTestHelper helper) {
        BlockPos at = MACHINE.above(4);
        List<BlockPos> lower = puddle().subList(0, 3);
        List<BlockPos> upper = lower.stream().map(BlockPos::above).toList();
        List<BlockPos> both = new ArrayList<>(lower);
        both.addAll(upper);
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, at, both, Blocks.LAVA);
                    stand(helper, at, "drain", new WorkArea(5, 2, 5, 0, -4, 0))
                            .fillHandler().insertItem(0, new ItemStack(Items.TORCH, 12), false);
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    assertHolds(helper, pump(helper, at), Fluids.LAVA, 6_000);
                    upper.forEach(pos -> helper.assertBlockPresent(Blocks.AIR, pos));
                    lower.forEach(pos -> helper.assertBlockPresent(Blocks.TORCH, pos));
                    helper.assertValueEqual(pump(helper, at).fillHandler().getStackInSlot(0).getCount(), 9, "the torches it has left");
                })
                .thenSucceed();
    }

    /**
     * Holes stay open over a torch in the slot: its line says that the torch can not stand there, also when the pool is gone, and
     * says it no longer the moment something else lies in the slot. Bricks stand, and nothing is said.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatCannotStandInAHoleIsSaid(GameTestHelper helper) {
        List<BlockPos> pool = puddle().subList(0, 3);
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, pool, Blocks.LAVA);
                    // Nothing for a torch to stand on.
                    pool.forEach(pos -> helper.setBlock(pos.below(), Blocks.STONE_SLAB));
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2))
                            .fillHandler().insertItem(0, new ItemStack(Items.TORCH, 12), false);
                })
                .thenWaitUntil(() -> WorldMachineRigs.assertHalt(helper, pump(helper, RAISED), Halt.CANNOT_STAND, "over the first hole a torch can not stand in"))
                .thenWaitUntil(() -> assertHolds(helper, pump(helper, RAISED), Fluids.LAVA, 3_000))
                .thenIdle(60)
                .thenExecute(() -> {
                    PumpBlockEntity pump = pump(helper, RAISED);
                    pool.forEach(pos -> helper.assertBlockPresent(Blocks.AIR, pos));
                    WorldMachineRigs.assertHalt(helper, pump, Halt.CANNOT_STAND, "with the pool gone and three holes open");
                    ItemStack torches = pump.fillHandler().extractItem(0, 12, false);
                    WorldMachineRigs.assertHalt(helper, pump, Halt.NO_SOURCE, "with its slot empty");
                    pump.fillHandler().insertItem(0, torches, false);
                    WorldMachineRigs.setMode(pump, "pump");
                    helper.assertTrue(pump.halt() != Halt.CANNOT_STAND, "set to Pump it lays nothing, and says nothing of its slot");
                })
                .thenExecute(() -> {
                    PumpBlockEntity pump = pump(helper, RAISED);
                    WorldMachineRigs.setMode(pump, "drain");
                    pump.fillHandler().extractItem(0, 12, false);
                    pump.fillHandler().insertItem(0, new ItemStack(Items.BRICKS, 12), false);
                    pool.forEach(pos -> helper.setBlock(pos, Blocks.LAVA));
                    pump.tank().drain(3_000, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                })
                .thenExecuteFor(100, () -> helper.assertTrue(pump(helper, RAISED).halt() != Halt.CANNOT_STAND, "bricks stand everywhere, and it says "
                        + "they do not: " + pump(helper, RAISED).fillHandler().getStackInSlot(0) + ", " + pump(helper, RAISED).tank().getFluidAmount()
                        + " mB, " + pool.stream().map(pos -> helper.getBlockState(pos).toString()).toList()))
                .thenExecute(() -> pool.forEach(pos -> helper.assertBlockPresent(Blocks.BRICKS, pos)))
                .thenSucceed();
    }

    /** Whoever stands in the pool does not keep a hole open: the pool shrinks and nothing would come back for it. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aHoleIsFilledWhoeverSwimsInIt(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, List.of(MACHINE), Blocks.WATER);
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2))
                            .fillHandler().insertItem(0, new ItemStack(Items.BRICKS, 12), false);
                    helper.spawnWithNoFreeWill(EntityType.COW, MACHINE);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.BRICKS, MACHINE);
                    assertHolds(helper, pump(helper, RAISED), Fluids.WATER, 1_000);
                    helper.killAllEntities();
                })
                .thenSucceed();
    }

    /**
     * A slab laid into water holds it: the hole is empty before its block goes in, or the bucket would be in the tank and in the
     * slab, and out of the slab in the tank once more. One source alone, for among several the game itself wets the slab again.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSlabInAHoleIsDry(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, RAISED, List.of(MACHINE), Blocks.WATER);
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2))
                            .fillHandler().insertItem(0, new ItemStack(Items.STONE_SLAB, 12), false);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertBlockState(MACHINE, state -> state.is(Blocks.STONE_SLAB) && !state.getValue(BlockStateProperties.WATERLOGGED),
                            () -> "a dry slab, not " + helper.getBlockState(MACHINE));
                    assertHolds(helper, pump(helper, RAISED), Fluids.WATER, 1_000);
                    helper.assertValueEqual(pump(helper, RAISED).fillHandler().getStackInSlot(0).getCount(), 11, "the slabs it has left");
                })
                .thenSucceed();
    }

    /** A door, a bed and a sunflower are two blocks: one hole would take half of one, and its slot takes none. */
    @GameTest(template = ARENA)
    public static void itsSlotTakesNoBlockOfTwoParts(GameTestHelper helper) {
        PumpBlockEntity pump = stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
        for (Item two : List.of(Items.OAK_DOOR, Items.IRON_DOOR, Items.SUNFLOWER, Items.TALL_GRASS, Items.WHITE_BED)) {
            helper.assertFalse(pump.fillHandler().isItemValid(0, new ItemStack(two)), "the Pump's slot takes a " + two);
        }
        for (Item one : List.of(Items.COBBLESTONE, Items.SAND, Items.TORCH, Items.STONE_SLAB, Items.OAK_FENCE)) {
            helper.assertTrue(pump.fillHandler().isItemValid(0, new ItemStack(one)), "the Pump's slot refuses a " + one);
        }
        helper.succeed();
    }

    /** From the top: while there is a source in a layer none goes out of the one below, or the upper would run down. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void drainGoesFromTheTopLayerDown(GameTestHelper helper) {
        BlockPos at = MACHINE.above(4);
        List<BlockPos> lower = puddle().subList(0, 3);
        List<BlockPos> upper = lower.stream().map(BlockPos::above).toList();
        List<BlockPos> both = new ArrayList<>(lower);
        both.addAll(upper);
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, at, both, Blocks.WATER);
                    stand(helper, at, "drain", new WorkArea(5, 2, 5, 0, -4, 0));
                })
                .thenExecuteFor(170, () -> helper.assertTrue(sources(helper, upper) == 0 || sources(helper, lower) == 3,
                        "with " + sources(helper, upper) + " sources above there are " + sources(helper, lower) + " of 3 below"))
                .thenExecute(() -> assertHolds(helper, pump(helper, at), Fluids.WATER, 6_000))
                .thenSucceed();
    }

    private static long sources(GameTestHelper helper, List<BlockPos> of) {
        return of.stream().filter(pos -> helper.getBlockState(pos).getFluidState().isSource()).count();
    }

    /** Water that stands in a block comes out of it, and the block stays. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void drainDriesABlockThatHoldsWater(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(MACHINE, Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
                    stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertBlockState(MACHINE, state -> state.is(Blocks.STONE_SLAB) && !state.getValue(BlockStateProperties.WATERLOGGED),
                            () -> "a dry slab, not " + helper.getBlockState(MACHINE));
                    assertHolds(helper, pump(helper, RAISED), Fluids.WATER, 1_000);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ its tank

    /** A full tank, and one with another fluid in it, stop it before a source is touched; room lets it go on. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void withoutRoomInItsTankTheSourceStays(GameTestHelper helper) {
        var steps = helper.startSequence();
        for (Fluid held : List.of(Fluids.WATER, Fluids.LAVA)) {
            steps.thenExecute(() -> {
                WorldMachineRigs.pool(helper, RAISED, List.of(MACHINE), Blocks.WATER);
                PumpBlockEntity pump = stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
                pump.tank().fill(new FluidStack(held, held == Fluids.WATER ? pump.tank().getCapacity() : 1_000), IFluidHandler.FluidAction.EXECUTE);
            }).thenIdle(50).thenExecute(() -> {
                helper.assertBlockPresent(Blocks.WATER, MACHINE);
                WorldMachineRigs.assertHalt(helper, pump(helper, RAISED), Halt.NO_ROOM, "with " + pump(helper, RAISED).tank().getFluid());
                pump(helper, RAISED).tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            }).thenIdle(50).thenExecute(() -> {
                helper.assertBlockPresent(Blocks.AIR, MACHINE);
                assertHolds(helper, pump(helper, RAISED), Fluids.WATER, 1_000);
            });
        }
        steps.thenSucceed();
    }

    // ------------------------------------------------------------------ whom it asks

    /** Drain asks the claim as its placer, once and not every tick. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void drainTakesNothingItsPlacerMayNotTake(GameTestHelper helper) {
        int[] asked = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = placed(helper, "drain", List.of(MACHINE.north()));
                    over.add(WorldMachineRigs.onBreak(helper, placer, MACHINE.north(), event -> {
                        asked[0]++;
                        event.setCanceled(true);
                    }));
                })
                .thenIdle(THREE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertBlockPresent(Blocks.WATER, MACHINE.north());
                    helper.assertValueEqual(asked[0], 1, "how often the claim was asked");
                    assertHolds(helper, pump(helper, MACHINE), Fluids.EMPTY, 0);
                    WorldMachineRigs.assertHalt(helper, pump(helper, MACHINE), Halt.CLAIMED, "at a source that is claimed");
                })
                .thenSucceed();
    }

    /** Pump changes nothing in the world, so there is nothing to ask. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void pumpAsksNobody(GameTestHelper helper) {
        List<BlockPos> row = List.of(MACHINE.north().west(), MACHINE.north(), MACHINE.north().east());
        int[] asked = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = placed(helper, "pump", row);
                    row.forEach(pos -> over.add(WorldMachineRigs.onBreak(helper, placer, pos, event -> asked[0]++)));
                })
                .thenIdle(THREE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertValueEqual(asked[0], 0, "how often a claim was asked");
                    assertHolds(helper, pump(helper, MACHINE), Fluids.WATER, 3_000);
                })
                .thenSucceed();
    }

    /** A source another mod took while the claim was asked is not in the tank as well. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aSourceSomebodyElseTookMeanwhileIsNotInItsTankToo(GameTestHelper helper) {
        int[] taken = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = placed(helper, "drain", List.of(MACHINE.north()));
                    over.add(WorldMachineRigs.onBreak(helper, placer, MACHINE.north(), event -> {
                        taken[0]++;
                        helper.setBlock(MACHINE.north(), Blocks.AIR);
                    }));
                })
                .thenIdle(THREE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertValueEqual(taken[0], 1, "the rig: how often the source was taken");
                    assertHolds(helper, pump(helper, MACHINE), Fluids.EMPTY, 0);
                })
                .thenSucceed();
    }

    /** Sources that became another fluid while the operation waited for power: a bucket of lava came out for every one of water. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void aSourceThatIsAnotherFluidByNowIsTakenAsWhatItIs(GameTestHelper helper) {
        List<BlockPos> corners = List.of(MACHINE.offset(-1, 0, -1), MACHINE.offset(1, 0, -1), MACHINE.offset(-1, 0, 1), MACHINE.offset(1, 0, 1));
        Map<Fluid, Integer> came = new HashMap<>();
        var steps = helper.startSequence();
        for (Block first : List.of(Blocks.LAVA, Blocks.WATER)) {
            Block then = first == Blocks.LAVA ? Blocks.WATER : Blocks.LAVA;
            steps.thenExecute(() -> {
                came.clear();
                WorldMachineRigs.pool(helper, RAISED, corners, first);
                PumpBlockEntity pump = stand(helper, RAISED, "drain", WorldMachineRigs.sheet(-2));
                pump.upgradeInventory().insertItem(UpgradeType.STACK.ordinal(), new ItemStack(ModItems.STACK_UPGRADE.get(), 64), false);
                pump.energyStorage().setEnergy(0);
            }).thenWaitUntil(() -> helper.assertTrue(pump(helper, RAISED).batch() == corners.size(),
                    "the rig: it is about to take " + pump(helper, RAISED).batch() + " of four sources")
            ).thenExecute(() -> corners.subList(1, corners.size()).forEach(pos -> helper.setBlock(pos, then))
            ).thenExecuteFor(200, () -> {
                PumpBlockEntity pump = pump(helper, RAISED);
                WorldMachineRigs.power(pump);
                FluidStack out = pump.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                came.merge(out.getFluid(), out.getAmount(), Integer::sum);
            }).thenExecute(() -> {
                came.remove(Fluids.EMPTY);
                helper.assertValueEqual(sources(helper, corners), 0L, "sources left of " + first + " and " + then);
                helper.assertValueEqual(came, Map.of(((LiquidBlock) first).fluid, 1_000, ((LiquidBlock) then).fluid, 3_000),
                        "the mB out of one source of " + first + " and three of " + then);
            });
        }
        steps.thenSucceed();
    }

    private static ServerPlayer placed(GameTestHelper helper, String mode, List<BlockPos> pool) {
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "pump-" + mode);
        PumpBlockEntity pump = WorldMachineRigs.placedBy(helper, placer, ModBlocks.PUMP.get(), FLOOR, PumpBlockEntity.class);
        WorldMachineRigs.setMode(pump, mode);
        pump.setArea(WorldMachineRigs.sheet(0));
        WorldMachineRigs.pool(helper, MACHINE, pool, Blocks.WATER);
        return placer;
    }

    // ------------------------------------------------------------------ what changes meanwhile (2026-12-26)

    /** A pool once counted as endless was one for ever, however little of it was left. */
    @GameTest(template = FIELD, timeoutTicks = 1500)
    public static void aPoolThatShrankIsNotEndlessForEver(GameTestHelper helper) {
        BlockPos at = new BlockPos(12, 21, 12);
        int[] pumped = new int[1];
        Runnable emptied = () -> {
            WorldMachineRigs.power(pump(helper, at));
            pumped[0] += pump(helper, at).tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE).getAmount();
        };
        helper.startSequence()
                .thenExecute(() -> {
                    lake(helper, 2, 19, Blocks.LAVA.defaultBlockState());
                    stand(helper, at, "pump", new WorkArea(5, 1, 5, 0, -2, 0));
                })
                .thenExecuteFor(80, emptied)
                .thenExecute(() -> {
                    helper.assertTrue(pumped[0] > 0, "the rig: it pumps out of 10,368 sources");
                    lake(helper, 2, 18, Blocks.AIR.defaultBlockState());
                })
                .thenExecuteFor(1000, emptied)
                .thenExecute(() -> pumped[0] = 0)
                .thenExecuteFor(100, emptied)
                .thenExecute(() -> {
                    Halt halt = pump(helper, at).halt();
                    long sources = pump(helper, at).haltNumber();
                    Component tells = new PumpMenu(0, LogicPadTests.testPlayer(helper).getInventory(), pump(helper, at)).haltHelp(halt);
                    lake(helper, 2, 19, Blocks.AIR.defaultBlockState());
                    helper.assertValueEqual(pumped[0], 0, "the mB it still gets out of a pool of 576 sources");
                    helper.assertValueEqual(halt, Halt.NOT_ENDLESS, "what it says over it");
                    helper.assertValueEqual(sources, 576L, "the sources it says the pool has");
                    helper.assertValueEqual(tells, PumpMenu.poolHelp(ServerConfig.PUMP_ENDLESS_SOURCES.get()), "what its window says to do");
                })
                .thenSucceed();
    }

    /** Its Tier Upgrade is taken out while it pumps, and the batch it has paid for no longer fits its tank: the rest of it waits for room. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBatchThatIsPaidForIsPumpedWhole(GameTestHelper helper) {
        int[] batch = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, MACHINE, List.of(MACHINE.north().west(), MACHINE.north(), MACHINE.north().east()), Blocks.WATER);
                    stand(helper, MACHINE, "pump", WorldMachineRigs.sheet(0)).tierSlot()
                            .setStackInSlot(0, AreaMachineTests.upgradeTo(MachineTier.ULTIMATE));
                })
                .thenWaitUntil(() -> helper.assertTrue(pump(helper, MACHINE).batch() > 1, "the rig: it pumps more than one bucket at once"))
                .thenExecute(() -> {
                    PumpBlockEntity pump = pump(helper, MACHINE);
                    batch[0] = pump.batch();
                    pump.tierSlot().setStackInSlot(0, ItemStack.EMPTY);
                    int room = batch[0] / 2;
                    pump.tank().setFluid(new FluidStack(Fluids.WATER, pump.tank().getCapacity() - room * 1_000));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(pump(helper, MACHINE).tank().room(), 0, "room in its tank"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(pump(helper, MACHINE).batch(), batch[0] - batch[0] / 2, "buckets it has paid for and not pumped yet");
                    WorldMachineRigs.assertHalt(helper, pump(helper, MACHINE), Halt.NO_ROOM, "with a full tank");
                    pump(helper, MACHINE).tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                })
                .thenIdle(3)
                .thenExecute(() -> assertHolds(helper, pump(helper, MACHINE), Fluids.WATER, (batch[0] - batch[0] / 2) * 1_000))
                .thenSucceed();
    }

    /** Its tank was full just as the bucket came up, and with room again it stood still for half a minute. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aPumpWhoseTankWasFilledMeanwhileGoesOnWithRoom(GameTestHelper helper) {
        int half = 8_000;
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, MACHINE, List.of(MACHINE.north().west(), MACHINE.north(), MACHINE.north().east()), Blocks.WATER);
                    stand(helper, MACHINE, "pump", WorldMachineRigs.sheet(0));
                })
                .thenWaitUntil(() -> helper.assertTrue(pump(helper, MACHINE).batch() > 0, "the rig: it pumps"))
                .thenExecute(() -> pump(helper, MACHINE).tank().setFluid(new FluidStack(Fluids.WATER, pump(helper, MACHINE).tank().getCapacity())))
                .thenIdle(50)
                .thenExecute(() -> pump(helper, MACHINE).tank().drain(half, IFluidHandler.FluidAction.EXECUTE))
                .thenIdle(80)
                .thenExecute(() -> {
                    int now = pump(helper, MACHINE).tank().getFluidAmount();
                    helper.assertTrue(now > pump(helper, MACHINE).tank().getCapacity() - half, "with room again it pumped nothing in four seconds");
                })
                .thenSucceed();
    }
}
