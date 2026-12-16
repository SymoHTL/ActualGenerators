package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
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
 * The Refinery's and the Chemical Reactor's pages in JEI, one category per machine over the one
 * recipe record: items and fluids in, items and fluids out, and what one operation draws and how
 * long it takes (the lot multiplies the first, never the second).
 */
public class ChemicalCategory implements IRecipeCategory<RecipeHolder<ChemicalRecipe>> {
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REFINING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "refining"));
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REACTING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "reacting"));

    private static final int ARROW_TICKS = 60;

    private final ChemicalRecipe.Kind kind;
    private final IDrawable icon;
    private final IDrawable arrow;

    public ChemicalCategory(IGuiHelper helper, ChemicalRecipe.Kind kind) {
        this.kind = kind;
        this.icon = helper.createDrawableItemLike(kind == ChemicalRecipe.Kind.REFINING
                ? ModBlocks.REFINERY.get() : ModBlocks.CHEMICAL_REACTOR.get());
        this.arrow = helper.createAnimatedRecipeArrow(ARROW_TICKS);
    }

    public static RecipeType<RecipeHolder<ChemicalRecipe>> type(ChemicalRecipe.Kind kind) {
        return kind == ChemicalRecipe.Kind.REFINING ? REFINING : REACTING;
    }

    @Override
    public RecipeType<RecipeHolder<ChemicalRecipe>> getRecipeType() {
        return type(kind);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.actualgenerators." + kind.path());
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return RecipePage.empty(RecipePage.CHEMICAL_ROWS).width();
    }

    @Override
    public int getHeight() {
        return RecipePage.empty(RecipePage.CHEMICAL_ROWS).height();
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<ChemicalRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ChemicalRecipe> holder, IFocusGroup focuses) {
        ChemicalRecipe recipe = holder.value();
        Iterator<RecipePage.Cell> cells = RecipePage.of(recipe).cells().iterator();
        recipe.ingredients().forEach(ingredient -> Pages.items(builder, cells, ingredient));
        recipe.fluidIngredients().forEach(ingredient -> Pages.fluids(builder, cells, List.of(ingredient.getFluids())));
        recipe.results().forEach(result -> Pages.item(builder, cells, result));
        recipe.fluidResults().forEach(result -> Pages.fluids(builder, cells, List.of(result)));
    }

    @Override
    public void draw(RecipeHolder<ChemicalRecipe> holder,
                     IRecipeSlotsView slots,
                     GuiGraphics graphics,
                     double mouseX,
                     double mouseY) {
        Pages.draw(graphics, RecipePage.of(holder.value()), arrow,
                Component.translatable("jei.actualgenerators.chemical.needs", energyPerTick(),
                        Pages.seconds(holder.value().ticks())));
    }

    /** The server's figure once a world is joined (server configs ride the login), the default before. */
    private int energyPerTick() {
        return EnergyTier.perTick(kind == ChemicalRecipe.Kind.REFINING
                ? ServerConfig.REFINERY_ENERGY_TIER
                : ServerConfig.REACTOR_ENERGY_TIER, 3);
    }
}
