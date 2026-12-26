package dev.symo.actualgenerators.recipe;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

/**
 * A recipe of a multiblock that works in lots: items and fluids with counts on both sides, taken from its
 * hatches. What {@link BlastSmeltingRecipe} and {@link ChemicalRecipe} answer the game with is the same, and
 * stands here.
 */
public interface LotRecipe extends Recipe<MultiblockRecipeInput> {
    List<SizedIngredient> ingredients();

    List<SizedFluidIngredient> fluidIngredients();

    List<ItemStack> results();

    List<FluidStack> fluidResults();

    /** Whether the hatches cover one operation, items and fluids both. */
    @Override
    default boolean matches(MultiblockRecipeInput input, Level level) {
        return input.coverage(this) > 0;
    }

    @Override
    default ItemStack assemble(MultiblockRecipeInput input, HolderLookup.Provider registries) {
        return getResultItem(registries).copy();
    }

    @Override
    default boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    /** Out of the vanilla recipe book, which has no page for a machine this size; JEI has. */
    @Override
    default boolean isSpecial() {
        return true;
    }

    /** The first item result, or empty for a recipe that makes only fluids. */
    @Override
    default ItemStack getResultItem(HolderLookup.Provider registries) {
        return results().isEmpty() ? ItemStack.EMPTY : results().get(0);
    }

    @Override
    default NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (SizedIngredient ingredient : ingredients()) {
            list.add(ingredient.ingredient());
        }
        return list;
    }
}
