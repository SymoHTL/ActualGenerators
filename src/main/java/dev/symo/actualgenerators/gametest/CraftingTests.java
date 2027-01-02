package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.processing.HeatingCoilBlock;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModFluids;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * The mod has to be playable without the creative menu.
 *
 * <p>This is the guardrail for that: every item the mod registers must be within a survival
 * player's reach. It fails the moment somebody adds a block and forgets its recipe, which is
 * exactly the sort of thing nobody notices until a player asks why the new machine is not in JEI.
 *
 * <p>"Within reach" is walked, not looked up. A player starts with everything that is not ours
 * and with the blocks of ours that the ore features lay in the overworld
 * ({@link OreTests#laidInTheOverworld}). From there, round after round until nothing is added:
 * a block that stands can be mined (with and without Silk Touch) and what its loot table gives
 * is had; a block whose item is had can be put down; a recipe whose every ingredient is had
 * gives its results -- on a crafting table or in a furnace at once, in the Resonance Crusher
 * once that can be made, in the Crude Blast Furnace once the furnace, its bricks and its two
 * item hatches can, and a hotter one in the Electric Blast Furnace once that, its casing, its
 * bricks, an energy input hatch and the coil the heat asks for can, and in the Refinery or the
 * Chemical Reactor once that, its wall blocks, an energy input hatch and the hatches its recipe
 * passes through can. Fluids are walked too: water and lava are had, a fluid of ours once a
 * recipe that makes it can run or, for Thermal Brine, once the Geothermal Tap and its plate and
 * a fluid output hatch can be had; a fluid had is a bucket of it had, and a recipe that takes a
 * fluid waits for it. So an ingot nothing smelts, a lump no ore drops, an ore no biome holds and
 * a recipe that asks for a tag with nothing in it all leave something out of reach, named in the
 * failure with the recipe that would have made it and what that recipe is waiting for.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CraftingTests {
    private static final String EMPTY = "empty";
    /**
     * What has no use before the Compound Pebble has its recipe, which takes one of it. The pebble's two nuggets are not here: each is part
     * of a thing that is used. Gone from here with that recipe: {@link #everyMaterialOfOursIsUsed} is red for what is used and still here.
     */
    private static final Set<Supplier<Item>> WAITS_FOR_THE_PEBBLE = Set.of(ModItems.QUARK_GLUE);

    /** No recipe makes these yet: the last Storage Ring waits for the material it is made of. One that can be had leaves the list. */
    private static final Set<String> NOT_YET = Set.of("exotic_matter_storage_ring");

    private CraftingTests() {
    }

    @GameTest(template = EMPTY)
    public static void everythingTheModAddsCanBeMade(GameTestHelper helper) {
        Reach reach = new Reach(helper.getLevel());
        List<String> missing = new ArrayList<>();

        for (var holder : ModItems.ITEMS.getEntries()) {
            Item item = holder.get();
            boolean waits = NOT_YET.contains(holder.getId().getPath());
            if (waits && reach.has(item)) {
                missing.add(holder.getId() + " not any more: it can be made, take it off NOT_YET");
            } else if (!waits && !reach.has(item)) {
                missing.add(holder.getId() + " (" + reach.why(item) + ")");
            }
        }

        helper.assertTrue(missing.isEmpty(), "a survival player cannot get " + missing);
        helper.succeed();
    }

    /**
     * A material of ours that no recipe takes is a dead end in a player's chest: the circuit
     * board, Lithium Carbonate, salt, tungsten, aluminium, lead and silver all were until the
     * re-gating. A material is an item of ours with no behaviour of its own
     * (exactly {@link Item}, so no block, tool, upgrade or bucket). A round trip is not a use:
     * lead ingot, its dust and its block turn into each other and nothing else, so all three
     * count as unused until something outside that circle takes one of them. Polymer Decking,
     * which never comes back apart, is a use of Polymer, and so is a black hole of what makes one.
     */
    @GameTest(template = EMPTY)
    public static void everyMaterialOfOursIsUsed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, Set<Item>> gives = new HashMap<>();
        Map<Item, Set<Item>> madeFrom = new HashMap<>();
        List<Set<Item>[]> edges = new ArrayList<>();
        Set<Item> forAHole = new HashSet<>();
        for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
            Set<Item> in = new HashSet<>();
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                for (ItemStack option : ingredient.getItems()) {
                    in.add(option.getItem());
                }
            }
            if (recipe.value() instanceof ChemicalRecipe chemical && chemical.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE) {
                forAHole.addAll(in);
            }
            Set<Item> out = new HashSet<>();
            for (ItemStack result : results(level, recipe)) {
                out.add(result.getItem());
            }
            for (Item from : in) {
                gives.computeIfAbsent(from, k -> new HashSet<>()).addAll(out);
            }
            for (Item to : out) {
                madeFrom.computeIfAbsent(to, k -> new HashSet<>()).addAll(in);
            }
            @SuppressWarnings("unchecked")
            Set<Item>[] edge = new Set[]{in, out};
            edges.add(edge);
        }
        List<String> unused = new ArrayList<>();
        for (var holder : ModItems.ITEMS.getEntries()) {
            Item item = holder.get();
            if (item.getClass() != Item.class) {
                continue;
            }
            // Its circle: what it turns into that turns back into it.
            Set<Item> circle = reached(item, gives);
            circle.retainAll(reached(item, madeFrom));
            boolean used = !Collections.disjoint(circle, forAHole);
            for (Set<Item>[] edge : edges) {
                if (edge[0].stream().anyMatch(circle::contains) && edge[1].stream().anyMatch(out -> !circle.contains(out))) {
                    used = true;
                    break;
                }
            }
            if (used == WAITS_FOR_THE_PEBBLE.stream().anyMatch(waits -> waits.get() == item)) {
                unused.add(holder.getId().getPath() + (used ? " (but it is used, and no longer waits for a recipe)" : ""));
            }
        }
        helper.assertTrue(unused.isEmpty(), "no recipe takes " + unused
                + " into anything that does not turn back into it");
        helper.succeed();
    }

    /**
     * A recipe of ours uses up what it takes. Every crafting recipe of ours is laid in a grid the
     * way a player lays it, each ingredient an item of ours where it can be one and charged where
     * it holds energy, and what stays in the grid after the craft is looked at: nothing of ours
     * may stay but a tool one use older (the Hammer). A charged Flux Crystal came back empty out
     * of the Flux Coupler's recipe while an empty one was used up, so the dearer crystal was the
     * one that cost nothing.
     */
    @GameTest(template = EMPTY)
    public static void aRecipeOfOursGivesNothingOfOursBackButAWornTool(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!Reach.ours(holder.id())) {
                continue;
            }
            CraftingInput grid = gridFor(holder.value(), CraftingTests::charged);
            if (grid == null) {
                continue;
            }
            helper.assertTrue(holder.value().matches(grid, level),
                    holder.id() + " does not take the grid laid for it: " + grid.items());
            looked++;
            NonNullList<ItemStack> back = holder.value().getRemainingItems(grid);
            for (int i = 0; i < back.size(); i++) {
                ItemStack in = grid.getItem(i);
                ItemStack out = back.get(i);
                if (out.isEmpty() || !Reach.ours(BuiltInRegistries.ITEM.getKey(out.getItem()))) {
                    continue;
                }
                boolean worn = out.is(in.getItem()) && out.isDamageableItem()
                        && out.getDamageValue() > in.getDamageValue();
                if (!worn) {
                    wrong.add(holder.id() + " leaves " + described(out) + " where " + described(in) + " went in");
                }
            }
        }
        helper.assertTrue(looked > 0, "no crafting recipe of ours was laid in a grid");
        helper.assertTrue(wrong.isEmpty(), "a recipe gives back what it took: " + wrong);
        helper.succeed();
    }

    /**
     * What lies in the grid for one recipe is asked for by no other: of two that fit, the game offers whichever it finds
     * first, and the other thing can be crafted by nobody. The Hammer lay as the iron axe does, and no iron axe came out of
     * any crafting table. Every recipe of ours is laid and asked of the game's and of ours, every one of the game's of ours.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void noRecipeOfOursStandsInAnothersWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<RecipeHolder<CraftingRecipe>> ours = new ArrayList<>();
        List<RecipeHolder<CraftingRecipe>> theGames = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (Reach.ours(holder.id())) {
                ours.add(holder);
            } else if (holder.id().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
                theGames.add(holder);
            }
        }
        List<RecipeHolder<CraftingRecipe>> all = new ArrayList<>(ours);
        all.addAll(theGames);
        Set<String> wrong = new TreeSet<>();
        int laid = 0;
        for (RecipeHolder<CraftingRecipe> holder : all) {
            CraftingInput grid = gridFor(holder.value(), UnaryOperator.identity());
            if (grid == null) {
                continue;
            }
            laid++;
            for (RecipeHolder<CraftingRecipe> other : Reach.ours(holder.id()) ? all : ours) {
                if (other != holder && other.value().matches(grid, level)) {
                    wrong.add(holder.id() + " lies as " + other.id() + " does");
                }
            }
        }
        helper.assertTrue(ours.size() > 50 && laid > 500, "recipes to lay, only " + ours.size() + " of ours and " + laid + " in all");
        helper.assertTrue(wrong.isEmpty(), "two recipes of one shape, and the grid offers one: " + wrong);
        helper.succeed();
    }

    /**
     * A hatch crafted into another hatch (the other direction, or the grade above) keeps what it
     * carries: a fluid hatch broken full carries its fluid on the item, and the crafts made a
     * fresh hatch and the fluid was gone. Every crafting recipe of ours that takes a hatch and
     * makes one is laid with that hatch named and holding a bucket of water; what comes out must
     * carry both.
     */
    @GameTest(template = EMPTY)
    public static void aHatchCraftedIntoAnotherKeepsWhatItCarries(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<SimpleFluidContent> water = List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 1000)));
        Component name = Component.literal("Kept");
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!Reach.ours(holder.id())
                    || !(holder.value().getResultItem(level.registryAccess()).getItem() instanceof HatchBlockItem)) {
                continue;
            }
            CraftingInput grid = gridFor(holder.value(), stack -> {
                if (stack.getItem() instanceof HatchBlockItem) {
                    stack.set(DataComponents.CUSTOM_NAME, name);
                    stack.set(ModDataComponents.FLUIDS.get(), water);
                }
                return stack;
            });
            if (grid == null || grid.items().stream().noneMatch(stack -> stack.getItem() instanceof HatchBlockItem)) {
                continue;
            }
            helper.assertTrue(holder.value().matches(grid, level),
                    holder.id() + " does not take the grid laid for it: " + grid.items());
            looked++;
            ItemStack made = holder.value().assemble(grid, level.registryAccess());
            if (!water.equals(made.get(ModDataComponents.FLUIDS.get())) || !name.equals(made.get(DataComponents.CUSTOM_NAME))) {
                wrong.add(holder.id() + " made " + made + " carrying " + made.getComponentsPatch());
            }
        }
        helper.assertTrue(looked > 0, "no recipe of ours makes a hatch out of a hatch");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + looked
                + " hatch recipes lose what the hatch carried: " + wrong);
        helper.succeed();
    }

    /**
     * The grid a player lays for a recipe, or null for one no grid shows (a special recipe such
     * as the filter copy, or one with an ingredient that matches nothing): a shaped recipe as
     * drawn, a shapeless one in a row, each ingredient its first item of ours where it has one
     * and else its first item, made into what {@code ready} makes of it.
     */
    static @Nullable CraftingInput gridFor(CraftingRecipe recipe, UnaryOperator<ItemStack> ready) {
        if (recipe.isSpecial() || recipe.getIngredients().isEmpty()) {
            return null;
        }
        List<ItemStack> items = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            ItemStack[] options = ingredient.getItems();
            if (options.length == 0) {
                if (recipe instanceof ShapedRecipe) {
                    items.add(ItemStack.EMPTY);
                    continue;
                }
                return null;
            }
            ItemStack pick = Arrays.stream(options)
                    .filter(option -> Reach.ours(BuiltInRegistries.ITEM.getKey(option.getItem())))
                    .findFirst().orElse(options[0]);
            items.add(ready.apply(pick.copyWithCount(1)));
        }
        if (recipe instanceof ShapedRecipe shaped) {
            return CraftingInput.of(shaped.getWidth(), shaped.getHeight(), items);
        }
        return CraftingInput.of(items.size(), 1, items);
    }

    /** The stack with some energy in it, where it holds energy at all. */
    private static ItemStack charged(ItemStack stack) {
        IEnergyStorage energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (energy != null) {
            energy.receiveEnergy(Integer.MAX_VALUE, false);
        }
        return stack;
    }

    private static String described(ItemStack stack) {
        IEnergyStorage energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return BuiltInRegistries.ITEM.getKey(stack.getItem())
                + (energy == null ? "" : " holding " + energy.getEnergyStored() + " FE");
    }

    /** Everything the walk along the edges reaches from the item, the item included. */
    private static Set<Item> reached(Item start, Map<Item, Set<Item>> edges) {
        Set<Item> seen = new HashSet<>(Set.of(start));
        java.util.ArrayDeque<Item> queue = new java.util.ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            for (Item next : edges.getOrDefault(queue.poll(), Set.of())) {
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static List<ItemStack> results(ServerLevel level, RecipeHolder<?> holder) {
        if (holder.value() instanceof BlastSmeltingRecipe blast) {
            return blast.results();
        }
        if (holder.value() instanceof ChemicalRecipe chemical) {
            return chemical.results();
        }
        ItemStack result = holder.value().getResultItem(level.registryAccess());
        return result.isEmpty() ? List.of() : List.of(result);
    }

    /** What a block drops to a netherite pickaxe, and to one with silk touch. */
    static List<ItemStack> drops(ServerLevel level, Block block) {
        ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        return drops(level, List.of(new ItemStack(Items.NETHERITE_PICKAXE), silk), block);
    }

    private static List<ItemStack> drops(ServerLevel level, List<ItemStack> pickaxes, Block block) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack pickaxe : pickaxes) {
            out.addAll(block.defaultBlockState().getDrops(new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.TOOL, pickaxe)));
        }
        return out;
    }

    /** Everything a survival player can come to hold, and for what they cannot, why not. */
    private static final class Reach {
        private final ServerLevel level;
        private final Set<Item> have = new HashSet<>();
        private final Set<Fluid> fluids = new HashSet<>();
        /** The recipes that make something of ours, of the kinds a player can run without another mod's machine. */
        private final List<RecipeHolder<?>> recipes = new ArrayList<>();
        private final List<ItemStack> pickaxes;

        Reach(ServerLevel level) {
            this.level = level;
            ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.SILK_TOUCH), 1);
            pickaxes = List.of(new ItemStack(Items.NETHERITE_PICKAXE), silk);

            for (Item item : BuiltInRegistries.ITEM) {
                // The barrier is what an ingredient over an empty tag shows instead of an item.
                if (!ours(BuiltInRegistries.ITEM.getKey(item)) && item != Items.AIR && item != Items.BARRIER) {
                    have.add(item);
                }
            }
            for (Fluid fluid : BuiltInRegistries.FLUID) {
                if (!ours(BuiltInRegistries.FLUID.getKey(fluid)) && fluid != Fluids.EMPTY) {
                    fluids.add(fluid);
                }
            }

            for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
                // A recipe type its mod never registered has no key: one recipe among FTB
                // Continuum 2's mods has such a type (2026-12-20), and the walk threw on it.
                ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
                if (type == null) {
                    continue;
                }
                String kind = type.getNamespace();
                if (!kind.equals("minecraft") && !kind.equals(ActualGenerators.MODID)) {
                    continue;
                }
                if (results(recipe).stream().anyMatch(result -> ours(BuiltInRegistries.ITEM.getKey(result.getItem())))
                        || fluidResults(recipe).stream().anyMatch(result -> ours(BuiltInRegistries.FLUID.getKey(result.getFluid())))) {
                    recipes.add(recipe);
                }
            }

            Set<Block> standing = new HashSet<>(OreTests.laidInTheOverworld(level));
            Set<Block> mined = new HashSet<>();
            boolean grew = true;
            while (grew) {
                grew = false;
                for (var block : ModBlocks.BLOCKS.getEntries()) {
                    if (have.contains(block.get().asItem())) {
                        standing.add(block.get());
                    }
                }
                for (Block block : standing) {
                    if (mined.add(block)) {
                        for (ItemStack drop : drops(block)) {
                            grew |= have.add(drop.getItem());
                        }
                    }
                }
                for (RecipeHolder<?> recipe : recipes) {
                    if (waitingFor(recipe) == null) {
                        for (ItemStack result : results(recipe)) {
                            grew |= have.add(result.getItem());
                        }
                        for (FluidStack result : fluidResults(recipe)) {
                            grew |= fluids.add(result.getFluid());
                        }
                    }
                }
                if (tapWaitsFor() == null) {
                    grew |= fluids.add(ModFluids.THERMAL_BRINE.source().get());
                }
                if (has(ModItems.ARC_PYLON.get())) {
                    grew |= fluids.add(ModFluids.LIQUID_EXPERIENCE.source().get());
                }
                // A fluid had fills a bucket; a bucket had is its fluid.
                for (Fluid fluid : List.copyOf(fluids)) {
                    Item bucket = fluid.getBucket();
                    if (bucket != Items.AIR) {
                        grew |= have.add(bucket);
                    }
                }
                for (Item item : List.copyOf(have)) {
                    if (item instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
                        grew |= fluids.add(bucket.content);
                    }
                }
            }
        }

        /** What stops the Geothermal Tap from standing and filling a hatch, or null when nothing does. */
        private String tapWaitsFor() {
            for (ItemLike part : List.of(ModItems.GEOTHERMAL_TAP, ModItems.GEOTHERMAL_CASING, ModItems.FLUID_OUTPUT_HATCH)) {
                if (!has(part.asItem())) {
                    return "needs the Geothermal Tap, and " + BuiltInRegistries.ITEM.getKey(part.asItem()) + " cannot be had";
                }
            }
            return null;
        }

        boolean has(Item item) {
            return have.contains(item);
        }

        /** Every recipe that would make the item, each with what it is waiting for. */
        String why(Item item) {
            List<String> ways = new ArrayList<>();
            for (RecipeHolder<?> recipe : recipes) {
                if (results(recipe).stream().anyMatch(result -> result.is(item))) {
                    ways.add(recipe.id() + " " + waitingFor(recipe));
                }
            }
            if (item instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
                ways.add("its fluid: " + whyFluid(bucket.content));
            }
            return ways.isEmpty() ? "no recipe makes it and nothing in the ground drops it" : String.join("; ", ways);
        }

        private String whyFluid(Fluid fluid) {
            List<String> ways = new ArrayList<>();
            for (RecipeHolder<?> recipe : recipes) {
                if (fluidResults(recipe).stream().anyMatch(result -> result.getFluid().isSame(fluid))) {
                    ways.add(recipe.id() + " " + waitingFor(recipe));
                }
            }
            if (fluid.isSame(ModFluids.THERMAL_BRINE.source().get())) {
                ways.add("the tap " + tapWaitsFor());
            }
            if (fluid.isSame(ModFluids.LIQUID_EXPERIENCE.source().get())) {
                ways.add("needs the Arc Pylon, which cannot be had");
            }
            return ways.isEmpty() ? "nothing makes it" : String.join("; ", ways);
        }

        private boolean hasFluid(SizedFluidIngredient ingredient) {
            for (FluidStack option : ingredient.getFluids()) {
                if (fluids.contains(option.getFluid())) {
                    return true;
                }
            }
            return false;
        }

        /** What stops the recipe from being run with what is had, or null when nothing does. */
        private String waitingFor(RecipeHolder<?> holder) {
            Recipe<?> recipe = holder.value();
            RecipeType<?> type = recipe.getType();
            if (type == ModRecipes.CRUSHING.get()) {
                // Every block of the smallest, and the three hatches without which it does nothing.
                List<ItemLike> parts = new ArrayList<>(List.of(ModItems.ITEM_INPUT_HATCH, ModItems.ITEM_OUTPUT_HATCH, ModItems.ENERGY_INPUT_HATCH));
                parts.addAll(MultiblockPlan.of(ModBlocks.RESONANCE_CRUSHER.get()).blocks().keySet());
                for (ItemLike part : parts) {
                    if (!has(part.asItem())) {
                        return "needs the Resonance Crusher, and " + BuiltInRegistries.ITEM.getKey(part.asItem()) + " cannot be had";
                    }
                }
            } else if (type == ModRecipes.BLAST_SMELTING.get()) {
                int heat = recipe instanceof BlastSmeltingRecipe blast ? blast.heat() : 1;
                List<ItemLike> parts = new ArrayList<>(List.of(ModItems.REFRACTORY_BRICKS,
                        ModItems.ITEM_INPUT_HATCH, ModItems.ITEM_OUTPUT_HATCH));
                String furnace;
                if (heat <= 1) {
                    furnace = "the Crude Blast Furnace";
                    parts.add(ModItems.CRUDE_BLAST_FURNACE);
                } else {
                    // The furnace's heat is its worst coil, so every coil course of the first grade
                    // (by config) hot enough; a build lays copper, and a better grade is swapped in.
                    furnace = "the Electric Blast Furnace at heat " + heat;
                    parts.addAll(List.of(ModItems.ELECTRIC_BLAST_FURNACE, ModItems.MACHINE_CASING,
                            ModItems.ENERGY_INPUT_HATCH, ModItems.COPPER_HEATING_COIL));
                    HeatingCoilBlock coil = null;
                    for (HeatingCoilBlock grade : List.of(ModBlocks.COPPER_HEATING_COIL.get(),
                            ModBlocks.CONSTANTAN_HEATING_COIL.get())) {
                        if (grade.heat() >= heat) {
                            coil = grade;
                            break;
                        }
                    }
                    if (coil == null) {
                        return "needs heat " + heat + ", and no coil gives that much";
                    }
                    parts.add(coil);
                }
                for (ItemLike part : parts) {
                    if (!has(part.asItem())) {
                        return "needs " + furnace + ", and " + BuiltInRegistries.ITEM.getKey(part.asItem())
                                + " cannot be had";
                    }
                }
                if (recipe instanceof BlastSmeltingRecipe blast) {
                    for (SizedFluidIngredient fluid : blast.fluidIngredients()) {
                        if (!hasFluid(fluid)) {
                            return "has no fluid to be had for " + List.of(fluid.getFluids());
                        }
                    }
                }
            } else if (recipe instanceof ChemicalRecipe chemical) {
                // Every block of the smallest one that runs it and a hatch of every kind it takes.
                Block controller = ModBlocks.plant(chemical.kind());
                String plant = "the " + controller.getName().getString();
                MultiblockPlan plan = MultiblockPlan.of(controller);
                plan.sizeFor(MultiblockPlan.choice(chemical));
                if (!plan.runs(MultiblockPlan.choice(chemical))) {
                    return "asks for more than " + plant + " gives at its largest";
                }
                for (ItemLike part : plan.blocks().keySet()) {
                    if (!has(part.asItem())) {
                        return "needs " + plant + ", and " + BuiltInRegistries.ITEM.getKey(part.asItem()) + " cannot be had";
                    }
                }
                for (SizedFluidIngredient fluid : chemical.fluidIngredients()) {
                    if (!hasFluid(fluid)) {
                        return "has no fluid to be had for " + List.of(fluid.getFluids());
                    }
                }
            } else if (ours(BuiltInRegistries.RECIPE_TYPE.getKey(type))) {
                return "is of a kind this walk does not know the machine of";
            }
            for (Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient.isEmpty()) {
                    continue;
                }
                boolean had = false;
                List<String> wanted = new ArrayList<>();
                for (ItemStack option : ingredient.getItems()) {
                    had |= has(option.getItem());
                    if (wanted.size() < 3) {
                        wanted.add(option.is(Items.BARRIER)
                                ? option.getHoverName().getString()
                                : BuiltInRegistries.ITEM.getKey(option.getItem()).toString());
                    }
                }
                if (!had) {
                    return "has nothing to be had for " + wanted;
                }
            }
            return null;
        }

        private List<ItemStack> results(RecipeHolder<?> holder) {
            return CraftingTests.results(level, holder);
        }

        private static List<FluidStack> fluidResults(RecipeHolder<?> holder) {
            if (holder.value() instanceof BlastSmeltingRecipe blast) {
                return blast.fluidResults();
            }
            if (holder.value() instanceof ChemicalRecipe chemical) {
                return chemical.fluidResults();
            }
            return List.of();
        }

        private List<ItemStack> drops(Block block) {
            return CraftingTests.drops(level, pickaxes, block);
        }

        private static boolean ours(ResourceLocation id) {
            return id.getNamespace().equals(ActualGenerators.MODID);
        }
    }
}
