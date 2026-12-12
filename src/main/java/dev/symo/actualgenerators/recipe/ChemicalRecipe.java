package dev.symo.actualgenerators.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

/**
 * One thing the Refinery or the Chemical Reactor makes (Symo's picks:
 * {@code design/refinery-and-reactor.md}, section 8): items and fluids with counts on both sides,
 * and how long one operation takes. The blast furnaces' shape without the heat, under two recipe
 * types, {@code actualgenerators:refining} and {@code actualgenerators:reacting}, so each machine
 * reads its own list and JEI gives each its own page. Which of the two a recipe is rides in
 * {@link #kind()}, set by the serializer it was read with and never written into the JSON.
 */
public record ChemicalRecipe(Kind kind,
                             List<SizedIngredient> ingredients,
                             List<SizedFluidIngredient> fluidIngredients,
                             List<ItemStack> results,
                             List<FluidStack> fluidResults,
                             int ticks) implements Recipe<MultiblockRecipeInput> {

    public static final int DEFAULT_TICKS = 100;

    /** The machine a recipe runs in. */
    public enum Kind {
        REFINING,
        REACTING;

        public RecipeType<ChemicalRecipe> type() {
            return this == REFINING ? ModRecipes.REFINING.get() : ModRecipes.REACTING.get();
        }

        public RecipeSerializer<ChemicalRecipe> serializer() {
            return this == REFINING ? ModRecipes.REFINING_SERIALIZER.get() : ModRecipes.REACTING_SERIALIZER.get();
        }

        /** The id path: {@code refining} or {@code reacting}. */
        public String path() {
            return this == REFINING ? "refining" : "reacting";
        }
    }

    /** Whether the hatches cover one operation, items and fluids both. */
    @Override
    public boolean matches(MultiblockRecipeInput input, Level level) {
        return input.coverage(ingredients, fluidIngredients) > 0;
    }

    @Override
    public ItemStack assemble(MultiblockRecipeInput input, HolderLookup.Provider registries) {
        return getResultItem(registries).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    /** Out of the vanilla recipe book, which has no page for a machine this size; JEI has. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    /** The first item result, or empty for a recipe that makes only fluids. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (SizedIngredient ingredient : ingredients) {
            list.add(ingredient.ingredient());
        }
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return kind.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return kind.type();
    }

    public static class Serializer implements RecipeSerializer<ChemicalRecipe> {
        private final MapCodec<ChemicalRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, ChemicalRecipe> streamCodec;

        public Serializer(Kind kind) {
            this.codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    SizedIngredient.FLAT_CODEC.listOf().optionalFieldOf("ingredients", List.of())
                            .forGetter(ChemicalRecipe::ingredients),
                    SizedFluidIngredient.FLAT_CODEC.listOf().optionalFieldOf("fluid_ingredients", List.of())
                            .forGetter(ChemicalRecipe::fluidIngredients),
                    ItemStack.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(ChemicalRecipe::results),
                    FluidStack.CODEC.listOf().optionalFieldOf("fluid_results", List.of())
                            .forGetter(ChemicalRecipe::fluidResults),
                    Codec.INT.optionalFieldOf("ticks", DEFAULT_TICKS).forGetter(ChemicalRecipe::ticks)
            ).apply(instance, (ingredients, fluids, results, fluidResults, ticks) ->
                    new ChemicalRecipe(kind, ingredients, fluids, results, fluidResults, ticks)));
            this.streamCodec = StreamCodec.composite(
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), ChemicalRecipe::ingredients,
                    SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), ChemicalRecipe::fluidIngredients,
                    ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), ChemicalRecipe::results,
                    FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), ChemicalRecipe::fluidResults,
                    ByteBufCodecs.VAR_INT, ChemicalRecipe::ticks,
                    (ingredients, fluids, results, fluidResults, ticks) ->
                            new ChemicalRecipe(kind, ingredients, fluids, results, fluidResults, ticks));
        }

        @Override
        public MapCodec<ChemicalRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ChemicalRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
