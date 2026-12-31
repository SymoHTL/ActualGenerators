package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.HatchRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * What a multiblock owes its player where it was found to fall short in the hunt of 2026-12-30: a hatch that is fuller than its
 * size, a product no hatch has a place for, a wall changed under a hatch that reports, a wall over the edge of what is loaded, a
 * pack's block or recipe nobody here thought of, and a lot whose mod is gone.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BoxHardeningTests {
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";
    private static final String EMPTY = "empty";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int STOP = ChemicalPlantBlockEntity.MIN_STOP;
    private static final ChemicalRecipe.Kind REFINING = ChemicalRecipe.Kind.REFINING;
    /** An item of a mod that was taken out of the pack: a save still names it. */
    private static final String GONE = "a_mod_that_is_gone:thing";

    private BoxHardeningTests() {
    }

    // ------------------------------------------------------------------ room for what a lot makes

    /**
     * A tank that holds more than its size (a smaller number in the config, a hatch of a better grade swapped for this one) has no
     * room. It had less than none, and what it was short of was taken off the empty hatch beside it.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aHatchFullerThanItsSizeTakesNoRoomFromTheOneBesideIt(GameTestHelper helper) {
        MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(CORNER, REFINING, STOP);
        Fluid ethanol = ModFluids.ETHANOL.source().get();
        int over = 15_900;
        helper.startSequence()
                .thenExecute(() -> {
                    refinery(helper, CORNER);
                    helper.setBlock(doors.secondFluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                    hatch(helper, doors.fluidOut()).tank().setFluid(new FluidStack(ethanol, over));
                    helper.assertTrue(over > hatch(helper, doors.fluidOut()).tank().getCapacity(), "the rig: the tank is fuller than its size");
                })
                .thenExecuteAfter(2, () -> sugarAndWater(helper, doors))
                .thenExecuteAfter(25, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, CORNER, REFINING);
                    helper.assertTrue(plant.lot() > 0, "one output hatch is fuller than its size and the other is empty: no lot starts, and the Refinery says " + plant.halt());
                    finish(helper, plant);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertValueEqual(hatch(helper, doors.secondFluidOut()).tank().getFluidAmount(), 500, "millibuckets of ethanol in the empty hatch");
                    helper.assertValueEqual(hatch(helper, doors.fluidOut()).tank().getFluidAmount(), over, "and in the one that was too full before");
                })
                .thenSucceed();
    }

    /**
     * Ethanol with something written on it is another fluid to a tank: the plant counted its room, took the sugar and the water,
     * and stood with ethanol no hatch would ever take.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aFluidWithSomethingOnItIsNoRoomForThePlainOne(GameTestHelper helper) {
        MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(CORNER, REFINING, STOP);
        helper.startSequence()
                .thenExecute(() -> {
                    refinery(helper, CORNER);
                    FluidStack named = new FluidStack(ModFluids.ETHANOL.source().get(), 100);
                    named.set(DataComponents.CUSTOM_NAME, Component.literal("vintage"));
                    hatch(helper, doors.fluidOut()).tank().setFluid(named);
                })
                .thenExecuteAfter(2, () -> sugarAndWater(helper, doors))
                .thenExecuteAfter(25, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, CORNER, REFINING);
                    helper.assertValueEqual(plant.lot(), 0, "operations begun though the only output hatch holds ethanol of another kind");
                    helper.assertValueEqual(WorldMachineRigs.count(hatch(helper, doors.itemIn()).items(), Items.SUGAR), 4, "sugar in the input hatch");
                    helper.assertValueEqual(hatch(helper, doors.fluidIn()).tank().getFluidAmount(), 1_000, "millibuckets of water in the input hatch");
                    helper.assertValueEqual(plant.halt(), Halt.NO_ROOM, "why it stands still");
                    hatch(helper, doors.fluidOut()).tank().setFluid(FluidStack.EMPTY);
                })
                .thenExecuteAfter(25, () -> helper.assertTrue(plant(helper, CORNER, REFINING).lot() > 0, "the rig: it starts once the hatch is empty"))
                .thenSucceed();
    }

    /**
     * The bucket a fuel leaves behind lies in the last slot the output hatch had: the ingot of that lot had none, and the furnace
     * took the dust and stood with it. The fire it lit is not lost: the lot starts on it once there is room.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, batch = "burns_a_bucketful")
    public static void aFuelsBucketInTheLastSlotKeepsTheChargeInItsHatch(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos in = CORNER.offset(0, 1, 1);
        BlockPos out = CORNER.offset(2, 1, 1);
        Runnable back = withTag(BuiltInRegistries.ITEM, ModTags.Items.BLAST_FUEL, false, Items.LAVA_BUCKET.builtInRegistryHolder());
        int[] seen = new int[4];
        helper.startSequence()
                .thenExecute(() -> crudeFurnace(helper, CORNER, 3))
                .thenExecuteAfter(2, () -> {
                    fillAllBut(hatch(helper, out).items(), 1);
                    put(hatch(helper, in).items(), new ItemStack(Items.LAVA_BUCKET), new ItemStack(ModItems.IRON_DUST.get(), 2), new ItemStack(ModItems.CALCITE_BLEND.get()));
                })
                .thenExecuteAfter(25, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = EnergyBalanceTests.at(helper, controller, CrudeBlastFurnaceBlockEntity.class);
                    seen[0] = WorldMachineRigs.count(hatch(helper, out).items(), Items.BUCKET);
                    seen[1] = WorldMachineRigs.count(hatch(helper, in).items(), ModItems.IRON_DUST.get());
                    seen[2] = furnace.fuelPool();
                    IItemHandler products = hatch(helper, out).items();
                    for (int slot = 0; slot < products.getSlots(); slot++) {
                        if (products.getStackInSlot(slot).is(Items.BUCKET)) {
                            products.extractItem(slot, 1, false);
                        }
                    }
                })
                .thenExecuteAfter(25, () -> {
                    seen[3] = EnergyBalanceTests.at(helper, controller, CrudeBlastFurnaceBlockEntity.class).duration();
                    back.run();
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(seen[0], 1, "the rig: the fuel's empty bucket is in the last slot");
                    helper.assertValueEqual(seen[1], 2, "iron dust in the input hatch while the output hatch has no room for steel");
                    helper.assertTrue(seen[2] > 0, "the fire of the bucket that was burnt is gone");
                    helper.assertTrue(seen[3] > 0, "once the bucket is taken out the lot does not start on the fire that is left");
                })
                .thenSucceed();
    }

    /**
     * What a recipe's ingredients leave behind needs a place as its results do: a bottle, a bucket. Without one the lot was taken,
     * worked to its end and stood there with the bottle for good.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, batch = "recipes_that_leave_something")
    public static void aLotWaitsForRoomForWhatItsIngredientsLeaveBehind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager real = level.getRecipeManager();
        BlockPos plantAt = CORNER;
        BlockPos furnaceAt = CORNER.offset(10, 0, 0);
        BlockPos crudeAt = CORNER.offset(10, 0, 10);
        MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(plantAt, ChemicalRecipe.Kind.REACTING, STOP);
        BlockPos[] ins = {doors.itemIn(), MultiblockRigs.furnaceInlet(furnaceAt, 1), crudeAt.offset(0, 1, 1)};
        BlockPos[] outs = {doors.itemOut(), MultiblockRigs.furnaceOutlet(furnaceAt, 1), crudeAt.offset(2, 1, 1)};
        Item[] taken = {Items.HONEY_BOTTLE, Items.WATER_BUCKET, Items.WATER_BUCKET};
        String[] names = {"a Chemical Reactor without an item output hatch", "an Electric Blast Furnace with one slot free", "a Crude Blast Furnace with one slot free"};
        List<String> took = new ArrayList<>();
        List<String> never = new ArrayList<>();
        withRecipes(level, new ChemicalRecipe(ChemicalRecipe.Kind.REACTING, List.of(new SizedIngredient(Ingredient.of(Items.HONEY_BOTTLE), 1)),
                        List.of(), List.of(), List.of(new FluidStack(ModFluids.ETHANOL.source().get(), 100)), 10),
                new BlastSmeltingRecipe(List.of(new SizedIngredient(Ingredient.of(Items.WATER_BUCKET), 1)), List.of(), List.of(new ItemStack(Items.ICE)), List.of(), 10, 0));
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildReactor(helper, plantAt, STOP, pos -> true);
                    helper.setBlock(doors.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(doors.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
                    MultiblockRigs.buildElectricFurnace(helper, furnaceAt, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(ins[1], ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outs[1], ModBlocks.ITEM_OUTPUT_HATCH.get());
                    crudeFurnace(helper, crudeAt, 3);
                })
                .thenExecuteAfter(2, () -> {
                    for (int index = 1; index < 3; index++) {
                        fillAllBut(hatch(helper, outs[index]).items(), 1);
                    }
                    for (int index = 0; index < 3; index++) {
                        put(hatch(helper, ins[index]).items(), new ItemStack(taken[index]));
                    }
                    put(hatch(helper, ins[2]).items(), new ItemStack(Items.COAL));
                    for (BlockPos at : List.of(MultiblockRigs.plantController(plantAt, ChemicalRecipe.Kind.REACTING, STOP), MultiblockRigs.controllerPos(furnaceAt, 3))) {
                        MachineBlockEntity machine = EnergyBalanceTests.at(helper, at, MachineBlockEntity.class);
                        machine.energyStorage().setEnergy(machine.energyStorage().capacity());
                    }
                })
                .thenExecuteAfter(30, () -> {
                    for (int index = 0; index < 3; index++) {
                        if (WorldMachineRigs.count(hatch(helper, ins[index]).items(), taken[index]) != 1) {
                            took.add(names[index]);
                        }
                    }
                    helper.setBlock(outs[0], ModBlocks.ITEM_OUTPUT_HATCH.get());
                    for (int index = 1; index < 3; index++) {
                        hatch(helper, outs[index]).items().setStackInSlot(0, ItemStack.EMPTY);
                    }
                })
                .thenExecuteAfter(50, () -> {
                    for (int index = 0; index < 3; index++) {
                        Item left = index == 0 ? Items.GLASS_BOTTLE : Items.BUCKET;
                        if (WorldMachineRigs.count(hatch(helper, outs[index]).items(), left) != 1) {
                            never.add(names[index]);
                        }
                    }
                    Reload.swap(level.getServer(), real);
                })
                .thenExecute(() -> helper.assertTrue(took.isEmpty(), "began a lot with no place for the empty bottle or bucket it leaves: " + took))
                .thenExecuteAfter(1, () -> helper.assertTrue(never.isEmpty(), "the rig: with the place it needs, none came out of " + never))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a neighbour that takes the box away

    /**
     * A neighbour may do anything while it is offered something, breaking the controller that offers it too. A lot of two fluids
     * was let go of whole before the first was handed on: the second was in nobody's hands then.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aNeighbourThatBreaksThePlantWhileItIsHandedAFluidCostsNone(GameTestHelper helper) {
        BlockPos corner = new BlockPos(4, 1, 4);
        MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(corner, REFINING, STOP);
        BlockPos controller = MultiblockRigs.plantController(corner, REFINING, STOP);
        BlockPos beside = doors.fluidOut().east();
        ForeignInventories.Tanks theirs = new ForeignInventories.Tanks(16_000, FluidStack.EMPTY, FluidStack.EMPTY);
        boolean[] broke = new boolean[1];
        Map<String, Long> owed = new HashMap<>();
        helper.startSequence()
                .thenExecute(() -> {
                    refinery(helper, corner);
                    ForeignInventories.install(helper, beside, theirs);
                    hatch(helper, doors.fluidOut()).setAuto(true);
                })
                .thenExecuteAfter(2, () -> hatch(helper, doors.fluidIn()).tank().setFluid(new FluidStack(ModFluids.ETHANOL.source().get(), 1_000)))
                .thenExecuteAfter(25, () -> {
                    ChemicalPlantBlockEntity plant = plant(helper, corner, REFINING);
                    helper.assertTrue(plant.lot() > 0, "the rig: a lot of ethylene is under way, and the Refinery says " + plant.halt());
                    owed.putAll(saved(helper, plant, "Pending", "PendingFluids"));
                    helper.assertValueEqual(owed.size(), 2, "the rig: fluids the lot makes, of " + owed);
                    theirs.whenOffered = () -> {
                        if (!broke[0]) {
                            broke[0] = true;
                            helper.getLevel().destroyBlock(helper.absolutePos(controller), true);
                        }
                    };
                    finish(helper, plant);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(broke[0], "the rig: the neighbour was offered something and broke the controller");
                    Map<String, Long> there = allThatIsThere(helper, corner, far(corner, REFINING), false);
                    for (int tank = 0; tank < theirs.getTanks(); tank++) {
                        add(there, theirs.getFluidInTank(tank));
                    }
                    there.keySet().retainAll(owed.keySet());
                    helper.assertValueEqual(there, new TreeMap<>(owed), "what a lot of two fluids made, its controller broken by the neighbour that took the first");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ its walls

    /**
     * A hatch that says the box stands goes on saying so while one block of another wall is exchanged and the box stands again on
     * the same tick. It went out and on: a copper bulb beside it flipped, a counter counted.
     */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aReportingHatchDoesNotBlinkWhenAnotherBlockOfTheWallIsExchanged(GameTestHelper helper) {
        BlockPos corner = new BlockPos(4, 1, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        BlockPos reports = corner.offset(0, 3, 1);
        BlockPos bulb = reports.west();
        boolean[] lit = new boolean[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> true);
                    helper.setBlock(reports, ModBlocks.REDSTONE_HATCH.get());
                    helper.setBlock(bulb, Blocks.COPPER_BULB);
                })
                .thenExecuteAfter(3, () -> hatch(helper, reports).setMode(HatchSignal.FORMED))
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(box(helper, controller).isFormed() && hatch(helper, reports).emitted() == 15, "the rig: it stands and the hatch says so");
                    helper.assertTrue(helper.getBlockState(bulb).getValue(CopperBulbBlock.POWERED), "the rig: the bulb hears the hatch");
                    lit[0] = helper.getBlockState(bulb).getValue(CopperBulbBlock.LIT);
                    helper.setBlock(corner.offset(2, 3, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(box(helper, controller).isFormed() && box(helper, controller).structure().hatches().size() == 2, "the rig: it stands with the new hatch");
                    helper.assertValueEqual(helper.getBlockState(bulb).getValue(CopperBulbBlock.LIT), lit[0],
                            "whether the bulb beside the hatch that reports the box is lit, one block of another wall exchanged");
                    helper.assertValueEqual(hatch(helper, reports).emitted(), 15, "the signal of that hatch");
                })
                .thenSucceed();
    }

    private static final int UNHEARD = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /**
     * Two boxes share a wall over the edge of what is loaded. The hatch in it works for the one whose chunk has gone: the other
     * took it whenever it looked, and whichever chunk came back first decided whose it was.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aHatchInASharedWallStaysWithTheBoxWhoseChunkIsAway(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -74_500, -71_100);
        BlockPos large = chunk.of(1, 100, 4);
        BlockPos largeAt = MultiblockRigs.controllerPos(large, 5);
        BlockPos smallAt = chunk.of(-1, 101, 6);
        BlockPos shared = smallAt.offset(2, 2, 0);
        Block furnace = ModBlocks.ANNIHILATION_FURNACE.get();
        MultiblockControllerBlockEntity[] here = new MultiblockControllerBlockEntity[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && isThere(helper, smallAt), "both chunks are there"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(smallAt.north(), smallAt.offset(2, 6, 1)).forEach(pos -> helper.setBlock(pos, MultiblockRigs.shellOf(furnace)));
                    BlockPos.betweenClosed(smallAt.offset(1, 1, 0), smallAt.offset(1, 5, 0)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.setBlock(shared, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                    helper.setBlock(smallAt, furnace.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.WEST));
                })
                .thenWaitUntil(() -> helper.assertTrue(box(helper, smallAt).hatchEnergyBonus() > 0, "the rig: the small box stands and has the hatch"))
                .thenExecute(() -> MultiblockRigs.buildBox(helper, large, furnace, 5, 7, 5, pos -> !pos.equals(shared)))
                .thenWaitUntil(() -> helper.assertTrue(box(helper, largeAt).isFormed(), "the rig: the large box stands"))
                .thenExecute(() -> {
                    here[0] = box(helper, largeAt);
                    helper.assertValueEqual(here[0].takenHatches(), 1, "the rig: hatches of the large box that work for the small one");
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !isThere(helper, smallAt), "the small box's controller is away"))
                .thenExecute(() -> {
                    here[0].requestRevalidation();
                    here[0].serverTick(helper.getLevel(), here[0].getBlockPos(), here[0].getBlockState());
                    helper.assertTrue(here[0].isFormed(), "the rig: the large box looked and stands");
                    helper.assertValueEqual(here[0].hatchEnergyBonus(), 0L, "FE lent to the large box by a hatch that works for the small one, whose chunk is away");
                    helper.assertValueEqual(here[0].takenHatches(), 1, "hatches the large box says are its neighbour's");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(isThere(helper, smallAt), "the small box's chunk is back"))
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(box(helper, smallAt).hatchEnergyBonus() > 0, "the small box lost its hatch while its chunk was away");
                    helper.assertValueEqual(box(helper, largeAt).hatchEnergyBonus(), 0L, "FE the hatch lends the large box too");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /**
     * And where the chunk a hatch waits for comes in without the controller it names, the box that waited takes the hatch: it is
     * told of that chunk, though no block of its own is in it.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aHatchWhoseControllerIsGoneGoesToTheBoxThatWaited(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -74_500, -71_300);
        BlockPos corner = chunk.of(1, 100, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 5);
        BlockPos shared = corner.offset(0, 3, 2);
        BlockPos gone = chunk.at(-1, 101, 6);
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    helper.setBlock(shared, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                    Saves.reload(helper, shared, tag -> tag.putLong("Controller", gone.asLong()));
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(), 5, 7, 5, pos -> !pos.equals(shared));
                })
                // A block entity laid now is one of the level's from the next tick on, and looks at its box then anyway.
                .thenExecuteAfter(3, () -> {
                    MultiblockControllerBlockEntity box = box(helper, controller);
                    box.requestRevalidation();
                    // More than once: its own walls, changing their look as it forms, make it look again.
                    for (int tick = 0; tick < 5; tick++) {
                        box.serverTick(helper.getLevel(), box.getBlockPos(), box.getBlockState());
                    }
                    helper.assertTrue(!isThere(helper, chunk.of(-1, 101, 6)), "looking at the hatch loaded the chunk of the controller it names");
                    helper.assertTrue(box.isFormed(), "the rig: the box stands");
                    helper.assertValueEqual(box.takenHatches(), 1, "hatches it leaves to a controller whose chunk is not there");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(isThere(helper, chunk.of(-1, 101, 6)), "the chunk the hatch names is there"))
                .thenExecuteAfter(40, () -> {
                    MultiblockControllerBlockEntity box = box(helper, controller);
                    helper.assertValueEqual(box.takenHatches(), 0, "hatches it still leaves to a controller that is gone");
                    helper.assertTrue(box.hatchEnergyBonus() > 0, "and the hatch lends it nothing");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /**
     * What a ring's hatches pull goes by the beam it has now: the same controller in a ring that got faster, by a Resize or by the
     * config, takes what it reaches since.
     */
    @GameTest(template = FIELD, timeoutTicks = 100, batch = "a_ring_that_gets_faster")
    public static void aRingThatGetsFasterPullsForTheBeamItHasNow(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.COLLIDING;
        BlockPos controller = MultiblockRigs.plantController(CORNER, kind, STOP);
        List<? extends Number> before = ServerConfig.COLLIDER_BEAM_TOPS.get();
        boolean[] takes = new boolean[2];
        helper.startSequence()
                .thenExecute(() -> EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, STOP).place().run())
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(box(helper, controller).isFormed(), "the rig: the ring stands");
                    ItemStack shard = new ItemStack(Items.ECHO_SHARD);
                    takes[0] = box(helper, controller).hatchIntake(helper.getLevel()).takes(shard);
                    try {
                        ServerConfig.COLLIDER_BEAM_TOPS.set(java.util.Collections.nCopies(before.size(), before.getLast()));
                        ServerConfig.invalidate();
                        takes[1] = box(helper, controller).hatchIntake(helper.getLevel()).takes(shard);
                    } finally {
                        ServerConfig.COLLIDER_BEAM_TOPS.set(before);
                        ServerConfig.invalidate();
                    }
                    helper.assertTrue(!takes[0], "the hatch of the smallest ring takes an echo shard, which no recipe it reaches is made of");
                    helper.assertTrue(takes[1], "the hatch of a ring that has become as fast as the largest does not take an echo shard");
                })
                .thenSucceed();
    }

    /** Two hatches with the largest buffer a config allows lend as much as a buffer holds. Added up they were less than nothing. */
    @GameTest(template = FIELD, timeoutTicks = 100, batch = "hatches_of_the_largest_buffer")
    public static void whatTwoHatchesLendIsNeverLessThanWhatOneDoes(GameTestHelper helper) {
        BlockPos corner = new BlockPos(4, 1, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        List<? extends Number> before = ServerConfig.HATCH_ENERGY_CAPACITY.get();
        long[] seen = new long[2];
        ServerConfig.HATCH_ENERGY_CAPACITY.set(List.of(0L, 0L, 0L, 0L, 0L, Long.MAX_VALUE));
        ServerConfig.invalidate();
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> true);
                    for (int x : new int[] {0, 2}) {
                        helper.setBlock(corner.offset(x, 3, 1), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.ULTIMATE).get());
                    }
                })
                .thenExecuteAfter(5, () -> {
                    seen[0] = box(helper, controller).hatchEnergyBonus();
                    seen[1] = box(helper, controller).energyStorage().capacity();
                    ServerConfig.HATCH_ENERGY_CAPACITY.set(before);
                    ServerConfig.invalidate();
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(seen[0], Long.MAX_VALUE, "FE two hatches of the largest buffer lend");
                    helper.assertValueEqual(seen[1], Long.MAX_VALUE, "FE the box's buffer holds with them");
                })
                .thenSucceed();
    }

    /** A block a pack put into the coils' tag builds a furnace, so it heats one: as well as the first grade does. */
    @GameTest(template = FIELD, timeoutTicks = 100, batch = "a_packs_coil")
    public static void aCoilAPackPutIntoTheTagHeats(GameTestHelper helper) {
        BlockPos mixed = CORNER.offset(6, 0, 0);
        Runnable back = withTag(BuiltInRegistries.BLOCK, ModTags.Blocks.HEATING_COILS, true, Blocks.COPPER_BLOCK.builtInRegistryHolder());
        int[] heat = new int[2];
        boolean[] stands = new boolean[2];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, Blocks.COPPER_BLOCK, pos -> true);
                    MultiblockRigs.buildElectricFurnace(helper, mixed, 1, ModBlocks.CONSTANTAN_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(mixed.offset(0, 2, 0), Blocks.COPPER_BLOCK);
                })
                .thenExecuteAfter(5, () -> {
                    for (int index = 0; index < 2; index++) {
                        ElectricBlastFurnaceBlockEntity furnace = EnergyBalanceTests.at(helper, MultiblockRigs.controllerPos(index == 0 ? CORNER : mixed, 3), ElectricBlastFurnaceBlockEntity.class);
                        stands[index] = furnace.isFormed();
                        heat[index] = furnace.heat();
                    }
                    back.run();
                })
                .thenExecute(() -> {
                    int first = ModBlocks.COPPER_HEATING_COIL.get().heat();
                    helper.assertTrue(stands[0] && stands[1], "the rig: a furnace with the pack's coils stands");
                    helper.assertTrue(first < ModBlocks.CONSTANTAN_HEATING_COIL.get().heat(), "the rig: constantan is the better grade");
                    helper.assertValueEqual(heat[0], first, "the heat of a furnace whose coils are all a pack's");
                    helper.assertValueEqual(heat[1], first, "the heat of a furnace with one of them among constantan");
                })
                .thenSucceed();
    }

    /** What a hatch carries goes over to what it is made into wherever in the grid it lies: an empty one before it took its place. */
    @GameTest(template = PLATFORM)
    public static void theHatchThatCarriesSomethingNeedNotBeTheFirstInTheGrid(GameTestHelper helper) {
        ItemStack empty = new ItemStack(ModBlocks.ENERGY_OUTPUT_HATCH.get());
        ItemStack filled = empty.copy();
        filled.set(DataComponents.CUSTOM_NAME, Component.literal("carries"));
        NonNullList<Ingredient> two = NonNullList.withSize(2, Ingredient.of(empty));
        List<String> lost = new ArrayList<>();
        for (int full = 0; full < 2; full++) {
            CraftingInput input = CraftingInput.of(2, 1, full == 0 ? List.of(filled, empty) : List.of(empty, filled));
            for (var recipe : List.of(new HatchRecipe.Shapeless(new ShapelessRecipe("", CraftingBookCategory.MISC, empty.copy(), two)),
                    new HatchRecipe.Shaped(new ShapedRecipe("", CraftingBookCategory.MISC, ShapedRecipePattern.of(Map.of('h', Ingredient.of(empty)), "hh"), empty.copy())))) {
                helper.assertTrue(recipe.matches(input, helper.getLevel()), "the rig: one of the two hatches carries something, and they are made into one");
                if (!filled.getComponentsPatch().equals(recipe.assemble(input, helper.getLevel().registryAccess()).getComponentsPatch())) {
                    lost.add(recipe.getClass().getSimpleName() + " with it in slot " + full);
                }
            }
        }
        helper.assertTrue(lost.isEmpty(), "what the hatch carried is not on the one made of it: " + lost);
        helper.succeed();
    }

    // ------------------------------------------------------------------ Build at the edge of what is loaded

    /** Pressing Build beside a chunk that is not there reads none of it: every controller says the place is too far off. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void buildAtTheEdgeOfWhatIsLoadedLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -74_500, -71_500);
        BlockPos at = chunk.at(14, 100, 8);
        List<String> loading = new ArrayList<>();
        List<String> silent = new ArrayList<>();
        int[] asked = new int[1];
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the chunk is there and the next one is not"))
                .thenExecute(() -> {
                    ServerPlayer player = LogicPadTests.testPlayer(helper);
                    for (Block block : BuiltInRegistries.BLOCK) {
                        if (!(block instanceof MultiblockControllerBlock)) {
                            continue;
                        }
                        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
                        level.setBlock(at, block.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.WEST), UNHEARD);
                        MultiblockControllerBlockEntity controller = box(helper, chunk.of(14, 100, 8));
                        helper.assertTrue(controller.previewBounds()[1].getX() >= chunk.at(16, 0, 0).getX(), "the rig: the box of " + name + " reaches the next chunk");
                        asked[0]++;
                        controller.startBuild(player);
                        List<String> heard = LogicPadTests.heard(player);
                        if (heard.isEmpty() || !heard.getLast().equals("message.actualgenerators.build.notLoaded")) {
                            silent.add(name + " says " + (heard.isEmpty() ? "nothing" : heard.getLast()));
                        }
                        if (chunk.isNextThere()) {
                            loading.add(name);
                            break;
                        }
                    }
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), UNHEARD);
                    chunk.letGo();
                })
                .thenExecute(() -> helper.assertTrue(asked[0] > 0, "the rig: there are controllers to press Build in"))
                // A tick apart: of two that fail on one tick the later is the one that is told.
                .thenExecuteAfter(1, () -> helper.assertTrue(loading.isEmpty(), "Build in this one loaded the chunk beside its own: " + loading))
                .thenExecuteAfter(1, () -> helper.assertTrue(silent.isEmpty(), "Build where a part of the box is not loaded does not say so: " + silent))
                .thenSucceed();
    }

    /** The same of Resize, its question and its answer, and of a build on its way: it goes on once the rest is back. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aResizeAndARunningBuildLoadNothingEither(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -74_500, -71_700);
        BlockPos stands = chunk.of(12, 100, 4);
        BlockPos builds = chunk.of(12, 100, 11);
        Block furnace = ModBlocks.ANNIHILATION_FURNACE.get();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        MultiblockControllerBlockEntity[] box = new MultiblockControllerBlockEntity[2];
        List<String> loading = new ArrayList<>();
        int[] left = new int[2];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(stands.north(), stands.offset(2, 6, 1)).forEach(pos -> helper.setBlock(pos, MultiblockRigs.shellOf(furnace)));
                    BlockPos.betweenClosed(stands.offset(1, 1, 0), stands.offset(1, 5, 0)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    BlockState west = furnace.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.WEST);
                    helper.setBlock(stands, west);
                    helper.setBlock(builds, west);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(builds.offset(-2, 0, 0))));
                    for (int stack = 0; stack < 4; stack++) {
                        player.getInventory().add(new ItemStack(MultiblockRigs.shellOf(furnace), 64));
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(box(helper, stands).isFormed(), "the rig: the one to resize stands"))
                .thenExecute(() -> {
                    box[0] = box(helper, stands);
                    box[1] = box(helper, builds);
                    for (MultiblockControllerBlockEntity one : box) {
                        one.setPreviewSize(Extent.WIDTH, 5);
                        one.setPreviewSize(Extent.HEIGHT, 7);
                        one.setPreviewSize(Extent.DEPTH, 5);
                        helper.assertTrue(one.previewBounds()[1].getX() == chunk.at(16, 0, 0).getX(), "the rig: a box five deep reaches the next chunk");
                    }
                    box[1].startBuild(player);
                    helper.assertTrue(box[1].isBuilding(), "the rig: it builds, and says " + LogicPadTests.heard(player));
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the next chunk is only in memory"))
                .thenExecute(() -> {
                    helper.assertTrue(box[1].isBuilding(), "the rig: it is not done yet");
                    left[0] = box[1].buildLeft();
                    for (int tick = 0; tick < 40; tick++) {
                        box[1].serverTick(level, box[1].getBlockPos(), box[1].getBlockState());
                    }
                    left[1] = box[1].buildLeft();
                    if (chunk.isNextThere()) {
                        loading.add("a build on its way");
                        return;
                    }
                    box[0].planRebuild(player);
                    if (chunk.isNextThere()) {
                        loading.add("the question before a Resize");
                        return;
                    }
                    box[0].startRebuild(player);
                    if (chunk.isNextThere()) {
                        loading.add("a Resize");
                    }
                })
                .thenExecute(() -> helper.assertTrue(loading.isEmpty(), "this loaded the chunk next to its own: " + loading))
                .thenExecuteAfter(1, () -> {
                    helper.assertTrue(LogicPadTests.heard(player).getLast().equals("message.actualgenerators.build.notLoaded"), "a Resize over the edge says " + LogicPadTests.heard(player).getLast());
                    helper.assertTrue(box[0].isFormed() && !box[0].isBuilding(), "a Resize that was refused took something down");
                    helper.assertValueEqual(left[1], left[0], "blocks left to lay while a part of the box is not loaded");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(box(helper, builds).isFormed(), "the build goes on once the chunk is back"))
                .thenExecute(chunk::letGo)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a lot whose mod is gone

    /** A machine that works in lots: its box, what lays it, what fills its hatches, and what a lot of it starts from. */
    private record Station(String name, BlockPos controller, BlockPos to, Runnable place, Runnable charge) {
    }

    /** Every machine that takes its charge first and brings its products last, each from {@link #CORNER}. */
    private static List<Station> stations(GameTestHelper helper) {
        List<Station> stations = new ArrayList<>();
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, STOP);
            stations.add(new Station(kind.name(), MultiblockRigs.plantController(CORNER, kind, STOP), far(CORNER, kind), rig.place(), rig.upkeep()));
        }
        EnergyBalanceTests.Rig furnace = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get());
        stations.add(new Station("the Electric Blast Furnace", MultiblockRigs.controllerPos(CORNER, 3), CORNER.offset(2, 6, 2), furnace.place(), furnace.upkeep()));
        stations.add(new Station("the Crude Blast Furnace", MultiblockRigs.controllerPos(CORNER, 3), CORNER.offset(2, 3, 2), () -> crudeFurnace(helper, CORNER, 4),
                () -> put(hatch(helper, CORNER.offset(0, 1, 1)).items(), new ItemStack(Items.COAL), new ItemStack(ModItems.IRON_DUST.get(), 4), new ItemStack(ModItems.CALCITE_BLEND.get(), 2))));
        return stations;
    }

    /** Lays each station in turn, lets it take a lot, empties its input hatches and hands it to {@code then} with a step after it. */
    private static void eachWithALot(GameTestHelper helper, GameTestSequence sequence, List<Station> stations, Consumer<Station> then, int ticks,
                                     Consumer<Station> after) {
        for (Station station : stations) {
            sequence.thenExecuteAfter(1, () -> {
                        BlockPos.betweenClosed(CORNER, new BlockPos(22, 20, 22)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                        lying(helper, CORNER, new BlockPos(22, 20, 22)).forEach(ItemEntity::discard);
                        station.place().run();
                    })
                    .thenWaitUntil(() -> {
                        MultiblockControllerBlockEntity machine = box(helper, station.controller());
                        machine.energyStorage().setEnergy(machine.energyStorage().capacity());
                        boolean under = !saved(helper, machine, "Pending", "PendingFluids").isEmpty();
                        if (machine.isFormed() && !under) {
                            station.charge().run();
                        }
                        helper.assertTrue(under, "the rig: " + station.name() + " starts a lot");
                    })
                    .thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, station.to())) {
                            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof HatchBlockEntity hatch) {
                                for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                                    hatch.items().setStackInSlot(slot, ItemStack.EMPTY);
                                }
                                hatch.tank().setFluid(FluidStack.EMPTY);
                            }
                        }
                        then.accept(station);
                    })
                    .thenExecuteAfter(ticks, () -> after.accept(station));
        }
        sequence.thenSucceed();
    }

    /**
     * The mod a lot's products came from is taken out of the pack: the lot worked to its end, used up what it had taken and brought
     * nothing. What it took comes back, once, into the hatches or onto the floor.
     */
    @GameTest(template = FIELD, timeoutTicks = 1500)
    public static void aLotWhoseProductsAreGoneGivesBackWhatItTook(GameTestHelper helper) {
        Map<String, Long> took = new TreeMap<>();
        eachWithALot(helper, helper.startSequence(), stations(helper), station -> {
            took.clear();
            took.putAll(allThatIsThere(helper, CORNER, station.to(), true));
            helper.assertTrue(!took.isEmpty(), "the rig: " + station.name() + " took something for its lot");
            Saves.reload(helper, station.controller(), tag -> {
                forget(tag, "Pending", "PendingFluids");
                nearlyDone(tag);
            });
            // What the end of the lot costs and no more: what goes back into the hatches may start another.
            MultiblockControllerBlockEntity machine = box(helper, station.controller());
            machine.energyStorage().setEnergy(Math.min(machine.energyStorage().capacity(), 4L * machine.currentEnergyPerTick(machine.maxBatch())));
        }, 25, station -> {
            helper.assertValueEqual(allThatIsThere(helper, CORNER, station.to(), true), took,
                    station.name() + ": what there is of what its lot took, the mod its products came from gone");
            MultiblockControllerBlockEntity machine = box(helper, station.controller());
            if (saved(helper, machine, "Pending", "PendingFluids").isEmpty()) {
                Map<String, Long> kept = saved(helper, machine, "Charge", "ChargeFluids");
                helper.assertTrue(kept.isEmpty(), station.name() + " keeps for a lot that makes nothing: " + kept);
                helper.assertTrue(machine.progressFraction() == 0, station.name() + " shows " + machine.progressFraction() + " of a lot it does not have");
            }
        });
    }

    /** Taken down early, a lot gives what it took: also when the mod THAT came from is gone, and not its products for no work. */
    @GameTest(template = FIELD, timeoutTicks = 1500)
    public static void aLotWhoseChargeIsGoneIsNotDoneBeforeItsTime(GameTestHelper helper) {
        Map<String, Long> owed = new TreeMap<>();
        eachWithALot(helper, helper.startSequence(), stations(helper), station -> {
            owed.clear();
            owed.putAll(saved(helper, box(helper, station.controller()), "Pending", "PendingFluids"));
            Saves.reload(helper, station.controller(), tag -> forget(tag, "Charge", "ChargeFluids"));
            helper.assertTrue(box(helper, station.controller()).progressFraction() < 0.9, "the rig: " + station.name() + " is not nearly done");
            helper.getLevel().destroyBlock(helper.absolutePos(station.controller()), true);
        }, 2, station -> {
            Map<String, Long> there = allThatIsThere(helper, CORNER, station.to(), false);
            helper.assertTrue(!there.isEmpty(), "the rig: " + station.name() + " drops itself");
            there.keySet().retainAll(owed.keySet());
            helper.assertTrue(there.isEmpty(), station.name() + ", broken at the start of its lot, gives the products: " + there);
        });
    }

    /**
     * What a lot gives back goes with a save of the controller that no longer has it. One that had stood without power marked
     * nothing: the next start of the world handed it all out again.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void whatALotGivesBackIsNotInItsSaveAnyMore(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos in = MultiblockRigs.furnaceInlet(CORNER, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(in, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(MultiblockRigs.furnaceOutlet(CORNER, 1), ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    box(helper, controller).energyStorage().setEnergy(0);
                    put(hatch(helper, in).items(), new ItemStack(ModItems.IRON_DUST.get(), 2), new ItemStack(ModItems.CALCITE_BLEND.get()));
                })
                .thenExecuteAfter(60, () -> {
                    ServerLevel level = helper.getLevel();
                    helper.assertTrue(!saved(helper, box(helper, controller), "Pending").isEmpty() && box(helper, controller).progressFraction() == 0,
                            "the rig: the lot is taken and waits for power, and the furnace says " + box(helper, controller).halt());
                    Saves.reload(helper, controller, tag -> forget(tag, "Pending"));
                    MultiblockControllerBlockEntity furnace = box(helper, controller);
                    var chunk = level.getChunkAt(furnace.getBlockPos());
                    chunk.setUnsaved(false);
                    furnace.serverTick(level, furnace.getBlockPos(), furnace.getBlockState());
                    long back = allThatIsThere(helper, CORNER, CORNER.offset(2, 6, 2), false)
                            .getOrDefault(BuiltInRegistries.ITEM.getKey(ModItems.IRON_DUST.get()).toString(), 0L);
                    helper.assertValueEqual(back, 2L, "the rig: iron dust the furnace has given back");
                    helper.assertTrue(chunk.isUnsaved(), "the furnace has given its charge back, and its chunk is not to be saved: the next start of the world has it twice");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ rigs

    /** The ids of these lists of a save become those of a mod that is not there. */
    private static void forget(CompoundTag saved, String... lists) {
        for (String list : lists) {
            for (Tag entry : saved.getList(list, Tag.TAG_COMPOUND)) {
                CompoundTag stack = (CompoundTag) entry;
                (stack.contains("Item") ? stack.getCompound("Item") : stack).putString("id", GONE);
            }
        }
    }

    /** One tick of work is left of the saved lot. */
    private static void nearlyDone(CompoundTag saved) {
        if (!saved.contains("Progress")) {
            throw new GameTestAssertException("the rig: the work is saved under another name");
        }
        saved.putInt("Progress", (saved.contains("Duration") ? saved.getInt("Duration") : MachineBlockEntity.WHOLE_OPERATION) - 1);
    }

    /** The rest of a lot in one step: the wait for it is no part of these tests. */
    private static void finish(GameTestHelper helper, MachineBlockEntity machine) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = machine.saveWithoutMetadata(registries);
        nearlyDone(saved);
        machine.loadWithComponents(saved, registries);
        machine.energyStorage().setEnergy(machine.energyStorage().capacity());
        machine.wake();
    }

    /** What these lists of a machine's save hold: items and millibuckets by id. */
    private static Map<String, Long> saved(GameTestHelper helper, MachineBlockEntity machine, String... lists) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = machine.saveWithoutMetadata(registries);
        Map<String, Long> held = new TreeMap<>();
        for (String name : lists) {
            ListTag list = saved.getList(name, Tag.TAG_COMPOUND);
            if (name.endsWith("Fluids")) {
                list.forEach(entry -> FluidStack.parse(registries, entry).ifPresent(stack -> add(held, stack)));
            } else {
                OversizedStacks.readAll(list, registries, stack -> add(held, stack));
            }
        }
        return held;
    }

    private static void add(Map<String, Long> to, FluidStack stack) {
        if (!stack.isEmpty()) {
            to.merge(BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString(), (long) stack.getAmount(), Long::sum);
        }
    }

    private static void add(Map<String, Long> to, ItemStack stack) {
        if (!stack.isEmpty()) {
            to.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), (long) stack.getCount(), Long::sum);
            for (SimpleFluidContent fluid : stack.getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of())) {
                add(to, fluid.copy());
            }
        }
    }

    private static List<ItemEntity> lying(GameTestHelper helper, BlockPos from, BlockPos to) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                AABB.encapsulatingFullBlocks(helper.absolutePos(from), helper.absolutePos(to)).inflate(3));
    }

    /** What lies about a box and what its hatches hold, and with {@code lots} what its controller has in hand too. */
    private static Map<String, Long> allThatIsThere(GameTestHelper helper, BlockPos from, BlockPos to, boolean lots) {
        Map<String, Long> there = new TreeMap<>();
        lying(helper, from, to).forEach(entity -> add(there, entity.getItem()));
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            var entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
            if (entity instanceof HatchBlockEntity hatch) {
                for (int slot = 0; slot < hatch.items().getSlots(); slot++) {
                    add(there, hatch.items().getStackInSlot(slot));
                }
                add(there, hatch.tank().getFluid());
            } else if (lots && entity instanceof MultiblockControllerBlockEntity controller) {
                saved(helper, controller, "Charge", "ChargeFluids", "CarriedFluids").forEach((id, count) -> there.merge(id, count, Long::sum));
            }
        }
        return there;
    }

    /** The recipes there are and these of a pack; the caller puts the real ones back. */
    private static void withRecipes(ServerLevel level, Recipe<?>... packs) {
        RecipeManager with = new RecipeManager(level.registryAccess());
        List<RecipeHolder<?>> recipes = new ArrayList<>(level.getRecipeManager().getRecipes());
        for (int index = 0; index < packs.length; index++) {
            recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "a_packs_own_" + index), packs[index]));
        }
        with.replaceRecipes(recipes);
        Reload.swap(level.getServer(), with);
    }

    /** Binds a tag to this, and with {@code more} to what it held as well; the answer puts every tag back as it was. */
    private static <T> Runnable withTag(Registry<T> registry, TagKey<T> tag, boolean more, Holder<T> to) {
        Map<TagKey<T>, List<Holder<T>>> before = new HashMap<>();
        registry.getTags().forEach(pair -> before.put(pair.getFirst(), pair.getSecond().stream().toList()));
        List<Holder<T>> bound = new ArrayList<>(more ? before.getOrDefault(tag, List.of()) : List.of());
        bound.add(to);
        Map<TagKey<T>, List<Holder<T>>> changed = new HashMap<>(before);
        changed.put(tag, bound);
        registry.bindTags(changed);
        return () -> registry.bindTags(before);
    }

    /** Every slot but {@code free} of them holds something no recipe makes. */
    private static void fillAllBut(IItemHandler slots, int free) {
        for (int slot = 0; slot < slots.getSlots() - free; slot++) {
            slots.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
        }
    }

    private static void put(IItemHandler slots, ItemStack... stacks) {
        for (ItemStack stack : stacks) {
            ItemStack left = stack.copy();
            for (int slot = 0; slot < slots.getSlots() && !left.isEmpty(); slot++) {
                left = slots.insertItem(slot, left, false);
            }
            if (!left.isEmpty()) {
                throw new GameTestAssertException("the rig: " + stack + " does not go into the hatch");
            }
        }
    }

    /** A Refinery with a plain hatch for a solid, a fluid and what it makes, and power in its buffer once it stands. */
    private static void refinery(GameTestHelper helper, BlockPos corner) {
        MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(corner, REFINING, STOP);
        MultiblockRigs.buildRefinery(helper, corner, STOP, pos -> true);
        helper.setBlock(doors.itemIn(), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(doors.fluidIn(), ModBlocks.FLUID_INPUT_HATCH.get());
        helper.setBlock(doors.fluidOut(), ModBlocks.FLUID_OUTPUT_HATCH.get());
    }

    /** Four operations of ethanol: 500 mB. */
    private static void sugarAndWater(GameTestHelper helper, MultiblockRigs.PlantHatches doors) {
        put(hatch(helper, doors.itemIn()).items(), new ItemStack(Items.SUGAR, 4));
        hatch(helper, doors.fluidIn()).tank().setFluid(new FluidStack(Fluids.WATER, 1_000));
    }

    /** A crude furnace this tall, an item input hatch in its west wall and an output hatch in its east. */
    private static void crudeFurnace(GameTestHelper helper, BlockPos corner, int height) {
        MultiblockRigs.buildBox(helper, corner, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, height, 3, pos -> true);
        helper.setBlock(corner.offset(0, 1, 1), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(corner.offset(2, 1, 1), ModBlocks.ITEM_OUTPUT_HATCH.get());
    }

    private static BlockPos far(BlockPos corner, ChemicalRecipe.Kind kind) {
        return corner.offset(MultiblockRigs.plantSide(kind, STOP) - 1, MultiblockRigs.plantTall(kind, STOP) - 1, MultiblockRigs.plantDeep(kind, STOP) - 1);
    }

    private static boolean isThere(GameTestHelper helper, BlockPos pos) {
        return LiveChunks.isThere(helper.getLevel(), helper.absolutePos(pos));
    }

    private static ChemicalPlantBlockEntity plant(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind) {
        return EnergyBalanceTests.at(helper, MultiblockRigs.plantController(corner, kind, STOP), ChemicalPlantBlockEntity.class);
    }

    private static MultiblockControllerBlockEntity box(GameTestHelper helper, BlockPos controller) {
        return EnergyBalanceTests.at(helper, controller, MultiblockControllerBlockEntity.class);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class);
    }
}
