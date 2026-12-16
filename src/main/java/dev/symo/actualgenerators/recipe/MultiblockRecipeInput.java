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
     * How many times over the lot covers a recipe: the most operations whose charge the hatches
     * can hand over whole. Zero when anything is short.
     */
    public boolean holdsNothing() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        for (FluidStack fluid : fluids) {
            if (!fluid.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Something of every ingredient is here, however little: the lot is short of a recipe, not strange to it. */
    public boolean holdsSomeOfEach(List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients) {
        if (ingredients.isEmpty() && fluidIngredients.isEmpty()) {
            return false;
        }
        for (SizedIngredient ingredient : ingredients) {
            if (count(ingredient) <= 0) {
                return false;
            }
        }
        for (SizedFluidIngredient ingredient : fluidIngredients) {
            if (amount(ingredient) <= 0) {
                return false;
            }
        }
        return true;
    }

    /** How many times over the lot covers a blast-smelting recipe ({@link #coverage(List, List)}). */
    public int coverage(BlastSmeltingRecipe recipe) {
        return coverage(recipe.ingredients(), recipe.fluidIngredients());
    }

    /**
     * The same over any recipe's two lists: the blast furnaces', the Refinery's and the Reactor's.
     *
     * <p>Each ingredient alone gives a ceiling, what is here over what one operation takes. Two
     * ingredients that accept the same item ({@code #c:dusts} and {@code #c:dusts/iron} in a
     * pack's recipe) would each count it, and a lot sized by that ceiling was taken short and
     * paid out whole. So the ceiling is checked by handing the charge out the way the hatches
     * take it ({@link #handsOver}), and lowered until it can be.
     */
    public int coverage(List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients) {
        int times = Integer.MAX_VALUE;
        for (SizedIngredient ingredient : ingredients) {
            times = Math.min(times, count(ingredient) / Math.max(1, ingredient.count()));
        }
        for (SizedFluidIngredient ingredient : fluidIngredients) {
            times = Math.min(times, amount(ingredient) / Math.max(1, ingredient.amount()));
        }
        if (times == Integer.MAX_VALUE || times <= 0) {
            return 0;
        }
        if (handsOver(ingredients, fluidIngredients, times)) {
            return times;
        }
        // Handing over is monotone (a smaller lot takes a prefix of what a bigger one took), so
        // the most that can be handed over is found by halving: a few walks, never one a lot.
        int can = 0;
        int cannot = times;
        while (cannot - can > 1) {
            int middle = (can + cannot) >>> 1;
            if (handsOver(ingredients, fluidIngredients, middle)) {
                can = middle;
            } else {
                cannot = middle;
            }
        }
        return can;
    }

    /**
     * Whether {@code times} operations can be taken out of this lot the way the hatches take a
     * charge: ingredient by ingredient in the recipe's order, slot by slot (tank by tank), each
     * out of what the ones before it left.
     */
    public boolean handsOver(List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients, int times) {
        long[] left = new long[items.size()];
        for (int slot = 0; slot < left.length; slot++) {
            left[slot] = items.get(slot).getCount();
        }
        for (SizedIngredient ingredient : ingredients) {
            long need = (long) ingredient.count() * times;
            for (int slot = 0; slot < left.length && need > 0; slot++) {
                ItemStack stack = items.get(slot);
                if (left[slot] > 0 && !stack.isEmpty() && ingredient.ingredient().test(stack)) {
                    long taken = Math.min(need, left[slot]);
                    left[slot] -= taken;
                    need -= taken;
                }
            }
            if (need > 0) {
                return false;
            }
        }
        long[] fluidLeft = new long[fluids.size()];
        for (int tank = 0; tank < fluidLeft.length; tank++) {
            fluidLeft[tank] = fluids.get(tank).getAmount();
        }
        for (SizedFluidIngredient ingredient : fluidIngredients) {
            long need = (long) ingredient.amount() * times;
            for (int tank = 0; tank < fluidLeft.length && need > 0; tank++) {
                FluidStack stack = fluids.get(tank);
                if (fluidLeft[tank] > 0 && !stack.isEmpty() && ingredient.ingredient().test(stack)) {
                    long taken = Math.min(need, fluidLeft[tank]);
                    fluidLeft[tank] -= taken;
                    need -= taken;
                }
            }
            if (need > 0) {
                return false;
            }
        }
        return true;
    }
}
