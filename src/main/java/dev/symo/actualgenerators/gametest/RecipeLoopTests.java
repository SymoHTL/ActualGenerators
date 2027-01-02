package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.TagFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * No chain of recipes, ours and the game's, gives back more than went into it, and nothing stands in for what a recipe
 * is meant to ask for.
 *
 * <p>A loop is not seen by looking at one recipe: four sand make a sandstone, and a crusher that gives four back gives a
 * fifth now and then. So every recipe is read as a promise about prices: what comes out is worth no more than what went
 * in. If a price above nothing can be found for every item and every millibucket that keeps all those promises at once,
 * there is no loop, however long; if there is a loop, its prices fall round after round and never come to rest.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RecipeLoopTests {
    private static final String EMPTY = "empty";
    /** Rounds after which the prices have come to rest, or never will. A loop that gains a hundredth falls on through all of them. */
    private static final int ROUNDS = 3_000;
    private static final double AT_REST = 1e-9;
    /**
     * Cheaper than this is nothing that recipes at rest make: it is in a loop. Without this floor the prices in a loop that gains much
     * fell to nought before the last round, and what is worth nought is at rest.
     */
    private static final double WORTH_NOTHING = 1e-60;
    /** A tuned crusher's extra at its dearest: one more item for every operation, the most the config can be set to. An ore has none. */
    private static final double CRUSHER_EXTRA = 1;

    private RecipeLoopTests() {
    }

    /** One of several things, so much of it: the cheapest counts. */
    private record In(List<Object> options, double amount) {
    }

    private record Step(String id, List<In> in, Map<Object, Double> out) {
    }

    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void noChainOfRecipesGivesBackMoreThanWentIn(GameTestHelper helper) {
        List<Step> steps = steps(helper.getLevel());
        long ours = steps.stream().filter(step -> step.id().startsWith(ActualGenerators.MODID)).count();
        helper.assertTrue(ours > 300 && steps.size() > 1_000, "recipes to walk, only " + ours + " of ours and " + steps.size() + " in all");
        Map<Object, Double> price = new HashMap<>();
        Map<Object, Step> set = new HashMap<>();
        Set<Object> falling = new HashSet<>();
        for (int round = 0; round < ROUNDS; round++) {
            falling.clear();
            for (Step step : steps) {
                double in = 0;
                for (In ingredient : step.in()) {
                    in += ingredient.amount() * cheapest(ingredient, price);
                }
                double out = 0;
                for (var product : step.out().entrySet()) {
                    out += product.getValue() * priceOf(product.getKey(), price);
                }
                if (out > in * (1 + AT_REST)) {
                    for (Object product : step.out().keySet()) {
                        price.put(product, priceOf(product, price) * in / out);
                        set.put(product, step);
                        falling.add(product);
                    }
                }
            }
            if (falling.isEmpty()) {
                helper.succeed();
                return;
            }
            if (falling.stream().anyMatch(thing -> priceOf(thing, price) < WORTH_NOTHING)) {
                break;
            }
        }
        helper.fail("a chain of recipes gives back more than went in: " + loopsIn(falling, set, price));
    }

    /**
     * Corium is made of our own brine alone, and so are the gems that are grown in it. Another mod's comes out of a pond, and the
     * Geothermal Fissure Tap was for nothing. Every recipe on the way to Corium that would take our brine, and every one that makes a
     * diamond, an emerald or lapis lazuli, asks for our own tag, and every other recipe with brine in it takes any mod's.
     */
    @GameTest(template = EMPTY)
    public static void coriumAndGemsAreMadeOfOurOwnBrineAlone(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = new ArrayList<>();
        ModRecipes.CHEMICAL.values().forEach(kind -> recipes.addAll(helper.getLevel().getRecipeManager().getAllRecipesFor(kind.get())));
        Set<Fluid> onTheWay = new HashSet<>(Set.of(ModFluids.CORIUM.get()));
        Set<RecipeHolder<ChemicalRecipe>> toCorium = new LinkedHashSet<>();
        boolean grew = true;
        while (grew) {
            grew = false;
            for (RecipeHolder<ChemicalRecipe> holder : recipes) {
                if (holder.value().fluidResults().stream().anyMatch(result -> onTheWay.contains(result.getFluid())) && toCorium.add(holder)) {
                    grew = true;
                    for (SizedFluidIngredient ingredient : holder.value().fluidIngredients()) {
                        for (FluidStack option : ingredient.getFluids()) {
                            onTheWay.add(option.getFluid());
                        }
                    }
                }
            }
        }
        FluidStack brine = new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 1);
        List<Item> gems = List.of(Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI);
        Set<Item> grown = new HashSet<>();
        List<String> wrong = new ArrayList<>();
        int own = 0;
        int any = 0;
        for (RecipeHolder<ChemicalRecipe> holder : recipes) {
            for (SizedFluidIngredient ingredient : holder.value().fluidIngredients()) {
                if (!ingredient.ingredient().test(brine)) {
                    continue;
                }
                boolean ownWanted = toCorium.contains(holder)
                        || holder.value().results().stream().anyMatch(stack -> gems.stream().anyMatch(stack::is));
                TagKey<Fluid> wanted = ownWanted ? ModTags.Fluids.THERMAL_BRINE : ModTags.Fluids.BRINE;
                if (!(ingredient.ingredient() instanceof TagFluidIngredient tag) || !tag.tag().equals(wanted)) {
                    wrong.add(holder.id() + " takes " + ingredient.ingredient() + " and not #" + wanted.location());
                }
                holder.value().results().stream().map(ItemStack::getItem).filter(gems::contains).forEach(grown::add);
                own += ownWanted ? 1 : 0;
                any += ownWanted ? 0 : 1;
            }
        }
        helper.assertTrue(own > 0 && any > 0, "recipes with brine: " + own + " of our own and " + any + " of any");
        helper.assertValueEqual(grown.size(), gems.size(), "the rig: gems grown in brine, " + grown);
        helper.assertTrue(wrong.isEmpty(), "brine asked for by the wrong name: " + wrong);
        helper.succeed();
    }

    // ------------------------------------------------------------------ the prices

    private static double priceOf(Object node, Map<Object, Double> price) {
        return price.getOrDefault(node, 1.0);
    }

    private static double cheapest(In ingredient, Map<Object, Double> price) {
        double least = Double.POSITIVE_INFINITY;
        for (Object option : ingredient.options()) {
            least = Math.min(least, option instanceof BucketItem bucket && bucket.content != Fluids.EMPTY
                    ? priceOf(Items.BUCKET, price) + 1_000 * priceOf(still(bucket.content), price) : priceOf(option, price));
        }
        return least;
    }

    /** The loops themselves: from everything that fell, back along what it was last made of, until a thing comes round again. */
    private static Set<String> loopsIn(Set<Object> falling, Map<Object, Step> set, Map<Object, Double> price) {
        Set<String> loops = new LinkedHashSet<>();
        for (Object start : falling) {
            List<Object> way = new ArrayList<>();
            Object node = start;
            while (node != null && !way.contains(node)) {
                way.add(node);
                Object next = null;
                for (In ingredient : set.get(node).in()) {
                    for (Object option : ingredient.options()) {
                        if (falling.contains(option) && priceOf(option, price) <= cheapest(ingredient, price)) {
                            next = option;
                        }
                    }
                }
                node = next;
            }
            if (node != null) {
                loops.add(way.subList(way.indexOf(node), way.size()).stream().map(of -> set.get(of).id()).sorted().toList().toString());
            }
        }
        return loops;
    }

    // ------------------------------------------------------------------ the recipes

    /**
     * Every recipe of ours and the game's that turns counted things into counted things: crafting, every kind of cooking,
     * the stonecutter, the crusher and every multiblock. Smithing is left out (it makes gear better and nothing takes gear
     * apart again), and so are the recipes whose result hangs on what an item carries.
     */
    private static List<Step> steps(ServerLevel level) {
        List<Step> steps = new ArrayList<>();
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            String namespace = holder.id().getNamespace();
            if (!namespace.equals("minecraft") && !namespace.equals(ActualGenerators.MODID)) {
                continue;
            }
            Recipe<?> recipe = holder.value();
            List<In> in = new ArrayList<>();
            Map<Object, Double> out = new HashMap<>();
            if (recipe instanceof LotRecipe lot) {
                for (SizedIngredient ingredient : lot.ingredients()) {
                    take(in, out, ingredient.ingredient(), ingredient.count());
                }
                for (SizedFluidIngredient ingredient : lot.fluidIngredients()) {
                    Set<Object> options = new LinkedHashSet<>();
                    for (FluidStack option : ingredient.getFluids()) {
                        options.add(still(option.getFluid()));
                    }
                    in.add(new In(List.copyOf(options), ingredient.amount()));
                }
                lot.results().forEach(result -> make(out, result, result.getCount()));
                lot.fluidResults().forEach(result -> out.merge(still(result.getFluid()), (double) result.getAmount(), Double::sum));
            } else if (recipe instanceof CrushingRecipe crushing) {
                take(in, out, crushing.input(), crushing.inputCount());
                make(out, crushing.result(), crushing.result().getCount() + (crushing.ore() ? 0 : CRUSHER_EXTRA));
            } else if (recipe instanceof AbstractCookingRecipe || recipe instanceof StonecutterRecipe
                    || recipe instanceof CraftingRecipe && !recipe.isSpecial()) {
                for (Ingredient ingredient : recipe.getIngredients()) {
                    take(in, out, ingredient, 1);
                }
                ItemStack result = recipe.getResultItem(level.registryAccess());
                make(out, result, result.getCount());
            } else {
                continue;
            }
            if (!in.isEmpty() && !out.isEmpty() && in.stream().noneMatch(ingredient -> ingredient.options().isEmpty())) {
                steps.add(new Step(holder.id().toString(), in, out));
            }
        }
        return steps;
    }

    /** What an ingredient takes; the bottle or bucket it leaves comes out again, and a tool that only wears is not taken. */
    private static void take(List<In> in, Map<Object, Double> out, Ingredient ingredient, int count) {
        if (ingredient.isEmpty()) {
            return;
        }
        Set<Object> options = new LinkedHashSet<>();
        ItemStack left = ItemStack.EMPTY;
        for (ItemStack option : ingredient.getItems()) {
            if (option.is(Items.BARRIER)) {
                continue;
            }
            left = option.getCraftingRemainingItem();
            if (left.is(option.getItem())) {
                return;
            }
            options.add(option.getItem());
        }
        in.add(new In(List.copyOf(options), count));
        make(out, left, count);
    }

    private static void make(Map<Object, Double> out, ItemStack stack, double count) {
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        if (item instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            out.merge(Items.BUCKET, count, Double::sum);
            out.merge(still(bucket.content), count * 1_000, Double::sum);
        } else {
            out.merge(item, count, Double::sum);
        }
    }

    private static Fluid still(Fluid fluid) {
        return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
    }
}
