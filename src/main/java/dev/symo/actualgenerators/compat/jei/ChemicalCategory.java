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

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The pages of every plant, the Refinery's to the Particle Collider's: one category a machine over the one recipe record. */
public class ChemicalCategory extends PageCategory<RecipeHolder<ChemicalRecipe>> {
    private static final Map<ChemicalRecipe.Kind, RecipeType<RecipeHolder<ChemicalRecipe>>> TYPES = new EnumMap<>(ChemicalRecipe.Kind.class);

    static {
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            TYPES.put(kind, RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, kind.path())));
        }
    }

    private final ChemicalRecipe.Kind kind;
    private final Calculators calculators;

    public ChemicalCategory(IGuiHelper helper, ChemicalRecipe.Kind kind, Calculators calculators) {
        super(helper, type(kind), Component.translatable("jei.actualgenerators." + kind.path()), ModBlocks.plant(kind), RecipePage.TALL);
        this.kind = kind;
        this.calculators = calculators;
    }

    public static RecipeType<RecipeHolder<ChemicalRecipe>> type(ChemicalRecipe.Kind kind) {
        return TYPES.get(kind);
    }

    @Override
    protected Calculator calculator(RecipeHolder<ChemicalRecipe> holder) {
        return calculators.of(ModBlocks.plant(kind));
    }

    @Override
    protected RecipePage lay(RecipeHolder<ChemicalRecipe> holder) {
        return RecipePage.of(holder.value(), calculators.of(ModBlocks.plant(kind)).plan());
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
