package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.REACTING;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.REFINING;

/**
 * The Refinery and the Chemical Reactor. What matters: every stop of each stands
 * with its blocks where the hologram lays them and nothing else does; every recipe of both kinds
 * runs through a plant's hatches, built as a player builds it, and gives exactly its results; a
 * lot without power waits and loses nothing, and a controller broken mid-lot gives the charge
 * back, its fluids into the hatch they came from; the window's Build lays every block out of the
 * player's inventory and a resize takes down only its own.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ChemicalPlantTests {
    /** 24 by 22 by 24: the Refinery's largest stop is eleven tall, which the arena is not. */
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** How far apart the recipe walk's floors of plants are. */
    private static final int FLOOR_TO_FLOOR = 8;
    /** A plain fluid hatch's tank. */
    private static final int HATCH_TANK = 8_000;

    private ChemicalPlantTests() {
    }

    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void bothPlantsFormAtEveryStopWithEveryBlockWhereTheHologramLaysIt(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (ChemicalRecipe.Kind kind : List.of(REFINING, REACTING)) {
            for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
                int at = stop;
                sequence.thenExecute(() -> {
                            clear(helper);
                            MultiblockRigs.buildPlant(helper, CORNER, kind, at, pos -> true);
                        })
                        .thenExecuteAfter(2, () -> {
                            ChemicalPlantBlockEntity plant = plant(helper, kind, at);
                            helper.assertTrue(plant.isFormed(), name(kind) + " at stop " + at + " stands");
                            helper.assertValueEqual(plant.stop(), at, "and reads as that stop");
                            helper.assertValueEqual(plant.structure().sizeX(), MultiblockRigs.plantSide(kind, at), "its width");
                            helper.assertValueEqual(plant.structure().sizeY(), MultiblockRigs.plantTall(kind, at), "its height");
                            int inside = MultiblockRigs.plantSide(kind, at) - 2;
                            helper.assertValueEqual(plant.maxBatch(), inside * inside * (MultiblockRigs.plantTall(kind, at) - 2),
                                    "its interior is its lot");
                            assertEveryPositionTakesItsBlock(helper, plant, kind, at);
                        });
            }
        }
        // The largest of each stands. One wrong block in each kind of place, put back after each.
        BlockPos tray = CORNER.offset(0, 2, 3);
        BlockPos between = CORNER.offset(0, 3, 3);
        BlockPos pair = CORNER.offset(0, 1, 3);
        sequence.thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildRefinery(helper, CORNER, MAX_STOP, pos -> true);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(plant(helper, REFINING, MAX_STOP).isFormed(), "the largest Refinery stands");
                    helper.setBlock(tray, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REFINING, MAX_STOP).isFormed(), "casing in a tray course is no Refinery");
                    helper.setBlock(tray, ModBlocks.DISTILLATION_TRAY.get());
                    helper.setBlock(between, ModBlocks.DISTILLATION_TRAY.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REFINING, MAX_STOP).isFormed(), "nor a tray in the casing between two");
                    helper.setBlock(between, ModBlocks.MACHINE_CASING.get());
                    helper.setBlock(pair, ModBlocks.DISTILLATION_TRAY.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REFINING, MAX_STOP).isFormed(), "nor a tray in the bottom pair");
                    helper.setBlock(pair, ModBlocks.REACTOR_GLASS.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REFINING, MAX_STOP).isFormed(), "nor the Reactor's glass");
                    helper.setBlock(pair, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(plant(helper, REFINING, MAX_STOP).isFormed(), "put back, it stands"));
        BlockPos edge = CORNER.offset(0, 3, 0);
        BlockPos face = CORNER.offset(0, 3, 3);
        sequence.thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildReactor(helper, CORNER, MAX_STOP, pos -> true);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(plant(helper, REACTING, MAX_STOP).isFormed(), "the largest Reactor stands");
                    helper.setBlock(edge, ModBlocks.REACTOR_GLASS.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REACTING, MAX_STOP).isFormed(), "glass on an edge is no Reactor");
                    helper.setBlock(edge, ModBlocks.MACHINE_CASING.get());
                    helper.setBlock(face, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REACTING, MAX_STOP).isFormed(), "nor casing in a face");
                    helper.setBlock(face, ModBlocks.DISTILLATION_TRAY.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!plant(helper, REACTING, MAX_STOP).isFormed(), "nor the Refinery's tray");
                    helper.setBlock(face, ModBlocks.REACTOR_GLASS.get());
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(plant(helper, REACTING, MAX_STOP).isFormed(), "put back, it stands"))
                .thenSucceed();
    }

    /**
     * What comes into a hatch starts the plant behind it on the tick after, not when it next looks by itself, a second
     * later: every recipe fed at another tick of that second.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void whatComesIntoAHatchStartsThePlantAtOnce(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = recipesOfBothPlants(helper);
        List<String> late = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> buildAPlantForEach(helper, recipes))
                .thenExecuteAfter(2, () -> {
                    for (int index = 0; index < recipes.size(); index++) {
                        ChemicalPlantBlockEntity plant = plantOf(helper, recipes, index);
                        plant.energyStorage().setEnergy(plant.energyStorage().capacity());
                    }
                })
                .thenIdle(40);
        for (int turn = 0; turn < recipes.size(); turn++) {
            int index = turn;
            sequence.thenExecuteAfter(1, () -> feed(helper, recipes.get(index), slot(index)))
                    .thenExecuteAfter(2, () -> {
                        if (plantOf(helper, recipes, index).lot() == 0) {
                            late.add(recipes.get(index).id().getPath());
                        }
                    });
        }
        sequence.thenExecute(() -> helper.assertTrue(late.isEmpty(), late.size() + " of " + recipes.size()
                        + " plants do nothing two ticks after their hatches were filled: " + late))
                .thenSucceed();
    }

    /**
     * Every recipe of both kinds, each in a plant of its own at stop 1 with plain hatches, the
     * way a player first builds one: the hatches are given as many operations' worth as the
     * plant's lot and a plain tank allow, and what comes out is every result that many times,
     * with nothing left behind in the input hatches. A recipe added later is in this walk. The
     * ethanol plant's sugar and water also make salt's water: the recipe asking for more kinds
     * of input is the one that runs.
     */
    @GameTest(template = FIELD, timeoutTicks = 1000)
    public static void everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = recipesOfBothPlants(helper);
        int[] lots = new int[recipes.size()];
        // Each window is measured while its lot runs, so "Making ..." is read with every product's name.
        boolean[] measured = new boolean[recipes.size()];
        helper.startSequence()
                .thenExecute(() -> buildAPlantForEach(helper, recipes))
                .thenExecuteAfter(2, () -> {
                    for (int index = 0; index < recipes.size(); index++) {
                        lots[index] = feed(helper, recipes.get(index), slot(index));
                    }
                })
                .thenWaitUntil(() -> {
                    for (int index = 0; index < recipes.size(); index++) {
                        ChemicalPlantBlockEntity plant = at(helper, MultiblockRigs.controllerPos(slot(index),
                                MultiblockRigs.plantSide(recipes.get(index).value().kind(), MIN_STOP)));
                        plant.energyStorage().setEnergy(plant.energyStorage().capacity());
                        if (!measured[index] && plant.lot() > 0) {
                            MachineFrameworkTests.assertWindowFits(helper, MultiblockRigs.controllerPos(slot(index),
                                    MultiblockRigs.plantSide(recipes.get(index).value().kind(), MIN_STOP)),
                                    recipes.get(index).id() + " running");
                            measured[index] = true;
                        }
                    }
                    for (int index = 0; index < recipes.size(); index++) {
                        RecipeHolder<ChemicalRecipe> holder = recipes.get(index);
                        ChemicalRecipe recipe = holder.value();
                        BlockPos corner = slot(index);
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, recipe.kind(), MIN_STOP);
                        ChemicalPlantBlockEntity plant = at(helper, MultiblockRigs.controllerPos(corner,
                                MultiblockRigs.plantSide(recipe.kind(), MIN_STOP)));
                        int lot = lots[index];
                        for (ItemStack result : recipe.results()) {
                            helper.assertValueEqual(count(helper, hatches.itemOut(), result.getItem()), result.getCount() * lot,
                                    holder.id() + ": " + BuiltInRegistries.ITEM.getKey(result.getItem()) + " in the output hatch");
                        }
                        Map<Fluid, Integer> made = new HashMap<>();
                        for (BlockPos outlet : List.of(hatches.fluidOut(), hatches.secondFluidOut())) {
                            FluidStack held = tank(helper, outlet).getFluid();
                            if (!held.isEmpty()) {
                                made.merge(held.getFluid(), held.getAmount(), Integer::sum);
                            }
                        }
                        helper.assertValueEqual(made.size(), recipe.fluidResults().size(), holder.id() + ": fluids made " + made);
                        for (FluidStack result : recipe.fluidResults()) {
                            helper.assertValueEqual(made.getOrDefault(result.getFluid(), 0), result.getAmount() * lot,
                                    holder.id() + ": " + BuiltInRegistries.FLUID.getKey(result.getFluid()) + " in the output tanks");
                        }
                        helper.assertTrue(measured[index], holder.id() + ": its window was measured while the lot ran");
                        helper.assertValueEqual(plant.lot(), 0, holder.id() + ": the lot is through");
                        helper.assertValueEqual(plant.inputItems().count(), 0, holder.id() + ": every item it was given was taken");
                        helper.assertValueEqual(tank(helper, hatches.fluidIn()).getFluidAmount(), 0,
                                holder.id() + ": and every millibucket");
                    }
                })
                .thenSucceed();
    }

    /**
     * Sugar and water taken as a lot of ethanol without power wait where they are; with power the
     * lot moves and without again it stands. The controller broken in the middle gives the sugar
     * back on the floor and the water back into the hatch it came from, and no ethanol, which no
     * FE paid for.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aLotWaitsWithoutPowerAndABreakGivesTheChargeBack(GameTestHelper helper) {
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, REFINING, MIN_STOP);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(REFINING, MIN_STOP));
        double[] reached = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildRefinery(helper, CORNER, MIN_STOP, pos -> true);
                    helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    plant(helper, REFINING, MIN_STOP).energyStorage().setEnergy(0);
                    put(helper, hatches.itemIn(), Items.SUGAR, 5);
                    tank(helper, hatches.fluidIn()).fill(new FluidStack(Fluids.WATER, 1_250), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenExecuteAfter(5, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, REFINING, MIN_STOP);
                    helper.assertValueEqual(plant.lot(), 5, "the lot of five is taken");
                    helper.assertValueEqual(tank(helper, hatches.fluidIn()).getFluidAmount(), 0, "with its water");
                    helper.assertTrue(plant.progressFraction() == 0 && !plant.isWorking(), "and waits for power");
                    plant.energyStorage().setEnergy(plant.energyStorage().capacity());
                })
                // A consumer that found no power backs off like every machine before it looks again.
                .thenExecuteAfter(ServerConfig.idleRecheckTicks() + 10, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, REFINING, MIN_STOP);
                    helper.assertTrue(plant.progressFraction() > 0, "with power it moves");
                    plant.energyStorage().setEnergy(0);
                    reached[0] = plant.progressFraction();
                })
                .thenExecuteAfter(5, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, REFINING, MIN_STOP);
                    helper.assertTrue(plant.progressFraction() == reached[0], "and without it stands still");
                    helper.assertValueEqual(plant.lot(), 5, "keeping its lot");
                    helper.destroyBlock(controller);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(dropped(helper, controller, Items.SUGAR), 5,
                            "the controller broken mid-lot gives back the sugar it took");
                    helper.assertValueEqual(tank(helper, hatches.fluidIn()).getFluidAmount(), 1_250,
                            "and the water, into the hatch it came from");
                    helper.assertValueEqual(tank(helper, hatches.fluidOut()).getFluidAmount(), 0,
                            "and no ethanol, which no FE has paid for");
                })
                .thenSucceed();
    }

    /**
     * A lot's fluid that no hatch has room for when the controller comes off leaves on the
     * controller's item, broken by a player with a pickaxe or by the world; placed back, the
     * controller puts it into its output hatch. The first version filled what fit and forgot the
     * rest: here the input hatch holds lava, so all 1,250 mB of water would have gone.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByHand(GameTestHelper helper) {
        lotsFluidLeavesOnTheController(helper, true);
    }

    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByTheWorld(GameTestHelper helper) {
        lotsFluidLeavesOnTheController(helper, false);
    }

    private static void lotsFluidLeavesOnTheController(GameTestHelper helper, boolean byHand) {
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, REFINING, MIN_STOP);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(REFINING, MIN_STOP));
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        String how = byHand ? "broken by hand" : "broken by the world";
        ItemStack[] carried = new ItemStack[1];
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildRefinery(helper, CORNER, MIN_STOP, pos -> true);
                    helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    plant(helper, REFINING, MIN_STOP).energyStorage().setEnergy(0);
                    put(helper, hatches.itemIn(), Items.SUGAR, 5);
                    tank(helper, hatches.fluidIn()).fill(new FluidStack(Fluids.WATER, 1_250), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(plant(helper, REFINING, MIN_STOP).lot(), 5, "the lot of five is taken");
                    tank(helper, hatches.fluidIn()).fill(new FluidStack(Fluids.LAVA, 1_000), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(tank(helper, hatches.fluidIn()).getFluid().is(Fluids.LAVA), "lava stands where the water was");
                    if (byHand) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                        player.gameMode.destroyBlock(helper.absolutePos(controller));
                    } else {
                        // What an explosion or another mod's block breaker does; the helper's
                        // destroyBlock drops nothing.
                        helper.getLevel().destroyBlock(helper.absolutePos(controller), true);
                    }
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(dropped(helper, controller, Items.SUGAR), 5, how + ": the sugar on the floor");
                    for (ItemEntity entity : helper.getEntities(EntityType.ITEM, controller, 3)) {
                        if (entity.getItem().is(ModItems.REFINERY.get())) {
                            carried[0] = entity.getItem().copy();
                        }
                        entity.discard();
                    }
                    helper.assertTrue(carried[0] != null, how + ": the controller dropped itself");
                    List<SimpleFluidContent> fluids = carried[0].getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
                    helper.assertTrue(fluids.size() == 1 && fluids.get(0).is(Fluids.WATER) && fluids.get(0).getAmount() == 1_250,
                            how + ": the controller carries the 1,250 mB of water no hatch had room for, not " + fluids.stream()
                                    .map(fluid -> fluid.getAmount() + " mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid())).toList());
                    helper.assertValueEqual(tank(helper, hatches.fluidOut()).getFluidAmount(), 0, how + ": and no ethanol, which no FE paid for");
                    // Back into its gap in the bottom course the way a player puts it there: a
                    // crouch-click on the side of the shell block beside it (under the bottom
                    // course is the template's air, and a click on air places into it).
                    player.setYRot(0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, carried[0]);
                    player.setShiftKeyDown(true);
                    BlockPos beside = helper.absolutePos(controller.west());
                    player.gameMode.useItemOn(player, helper.getLevel(), carried[0], InteractionHand.MAIN_HAND,
                            new BlockHitResult(beside.getCenter().relative(Direction.EAST, 0.5), Direction.EAST, beside, false));
                    player.setShiftKeyDown(false);
                    helper.assertTrue(helper.getBlockEntity(controller) instanceof ChemicalPlantBlockEntity,
                            how + ": the controller goes back where it stood");
                })
                .thenExecuteAfter(40, () -> {
                    FluidStack out = tank(helper, hatches.fluidOut()).getFluid();
                    helper.assertTrue(out.is(Fluids.WATER) && out.getAmount() == 1_250,
                            how + ": placed back, it puts the water into its output hatch, not " + out.getAmount() + " mB of "
                                    + BuiltInRegistries.FLUID.getKey(out.getFluid()));
                    helper.assertValueEqual(plant(helper, REFINING, MIN_STOP).lot(), 0, how + ": and is idle again");
                })
                .thenSucceed();
    }

    /**
     * The window's Build, pressed with stop 2 on the slider and the blocks in the player's
     * inventory: every block in its place, and exactly what the shape asks for taken. The
     * Refinery at stop 2 is 5 by 9 by 5, 162 blocks round it: three courses of sixteen trays and
     * 113 casings besides the controller. The Reactor at stop 2 is a cube of 5, 98 round it: 44
     * on the edges, the controller one of them, and 54 glass.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void theWindowsBuildButtonLaysEveryBlock(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        build(helper, sequence, REFINING, ModItems.DISTILLATION_TRAY.get(), 113, 48);
        build(helper, sequence, REACTING, ModItems.REACTOR_GLASS.get(), 43, 54);
        sequence.thenSucceed();
    }

    private static void build(GameTestHelper helper, GameTestSequence sequence, ChemicalRecipe.Kind kind, Item own,
                              int casings, int owns) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        int stop = 2;
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(kind, stop));
        Block block = kind == REFINING ? ModBlocks.REFINERY.get() : ModBlocks.CHEMICAL_REACTOR.get();
        sequence.thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(controller, block.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.getInventory().clearContent();
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(own, 64));
                    at(helper, controller).setPreviewSize(Extent.WIDTH, stop);
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_BUILD);
                    helper.assertTrue(at(helper, controller).isBuilding(), name(kind) + ": the button started it");
                })
                .thenExecuteAfter(40, () -> {
                    ChemicalPlantBlockEntity plant = at(helper, controller);
                    helper.assertTrue(plant.isFormed(), name(kind) + ": the plant it laid stands");
                    helper.assertValueEqual(plant.stop(), stop, "at the slider's stop");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 128 - casings,
                            name(kind) + ": the casing out of the player's casings");
                    helper.assertValueEqual(player.getInventory().countItem(own), 64 - owns,
                            name(kind) + ": and the rest out of the " + BuiltInRegistries.ITEM.getKey(own).getPath());
                    MachineFrameworkTests.assertWindowFits(helper, controller, BuiltInRegistries.BLOCK.getKey(block).getPath() + " formed");
                });
    }

    /**
     * Stop 1 resized to stop 2 round the same controller, every press the window's. The Refinery:
     * its floor and the front wall's five lower courses stay; the old top course, where the new
     * third tray course goes, and everything now inside come down, 24 casings and 10 trays; 96
     * casings and 42 trays go up. The Reactor: three of the floor's edge blocks and the two
     * glass centres of its floor and front stay, the rest comes down, 17 casings and 4 glass,
     * and 41 casings and 52 glass go up.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aResizeTakesDownOnlyWhatTheNewStopDoesNotWant(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        resize(helper, sequence, REFINING, ModItems.DISTILLATION_TRAY.get(), 24, 10, 96, 42);
        resize(helper, sequence, REACTING, ModItems.REACTOR_GLASS.get(), 17, 4, 41, 52);
        sequence.thenSucceed();
    }

    private static void resize(GameTestHelper helper, GameTestSequence sequence, ChemicalRecipe.Kind kind, Item own,
                               int casingsDown, int ownsDown, int casingsUp, int ownsUp) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos small = CORNER.offset(1, 0, 0);
        BlockPos controller = MultiblockRigs.controllerPos(small, MultiblockRigs.plantSide(kind, 1));
        sequence.thenExecute(() -> {
                    helper.assertTrue(controller.equals(MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(kind, 2))),
                            "both stops round the same controller");
                    clear(helper);
                    MultiblockRigs.buildPlant(helper, small, kind, 1, pos -> true);
                    player.getInventory().clearContent();
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(own, 64));
                })
                .thenExecuteAfter(3, () -> {
                    ChemicalPlantBlockEntity plant = at(helper, controller);
                    helper.assertValueEqual(plant.stop(), 1, name(kind) + ": stop 1 stands");
                    plant.setPreviewSize(Extent.WIDTH, 2);
                    helper.assertTrue(plant.rebuildWanted(), "stop 2 on the slider is a resize waiting");
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(plant.planBlocked(), 0, name(kind) + ": nothing in the way");
                    helper.assertValueEqual(plant.planDown(), casingsDown + ownsDown, name(kind) + ": what comes down");
                    helper.assertValueEqual(plant.planUp(), casingsUp + ownsUp, name(kind) + ": and what goes up");
                    press(open(helper, player, controller), player, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(plant.isBuilding(), "Rebuild starts it");
                })
                .thenExecuteAfter(50, () -> {
                    ChemicalPlantBlockEntity plant = at(helper, controller);
                    helper.assertTrue(!plant.isBuilding(), name(kind) + ": the resize is through");
                    helper.assertTrue(plant.isFormed(), "and stop 2 stands");
                    helper.assertValueEqual(plant.stop(), 2, "as stop 2");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()),
                            128 + casingsDown - casingsUp, name(kind) + ": casings, the old ones back and the new out");
                    helper.assertValueEqual(player.getInventory().countItem(own), 64 + ownsDown - ownsUp,
                            name(kind) + ": " + BuiltInRegistries.ITEM.getKey(own).getPath());
                });
    }

    /**
     * A walk over the shape: at every position of the stop's box, what the hologram and a build
     * lay there is the block the design puts there (the Refinery's trays in every even course
     * between the bottom pair and the top pair; the Reactor's casing where two of a position's
     * coordinates are on the box's faces), that block is taken, and no other of the plants' blocks
     * nor a brick is. The inside takes nothing.
     */
    private static void assertEveryPositionTakesItsBlock(GameTestHelper helper, ChemicalPlantBlockEntity plant,
                                                         ChemicalRecipe.Kind kind, int stop) {
        BlockPos[] box = plant.bounds(stop, 0, 0);
        BlockPos min = box[0];
        BlockPos max = box[1];
        int tall = max.getY() - min.getY() + 1;
        Block casing = ModBlocks.MACHINE_CASING.get();
        Block own = kind == REFINING ? ModBlocks.DISTILLATION_TRAY.get() : ModBlocks.REACTOR_GLASS.get();
        List<Block> candidates = List.of(casing, ModBlocks.DISTILLATION_TRAY.get(), ModBlocks.REACTOR_GLASS.get(),
                ModBlocks.REFRACTORY_BRICKS.get());
        int walked = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            Requirement need = plant.requirementAt(min, max, pos);
            if (!MultiblockControllerBlockEntity.Structure.onSurface(min, max, pos)) {
                helper.assertTrue(need == Requirement.INTERIOR, name(kind) + " stop " + stop + ": the inside at " + pos
                        + " is inside, not " + need);
                continue;
            }
            Block expected;
            if (kind == REFINING) {
                int course = pos.getY() - min.getY();
                expected = course >= 2 && course <= tall - 3 && course % 2 == 0 ? own : casing;
            } else {
                int faces = (pos.getX() == min.getX() || pos.getX() == max.getX() ? 1 : 0)
                        + (pos.getY() == min.getY() || pos.getY() == max.getY() ? 1 : 0)
                        + (pos.getZ() == min.getZ() || pos.getZ() == max.getZ() ? 1 : 0);
                expected = faces >= 2 ? casing : own;
            }
            Block laid = need == Requirement.SHELL ? plant.shellCasing() : plant.specialCasing(min, max, pos);
            helper.assertTrue(laid == expected, name(kind) + " stop " + stop + " at " + pos + ": the hologram lays "
                    + laid + ", the design puts " + expected);
            for (Block candidate : candidates) {
                boolean right = candidate == expected;
                boolean taken = need == Requirement.SHELL
                        ? plant.isShell(candidate.defaultBlockState())
                        : plant.specialAccepts(min, max, pos, candidate.defaultBlockState());
                helper.assertTrue(taken == right, name(kind) + " stop " + stop + " at " + pos + ": " + candidate
                        + (right ? " belongs there and is refused" : " does not belong there and is taken"));
            }
            walked++;
        }
        int side = MultiblockRigs.plantSide(kind, stop);
        int inside = side - 2;
        helper.assertValueEqual(walked, side * side * tall - inside * inside * (tall - 2),
                "every position of " + name(kind) + " stop " + stop + "'s shell walked");
    }

    // ------------------------------------------------------------------ helpers

    private static String name(ChemicalRecipe.Kind kind) {
        return kind == REFINING ? "the Refinery" : "the Chemical Reactor";
    }

    /** Where the recipe walk puts its {@code index}th plant: rows of four, five blocks apart, sixteen on a floor. */
    private static BlockPos slot(int index) {
        return CORNER.offset(5 * (index % 4), FLOOR_TO_FLOOR * (index / 16), 5 * (index / 4 % 4));
    }

    private static List<RecipeHolder<ChemicalRecipe>> recipesOfBothPlants(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = new ArrayList<>();
        for (ChemicalRecipe.Kind kind : List.of(REFINING, REACTING)) {
            recipes.addAll(helper.getLevel().getRecipeManager().getAllRecipesFor(kind.type()));
        }
        helper.assertTrue(recipes.size() >= 7, "every recipe of ours was found, " + recipes.size());
        helper.assertTrue(recipes.size() <= 32, "and the field holds them all, " + recipes.size());
        for (ChemicalRecipe.Kind kind : List.of(REFINING, REACTING)) {
            helper.assertTrue(MultiblockRigs.plantTall(kind, MIN_STOP) < FLOOR_TO_FLOOR, "a plant is lower than a floor of them: " + name(kind));
        }
        return recipes;
    }

    /** The smallest plant with its six hatches for each recipe, each in a slot of its own. */
    private static void buildAPlantForEach(GameTestHelper helper, List<RecipeHolder<ChemicalRecipe>> recipes) {
        for (int index = 0; index < recipes.size(); index++) {
            ChemicalRecipe recipe = recipes.get(index).value();
            BlockPos corner = slot(index);
            MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, recipe.kind(), MIN_STOP);
            MultiblockRigs.buildPlant(helper, corner, recipe.kind(), MIN_STOP, pos -> true);
            helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
            helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
            if (recipe.fluidIngredients().size() > 1) {
                helper.setBlock(MultiblockRigs.PlantHatches.secondFluidIn(corner, recipe.kind(), MIN_STOP), ModBlocks.FLUID_INPUT_HATCH.get());
            }
            helper.setBlock(hatches.itemOut(), ModBlocks.ITEM_OUTPUT_HATCH.get());
            helper.setBlock(hatches.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
            helper.setBlock(hatches.secondFluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
            helper.setBlock(hatches.power(), ModBlocks.ENERGY_INPUT_HATCH.get());
        }
    }

    private static ChemicalPlantBlockEntity plantOf(GameTestHelper helper, List<RecipeHolder<ChemicalRecipe>> recipes, int index) {
        return at(helper, MultiblockRigs.controllerPos(slot(index), MultiblockRigs.plantSide(recipes.get(index).value().kind(), MIN_STOP)));
    }

    /** As much as one plain tank holds the fluids for goes into the hatches; how many operations that is. */
    private static int feed(GameTestHelper helper, RecipeHolder<ChemicalRecipe> holder, BlockPos corner) {
        ChemicalRecipe recipe = holder.value();
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, recipe.kind(), MIN_STOP);
        ChemicalPlantBlockEntity plant = at(helper, MultiblockRigs.controllerPos(corner,
                MultiblockRigs.plantSide(recipe.kind(), MIN_STOP)));
        helper.assertTrue(plant.isFormed(), holder.id() + ": its plant stands with six hatches in the casing");
        int lot = plant.maxBatch();
        for (SizedFluidIngredient fluid : recipe.fluidIngredients()) {
            lot = Math.min(lot, HATCH_TANK / fluid.amount());
        }
        helper.assertTrue(lot > 0, holder.id() + ": a plain tank holds one operation");
        for (SizedIngredient ingredient : recipe.ingredients()) {
            put(helper, hatches.itemIn(), ingredient.getItems()[0].getItem(), ingredient.count() * lot);
        }
        for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
            Fluid fluid = source(ingredient);
            int took = tank(helper, ingredient == recipe.fluidIngredients().getFirst() ? hatches.fluidIn() : MultiblockRigs.PlantHatches.secondFluidIn(corner, recipe.kind(), MIN_STOP))
                    .fill(new FluidStack(fluid, ingredient.amount() * lot), IFluidHandler.FluidAction.EXECUTE);
            helper.assertValueEqual(took, ingredient.amount() * lot, holder.id() + ": the input tank takes the "
                    + BuiltInRegistries.FLUID.getKey(fluid));
        }
        return lot;
    }

    // ------------------------------------------------------------------ asked what it drops

    /**
     * Many roll what a block drops and leave it standing: a machine that asks whether that would fit, {@code /loot ... mine}. Asked
     * twice in the middle of a lot, every plant goes on and brings out all its lot makes, and its input hatches hold what they
     * held. Until 2026-12-30 the question called the lot off: the charge went, the FE was spent and nothing came.
     */
    @GameTest(template = FIELD, timeoutTicks = 1500)
    public static void askingWhatAPlantDropsTakesNothingFromItsLot(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, MIN_STOP);
            BlockPos controller = MultiblockRigs.plantController(CORNER, kind, MIN_STOP);
            MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, MIN_STOP);
            Map<String, Integer> owed = new HashMap<>();
            sequence.thenExecuteAfter(1, () -> rig.place().run())
                    .thenWaitUntil(() -> {
                        ChemicalPlantBlockEntity plant = at(helper, controller);
                        plant.energyStorage().setEnergy(plant.energyStorage().capacity());
                        if (plant.isFormed() && plant.lot() == 0) {
                            rig.upkeep().run();
                        }
                        helper.assertTrue(plant.lot() > 0, kind + ": it starts a lot");
                    })
                    .thenExecuteAfter(2, () -> {
                        ChemicalPlantBlockEntity plant = at(helper, controller);
                        helper.assertTrue(plant.lot() > 0 && plant.progressFraction() < 1, "the rig: " + kind + " is in the middle of a lot");
                        owed.putAll(owed(helper, plant));
                        helper.assertTrue(!owed.isEmpty(), "the rig: the lot of " + kind + " makes something");
                        Map<String, Integer> held = held(helper, hatches.itemIn(), hatches.fluidIn());
                        for (int time = 0; time < 2; time++) {
                            List<ItemStack> drops = Block.getDrops(plant.getBlockState(), helper.getLevel(), helper.absolutePos(controller), plant);
                            helper.assertTrue(drops.stream().anyMatch(drop -> drop.is(plant.getBlockState().getBlock().asItem())),
                                    "the rig: " + kind + " would drop itself, not " + drops);
                        }
                        helper.assertValueEqual(held(helper, hatches.itemIn(), hatches.fluidIn()), held,
                                kind + ", asked twice what it would drop: what its input hatches hold");
                        // The rest of the lot in one step: the wait for it is no part of this.
                        CompoundTag saved = plant.saveWithoutMetadata(helper.getLevel().registryAccess());
                        helper.assertTrue(saved.contains("Progress"), "the rig: the work is saved under another name");
                        saved.putInt("Progress", MachineBlockEntity.WHOLE_OPERATION - 1);
                        plant.loadWithComponents(saved, helper.getLevel().registryAccess());
                        plant.energyStorage().setEnergy(plant.energyStorage().capacity());
                        EnergyBalanceTests.underWay(helper, plant);
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertValueEqual(held(helper, hatches.itemOut(), hatches.fluidOut()), owed,
                                kind + ", asked twice in the middle of its lot what it would drop: what the lot brought out");
                        BlockPos.betweenClosed(CORNER, CORNER.offset(MultiblockRigs.plantSide(kind, MIN_STOP) - 1,
                                MultiblockRigs.plantTall(kind, MIN_STOP) - 1, MultiblockRigs.plantDeep(kind, MIN_STOP) - 1))
                                .forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    });
        }
        sequence.thenSucceed();
    }

    /** What a plant's running lot will bring out, out of its own save: counts and millibuckets by id. */
    private static Map<String, Integer> owed(GameTestHelper helper, ChemicalPlantBlockEntity plant) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = plant.saveWithoutMetadata(registries);
        helper.assertTrue(saved.contains("Pending") && saved.contains("PendingFluids"), "the rig: a lot is saved under other names");
        Map<String, Integer> owed = new HashMap<>();
        OversizedStacks.readAll(saved.getList("Pending", Tag.TAG_COMPOUND), registries, stack ->
                owed.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum));
        for (Tag fluid : saved.getList("PendingFluids", Tag.TAG_COMPOUND)) {
            FluidStack.parse(registries, fluid).ifPresent(stack ->
                    owed.merge(BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString(), stack.getAmount(), Integer::sum));
        }
        return owed;
    }

    /** What an item hatch and a fluid hatch hold between them, the same way; a plant has no hatch where the place is null. */
    private static Map<String, Integer> held(GameTestHelper helper, @Nullable BlockPos items, @Nullable BlockPos fluid) {
        Map<String, Integer> held = new HashMap<>();
        ServerLevel level = helper.getLevel();
        if (items != null && level.getBlockEntity(helper.absolutePos(items)) instanceof HatchBlockEntity hatch) {
            for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                ItemStack stack = hatch.items().getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
                }
            }
        }
        if (fluid != null && level.getBlockEntity(helper.absolutePos(fluid)) instanceof HatchBlockEntity hatch && !hatch.tank().isEmpty()) {
            held.merge(BuiltInRegistries.FLUID.getKey(hatch.tank().getFluid().getFluid()).toString(), hatch.tank().getFluidAmount(), Integer::sum);
        }
        return held;
    }

    /**
     * A Refinery taken down by hand and by the world, in the middle of its lot and with the lot done and waiting, its hatch with
     * room for some of what is in hand and not for all of it: hatch and controller hold the whole between them, once.
     */
    @GameTest(template = FIELD, timeoutTicks = 300)
    public static void whatALotHoldsIsThereOnceHoweverItsPlantComesDown(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    for (int index = 0; index < 4; index++) {
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(slot(index), REFINING, MIN_STOP);
                        MultiblockRigs.buildRefinery(helper, slot(index), MIN_STOP, pos -> true);
                        helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                        helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                        helper.setBlock(hatches.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                    }
                })
                .thenExecuteAfter(2, () -> {
                    for (int index = 0; index < 4; index++) {
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(slot(index), REFINING, MIN_STOP);
                        at(helper, MultiblockRigs.plantController(slot(index), REFINING, MIN_STOP)).energyStorage().setEnergy(0);
                        put(helper, hatches.itemIn(), Items.SUGAR, 4);
                        tank(helper, hatches.fluidIn()).fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE);
                    }
                })
                .thenExecuteAfter(25, () -> {
                    for (int index = 0; index < 4; index++) {
                        boolean byHand = index % 2 == 0;
                        boolean done = index >= 2;
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(slot(index), REFINING, MIN_STOP);
                        BlockPos controller = MultiblockRigs.plantController(slot(index), REFINING, MIN_STOP);
                        ChemicalPlantBlockEntity plant = at(helper, controller);
                        helper.assertValueEqual(plant.lot(), 4, "the rig: the lot of four is taken");
                        BlockPos into = done ? hatches.fluidOut() : hatches.fluidIn();
                        if (done) {
                            // Done and never delivered: what a full hatch makes of it.
                            CompoundTag saved = plant.saveWithoutMetadata(helper.getLevel().registryAccess());
                            saved.putInt("Progress", MachineBlockEntity.WHOLE_OPERATION);
                            plant.loadWithComponents(saved, helper.getLevel().registryAccess());
                        }
                        tank(helper, into).setFluid(new FluidStack(done ? ethanol : Fluids.WATER, HATCH_TANK - 200));
                        if (byHand) {
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                            player.gameMode.destroyBlock(helper.absolutePos(controller));
                        } else {
                            helper.getLevel().destroyBlock(helper.absolutePos(controller), true);
                        }
                    }
                });
        sequence.thenExecuteAfter(1, () -> {
                    for (int index = 0; index < 4; index++) {
                        boolean done = index >= 2;
                        String how = (done ? "a finished lot" : "a lot half done") + (index % 2 == 0 ? ", broken by hand" : ", broken by the world");
                        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(slot(index), REFINING, MIN_STOP);
                        BlockPos controller = MultiblockRigs.plantController(slot(index), REFINING, MIN_STOP);
                        int inTheItem = 0;
                        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, controller, 2)) {
                            for (SimpleFluidContent fluid : entity.getItem().getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of())) {
                                helper.assertTrue(fluid.is(done ? ethanol : Fluids.WATER), how + ": the controller carries " + fluid.getFluid());
                                inTheItem += fluid.getAmount();
                            }
                        }
                        int inTheHatch = tank(helper, done ? hatches.fluidOut() : hatches.fluidIn()).getFluidAmount();
                        // Four operations: 250 mB of water in, 125 mB of ethanol out.
                        int whole = done ? 500 : 1_000;
                        helper.assertValueEqual(inTheHatch + inTheItem, HATCH_TANK - 200 + whole, how
                                + ": millibuckets in its hatch (" + inTheHatch + ") and on the controller (" + inTheItem + ")");
                        helper.assertValueEqual(dropped(helper, controller, Items.SUGAR), done ? 0 : 4, how + ": the sugar on the floor");
                    }
                })
                .thenSucceed();
    }

    /** The room every test here builds in, as large as the largest Refinery. */
    private static void clear(GameTestHelper helper) {
        int across = MultiblockRigs.plantSide(REFINING, MAX_STOP);
        int tall = MultiblockRigs.plantTall(REFINING, MAX_STOP);
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(across - 1, tall - 1, across - 1))) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    private static ChemicalPlantBlockEntity plant(GameTestHelper helper, ChemicalRecipe.Kind kind, int stop) {
        return at(helper, MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(kind, stop)));
    }

    private static ChemicalPlantBlockEntity at(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof ChemicalPlantBlockEntity plant) {
            return plant;
        }
        throw new GameTestAssertException("no chemical plant at " + pos);
    }

    /** The source of the first fluid an ingredient takes: a tag of water names flowing water too. */
    private static Fluid source(SizedFluidIngredient ingredient) {
        for (FluidStack option : ingredient.getFluids()) {
            if (option.getFluid().isSource(option.getFluid().defaultFluidState())) {
                return option.getFluid();
            }
        }
        throw new GameTestAssertException("no source fluid in " + List.of(ingredient.getFluids()));
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity entity) {
            return entity;
        }
        throw new GameTestAssertException("no hatch at " + pos);
    }

    private static net.neoforged.neoforge.fluids.capability.templates.FluidTank tank(GameTestHelper helper, BlockPos pos) {
        return hatch(helper, pos).tank();
    }

    private static void put(GameTestHelper helper, BlockPos pos, Item item, int count) {
        IItemHandler slots = hatch(helper, pos).items();
        ItemStack left = new ItemStack(item, count);
        for (int slot = 0; slot < slots.getSlots() && !left.isEmpty(); slot++) {
            left = slots.insertItem(slot, left, false);
        }
        helper.assertTrue(left.isEmpty(), "the hatch takes " + count + " " + item);
    }

    private static int count(GameTestHelper helper, BlockPos pos, Item item) {
        IItemHandler slots = hatch(helper, pos).items();
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (slots.getStackInSlot(slot).is(item)) {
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

    /** The water of a lot in hand went with the controller a command moved, and into the hatch it had come from as well. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aLotsFluidIsThereOnceAfterACommandMovedTheController(GameTestHelper helper) {
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, REFINING, MIN_STOP);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, MultiblockRigs.plantSide(REFINING, MIN_STOP));
        BlockPos copy = new BlockPos(1, 20, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    clear(helper);
                    MultiblockRigs.buildRefinery(helper, CORNER, MIN_STOP, pos -> true);
                    helper.setBlock(hatches.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.setBlock(hatches.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    plant(helper, REFINING, MIN_STOP).energyStorage().setEnergy(0);
                    put(helper, hatches.itemIn(), Items.SUGAR, 5);
                    tank(helper, hatches.fluidIn()).fill(new FluidStack(Fluids.WATER, 1_250), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(plant(helper, REFINING, MIN_STOP).lot(), 5, "the rig: the lot it took");
                    String from = BlocksOthersMoveTests.at(helper, controller);
                    BlocksOthersMoveTests.command(helper, "clone " + from + " " + from + " " + BlocksOthersMoveTests.at(helper, copy) + " replace move");
                    helper.assertBlockPresent(Blocks.AIR, controller);
                    ChemicalPlantBlockEntity moved = helper.getBlockEntity(copy);
                    helper.assertValueEqual(moved.fluidsLeavingWithTheBlock().stream().mapToInt(FluidStack::getAmount).sum(), 1_250, "water in the one that was moved");
                    helper.assertValueEqual(tank(helper, hatches.fluidIn()).getFluidAmount(), 0, "water in the hatch it had come from");
                    helper.assertValueEqual(dropped(helper, controller, Items.SUGAR), 0, "sugar on the floor");
                })
                .thenSucceed();
    }
}
