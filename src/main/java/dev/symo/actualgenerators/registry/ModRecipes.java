package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.recipe.FilterCopyRecipe;
import dev.symo.actualgenerators.recipe.HatchRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Recipe types and serializers for the machines that process items. */
public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, ActualGenerators.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ActualGenerators.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<CrushingRecipe>> CRUSHING =
            RECIPE_TYPES.register("crushing", RecipeType::simple);

    public static final DeferredHolder<RecipeSerializer<?>, CrushingRecipe.Serializer> CRUSHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("crushing", CrushingRecipe.Serializer::new);

    /** What the blast furnaces make: several ingredients with counts, a heat rank, items and fluids either side. */
    public static final DeferredHolder<RecipeType<?>, RecipeType<BlastSmeltingRecipe>> BLAST_SMELTING =
            RECIPE_TYPES.register("blast_smelting", RecipeType::simple);

    public static final DeferredHolder<RecipeSerializer<?>, BlastSmeltingRecipe.Serializer> BLAST_SMELTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("blast_smelting", BlastSmeltingRecipe.Serializer::new);

    /** What the Refinery makes: items and fluids either side, no heat. */
    public static final DeferredHolder<RecipeType<?>, RecipeType<ChemicalRecipe>> REFINING =
            RECIPE_TYPES.register("refining", RecipeType::simple);

    public static final DeferredHolder<RecipeSerializer<?>, ChemicalRecipe.Serializer> REFINING_SERIALIZER =
            RECIPE_SERIALIZERS.register("refining", () -> new ChemicalRecipe.Serializer(ChemicalRecipe.Kind.REFINING));

    /** What the Chemical Reactor makes: the same shape, its own list. */
    public static final DeferredHolder<RecipeType<?>, RecipeType<ChemicalRecipe>> REACTING =
            RECIPE_TYPES.register("reacting", RecipeType::simple);

    public static final DeferredHolder<RecipeSerializer<?>, ChemicalRecipe.Serializer> REACTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("reacting", () -> new ChemicalRecipe.Serializer(ChemicalRecipe.Kind.REACTING));

    /** Filters copied onto blanks and blanked again, in an ordinary crafting grid. */
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<FilterCopyRecipe>> FILTER_COPY =
            RECIPE_SERIALIZERS.register("filter_copy", () -> new SimpleCraftingRecipeSerializer<>(FilterCopyRecipe::new));

    /** A hatch crafted into another hatch, keeping what it carried (recipe/HatchRecipe). */
    public static final DeferredHolder<RecipeSerializer<?>, HatchRecipe.ShapedSerializer> HATCH_SHAPED =
            RECIPE_SERIALIZERS.register("hatch_shaped", HatchRecipe.ShapedSerializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, HatchRecipe.ShapelessSerializer> HATCH_SHAPELESS =
            RECIPE_SERIALIZERS.register("hatch_shapeless", HatchRecipe.ShapelessSerializer::new);

    private ModRecipes() {
    }

    public static void register(IEventBus modEventBus) {
        RECIPE_TYPES.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
    }
}
