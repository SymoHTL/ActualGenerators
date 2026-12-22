package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Arrays;
import java.util.List;

/**
 * The Resonance Crusher's pages. The frequency is not on them: a player has no say in it (Symo,
 * 2026-12-15: "hide the frequency from JEI since the user has no control over it").
 */
public class CrushingCategory extends PageCategory<RecipeHolder<CrushingRecipe>> {
    public static final RecipeType<RecipeHolder<CrushingRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crushing"));

    public CrushingCategory(IGuiHelper helper) {
        super(helper, TYPE, Component.translatable("block.actualgenerators.resonance_crusher"), ModBlocks.RESONANCE_CRUSHER.get(),
                RecipePage.SHORT);
    }

    @Override
    protected RecipePage lay(RecipeHolder<CrushingRecipe> holder) {
        return RecipePage.of(holder.value());
    }

    @Override
    protected void fill(RecipeHolder<CrushingRecipe> holder, Cells cells) {
        CrushingRecipe recipe = holder.value();
        // The ingredient carries no count, so the recipe's goes on every stack.
        cells.items(Arrays.stream(recipe.input().getItems()).map(stack -> stack.copyWithCount(recipe.inputCount())).toList());
        cells.items(List.of(recipe.result()));
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<CrushingRecipe> holder) {
        return holder.id();
    }
}
