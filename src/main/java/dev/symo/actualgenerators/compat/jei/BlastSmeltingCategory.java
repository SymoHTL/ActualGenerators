package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The blast furnaces' pages: each recipe on the coolest furnace that runs it, with the coil it
 * needs drawn beside its heat.
 */
public class BlastSmeltingCategory extends PageCategory<RecipeHolder<BlastSmeltingRecipe>> {
    public static final RecipeType<RecipeHolder<BlastSmeltingRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "blast_smelting"));

    private final Calculators calculators;

    public BlastSmeltingCategory(IGuiHelper helper, Calculators calculators) {
        super(helper, TYPE, Component.translatable("jei.actualgenerators.blast_smelting"), ModBlocks.CRUDE_BLAST_FURNACE.get(),
                RecipePage.TALL);
        this.calculators = calculators;
    }

    private @Nullable Calculator crude() {
        return calculators.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
    }

    private @Nullable Calculator electric() {
        return calculators.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get());
    }

    @Override
    protected Calculator calculator(RecipeHolder<BlastSmeltingRecipe> holder) {
        return RecipePage.byHand(holder.value(), crude(), electric()) ? crude() : electric();
    }

    @Override
    protected RecipePage lay(RecipeHolder<BlastSmeltingRecipe> holder) {
        return RecipePage.of(holder.value(), Calculators.plan(crude()), Calculators.plan(electric()));
    }

    @Override
    protected void fill(RecipeHolder<BlastSmeltingRecipe> holder, Cells cells) {
        BlastSmeltingRecipe recipe = holder.value();
        recipe.ingredients().forEach(cells::items);
        recipe.fluidIngredients().forEach(ingredient -> cells.fluids(List.of(ingredient.getFluids())));
        recipe.results().forEach(result -> cells.items(List.of(result)));
        recipe.fluidResults().forEach(result -> cells.fluids(List.of(result)));
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<BlastSmeltingRecipe> holder) {
        return holder.id();
    }
}
