package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import dev.symo.actualgenerators.menu.DepotList;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.network.DepotListPayload;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.ShownForms;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * What is packed nine into one over and over, as one kind in a Depot with a Compression Add-on: chains of one to twelve forms, each
 * with recipes of the test's own and no others, which are there for no longer than one tick. What such a chain becomes with and without the
 * add-on, that no number of it ever turns over, and in which form it is shown outside.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CompressedFormsTests {
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(2, 1, 2);
    private static final int STANDS = 5;
    private static final long SEED = 20_270_102L;
    /** Sixteen things that no tag calls a metal, a gem or a dust. */
    private static final List<Item> COLOURS = Arrays.stream(DyeColor.values())
            .map(colour -> BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(colour.getName() + "_concrete"))).toList();

    private CompressedFormsTests() {
    }

    /** So many things of which nine make the next; led by a metal's nugget, ingot and block, or by a block of no name. */
    private static List<Item> chain(boolean metal, int length) {
        List<Item> all = new ArrayList<>(metal ? List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK) : List.of());
        all.addAll(COLOURS);
        return List.copyOf(all.subList(0, length));
    }

    /** Nine of one make the next, and that comes apart into nine. */
    private static List<RecipeHolder<?>> recipes(List<Item> chain) {
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (int step = 1; step < chain.size(); step++) {
            ItemStack small = new ItemStack(chain.get(step - 1));
            ItemStack large = new ItemStack(chain.get(step));
            String name = BuiltInRegistries.ITEM.getKey(small.getItem()).getPath() + "_and_" + BuiltInRegistries.ITEM.getKey(large.getItem()).getPath();
            recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "packs_" + name),
                    new ShapelessRecipe("", CraftingBookCategory.MISC, large, NonNullList.withSize(ItemFamily.TO_ONE, Ingredient.of(small)))));
            recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "unpacks_" + name),
                    new ShapelessRecipe("", CraftingBookCategory.MISC, small.copyWithCount(ItemFamily.TO_ONE), NonNullList.of(Ingredient.EMPTY, Ingredient.of(large)))));
        }
        return recipes;
    }

    private static RecipeManager only(GameTestHelper helper, List<RecipeHolder<?>> recipes) {
        RecipeManager manager = new RecipeManager(helper.getLevel().registryAccess());
        manager.replaceRecipes(recipes);
        return manager;
    }

    private static Map<Item, ItemFamily> read(GameTestHelper helper, List<RecipeHolder<?>> recipes) {
        return ItemFamily.read(only(helper, recipes), helper.getLevel().registryAccess());
    }

    private static List<Item> items(ItemFamily family) {
        return family.forms().stream().map(ItemStack::getItem).toList();
    }

    /** Runs something in a world with these recipes alone. Every test shares the server, so the real ones are back before the next one runs. */
    static void with(GameTestHelper helper, List<RecipeHolder<?>> recipes, Runnable what) {
        var server = helper.getLevel().getServer();
        RecipeManager real = server.getRecipeManager();
        try {
            Reload.swap(server, only(helper, recipes));
            what.run();
        } finally {
            Reload.swap(server, real);
        }
    }

    /** A Depot of 27 empty Crates with a Compression Add-on. */
    private static StoreRigs.Store depot(GameTestHelper helper) {
        return depot(helper, null);
    }

    private static StoreRigs.Store depot(GameTestHelper helper, @Nullable StorageRing ring) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(ring).with(StoreAddOn.COMPRESSION);
        rig.inside().forEach(pos -> StoreRigs.crate(helper, pos.immutable(), ItemStack.EMPTY, 0));
        return rig.lay(HatchKind.ITEM);
    }

    private static List<CrateBlockEntity> crates(GameTestHelper helper, StoreRigs.Store rig) {
        List<CrateBlockEntity> crates = new ArrayList<>();
        rig.inside().forEach(pos -> crates.add(EnergyBalanceTests.at(helper, pos.immutable(), CrateBlockEntity.class)));
        return crates;
    }

    private static void empty(GameTestHelper helper, List<CrateBlockEntity> crates) {
        crates.forEach(crate -> StoreRigs.holds(helper, crate, Items.AIR, Items.AIR, 1, 0));
    }

    /** All that lies in the Crates, in the smallest form of the one chain there is: added up where nothing turns over. */
    private static BigInteger all(List<CrateBlockEntity> crates, List<Item> chain) {
        BigInteger all = BigInteger.ZERO;
        for (CrateBlockEntity crate : crates) {
            ItemFamily kind = crate.family();
            if (kind != null) {
                all = all.add(worth(chain, kind.forms().getFirst(), crate.count()));
                all = all.add(worth(chain, crate.oddOnes(), crate.odd()));
            }
        }
        return all;
    }

    private static BigInteger worth(List<Item> chain, ItemStack one, long count) {
        return count == 0 ? BigInteger.ZERO : BigInteger.valueOf(ItemFamily.TO_ONE).pow(chain.indexOf(one.getItem())).multiply(BigInteger.valueOf(count));
    }

    // ------------------------------------------------------------------ which there are

    /**
     * Chains of one to sixteen things, whatever order their recipes came in: one kind up to the twelfth form, and what goes on above that
     * another one. Each form is nine of the one before, and the one people work with leads. Mutation: {@link ItemFamily#LONGEST} is three.
     */
    @GameTest(template = PLATFORM)
    public static void aKindIsTheWholeChainOfWhatIsPackedNineIntoOne(GameTestHelper helper) {
        Random random = new Random(SEED);
        List<String> wrong = new ArrayList<>();
        for (boolean metal : new boolean[]{false, true}) {
            for (int length = 1; length <= 16; length++) {
                List<Item> chain = chain(metal, length);
                Set<List<Item>> wanted = new HashSet<>();
                for (int from = 0; from < length && length > 1; from += 12) {
                    wanted.add(chain.subList(from, Math.min(length, from + 12)));
                }
                List<RecipeHolder<?>> recipes = new ArrayList<>(recipes(chain));
                for (int order = 0; order < 5; order++) {
                    Collections.shuffle(recipes, random);
                    Set<ItemFamily> families = new HashSet<>(read(helper, recipes).values());
                    Set<List<Item>> found = new HashSet<>();
                    for (ItemFamily family : families) {
                        found.add(items(family));
                        long each = 1;
                        for (int form = 0; form < family.forms().size(); form++, each *= 9) {
                            if (family.unit(form) != each) {
                                wrong.add(family.forms().get(form) + " of " + items(family) + " is " + family.unit(form) + " of the smallest and not " + each);
                            }
                        }
                        Item leads = family.forms().get(family.main()).getItem();
                        if (leads != (items(family).contains(Items.IRON_INGOT) ? Items.IRON_INGOT : items(family).getFirst())) {
                            wrong.add(leads + " leads " + items(family));
                        }
                    }
                    if (!found.equals(wanted)) {
                        wrong.add(length + " things in a chain are " + found + " and not " + wanted);
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().limit(4).toList());
        helper.succeed();
    }

    /**
     * Where nine of one thing make two others, one of them is the next form: its own mod's, else the game's, else the one that goes on longest,
     * else the first by name; the same one whatever order the recipes came in. The other is a kind by itself with what is packed out of
     * it, and never the first. Mutation: {@code chains} picks by the name alone.
     */
    @GameTest(template = PLATFORM)
    public static void whereAChainForksOneOfThemGoesOnAndTheOtherStaysItself(GameTestHelper helper) {
        List<Item> ours = itemsOf(ActualGenerators.MODID::equals);
        List<Item> theirs = itemsOf(mod -> !mod.equals(ActualGenerators.MODID) && !mod.equals(ResourceLocation.DEFAULT_NAMESPACE));
        List<Item> game = COLOURS;
        record Fork(String what, Item small, List<Item> wins, List<Item> loses) {
        }
        List<Fork> forks = new ArrayList<>(List.of(
                new Fork("its own mod's, though the game's goes on", ours.get(0), List.of(ours.get(1)), game.subList(0, 4)),
                new Fork("its own mod's, which is the game", game.get(0), game.subList(1, 2), ours.subList(0, 4)),
                // Blue comes before white by its name.
                new Fork("the one that goes on longest", ours.get(0), List.of(Items.WHITE_CONCRETE, Items.LIME_CONCRETE, Items.RED_CONCRETE), List.of(Items.BLUE_CONCRETE, Items.CYAN_CONCRETE)),
                new Fork("the first by name of two that go on as long", ours.get(0), List.of(Items.BLUE_CONCRETE, Items.LIME_CONCRETE), List.of(Items.WHITE_CONCRETE, Items.RED_CONCRETE)),
                new Fork("the first by name of two alone", ours.get(0), List.of(Items.BLUE_CONCRETE), List.of(Items.WHITE_CONCRETE))));
        if (theirs.size() > 5) {
            forks.add(new Fork("the game's before another mod's that goes on", ours.get(0), List.of(Items.WHITE_CONCRETE), theirs.subList(0, 4)));
        }
        Random random = new Random(SEED);
        for (Fork fork : forks) {
            List<RecipeHolder<?>> recipes = new ArrayList<>();
            for (List<Item> way : List.of(fork.wins, fork.loses)) {
                List<Item> whole = new ArrayList<>(List.of(fork.small));
                whole.addAll(way);
                recipes.addAll(recipes(whole));
            }
            for (int order = 0; order < 12; order++) {
                Collections.shuffle(recipes, random);
                Map<Item, ItemFamily> families = read(helper, recipes);
                List<Item> wanted = new ArrayList<>(List.of(fork.small));
                wanted.addAll(fork.wins);
                helper.assertValueEqual(items(families.get(fork.small)), wanted, "where a chain forks, " + fork.what);
                ItemFamily other = families.get(fork.loses.getFirst());
                helper.assertValueEqual(other == null ? fork.loses : items(other), fork.loses, "what the other way is then, " + fork.what);
            }
        }
        helper.succeed();
    }

    private static List<Item> itemsOf(Predicate<String> mod) {
        return BuiltInRegistries.ITEM.stream().filter(item -> mod.test(BuiltInRegistries.ITEM.getKey(item).getNamespace()))
                .filter(item -> item.builtInRegistryHolder().tags().findAny().isEmpty() && item.getDefaultMaxStackSize() == 64).toList();
    }

    /**
     * Every two things of this world of which nine make the other and the other nine of them are one kind, whoever's they are; but where
     * there are two such others, or the chain is longer than a kind may be. Mutation: the tags alone are asked.
     */
    @GameTest(template = PLATFORM)
    public static void whateverIsPackedAndUnpackedInThisWorldIsOneKind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, Set<Item>> up = new LinkedHashMap<>();
        Map<Item, Set<Item>> down = new LinkedHashMap<>();
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            List<Ingredient> asks = holder.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            ItemStack makes = holder.value().getResultItem(level.registryAccess());
            if (holder.value().isSpecial() || makes.isEmpty() || !makes.isComponentsPatchEmpty() || asks.isEmpty() || asks.getFirst().getItems().length != 1) {
                continue;
            }
            ItemStack asked = asks.getFirst().getItems()[0];
            if (asks.size() == 9 && makes.getCount() == 1 && asks.stream().allMatch(ingredient -> ingredient.test(asked))) {
                up.computeIfAbsent(asked.getItem(), key -> new HashSet<>()).add(makes.getItem());
            } else if (asks.size() == 1 && makes.getCount() == 9) {
                down.computeIfAbsent(asked.getItem(), key -> new HashSet<>()).add(makes.getItem());
            }
        }
        Map<Item, ItemFamily> families = ItemFamily.read(level.getRecipeManager(), level.registryAccess());
        List<String> wrong = new ArrayList<>();
        int pairs = 0;
        int longest = 0;
        for (Map.Entry<Item, Set<Item>> packed : up.entrySet()) {
            Item small = packed.getKey();
            List<Item> both = packed.getValue().stream().filter(large -> large != small && down.getOrDefault(large, Set.of()).contains(small)).toList();
            ItemFamily family = families.get(small);
            longest = Math.max(longest, family == null ? 0 : family.forms().size());
            if (both.size() != 1 || family != null && family.forms().size() == ItemFamily.LONGEST && items(family).getLast() == small) {
                continue;
            }
            pairs++;
            Item large = both.getFirst();
            boolean hasAnother = down.get(large).size() > 1 || up.entrySet().stream().anyMatch(other -> other.getKey() != small && other.getValue().contains(large));
            if (!hasAnother && (family == null || family != families.get(large))) {
                wrong.add(small + " and " + large + " are " + (family == null ? "none" : items(family)));
            }
        }
        Map<Integer, Integer> byLength = new TreeMap<>();
        new HashSet<>(families.values()).stream().filter(family -> family.forms().size() > 1).forEach(family -> byLength.merge(family.forms().size(), 1, Integer::sum));
        List<Long> took = new ArrayList<>();
        for (int time = 0; time < 25; time++) {
            long began = System.nanoTime();
            ItemFamily.read(level.getRecipeManager(), level.registryAccess());
            took.add((System.nanoTime() - began) / 1_000);
        }
        Collections.sort(took);
        ActualGenerators.LOGGER.info("[forms] kinds by how many forms they have: {}; a walk over {} crafting recipes takes {} us, the slowest {} us; the longest: {}", byLength,
                level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).size(), took.get(took.size() / 2), took.getLast(),
                families.values().stream().distinct().max(Comparator.comparingInt(family -> family.forms().size())).map(CompressedFormsTests::items).orElse(List.of()));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + pairs + " pairs are not one kind: " + wrong.stream().limit(6).toList());
        helper.assertTrue(pairs > 15 && longest >= 3, "the rig: only " + pairs + " pairs, of chains up to " + longest);
        helper.succeed();
    }

    // ------------------------------------------------------------------ in a Depot, with the add-on and without

    /**
     * Some of every form of a chain put into a Depot without the add-on, each a kind of its own; with it they are one number, the sum of them;
     * without it they part again, and nothing is more or less, whichever way it goes and how often, and through a save. Then it all comes out.
     * Mutation: {@code CrateBlockEntity.asOneKind} counts each form as nine of the smallest.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aLongChainJoinsWithTheAddOnAndPartsWithoutIt(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            RandomSource random = RandomSource.create(SEED);
            for (boolean metal : new boolean[]{false, true}) {
                for (int length = 1; length <= 12; length++) {
                    List<Item> chain = chain(metal, length);
                    with(helper, recipes(chain), () -> joinsAndParts(helper, rig, crates, chain, random));
                    empty(helper, crates);
                }
            }
        }).thenSucceed();
    }

    private static void joinsAndParts(GameTestHelper helper, StoreRigs.Store rig, List<CrateBlockEntity> crates, List<Item> chain, RandomSource random) {
        DepotStock stock = rig.depot().stock();
        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, false);
        BigInteger sum = BigInteger.ZERO;
        for (Item form : chain) {
            int count = 1 + random.nextInt(900);
            helper.assertValueEqual(stock.insert(new ItemStack(form), count, false), count, "the rig: " + form + " that went in");
            sum = sum.add(worth(chain, new ItemStack(form), count));
        }
        helper.assertValueEqual(stock.holdings().size(), chain.size(), "kinds without the add-on, of " + chain);
        for (int time = 1; time <= 3; time++) {
            StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
            String when = " of " + chain + " once the add-on is in for the " + time + ". time";
            helper.assertValueEqual(stock.holdings().size(), 1, "kinds" + when);
            DepotStock.Holding holding = stock.holdings().iterator().next();
            helper.assertValueEqual(BigInteger.valueOf(holding.count()), sum, "the number" + when);
            for (int form = 0; form < chain.size(); form++) {
                helper.assertValueEqual(stock.held(new ItemStack(chain.get(form))), holding.count() / holding.family().unit(form), chain.get(form) + when);
            }
            reread(helper, crates);
            helper.assertValueEqual(BigInteger.valueOf(stock.holdings().iterator().next().count()), sum, "the number out of a save" + when);
            StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, false);
            stock.items();
            helper.assertValueEqual(all(crates, chain), sum, "what lies in the Crates of " + chain + " once it is out for the " + time + ". time");
            reread(helper, crates);
            stock.items();
            helper.assertValueEqual(all(crates, chain), sum, "and out of a save");
        }
        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
        BigInteger out = BigInteger.ZERO;
        for (int form = chain.size() - 1; form >= 0; form--) {
            ItemStack one = new ItemStack(chain.get(form));
            out = out.add(worth(chain, one, stock.take(one, Long.MAX_VALUE, false)));
        }
        helper.assertValueEqual(out, sum, "what comes out again, the largest form of " + chain + " first");
        helper.assertValueEqual(stock.emptyCrates(), stock.crateCount(), "empty Crates after it");
    }

    private static void reread(GameTestHelper helper, List<CrateBlockEntity> crates) {
        var registries = helper.getLevel().registryAccess();
        crates.forEach(crate -> crate.loadWithComponents(crate.saveWithoutMetadata(registries), registries));
    }

    /**
     * Crates of a version that counted no more than three forms as one: the nugget with its ingot and block, and the first packed block
     * with the next two, each number in the smallest of its three. With the add-on all of them are one number, and it is the sum. Mutation:
     * {@code CrateBlockEntity.asOneKind} takes its number for one in the smallest form.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aChainThatWasCutInThreesBecomesWholeAgain(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            DepotStock stock = rig.depot().stock();
            RandomSource random = RandomSource.create(SEED);
            for (boolean metal : new boolean[]{false, true}) {
                for (int length = 4; length <= 12; length++) {
                    List<Item> chain = chain(metal, length);
                    with(helper, recipes(chain), () -> {
                        BigInteger sum = BigInteger.ZERO;
                        for (int from = 0; from < chain.size(); from += 3) {
                            Item smallest = chain.get(from);
                            boolean nuggets = smallest == Items.IRON_NUGGET;
                            long count = 1 + random.nextInt(100_000);
                            StoreRigs.holds(helper, crates.get(from), smallest, nuggets ? Items.IRON_INGOT : smallest, nuggets ? 9 : 1, count);
                            sum = sum.add(worth(chain, new ItemStack(smallest), count));
                        }
                        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
                        helper.assertValueEqual(stock.holdings().size(), 1, "kinds of " + chain + " that were counted in threes");
                        helper.assertValueEqual(BigInteger.valueOf(stock.holdings().iterator().next().count()), sum, "the number of them");
                        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, false);
                        stock.items();
                        helper.assertValueEqual(all(crates, chain), sum, "what lies in the Crates of " + chain + " without the add-on");
                    });
                    empty(helper, crates);
                }
            }
        }).thenSucceed();
    }

    /**
     * Recipes come and go with their mods: a chain that loses its far end, or all of it, has the same number in its Crates, and has it still when
     * they are back. Mutation: {@code CrateBlockEntity.countInMain} lays nothing out.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aChainThatLosesItsModLosesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            DepotStock stock = rig.depot().stock();
            for (boolean metal : new boolean[]{false, true}) {
                List<Item> chain = chain(metal, 12);
                BigInteger[] sum = {BigInteger.ZERO};
                with(helper, recipes(chain), () -> {
                    StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
                    for (int form = 0; form < 5; form++) {
                        helper.assertValueEqual(stock.insert(new ItemStack(chain.get(form)), 7, false), 7, "the rig: " + chain.get(form) + " that went in");
                    }
                    sum[0] = all(crates, chain);
                });
                for (int left = 11; left >= 1; left--) {
                    String when = " with the first " + left + " of " + chain + " left";
                    with(helper, recipes(chain.subList(0, left)), () -> {
                        stock.items();
                        int lie = helper.getEntities(EntityType.ITEM).stream().filter(item -> chain.contains(item.getItem().getItem()))
                                .mapToInt(item -> item.getItem().getCount()).sum();
                        helper.assertValueEqual(all(crates, chain).add(BigInteger.valueOf(lie)), sum[0], "what is in the Crates and before them" + when);
                    });
                }
                with(helper, recipes(chain), () -> {
                    helper.assertValueEqual(stock.holdings().size(), 1, "kinds once the recipes are back");
                    helper.assertTrue(all(crates, chain).add(BigInteger.valueOf(8)).compareTo(sum[0]) >= 0, "what is in the Crates once the recipes are back");
                });
                empty(helper, crates);
                helper.getEntities(EntityType.ITEM).forEach(Entity::discard);
            }
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the end of a number

    /**
     * Crates with more of the largest form than there is a number for in the smallest. Nothing turns over: no count is below nothing, what comes out
     * is what lies there less, a Crate that has too many stays a kind by itself until less is in it, and then it is counted with the
     * others. Mutations: {@code asOneKind} multiplies without looking; {@code Holding.add} adds without a stop.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void noNumberOfALongChainEverTurnsOver(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            DepotStock stock = rig.depot().stock();
            List<Item> chain = chain(false, 12);
            ItemStack smallest = new ItemStack(chain.getFirst());
            ItemStack largest = new ItemStack(chain.getLast());
            long unit = ItemFamily.LARGEST_UNIT;
            with(helper, recipes(chain), () -> {
                StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
                // One Crate with too many for a number, and a few of the smallest beside it.
                long many = 1_000_000_000_000L;
                StoreRigs.holds(helper, crates.getFirst(), chain.getLast(), chain.getLast(), 1, many);
                helper.assertValueEqual(stock.insert(smallest, 100, false), 100, "the smallest that go in beside a Crate with too many of the largest");
                helper.assertValueEqual(stock.held(smallest), 100L, "the smallest there are, beside it");
                helper.assertValueEqual(stock.held(largest), many, "the largest there are");
                helper.assertValueEqual(stock.insert(largest, 1, false), 0, "the largest that go in, where no Crate has room for one");
                helper.assertValueEqual(stock.take(largest, many - 1_000, false), many - 1_000, "the largest that come out");
                helper.assertValueEqual(stock.held(smallest), 1_000 * unit + 100, "the smallest there are, once there are few enough to count together");
                helper.assertValueEqual(stock.holdings().stream().filter(holding -> holding.count() > 0).count(), 1L, "kinds then");
                empty(helper, crates);

                // Every Crate nearly as full as a number goes: their sum is no number any more.
                long each = Long.MAX_VALUE - 7;
                crates.forEach(crate -> StoreRigs.holds(helper, crate, chain.getFirst(), chain.getFirst(), 1, each));
                BigInteger there = all(crates, chain);
                DepotStock.Holding holding = stock.holdingOf(smallest);
                helper.assertValueEqual(holding.count(), Long.MAX_VALUE, "what a Depot says of more than there is a number for");
                helper.assertTrue(stock.items() == Long.MAX_VALUE && stock.fillPermille() == 1_000, "its items and how full it is: " + stock.items() + ", " + stock.fillPermille());
                for (Item form : List.of(chain.getLast(), chain.get(6), chain.getFirst())) {
                    ItemStack one = new ItemStack(form);
                    helper.assertValueEqual(stock.insert(one, 64, false), 0, form + " that goes in there");
                    helper.assertValueEqual(stock.extract(holding, chain.indexOf(form), 64, false), 64, form + " that comes out there");
                    there = there.subtract(worth(chain, one, 64));
                    helper.assertValueEqual(all(crates, chain), there, "what is left of it after 64 " + form);
                    helper.assertTrue(stock.held(one) > 0 && holding.count() > 0, "and every number is above nothing: " + stock.held(one) + ", " + holding.count());
                }
                empty(helper, crates);
            });
        }).thenSucceed();
    }

    /**
     * With a ring as strong as a config can make it, each Crate has room for the largest number there is. Crates with one piece of the largest
     * form less than that take one more each and then no other, in whichever form, and the Depot's own number is what lies there.
     * Mutation: {@code CrateBlockEntity.MOST} is the largest long.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aLongChainStopsAtTheLargestNumberThereIs(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper, StorageRing.EXOTIC_MATTER);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            DepotStock stock = rig.depot().stock();
            List<Item> chain = chain(false, 12);
            List<? extends Number> before = ServerConfig.STORE_RING_FACTORS.get();
            try {
                ServerConfig.STORE_RING_FACTORS.set(List.of(1, 1, 1, 1e15));
                with(helper, recipes(chain), () -> {
                    StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
                    ItemStack one = new ItemStack(chain.getLast());
                    ItemStack smallest = new ItemStack(chain.getFirst());
                    long capacity = CrateBlockEntity.capacityFor(ItemFamily.of(helper.getLevel(), one), 1e18);
                    crates.forEach(crate -> StoreRigs.holds(helper, crate, chain.getFirst(), chain.getFirst(), 1, capacity - ItemFamily.LARGEST_UNIT));
                    BigInteger there = all(crates, chain);
                    helper.assertValueEqual(stock.insert(one, Integer.MAX_VALUE, false), crates.size(), "the largest that go in, where each Crate has room for one");
                    there = there.add(worth(chain, one, crates.size()));
                    for (ItemStack more : List.of(one, smallest)) {
                        helper.assertValueEqual(stock.insert(more, Integer.MAX_VALUE, false), 0, more + " that goes in after that");
                    }
                    helper.assertValueEqual(all(crates, chain), there, "what lies there is what went in");
                    helper.assertValueEqual(BigInteger.valueOf(stock.holdingOf(one).count()), there, "and the Depot's own number is that");
                    helper.assertValueEqual(stock.fillPermille(), 1_000, "how full it is then, in thousandths");
                });
            } finally {
                ServerConfig.STORE_RING_FACTORS.set(before);
                empty(helper, crates);
            }
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ Show as

    /**
     * For chains of one to twelve forms, any number of pieces, each choice there is and Filters of every mix: what the slots list. In one form as
     * many whole ones as there are; in all forms the digits of the number, the largest first, which add up to what is there. A form that no slot
     * lists still comes out while there is enough of the kind, and what may go in is the same whatever is chosen. Mutations:
     * {@code DepotStock.listed} counts the whole number under each form; {@code take} gives what is listed and no more.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void whatTheSlotsOfAKindListAddsUp(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            List<CrateBlockEntity> crates = crates(helper, rig);
            RandomSource random = RandomSource.create(SEED);
            List<String> wrong = new ArrayList<>();
            int[] looked = new int[1];
            for (boolean metal : new boolean[]{false, true}) {
                for (int length = 1; length <= 12 && wrong.isEmpty(); length++) {
                    List<Item> chain = chain(metal, length);
                    with(helper, recipes(chain), () -> {
                        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
                        for (int round = 0; round < 6; round++) {
                            long most = unit(1 + random.nextInt(chain.size())) * (1 + random.nextInt(20));
                            long count = 1 + Math.floorMod(random.nextLong(), most);
                            empty(helper, crates);
                            StoreRigs.holds(helper, crates.getFirst(), chain.getFirst(), chain.getFirst(), 1, count);
                            if (round % 2 == 0) {
                                // No Crate is empty: what goes in has room in the one it lies in, and nowhere else.
                                crates.subList(1, crates.size()).forEach(crate -> StoreRigs.holds(helper, crate, Items.DIRT, Items.DIRT, 1, 64));
                            }
                            lists(helper, rig, chain, count, random, wrong, looked);
                        }
                    });
                }
            }
            empty(helper, crates);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().limit(3).toList());
            helper.assertTrue(looked[0] > 3_000, "the rig: only " + looked[0] + " ways to look");
        }).thenSucceed();
    }

    private static long unit(int form) {
        return form >= 12 ? ItemFamily.LARGEST_UNIT * 9 : ItemFamily.unitOf(form);
    }

    private static void lists(GameTestHelper helper, StoreRigs.Store rig, List<Item> chain, long count, RandomSource random, List<String> wrong, int[] looked) {
        DepotStock stock = rig.depot().stock();
        ItemFamily family = stock.holdingOf(new ItemStack(chain.getFirst())).family();
        int forms = chain.size();
        int main = family.main();
        List<List<Integer>> takes = new ArrayList<>();
        for (int shown = ShownForms.ALL; shown < forms; shown++) {
            rig.depot().showAs(family, main);
            rig.depot().showAs(family, shown);
            List<Integer> fits = new ArrayList<>();
            IItemHandler in = StoreTests.items(helper, rig.crown(), Direction.UP);
            for (Item form : chain) {
                fits.add(64 - ItemHandlerHelper.insertItemStacked(in, new ItemStack(form, 64), true).getCount());
            }
            takes.add(fits);
            for (int filters = 0; filters < 4; filters++) {
                List<Integer> lets = IntStream.range(0, forms).filter(form -> random.nextBoolean()).boxed().toList();
                boolean all = filters == 0 || lets.isEmpty();
                if (all) {
                    lets = IntStream.range(0, forms).boxed().toList();
                }
                rig.hatch(rig.floor()).filter().setStackInSlot(0, all ? ItemStack.EMPTY : StoreRigs.only(lets.stream().map(chain::get).toArray(Item[]::new)));
                StoreDoor.Items door = (StoreDoor.Items) StoreTests.items(helper, rig.floor(), Direction.EAST);
                Map<Item, Long> seen = new LinkedHashMap<>();
                int slots = 0;
                for (int slot = 0; slot < door.getSlots(); slot++) {
                    ItemStack stack = door.getStackInSlot(slot);
                    long listed = door.listed(slot);
                    if (!stack.is(Items.DIRT) && listed > 0) {
                        slots++;
                        seen.merge(stack.getItem(), listed, Long::sum);
                    }
                    if (stack.isEmpty() != (listed == 0) || stack.getCount() != (int) Math.min(listed, stack.getCount())) {
                        wrong.add("a slot with " + stack + " lists " + listed);
                    }
                }
                Map<Item, Long> wanted = new LinkedHashMap<>();
                if (shown == ShownForms.ALL && forms > 1) {
                    long rest = count;
                    for (int form = forms - 1; form >= 0; form--) {
                        if (lets.contains(form) && rest >= ItemFamily.unitOf(form)) {
                            wanted.put(chain.get(form), rest / ItemFamily.unitOf(form));
                            rest %= ItemFamily.unitOf(form);
                        }
                    }
                } else {
                    int form = lets.contains(shown) ? shown : -1;
                    // Else the first that may pass: the main one, the larger ones, the smaller ones.
                    for (int next = main; form < 0 && next < forms; next++) {
                        form = lets.contains(next) ? next : -1;
                    }
                    for (int next = main - 1; form < 0 && next >= 0; next--) {
                        form = lets.contains(next) ? next : -1;
                    }
                    if (count >= ItemFamily.unitOf(form)) {
                        wanted.put(chain.get(form), count / ItemFamily.unitOf(form));
                    }
                }
                String what = count + " of " + chain + " shown as " + (shown == ShownForms.ALL ? "all" : chain.get(shown)) + " to a Filter of " + lets;
                if (!seen.equals(wanted) || slots != seen.size()) {
                    wrong.add(what + " are listed as " + seen + " in " + slots + " slots and not " + wanted);
                }
                for (int form = 0; form < forms; form++) {
                    long out = door.take(new ItemStack(chain.get(form)), Long.MAX_VALUE, true);
                    long may = lets.contains(form) ? count / ItemFamily.unitOf(form) : 0;
                    if (out != may) {
                        wrong.add(what + " give " + out + " " + chain.get(form) + " and not " + may);
                    }
                }
                looked[0]++;
            }
        }
        if (new HashSet<>(takes).size() != 1) {
            wrong.add("what goes in of " + chain + " depends on what is shown: " + takes);
        }
    }

    /**
     * A Filter that asks for one form gets that form, on a hatch and on a pad, whatever is shown to others; and a pad without one
     * gets the form that is shown. Mutation: {@code LinkTransfer} opens the door without the pad's Filter.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aFilterGetsTheFormItAsksForWhateverIsShown(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(8, 2, 8), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        rig.lay(HatchKind.ITEM);
        BlockPos into = new BlockPos(5, 2, 6);
        List<Item> forms = List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            DepotStock stock = rig.depot().stock();
            LogicPadTests.pad(helper, rig.floor().east(), Direction.WEST);
            PadFace from = LogicPadTests.face(helper, rig.floor().east(), Direction.WEST);
            PadChannel out = from.link(0, TransferKind.ITEM);
            for (int shown = ShownForms.ALL; shown < forms.size(); shown++) {
                for (int asked = -1; asked < forms.size(); asked++) {
                    for (boolean onPad : new boolean[]{true, false}) {
                        helper.setBlock(into, Blocks.AIR);
                        LogicPadTests.barrel(helper, into);
                        stock.take(new ItemStack(Items.IRON_NUGGET), Long.MAX_VALUE, false);
                        helper.assertValueEqual(stock.insert(new ItemStack(Items.IRON_NUGGET), 9_999, false), 9_999, "the rig: nuggets that go in");
                        rig.depot().showAs(stock.holdingOf(new ItemStack(Items.IRON_NUGGET)).family(), shown);
                        ItemStack filter = asked < 0 ? ItemStack.EMPTY : StoreRigs.only(forms.get(asked));
                        from.filterHandler().setStackInSlot(PadFace.filterSlot(0, TransferKind.ITEM), onPad ? filter.copy() : ItemStack.EMPTY);
                        rig.hatch(rig.floor()).filter().setStackInSlot(0, onPad ? ItemStack.EMPTY : filter.copy());
                        int moved = LinkTransfer.moveItems(out, Distribution.NEAREST_FIRST,
                                StoreTests.items(helper, rig.floor(), Direction.EAST), List.of(LogicPadTests.face(helper, into.south())), 0, 4);
                        // Of all forms the largest lies in the first slot.
                        Item wanted = asked >= 0 ? forms.get(asked) : shown == ShownForms.ALL ? Items.IRON_BLOCK : forms.get(shown);
                        IItemHandler got = StoreTests.items(helper, into, Direction.UP);
                        helper.assertTrue(moved == 4 && got.getStackInSlot(0).is(wanted) && got.getStackInSlot(0).getCount() == 4,
                                "what a send takes of iron shown as " + shown + " by a Filter of " + asked + " on the " + (onPad ? "pad" : "hatch") + ": "
                                        + got.getStackInSlot(0) + " and not 4 " + wanted);
                    }
                }
            }
        }).thenSucceed();
    }

    /**
     * What was chosen is there after a save, after the add-on was away, and on a second Depot after a Config Card; the main form is no choice and
     * leaves nothing behind; a name nobody knows stays and does nothing. Mutations: {@code DepotBlockEntity} does not save it;
     * the card's text is not read.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void whatWasChosenStaysChosen(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        StoreRigs.Store other = StoreRigs.depot(helper, CORNER.east(8), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, other.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 9);
        StoreRigs.crate(helper, other.inside(1, 0, 0), new ItemStack(Items.GOLD_INGOT), 9);
        StoreRigs.crate(helper, other.inside(2, 0, 0), new ItemStack(Items.COAL), 9);
        other.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            var registries = helper.getLevel().registryAccess();
            DepotBlockEntity depot = rig.depot();
            List<Item> kinds = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COAL);
            kinds.forEach(kind -> depot.stock().insert(new ItemStack(kind), 100, false));
            CompoundTag untouched = depot.saveWithoutMetadata(registries);
            helper.assertFalse(untouched.contains("ShownAs"), "a Depot nobody chose anything in says something of it in its save");
            Map<Item, Integer> chosen = Map.of(Items.IRON_INGOT, 2, Items.GOLD_INGOT, ShownForms.ALL, Items.COAL, 0);
            chosen.forEach((kind, form) -> depot.showAs(family(depot, kind), form));
            shows(helper, depot, chosen, "once it was chosen");

            StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, false);
            helper.assertValueEqual(depot.stock().getStackInSlot(0).getItem(), Items.IRON_INGOT, "what is shown of the iron without the add-on");
            CompoundTag saved = depot.saveWithoutMetadata(registries);
            CompoundTag names = saved.getCompound("ShownAs");
            names.putString("gone_mod:tin_ingot", "gone_mod:tin_block");
            names.putString("no name at all", "x");
            names.putString("minecraft:dirt", "Not A Name");
            depot.loadWithComponents(saved, registries);
            StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
            shows(helper, depot, chosen, "after a save without the add-on, and with it again");
            CompoundTag again = depot.saveWithoutMetadata(registries).getCompound("ShownAs");
            helper.assertValueEqual(again.getString("gone_mod:tin_ingot"), "gone_mod:tin_block", "what is kept for a mod that is away");
            helper.assertValueEqual(again.size(), 3, "names in the save: " + again);

            MachineConfigSnapshot card = MachineCardTests.reread(helper, MachineConfigSnapshot.copyOf(depot));
            other.depot().showAs(family(other.depot(), Items.COAL), 1);
            MachineRun.now(player, card, other.depot());
            shows(helper, other.depot(), chosen, "on another Depot, by a Config Card");

            chosen.keySet().forEach(kind -> depot.showAs(family(depot, kind), family(depot, kind).main()));
            helper.assertValueEqual(depot.saveWithoutMetadata(registries).getCompound("ShownAs").size(), 1, "names left once each is shown in its main form again");
            MachineRun.now(player, MachineCardTests.reread(helper, MachineConfigSnapshot.copyOf(depot)), other.depot());
            shows(helper, other.depot(), Map.of(Items.IRON_INGOT, 1, Items.GOLD_INGOT, 1, Items.COAL, 0), "on the other after the card of one with nothing chosen");
        }).thenSucceed();
    }

    private static ItemFamily family(DepotBlockEntity depot, Item kind) {
        return depot.stock().holdingOf(new ItemStack(kind)).family();
    }

    private static void shows(GameTestHelper helper, DepotBlockEntity depot, Map<Item, Integer> chosen, String when) {
        chosen.forEach((kind, form) -> helper.assertValueEqual(depot.stock().holdingOf(new ItemStack(kind)).shownAs(), form, "the form " + kind + " is shown in " + when));
    }

    /** Hundreds of choices on one card: as many as its texts hold, each of them whole, and no text longer than a card takes. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aCardCarriesAsManyChoicesAsItHolds(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            var registries = helper.getLevel().registryAccess();
            DepotBlockEntity depot = rig.depot();
            CompoundTag saved = depot.saveWithoutMetadata(registries);
            CompoundTag names = new CompoundTag();
            for (int kind = 0; kind < 900; kind++) {
                names.putString("some_mod:a_rather_long_name_of_a_metal_" + kind, "some_mod:a_block_of_it_" + kind);
            }
            saved.put("ShownAs", names);
            depot.loadWithComponents(saved, registries);
            MachineConfigSnapshot card = MachineCardTests.reread(helper, MachineConfigSnapshot.copyOf(depot));
            saved.remove("ShownAs");
            depot.loadWithComponents(saved, registries);
            MachineRun.now(player, card, depot);
            CompoundTag got = depot.saveWithoutMetadata(registries).getCompound("ShownAs");
            helper.assertTrue(got.size() >= 100 && got.size() <= 900, "choices that came over: " + got.size());
            got.getAllKeys().forEach(kind -> helper.assertValueEqual(got.getString(kind), names.getString(kind), "the choice for " + kind));
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the window

    /**
     * The Depot's window as a player's client has it, which hears of everything through the packets alone: a click on a kind goes to the next form and
     * a right click back, round through every form and all of them; each is told once, with the number that is seen outside; what makes
     * no whole one is named and adds up. The key is there only while a kind has several forms. Mutations: {@code DepotList.showAs} always steps on;
     * {@code DepotList.send} does not look at the form.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void theWindowTurnsAKindThroughEveryForm(GameTestHelper helper) {
        StoreRigs.Store rig = depot(helper);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-show-as");
        helper.startSequence().thenExecuteAfter(STANDS, () -> {
            for (boolean metal : new boolean[]{false, true}) {
                for (int length = 1; length <= 12; length++) {
                    List<Item> chain = chain(metal, length);
                    with(helper, recipes(chain), () -> turnsRound(helper, player, rig, chain));
                }
            }
        }).thenSucceed();
    }

    private static void turnsRound(GameTestHelper helper, ServerPlayer player, StoreRigs.Store rig, List<Item> chain) {
        List<CrateBlockEntity> crates = crates(helper, rig);
        DepotBlockEntity depot = rig.depot();
        empty(helper, crates);
        StoreRigs.countsItsAddOn(helper, rig, StoreAddOn.COMPRESSION, true);
        long count = ItemFamily.unitOf(chain.size() - 1) * 5 + 4_711;
        StoreRigs.holds(helper, crates.getFirst(), chain.getFirst(), chain.getFirst(), 1, count);
        StoreRigs.holds(helper, crates.get(1), Items.DIRT, Items.DIRT, 1, 64);
        DepotMenu server = new DepotMenu(7, player.getInventory(), depot);
        DepotMenu client = new DepotMenu(7, player.getInventory(), depot);
        tell(server, client, player);
        int forms = chain.size();
        helper.assertValueEqual(client.list().hasForms(), forms > 1, "whether the key is there, with a chain of " + forms);
        helper.assertValueEqual(client.storeChrome().contains(DepotMenu.SHOW_AS), forms > 1, "whether the window has its key, with a chain of " + forms);
        helper.assertValueEqual(client.list().choices().size(), forms > 1 ? 1 : 0, "kinds to choose for, with a chain of " + forms);
        MachineFrameworkTests.assertWindow(helper, "depot with a chain of " + forms, client);
        if (forms == 1) {
            return;
        }
        ItemFamily family = depot.stock().holdingOf(new ItemStack(chain.getFirst())).family();
        List<Integer> ways = client.list().waysToShow(client.list().choices().getFirst());
        helper.assertValueEqual(Set.copyOf(ways), Set.copyOf(IntStream.range(ShownForms.ALL, forms).boxed().toList()), "what there is to choose");
        helper.assertTrue(ways.size() == forms + 1 && ways.getFirst() == family.main() && ways.getLast() == ShownForms.ALL, "in this order: " + ways);
        List<Integer> round = new ArrayList<>();
        for (int way : new int[]{1, -1}) {
            round.clear();
            for (int press = 0; press <= forms; press++) {
                DepotMenu.Cell cell = client.list().choices().getFirst();
                round.add(cell.form());
                saysTheSame(helper, depot, client, cell, count, chain);
                List<Turn> turns = DepotList.turns(client.list().choices());
                int button = way > 0 ? turns.getFirst().on() : turns.getFirst().back();
                // A few presses a tick are heard; this test goes round in one.
                WheelTests.asked().remove(player);
                helper.assertTrue(server.clickMenuButton(player, button), "a press is heard");
                helper.assertValueEqual(depot.stock().holdingOf(new ItemStack(chain.getFirst())).shownAs(),
                        ways.get(Math.floorMod(ways.indexOf(cell.form()) + way, ways.size())), "the form after " + cell.form() + " of " + chain + ", " + way);
                tell(server, client, player);
            }
            List<Integer> wanted = new ArrayList<>(ways);
            if (way < 0) {
                Collections.reverse(wanted.subList(1, wanted.size()));
            }
            helper.assertValueEqual(round, wanted, "once round the forms of " + chain + ", " + way);
        }
        helper.assertFalse(server.clickMenuButton(player, DepotMenu.BUTTON_SHOW_AS + 2 * 9_999), "a press on a kind that is not there is heard");
        int dirt = client.list().cells().stream().filter(cell -> cell.stack().is(Items.DIRT)).findFirst().orElseThrow().row();
        helper.assertFalse(server.clickMenuButton(player, DepotMenu.BUTTON_SHOW_AS + 2 * dirt), "a press on a kind of one form is heard");
    }

    private static void tell(DepotMenu server, DepotMenu client, ServerPlayer player) {
        try {
            Method send = DepotList.class.getDeclaredMethod("send", ServerPlayer.class, int.class, DepotStock.class);
            send.setAccessible(true);
            send.invoke(server.list(), player, 7, server.machine().stock());
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the rig: a list that is not sent: " + e);
        }
        if (LogicPadTests.toldLast(player) instanceof DepotListPayload told) {
            client.list().update(told.rows());
        }
    }

    /** What the cell says is what a hatch lists, and what it leaves out is named. */
    private static void saysTheSame(GameTestHelper helper, DepotBlockEntity depot, DepotMenu client, DepotMenu.Cell cell, long count, List<Item> chain) {
        DepotStock stock = depot.stock();
        Map<Item, Long> listed = new LinkedHashMap<>();
        stock.eachKind((stack, many) -> listed.put(stack.getItem(), many));
        listed.remove(Items.DIRT);
        List<DepotList.Left> left = client.list().notShown(cell);
        String what = " of " + count + " of " + chain + " shown as " + cell.form();
        if (cell.form() == ShownForms.ALL) {
            helper.assertTrue(left.isEmpty(), "nothing is left out" + what + ": " + left);
            return;
        }
        helper.assertValueEqual(listed.getOrDefault(cell.stack().getItem(), 0L), cell.count(), "the number in the window beside the one outside" + what);
        BigInteger all = worth(chain, cell.stack(), cell.count());
        for (DepotList.Left rest : left) {
            all = all.add(worth(chain, rest.of(), rest.count()));
        }
        helper.assertValueEqual(all, BigInteger.valueOf(count), "what is shown and what is named as left out" + what);
        helper.assertValueEqual(client.list().isChosen(cell), cell.form() != ItemFamily.workedWith(chain.stream().map(ItemStack::new).toList()), "whether it is lit" + what);
    }
}
