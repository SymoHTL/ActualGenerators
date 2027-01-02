package dev.symo.actualgenerators.recipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.stream.Stream;

/**
 * How near the hatches of a machine are to one of its recipes, while they cover none: they have something of every ingredient and too
 * little of it, or one ingredient is not there at all, or nothing in them goes into any recipe.
 *
 * <p>Items and fluids go to a window as one number: nought for none, else twice the registry's number, one more for a fluid, and one.
 *
 * @param someOfEach something of every ingredient of some recipe is there
 * @param missing    what is not there of the recipe that lacks the fewest ingredients
 * @param product    what that recipe makes
 */
public record Shortfall(boolean someOfEach, int missing, int product) {
    /** Nothing in the hatches goes into a recipe. */
    public static final Shortfall NOTHING_FITS = new Shortfall(false, 0, 0);
    public static final Shortfall TOO_LITTLE = new Shortfall(true, 0, 0);

    /** Of these recipes the one that lacks the fewest ingredients, and of those with as few the one most is there for. */
    public static Shortfall of(MultiblockRecipeInput input, Stream<? extends LotRecipe> recipes) {
        Shortfall nearest = NOTHING_FITS;
        int fewest = Integer.MAX_VALUE;
        int most = 0;
        for (Iterator<? extends LotRecipe> all = recipes.iterator(); all.hasNext(); ) {
            LotRecipe recipe = all.next();
            int there = 0;
            int lacking = 0;
            int first = 0;
            for (SizedIngredient ingredient : recipe.ingredients()) {
                if (input.count(ingredient) > 0) {
                    there++;
                } else if (lacking++ == 0) {
                    first = number(ingredient);
                }
            }
            for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
                if (input.amount(ingredient) > 0) {
                    there++;
                } else if (lacking++ == 0) {
                    first = number(ingredient);
                }
            }
            if (there == 0) {
                continue;
            }
            if (lacking == 0) {
                return TOO_LITTLE;
            }
            // An ingredient nothing in the pack is, as of a mod that is not there: nobody can bring it.
            if (first != 0 && (lacking < fewest || lacking == fewest && there > most)) {
                fewest = lacking;
                most = there;
                nearest = new Shortfall(false, first, productOf(recipe));
            }
        }
        return nearest;
    }

    public boolean isFluid() {
        return missing > 0 && (missing - 1 & 1) == 1;
    }

    private static int number(SizedIngredient ingredient) {
        ItemStack[] stacks = ingredient.ingredient().hasNoItems() ? new ItemStack[0] : ingredient.getItems();
        return stacks.length == 0 ? 0 : number(stacks[0].getItem());
    }

    private static int number(SizedFluidIngredient ingredient) {
        FluidStack[] fluids = ingredient.getFluids();
        return fluids.length == 0 ? 0 : number(fluids[0].getFluid());
    }

    private static int productOf(LotRecipe recipe) {
        return !recipe.results().isEmpty() ? number(recipe.results().getFirst().getItem())
                : !recipe.fluidResults().isEmpty() ? number(recipe.fluidResults().getFirst().getFluid()) : 0;
    }

    public static int number(Item item) {
        return item == Items.AIR ? 0 : 1 + (BuiltInRegistries.ITEM.getId(item) << 1);
    }

    public static int number(Fluid fluid) {
        return fluid == Fluids.EMPTY ? 0 : 2 + (BuiltInRegistries.FLUID.getId(fluid) << 1);
    }

    /** The name of what a number stands for; null for none. */
    public static @Nullable Component name(int number) {
        if (number <= 0) {
            return null;
        }
        int id = number - 1 >> 1;
        return (number - 1 & 1) == 0 ? BuiltInRegistries.ITEM.byId(id).getDescription() : BuiltInRegistries.FLUID.byId(id).getFluidType().getDescription();
    }

    /** The sentence that names both, for the status line's tooltip and for Jade; null where either has no name to give. */
    public static @Nullable Component line(int missing, int product) {
        Component what = name(missing);
        Component makes = name(product);
        return what == null || makes == null ? null : Component.translatable("gui.actualgenerators.halt.ingredient_missing.help.named", makes, what);
    }
}
