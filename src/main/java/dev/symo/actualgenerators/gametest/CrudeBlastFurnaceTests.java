package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The first machine of the progression. What matters: a 3x3 box of refractory bricks three or
 * four tall is a furnace and nothing else is; the hatches are its only doors, hold the goods and
 * know which way they open; steel comes out of dust and blend; the fire burns only while
 * something is being made; and a taller box is a faster one.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CrudeBlastFurnaceTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    static final BlockPos CONTROLLER = MultiblockRigs.controllerPos(CORNER, 3);
    /** The middle of each side wall, one up: where the rigs set their item hatches. */
    private static final BlockPos WEST_HATCH = CORNER.offset(0, 1, 1);
    private static final BlockPos EAST_HATCH = CORNER.offset(2, 1, 1);

    private CrudeBlastFurnaceTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void formsAtThreeOrFourTallAndAnEnergyHatchIsAForeignBlock(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 3))
                .thenExecuteAfter(2, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.isFormed(), "a 3x3x3 of refractory bricks is a furnace");
                    helper.assertValueEqual(furnace.maxBatch(), 1, "one block inside, one at a time");
                    helper.assertValueEqual(furnace.draftPermille(), 1000, "the shortest box is the base draft");
                    helper.assertValueEqual(furnace.structure().hatches().size(), 2, "both item hatches are in its wall");
                    build(helper, 4);
                })
                .thenExecuteAfter(2, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.isFormed(), "and so is a 3x4x3");
                    helper.assertValueEqual(furnace.maxBatch(), 2, "two blocks inside, two at a time");
                    helper.assertValueEqual(furnace.draftPermille(), 1333, "a course taller is a third more draft");
                    helper.setBlock(WEST_HATCH, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper).isFormed(),
                            "there is no FE in a brick furnace, so an energy hatch in its wall is a foreign block");
                    helper.setBlock(WEST_HATCH, ModBlocks.REDSTONE_HATCH.get());
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(furnace(helper).isFormed(), "a redstone hatch is welcome"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void steelComesOutOfDustAndBlendThroughTheHatchesAndTheFireBurnsOnlyWhileWorking(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    IItemHandler door = door(helper, WEST_HATCH);
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(Items.COAL), false).isEmpty(),
                            "coal goes in through the input hatch");
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.IRON_DUST.get(), 4), false).isEmpty(),
                            "so does the charge");
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.CALCITE_BLEND.get(), 2), false).isEmpty(),
                            "and the flux");
                    IItemHandler slots = hatch(helper, WEST_HATCH).items();
                    helper.assertTrue(slots.getStackInSlot(0).is(Items.COAL), "coal lands in the hatch's own first slot");
                    helper.assertTrue(slots.getStackInSlot(1).is(ModItems.IRON_DUST.get()), "dust in the next");
                    helper.assertValueEqual(furnace(helper).inputItems().count(), 7, "and the furnace reads all of it as its charge");
                    helper.assertTrue(door.extractItem(1, 1, true).isEmpty(),
                            "and nothing takes the charge back out through an input hatch's face");
                    helper.assertTrue(door(helper, EAST_HATCH).extractItem(0, 1, true).isEmpty(),
                            "nor is there anything in the output hatch yet");
                })
                .thenExecuteAfter(3, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.lit(), "the fire is lit");
                    helper.assertValueEqual(furnace.fuelPool(), 1600 - 2 * 200,
                            "a coal is 1600 burn ticks and a lot of two cost 200 each");
                    helper.assertValueEqual(furnace.inputItems().count(), 0,
                            "the charge and the coal are gone from the hatch the moment the operation starts");
                    helper.assertValueEqual(furnace.duration(), 300, "400 ticks at a 3-tall is 300 at a 4-tall");
                })
                .thenExecuteAfter(310, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    ItemStack out = hatch(helper, EAST_HATCH).items().getStackInSlot(0);
                    helper.assertTrue(out.is(ModItems.STEEL_INGOT.get()) && out.getCount() == 2,
                            "two steel, one per block of interior, in the output hatch's slot; got " + out);
                    helper.assertValueEqual(furnace.fuelPool(), 1200, "and nothing burnt while it waited for more");
                    helper.assertValueEqual(door(helper, EAST_HATCH).extractItem(0, 64, false).getCount(), 2,
                            "the output hatch's face hands the steel out");
                })
                .thenSucceed();
    }

    /**
     * A furnace broken while it works gives back what it took and nothing it was making: finished
     * output from a multiblock broken mid-lot could be abused. Coal, four dust and two blend at four
     * tall is a lot of two steel over 300 ticks; the controller comes off a few ticks into it. The
     * coal is burnt and stays burnt.
     *
     * <p>Seen red on 2026-12-19 with the furnace keeping its products from the moment the lot
     * started: "iron dust on the floor ... expected 4, got 0".
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    put(helper, new ItemStack(Items.COAL));
                    put(helper, new ItemStack(ModItems.IRON_DUST.get(), 4));
                    put(helper, new ItemStack(ModItems.CALCITE_BLEND.get(), 2));
                })
                .thenExecuteAfter(10, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.lit() && furnace.isWorking(), "the rig: the furnace works on its lot");
                    helper.assertValueEqual(furnace.inputItems().count(), 0, "the rig: the charge is out of the hatch");
                    helper.assertValueEqual(furnace.duration(), 300, "the rig: a lot that takes 300 ticks, broken ten in");
                    helper.destroyBlock(CONTROLLER);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(dropped(helper, ModItems.IRON_DUST.get()), 4,
                            "iron dust on the floor after the controller was broken mid-lot: it gives back what it took");
                    helper.assertValueEqual(dropped(helper, ModItems.CALCITE_BLEND.get()), 2, "and the blend");
                    helper.assertValueEqual(dropped(helper, ModItems.STEEL_INGOT.get()), 0,
                            "and no steel: the work was not done");
                    helper.assertValueEqual(dropped(helper, Items.COAL), 0, "the coal is burnt and stays burnt");
                })
                .thenSucceed();
    }

    /** A pack may burn a Lava Bucket and smelt another: both buckets come back, as out of the game's own furnace. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "smelts_a_bucketful")
    public static void aBucketThatIsBurntOrSmeltedComesBackEmpty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager real = level.getRecipeManager();
        RecipeManager with = new RecipeManager(level.registryAccess());
        List<RecipeHolder<?>> recipes = new ArrayList<>(real.getRecipes());
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "a_packs_bucketful"),
                new BlastSmeltingRecipe(List.of(new SizedIngredient(Ingredient.of(Items.WATER_BUCKET), 1)), List.of(),
                        List.of(new ItemStack(Items.ICE)), List.of(), 10, 0)));
        with.replaceRecipes(recipes);
        Map<TagKey<Item>, List<Holder<Item>>> tags = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(pair -> tags.put(pair.getFirst(), pair.getSecond().stream().toList()));
        Map<TagKey<Item>, List<Holder<Item>>> burns = new HashMap<>(tags);
        burns.put(ModTags.Items.BLAST_FUEL, List.of(Items.LAVA_BUCKET.builtInRegistryHolder()));
        Reload.swap(level.getServer(), with);
        BuiltInRegistries.ITEM.bindTags(burns);
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    put(helper, new ItemStack(Items.LAVA_BUCKET));
                    put(helper, new ItemStack(Items.WATER_BUCKET));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    BuiltInRegistries.ITEM.bindTags(tags);
                    Reload.swap(level.getServer(), real);
                    MachineItemHandler products = hatch(helper, EAST_HATCH).items();
                    helper.assertValueEqual(WorldMachineRigs.count(products, Items.ICE) + dropped(helper, Items.ICE), 1, "the rig: ice out of the water");
                    helper.assertValueEqual(WorldMachineRigs.count(products, Items.BUCKET) + dropped(helper, Items.BUCKET), 2,
                            "empty buckets, one of the fuel and one of what it smelted");
                })
                .thenSucceed();
    }

    /** The game's recipes and one of a pack that wants coal itself, in a furnace that burns coal; what comes back puts the game's own in again. */
    private static Runnable withCoalSmelted(GameTestHelper helper, int coal) {
        ServerLevel level = helper.getLevel();
        RecipeManager real = level.getRecipeManager();
        RecipeManager with = new RecipeManager(level.registryAccess());
        List<RecipeHolder<?>> recipes = new ArrayList<>(real.getRecipes());
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "a_packs_coal"),
                new BlastSmeltingRecipe(List.of(new SizedIngredient(Ingredient.of(Items.COAL), coal)), List.of(),
                        List.of(new ItemStack(Items.DIAMOND)), List.of(), 400, 0)));
        with.replaceRecipes(recipes);
        Reload.swap(level.getServer(), with);
        return () -> Reload.swap(level.getServer(), real);
    }

    /** One of two coal is burnt, so one is left to smelt and not two: the fire that was meant for the second goes back into the pool. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "smelts_coal")
    public static void theFireOfALotThatBurntItsOwnChargeIsKept(GameTestHelper helper) {
        Runnable back = withCoalSmelted(helper, 1);
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> put(helper, new ItemStack(Items.COAL, 2)))
                .thenExecuteAfter(WAIT, () -> {
                    back.run();
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertValueEqual(furnace.maxBatch(), 2, "the rig: what the box makes at once");
                    helper.assertTrue(furnace.duration() > 0 && furnace.inputItems().count() == 0, "the rig: a lot is under way, and it says " + furnace.halt());
                    helper.assertValueEqual(furnace.fuelPool(), new ItemStack(Items.COAL).getBurnTime(null) - CrudeBlastFurnaceBlockEntity.fuelTicksPerItem(),
                            "ticks left of a coal's fire under a lot of one");
                })
                .thenSucceed();
    }

    /**
     * Two coal are what the recipe wants, and one of them goes into the fire: no lot starts, and the fire is the furnace's all the
     * same. The hatch that gave the coal stands in the next chunk, which is written without it: the furnace's own is written too.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "smelts_coal_over_an_edge")
    public static void aFireThatStartsNoLotIsWrittenWithTheFurnace(GameTestHelper helper) {
        Runnable back = withCoalSmelted(helper, 2);
        HeldChunks chunk = new HeldChunks(helper, -74_700, -71_300);
        BlockPos corner = chunk.of(14, 100, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        BlockPos inlet = corner.offset(2, 1, 1);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(), 3, 3, 3, pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(corner.offset(0, 1, 1), ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = EnergyBalanceTests.at(helper, controller, CrudeBlastFurnaceBlockEntity.class);
                    helper.assertTrue(furnace.isFormed() && !new ChunkPos(furnace.getBlockPos()).equals(
                            new ChunkPos(helper.absolutePos(inlet))), "the rig: a furnace over the edge of its chunk");
                    helper.getLevel().getChunkAt(furnace.getBlockPos()).setUnsaved(false);
                    ItemHandlerHelper.insertItem(EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items(), new ItemStack(Items.COAL, 2), false);
                })
                .thenExecuteAfter(WAIT, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = EnergyBalanceTests.at(helper, controller, CrudeBlastFurnaceBlockEntity.class);
                    boolean written = helper.getLevel().getChunkAt(furnace.getBlockPos()).isUnsaved();
                    int fire = furnace.fuelPool();
                    int left = furnace.inputItems().count();
                    int lot = furnace.duration();
                    back.run();
                    chunk.letGo();
                    helper.assertTrue(fire > 0 && left == 1 && lot == 0, "the rig: a coal is burnt and no lot is under way: " + fire + ", " + left + ", " + lot);
                    helper.assertTrue(written, "the furnace's chunk is written with the coal it burnt");
                })
                .thenSucceed();
    }

    /** How many of an item lie on the floor round the controller. */
    private static int dropped(GameTestHelper helper, net.minecraft.world.item.Item item) {
        int count = 0;
        for (net.minecraft.world.entity.item.ItemEntity entity
                : helper.getEntities(net.minecraft.world.entity.EntityType.ITEM, CONTROLLER, 4)) {
            if (entity.getItem().is(item)) {
                count += entity.getItem().getCount();
            }
        }
        return count;
    }

    /**
     * A lot that is done waits for room in the output hatches asleep, as every idle machine does,
     * and goes out once there is room. The crude furnace asked every tick while it waited.
     */
    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void aFinishedLotWaitsForRoomAsleep(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    IItemHandler door = door(helper, WEST_HATCH);
                    ItemHandlerHelper.insertItem(door, new ItemStack(Items.COAL), false);
                    ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.IRON_DUST.get(), 4), false);
                    ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.CALCITE_BLEND.get(), 2), false);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(furnace(helper).duration() > 0, "the lot is under way");
                    IItemHandler out = hatch(helper, EAST_HATCH).items();
                    for (int slot = 0; slot < out.getSlots(); slot++) {
                        for (int tries = 0; tries < 1000
                                && out.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(); tries++) {
                        }
                    }
                })
                .thenExecuteAfter(310, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.duration() > 0, "the lot is done and has nowhere to go");
                    helper.assertTrue(!furnace.isWorking(), "so it waits asleep instead of asking every tick");
                    IItemHandler out = hatch(helper, EAST_HATCH).items();
                    for (int slot = 0; slot < out.getSlots(); slot++) {
                        for (int tries = 0; tries < 1000 && !out.extractItem(slot, 64, false).isEmpty(); tries++) {
                        }
                    }
                })
                .thenWaitUntil(() -> {
                    ItemStack steel = hatch(helper, EAST_HATCH).items().getStackInSlot(0);
                    helper.assertTrue(steel.is(ModItems.STEEL_INGOT.get()) && steel.getCount() == 2,
                            "and the steel goes out once there is room; got " + steel);
                })
                .thenSucceed();
    }

    /**
     * Neither furnace has a fluid hatch, so neither runs a recipe with a fluid in it: a pack's
     * recipe that makes one would eat its charge and never give the fluid. One question,
     * {@link BlastSmeltingRecipe#itemsOnly}, asked by both.
     */
    @GameTest(template = ARENA)
    public static void aFurnaceRunsNoRecipeWithAFluidItHasNoHatchFor(GameTestHelper helper) {
        List<SizedIngredient> dust = List.of(new SizedIngredient(Ingredient.of(ModItems.IRON_DUST.get()), 2));
        List<ItemStack> steel = List.of(new ItemStack(ModItems.STEEL_INGOT.get()));
        BlastSmeltingRecipe plain = new BlastSmeltingRecipe(dust, List.of(), steel, List.of(), 400, 1);
        BlastSmeltingRecipe makesAFluid = new BlastSmeltingRecipe(dust, List.of(), steel,
                List.of(new FluidStack(Fluids.LAVA, 100)), 400, 1);
        BlastSmeltingRecipe takesAFluid = new BlastSmeltingRecipe(dust,
                List.of(SizedFluidIngredient.of(Fluids.WATER, 100)), steel, List.of(), 400, 1);
        helper.assertTrue(plain.runsAt(1), "a furnace runs an items-only recipe at its heat");
        helper.assertTrue(!plain.runsAt(0), "and none above its heat");
        for (BlastSmeltingRecipe recipe : List.of(makesAFluid, takesAFluid)) {
            helper.assertTrue(!recipe.runsAt(3), "a furnace runs no recipe with a fluid in it, however hot");
        }
        helper.succeed();
    }

    /**
     * A lot is sized by what the hatches can hand over, not by each ingredient counted alone: two
     * ingredients that accept the same item (a pack's {@code #c:dusts} beside
     * {@code #c:dusts/iron}) counted it twice, and the lot was taken short and paid out whole.
     */
    @GameTest(template = ARENA)
    public static void aLotIsSizedByWhatTheHatchesCanHandOverNotByEachIngredientAlone(GameTestHelper helper) {
        Ingredient ironDust = Ingredient.of(ModItems.IRON_DUST.get());
        List<SizedIngredient> both = List.of(new SizedIngredient(ironDust, 2), new SizedIngredient(ironDust, 2));
        MultiblockRecipeInput three = new MultiblockRecipeInput(
                List.of(new ItemStack(ModItems.IRON_DUST.get(), 3)), List.of());
        helper.assertValueEqual(three.coverage(both, List.of()), 0,
                "three dust is not two and two");
        MultiblockRecipeInput nine = new MultiblockRecipeInput(
                List.of(new ItemStack(ModItems.IRON_DUST.get(), 5), new ItemStack(ModItems.IRON_DUST.get(), 4)), List.of());
        helper.assertValueEqual(nine.coverage(both, List.of()), 2,
                "nine dust over two slots is two lots of two and two");
        MultiblockRecipeInput water = new MultiblockRecipeInput(List.of(),
                List.of(new FluidStack(Fluids.WATER, 1000), new FluidStack(Fluids.WATER, 500)));
        List<SizedFluidIngredient> twoWaters = List.of(SizedFluidIngredient.of(Fluids.WATER, 500),
                SizedFluidIngredient.of(Fluids.WATER, 250));
        helper.assertValueEqual(water.coverage(List.of(), twoWaters), 2,
                "and the same for fluids: 1500 mB is two lots of 500 and 250");
        helper.succeed();
    }

    /**
     * A fire that is good for one ingot makes one, in a furnace that has the room and the charge for two. It asked for the
     * fuel of the whole batch, ate what coal there was towards it and stood still at "No fuel" with fire left.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatIsLeftOfTheFireMakesWhatItIsGoodFor(GameTestHelper helper) {
        int one = CrudeBlastFurnaceBlockEntity.fuelTicksPerItem();
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    Saves.reload(helper, CONTROLLER, saved -> saved.putInt("Fuel", one + 1));
                    put(helper, new ItemStack(ModItems.IRON_DUST.get(), 4));
                    put(helper, new ItemStack(ModItems.CALCITE_BLEND.get(), 2));
                })
                .thenExecuteAfter(4, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertValueEqual(furnace.maxBatch(), 2, "the rig: what the box makes at once");
                    helper.assertTrue(furnace.duration() > 0, "a fire good for one ingot makes one, and the furnace says " + furnace.halt());
                    helper.assertValueEqual(furnace.inputItems().count(), 3, "the charge for the second ingot stays in the hatch");
                    helper.assertValueEqual(furnace.fuelPool(), 1, "what is left of the fire");
                })
                .thenSucceed();
    }

    /**
     * A furnace that does not light says what it waits for, one reason at a time and the one a
     * player has to act on first; that there is no fire is no answer while every input lies there.
     * Every way the furnace gives up, laid one after another on one box, each read a few ticks after
     * the change that causes it.
     *
     * <p>Seen red on 2026-12-16 with {@code halt()} answering NONE: "8 wrong of the reasons a
     * crude blast furnace gives".
     */
    @GameTest(template = ARENA, timeoutTicks = 560)
    public static void aFurnaceThatDoesNotLightSaysWhatItWaitsFor(GameTestHelper helper) {
        List<String> wrong = new java.util.ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> build(helper, 3))
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(furnace(helper).isFormed(), "the rig: the box stands");
                    says(helper, wrong, "with nothing in its hatches", Halt.NO_INPUT);
                    put(helper, new ItemStack(Items.COBBLESTONE, 8));
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with cobblestone in its input hatch", Halt.NO_RECIPE);
                    empty(helper, WEST_HATCH);
                    put(helper, new ItemStack(Items.COAL, 4));
                    put(helper, new ItemStack(ModItems.IRON_DUST.get(), 8));
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with coal and dust and no blend", Halt.INGREDIENT_MISSING);
                    namesWhatIsMissing(helper, wrong);
                    empty(helper, WEST_HATCH);
                    put(helper, new ItemStack(Items.COAL));
                    put(helper, new ItemStack(ModItems.IRON_DUST.get()));
                    put(helper, new ItemStack(ModItems.CALCITE_BLEND.get()));
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with coal, one dust and one blend, where steel takes two dust", Halt.TOO_LITTLE);
                    helper.setBlock(EAST_HATCH, ModBlocks.REFRACTORY_BRICKS.get());
                    put(helper, new ItemStack(ModItems.IRON_DUST.get()));
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(furnace(helper).isFormed(), "the rig: the box stands without its output hatch");
                    says(helper, wrong, "with a whole charge and no output hatch in its wall", Halt.NO_ITEM_OUTPUT_HATCH);
                    helper.setBlock(EAST_HATCH, ModBlocks.ITEM_OUTPUT_HATCH.get());
                    MachineItemHandler slots = hatch(helper, EAST_HATCH).items();
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        slots.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slots.getSlotLimit(slot)));
                    }
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with a whole charge and an output hatch full of cobblestone", Halt.NO_ROOM);
                    empty(helper, EAST_HATCH);
                    hatch(helper, EAST_HATCH).filter().setStackInSlot(0, StoreRigs.only(new ItemStack(Items.COBBLESTONE)));
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with a whole charge and a Filter for cobblestone in its output hatch", Halt.FILTERED);
                    MachineItemHandler charge = hatch(helper, WEST_HATCH).items();
                    for (int slot = 0; slot < charge.getSlots(); slot++) {
                        if (charge.getStackInSlot(slot).is(Items.COAL)) {
                            charge.setStackInSlot(slot, ItemStack.EMPTY);
                        }
                    }
                    hatch(helper, EAST_HATCH).filter().setStackInSlot(0, ItemStack.EMPTY);
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with dust and blend and nothing to burn", Halt.NO_FUEL);
                    put(helper, new ItemStack(Items.COAL));
                })
                .thenExecuteAfter(WAIT, () -> {
                    helper.assertTrue(furnace(helper).lit(), "the rig: the whole charge lights the furnace");
                    says(helper, wrong, "while it burns", Halt.NONE);
                    helper.setBlock(WEST_HATCH, ModBlocks.REFRACTORY_BRICKS.get());
                })
                // One steel at the smallest height takes the recipe's own ticks.
                .thenExecuteAfter(BlastSmeltingRecipe.DEFAULT_TICKS + WAIT, () -> {
                    helper.assertTrue(furnace(helper).isFormed(), "the rig: the box stands without its input hatch");
                    says(helper, wrong, "with its steel made and no input hatch in its wall", Halt.NO_ITEM_INPUT_HATCH);
                    helper.setBlock(CORNER, net.minecraft.world.level.block.Blocks.AIR);
                })
                .thenExecuteAfter(WAIT, () -> {
                    says(helper, wrong, "with a brick out of its wall", Halt.NOT_FORMED);
                    helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong of the reasons a crude blast furnace gives: " + wrong);
                })
                .thenSucceed();
    }

    /**
     * A furnace fed by hand: the box has stood idle for a while, and coal, dust and blend go into
     * the input hatch through the hatch's own window, a click each. The furnace is lit
     * within a few ticks of the last click, not after its idle wait.
     *
     * <p>The rig makes the furnace look two ticks before the clicks, so its next look of its own
     * is {@code idleRecheckTicks} away: without that the clicks fell on the tick before a look
     * and the test stayed green with the hatch waking nobody (2026-12-16). Mutation: no
     * {@code controller.wake()} in {@code HatchBlockEntity.contentsChanged}.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 3))
                .thenExecuteAfter(60, () -> furnace(helper).wake())
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper).isFormed() && !furnace(helper).lit(), "the rig: a standing, cold furnace");
                    helper.assertTrue(dev.symo.actualgenerators.config.ServerConfig.idleRecheckTicks() > 2 * WAIT,
                            "the rig: the furnace's own next look is further off than the wait");
                    net.minecraft.server.level.ServerPlayer player = LogicPadTests.testPlayer(helper);
                    var menu = hatch(helper, WEST_HATCH).createMenu(1, player.getInventory(), player);
                    helper.assertTrue(menu != null, "the rig: the input hatch opens a window");
                    int slot = 0;
                    for (ItemStack stack : List.of(new ItemStack(Items.COAL, 3), new ItemStack(ModItems.IRON_DUST.get(), 5),
                            new ItemStack(ModItems.CALCITE_BLEND.get(), 3))) {
                        menu.setCarried(stack);
                        menu.clicked(slot++, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                        helper.assertTrue(menu.getCarried().isEmpty(), "the rig: slot " + (slot - 1) + " of the hatch's window took " + stack);
                    }
                })
                .thenExecuteAfter(WAIT, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.lit(), "coal, five dust and three blend clicked into the input hatch's window"
                            + " light the furnace within " + WAIT + " ticks; it says " + furnace.halt()
                            + " and its hatch holds " + furnace.inputItems().count());
                })
                .thenSucceed();
    }

    /** Ticks after a change until the furnace has looked again: a change wakes it, it looks on its next tick. */
    private static final int WAIT = 4;

    /** In the status line's tooltip and in Jade, both as they arrive at the player's. */
    private static void namesWhatIsMissing(GameTestHelper helper, List<String> wrong) {
        net.minecraft.world.entity.player.Player reader = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var window = (dev.symo.actualgenerators.menu.MachineMenu<?>) furnace(helper).createMenu(1, reader.getInventory(), reader);
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        dev.symo.actualgenerators.machine.MachineSummary.tell(data, furnace(helper));
        List<String> jade = dev.symo.actualgenerators.machine.MachineSummary.lines(data).stream().map(line -> MachineCardTests.inEnglish(line.text())).toList();
        String wanted = "To make Steel Ingot, it also needs Calcite Blend.";
        List<String> tooltip = window.statusTooltip().stream().map(MachineCardTests::inEnglish).toList();
        if (!tooltip.equals(List.of("Ingredient missing", wanted)) || !jade.contains(wanted)) {
            wrong.add("without blend the tooltip says " + tooltip + " and Jade " + jade);
        }
    }

    private static void says(GameTestHelper helper, List<String> wrong, String when, Halt reason) {
        CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
        Halt says = furnace.halt();
        if (says != reason) {
            wrong.add(when + " it says " + says + ", not " + reason);
            return;
        }
        // And it says so in ONE place: with only coal in it, not one reason as its status and
        // another at the bottom of the window.
        net.minecraft.world.entity.player.Player reader = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        if (furnace.createMenu(1, reader.getInventory(), reader) instanceof dev.symo.actualgenerators.menu.MachineMenu<?> window) {
            List<String> red = MachineFrameworkTests.saidInRedBesideTheStatusLine(window);
            if (!red.isEmpty()) {
                wrong.add(when + " its window says " + reason + " on the status line and beside it, in red, " + red);
            }
        } else {
            wrong.add(when + " it has no window to read");
        }
        if (reason == Halt.NONE) {
            return;
        }
        // What saying so costs: the furnace standing still for this reason, ticked
        // as the level ticks it. A reading, not a limit: the reason is found on the tick that
        // gives up, one in idleRecheckTicks, and NO_INPUT against NO_RECIPE is the walk over the
        // recipes that tells "too little" from "nothing a recipe takes".
        for (int warm = 0; warm < 2_000; warm++) {
            furnace.serverTick(helper.getLevel(), furnace.getBlockPos(), furnace.getBlockState());
        }
        int ticks = 20_000;
        long start = System.nanoTime();
        for (int tick = 0; tick < ticks; tick++) {
            furnace.serverTick(helper.getLevel(), furnace.getBlockPos(), furnace.getBlockState());
        }
        long each = (System.nanoTime() - start) / ticks;
        ActualGenerators.LOGGER.info("[perf] a crude blast furnace standing still, saying {}: {} ns a tick over {} ticks,"
                + " a look every {} ticks", reason, each, ticks, dev.symo.actualgenerators.config.ServerConfig.idleRecheckTicks());
        if (furnace.halt() != reason) {
            wrong.add(when + " it said " + reason + " and after " + ticks + " more ticks " + furnace.halt());
        }
    }

    /** Through the input hatch's outer face, as a pipe puts it in. */
    static void put(GameTestHelper helper, ItemStack stack) {
        helper.assertTrue(ItemHandlerHelper.insertItem(door(helper, WEST_HATCH), stack.copy(), false).isEmpty(),
                "the rig: " + stack + " goes into the input hatch");
    }

    private static void empty(GameTestHelper helper, BlockPos hatch) {
        MachineItemHandler slots = hatch(helper, hatch).items();
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    /** A box of the given height, an item input hatch in the west wall and an item output hatch in the east. */
    static void build(GameTestHelper helper, int height) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(),
                3, height, 3, pos -> true);
        helper.setBlock(WEST_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(EAST_HATCH, ModBlocks.ITEM_OUTPUT_HATCH.get());
    }

    static CrudeBlastFurnaceBlockEntity furnace(GameTestHelper helper) {
        if (helper.getBlockEntity(CONTROLLER) instanceof CrudeBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new GameTestAssertException("no crude blast furnace at " + CONTROLLER);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new GameTestAssertException("no hatch at " + pos);
    }

    /** What a hatch hands out on its outer face: its own slots, through the face's rules. */
    private static IItemHandler door(GameTestHelper helper, BlockPos hatch) {
        Direction outside = hatch.getX() == CORNER.getX() ? Direction.WEST : Direction.EAST;
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(hatch), outside);
        if (door == null) {
            throw new GameTestAssertException("no item handler on the hatch at " + hatch);
        }
        return door;
    }

    /** The time left in a multiblock's window is the machine's own, also past the 32.767 ticks half of a number goes to. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theTimeLeftOfALongLotIsTold(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(5, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    List<String> wrong = new ArrayList<>();
                    for (int left : List.of(300, 32_767, 32_768, 40_000, 65_535, 65_536, 100_000, 24_000_000)) {
                        CompoundTag saved = furnace.saveWithoutMetadata(helper.getLevel().registryAccess());
                        saved.putInt("Duration", left);
                        saved.putInt("Progress", 0);
                        furnace.loadWithComponents(saved, helper.getLevel().registryAccess());
                        helper.assertValueEqual(furnace.ticksLeft(), left, "the rig: the ticks left of the lot");
                        String says = WindowSays.wrong(helper.getLevel(), furnace.getBlockPos());
                        if (says != null) {
                            wrong.add(says);
                        }
                    }
                    helper.assertTrue(wrong.isEmpty(), "the furnace's window: " + wrong);
                })
                .thenSucceed();
    }
}
