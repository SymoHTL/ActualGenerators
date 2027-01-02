package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.item.ThermalProbeItem;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Geothermal Fissure Tap, the plate it stands on, and the heat pockets it draws on.
 *
 * <p>What matters: nothing happens without the plate and the cap; a formed tap makes its rating
 * only where there is heat under it and only near the world floor; the pocket goes down by what
 * the tap took; Thermal Brine comes up with it into a fluid output hatch's tank, from
 * where a bucket on the hatch or on its window takes it; a bigger plate is a bigger bore; and
 * the probe says what is under a chunk before anything is built.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GeothermalTapTests {
    private static final String ARENA = "arena";
    /** The plate's near corner; the arena's floor is y=1 and the plate replaces it. */
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);

    /**
     * The rating of a 5x5 and of a 7x7 plate at full depth at the config defaults: 67,500 FE/t
     * of a 15x15 times (plates / 225) squared.
     */
    private static final int RATED_5X5 = 833;
    private static final int RATED_7X7 = 3_201;
    /** The plain fluid hatch's tank. */
    private static final int HATCH_TANK = 8_000;
    private static final long CAPACITY_PER_PLATE = 40_000L;
    private static final long POCKET = 50_000_000L;

    private GeothermalTapTests() {
    }

    @GameTest(template = ARENA)
    public static void theRatingFallsOffWithHeightAboveTheWorldFloor(GameTestHelper helper) {
        int floor = -64;
        helper.assertValueEqual(GeothermalTapBlockEntity.depthFactor(floor, floor), 1.0, "on the floor: full");
        helper.assertValueEqual(GeothermalTapBlockEntity.depthFactor(floor + 8, floor), 1.0, "eight up: still full");
        helper.assertValueEqual(GeothermalTapBlockEntity.depthFactor(floor + 28, floor), 0.5, "halfway to the reach: half");
        helper.assertValueEqual(GeothermalTapBlockEntity.depthFactor(floor + 48, floor), 0.0, "at the reach: nothing");
        helper.assertValueEqual(GeothermalTapBlockEntity.depthFactor(64, floor), 0.0, "and nothing at sea level");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aPocketIsDrawnDownAndRegrowsAtATrickle(GameTestHelper helper) {
        // Far from every test structure, so no tap shares it; set outright, so the seed's roll does not matter.
        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        ChunkPos chunk = new ChunkPos(100_000, 100_000);
        long now = level.getGameTime();
        pockets.set(chunk, 1_000, 1_000_000, now);
        helper.assertValueEqual(pockets.draw(level, chunk, 700, now), 700L, "a draw takes what it asked for");
        helper.assertValueEqual(pockets.draw(level, chunk, 700, now), 300L, "and then what is left");
        long regen = ServerConfig.valueOr(ServerConfig.GEOTHERMAL_POCKET_REGEN, 50);
        helper.assertValueEqual(pockets.remaining(level, chunk, now + 100), Math.min(1_000_000L, 100 * regen),
                "a hundred ticks later it has grown back the trickle");
        helper.assertValueEqual(pockets.capacity(level, chunk), 1_000_000L, "the capacity is what it was rolled at");

        ChunkPos barren = new ChunkPos(100_001, 100_000);
        pockets.set(barren, 0, 0, now);
        helper.assertValueEqual(pockets.draw(level, barren, 700, now), 0L, "a chunk with no pocket gives nothing");
        helper.assertValueEqual(pockets.remaining(level, barren, now + 10_000), 0L, "and never grows one");
        helper.succeed();
    }

    /** A pocket that lay full for a day has not grown meanwhile: what is taken out of it first comes back at the trickle as well. */
    @GameTest(template = ARENA)
    public static void aFullPocketSavesUpNoRegrowth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        ChunkPos chunk = new ChunkPos(100_020, 100_000);
        long now = level.getGameTime();
        pockets.set(chunk, 1_000_000, 1_000_000, now - 24_000);
        helper.assertValueEqual(pockets.draw(level, chunk, 900_000, now), 900_000L, "a draw takes what it asked for");
        helper.assertValueEqual(pockets.remaining(level, chunk, now + 1), 100_000L + ServerConfig.valueOr(ServerConfig.GEOTHERMAL_POCKET_REGEN, 50),
                "FE in a pocket that lay full for a day, a tick after nine tenths were taken");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theProbeReadsTheChunkBeforeAnythingIsBuilt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        long now = level.getGameTime();
        ChunkPos hot = new ChunkPos(100_002, 100_000);
        ChunkPos barren = new ChunkPos(100_003, 100_000);
        pockets.set(hot, 30_000_000L, 40_000_000L, now);
        pockets.set(barren, 0, 0, now);

        Component reading = ThermalProbeItem.reading(level, hot);
        helper.assertTrue(reading.getString().contains("30.0M") && reading.getString().contains("40.0M")
                        && reading.getString().contains("75"),
                "the probe says what is down there and how full it is, but said: " + reading.getString());
        pockets.set(hot, 820_400L, 999_900L, now);
        String small = ThermalProbeItem.reading(level, hot).getString();
        helper.assertTrue(small.contains("820k") && small.contains("1,000k"), "a small pocket is told in thousands, but the probe said: " + small);
        helper.assertTrue(ThermalProbeItem.reading(level, barren).getString().contains("No heat pocket"),
                "and that there is nothing under a barren chunk");

        // The gesture: a use in the air is what a player does with it, and it must count as one.
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack probe = ModItems.THERMAL_PROBE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, probe);
        helper.assertTrue(player.gameMode.useItem(player, level, probe, InteractionHand.MAIN_HAND).consumesAction(),
                "using the probe is a use");
        helper.assertTrue(player.getMainHandItem().is(ModItems.THERMAL_PROBE.get()), "and it is not used up");
        helper.assertTrue(LogicPadTests.heard(player).contains("item.actualgenerators.thermal_probe.ores"),
                "it says which ores lie there, but said: " + LogicPadTests.heard(player));
        // The End has no ores for a rig, and a probe that says nothing about them says nothing at all.
        ServerPlayer inTheEnd = LogicPadTests.testPlayer(helper);
        inTheEnd.setItemInHand(InteractionHand.MAIN_HAND, probe);
        inTheEnd.gameMode.useItem(inTheEnd, level.getServer().getLevel(Level.END), probe, InteractionHand.MAIN_HAND);
        helper.assertTrue(LogicPadTests.heard(inTheEnd).contains("item.actualgenerators.thermal_probe.no_ores"),
                "it says that there are none in the End, but said: " + LogicPadTests.heard(inTheEnd));
        helper.succeed();
    }

    /**
     * A plate widened by hand round a tap that stands: the tap goes on as it is while the new
     * rows are half laid, and is the wider one on the block that finishes them. It noticed
     * neither: a formed controller looked again only for a block inside its own box, so a plate
     * widened by hand or by Resize stayed the old size until its chunk was loaded again, and a
     * half-laid row then put it out. Found on 2026-12-22 by {@code
     * MultiblockPlanTests.theShoppingListIsWhatBuildTakes}.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aStandingTapGrowsWithAPlateWidenedByHand(GameTestHelper helper) {
        BlockPos corner = CORNER.offset(1, 0, 0);
        BlockPos tap = MultiblockRigs.tapPos(corner, 5, 5);
        var sequence = helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildTap(helper, corner, 5, 5, pos -> true))
                .thenExecuteAfter(5, () -> helper.assertValueEqual(tap(helper, tap).plates(), 25, "plates of the tap as built"));
        for (int laid = 1; laid <= 10; laid++) {
            int count = laid;
            sequence.thenExecute(() -> helper.setBlock(corner.offset(count <= 5 ? -1 : 5, 0, (count - 1) % 5), ModBlocks.GEOTHERMAL_CASING.get()))
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(tap(helper, tap).isFormed(), "it stands with " + count + " of the ten new plates laid");
                        helper.assertValueEqual(tap(helper, tap).plates(), count < 10 ? 25 : 35, "its plates with " + count + " of the ten new ones laid");
                    });
        }
        sequence.thenExecute(() -> helper.setBlock(corner.offset(-1, 0, 0), Blocks.AIR))
                .thenExecuteAfter(2, () -> helper.assertFalse(tap(helper, tap).isFormed(), "and a plate broken out of the wider one puts it out"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nothingFormsWithoutThePlateTheCapOrTheCapCentredOnIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        ChunkPos chunk = new ChunkPos(helper.absolutePos(tap));
        BlockPos plateCorner = CORNER;
        BlockPos capCorner = MultiblockRigs.capCentre(CORNER, 5, 5).offset(1, 0, 1);

        helper.startSequence()
                .thenExecute(() -> {
                    HeatPockets.get(level).set(chunk, POCKET, POCKET, level.getGameTime());
                    // The tap alone, on nothing.
                    helper.setBlock(tap, ModBlocks.GEOTHERMAL_TAP.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertFalse(entity.isFormed(), "a tap on nothing is not formed");
                    helper.assertValueEqual(entity.ratedEnergyPerTick(), 0, "and rates nothing");
                    // The plate with a corner missing, and the cap.
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(plateCorner));
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(tap(helper, tap).isFormed(), "a plate with a block missing is no plate");
                    helper.setBlock(plateCorner, ModBlocks.GEOTHERMAL_CASING.get());
                    helper.setBlock(capCorner, Blocks.AIR);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(tap(helper, tap).isFormed(), "a cap with a block missing is no cap");
                    helper.setBlock(capCorner, ModBlocks.MACHINE_CASING.get());
                    // One more row of plate on the east side only: the cap is no longer centred.
                    for (int z = 0; z < 5; z++) {
                        helper.setBlock(CORNER.offset(5, 0, z), ModBlocks.GEOTHERMAL_CASING.get());
                    }
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(tap(helper, tap).isFormed(), "a plate the cap is not centred on is no plate");
                    for (int z = 0; z < 5; z++) {
                        helper.setBlock(CORNER.offset(5, 0, z), Blocks.AIR);
                    }
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "plate, cap and tap: formed");
                    helper.assertValueEqual(entity.plates(), 25, "twenty-five plates");
                    MachineFrameworkTests.assertWindowFits(helper, tap, "geothermal_tap formed");
                    helper.assertBlockProperty(CORNER, MultiblockCasingBlock.FORMED, formed -> formed, "the plate wears the formed look");
                    helper.assertBlockProperty(capCorner, MultiblockCasingBlock.FORMED, formed -> formed, "and so does the cap");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aFormedTapDrawsOnItsChunksPocketAndBringsUpBrine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(tap));
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long perMillibucket = ServerConfig.valueOr(ServerConfig.GEOTHERMAL_FE_PER_BRINE_MB, 100_000);
        long[] storedAtStart = new long[1];

        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "a 5x5 plate under the cap is a tap");
                    // Every pocket the plate lies over, so the seed's roll for a neighbouring chunk plays no part.
                    helper.assertTrue(entity.tappedChunks().contains(chunk), "the tap's own chunk is under the plate");
                    for (ChunkPos under : entity.tappedChunks()) {
                        HeatPockets.get(level).set(under, POCKET, POCKET, level.getGameTime());
                    }
                    // The fee one FE short of a millibucket, the way a saved tap comes back: the next FE pays out.
                    HolderLookup.Provider registries = level.registryAccess();
                    CompoundTag saved = entity.saveWithoutMetadata(registries);
                    saved.putLong("Fee", perMillibucket - 1);
                    entity.loadWithComponents(saved, registries);
                    storedAtStart[0] = entity.energyStorage().stored();
                })
                .thenExecuteAfter(100, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    // The gametest world is flat and its structures stand a few blocks over the floor: full depth.
                    helper.assertValueEqual(entity.ratedEnergyPerTick(), RATED_5X5, "twenty-five plates at full depth");
                    long stored = entity.energyStorage().stored();
                    long made = stored - storedAtStart[0];
                    helper.assertTrue(made > 0, "a hundred ticks over a pocket made something");
                    long remaining = HeatPockets.get(level).remaining(level, chunk, level.getGameTime());
                    helper.assertTrue(remaining < POCKET, "and the pocket is down by it");
                    // Not "down by no more than was made": a neighbouring test's tap can stand over the
                    // same chunk and draw on the same pocket. aTapDrawsNoMoreThanItsBufferHasRoomFor
                    // checks that on a chunk no rig reaches.

                    HatchBlockEntity outlet = hatch(helper, hatch);
                    int had = outlet.tank().getFluidAmount();
                    helper.assertTrue(outlet.tank().getFluid().getFluid() == ModFluids.THERMAL_BRINE.source().get(),
                            "brine came, into the output hatch, not " + outlet.tank().getFluid().getFluid());
                    // A 5x5 is a ninth of the 15x15 that makes a millibucket for so many FE, so its FE count for nine.
                    helper.assertValueEqual((long) had, (perMillibucket - 1 + made * 9) / perMillibucket,
                            "a millibucket for every " + perMillibucket / 9 + " FE made, the fee carried over");
                    helper.assertTrue(had >= 1, "at least the one the fee was short of");
                    helper.assertValueEqual(outlet.tank().getCapacity(), HATCH_TANK, "a plain hatch's tank is the plain size");
                    helper.assertValueEqual(entity.outputTanks().getTankCapacity(0), HATCH_TANK, "which is what the tap has to put brine in");
                    helper.assertValueEqual(entity.energyStorage().capacity(), CAPACITY_PER_PLATE * 25, "twenty-five plates: twenty-five plates' buffer");

                    helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(tap), Direction.NORTH) == null,
                            "the controller's own faces move nothing");
                    IFluidHandler door = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(hatch), Direction.EAST);
                    helper.assertTrue(door != null, "the fluid hatch is the door");
                    helper.assertValueEqual(door.getTankCapacity(0), HATCH_TANK, "and shows its own tank");
                    helper.assertValueEqual(door.fill(new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 1_000), IFluidHandler.FluidAction.EXECUTE),
                            0, "but nothing goes in through an output hatch's face");
                    FluidStack drained = door.drain(new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 1), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertValueEqual(drained.getAmount(), 1, "and the brine comes out");
                    helper.assertValueEqual(outlet.tank().getFluidAmount(), had - 1, "out of the hatch's tank");

                    // An empty bucket that finds less than a bucket's worth falls through to the window.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    LogicPadTests.rightClick(helper, player, tap, false);
                    helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket stays empty");
                    helper.assertTrue(player.containerMenu instanceof GeothermalTapMenu,
                            "and the click opened the tap's window, but " + player.containerMenu.getClass().getSimpleName());
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBiggerPlateIsABiggerBore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int size = 7;
        int plates = 49;
        BlockPos tap = MultiblockRigs.tapPos(CORNER, size, size);
        ChunkPos chunk = new ChunkPos(helper.absolutePos(tap));

        helper.startSequence()
                .thenExecute(() -> {
                    HeatPockets.get(level).set(chunk, POCKET, POCKET, level.getGameTime());
                    MultiblockRigs.buildTap(helper, CORNER, size, size, pos -> true);
                })
                .thenExecuteAfter(40, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "a 7x7 plate stands");
                    helper.assertValueEqual(entity.plates(), plates, "forty-nine plates");
                    helper.assertValueEqual(entity.structure().describe(), "7×2×7", "two high: the plate and the cap");
                    helper.assertValueEqual(entity.ratedEnergyPerTick(), RATED_7X7,
                            "and the rating grows with the square of the plate, not with the plate");
                    helper.assertValueEqual(entity.energyStorage().capacity(), CAPACITY_PER_PLATE * plates, "and the buffer grows with the plate");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aBucketOnTheHatchesWindowTankOrOnTheHatchTakesBrine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(tap));
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    HeatPockets.get(level).set(chunk, POCKET, POCKET, level.getGameTime());
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(20, () -> {
                    // Two and a half buckets in the hatch, as if the tap had run for an hour.
                    helper.assertTrue(tap(helper, tap).isFormed(), "the tap stands");
                    HatchBlockEntity outlet = hatch(helper, hatch);
                    outlet.tank().fill(new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 2_500), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertValueEqual(outlet.tank().getFluidAmount(), 2_500, "the hatch holds what it was given");
                })
                .thenExecuteAfter(5, () -> {
                    HatchBlockEntity outlet = hatch(helper, hatch);
                    int had = outlet.tank().getFluidAmount();
                    helper.assertTrue(had >= 2_000, "still at least two buckets in the hatch, got " + had);

                    // The hatch's window: a bucket on the cursor, clicked on the tank.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, hatch, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu, "an empty hand opens the hatch's window");
                    HatchMenu menu = (HatchMenu) player.containerMenu;
                    helper.assertTrue(menu.hasTank(), "with the tank in it");
                    menu.setCarried(new ItemStack(Items.BUCKET));
                    helper.assertTrue(menu.clickMenuButton(player, MachineMenu.BUTTON_TANK), "the tank takes the click");
                    helper.assertTrue(menu.getCarried().is(ModItems.THERMAL_BRINE_BUCKET.get()),
                            "and the cursor holds a brine bucket, not " + menu.getCarried());
                    helper.assertValueEqual(outlet.tank().getFluidAmount(), had - 1_000, "a bucket's worth left the tank");
                    // What the tank neither fills nor takes stays on the cursor as it was.
                    menu.setCarried(new ItemStack(Items.LAVA_BUCKET));
                    menu.clickMenuButton(player, MachineMenu.BUTTON_TANK);
                    helper.assertTrue(menu.getCarried().is(Items.LAVA_BUCKET), "a lava bucket clicked on a tank of brine is left on the cursor as "
                            + menu.getCarried());
                    // The mock player has no connection to hand the cursor back over, so empty it first.
                    menu.setCarried(ItemStack.EMPTY);
                    player.closeContainer();

                    // The block: a bucket on the hatch, before any window.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    LogicPadTests.rightClick(helper, player, hatch, false);
                    helper.assertTrue(player.getMainHandItem().is(ModItems.THERMAL_BRINE_BUCKET.get()),
                            "a bucket on the hatch comes back full, not " + player.getMainHandItem());
                    helper.assertValueEqual(outlet.tank().getFluidAmount(), had - 2_000, "and another bucket's worth is gone");

                    // The controller has no tank: a bucket on it falls through to its window.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    LogicPadTests.rightClick(helper, player, tap, false);
                    helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the controller fills no bucket");
                    helper.assertTrue(player.containerMenu instanceof GeothermalTapMenu, "and opens its window instead");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA)
    public static void aTapDrawsNoMoreThanItsBufferHasRoomFor(GameTestHelper helper) {
        // Far from every test structure, so no tap shares it: a chunk's pocket is one store for every tap over it.
        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        long now = level.getGameTime();
        ChunkPos chunk = new ChunkPos(100_020, 100_000);
        pockets.set(chunk, 1_000_000, 1_000_000, now);
        helper.assertValueEqual(GeothermalTapBlockEntity.drawFor(pockets, level, List.of(chunk), 7_500, 1_000_000, now), 7_500L,
                "with room, a tick draws the rating");
        helper.assertValueEqual(GeothermalTapBlockEntity.drawFor(pockets, level, List.of(chunk), 7_500, 1_000, now), 1_000L,
                "a buffer with room for a thousand draws a thousand");
        helper.assertValueEqual(pockets.remaining(level, chunk, now), 1_000_000L - 7_500 - 1_000,
                "and the pocket is down by what was stored, no more");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aPlateDrinksAnEvenShareFromEveryChunkUnderIt(GameTestHelper helper) {
        helper.assertValueEqual(GeothermalTapBlockEntity.chunksOf(new BlockPos(0, 0, 0), new BlockPos(4, 1, 4)).size(), 1, "inside one chunk");
        helper.assertValueEqual(GeothermalTapBlockEntity.chunksOf(new BlockPos(14, 0, 0), new BlockPos(18, 1, 4)).size(), 2, "across a border");
        helper.assertValueEqual(GeothermalTapBlockEntity.chunksOf(new BlockPos(14, 0, 14), new BlockPos(18, 1, 18)).size(), 4, "over a corner");
        helper.assertValueEqual(GeothermalTapBlockEntity.chunksOf(new BlockPos(-2, 0, -2), new BlockPos(2, 1, 2)).size(), 4, "and over the origin");

        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        long now = level.getGameTime();
        ChunkPos a = new ChunkPos(100_010, 100_000);
        ChunkPos b = new ChunkPos(100_011, 100_000);
        ChunkPos dry = new ChunkPos(100_010, 100_001);
        ChunkPos nearlyDry = new ChunkPos(100_011, 100_001);
        pockets.set(a, 1_000, 1_000, now);
        pockets.set(b, 1_000, 1_000, now);
        pockets.set(dry, 0, 0, now);
        pockets.set(nearlyDry, 10, 1_000, now);
        List<ChunkPos> under = List.of(a, b, dry, nearlyDry);
        helper.assertValueEqual(GeothermalTapBlockEntity.drawShared(pockets, level, under, 400, now), 400L,
                "four hundred wanted, four hundred drawn: the dry chunks cost only their share");
        helper.assertValueEqual(pockets.remaining(level, a, now), 710L, "a hundred as its share and the shortfall of a hundred and ninety");
        helper.assertValueEqual(pockets.remaining(level, b, now), 900L, "a hundred as its share");
        helper.assertValueEqual(pockets.remaining(level, nearlyDry, now), 0L, "the ten it had");
        helper.assertValueEqual(GeothermalTapBlockEntity.drawShared(pockets, level, under, 5_000, now), 1_610L,
                "and when they run dry, what there was");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void thePreviewSizeSticksWithTheController(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> helper.setBlock(tap, ModBlocks.GEOTHERMAL_TAP.get().defaultBlockState()
                        .setValue(MultiblockControllerBlock.FACING, Direction.NORTH)))
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    int widest = entity.maxSize(Extent.WIDTH);
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), 5, "a fresh tap previews the smallest plate");

                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, tap, false);
                    helper.assertTrue(player.containerMenu instanceof GeothermalTapMenu, "an empty hand opens the window");
                    GeothermalTapMenu menu = (GeothermalTapMenu) player.containerMenu;
                    helper.assertTrue(menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(Extent.WIDTH, 2)),
                            "a stepper is a button");
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), 7, "two wider");
                    helper.assertValueEqual(menu.previewSize(Extent.WIDTH), 7, "and the window reads it");
                    menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(Extent.WIDTH, 31));
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), widest, "never past the widest");
                    menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(Extent.DEPTH, -2));
                    helper.assertValueEqual(entity.previewSize(Extent.DEPTH), 5, "never under the smallest");
                    menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(Extent.HEIGHT, 1));
                    helper.assertValueEqual(entity.previewSize(Extent.HEIGHT), 2, "and the tap's height does not move");
                    player.closeContainer();

                    LogicPadTests.rightClick(helper, player, tap, false);
                    GeothermalTapMenu again = (GeothermalTapMenu) player.containerMenu;
                    helper.assertValueEqual(again.previewSize(Extent.WIDTH), widest, "the window reopens on the size it was left at");
                    player.closeContainer();

                    // Through a save.
                    HolderLookup.Provider registries = level.registryAccess();
                    CompoundTag saved = entity.saveWithoutMetadata(registries);
                    entity.setPreviewSize(Extent.WIDTH, 9);
                    entity.loadWithComponents(saved, registries);
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), widest, "the size is saved with the block");

                    // What forms is what the preview shows next; the tap stays, so its block entity does.
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(tap));
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "plate, cap and tap: formed");
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), 5, "what stands is what the preview shows");
                    helper.setBlock(CORNER, Blocks.AIR);
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertFalse(entity.isFormed(), "a plate with a corner gone is no plate");
                    helper.assertValueEqual(entity.previewSize(Extent.WIDTH), 5, "and the steppers still read the plate that stood");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void thePlateWearsACoilRoundItsCentre(GameTestHelper helper) {
        BlockPos centre = CORNER.offset(2, 0, 2);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> true))
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(tap(helper, MultiblockRigs.tapPos(CORNER, 5, 5)).isFormed(), "the tap formed");
                    helper.assertValueEqual(helper.getBlockState(centre).getValue(CoilPiece.COIL), CoilPiece.PLAIN, "the middle is plain plate");
                    helper.assertValueEqual(helper.getBlockState(centre.offset(2, 0, 2)).getValue(CoilPiece.COIL), CoilPiece.CORNER_SE,
                            "the outer ring wears fins: south-east of the centre, the south-east corner");
                    helper.assertValueEqual(helper.getBlockState(centre.offset(-1, 0, -1)).getValue(CoilPiece.COIL), CoilPiece.PLAIN,
                            "the ring inside it is plain");
                    helper.assertValueEqual(helper.getBlockState(centre.offset(2, 0, 0)).getValue(CoilPiece.COIL), CoilPiece.RING_Z,
                            "the east edge's fins run north-south");
                    helper.assertValueEqual(helper.getBlockState(centre.offset(1, 0, -2)).getValue(CoilPiece.COIL), CoilPiece.RING_X,
                            "the north edge's run east-west");
                    helper.assertValueEqual(CoilPiece.at(0, -3, 3, 3), CoilPiece.RING_X, "a seven-wide plate: fins on the outside");
                    helper.assertValueEqual(CoilPiece.at(0, -2, 3, 3), CoilPiece.PLAIN, "plain one in");
                    helper.assertValueEqual(CoilPiece.at(-1, -1, 3, 3), CoilPiece.CORNER_NW, "fins again round the centre");
                    helper.assertTrue(helper.getBlockState(centre.offset(2, 0, 2)).getValue(MultiblockCasingBlock.FORMED), "and it is formed");
                    helper.setBlock(centre.offset(2, 0, 2), Blocks.AIR);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(!tap(helper, MultiblockRigs.tapPos(CORNER, 5, 5)).isFormed(), "a corner gone, the tap is not formed");
                    helper.assertValueEqual(helper.getBlockState(centre).getValue(CoilPiece.COIL), CoilPiece.NONE, "and the coil is gone with it");
                })
                .thenSucceed();
    }

    /** Ticks a plate is watched: some seven thousand FE of a 5x5, whose FE are whole. */
    private static final int WATCHED = 20;
    /** What the plates are of that are walked: every square one, and one that is not. */
    private static final List<int[]> PLATES = List.of(new int[] {5, 5}, new int[] {7, 7}, new int[] {9, 9}, new int[] {11, 11}, new int[] {13, 13},
            new int[] {15, 15}, new int[] {5, 15});

    /**
     * The FE of a plate go by the square of its blocks and the brine by the blocks, so a small tap is no generator to speak of and
     * brings up brine that is of use: 0.675 mB a tick times its blocks / 225, where it was times that squared and a 5x5 took 480,000
     * ticks for one Lithium Carbonate. Every size runs here, warm and at full depth, and the calculator says of it what it does.
     */
    @GameTest(template = ModGameTestStructureProvider.FIELD, timeoutTicks = 600)
    public static void aPlateBringsUpBrineByItsAreaAndEnergyByTheSquareOfIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HolderLookup.Provider registries = level.registryAccess();
        long perMillibucket = GeothermalTapBlockEntity.energyPerBrineMillibucket();
        List<String> wrong = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence();
        for (int[] plate : PLATES) {
            int blocks = plate[0] * plate[1];
            String size = plate[0] + "x" + plate[1];
            BlockPos tap = MultiblockRigs.tapPos(CORNER, plate[0], plate[1]);
            BlockPos hatch = MultiblockRigs.capCentre(CORNER, plate[0], plate[1]).east();
            long[] before = new long[2];
            sequence.thenExecute(() -> {
                        // Before the tap stands: one that finds no heat under it rests, and looks again only after a while.
                        for (ChunkPos under : GeothermalTapBlockEntity.chunksOf(helper.absolutePos(CORNER),
                                helper.absolutePos(CORNER.offset(plate[0] - 1, 0, plate[1] - 1)))) {
                            HeatPockets.get(level).set(under, POCKET, POCKET, level.getGameTime());
                        }
                        MultiblockRigs.buildTap(helper, CORNER, plate[0], plate[1], pos -> !pos.equals(hatch));
                        helper.setBlock(hatch, ModBlocks.FLUID_OUTPUT_HATCH.get());
                    })
                    .thenExecuteAfter(5, () -> {
                        GeothermalTapBlockEntity entity = tap(helper, tap);
                        helper.assertTrue(entity.isFormed(), "the rig: a plate of " + size + " is no tap");
                        // Warm, the way a tap that has run for long comes back.
                        CompoundTag saved = entity.saveWithoutMetadata(registries);
                        saved.putInt("Overclock", 1_000_000);
                        entity.loadWithComponents(saved, registries);
                        before[0] = entity.energyStorage().stored();
                        before[1] = brine(helper, entity, hatch, perMillibucket);
                    })
                    .thenExecuteAfter(WATCHED, () -> {
                        GeothermalTapBlockEntity entity = tap(helper, tap);
                        double made = (entity.energyStorage().stored() - before[0]) / (double) WATCHED;
                        double brine = (brine(helper, entity, hatch, perMillibucket) - before[1]) / (double) perMillibucket / WATCHED;
                        near(wrong, size + " makes", made, 67_500.0 * blocks * blocks / 225 / 225, "FE a tick");
                        near(wrong, size + " brings up", brine, 0.675 * blocks / 225, "mB of brine a tick");
                        MultiblockPlan.Figures plan = MultiblockPlanTests.standing(helper, entity).figures(MultiblockPlan.brine());
                        near(wrong, size + " makes by the calculator", plan.fe(), made, "FE a tick");
                        near(wrong, size + " brings up by the calculator", plan.lot() / (double) plan.ticks(), brine, "mB of brine a tick");
                        // The next plate is laid on a bare floor.
                        BlockPos.betweenClosed(CORNER, CORNER.offset(plate[0], 1, plate[1])).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    });
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), wrong.size() + " figures of a tap are off: " + String.join("; ", wrong)))
                .thenSucceed();
    }

    /** What a tap has brought up, in the FE a millibucket is for: the hatch's tank and the part of the next one. */
    private static long brine(GameTestHelper helper, GeothermalTapBlockEntity tap, BlockPos hatch, long perMillibucket) {
        return hatch(helper, hatch).tank().getFluidAmount() * perMillibucket
                + tap.saveWithoutMetadata(helper.getLevel().registryAccess()).getLong("Fee");
    }

    /** To the thousandth: the FE of a tick are whole. */
    private static void near(List<String> wrong, String what, double is, double wanted, String unit) {
        if (!(Math.abs(is - wanted) <= wanted / 1000)) {
            wrong.add(String.format(Locale.ROOT, "%s %.5f %s, not %.5f", what, is, unit, wanted));
        }
    }

    /**
     * {@code brineAreaPower} bends the brine and nothing else: at 2 a plate brings up a millibucket for the same FE whatever its size,
     * as every tap did before the key was there, at 0 every plate brings up what a 15x15 does, and a 15x15 never notices.
     */
    @GameTest(template = ARENA)
    public static void thePowerOfTheAreaIsTheConfigs(GameTestHelper helper) {
        double was = ServerConfig.GEOTHERMAL_BRINE_AREA_POWER.get();
        long rated = Math.round(GeothermalTapBlockEntity.ratingAtFullDepth(225));
        List<String> wrong = new ArrayList<>();
        try {
            for (double power : new double[] {2, 0, 1, 0.5}) {
                ServerConfig.GEOTHERMAL_BRINE_AREA_POWER.set(power);
                ServerConfig.invalidate();
                for (int side = 5; side <= 15; side += 2) {
                    int blocks = side * side;
                    long made = Math.round(GeothermalTapBlockEntity.ratingAtFullDepth(blocks));
                    near(wrong, side + "x" + side + " at the power " + power + " counts for", GeothermalTapBlockEntity.brineWorth(made, blocks),
                            rated * Math.pow(blocks / 225.0, power), "FE of a 15x15 a tick");
                    if (power == 2 && GeothermalTapBlockEntity.brineWorth(made, blocks) != made) {
                        wrong.add("at the power 2 " + made + " FE of a " + side + "x" + side + " count for "
                                + GeothermalTapBlockEntity.brineWorth(made, blocks));
                    }
                }
            }
        } finally {
            ServerConfig.GEOTHERMAL_BRINE_AREA_POWER.set(was);
            ServerConfig.invalidate();
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " plates are off: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new GameTestAssertException("no hatch at " + pos);
    }

    private static GeothermalTapBlockEntity tap(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof GeothermalTapBlockEntity tap) {
            return tap;
        }
        throw new GameTestAssertException("no geothermal tap at " + pos);
    }
}
