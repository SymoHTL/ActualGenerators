package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

/**
 * One thing a blast furnace makes: up to a few ingredients with counts, what comes out, how long
 * it takes, and the <b>heat</b> it needs. The Crude Blast Furnace fires heat 1; the Electric Blast
 * Furnace will fire 2 and up, reading the same list, so a pack adds a recipe once and the right
 * furnace picks it up.
 *
 * <p>Fluids ride along on both sides, empty for every recipe of this furnace. The Refinery and the
 * Reactor read the same lists without the heat, as {@link ChemicalRecipe}, under types of their
 * own so each machine and each JEI page has its own list (Symo's picks,
 * {@code design/refinery-and-reactor.md}).
 */
public record BlastSmeltingRecipe(List<SizedIngredient> ingredients,
                                  List<SizedFluidIngredient> fluidIngredients,
                                  List<ItemStack> results,
                                  List<FluidStack> fluidResults,
                                  int ticks,
                                  int heat) implements LotRecipe {

    public static final int DEFAULT_TICKS = 400;

    /** Whether nothing in it is a fluid: the only recipes a furnace with no fluid hatch runs. */
    public boolean itemsOnly() {
        return fluidIngredients.isEmpty() && fluidResults.isEmpty();
    }

    /**
     * Whether a furnace at this heat runs it at all: at or under the heat, and items only, since neither
     * furnace has a fluid hatch to take a fluid from or put one in. A pack's recipe with a fluid would
     * otherwise eat its charge and never give the fluid.
     */
    public boolean runsAt(int heat) {
        return this.heat <= heat && itemsOnly();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.BLAST_SMELTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.BLAST_SMELTING.get();
    }

    public static class Serializer implements RecipeSerializer<BlastSmeltingRecipe> {
        private static final MapCodec<BlastSmeltingRecipe> CODEC = RecordCodecBuilder.<BlastSmeltingRecipe>mapCodec(instance -> instance.group(
                SizedIngredient.FLAT_CODEC.listOf().fieldOf("ingredients").forGetter(BlastSmeltingRecipe::ingredients),
                SizedFluidIngredient.FLAT_CODEC.listOf().optionalFieldOf("fluid_ingredients", List.of())
                        .forGetter(BlastSmeltingRecipe::fluidIngredients),
                ItemStack.CODEC.listOf().fieldOf("results").forGetter(BlastSmeltingRecipe::results),
                FluidStack.CODEC.listOf().optionalFieldOf("fluid_results", List.of()).forGetter(BlastSmeltingRecipe::fluidResults),
                Codec.INT.optionalFieldOf("ticks", DEFAULT_TICKS).forGetter(BlastSmeltingRecipe::ticks),
                Codec.INT.optionalFieldOf("heat", 1).forGetter(BlastSmeltingRecipe::heat)
        ).apply(instance, BlastSmeltingRecipe::new)).validate(Serializer::whole);

        /** One that takes nothing never ends, and one that gives nothing eats what lies in the hatches. */
        private static DataResult<BlastSmeltingRecipe> whole(BlastSmeltingRecipe recipe) {
            if (recipe.ingredients().isEmpty() && recipe.fluidIngredients().isEmpty()) {
                return DataResult.error(() -> "a blast smelting recipe with no ingredients");
            }
            return recipe.results().isEmpty() && recipe.fluidResults().isEmpty()
                    ? DataResult.error(() -> "a blast smelting recipe with no results") : DataResult.success(recipe);
        }

        private static final StreamCodec<RegistryFriendlyByteBuf, BlastSmeltingRecipe> STREAM_CODEC =
                StreamCodec.composite(
                        SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), BlastSmeltingRecipe::ingredients,
                        SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), BlastSmeltingRecipe::fluidIngredients,
                        ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), BlastSmeltingRecipe::results,
                        FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), BlastSmeltingRecipe::fluidResults,
                        ByteBufCodecs.VAR_INT, BlastSmeltingRecipe::ticks,
                        ByteBufCodecs.VAR_INT, BlastSmeltingRecipe::heat,
                        BlastSmeltingRecipe::new);

        @Override
        public MapCodec<BlastSmeltingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BlastSmeltingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
