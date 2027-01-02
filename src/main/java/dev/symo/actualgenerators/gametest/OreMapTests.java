package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.DrillingRigMenu;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity.MapState;
import dev.symo.actualgenerators.processing.LotMachineBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.OreMapRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModCreativeTabs;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.DRILLING;

/**
 * The Ore Map, crafted from a map and the ore: one for every ore some drilling recipe brings up, a pack's with them,
 * and what up to three of them do in a Drilling Rig.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OreMapTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(2, 1, 1);
    private static final BlockPos CONTROLLER = MultiblockRigs.plantController(CORNER, DRILLING, MIN_STOP);
    private static final MultiblockRigs.PlantHatches HATCHES = MultiblockRigs.PlantHatches.of(CORNER, DRILLING, MIN_STOP);

    private OreMapTests() {
    }

    // ------------------------------------------------------------------ the craft

    /**
     * On a crafting grid an empty map and any ore a rig brings up make that ore's map, in either order; what no rig brings up
     * makes none, nor do two ores, two maps or an ore that is there twice.
     */
    @GameTest(template = EMPTY)
    public static void everyOreARigBringsUpMakesItsMapAndNothingElseDoes(GameTestHelper helper) {
        List<Item> ores = ChunkOres.all(helper.getLevel().getRecipeManager());
        Set<Item> results = helper.getLevel().getRecipeManager().getAllRecipesFor(DRILLING.type()).stream()
                .flatMap(holder -> holder.value().results().stream()).map(ItemStack::getItem).collect(Collectors.toSet());
        helper.assertTrue(results.size() >= 12, "the drilling recipes bring up " + results.size() + " items");
        for (Item ore : results) {
            helper.assertTrue(ores.contains(ore), "no map is for " + ore);
            for (List<ItemStack> grid : List.of(List.of(new ItemStack(Items.MAP), new ItemStack(ore)), List.of(new ItemStack(ore), new ItemStack(Items.MAP)))) {
                ItemStack made = crafted(helper, grid);
                helper.assertTrue(made.is(ModItems.ORE_MAP.get()) && made.getCount() == 1 && OreMapItem.ore(made) == ore,
                        "an empty map and " + ore + " make " + made + " for " + OreMapItem.ore(made));
            }
        }
        Item one = ores.getFirst();
        Map<String, List<ItemStack>> none = Map.of(
                "a stick", List.of(new ItemStack(Items.MAP), new ItemStack(Items.STICK)),
                "an ore twice", List.of(new ItemStack(Items.MAP), new ItemStack(one), new ItemStack(one)),
                "two ores", List.of(new ItemStack(one), new ItemStack(ores.get(1))),
                "an Ore Map and an ore", List.of(OreMapItem.of(one), new ItemStack(one)));
        none.forEach((what, grid) -> helper.assertTrue(!crafted(helper, grid).is(ModItems.ORE_MAP.get()), what + " makes an Ore Map"));
        helper.succeed();
    }

    /**
     * The mod's tab has its maps after the Drill Pipe, and at its end where a pack took the pipe out of it; a map somebody put
     * there before is not put there again. For either the game's event throws, and nobody's creative inventory opened.
     */
    @GameTest(template = EMPTY)
    public static void theTabHasItsMapsWithTheDrillPipeAndWithout(GameTestHelper helper) {
        List<Item> ores = ChunkOres.all(helper.getLevel().getRecipeManager());
        Item pipe = ModItems.DRILL_PIPE.get();
        List<Item> maps = java.util.Collections.nCopies(ores.size(), ModItems.ORE_MAP.get());
        tabReads(helper, "with the pipe", List.of(new ItemStack(pipe), new ItemStack(Items.STICK)), List.of(new ItemStack(pipe), new ItemStack(Items.STICK)),
                around(List.of(pipe), maps, List.of(Items.STICK)), around(List.of(pipe), maps, List.of(Items.STICK)));
        tabReads(helper, "without the pipe", List.of(new ItemStack(Items.STICK)), List.of(new ItemStack(pipe)),
                around(List.of(Items.STICK), maps, List.of()), around(List.of(pipe), maps, List.of()));
        tabReads(helper, "with a map in it", List.of(OreMapItem.of(ores.get(1)), new ItemStack(Items.STICK)), List.of(),
                around(List.of(ModItems.ORE_MAP.get()), maps.subList(2, maps.size()), around(List.of(Items.STICK), List.of(), List.of(ModItems.ORE_MAP.get()))),
                maps);
        helper.succeed();
    }

    private static List<Item> around(List<Item> before, List<Item> maps, List<Item> after) {
        return Stream.of(before, maps, after).flatMap(List::stream).toList();
    }

    private static void tabReads(GameTestHelper helper, String what, List<ItemStack> tab, List<ItemStack> search, List<Item> tabAfter, List<Item> searchAfter) {
        InsertableLinkedOpenCustomHashSet<ItemStack> shown = new InsertableLinkedOpenCustomHashSet<>(ItemStackLinkedSet.TYPE_AND_TAG);
        shown.addAll(tab);
        InsertableLinkedOpenCustomHashSet<ItemStack> found = new InsertableLinkedOpenCustomHashSet<>(ItemStackLinkedSet.TYPE_AND_TAG);
        found.addAll(search);
        var event = new BuildCreativeModeTabContentsEvent(ModCreativeTabs.MAIN.get(), ModCreativeTabs.MAIN.getKey(),
                new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), true, helper.getLevel().registryAccess()), shown, found);
        try {
            ModCreativeTabs.addOreMaps(event, helper.getLevel().getRecipeManager());
        } catch (IllegalArgumentException e) {
            throw new GameTestAssertException("the tab " + what + " closes the game: " + e.getMessage());
        }
        helper.assertValueEqual(shown.stream().map(ItemStack::getItem).toList(), tabAfter, "the tab " + what);
        helper.assertValueEqual(found.stream().map(ItemStack::getItem).toList(), searchAfter, "the search tab " + what);
    }

    /**
     * A pack that adds a drilling recipe has its ore's map with it, on the grid's list and in the recipe viewer's, and a pack
     * whose base is another paper shows that one. A recipe no rig can run brings no map.
     */
    @GameTest(template = EMPTY)
    public static void aDrillingRecipeOfAPackBringsItsMapWithIt(GameTestHelper helper) {
        RecipeManager shipped = helper.getLevel().getRecipeManager();
        ChemicalRecipe iron = shipped.getAllRecipesFor(DRILLING.type()).getFirst().value();
        List<RecipeHolder<?>> recipes = new ArrayList<>(shipped.getRecipes());
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("some_pack", "drilling/diamond"),
                new ChemicalRecipe(DRILLING, List.of(), iron.fluidIngredients(), List.of(new ItemStack(Items.DIAMOND)), List.of(), 400, 0, iron.vein())));
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("some_pack", "drilling/no_mud"),
                new ChemicalRecipe(DRILLING, List.of(), List.of(), List.of(new ItemStack(Items.EMERALD)), List.of(), 400, 0, iron.vein())));
        recipes.removeIf(holder -> holder.value() instanceof OreMapRecipe);
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("some_pack", "ore_map"),
                new OreMapRecipe(CraftingBookCategory.MISC, Ingredient.of(Items.PAPER))));
        RecipeManager pack = new RecipeManager(helper.getLevel().registryAccess());
        pack.replaceRecipes(recipes);
        List<Item> ores = ChunkOres.all(pack);
        helper.assertTrue(ores.contains(Items.DIAMOND), "the pack's ore has its map");
        helper.assertTrue(!ores.contains(Items.EMERALD), "what no rig can bring up has a map");
        for (RecipeManager manager : List.of(shipped, pack)) {
            List<RecipeHolder<CraftingRecipe>> crafts = OreMapRecipe.crafts(manager);
            helper.assertValueEqual(crafts.stream().map(craft -> OreMapItem.ore(craft.value().getResultItem(helper.getLevel().registryAccess()))).toList(),
                    ChunkOres.all(manager), "the ores the recipe viewer has a craft for");
            helper.assertValueEqual(new HashSet<>(crafts.stream().map(RecipeHolder::id).toList()).size(), crafts.size(), "crafts with a name of their own");
            for (RecipeHolder<CraftingRecipe> craft : crafts) {
                Item ore = OreMapItem.ore(craft.value().getResultItem(helper.getLevel().registryAccess()));
                List<Ingredient> takes = craft.value().getIngredients();
                Item base = manager == pack ? Items.PAPER : Items.MAP;
                helper.assertTrue(takes.size() == 2 && takes.stream().anyMatch(one -> one.test(new ItemStack(base)))
                        && takes.stream().anyMatch(one -> one.test(new ItemStack(ore))), craft.id() + " shows " + base + " and " + ore);
            }
        }
        helper.succeed();
    }

    private static ItemStack crafted(GameTestHelper helper, List<ItemStack> grid) {
        List<ItemStack> laid = new ArrayList<>(grid);
        while (laid.size() < 4) {
            laid.add(ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(2, 2, laid);
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ what it does

    /**
     * Each map adds its ore's own share once more: two of one ore make it three times as much against the others, a map of an
     * ore that is not there and a map of nothing change nothing, and the order has each ore exactly as often as its share.
     */
    @GameTest(template = EMPTY)
    public static void eachMapAddsItsOresShareOnceMore(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(DRILLING.type());
        List<ChunkOres.Ore> ores = IntStream.range(0, 4).mapToObj(index -> new ChunkOres.Ore(recipes.get(index), ChunkOres.shippedShares().get(index))).toList();
        ItemStack third = OreMapItem.of(item(ores.get(2)));
        ItemStack last = OreMapItem.of(item(ores.get(3)));
        ItemStack absent = OreMapItem.of(item(new ChunkOres.Ore(recipes.get(5), 1)));
        ItemStack blank = ModItems.ORE_MAP.toStack();
        // 50, 25, 15, 10 without a map.
        weighs(helper, "no map", ores, List.of(), 1, 10, 5, 3, 2);
        weighs(helper, "one map of the third", ores, List.of(third), 1, 10, 5, 6, 2);
        weighs(helper, "two maps of the last", ores, List.of(last, ItemStack.EMPTY, last), 1, 10, 5, 3, 6);
        weighs(helper, "one map each of the third and the last", ores, List.of(third, last), 1, 10, 5, 6, 4);
        weighs(helper, "a map of an ore that is not there", ores, List.of(absent, blank, ItemStack.EMPTY), 1, 10, 5, 3, 2);
        weighs(helper, "a map at half the bonus", ores, List.of(last), 0.5, 10, 5, 3, 3);
        weighs(helper, "a map without a bonus", ores, List.of(last), 0, 10, 5, 3, 2);
        for (ItemStack map : List.of(last, absent, blank, ItemStack.EMPTY)) {
            helper.assertValueEqual(MapState.of(map, ores, 0), MapState.OFF, "what " + map + " does without a bonus");
        }
        helper.assertValueEqual(List.of(MapState.of(last, ores, 0.5), MapState.of(absent, ores, 0.5), MapState.of(blank, ores, 0.5), MapState.of(ItemStack.EMPTY, ores, 0.5)),
                List.of(MapState.FOUND, MapState.NOT_BELOW, MapState.NOT_BELOW, MapState.NONE), "what the same four do with one");
        helper.assertValueEqual(ServerConfig.RIG_ORE_MAP_BONUS.getDefault(), 1.0, "what a map adds, in its ore's own share");
        // The most the config lets a pack ask for: still an order, and every ore still in it.
        List<ChunkOres.Ore> most = ChunkOres.mapped(ores, List.of(last, last, last), 100);
        int[] order = ChunkOres.order(most);
        helper.assertTrue(order.length <= 4_000 && Arrays.stream(order).distinct().count() == 4, "the order at the largest bonus: " + order.length);
        helper.succeed();
    }

    private static void weighs(GameTestHelper helper, String what, List<ChunkOres.Ore> ores, List<ItemStack> maps, double bonus, int... each) {
        List<ChunkOres.Ore> mapped = ChunkOres.mapped(ores, maps, bonus);
        int[] order = ChunkOres.order(mapped);
        List<Integer> times = IntStream.range(0, ores.size()).mapToObj(place -> (int) Arrays.stream(order).filter(at -> at == place).count()).toList();
        helper.assertValueEqual(times, Arrays.stream(each).boxed().toList(), what + ": how often each ore comes up in one turn");
        int whole = Arrays.stream(each).sum();
        for (int place = 0; place < each.length; place++) {
            helper.assertValueEqual(ChunkOres.permille(mapped, place), (int) Math.round(1000.0 * each[place] / whole), what + ": the share shown of ore " + place);
        }
    }

    /**
     * Two maps of the rarest ore of the chunk and one of an ore that is not under it, put in as a player does: a whole turn
     * brings up the rare one three times as often, the window says the new shares, and the third map says it does nothing.
     */
    @GameTest(template = FIELD, timeoutTicks = 2400)
    public static void aRigWithMapsBringsTheirOreUpMoreOften(GameTestHelper helper) {
        Map<Item, Integer> expected = new HashMap<>();
        int[] turns = new int[1];
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(3, () -> {
                    DrillingRigBlockEntity rig = rig(helper);
                    // The window has asked for the ores before a map is in: what it kept has to go.
                    List<ChunkOres.Ore> below = rig.oresBelow();
                    helper.assertValueEqual(below.size(), 4, "ores under the rig");
                    Item rare = item(below.get(3));
                    List<Item> elsewhere = new ArrayList<>(ChunkOres.all(helper.getLevel().getRecipeManager()));
                    elsewhere.removeAll(below.stream().map(OreMapTests::item).toList());
                    DrillingRigMenu menu = putIn(helper, OreMapItem.of(rare), OreMapItem.of(rare), OreMapItem.of(elsewhere.getFirst()));
                    helper.assertValueEqual(states(menu), List.of(MapState.FOUND, MapState.FOUND, MapState.NOT_BELOW), "what the maps do");
                    helper.assertValueEqual(english(menu.mapLine(menu.slots.get(2))), "Not under this chunk", "what the third slot says");
                    helper.assertValueEqual(menu.oresBelow().stream().map(shown -> english(shown.share())).toList(), List.of("42%", "21%", "13%", "25%"),
                            "the shares in the window");
                    MachineFrameworkTests.assertWindowFits(helper, CONTROLLER, "a rig with three maps in it");
                    List<Integer> times = List.of(10, 5, 3, 6);
                    for (int place = 0; place < 4; place++) {
                        ItemStack result = below.get(place).recipe().value().results().getFirst();
                        expected.merge(result.getItem(), result.getCount() * times.get(place), Integer::sum);
                        turns[0] += times.get(place);
                    }
                    // Fast, and one at a time: the order is what is read.
                    EnergyBalanceTests.fit(rig, true);
                    rig.upgradeInventory().setStackInSlot(UpgradeType.STACK.ordinal(), ItemStack.EMPTY);
                    NewMachineTests.fill(helper, HATCHES.fluidIn(), mud(turns[0] * NewMachineTests.mudALot(helper)));
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, CONTROLLER);
                    helper.assertTrue(hatch(helper, HATCHES.fluidIn()).tank().isEmpty() && rig(helper).lot() == 0 && !held(helper).isEmpty(),
                            "the mud of a whole turn is used up");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper), expected, "what a whole turn of " + turns[0] + " lots brought up");
                    helper.assertValueEqual(maps(helper), 3, "maps still in the rig, none of them used up");
                })
                .thenSucceed();
    }

    /** A server that gives maps no bonus has a window that says so of every slot, with a map in it and without, and no share moves. */
    @GameTest(template = FIELD, timeoutTicks = 200, batch = "ore_map_bonus")
    public static void whereMapsAreSwitchedOffTheWindowSaysSo(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(3, () -> {
                    double before = ServerConfig.RIG_ORE_MAP_BONUS.get();
                    ServerConfig.RIG_ORE_MAP_BONUS.set(0.0);
                    ServerConfig.invalidate();
                    try {
                        DrillingRigMenu menu = putIn(helper, OreMapItem.of(item(rig(helper).oresBelow().getLast())));
                        helper.assertTrue(menu.slots.get(0).hasItem() && !menu.slots.get(1).hasItem(), "the rig: one map in it");
                        for (int slot = 0; slot < DrillingRigBlockEntity.MAPS; slot++) {
                            helper.assertValueEqual(english(menu.mapLine(menu.slots.get(slot))), "Switched off in the server's config: does nothing", "what slot " + slot + " says");
                        }
                        helper.assertValueEqual(menu.oresBelow().stream().map(shown -> english(shown.share())).toList(), List.of("50%", "25%", "15%", "10%"),
                                "the shares in the window");
                        for (ItemStack map : List.of(menu.slots.get(0).getItem(), new ItemStack(ModItems.ORE_MAP.get()))) {
                            helper.assertValueEqual(tip(map), List.of("Switched off in the server's config: does nothing"), "what " + map + " itself says");
                        }
                        ItemStack inTheSlot = menu.slots.get(0).getItem();
                        List<Component> told = menu.mapTip(menu.slots.get(0), inTheSlot.getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL));
                        helper.assertValueEqual(told.stream().map(OreMapTests::english).filter(line -> line.startsWith("Switched off")).count(), 1L,
                                "times a map in a slot says that it is switched off");
                    } finally {
                        ServerConfig.RIG_ORE_MAP_BONUS.set(before);
                        ServerConfig.invalidate();
                    }
                    helper.assertTrue(tip(new ItemStack(ModItems.ORE_MAP.get())).getFirst().startsWith("No ore on it"), "with a bonus a map says what it is for");
                })
                .thenSucceed();
    }

    /**
     * A map put in or taken out while a batch is under way leaves that batch what it is and changes the one after it; the ore
     * whose turn it is stays one of the order, however long the order was before.
     */
    @GameTest(template = FIELD, timeoutTicks = 1600)
    public static void aMapChangesTheNextBatchAndNotTheOneUnderWay(GameTestHelper helper) {
        // A batch of redstone or lapis is four of it.
        ItemStack[] first = new ItemStack[1];
        ItemStack[] wanted = new ItemStack[1];
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(3, () -> NewMachineTests.fill(helper, HATCHES.fluidIn(), mud(2 * NewMachineTests.mudALot(helper))))
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, CONTROLLER);
                    helper.assertTrue(rig(helper).lot() > 0 && rig(helper).progressFraction() > 0.1, "a batch under way");
                })
                .thenExecute(() -> {
                    List<ChunkOres.Ore> below = rig(helper).oresBelow();
                    first[0] = below.getFirst().recipe().value().results().getFirst();
                    wanted[0] = below.get(1).recipe().value().results().getFirst();
                    Item more = wanted[0].getItem();
                    ResourceLocation making = rig(helper).making();
                    putIn(helper, OreMapItem.of(more), OreMapItem.of(more), OreMapItem.of(more));
                    // Four times twenty-five beside fifty: the third place of the order was the first ore's and is the second's now.
                    helper.assertValueEqual(rig(helper).oresBelow().get(1).share(), 20, "the second ore's share with three maps");
                    helper.assertValueEqual(rig(helper).making(), making, "what the batch under way makes");
                    // A turn far past the end of any order, as after a longer one: the rig has to find its place in this one.
                    NewMachineTests.load(helper, CONTROLLER, tag -> tag.putInt("Turn", 35 * 1_000 + 1));
                })
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, CONTROLLER);
                    helper.assertTrue(!held(helper).isEmpty(), "the batch is through");
                })
                .thenExecute(() -> helper.assertValueEqual(held(helper), Map.of(first[0].getItem(), first[0].getCount()), "what the batch under way brought up"))
                .thenWaitUntil(() -> {
                    NewMachineTests.power(helper, CONTROLLER);
                    helper.assertTrue(held(helper).values().stream().mapToInt(Integer::intValue).sum() > first[0].getCount(), "the next batch is through");
                })
                .thenExecute(() -> {
                    List<ChunkOres.Ore> now = rig(helper).oresBelow();
                    int[] order = ChunkOres.order(now);
                    helper.assertValueEqual(item(now.get(order[2])), wanted[0].getItem(), "the rig: the third place of the new order is the mapped ore's");
                    helper.assertValueEqual(held(helper), Map.of(first[0].getItem(), first[0].getCount(), wanted[0].getItem(), wanted[0].getCount()),
                            "what the batch after it brought up");
                    helper.assertValueEqual(rig(helper).saveWithoutMetadata(helper.getLevel().registryAccess()).getInt("Turn"), 3,
                            "the ore whose turn it is, a place in the order there is now");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ its slots

    /** A map goes in one a slot and nothing else does; no hatch, pipe or side of the rig feeds a map in, sees one or pulls one out. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void mapsGoInAndOutByHandAlone(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(3, () -> {
                    Item ore = item(rig(helper).oresBelow().getFirst());
                    ItemStack two = OreMapItem.of(ore).copyWithCount(2);
                    DrillingRigMenu menu = putIn(helper, two, new ItemStack(ore, 3), new ItemStack(Items.MAP));
                    helper.assertValueEqual(IntStream.range(0, 3).mapToObj(slot -> menu.slots.get(slot).getItem().getCount()).toList(), List.of(1, 1, 0),
                            "maps in the three slots after two maps, three ores and an empty map were offered");
                    int asked = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(4, 7, 4))) {
                        for (Direction side : Direction.values()) {
                            IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), side);
                            if (door == null) {
                                continue;
                            }
                            asked++;
                            ItemStack map = OreMapItem.of(ore);
                            for (int slot = 0; slot < door.getSlots(); slot++) {
                                helper.assertTrue(!door.getStackInSlot(slot).is(ModItems.ORE_MAP.get()), "a map is seen through " + pos.toShortString() + " " + side);
                                helper.assertTrue(door.insertItem(slot, map, true).getCount() == 1, "a map goes in through " + pos.toShortString() + " " + side);
                            }
                        }
                    }
                    helper.assertTrue(asked > 0, "the rig: no door for items at all");
                    helper.assertValueEqual(maps(helper), 2, "maps in the rig after every door was tried");
                    // And out again the way they came.
                    ServerPlayer player = LogicPadTests.testPlayer(helper);
                    DrillingRigMenu window = open(helper, player);
                    window.clicked(0, 0, ClickType.QUICK_MOVE, player);
                    helper.assertTrue(maps(helper) == 1 && player.getInventory().contains(OreMapItem.of(ore)), "a map taken out by hand");
                })
                .thenSucceed();
    }

    /**
     * Maps stay in the controller through a save, a wall that comes down and goes back up and a derrick of another size round it;
     * with the rig down they do nothing and can still be taken. The controller broken, or taken up with the Wrench, leaves them
     * beside it, each still for its ore, and none in what is placed again.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void mapsStayWithTheControllerAndDropWhenItGoes(GameTestHelper helper) {
        BlockPos frame = CORNER.offset(0, 3, 0);
        BlockPos wide = CORNER.offset(-1, 0, 0);
        Item[] ore = new Item[1];
        helper.assertTrue(MultiblockRigs.plantController(wide, DRILLING, MIN_STOP + 1).equals(CONTROLLER), "the rig: both sizes round one controller");
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, DRILLING, MIN_STOP, true))
                .thenExecuteAfter(3, () -> {
                    ore[0] = item(rig(helper).oresBelow().getLast());
                    putIn(helper, OreMapItem.of(ore[0]), OreMapItem.of(ore[0]));
                    Saves.reload(helper, CONTROLLER);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertValueEqual(maps(helper), 2, "maps after a load");
                    helper.assertValueEqual(rig(helper).mapState(0), MapState.FOUND, "what a map does after a load");
                    helper.setBlock(frame, Blocks.AIR);
                })
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(!rig(helper).isFormed(), "a beam is out of the derrick");
                    helper.assertValueEqual(maps(helper), 2, "maps in a rig that is down");
                    helper.assertValueEqual(rig(helper).mapState(0), MapState.NONE, "what they do there");
                    DrillingRigMenu menu = open(helper, LogicPadTests.testPlayer(helper));
                    helper.assertTrue(menu.slots.get(0).isActive() && !menu.slots.get(2).isActive(), "a slot with a map in it can be reached, an empty one is gone");
                    MachineFrameworkTests.assertWindowFits(helper, CONTROLLER, "a rig that is down with maps in it");
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(4, 7, 4))) {
                        if (!pos.equals(CONTROLLER)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                    NewMachineTests.build(helper, wide, DRILLING, MIN_STOP + 1, false);
                })
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(rig(helper).isFormed() && rig(helper).stop() == MIN_STOP + 1, "the larger derrick stands round the same controller");
                    helper.assertValueEqual(maps(helper), 2, "maps after the derrick grew");
                    // Its pipe is a block further on, so in one place of sixteen it stands in the next chunk, over other ores.
                    helper.assertValueEqual(rig(helper).mapState(1), rig(helper).oresBelow().stream().anyMatch(below -> item(below) == ore[0])
                            ? MapState.FOUND : MapState.NOT_BELOW, "what a map does in it");
                    helper.destroyBlock(CONTROLLER);
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(onTheFloor(helper, ore[0]), 2, "maps beside a controller that was broken");
                    helper.getEntities(EntityType.ITEM, CONTROLLER, 3).forEach(ItemEntity::discard);
                    helper.setBlock(CONTROLLER, ModBlocks.DRILLING_RIG.get());
                    helper.assertValueEqual(maps(helper), 0, "maps in the controller placed again");
                    rig(helper).maps().setStackInSlot(1, OreMapItem.of(ore[0]));
                    ServerPlayer player = LogicPadTests.testPlayer(helper);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
                    player.setPos(helper.absoluteVec(CONTROLLER.getCenter()));
                    LogicPadTests.rightClick(helper, player, CONTROLLER, true);
                    helper.assertBlockPresent(Blocks.AIR, CONTROLLER);
                    int kept = player.getInventory().items.stream().filter(stack -> OreMapItem.ore(stack) == ore[0]).mapToInt(ItemStack::getCount).sum();
                    helper.assertValueEqual(kept + onTheFloor(helper, ore[0]), 1, "maps after the controller was taken up with the Wrench");
                })
                .thenSucceed();
    }

    /** Every map says whose it is in its name, a map of nothing how to come by one, and one of an item that is gone is a map of nothing. */
    @GameTest(template = EMPTY)
    public static void aMapIsCalledAfterItsOre(GameTestHelper helper) {
        for (Item ore : ChunkOres.all(helper.getLevel().getRecipeManager())) {
            helper.assertValueEqual(english(OreMapItem.of(ore).getHoverName()), "Ore Map: " + english(new ItemStack(ore).getHoverName()), "what a map is called");
        }
        helper.assertValueEqual(english(ModItems.ORE_MAP.toStack().getHoverName()), "Ore Map", "what a map of nothing is called");
        ItemStack gone = OreMapItem.of(Items.COAL);
        gone.set(ModDataComponents.ORE.get(), ResourceLocation.fromNamespaceAndPath("some_mod", "gone"));
        helper.assertTrue(OreMapItem.ore(gone) == null, "a map of an item that is gone is for " + OreMapItem.ore(gone));
        helper.assertValueEqual(english(gone.getHoverName()), "Ore Map", "what a map of an item that is gone is called");
        ItemStack named = OreMapItem.of(Items.COAL);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Home"));
        helper.assertValueEqual(named.getHoverName().getString(), "Home", "a map with a name of its own");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what a lot takes

    /**
     * Every ore costs a rig the same time and mud, so no ore is a bargain, and the smallest Chemical Reactor, bare,
     * makes as much mud as the largest bare rig drinks. Since 2026-12-28 a rig is slower and uses more mud.
     */
    @GameTest(template = EMPTY)
    public static void theSmallestMudMakerKeepsTheLargestRigInMud(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        List<RecipeHolder<ChemicalRecipe>> drilling = manager.getAllRecipesFor(DRILLING.type());
        helper.assertTrue(drilling.size() >= 12, "drilling recipes: " + drilling.size());
        for (RecipeHolder<ChemicalRecipe> holder : drilling) {
            helper.assertValueEqual(holder.value().ticks(), 400, holder.id() + ": ticks a batch takes");
            helper.assertValueEqual(holder.value().fluidIngredients().getFirst().amount(), 250, holder.id() + ": mB of mud an operation takes");
        }
        double made = manager.getAllRecipesFor(ChemicalRecipe.Kind.REACTING.type()).stream().map(RecipeHolder::value)
                .filter(recipe -> recipe.fluidResults().stream().anyMatch(fluid -> fluid.is(ModFluids.DRILLING_MUD.source().get())))
                .mapToDouble(recipe -> (double) operations(ChemicalRecipe.Kind.REACTING, MIN_STOP) * recipe.fluidResults().getFirst().getAmount() / recipe.ticks())
                .max().orElseThrow(() -> new GameTestAssertException("no reaction makes mud"));
        double drunk = operations(DRILLING, MAX_STOP) * 250 / 400.0;
        helper.assertTrue(made >= drunk, "the smallest reactor makes " + made + " mB of mud a tick, the largest rig drinks " + drunk);
        helper.succeed();
    }

    /** An ore costs a bare rig of every size 200,000 FE, whichever it is: one of coal as much as one of redstone, which is four Redstone Dust. */
    @GameTest(template = EMPTY)
    public static void anOreCostsEveryRigTwoHundredThousandEnergy(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        Set<String> wrong = new TreeSet<>();
        int reckoned = 0;
        for (MultiblockPlan plan : MultiblockPlan.of(ModBlocks.DRILLING_RIG.get()).sizes()) {
            for (MultiblockPlan.Choice choice : plan.choices(manager)) {
                MultiblockPlan.Figures figures = plan.figures(choice);
                long price = figures.fe() * figures.ticks() / figures.lot();
                if (price != 200_000) {
                    wrong.add("a rig of " + plan.sizeName().getString() + " pays " + price + " FE an ore");
                }
                reckoned++;
            }
        }
        helper.assertTrue(reckoned >= 3 * 12, "the rig: only " + reckoned + " ores were reckoned");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static int operations(ChemicalRecipe.Kind kind, int stop) {
        Block block = ModBlocks.plant(kind);
        if (block instanceof EntityBlock made && made.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof LotMachineBlockEntity machine) {
            return machine.operationsAt(stop);
        }
        throw new GameTestAssertException(block + " works no lots");
    }

    // ------------------------------------------------------------------ helpers

    private static Item item(ChunkOres.Ore ore) {
        return ore.recipe().value().results().getFirst().getItem();
    }

    private static FluidStack mud(int amount) {
        return new FluidStack(ModFluids.DRILLING_MUD.source().get(), amount);
    }

    private static DrillingRigBlockEntity rig(GameTestHelper helper) {
        return NewMachineTests.rig(helper, CONTROLLER);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, HatchBlockEntity.class);
    }

    private static Map<Item, Integer> held(GameTestHelper helper) {
        IItemHandler slots = hatch(helper, HATCHES.itemOut()).items();
        Map<Item, Integer> held = new HashMap<>();
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ItemStack stack = slots.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                held.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return held;
    }

    private static int maps(GameTestHelper helper) {
        return IntStream.range(0, DrillingRigBlockEntity.MAPS).map(slot -> rig(helper).maps().getStackInSlot(slot).getCount()).sum();
    }

    private static List<MapState> states(DrillingRigMenu menu) {
        return menu.slots.stream().limit(DrillingRigBlockEntity.MAPS).map((Slot slot) -> menu.mapState(slot)).toList();
    }

    private static int onTheFloor(GameTestHelper helper, Item ore) {
        return helper.getEntities(EntityType.ITEM, CONTROLLER, 3).stream().map(ItemEntity::getItem)
                .filter(stack -> OreMapItem.ore(stack) == ore).mapToInt(ItemStack::getCount).sum();
    }

    /** The rig's window as a player opens it, with a click on its controller. */
    private static DrillingRigMenu open(GameTestHelper helper, ServerPlayer player) {
        player.setPos(helper.absoluteVec(CONTROLLER.getCenter()));
        LogicPadTests.rightClick(helper, player, CONTROLLER, false);
        if (player.containerMenu instanceof DrillingRigMenu menu) {
            return menu;
        }
        throw new GameTestAssertException("a click on the rig opens " + player.containerMenu);
    }

    /** Shift-clicked into the rig's window out of a player's inventory. */
    private static DrillingRigMenu putIn(GameTestHelper helper, ItemStack... stacks) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        for (int index = 0; index < stacks.length; index++) {
            player.getInventory().setItem(9 + index, stacks[index].copy());
        }
        DrillingRigMenu menu = open(helper, player);
        for (Slot slot : menu.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() >= 9 && slot.hasItem()) {
                menu.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
            }
        }
        return menu;
    }

    /** What a map says of itself under its name. */
    private static List<String> tip(ItemStack map) {
        List<Component> tip = new ArrayList<>();
        map.getItem().appendHoverText(map, Item.TooltipContext.EMPTY, tip, TooltipFlag.NORMAL);
        return tip.stream().map(OreMapTests::english).toList();
    }

    private static String english(Component text) {
        return NewMachineTests.english(text);
    }
}
