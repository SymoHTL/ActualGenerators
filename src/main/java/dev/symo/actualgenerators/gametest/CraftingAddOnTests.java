package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.DepotList;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.network.CraftingGridPayload;
import dev.symo.actualgenerators.network.CraftingRecipePayload;
import dev.symo.actualgenerators.network.DepotListPayload;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CraftingGrid.Look;
import dev.symo.actualgenerators.storage.CraftingGrid.State;
import dev.symo.actualgenerators.storage.CraftingGrid;
import dev.symo.actualgenerators.storage.CraftingGrids;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.StoreAddOn;
import io.netty.buffer.Unpooled;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * The Crafting Add-on of a Depot: a craft takes what is marked and no more, out of the Depot and the inventory as its switch says, and
 * all of what comes of it is somewhere. The windows' lines are measured in {@link StoreAddOnTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CraftingAddOnTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int STANDS = 5;
    private static final long SEED = 20_270_102L;

    private CraftingAddOnTests() {
    }

    // ------------------------------------------------------------------ rigs

    /** A Depot five wide with so many empty Crates and a Crafting Add-on. */
    private static StoreRigs.Store depot(GameTestHelper helper, BlockPos corner, int crates, StoreAddOn... others) {
        StoreRigs.Store rig = StoreRigs.depot(helper, corner, 5).with(StoreAddOn.CRAFTING).with(others);
        int laid = 0;
        for (BlockPos pos : rig.inside()) {
            if (laid++ < crates) {
                StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0);
            }
        }
        return rig.lay(HatchKind.ITEM);
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, name);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        // Within reach of the Depot, and what falls down beside them lies on the test's own floor.
        player.setPos(helper.absolutePos(CORNER.offset(2, 1, 6)).getBottomCenter());
        return player;
    }

    private static void put(GameTestHelper helper, DepotBlockEntity depot, ItemStack stack, int count) {
        helper.assertValueEqual(depot.stock().insert(stack, count, false), count, "the rig: " + stack + " that went in");
    }

    private static void put(GameTestHelper helper, DepotBlockEntity depot, Item item, int count) {
        put(helper, depot, new ItemStack(item), count);
    }

    private static long held(DepotBlockEntity depot, Item item) {
        return depot.stock().held(new ItemStack(item));
    }

    private static void emptyOut(DepotStock stock) {
        for (DepotStock.Holding holding : List.copyOf(stock.holdings())) {
            while (holding.count() > 0 && stock.extract(holding, 0, Integer.MAX_VALUE, false) > 0) {
                // Again: what a kind has may be more than an int counts.
            }
        }
    }

    private static RecipeHolder<?> recipe(GameTestHelper helper, String id) {
        return helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse(id))
                .orElseThrow(() -> new GameTestAssertException("the rig: no recipe " + id));
    }

    /** Everything there is in the Depot, on the player and on the floor, by what it is; for a Depot that compresses a metal in its smallest pieces. */
    private static Map<String, Long> all(GameTestHelper helper, ServerPlayer player, DepotBlockEntity depot) {
        Map<String, Long> all = new TreeMap<>();
        boolean packs = depot.stock().compresses();
        for (DepotStock.Holding holding : depot.stock().holdings()) {
            add(helper, all, packs, holding.family().forms().getFirst(), holding.count());
            add(helper, all, packs, holding.oddOnes(), holding.odd());
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            add(helper, all, packs, inventory.getItem(slot), inventory.getItem(slot).getCount());
        }
        add(helper, all, packs, player.containerMenu.getCarried(), player.containerMenu.getCarried().getCount());
        Plot.all(helper, ItemEntity.class).forEach(item -> add(helper, all, packs, item.getItem(), item.getItem().getCount()));
        return all;
    }

    private static void add(GameTestHelper helper, Map<String, Long> all, boolean packs, ItemStack stack, long count) {
        if (stack.isEmpty() || count == 0) {
            return;
        }
        ItemFamily family = packs ? ItemFamily.of(helper.getLevel(), stack) : ItemFamily.alone(stack);
        ItemStack small = family.forms().getFirst();
        all.merge(BuiltInRegistries.ITEM.getKey(small.getItem()) + (small.getComponentsPatch().isEmpty() ? "" : small.getComponentsPatch().toString()),
                count * family.unit(family.formOf(stack)), Long::sum);
        all.values().removeIf(sum -> sum == 0);
    }

    /** The items each cell is left with, as the recipe itself says it. */
    private static List<ItemStack> leftovers(Look look, CraftingRecipe recipe) {
        return recipe.getRemainingItems(CraftingInput.ofPositioned(CraftingGrid.SIDE, CraftingGrid.SIDE, look.shown()).input()).stream()
                .filter(stack -> !stack.isEmpty()).toList();
    }

    // ------------------------------------------------------------------ every recipe

    /**
     * Every crafting recipe there is, at a Depot that compresses and at one that does not, with its ingredients strewn over the Depot and
     * the inventory at random: one craft and then a stack of them. After each there is what was there before, less what the grid showed,
     * and what the recipe makes and leaves. It comes out of the side the one switch names first and goes where the other says.
     */
    @GameTest(template = FIELD, timeoutTicks = 800)
    public static void everyRecipeTakesWhatTheGridShowsAndNothingIsLostOrDoubled(GameTestHelper helper) {
        List<StoreRigs.Store> rigs = List.of(depot(helper, new BlockPos(2, 1, 2), 27), depot(helper, new BlockPos(12, 1, 2), 27, StoreAddOn.COMPRESSION));
        ServerPlayer player = player(helper, "ag-recipes");
        List<RecipeHolder<?>> recipes = helper.getLevel().getRecipeManager().getRecipes().stream().filter(CraftingGrid::canMark).toList();
        int ticks = 100;
        Every every = new Every(helper, player, RandomSource.create(SEED));
        int[] next = {0};
        helper.startSequence()
                .thenIdle(STANDS)
                .thenExecuteFor(ticks, () -> {
                    for (int one = 0; one <= recipes.size() / ticks && next[0] < recipes.size(); one++) {
                        RecipeHolder<?> holder = recipes.get(next[0]++);
                        rigs.forEach(rig -> every.play(holder, rig.depot()));
                    }
                })
                .thenExecute(() -> {
                    ActualGenerators.LOGGER.info("[prop] the crafting grid: {} recipes, {} crafts and {} stacks of them, {} refused, states {}", next[0], every.crafts, every.stacks,
                            every.refused, every.states);
                    // Two of the game's own, at two Depots; among many mods a few in a thousand.
                    helper.assertTrue(every.picky.size() <= Math.max(4, 2 * next[0] / 500), "the rig: " + every.picky.size() + " recipes do not take what they say they take: " + every.picky);
                    helper.assertTrue(every.unlucky.size() <= next[0] / 5000, every.unlucky.size() + " recipes say that something is missing with all there is to them: " + every.unlucky);
                    ActualGenerators.LOGGER.info("[prop] the crafting grid: {} recipes do not take what they say, {} are missing something that could have been laid another way, {} make"
                            + " more than a Depot holds", every.picky.size(), every.unlucky.size(), every.tooLarge);
                    every.wrong.stream().limit(300).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
                    helper.assertTrue(every.wrong.isEmpty(), every.wrong.size() + " wrong: " + every.wrong.stream().limit(5).toList());
                    helper.assertTrue(next[0] > 800 && every.crafts > next[0] && every.refused > 100, "the rig: " + next[0] + " recipes, " + every.crafts + " crafts, " + every.refused
                            + " refused");
                })
                .thenSucceed();
    }

    /** One recipe after another, and what was wrong with any. */
    private static final class Every {
        private final GameTestHelper helper;
        private final ServerPlayer player;
        private final RandomSource random;
        private final List<String> wrong = new ArrayList<>();
        private final Map<State, Integer> states = new TreeMap<>();
        private int crafts;
        private int stacks;
        private int refused;
        private final List<String> picky = new ArrayList<>();
        private final List<String> unlucky = new ArrayList<>();
        private int tooLarge;

        private Every(GameTestHelper helper, ServerPlayer player, RandomSource random) {
            this.helper = helper;
            this.player = player;
            this.random = random;
        }

        private void play(RecipeHolder<?> holder, DepotBlockEntity depot) {
            CraftingRecipe recipe = (CraftingRecipe) holder.value();
            DepotStock stock = depot.stock();
            emptyOut(stock);
            player.getInventory().clearContent();
            Plot.all(helper, ItemEntity.class).forEach(Entity::discard);
            CraftingGrid grid = new CraftingGrid();
            boolean depotFirst = random.nextBoolean();
            boolean intoInventory = random.nextBoolean();
            if (!depotFirst) {
                grid.turnSource();
            }
            if (!intoInventory) {
                grid.turnTarget();
            }
            boolean plenty = random.nextInt(4) > 0;
            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] options = ingredient.getItems();
                if (!ingredient.isEmpty() && options.length == 0) {
                    // A tag of other mods' things, none of which is here.
                    return;
                }
                if (!ingredient.isEmpty()) {
                    ItemStack option = options[random.nextInt(options.length)];
                    strew(stock, option, plenty ? 1 + random.nextInt(3) : random.nextInt(2));
                }
            }
            String name = holder.id() + (stock.compresses() ? " with" : " without") + " Compression, " + (depotFirst ? "Depot" : "inventory") + " first, into the "
                    + (intoInventory ? "inventory" : "Depot") + ": ";
            if (!grid.mark(holder)) {
                wrong.add(name + "it cannot be marked");
                return;
            }
            Look look = grid.look(player, depot);
            states.merge(look.state(), 1, Integer::sum);
            CraftingInput laid = CraftingInput.ofPositioned(CraftingGrid.SIDE, CraftingGrid.SIDE, look.shown()).input();
            if (plenty && look.state() == State.NO_RECIPE && (!recipe.matches(laid, helper.getLevel()) || recipe.assemble(laid, helper.getLevel().registryAccess()).isEmpty())) {
                // One that says what it takes and then asks for more: a map that is not at its largest yet. Or one that makes a thing of a mod that is not here.
                picky.add(name);
            } else if (plenty && look.state() == State.DEPOT_FULL && !intoInventory && stock.insert(look.result(), look.result().getCount(), true) < look.result().getCount()) {
                // Nine of a block that is more by itself than the whole Depot holds.
                tooLarge++;
            } else if (plenty && look.state() == State.MISSING && stock.compresses() && look.anyOf() != 0) {
                // A nugget of any steel came out of the one ingot there is for the cell that takes an ingot of any: it could have been laid another way.
                unlucky.add(name);
                return;
            } else if (plenty && look.state() != State.READY) {
                wrong.add(name + "with all there is to it, it says " + look.state() + " to " + look.shown() + ", missing " + look.missing());
                return;
            }
            one(name, recipe, grid, look, depot, depotFirst, intoInventory);
            aStack(name + "a stack of it: ", recipe, grid, depot, intoInventory);
        }

        private void strew(DepotStock stock, ItemStack option, int count) {
            ItemStack one = option.copyWithCount(1);
            for (int piece = 0; piece < count; piece++) {
                if (random.nextBoolean() || !player.getInventory().add(one.copy())) {
                    if (stock.insert(one, 1, false) != 1) {
                        // No Crate takes one that holds something: such a one is carried.
                        player.getInventory().add(one.copy());
                    }
                }
            }
        }

        private int carried(ItemStack one) {
            return player.getInventory().items.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, one)).mapToInt(ItemStack::getCount).sum();
        }

        private void one(String name, CraftingRecipe recipe, CraftingGrid grid, Look look, DepotBlockEntity depot, boolean depotFirst, boolean intoInventory) {
            Map<String, Long> wanted = all(helper, player, depot);
            List<ItemStack> leftovers = look.state() == State.READY ? leftovers(look, recipe) : List.of();
            List<ItemStack> kinds = new ArrayList<>();
            List<Long> inDepot = new ArrayList<>();
            List<Integer> onThem = new ArrayList<>();
            for (ItemStack shown : look.shown()) {
                if (!shown.isEmpty() && kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, shown))) {
                    kinds.add(shown);
                    inDepot.add(depot.stock().held(shown));
                    onThem.add(carried(shown));
                }
            }
            Map<String, Long> before = all(helper, player, depot);
            int resultsBefore = carried(look.result());
            int made = grid.craft(player, depot, false);
            if (made != (look.state() == State.READY ? 1 : 0)) {
                wrong.add(name + "it says " + look.state() + " and makes " + made);
                return;
            }
            boolean lacks = look.missing().stream().anyMatch(count -> count > 0);
            if (lacks != (look.state() == State.MISSING) && look.state() != State.NO_RECIPE || lacks && look.enough() > 0) {
                wrong.add(name + "it says " + look.state() + ", enough for " + look.enough() + " and misses " + look.missing());
            }
            if (made == 0) {
                refused++;
            } else {
                crafts++;
                look.shown().forEach(shown -> add(helper, wanted, depot.stock().compresses(), shown, -1));
                add(helper, wanted, depot.stock().compresses(), look.result(), look.result().getCount());
                leftovers.forEach(left -> add(helper, wanted, depot.stock().compresses(), left, left.getCount()));
            }
            Map<String, Long> now = all(helper, player, depot);
            withoutPresents(now, before, wanted);
            if (!areSame(now, wanted, look.result())) {
                wrong.add(name + "after " + made + " of " + look.shown() + " there is " + now + " and not " + wanted);
                return;
            }
            boolean turnsIntoItself = made == 0 || depot.stock().compresses()
                    || kinds.stream().anyMatch(kind -> ItemStack.isSameItem(kind, look.result()) || leftovers.stream().anyMatch(left -> ItemStack.isSameItem(left, kind)));
            for (int index = 0; index < kinds.size() && !turnsIntoItself; index++) {
                ItemStack kind = kinds.get(index);
                long needs = look.shown().stream().filter(shown -> ItemStack.isSameItemSameComponents(shown, kind)).count();
                long out = depotFirst ? Math.min(needs, inDepot.get(index)) : Math.max(0, needs - onThem.get(index));
                if (depot.stock().held(kind) != inDepot.get(index) - out) {
                    wrong.add(name + needs + " of " + kind + " with " + inDepot.get(index) + " in the Depot and " + onThem.get(index) + " carried leave "
                            + depot.stock().held(kind) + " in the Depot");
                }
            }
            boolean asItWas = now.equals(wanted);
            if (!turnsIntoItself && asItWas && carried(look.result()) - resultsBefore != (intoInventory ? look.result().getCount() : 0)) {
                wrong.add(name + "its result is not where the switch says");
            }
        }

        /** Whether it makes another thing every time: a box with a number of its own. */
        private boolean byChance(CraftingRecipe recipe, Look look) {
            CraftingInput input = CraftingInput.ofPositioned(CraftingGrid.SIDE, CraftingGrid.SIDE, look.shown()).input();
            return !ItemStack.matches(recipe.assemble(input, helper.getLevel().registryAccess()), recipe.assemble(input, helper.getLevel().registryAccess()));
        }

        /** Another mod may hand out a thing of its own for a craft, its guide to whoever makes its first block: what was neither there nor is wanted is no business of the grid. */
        private static void withoutPresents(Map<String, Long> now, Map<String, Long> before, Map<String, Long> wanted) {
            now.keySet().removeIf(kind -> !before.containsKey(kind) && !wanted.containsKey(kind) && !wanted.keySet().stream().map(Every::itemOf).toList().contains(itemOf(kind)));
        }

        /** The same of everything; of what was made as many, whatever its mod wrote on each while it was made: who made it, a number of its own. */
        private static boolean areSame(Map<String, Long> now, Map<String, Long> wanted, ItemStack made) {
            String item = BuiltInRegistries.ITEM.getKey(made.getItem()).toString();
            Predicate<String> isMade = kind -> itemOf(kind).equals(item);
            return now.equals(wanted) || made(now, isMade) == made(wanted, isMade) && without(now, isMade).equals(without(wanted, isMade));
        }

        private static long made(Map<String, Long> kinds, Predicate<String> isMade) {
            return kinds.entrySet().stream().filter(kind -> isMade.test(kind.getKey())).mapToLong(Map.Entry::getValue).sum();
        }

        private static Map<String, Long> without(Map<String, Long> kinds, Predicate<String> isMade) {
            Map<String, Long> others = new TreeMap<>(kinds);
            others.keySet().removeIf(isMade);
            return others;
        }

        private static String itemOf(String kind) {
            return kind.contains("{") ? kind.substring(0, kind.indexOf('{')) : kind;
        }

        private void aStack(String name, CraftingRecipe recipe, CraftingGrid grid, DepotBlockEntity depot, boolean intoInventory) {
            Look look = grid.look(player, depot);
            if (look.state() != State.READY) {
                return;
            }
            Map<String, Long> before = all(helper, player, depot);
            Map<String, Long> there = Map.copyOf(before);
            List<ItemStack> leftovers = leftovers(look, recipe);
            ItemStack result = look.result();
            boolean byChance = byChance(recipe, look);
            int made = grid.craft(player, depot, true);
            boolean aTool = leftovers.stream().anyMatch(left -> look.shown().stream().anyMatch(shown -> ItemStack.isSameItem(shown, left)));
            long most = Math.min(Math.max(1, result.getMaxStackSize() / result.getCount()), aTool || look.anyOf() != 0 ? Long.MAX_VALUE : look.enough());
            if (made < 1 || made > most || look.anyOf() == 0 && !aTool && !byChance && made < most && player.getInventory().getFreeSlot() >= 0) {
                wrong.add(name + "made " + made + " times of at most " + most + ", with enough for " + look.enough());
            }
            stacks++;
            Map<String, Long> now = all(helper, player, depot);
            if (look.anyOf() == 0 && !aTool) {
                boolean packs = depot.stock().compresses();
                look.shown().forEach(shown -> add(helper, before, packs, shown, -made));
                add(helper, before, packs, result, (long) made * result.getCount());
                leftovers.forEach(left -> add(helper, before, packs, left, (long) made * left.getCount()));
                withoutPresents(now, there, before);
                if (!areSame(now, before, result)) {
                    wrong.add(name + "after " + made + " there is " + now + " and not " + before);
                }
            } else if (!depot.stock().compresses()) {
                // What one cell takes may be another thing each time: all pieces together are as many as they have to be.
                long cells = look.shown().stream().filter(shown -> !shown.isEmpty()).count();
                long left = leftovers.stream().mapToInt(ItemStack::getCount).sum();
                long pieces = before.values().stream().mapToLong(Long::longValue).sum() + made * (result.getCount() + left - cells);
                long are = now.values().stream().mapToLong(Long::longValue).sum();
                if (are != pieces) {
                    wrong.add(name + "after " + made + " there are " + are + " pieces and not " + pieces + ": " + now);
                }
            }
        }
    }

    /**
     * Nine cells that take one thing, any of two, of three or of four, with just as much there as they need: some way to lay it always
     * fits, and it is found. Mutation: the cells choose from the first to the last.
     *
     * <p>With a Compression Add-on a nugget that is laid may come out of an ingot, and that ingot is there for no other cell. Mutation: a cell
     * looks at what the others take of the same form alone.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aCellThatTakesOneThingGetsItBeforeThoseThatTakeAny(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, new BlockPos(2, 1, 2), 9);
        StoreRigs.Store packing = depot(helper, new BlockPos(12, 1, 2), 9, StoreAddOn.COMPRESSION);
        ServerPlayer player = player(helper, "ag-any-of");
        List<Item> kinds = List.of(Items.WHITE_CONCRETE, Items.ORANGE_CONCRETE, Items.MAGENTA_CONCRETE, Items.LIGHT_BLUE_CONCRETE);
        List<Ingredient> takes = IntStream.rangeClosed(1, kinds.size()).mapToObj(many -> Ingredient.of(kinds.subList(0, many).toArray(Item[]::new))).toList();
        RandomSource random = RandomSource.create(SEED);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            List<String> wrong = new ArrayList<>();
            for (int round = 0; round < 100; round++) {
                NonNullList<Ingredient> cells = NonNullList.withSize(CraftingGrid.CELLS, Ingredient.EMPTY);
                List<Item> supply = new ArrayList<>();
                for (int cell = 0; cell < CraftingGrid.CELLS; cell++) {
                    int many = 1 + random.nextInt(kinds.size());
                    cells.set(cell, takes.get(many - 1));
                    supply.add(kinds.get(random.nextInt(many)));
                }
                RecipeHolder<?> holder = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "any_of_" + round), new ShapedRecipe("",
                        CraftingBookCategory.MISC, new ShapedRecipePattern(CraftingGrid.SIDE, CraftingGrid.SIDE, cells, Optional.empty()), new ItemStack(Items.STONE)));
                CompressedFormsTests.with(helper, List.of(holder), () -> {
                    player.getInventory().clearContent();
                    for (Item item : supply) {
                        if (random.nextBoolean()) {
                            put(helper, depot, item, 1);
                        } else {
                            player.getInventory().add(new ItemStack(item));
                        }
                    }
                    CraftingGrid grid = new CraftingGrid();
                    helper.assertTrue(grid.mark(holder), "the rig: a recipe of nine that take any of several can be marked");
                    Look look = grid.look(player, depot);
                    if (look.state() != State.READY || grid.craft(player, depot, false) != 1 || player.getInventory().countItem(Items.STONE) != 1) {
                        wrong.add(cells.stream().map(one -> one.getItems().length).toList() + " of " + supply + ": " + look.state() + ", " + look.shown() + " missing " + look.missing());
                    }
                    emptyOut(depot.stock());
                });
            }
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " of 100 are not laid as they fit, the first takes any of so many in each cell: " + wrong.stream().limit(2).toList());

            // A nugget of any metal and an ingot of any: one iron ingot is there, which has nuggets too, and one of gold.
            ItemFamily iron = ItemFamily.of(helper.getLevel(), new ItemStack(Items.IRON_INGOT));
            DepotBlockEntity packs = packing.depot();
            put(helper, packs, Items.IRON_INGOT, 1);
            put(helper, packs, Items.IRON_NUGGET, 1);
            put(helper, packs, Items.GOLD_INGOT, 1);
            helper.assertValueEqual(packs.stock().holding(iron).count(), 10L, "the rig: iron in the Depot that packs, in nuggets");
            List<RecipeHolder<?>> recipes = new ArrayList<>(helper.getLevel().getRecipeManager().getRecipes());
            RecipeHolder<?> both = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "nuggets_and_ingot"), new ShapelessRecipe("", CraftingBookCategory.MISC,
                    new ItemStack(Items.STONE), NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.IRON_NUGGET, Items.GOLD_NUGGET), Ingredient.of(Items.IRON_NUGGET, Items.GOLD_NUGGET),
                    Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT))));
            recipes.add(both);
            CompressedFormsTests.with(helper, recipes, () -> {
                CraftingGrid grid = new CraftingGrid();
                helper.assertTrue(grid.mark(both), "the rig: two nuggets and an ingot can be marked");
                Look look = grid.look(player, packs);
                helper.assertValueEqual(look.state(), State.READY, "two nuggets and an ingot out of an iron ingot, an iron nugget and a gold ingot, laid as " + look.shown());
            });
        }).thenSucceed();
    }

    /**
     * A stack is made of what was there when the result was clicked, and never of what that press itself made: a template out of one template is one
     * more, whatever diamonds there are, and a hundred ingots that become blocks in the Crates they come from are eleven. Mutation: what
     * was made is counted again.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPressMakesNothingOfWhatItMade(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 9, StoreAddOn.COMPRESSION);
        ServerPlayer player = player(helper, "ag-once");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            for (boolean intoInventory : new boolean[]{true, false}) {
                String where = intoInventory ? " into the inventory" : " into the Depot";
                emptyOut(depot.stock());
                player.getInventory().clearContent();
                put(helper, depot, Items.DIAMOND, 200);
                put(helper, depot, Items.NETHERRACK, 50);
                if (intoInventory) {
                    player.getInventory().add(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2));
                } else {
                    put(helper, depot, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2);
                }
                CraftingGrid grid = new CraftingGrid();
                if (!intoInventory) {
                    grid.turnTarget();
                }
                helper.assertTrue(grid.mark(recipe(helper, "minecraft:netherite_upgrade_smithing_template")), "the rig: a template can be marked");
                helper.assertValueEqual(grid.look(player, depot).enough(), 2L, "crafts there is enough for with two templates");
                helper.assertValueEqual(grid.craft(player, depot, true), 2, "templates made of two with one press," + where);
                helper.assertValueEqual(held(depot, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) + player.getInventory().countItem(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), 4L,
                        "templates after it," + where);
                helper.assertValueEqual(held(depot, Items.DIAMOND), 186L, "diamonds left," + where);
            }
            emptyOut(depot.stock());
            put(helper, depot, Items.IRON_INGOT, 100);
            CraftingGrid grid = new CraftingGrid();
            grid.turnTarget();
            helper.assertTrue(grid.mark(recipe(helper, "minecraft:iron_block")), "the rig: an iron block can be marked");
            helper.assertValueEqual(grid.craft(player, depot, true), 11, "blocks made of a hundred ingots with one press, into the Crates they come from");
            helper.assertValueEqual(held(depot, Items.IRON_INGOT), 100L, "ingots there after it");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ where things come from and go

    /** Milk of the Depot leaves its bucket in the Depot, milk of the inventory in the inventory; without room there, in the inventory, and at last on the floor. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatACraftLeavesGoesWhereItsItemCameFrom(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 6);
        ServerPlayer player = player(helper, "ag-leaves");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            for (Item item : List.of(Items.SUGAR, Items.EGG, Items.WHEAT)) {
                put(helper, depot, item, 64);
            }
            put(helper, depot, Items.MILK_BUCKET, 2);
            player.getInventory().add(new ItemStack(Items.MILK_BUCKET));
            CraftingGrid grid = new CraftingGrid();
            helper.assertTrue(grid.mark(recipe(helper, "minecraft:cake")), "the rig: a cake can be marked");
            helper.assertValueEqual(grid.craft(player, depot, false), 1, "cakes made of milk of both");
            helper.assertValueEqual(held(depot, Items.BUCKET), 2L, "buckets in the Depot, whose milk two of them had");
            helper.assertValueEqual(player.getInventory().countItem(Items.BUCKET), 1, "buckets in the inventory, which had one");
            helper.assertValueEqual(player.getInventory().countItem(Items.CAKE), 1, "cakes in the inventory");

            // Its Crates are all in use now: milk, sugar, eggs, wheat, and two of dirt. A bucket of the Depot's milk has no place in it.
            depot.stock().extract(depot.stock().holdingOf(new ItemStack(Items.BUCKET)), 0, 64, false);
            put(helper, depot, Items.MILK_BUCKET, 20);
            put(helper, depot, Items.DIRT, 1);
            put(helper, depot, Items.STONE, 1);
            helper.assertValueEqual(depot.stock().emptyCrates(), 0, "the rig: empty Crates");
            player.getInventory().clearContent();
            helper.assertValueEqual(grid.craft(player, depot, false), 1, "cakes with no Crate for a bucket");
            helper.assertValueEqual(held(depot, Items.BUCKET), 0L, "the rig: buckets in the Depot");
            helper.assertValueEqual(player.getInventory().countItem(Items.BUCKET), 3, "buckets in the inventory when the Depot has no room");

            player.getInventory().clearContent();
            for (int slot = 0; slot < player.getInventory().items.size() - 1; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            helper.assertValueEqual(grid.craft(player, depot, false), 1, "cakes with one free slot");
            helper.assertValueEqual(player.getInventory().countItem(Items.CAKE), 1, "the cake has that slot");
            helper.assertValueEqual(Plot.all(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.BUCKET)).mapToInt(ItemStack::getCount).sum(), 3,
                    "buckets on the floor when neither has room");
        }).thenSucceed();
    }

    /** Without room for the result nothing is taken and the window says why: into a full inventory, and into a Depot with no Crate for it. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withNoRoomForTheResultNothingIsTaken(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 2);
        ServerPlayer player = player(helper, "ag-room");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            put(helper, depot, Items.OAK_PLANKS, 64);
            put(helper, depot, Items.DIRT, 1);
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            CraftingGrid grid = new CraftingGrid();
            grid.mark(recipe(helper, "minecraft:stick"));
            Map<String, Long> before = all(helper, player, depot);
            for (State wanted : List.of(State.INVENTORY_FULL, State.DEPOT_FULL)) {
                helper.assertValueEqual(grid.look(player, depot).state(), wanted, "what is said of sticks with no room");
                helper.assertValueEqual(grid.craft(player, depot, false) + grid.craft(player, depot, true), 0, "sticks made with no room");
                helper.assertValueEqual(all(helper, player, depot), before, "what there is after a craft with no room, " + wanted);
                grid.turnTarget();
            }
            // Room for two crafts out of sixteen: as many are made, and no more is taken.
            player.getInventory().setItem(5, new ItemStack(Items.STICK, 55));
            helper.assertValueEqual(grid.look(player, depot).state(), State.READY, "what is said with room for nine sticks more");
            helper.assertValueEqual(grid.craft(player, depot, true), 2, "times four sticks are made with room for nine");
            helper.assertValueEqual(held(depot, Items.OAK_PLANKS), 60L, "planks left");
            helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 63, "sticks carried");
        }).thenSucceed();
    }

    /**
     * Hammers of a Depot: a stack of dust is made with one after another, the most worn first, each a use older after every one and gone
     * with its last. One that is enchanted or has a name is left alone unless it is the one that is marked.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aToolIsUsedUpOneAfterAnotherTheMostWornFirst(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-tools");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            RecipeHolder<?> dust = helper.getLevel().getRecipeManager().getRecipes().stream().filter(holder -> holder.id().getNamespace().equals(ActualGenerators.MODID)
                    && holder.id().getPath().startsWith("hammer/") && CraftingGrid.canMark(holder)
                    && holder.value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(new ItemStack(Items.IRON_INGOT)))).findFirst()
                    .orElseThrow(() -> new GameTestAssertException("the rig: no hammer recipe with iron"));
            Item hammer = ModItems.HAMMER.get();
            ItemStack named = new ItemStack(hammer);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
            named.setDamageValue(50);
            put(helper, depot, Items.IRON_INGOT, 64);
            put(helper, depot, named, 1);
            CraftingGrid grid = new CraftingGrid();
            grid.mark(dust);
            helper.assertValueEqual(grid.look(player, depot).state(), State.MISSING, "what is said with a named hammer alone");
            helper.assertValueEqual(grid.craft(player, depot, false), 0, "dust made with a named hammer that nobody marked");
            ItemStack worn = new ItemStack(hammer);
            int last = worn.getMaxDamage();
            worn.setDamageValue(last - 3);
            put(helper, depot, worn, 1);
            put(helper, depot, hammer, 1);
            player.getInventory().add(new ItemStack(hammer));
            ItemStack result = grid.look(player, depot).result();
            helper.assertValueEqual(grid.look(player, depot).shown().stream().filter(shown -> shown.is(hammer)).findFirst().orElseThrow().getDamageValue(), last - 3,
                    "how worn the hammer is that is taken first");
            helper.assertValueEqual(grid.craft(player, depot, true), 64 / result.getCount(), "times a stack of dust is made");
            int older = 64 / result.getCount() - 3;
            List<Integer> left = new ArrayList<>();
            for (DepotStock.Holding holding : depot.stock().holdings()) {
                ItemStack one = holding.family().forms().getFirst();
                if (one.is(hammer) && !one.has(DataComponents.CUSTOM_NAME)) {
                    for (long count = 0; count < holding.count(); count++) {
                        left.add(one.getDamageValue());
                    }
                }
            }
            player.getInventory().items.stream().filter(stack -> stack.is(hammer)).forEach(stack -> left.add(stack.getDamageValue()));
            Collections.sort(left);
            helper.assertValueEqual(left, List.of(0, older), "how worn the two hammers are that are left: the first is used up, and one of the others has done the rest");
            helper.assertValueEqual(depot.stock().held(named), 1L, "the named hammer is still there, untouched");

            put(helper, depot, Items.IRON_INGOT, 1);
            CraftingGrid own = new CraftingGrid();
            for (int cell = 0; cell < 2; cell++) {
                own.mark(cell, cell == 0 ? named : new ItemStack(Items.IRON_INGOT));
            }
            helper.assertValueEqual(own.craft(player, depot, false), 1, "dust made with the named hammer once it is the one that is marked");
            helper.assertValueEqual(depot.stock().held(named), 0L, "the named hammer as it was");
            ItemStack older2 = named.copy();
            older2.setDamageValue(51);
            helper.assertValueEqual(depot.stock().held(older2), 1L, "and a use older, back in the Depot");
            helper.assertTrue(ItemStack.isSameItemSameComponents(own.look(player, depot).shown().getFirst(), older2), "and its mark is the hammer as it is now");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the marks

    /**
     * A recipe out of a recipe viewer comes in as its id: one of another kind and one that does not exist mark nothing. Each ingredient is
     * what there is most of, stays that while there is any, and goes on with the next. What is missing is counted cell by cell.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aRecipeIsMarkedWithWhatThereIsMostOf(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-marks");
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotBlockEntity depot = rig.depot();
                    put(helper, depot, Items.OAK_PLANKS, 10);
                    put(helper, depot, Items.BIRCH_PLANKS, 20);
                    put(helper, depot, Items.SPRUCE_PLANKS, 5);
                    CraftingAddOnMenu window = window(helper, player, rig);
                    for (String id : List.of("minecraft:iron_ingot_from_smelting_iron_ore", "minecraft:no_such_recipe", "minecraft:armor_dye")) {
                        send(player, window.containerId, id);
                        helper.assertValueEqual(CraftingGrids.of(player, depot).look(player, depot).state(), State.EMPTY, "the grid after " + id);
                    }
                    send(player, window.containerId + 1, "minecraft:chest");
                    helper.assertValueEqual(CraftingGrids.of(player, depot).look(player, depot).state(), State.EMPTY, "the grid after a packet for another window");
                })
                .thenExecuteAfter(1, () -> {
                    DepotBlockEntity depot = rig.depot();
                    send(player, player.containerMenu.containerId, "minecraft:chest");
                    CraftingGrid grid = CraftingGrids.of(player, depot);
                    helper.assertValueEqual(planks(grid.look(player, depot)), Collections.nCopies(8, Items.BIRCH_PLANKS), "the planks of a chest, of which there are most");
                    helper.assertValueEqual(grid.craft(player, depot, false) + grid.craft(player, depot, false), 2, "two chests of birch");
                    // Four of birch are left and ten of oak: the cells that had birch keep it while there is any.
                    helper.assertValueEqual(planks(grid.look(player, depot)).stream().filter(item -> item == Items.BIRCH_PLANKS).count(), 4L, "cells that keep the last birch");
                    helper.assertValueEqual(grid.craft(player, depot, true), 2, "two more out of what is left of all three, and there is not enough for a third");
                    Look look = grid.look(player, depot);
                    long there = held(depot, Items.OAK_PLANKS) + held(depot, Items.SPRUCE_PLANKS) + held(depot, Items.BIRCH_PLANKS);
                    helper.assertValueEqual(there, 3L, "planks left of thirty-five");
                    helper.assertValueEqual(look.state(), State.MISSING, "what is said of a chest with three planks");

                    emptyOut(depot.stock());
                    put(helper, depot, Items.OAK_PLANKS, 3);
                    player.getInventory().clearContent();
                    player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 2));
                    look = grid.look(player, depot);
                    helper.assertValueEqual(look.state(), State.MISSING, "what is said with five planks");
                    helper.assertValueEqual(look.missing(), List.of(0, 0, 0, 0, 0, 0, 3, 3, 3), "how many are missing, in the cells that have none");

                    CraftingGrid own = new CraftingGrid();
                    ItemStack named = new ItemStack(Items.OAK_PLANKS);
                    named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
                    own.mark(0, named);
                    helper.assertValueEqual(own.look(player, depot).missing().getFirst(), 1, "a mark is that very item with its data, and not one like it");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    private static List<Item> planks(Look look) {
        return look.shown().stream().filter(shown -> !shown.isEmpty()).map(ItemStack::getItem).toList();
    }

    private static void send(ServerPlayer player, int window, String recipe) {
        CraftingRecipePayload.handle(new CraftingRecipePayload(window, ResourceLocation.parse(recipe)), new ServerPayloadContext(player.connection, CraftingRecipePayload.TYPE.id()));
    }

    /** Where several recipes take what is marked each result is there once, and the one that was picked is made, also after the next look. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whereSeveralRecipesFitThePickedOneIsMade(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-several");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            put(helper, depot, Items.DIRT, 20);
            List<Item> makes = List.of(Items.GRAVEL, Items.SAND, Items.SAND, Items.CLAY);
            List<RecipeHolder<?>> recipes = new ArrayList<>();
            for (int index = 0; index < makes.size(); index++) {
                recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "several_" + index), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(makes.get(index)), NonNullList.withSize(2, Ingredient.of(Items.DIRT)))));
            }
            withRecipes(helper, recipes, () -> {
                CraftingGrid grid = new CraftingGrid();
                for (int cell = 0; cell < 3; cell++) {
                    grid.mark(cell, new ItemStack(Items.DIRT));
                }
                helper.assertValueEqual(grid.look(player, depot).state(), State.NO_RECIPE, "what is said of three pieces of dirt");
                grid.clear(1);
                List<ItemStack> results = grid.look(player, depot).results();
                helper.assertValueEqual(results.stream().map(ItemStack::getItem).collect(java.util.stream.Collectors.toSet()), java.util.Set.of(Items.GRAVEL, Items.SAND, Items.CLAY),
                        "the results to pick from");
                helper.assertValueEqual(results.size(), 3, "each of them once");
                for (int place = 0; place < results.size(); place++) {
                    grid.pick(place, player, depot.stock());
                    Look look = grid.look(player, depot);
                    helper.assertValueEqual(look.picked(), place, "the place that is lit");
                    Item made = results.get(place).getItem();
                    int before = player.getInventory().countItem(made);
                    helper.assertValueEqual(grid.craft(player, depot, false), 1, "the picked one is made");
                    helper.assertValueEqual(player.getInventory().countItem(made), before + 1, made + " carried once it was picked");
                }
                grid.pick(99, player, depot.stock());
                grid.pick(-1, player, depot.stock());
                helper.assertValueEqual(grid.look(player, depot).picked(), 2, "what is picked after a press on no place at all");
            });
        }).thenSucceed();
    }

    /**
     * With more results than the window has places the one a recipe viewer sent is among those shown, and it is what a craft makes. Mutation:
     * {@code fits} cuts the list off behind the last place.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withMoreResultsThanPlacesThePickedOneIsMade(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-many");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            put(helper, depot, Items.DIRT, 100);
            List<Item> makes = BuiltInRegistries.ITEM.stream().filter(item -> item.getDefaultInstance().is(ItemTags.WOOL)).limit(CraftingGrid.MOST_RESULTS + 4).toList();
            List<RecipeHolder<?>> recipes = new ArrayList<>();
            for (int index = 0; index < makes.size(); index++) {
                recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "many_" + index), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(makes.get(index)), NonNullList.withSize(2, Ingredient.of(Items.DIRT)))));
            }
            withRecipes(helper, recipes, () -> {
                CraftingGrid grid = new CraftingGrid();
                for (int index = 0; index < makes.size(); index++) {
                    Item made = makes.get(index);
                    helper.assertTrue(grid.mark(recipes.get(index)), made + ": the grid does not take its recipe");
                    Look look = grid.look(player, depot);
                    helper.assertValueEqual(look.results().size(), CraftingGrid.MOST_RESULTS, made + ": the results shown");
                    helper.assertValueEqual(look.results().stream().map(ItemStack::getItem).distinct().count(), (long) CraftingGrid.MOST_RESULTS, made + ": each of them once");
                    helper.assertValueEqual(look.results().get(look.picked()).getItem(), made, made + ": the one that is lit");
                    helper.assertValueEqual(grid.craft(player, depot, false), 1, made + " is made");
                    helper.assertValueEqual(player.getInventory().countItem(made), 1, made + " carried");
                }
                helper.assertValueEqual(makes.size(), CraftingGrid.MOST_RESULTS + 4, "the rig: recipes that fit");
            });
        }).thenSucceed();
    }

    /** Runs something with these recipes alone; every test shares the server, so the real ones are back before the next one runs. */
    private static void withRecipes(GameTestHelper helper, List<RecipeHolder<?>> recipes, Runnable what) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> real = List.copyOf(manager.getRecipes());
        try {
            manager.replaceRecipes(recipes);
            what.run();
        } finally {
            manager.replaceRecipes(real);
        }
    }

    // ------------------------------------------------------------------ counted as the game counts

    /** A craft is one of the game's table: in the statistics, in the recipe book, told to every mod that listens; and with {@code doLimitedCrafting} only what the player knows. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCraftCountsAsOneAtTheGamesTable(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-counted");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            put(helper, depot, Items.OAK_PLANKS, 64);
            RecipeHolder<?> stick = recipe(helper, "minecraft:stick");
            CraftingGrid grid = new CraftingGrid();
            grid.mark(stick);
            player.resetRecipes(List.of(stick));
            GameRules.BooleanValue limited = helper.getLevel().getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
            boolean was = limited.get();
            try {
                limited.set(true, null);
                helper.assertValueEqual(grid.look(player, depot).state(), State.NOT_KNOWN, "what is said of a recipe the player does not know");
                helper.assertValueEqual(grid.craft(player, depot, false), 0, "sticks made without knowing how");
                helper.assertValueEqual(held(depot, Items.OAK_PLANKS), 64L, "planks after it");
                player.awardRecipes(List.of(stick));
                helper.assertValueEqual(grid.look(player, depot).state(), State.READY, "what is said once they know it");
            } finally {
                limited.set(was, null);
            }
            player.resetRecipes(List.of(stick));
            int before = player.getStats().getValue(Stats.ITEM_CRAFTED.get(Items.STICK));
            List<Integer> told = new ArrayList<>();
            Consumer<PlayerEvent.ItemCraftedEvent> listener = event -> {
                if (event.getEntity() == player) {
                    told.add(event.getCrafting().getCount());
                    helper.assertValueEqual(event.getInventory().countItem(Items.OAK_PLANKS), 2, "planks in the grid another mod is told of");
                }
            };
            NeoForge.EVENT_BUS.addListener(PlayerEvent.ItemCraftedEvent.class, listener);
            try {
                helper.assertValueEqual(grid.craft(player, depot, true), 16, "times four sticks are made for a stack");
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
            helper.assertValueEqual(told, Collections.nCopies(16, 4), "what another mod is told, a craft at a time");
            helper.assertValueEqual(player.getStats().getValue(Stats.ITEM_CRAFTED.get(Items.STICK)) - before, 64, "sticks in the player's statistics");
            helper.assertTrue(player.getRecipeBook().contains(stick), "and the recipe is in their book");

            // An advancement of the game's own that asks for one recipe and what went into it: a pot of four sherds.
            AdvancementHolder pot = player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace("adventure/craft_decorated_pot_using_only_sherds"));
            helper.assertTrue(pot != null && !player.getAdvancements().getOrStartProgress(pot).isDone(), "the rig: an advancement the player has not got");
            put(helper, depot, Items.ANGLER_POTTERY_SHERD, 4);
            grid.clear();
            for (int cell = 1; cell < CraftingGrid.CELLS; cell += 2) {
                grid.mark(cell, new ItemStack(Items.ANGLER_POTTERY_SHERD));
            }
            helper.assertValueEqual(grid.craft(player, depot, false), 1, "pots made of four sherds");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(pot).isDone(), "the advancement for a pot of four sherds is done");
        }).thenSucceed();
    }

    /** Another mod throws as it is told of a craft: what was taken is gone, and what it made and what it left is there, once. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCraftAnotherModThrowsAtLosesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-throws");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            for (Item item : List.of(Items.SUGAR, Items.EGG, Items.WHEAT)) {
                put(helper, depot, item, 64);
            }
            put(helper, depot, Items.MILK_BUCKET, 6);
            CraftingGrid grid = new CraftingGrid();
            RecipeHolder<?> cake = recipe(helper, "minecraft:cake");
            grid.mark(cake);
            Look look = grid.look(player, depot);
            Map<String, Long> wanted = all(helper, player, depot);
            look.shown().forEach(shown -> add(helper, wanted, false, shown, -1));
            add(helper, wanted, false, look.result(), 1);
            leftovers(look, (CraftingRecipe) cake.value()).forEach(left -> add(helper, wanted, false, left, left.getCount()));
            Consumer<PlayerEvent.ItemCraftedEvent> listener = event -> {
                if (event.getEntity() == player) {
                    throw new GameTestAssertException("another mod that throws, as the test wants it");
                }
            };
            NeoForge.EVENT_BUS.addListener(PlayerEvent.ItemCraftedEvent.class, listener);
            try {
                helper.assertTrue(Thrown.by(helper, () -> grid.craft(player, depot, false)), "the rig: the other mod throws");
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
            helper.assertValueEqual(all(helper, player, depot), wanted, "what there is after a craft another mod threw at");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ whose grid it is

    /** Every player has a grid of their own at every Depot, it is there again when the window is, and gone once they leave. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyPlayerHasAGridOfTheirOwnUntilTheyLeave(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 1);
        ServerPlayer one = player(helper, "ag-one");
        ServerPlayer two = player(helper, "ag-two");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotBlockEntity depot = rig.depot();
            CraftingAddOnMenu window = window(helper, one, rig);
            window.setCarried(new ItemStack(Items.DIRT, 5));
            window.clickMenuButton(one, CraftingAddOnMenu.BUTTON_MARK + 4);
            window.clickMenuButton(one, CraftingAddOnMenu.BUTTON_SOURCE);
            window.setCarried(ItemStack.EMPTY);
            one.closeContainer();
            Look his = CraftingGrids.of(one, depot).look(one, depot);
            helper.assertTrue(his.shown().get(4).is(Items.DIRT) && !his.depotFirst(), "the grid is as it was left: " + his.shown());
            Look other = CraftingGrids.of(two, depot).look(two, depot);
            helper.assertTrue(other.shown().stream().allMatch(ItemStack::isEmpty) && other.depotFirst(), "another player's at the same Depot is their own: " + other.shown());
            // At so many other Depots the one used longest ago is forgotten, and only that one.
            for (int away = 1; away <= 15; away++) {
                CraftingGrids.of(one, new DepotBlockEntity(depot.getBlockPos().above(1_000 + away), depot.getBlockState())).mark(0, new ItemStack(Items.STONE));
            }
            helper.assertTrue(CraftingGrids.of(one, depot).look(one, depot).shown().get(4).is(Items.DIRT), "it is there after fifteen others");
            EventHooks.firePlayerLoggedOut(two);
            helper.assertTrue(CraftingGrids.of(one, depot).look(one, depot).shown().get(4).is(Items.DIRT), "it is there when somebody else leaves");
            EventHooks.firePlayerLoggedOut(one);
            helper.assertTrue(CraftingGrids.of(one, depot).look(one, depot).shown().stream().allMatch(ItemStack::isEmpty), "it is empty once they left");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the window

    private static CraftingAddOnMenu window(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig) {
        StoreTests.click(helper, player, rig.addOnPos(StoreAddOn.CRAFTING), Direction.SOUTH, 0.5, 0.5, false);
        if (player.containerMenu instanceof CraftingAddOnMenu window) {
            return window;
        }
        throw new GameTestAssertException("the rig: a click opens the window of a Crafting Add-on, not " + player.containerMenu);
    }

    /**
     * What a player does in the window: an item on the cursor marks a cell and stays on the cursor, a right click clears it, a click on the
     * result makes one and with shift a stack. The client is told once of each outcome, and of nothing while nothing changes.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void theWindowTellsOfEachOutcomeOnce(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 27);
        ServerPlayer player = player(helper, "ag-window");
        CraftingAddOnMenu[] window = new CraftingAddOnMenu[1];
        int[] told = new int[1];
        List<Runnable> steps = new ArrayList<>();
        steps.add(() -> {
            put(helper, rig.depot(), Items.OAK_PLANKS, 30);
            window[0] = window(helper, player, rig);
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.EMPTY, "as it opens");
            window[0].setCarried(new ItemStack(Items.OAK_PLANKS, 7));
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_MARK);
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_MARK + 3);
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_MARK + 8);
            helper.assertValueEqual(window[0].getCarried().getCount(), 7, "planks on the cursor after it marked three cells");
            window[0].setCarried(ItemStack.EMPTY);
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_MARK + 1);
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.NO_RECIPE, "after three cells were marked, and a click with nothing in hand marked none");
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_CLEAR_CELL + 8);
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.READY, "after the cell that was too many is cleared");
            helper.assertValueEqual(window[0].look().enough(), 15L, "times there is enough for");
            put(helper, rig.depot(), Items.DIRT, 5);
        });
        steps.add(() -> {
            tells(helper, player, told, 0, State.READY, "after dirt came into the Depot, of which the grid takes none");
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_CRAFT);
            helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 4, "sticks after a click on the result");
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_CRAFT_A_STACK);
            helper.assertValueEqual(player.getInventory().countItem(Items.STICK), 60, "sticks after a shift-click, with planks for fourteen more");
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.MISSING, "after the planks are used up");
            helper.assertValueEqual(window[0].look().missing(), List.of(1 + 1, 0, 0, 2, 0, 0, 0, 0, 0), "how many are missing, in both cells");
            player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 2));
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.READY, "after two planks came into the inventory");
            player.containerMenu.clickMenuButton(player, CraftingAddOnMenu.BUTTON_CLEAR);
        });
        steps.add(() -> {
            tells(helper, player, told, 1, State.EMPTY, "after the grid is cleared");
            player.closeContainer();
        });
        var sequence = helper.startSequence().thenIdle(STANDS);
        for (Runnable step : steps) {
            // Two looks of the window in every tick, as after a click, and long enough for the Depot to be asked again.
            sequence.thenExecute(step).thenExecuteFor(14, () -> {
                player.containerMenu.broadcastChanges();
                player.containerMenu.broadcastChanges();
            });
        }
        sequence.thenSucceed();
    }

    private static void tells(GameTestHelper helper, ServerPlayer player, int[] told, int times, State state, String when) {
        int now = LogicPadTests.timesTold(player, CraftingGridPayload.class);
        helper.assertValueEqual(now - told[0], times, "times the client was told of the grid " + when);
        told[0] = now;
        helper.assertValueEqual(((CraftingAddOnMenu) player.containerMenu).look().state(), state, "what it was told " + when);
    }

    /**
     * Iron in all its forms, and everything a hand can do in the window pressed at random, the add-on for its forms put in and taken out on
     * the way: whatever is crafted of iron out of iron, as much of it is there as before.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void pressesAtRandomNeitherMakeNorLoseIron(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, CORNER, 6, StoreAddOn.COMPRESSION);
        ServerPlayer player = player(helper, "ag-random");
        RandomSource random = RandomSource.create(SEED);
        List<Item> forms = List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK);
        List<String> ids = List.of("minecraft:iron_ingot_from_nuggets", "minecraft:iron_ingot_from_iron_block", "minecraft:iron_block", "minecraft:iron_nugget");
        long[] iron = new long[1];
        int[] crafts = new int[1];
        int[] presses = new int[1];
        var sequence = helper.startSequence().thenExecuteAfter(STANDS, () -> {
            put(helper, rig.depot(), Items.IRON_NUGGET, 500);
            put(helper, rig.depot(), Items.IRON_BLOCK, 30);
            for (Item form : forms) {
                player.getInventory().add(new ItemStack(form, 40));
            }
            iron[0] = iron(helper, player, rig.depot());
            window(helper, player, rig);
        });
        for (int round = 0; round < 8; round++) {
            boolean compresses = round % 2 == 1;
            String when = " in round " + round;
            sequence.thenExecuteFor(20, () -> {
                        for (int press = 0; press < 40; press++) {
                            String did = press(helper, player, rig, random, forms, ids);
                            presses[0]++;
                            crafts[0] += did.startsWith("made") ? 1 : 0;
                            long now = iron(helper, player, rig.depot());
                            helper.assertValueEqual(now, iron[0], "iron there, in nuggets, after " + did + when);
                        }
                        player.containerMenu.broadcastChanges();
                        helper.assertTrue(player.containerMenu instanceof CraftingAddOnMenu, "the rig: the window is open" + when);
                    })
                    .thenExecute(() -> {
                        helper.setBlock(rig.addOnPos(StoreAddOn.COMPRESSION), compresses ? dev.symo.actualgenerators.registry.ModBlocks.STORE_ADD_ONS.get(StoreAddOn.COMPRESSION).get()
                                : dev.symo.actualgenerators.registry.ModBlocks.MACHINE_CASING.get());
                    })
                    .thenExecuteAfter(STANDS, () -> {
                        helper.assertValueEqual(rig.depot().stock().compresses(), compresses, "the rig: the Depot compresses" + when);
                        helper.assertValueEqual(iron(helper, player, rig.depot()), iron[0], "iron there once the add-on came or went" + when);
                        if (!(player.containerMenu instanceof CraftingAddOnMenu)) {
                            window(helper, player, rig);
                        }
                    });
        }
        sequence.thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] the crafting window: {} presses, {} of them crafts", presses[0], crafts[0]);
            helper.assertTrue(crafts[0] > 100, "the rig: only " + crafts[0] + " crafts in " + presses[0] + " presses");
            player.closeContainer();
        }).thenSucceed();
    }

    private static long iron(GameTestHelper helper, ServerPlayer player, DepotBlockEntity depot) {
        long iron = 0;
        for (DepotStock.Holding holding : depot.stock().holdings()) {
            iron += StoreRigs.inSmallest(helper, holding);
        }
        for (ItemStack stack : player.getInventory().items) {
            iron += StoreRigs.inSmallest(helper, stack, stack.getCount());
        }
        ItemStack carried = player.containerMenu.getCarried();
        iron += carried.isEmpty() ? 0 : StoreRigs.inSmallest(helper, carried, carried.getCount());
        for (ItemEntity item : Plot.all(helper, ItemEntity.class)) {
            iron += StoreRigs.inSmallest(helper, item.getItem(), item.getItem().getCount());
        }
        return iron;
    }

    private static String press(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, RandomSource random, List<Item> forms, List<String> ids) {
        CraftingAddOnMenu window = (CraftingAddOnMenu) player.containerMenu;
        CraftingGrid grid = CraftingGrids.of(player, rig.depot());
        int what = random.nextInt(14);
        switch (what) {
            case 0, 1, 2, 3 -> {
                ItemStack result = grid.look(player, rig.depot()).result();
                if (!result.isEmpty() && forms.stream().noneMatch(result::is)) {
                    return "a look at " + result + ", which is no iron any more";
                }
                boolean aStack = random.nextBoolean();
                int made = grid.craft(player, rig.depot(), aStack);
                return (made > 0 ? "made " : "tried ") + made + (aStack ? " for a stack" : "");
            }
            case 4, 5 -> {
                String id = ids.get(random.nextInt(ids.size()));
                grid.mark(recipe(helper, id));
                return "the marks of " + id;
            }
            case 6 -> {
                Item form = forms.get(random.nextInt(forms.size()));
                grid.mark(random.nextInt(CraftingGrid.CELLS), new ItemStack(form));
                return "a mark of " + form;
            }
            case 7 -> {
                int id = random.nextInt(4) == 0 ? CraftingAddOnMenu.BUTTON_CLEAR : CraftingAddOnMenu.BUTTON_CLEAR_CELL + random.nextInt(CraftingGrid.CELLS);
                window.clickMenuButton(player, id);
                return "button " + id;
            }
            case 8 -> {
                int id = random.nextBoolean() ? CraftingAddOnMenu.BUTTON_SOURCE : CraftingAddOnMenu.BUTTON_TARGET;
                window.clickMenuButton(player, id);
                return "switch " + id;
            }
            case 9 -> {
                int id = random.nextBoolean() ? CraftingAddOnMenu.BUTTON_PUT : CraftingAddOnMenu.BUTTON_PUT_ONE;
                window.clickMenuButton(player, id);
                return "the cursor into the list by " + id;
            }
            case 10 -> {
                int cell = random.nextInt(4) * 3 + random.nextInt(3);
                DepotMenu.Take how = DepotMenu.Take.values()[random.nextInt(DepotMenu.Take.values().length)];
                window.clickMenuButton(player, DepotList.takeButton(new DepotMenu.Cell(cell / 3, cell % 3, ItemStack.EMPTY, 0), how));
                return how + " of cell " + cell;
            }
            default -> {
                int slot = random.nextInt(window.slots.size());
                ClickType type = List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.PICKUP_ALL).get(random.nextInt(3));
                Slot at = window.slots.get(slot);
                window.clicked(at.index, random.nextInt(2), type, player);
                return type + " on slot " + slot;
            }
        }
    }

    // ------------------------------------------------------------------ what it costs

    /**
     * [perf] The window open at a Depot with two thousand kinds: what it costs to open, to look again, to craft, and what is sent as one number changes.
     * Mutation: {@code DepotList.send} tells of every kind each time.
     */
    @GameTest(template = FIELD, timeoutTicks = 600)
    public static void whatTheWindowCostsWithTwoThousandKinds(GameTestHelper helper) {
        int kinds = 2_000;
        ServerPlayer player = player(helper, "ag-perf");
        Map<Integer, StoreRigs.Store> rigs = new TreeMap<>();
        int before = ServerConfig.DEPOT_MAX_SIZE.get();
        try {
            // A Depot nine wide has 343 Crates. Only a config allows one of so many kinds: it is laid, asked and taken down in one tick.
            ServerConfig.DEPOT_MAX_SIZE.set(15);
            StoreRigs.Store large = full(helper, new BlockPos(4, 1, 4), 15, kinds);
            MultiblockControllerBlockEntity controller = EnergyBalanceTests.at(helper, large.controllerPos(), DepotBlockEntity.class);
            Method look = MultiblockControllerBlockEntity.class.getDeclaredMethod("validate", ServerLevel.class);
            look.setAccessible(true);
            look.invoke(controller, helper.getLevel());
            whatItCosts(helper, player, large, kinds);
            player.closeContainer();
            for (BlockPos pos : BlockPos.betweenClosed(large.corner(), large.corner().offset(14, 14, 14))) {
                if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof Clearable holds) {
                    holds.clearContent();
                }
                helper.setBlock(pos, Blocks.AIR);
            }
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the rig: a Depot cannot be looked at: " + e);
        } finally {
            ServerConfig.DEPOT_MAX_SIZE.set(before);
        }
        StoreRigs.Store rig = full(helper, CORNER, 5, 27);
        long[] first = new long[2];
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    CraftingGrids.of(player, rig.depot()).mark(recipe(helper, "minecraft:stick"));
                    window(helper, player, rig);
                    first[0] = Long.MAX_VALUE;
                })
                .thenExecuteFor(12, () -> {
                    long start = System.nanoTime();
                    player.containerMenu.broadcastChanges();
                    first[0] = Math.min(first[0], System.nanoTime() - start);
                })
                .thenExecute(() -> {
                    ActualGenerators.LOGGER.info("[perf] the crafting window in a tick with nothing new: {} us", first[0] / 1_000);
                    helper.assertTrue(first[0] < 200_000, "a tick with nothing new costs " + first[0] + " ns");
                    first[1] = LogicPadTests.timesTold(player, DepotListPayload.class);
                    // Something the grid takes none of: what is told is the list's alone.
                    ItemStack other = new ItemStack(Items.DIRT);
                    other.set(DataComponents.CUSTOM_NAME, Component.literal("kind 3"));
                    helper.assertValueEqual(rig.depot().stock().insert(other, 1, false), 1, "the rig: one more of a kind that is there");
                })
                .thenExecuteFor(12, () -> player.containerMenu.broadcastChanges())
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.timesTold(player, DepotListPayload.class) - first[1], 1L, "lists sent after one number changed");
                    helper.assertValueEqual(LogicPadTests.toldLast(player) instanceof DepotListPayload told ? told.rows().size() : -1, 1, "kinds in the list that was sent then");
                    Look look = ((CraftingAddOnMenu) player.containerMenu).look();
                    DepotListPayload one = new DepotListPayload(1, List.of(new DepotMenu.Row(7, List.of(), 1_001)));
                    int rows = bytes(helper, buffer -> DepotListPayload.STREAM_CODEC.encode(buffer, one));
                    int grid = bytes(helper, buffer -> CraftingGridPayload.STREAM_CODEC.encode(buffer, new CraftingGridPayload(1, look)));
                    ActualGenerators.LOGGER.info("[perf] one number that changed in a Depot is {} bytes of its list, and {} bytes of the grid where that is another one for it", rows, grid);
                    helper.assertTrue(rows < 40 && grid < 300, "one number that changed is " + rows + " and " + grid + " bytes");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    /** A Depot with a Crafting Add-on, a thousand of another kind in each of so many Crates, the first of them planks. */
    private static StoreRigs.Store full(GameTestHelper helper, BlockPos corner, int size, int kinds) {
        StoreRigs.Store rig = StoreRigs.depot(helper, corner, size).with(StoreAddOn.CRAFTING);
        int laid = 0;
        for (BlockPos pos : rig.inside()) {
            ItemStack kind = new ItemStack(laid == 0 ? Items.OAK_PLANKS : Items.DIRT);
            if (laid > 0) {
                kind.set(DataComponents.CUSTOM_NAME, Component.literal("kind " + laid));
            }
            if (laid++ < kinds) {
                StoreRigs.crate(helper, pos.immutable(), kind, 1_000);
            }
        }
        return rig.lay(HatchKind.ITEM);
    }

    private static void whatItCosts(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, int kinds) {
        DepotBlockEntity depot = EnergyBalanceTests.at(helper, rig.controllerPos(), DepotBlockEntity.class);
        helper.assertTrue(depot.isFormed(), "the rig: a Depot fifteen wide stands");
        helper.assertValueEqual(depot.stock().holdings().size(), kinds, "the rig: kinds in the Depot");
        CraftingGrid grid = CraftingGrids.of(player, depot);
        grid.mark(recipe(helper, "minecraft:stick"));
        // The list goes out whole to each new window.
        long opening = nanos(20, () -> {
            CraftingAddOnMenu window = new CraftingAddOnMenu(7, player.getInventory(), rig.addOn(StoreAddOn.CRAFTING));
            player.containerMenu = window;
            window.broadcastChanges();
        });
        long look = nanos(500, () -> grid.look(player, depot));
        long craft = nanos(100, () -> {
            player.getInventory().clearContent();
            helper.assertValueEqual(grid.craft(player, depot, false), 1, "the rig: sticks made");
        });
        player.containerMenu = player.inventoryMenu;
        ActualGenerators.LOGGER.info("[perf] the crafting window at a Depot of {} kinds: opening {} us, a look at the grid {} us, one craft {} us",
                kinds, opening / 1_000, look / 1_000, craft / 1_000);
        helper.assertTrue(look < 2_000_000, "a look at the grid costs " + look + " ns");
    }

    private static int bytes(GameTestHelper helper, Consumer<RegistryFriendlyByteBuf> writes) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            writes.accept(buffer);
            return buffer.readableBytes();
        } finally {
            buffer.release();
        }
    }

    /** The middle of so many. */
    private static long nanos(int times, Runnable what) {
        long[] took = new long[times];
        for (int time = 0; time < times; time++) {
            long start = System.nanoTime();
            what.run();
            took[time] = System.nanoTime() - start;
        }
        java.util.Arrays.sort(took);
        return took[times / 2];
    }
}
