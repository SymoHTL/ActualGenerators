package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The Refinery's and the Chemical Reactor's pages, one category a machine over the one recipe record. */
public class ChemicalCategory extends PageCategory<RecipeHolder<ChemicalRecipe>> {
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REFINING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "refining"));
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REACTING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "reacting"));

    private final ChemicalRecipe.Kind kind;
    private final Calculators calculators;

    public ChemicalCategory(IGuiHelper helper, ChemicalRecipe.Kind kind, Calculators calculators) {
        super(helper, type(kind), Component.translatable("jei.actualgenerators." + kind.path()), plant(kind), RecipePage.TALL);
        this.kind = kind;
        this.calculators = calculators;
    }

    public static RecipeType<RecipeHolder<ChemicalRecipe>> type(ChemicalRecipe.Kind kind) {
        return kind == ChemicalRecipe.Kind.REFINING ? REFINING : REACTING;
    }

    static Block plant(ChemicalRecipe.Kind kind) {
        return kind == ChemicalRecipe.Kind.REFINING ? ModBlocks.REFINERY.get() : ModBlocks.CHEMICAL_REACTOR.get();
    }

    @Override
    protected Calculator calculator(RecipeHolder<ChemicalRecipe> holder) {
        return calculators.of(plant(kind));
    }

    @Override
    protected RecipePage lay(RecipeHolder<ChemicalRecipe> holder) {
        return RecipePage.of(holder.value(), calculators.of(plant(kind)).plan());
    }

    @Override
    protected void fill(RecipeHolder<ChemicalRecipe> holder, Cells cells) {
        ChemicalRecipe recipe = holder.value();
        recipe.ingredients().forEach(cells::items);
        recipe.fluidIngredients().forEach(ingredient -> cells.fluids(List.of(ingredient.getFluids())));
        recipe.results().forEach(result -> cells.items(List.of(result)));
        recipe.fluidResults().forEach(result -> cells.fluids(List.of(result)));
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<ChemicalRecipe> holder) {
        return holder.id();
    }
}
