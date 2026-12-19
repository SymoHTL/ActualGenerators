package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Iterator;
import java.util.List;

/**
 * The blast furnaces' page in JEI: the ingredients with their counts, what comes out, and the two
 * things a furnace recipe has that a crafting recipe does not -- the heat it needs and how long
 * it takes at the shortest box. Items and fluids sit in the same rows, so the Refinery's and the
 * Reactor's recipes will read off this page too.
 */
public class BlastSmeltingCategory implements IRecipeCategory<RecipeHolder<BlastSmeltingRecipe>> {
    public static final RecipeType<RecipeHolder<BlastSmeltingRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "blast_smelting"));

    private static final int ARROW_TICKS = 60;

    private final IDrawable icon;
    private final IDrawable arrow;

    public BlastSmeltingCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemLike(ModBlocks.CRUDE_BLAST_FURNACE.get());
        this.arrow = helper.createAnimatedRecipeArrow(ARROW_TICKS);
    }

    @Override
    public RecipeType<RecipeHolder<BlastSmeltingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.actualgenerators.blast_smelting");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return RecipePage.empty(RecipePage.BLAST_ROWS).width();
    }

    @Override
    public int getHeight() {
        return RecipePage.empty(RecipePage.BLAST_ROWS).height();
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<BlastSmeltingRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<BlastSmeltingRecipe> holder, IFocusGroup focuses) {
        BlastSmeltingRecipe recipe = holder.value();
        Iterator<RecipePage.Cell> cells = RecipePage.of(recipe).cells().iterator();
        recipe.ingredients().forEach(ingredient -> Pages.items(builder, cells, ingredient));
        recipe.fluidIngredients().forEach(ingredient -> Pages.fluids(builder, cells, List.of(ingredient.getFluids())));
        recipe.results().forEach(result -> Pages.item(builder, cells, result));
        recipe.fluidResults().forEach(result -> Pages.fluids(builder, cells, List.of(result)));
    }

    @Override
    public void draw(RecipeHolder<BlastSmeltingRecipe> holder,
                     IRecipeSlotsView slots,
                     GuiGraphics graphics,
                     double mouseX,
                     double mouseY) {
        BlastSmeltingRecipe recipe = holder.value();
        Pages.draw(graphics, RecipePage.of(recipe), arrow,
                Component.translatable("jei.actualgenerators.blast.needs", recipe.heat(), Pages.seconds(recipe.ticks())));
    }
}
