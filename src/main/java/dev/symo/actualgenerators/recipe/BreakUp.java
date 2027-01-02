package dev.symo.actualgenerators.recipe;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * What becomes of a pair that collides far faster than its own recipe asks for: nothing of it is left, and something else comes
 * out. A colliding recipe of the {@link ChemicalRecipe.Outcome#BREAK_UP} kind says at which speed, in how many ticks and into
 * what; it has no ingredients of its own, for they are those of every slower recipe.
 */
public final class BreakUp {
    private BreakUp() {
    }

    /** The recipe everything slower breaks up by at this speed, or null where it does not. */
    public static @Nullable RecipeHolder<ChemicalRecipe> at(RecipeManager recipes, long beam) {
        return all(recipes).stream()
                .filter(holder -> holder.value().outcome() == ChemicalRecipe.Outcome.BREAK_UP && holder.value().beam() == beam)
                .findFirst().orElse(null);
    }

    /** Whether the particles of a recipe are among those that break up by another. */
    private static boolean isSlower(ChemicalRecipe pair, ChemicalRecipe breakUp) {
        return pair.outcome() != ChemicalRecipe.Outcome.BREAK_UP && pair.beam() > 0 && pair.beam() < breakUp.beam();
    }

    /** These particles at that speed, as a recipe of its own; null where they stay whole. */
    public static @Nullable RecipeHolder<ChemicalRecipe> of(RecipeHolder<ChemicalRecipe> breakUp, RecipeHolder<ChemicalRecipe> pair) {
        if (!isSlower(pair.value(), breakUp.value())) {
            return null;
        }
        ResourceLocation id = breakUp.id().withSuffix("/" + pair.id().getNamespace() + "/" + pair.id().getPath());
        return new RecipeHolder<>(id, with(breakUp.value(), pair.value().ingredients(), ChemicalRecipe.Outcome.ITEMS));
    }

    /**
     * The recipe as a page shows it: a slot for each of the two, which go through every pair there is side by side. Two of one
     * thing are one in each slot.
     */
    public static ChemicalRecipe shown(ChemicalRecipe breakUp, RecipeManager recipes) {
        List<ItemStack> left = new ArrayList<>();
        List<ItemStack> right = new ArrayList<>();
        for (RecipeHolder<ChemicalRecipe> holder : all(recipes)) {
            // Counted before anything is made of it: a recipe may ask for as many as there are numbers.
            if (!isSlower(holder.value(), breakUp) || holder.value().ingredients().stream().mapToLong(SizedIngredient::count).sum() != 2) {
                continue;
            }
            List<ItemStack> pair = holder.value().ingredients().stream()
                    .flatMap(sized -> Arrays.stream(sized.ingredient().getItems()).limit(1)
                            .flatMap(stack -> Stream.generate(() -> stack.copyWithCount(1)).limit(sized.count())))
                    .toList();
            if (pair.size() == 2) {
                left.add(pair.getFirst());
                right.add(pair.getLast());
            }
        }
        return left.isEmpty() ? breakUp : with(breakUp, List.of(one(left), one(right)), breakUp.outcome());
    }

    /** Any colliding recipe as its page shows it: only what breaks up is shown by another. */
    public static RecipeHolder<ChemicalRecipe> shown(RecipeHolder<ChemicalRecipe> holder, RecipeManager recipes) {
        return holder.value().outcome() == ChemicalRecipe.Outcome.BREAK_UP ? new RecipeHolder<>(holder.id(), shown(holder.value(), recipes)) : holder;
    }

    private static SizedIngredient one(List<ItemStack> stacks) {
        return new SizedIngredient(Ingredient.of(stacks.stream()), 1);
    }

    private static ChemicalRecipe with(ChemicalRecipe breakUp, List<SizedIngredient> ingredients, ChemicalRecipe.Outcome outcome) {
        return new ChemicalRecipe(breakUp.kind(), ingredients, List.of(), breakUp.results(), breakUp.fluidResults(), breakUp.ticks(),
                breakUp.beam(), null, outcome);
    }

    private static List<RecipeHolder<ChemicalRecipe>> all(RecipeManager recipes) {
        return recipes.getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type());
    }
}
