package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * The Resonance Crusher's page in JEI.
 *
 * <p>It shows the one thing a crusher recipe has that an ordinary furnace recipe does not: the
 * frequency the material rings at. That number is derived from the recipe id, so a pack that adds
 * its own crushing recipe gets a page with a frequency on it without doing anything.
 */
public class CrushingCategory implements IRecipeCategory<RecipeHolder<CrushingRecipe>> {
    public static final RecipeType<RecipeHolder<CrushingRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crushing"));

    /** How long the arrow takes to fill, purely cosmetic — the real time is upgrade-dependent. */
    private static final int ARROW_TICKS = 60;

    private final IDrawable icon;
    private final IDrawable arrow;

    public CrushingCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemLike(ModBlocks.RESONANCE_CRUSHER.get());
        this.arrow = helper.createAnimatedRecipeArrow(ARROW_TICKS);
    }

    @Override
    public RecipeType<RecipeHolder<CrushingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.actualgenerators.resonance_crusher");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return RecipePage.empty(RecipePage.CRUSHING_ROWS).width();
    }

    @Override
    public int getHeight() {
        return RecipePage.empty(RecipePage.CRUSHING_ROWS).height();
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<CrushingRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CrushingRecipe> holder, IFocusGroup focuses) {
        CrushingRecipe recipe = holder.value();
        Iterator<RecipePage.Cell> cells = RecipePage.of(recipe).cells().iterator();
        // The ingredient itself carries no count, so stamp the recipe's on every stack: a player
        // reading the page needs to see that it takes three of something, not one.
        List<ItemStack> inputs = Arrays.stream(recipe.input().getItems())
                .map(stack -> stack.copyWithCount(recipe.inputCount()))
                .toList();
        Pages.slot(builder, cells.next()).addItemStacks(inputs);
        Pages.item(builder, cells, recipe.result());
    }

    @Override
    public void draw(RecipeHolder<CrushingRecipe> holder,
                     IRecipeSlotsView slots,
                     GuiGraphics graphics,
                     double mouseX,
                     double mouseY) {
        Pages.draw(graphics, RecipePage.of(holder.value()), arrow,
                // What a crush draws and how long it takes. The frequency is not here: a player has no
                // say in it (Symo, 2026-12-15: "hide the frequency from JEI since the user has no control over it").
                Component.translatable("jei.actualgenerators.crushing.needs",
                        EnergyTier.perTick(ServerConfig.CRUSHER_ENERGY_TIER, 1),
                        Pages.seconds(holder.value().ticks() > 0 ? holder.value().ticks()
                                : ServerConfig.valueOr(ServerConfig.CRUSHER_TICKS, 100))));
    }
}
