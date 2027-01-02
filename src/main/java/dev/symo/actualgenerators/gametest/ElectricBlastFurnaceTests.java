package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

import static dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.interiorAt;
import static dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.side;
import static dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.tall;

/**
 * The Electric Blast Furnace. What
 * matters: every stop stands with its courses in their order and nothing else does; the worst
 * coil is the heat; a recipe hotter than the coils waits and starts once they are swapped; an
 * item costs the same FE on either coil; a lot without power waits and loses nothing, and a
 * controller broken mid-lot gives the charge back, not products nobody paid for; the window's
 * Build lays every course out of the player's inventory and a resize takes down only its own;
 * and it is the one controller that takes the upgrade items, in a row that is only there once it
 * stands.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ElectricBlastFurnaceTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);

    private ElectricBlastFurnaceTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void formsAtEveryStopWithItsCoursesAndTheWorstCoilIsItsHeat(GameTestHelper helper) {
        int copper = ModBlocks.COPPER_HEATING_COIL.get().heat();
        int constantan = ModBlocks.CONSTANTAN_HEATING_COIL.get().heat();
        helper.assertTrue(constantan > copper, "constantan is the hotter coil");
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            int at = stop;
            sequence.thenExecute(() -> {
                        clear(helper);
                        MultiblockRigs.buildElectricFurnace(helper, CORNER, at, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    })
                    .thenExecuteAfter(2, () -> {
                        ElectricBlastFurnaceBlockEntity furnace = furnace(helper, at);
                        helper.assertTrue(furnace.isFormed(), "stop " + at + " stands: casing below and above, "
                                + "brick and coil courses between, brick first");
                        helper.assertValueEqual(furnace.stop(), at, "and reads as that stop");
                        helper.assertValueEqual(furnace.structure().sizeY(), tall(at), "stop " + at + "'s height");
                        helper.assertValueEqual(furnace.heat(), copper, "copper coils are copper's heat");
                        helper.assertValueEqual(furnace.maxBatch(), interiorAt(at), "its interior is its lot");
                        assertEveryPositionTakesItsCourse(helper, furnace, at);
                    });
        }
        // Stop 3 stands. One wrong block in each kind of course, put back after each.
        BlockPos coil = CORNER.offset(0, 2, 3);
        BlockPos brick = CORNER.offset(0, 3, 3);
        BlockPos casing = CORNER.offset(0, tall(MAX_STOP) - 1, 3);
        sequence.thenExecute(() -> helper.setBlock(coil, ModBlocks.REFRACTORY_BRICKS.get()))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, MAX_STOP).isFormed(), "a brick in a coil course is no furnace");
                    helper.setBlock(coil, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, MAX_STOP).isFormed(), "nor is casing in a coil course");
                    helper.setBlock(coil, ModBlocks.COPPER_HEATING_COIL.get());
                    helper.setBlock(brick, ModBlocks.COPPER_HEATING_COIL.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, MAX_STOP).isFormed(), "nor a coil in a brick course");
                    helper.setBlock(brick, ModBlocks.REFRACTORY_BRICKS.get());
                    helper.setBlock(casing, ModBlocks.REFRACTORY_BRICKS.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, MAX_STOP).isFormed(), "nor a brick in the cap");
                    helper.setBlock(casing, ModBlocks.MACHINE_CASING.get());
                    helper.setBlock(coil, ModBlocks.CONSTANTAN_HEATING_COIL.get());
                })
                .thenExecuteAfter(2, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MAX_STOP);
                    helper.assertTrue(furnace.isFormed(), "a coil course takes either grade");
                    helper.assertValueEqual(furnace.heat(), copper, "and one constantan coil among copper is still copper's heat");
                    for (BlockPos pos : coils(MAX_STOP)) {
                        helper.setBlock(pos, ModBlocks.CONSTANTAN_HEATING_COIL.get());
                    }
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(furnace(helper, MAX_STOP).heat(), constantan,
                        "every coil constantan is constantan's heat"))
                .thenSucceed();
    }

    /**
     * Tungsten wants heat 3: on copper it waits, taking nothing and spending nothing, and on
     * constantan it starts. Steel is read on both coils, a lot of one each, from a full buffer to
     * the ingot in the output hatch: the hotter coil is faster and the item costs the same.
     */
    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void aHotterRecipeWaitsForItsCoilAndAnItemCostsTheSameOnEitherCoil(GameTestHelper helper) {
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, MIN_STOP);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, MIN_STOP);
        long[] mark = new long[1];
        long[] spent = new long[2];
        int[] ticks = new int[2];
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertTrue(furnace.isFormed(), "the furnace stands with its hatches in the casing course");
                    fill(furnace);
                    put(helper, inlet, ModOres.WOLFRAMITE.raw().get(), 1);
                    put(helper, inlet, ModItems.COAL_DUST.get(), 1);
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertValueEqual(furnace.lot(), 0, "tungsten wants heat 3 and copper coils give "
                            + furnace.heat() + ": nothing starts");
                    helper.assertValueEqual(furnace.inputItems().count(), 2, "and nothing is taken");
                    helper.assertValueEqual(furnace.energyStorage().stored(), furnace.energyStorage().capacity(),
                            "nor any FE spent");
                    takeAll(helper, inlet);
                    mark[0] = fill(furnace);
                    steelCharge(helper, inlet);
                })
                .thenExecuteAfter(3, () -> ticks[0] = furnace(helper, MIN_STOP).duration())
                .thenWaitUntil(() -> helper.assertTrue(steelIn(helper, outlet) == 1, "the steel arrives"))
                .thenExecute(() -> {
                    spent[0] = mark[0] - furnace(helper, MIN_STOP).energyStorage().stored();
                    takeAll(helper, outlet);
                    for (BlockPos pos : coils(MIN_STOP)) {
                        helper.setBlock(pos, ModBlocks.CONSTANTAN_HEATING_COIL.get());
                    }
                })
                .thenExecuteAfter(2, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertValueEqual(furnace.heat(), ModBlocks.CONSTANTAN_HEATING_COIL.get().heat(),
                            "constantan coils all round");
                    mark[0] = fill(furnace);
                    steelCharge(helper, inlet);
                })
                .thenExecuteAfter(3, () -> ticks[1] = furnace(helper, MIN_STOP).duration())
                .thenWaitUntil(() -> helper.assertTrue(steelIn(helper, outlet) == 1, "the steel arrives"))
                .thenExecute(() -> {
                    spent[1] = mark[0] - furnace(helper, MIN_STOP).energyStorage().stored();
                    helper.assertTrue(ticks[1] < ticks[0], "the hotter coil is faster: " + ticks[1] + " ticks against " + ticks[0]);
                    helper.assertTrue(spent[0] > 0 && Math.abs(spent[0] - spent[1]) * 100 <= spent[0],
                            "and a steel costs the same FE on either coil, within the rounding of its ticks: "
                                    + spent[0] + " on copper, " + spent[1] + " on constantan");
                    put(helper, inlet, ModOres.WOLFRAMITE.raw().get(), 1);
                    put(helper, inlet, ModItems.COAL_DUST.get(), 1);
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertValueEqual(furnace.lot(), 1, "on constantan the tungsten starts");
                    helper.assertValueEqual(furnace.inputItems().count(), 0, "and its charge left the hatch");
                })
                .thenSucceed();
    }

    /** A lot begun on copper is worked off in copper's ticks at copper's price, also when the coils are hotter ones before it is through. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aLotKeepsThePriceOfTheCoilsItBeganOn(GameTestHelper helper) {
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, MIN_STOP);
        int copper = ModBlocks.COPPER_HEATING_COIL.get().heat();
        int[] rate = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(MultiblockRigs.furnaceOutlet(CORNER, MIN_STOP), ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    fill(furnace(helper, MIN_STOP));
                    steelCharge(helper, inlet);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(furnace(helper, MIN_STOP).lot(), 1, "the rig: a lot is under way");
                    rate[0] = furnace(helper, MIN_STOP).currentEnergyPerTick();
                    for (BlockPos pos : coils(MIN_STOP)) {
                        helper.setBlock(pos, ModBlocks.CONSTANTAN_HEATING_COIL.get());
                    }
                })
                .thenExecuteAfter(4, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertTrue(furnace.isFormed() && furnace.heat() > copper && furnace.lot() == 1, "the rig: the same lot on hotter coils");
                    helper.assertValueEqual(furnace.currentEnergyPerTick(), rate[0], "FE a tick of a lot that began on copper");
                })
                .thenSucceed();
    }

    /**
     * What is taken without power is saved with the furnace. The hatch says at once that it is empty, and where it lies in another chunk
     * that one was written and the furnace's was not: what it had taken was in neither, after a clean stop too.
     */
    @GameTest(template = "field", timeoutTicks = 100)
    public static void aLotThatWaitsForPowerIsSavedWithItsFurnace(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1, 1, 1);
        while ((helper.absolutePos(corner).getX() & 15) != 15) {
            corner = corner.east();
        }
        BlockPos inlet = MultiblockRigs.furnaceInlet(corner, MIN_STOP);
        BlockPos controller = MultiblockRigs.controllerPos(corner, side(MIN_STOP));
        LevelChunk chunk = helper.getLevel().getChunkAt(helper.absolutePos(controller));
        helper.assertTrue(chunk != helper.getLevel().getChunkAt(helper.absolutePos(inlet)), "the rig: the hatch lies in the furnace's own chunk");
        MultiblockRigs.buildElectricFurnace(helper, corner, MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
        helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(MultiblockRigs.furnaceOutlet(corner, MIN_STOP), ModBlocks.ITEM_OUTPUT_HATCH.get());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(at(helper, controller).isFormed(), "the rig: the furnace does not stand"))
                .thenExecuteAfter(25, () -> {
                    at(helper, controller).energyStorage().setEnergy(0);
                    steelCharge(helper, inlet);
                    helper.assertValueEqual(at(helper, controller).lot(), 0, "the rig: the lot before the furnace has looked");
                    chunk.setUnsaved(false);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(at(helper, controller).lot(), 1, "the lot is taken"))
                .thenExecute(() -> helper.assertTrue(chunk.isUnsaved(), "a furnace that took a lot without power is not to be saved"))
                .thenSucceed();
    }

    /**
     * A lot taken without power waits where it is and loses nothing; with power it moves, and
     * without again it stops. The controller broken in the middle gives back the charge it took,
     * and no steel: the work was not paid for.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aLotWaitsWithoutPowerAndABreakGivesTheChargeBack(GameTestHelper helper) {
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, MIN_STOP);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, MIN_STOP);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, side(MIN_STOP));
        double[] reached = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    furnace(helper, MIN_STOP).energyStorage().setEnergy(0);
                    steelCharge(helper, inlet);
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertValueEqual(furnace.lot(), 1, "the lot is taken");
                    helper.assertTrue(furnace.progressFraction() == 0 && !furnace.isWorking(), "and waits for power");
                    fill(furnace);
                })
                // A consumer that found no power backs off like every machine before it looks again.
                .thenExecuteAfter(ServerConfig.idleRecheckTicks() + 10, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    reached[0] = furnace.progressFraction();
                    helper.assertTrue(reached[0] > 0, "with power it moves");
                    furnace.energyStorage().setEnergy(0);
                    reached[0] = furnace.progressFraction();
                })
                .thenExecuteAfter(5, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, MIN_STOP);
                    helper.assertTrue(furnace.progressFraction() == reached[0], "and without it stands still");
                    helper.assertValueEqual(furnace.lot(), 1, "keeping its lot");
                    helper.destroyBlock(controller);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(dropped(helper, controller, ModItems.IRON_DUST.get()), 2,
                            "the controller broken mid-lot gives back the dust it took");
                    helper.assertValueEqual(dropped(helper, controller, ModItems.CALCITE_BLEND.get()), 1, "and the blend");
                    helper.assertValueEqual(dropped(helper, controller, ModItems.STEEL_INGOT.get()), 0,
                            "and no steel, which no FE has paid for");
                })
                .thenSucceed();
    }

    /**
     * The window's Build, pressed with stop 2 on the slider and the three blocks in the player's
     * inventory: every course in its place, and exactly what the shape asks for taken. A
     * standing furnace's window is checked whole, its upgrade row in.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theWindowsBuildButtonLaysEveryCourse(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        int stop = 2;
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, side(stop));
        int across = side(stop);
        int ring = 4 * (across - 1);
        int casings = 2 * across * across - 1;
        int coils = stop * ring;
        int bricks = (stop + 1) * ring;
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(controller, ModBlocks.ELECTRIC_BLAST_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.REFRACTORY_BRICKS.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.COPPER_HEATING_COIL.get(), 64));
                    furnace(helper, stop).setPreviewSize(Extent.WIDTH, stop);
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_BUILD);
                    helper.assertTrue(furnace(helper, stop).isBuilding(), "the button started it");
                })
                .thenExecuteAfter(30, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, stop);
                    helper.assertTrue(furnace.isFormed(), "and the furnace it laid stands");
                    helper.assertValueEqual(furnace.stop(), stop, "at the slider's stop");
                    helper.assertValueEqual(furnace.heat(), ModBlocks.COPPER_HEATING_COIL.get().heat(), "on copper coils");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 64 - casings,
                            "the casing courses out of the player's casings");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.REFRACTORY_BRICKS.get()), 64 - bricks,
                            "the brick courses out of the bricks");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.COPPER_HEATING_COIL.get()), 64 - coils,
                            "and the coil courses out of the coils");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "electric_blast_furnace formed");
                })
                .thenSucceed();
    }

    /**
     * Stop 1 resized to stop 2 round the same controller. The old cap is where the new second
     * coil course goes and the rest of the old box is inside the new one, so 24 come down (9
     * casings, 10 bricks, 5 coils) and 112 go up (41 casings, 42 bricks, 29 coils); the bottom
     * course and the front wall's brick, coil and brick stay. Every press is the window's.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aResizeTakesDownOnlyWhatTheNewStopDoesNotWant(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos big = CORNER;
        BlockPos small = CORNER.offset(1, 0, 0);
        BlockPos controller = MultiblockRigs.controllerPos(small, side(1));
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(controller.equals(MultiblockRigs.controllerPos(big, side(2))),
                            "both stops round the same controller");
                    clear(helper);
                    MultiblockRigs.buildElectricFurnace(helper, small, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.REFRACTORY_BRICKS.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.COPPER_HEATING_COIL.get(), 64));
                })
                .thenExecuteAfter(3, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = at(helper, controller);
                    helper.assertValueEqual(furnace.stop(), 1, "stop 1 stands");
                    furnace.setPreviewSize(Extent.WIDTH, 2);
                    helper.assertTrue(furnace.rebuildWanted(), "stop 2 on the slider is a resize waiting");
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(furnace.planBlocked(), 0, "nothing in the way");
                    helper.assertValueEqual(furnace.planDown(), 24, "what comes down");
                    helper.assertValueEqual(furnace.planUp(), 112, "and what goes up");
                    String says = WindowSays.wrong(helper.getLevel(), furnace.getBlockPos());
                    helper.assertTrue(says == null, "a window that knows what a Rebuild takes: " + says);
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(furnace.isBuilding(), "Rebuild starts it");
                })
                .thenExecuteAfter(30, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = at(helper, controller);
                    helper.assertTrue(!furnace.isBuilding(), "the resize is through");
                    helper.assertTrue(furnace.isFormed(), "and stop 2 stands");
                    helper.assertValueEqual(furnace.stop(), 2, "as stop 2");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 64 + 9 - 41,
                            "casings: the old cap back, the new courses out");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.REFRACTORY_BRICKS.get()), 64 + 10 - 42,
                            "bricks");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.COPPER_HEATING_COIL.get()), 64 + 5 - 29,
                            "coils");
                })
                .thenSucceed();
    }

    /**
     * The controllers that take the upgrade items: the Electric Blast Furnace, and after it the
     * Refinery, the Chemical Reactor, the chamber, the rig and the collider, multiblocks that are no
     * generators; every other
     * controller refuses them and no controller takes a tier. The furnace's row is the preview's while
     * nothing stands, so its slots are neither there nor fillable by a shift-click until the box
     * does; then a shift-click puts the upgrade in.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void onlyTheElectricControllersTakeUpgrades(GameTestHelper helper) {
        BlockPos spot = new BlockPos(8, 1, 8);
        int controllers = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MultiblockControllerBlock block)) {
                continue;
            }
            helper.setBlock(spot, block.defaultBlockState());
            if (!(helper.getBlockEntity(spot) instanceof MultiblockControllerBlockEntity controller)) {
                throw new GameTestAssertException(entry.getId() + " has no controller block entity");
            }
            boolean electric = controller instanceof ElectricBlastFurnaceBlockEntity
                    || controller instanceof ChemicalPlantBlockEntity || controller instanceof ResonanceCrusherBlockEntity;
            for (UpgradeType type : UpgradeType.all()) {
                helper.assertTrue(controller.acceptsUpgrade(type) == electric, entry.getId() + (electric
                        ? " takes every upgrade" : " refuses upgrades, only the Electric Blast Furnace, the "
                        + "chemical plants and the Resonance Crusher take them") + ": " + type);
            }
            helper.assertTrue(!controller.acceptsTier(), entry.getId() + " takes no tier");
            controllers++;
        }
        helper.assertTrue(controllers >= 10, "every controller was looked at, " + controllers);
        helper.setBlock(spot, Blocks.AIR);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, side(MIN_STOP));
        Item speed = ModItems.upgradeItem(UpgradeType.SPEED).get();
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(controller, ModBlocks.ELECTRIC_BLAST_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                })
                .thenExecuteAfter(2, () -> {
                    player.getInventory().clearContent();
                    player.getInventory().add(new ItemStack(speed, 4));
                    AbstractContainerMenu window = open(helper, player, controller);
                    List<Slot> upgrades = upgradeSlots(window);
                    helper.assertValueEqual(upgrades.size(), UpgradeType.all().length, "a slot for each upgrade");
                    for (Slot slot : upgrades) {
                        helper.assertTrue(!slot.isActive(), "nothing stands: the row is the preview's, no slot is shown");
                        helper.assertTrue(!slot.mayPlace(new ItemStack(speed)), "and none takes an upgrade");
                    }
                    window.quickMoveStack(player, playerSlot(window, player, speed));
                    helper.assertValueEqual(player.getInventory().countItem(speed), 4, "a shift-click leaves it in the inventory");
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(at(helper, controller).isFormed(), "the box stands");
                    AbstractContainerMenu window = open(helper, player, controller);
                    for (Slot slot : upgradeSlots(window)) {
                        helper.assertTrue(slot.isActive(), "and the upgrade row is shown");
                    }
                    window.quickMoveStack(player, playerSlot(window, player, speed));
                    helper.assertValueEqual(player.getInventory().countItem(speed), 0, "a shift-click puts the upgrades in");
                    helper.assertValueEqual(at(helper, controller).upgradeInventory()
                            .getStackInSlot(UpgradeType.SPEED.ordinal()).getCount(), 4, "into the speed slot");
                })
                .thenSucceed();
    }

    /**
     * A walk over the shape, not over the spots a test happens to break: at every position of the
     * stop's box, what the hologram and a build lay there is the block of its course, that block
     * is taken, either grade of coil is taken in a coil course, and no other block of the three
     * is. The inside takes nothing.
     */
    private static void assertEveryPositionTakesItsCourse(GameTestHelper helper, ElectricBlastFurnaceBlockEntity furnace,
                                                          int stop) {
        BlockPos[] box = furnace.bounds(stop, 0, 0);
        BlockPos min = box[0];
        BlockPos max = box[1];
        Block casing = ModBlocks.MACHINE_CASING.get();
        Block brick = ModBlocks.REFRACTORY_BRICKS.get();
        Block copper = ModBlocks.COPPER_HEATING_COIL.get();
        Block constantan = ModBlocks.CONSTANTAN_HEATING_COIL.get();
        int walked = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            MultiblockControllerBlockEntity.Requirement need = furnace.requirementAt(min, max, pos);
            if (!MultiblockControllerBlockEntity.Structure.onSurface(min, max, pos)) {
                helper.assertTrue(need == MultiblockControllerBlockEntity.Requirement.INTERIOR,
                        "stop " + stop + ": the inside at " + pos + " is inside, not " + need);
                continue;
            }
            int course = pos.getY() - min.getY();
            boolean cap = course == 0 || pos.getY() == max.getY();
            boolean coilCourse = !cap && course % 2 == 0;
            Block laid = need == MultiblockControllerBlockEntity.Requirement.SHELL ? furnace.shellCasing()
                    : furnace.specialCasing(min, max, pos);
            Block expected = cap ? casing : coilCourse ? copper : brick;
            helper.assertTrue(laid == expected, "stop " + stop + ", course " + course + " at " + pos
                    + ": the hologram lays " + laid + ", the course is " + expected);
            for (Block candidate : List.of(casing, brick, copper, constantan)) {
                boolean right = candidate == expected || (coilCourse && candidate == constantan);
                boolean taken = need == MultiblockControllerBlockEntity.Requirement.SHELL
                        ? furnace.isShell(candidate.defaultBlockState())
                        : furnace.specialAccepts(min, max, pos, candidate.defaultBlockState());
                helper.assertTrue(taken == right, "stop " + stop + ", course " + course + " at " + pos + ": "
                        + candidate + (right ? " belongs there and is refused" : " does not belong there and is taken"));
            }
            walked++;
        }
        int across = side(stop);
        helper.assertValueEqual(walked, 2 * across * across + (tall(stop) - 2) * 4 * (across - 1),
                "every position of stop " + stop + "'s shell walked");
    }

    // ------------------------------------------------------------------ helpers

    /** A hatch in a coil's place would bring the furnace down: the crouched swap leaves the coil and says so. */
    @GameTest(template = ARENA)
    public static void aHatchGoesIntoNoCoilOfAStandingFurnace(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos coil = CORNER.offset(0, 2, 1);
        ItemStack hatches = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).toStack(2);
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(coils(1).contains(coil), "the rig: a coil's spot");
                    helper.assertValueEqual(furnace(helper, 1).stop(), 1, "stop 1 stands");
                    player.setItemInHand(InteractionHand.MAIN_HAND, hatches.copy());
                    LogicPadTests.rightClick(helper, player, coil, true);
                    helper.assertBlockPresent(ModBlocks.COPPER_HEATING_COIL.get(), coil);
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.hatch.not_here"), "what the player is told");
                    helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "hatches still in hand");
                })
                .thenExecuteAfter(3, () -> helper.assertValueEqual(furnace(helper, 1).stop(), 1, "stop 1 stands on"))
                .thenSucceed();
    }

    /** The room every test here builds in, the arena's floor under it dug out, as a player does before a build. */
    private static void clear(GameTestHelper helper) {
        int across = side(MAX_STOP);
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(across - 1, tall(MAX_STOP) - 1, across - 1))) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    /** Every coil spot of a stop's box from {@link #CORNER}. */
    private static List<BlockPos> coils(int stop) {
        int across = side(stop);
        List<BlockPos> out = new ArrayList<>();
        for (int course = 2; course < tall(stop) - 1; course += 2) {
            for (int x = 0; x < across; x++) {
                for (int z = 0; z < across; z++) {
                    if (x == 0 || z == 0 || x == across - 1 || z == across - 1) {
                        out.add(CORNER.offset(x, course, z));
                    }
                }
            }
        }
        return out;
    }

    private static ElectricBlastFurnaceBlockEntity furnace(GameTestHelper helper, int stop) {
        return at(helper, MultiblockRigs.controllerPos(CORNER, side(stop)));
    }

    private static ElectricBlastFurnaceBlockEntity at(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof ElectricBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new GameTestAssertException("no electric blast furnace at " + pos);
    }

    /** The buffer filled to the brim; what it then holds. */
    private static long fill(ElectricBlastFurnaceBlockEntity furnace) {
        furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
        return furnace.energyStorage().stored();
    }

    private static IItemHandler items(GameTestHelper helper, BlockPos hatch) {
        if (helper.getBlockEntity(hatch) instanceof HatchBlockEntity entity) {
            return entity.items();
        }
        throw new GameTestAssertException("no hatch at " + hatch);
    }

    private static void put(GameTestHelper helper, BlockPos hatch, Item item, int count) {
        IItemHandler slots = items(helper, hatch);
        ItemStack left = new ItemStack(item, count);
        for (int slot = 0; slot < slots.getSlots() && !left.isEmpty(); slot++) {
            left = slots.insertItem(slot, left, false);
        }
        helper.assertTrue(left.isEmpty(), "the hatch takes " + count + " " + item);
    }

    /** One steel's worth: two iron dust and a calcite blend. */
    private static void steelCharge(GameTestHelper helper, BlockPos inlet) {
        put(helper, inlet, ModItems.IRON_DUST.get(), 2);
        put(helper, inlet, ModItems.CALCITE_BLEND.get(), 1);
    }

    private static void takeAll(GameTestHelper helper, BlockPos hatch) {
        IItemHandler slots = items(helper, hatch);
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.extractItem(slot, Integer.MAX_VALUE, false);
        }
    }

    private static int steelIn(GameTestHelper helper, BlockPos outlet) {
        IItemHandler slots = items(helper, outlet);
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (slots.getStackInSlot(slot).is(ModItems.STEEL_INGOT.get())) {
                count += slots.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }

    private static int dropped(GameTestHelper helper, BlockPos at, Item item) {
        int count = 0;
        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, at, 3)) {
            if (entity.getItem().is(item)) {
                count += entity.getItem().getCount();
            }
        }
        return count;
    }

    private static List<Slot> upgradeSlots(AbstractContainerMenu window) {
        return window.slots.stream().filter(slot -> slot instanceof MachineMenu.UpgradeSlot).toList();
    }

    private static int playerSlot(AbstractContainerMenu window, Player player, Item item) {
        for (int index = 0; index < window.slots.size(); index++) {
            Slot slot = window.slots.get(index);
            if (slot.container == player.getInventory() && slot.getItem().is(item)) {
                return index;
            }
        }
        throw new GameTestAssertException("no " + item + " in the player's part of the window");
    }

    /** The controller's window, opened the way a click opens it. */
    private static AbstractContainerMenu open(GameTestHelper helper, Player player, BlockPos controller) {
        if (helper.getBlockEntity(controller) instanceof MenuProvider provider) {
            AbstractContainerMenu window = provider.createMenu(1, player.getInventory(), player);
            if (window != null) {
                return window;
            }
        }
        throw new GameTestAssertException("the controller opens no window");
    }

    private static void press(AbstractContainerMenu window, Player player, int id) {
        if (!window.clickMenuButton(player, id)) {
            throw new GameTestAssertException("the window does not answer button " + id);
        }
    }
}
