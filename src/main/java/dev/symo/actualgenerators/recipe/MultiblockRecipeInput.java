package dev.symo.actualgenerators.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * What a multiblock offers a recipe: every item in its charge slots and every fluid in its tanks,
 * as one thing. Symo, 2026-09-09: "the new multiblocks will have to support multiple inputs like
 * 2 fluids or 1 item and 1 fluid", so the input is lists on both sides from the first machine,
 * and a recipe is satisfied by counts across the lot rather than by a slot each.
 */
public record MultiblockRecipeInput(List<ItemStack> items, List<FluidStack> fluids) implements RecipeInput {

    /** The stacks in a handler's slots {@code from} up to but not including {@code to}. */
    public static MultiblockRecipeInput of(IItemHandler handler, int from, int to, List<FluidStack> fluids) {
        List<ItemStack> items = new ArrayList<>(to - from);
        for (int slot = from; slot < to; slot++) {
            items.add(handler.getStackInSlot(slot));
        }
        return new MultiblockRecipeInput(items, fluids);
    }

    @Override
    public ItemStack getItem(int index) {
        return items.get(index);
    }

    @Override
    public int size() {
        return items.size();
    }

    /** Items across the lot that one ingredient would take. */
    public int count(SizedIngredient ingredient) {
        int total = 0;
        for (ItemStack stack : items) {
            if (!stack.isEmpty() && ingredient.ingredient().test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Millibuckets across the tanks that one fluid ingredient would take. */
    public int amount(SizedFluidIngredient ingredient) {
        int total = 0;
        for (FluidStack stack : fluids) {
            if (!stack.isEmpty() && ingredient.ingredient().test(stack)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /**
     * How many times over the lot covers a recipe: the least, over every ingredient, of what is
     * here divided by what one operation takes. Zero when anything is short. Two ingredients
     * that both accept the same item count it twice; no recipe of ours asks that.
     */
    public int coverage(BlastSmeltingRecipe recipe) {
        return coverage(recipe.ingredients(), recipe.fluidIngredients());
    }

    /** The same over any recipe's two lists: the blast furnaces', the Refinery's and the Reactor's. */
    public int coverage(List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients) {
        int times = Integer.MAX_VALUE;
        for (SizedIngredient ingredient : ingredients) {
            times = Math.min(times, count(ingredient) / Math.max(1, ingredient.count()));
        }
        for (SizedFluidIngredient ingredient : fluidIngredients) {
            times = Math.min(times, amount(ingredient) / Math.max(1, ingredient.amount()));
        }
        return times == Integer.MAX_VALUE ? 0 : times;
    }
}
