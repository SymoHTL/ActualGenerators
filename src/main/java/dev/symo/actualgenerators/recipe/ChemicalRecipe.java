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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * One thing a plant makes: items and fluids with counts on both sides, and how long one operation
 * takes. The blast furnaces' shape without the heat, under a recipe type a machine
 * ({@code actualgenerators:refining}, {@code reacting}, {@code growing}, {@code drilling},
 * {@code colliding}), so each reads its own list and JEI gives each its own page. Which of them a
 * recipe is rides in {@link #kind()}, set by the serializer it was read with and never written
 * into the JSON. Symo's picks: {@code design/refinery-and-reactor.md} section 8 and
 * {@code design/new-machines.md} section 4.
 *
 * @param beam the beam a collision asks for, in TeV; nought for every other kind
 * @param vein where the Drilling Rig finds it and how often; null for every other kind
 */
public record ChemicalRecipe(Kind kind,
                             List<SizedIngredient> ingredients,
                             List<SizedFluidIngredient> fluidIngredients,
                             List<ItemStack> results,
                             List<FluidStack> fluidResults,
                             int ticks,
                             int beam,
                             @Nullable Vein vein) implements Recipe<MultiblockRecipeInput> {

    public static final int DEFAULT_TICKS = 100;

    public ChemicalRecipe(Kind kind, List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients,
                          List<ItemStack> results, List<FluidStack> fluidResults, int ticks) {
        this(kind, ingredients, fluidIngredients, results, fluidResults, ticks, 0, null);
    }

    /**
     * Where the Drilling Rig finds an ore.
     *
     * @param weight     how often a chunk has it, against the weights of the others there
     * @param dimensions the dimensions it lies under
     */
    public record Vein(int weight, List<ResourceLocation> dimensions) {
        static final Codec<Vein> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 1_000_000).fieldOf("weight").forGetter(Vein::weight),
                ResourceLocation.CODEC.listOf().fieldOf("dimensions").forGetter(Vein::dimensions)
        ).apply(instance, Vein::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Vein> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Vein::weight,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Vein::dimensions,
                Vein::new);
    }

    /** The machine a recipe runs in. */
    public enum Kind {
        REFINING("refining"),
        REACTING("reacting"),
        GROWING("growing"),
        DRILLING("drilling"),
        COLLIDING("colliding");

        private final String path;

        Kind(String path) {
            this.path = path;
        }

        public RecipeType<ChemicalRecipe> type() {
            return ModRecipes.CHEMICAL.get(this).get();
        }

        public RecipeSerializer<ChemicalRecipe> serializer() {
            return ModRecipes.CHEMICAL_SERIALIZERS.get(this).get();
        }

        /** The id path: {@code refining}, {@code reacting} and so on. */
        public String path() {
            return path;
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
                    Codec.INT.optionalFieldOf("ticks", DEFAULT_TICKS).forGetter(ChemicalRecipe::ticks),
                    Codec.intRange(0, 1_000).optionalFieldOf("beam", 0).forGetter(ChemicalRecipe::beam),
                    Vein.CODEC.optionalFieldOf("vein").forGetter(recipe -> Optional.ofNullable(recipe.vein()))
            ).apply(instance, (ingredients, fluids, results, fluidResults, ticks, beam, vein) ->
                    new ChemicalRecipe(kind, ingredients, fluids, results, fluidResults, ticks, beam, vein.orElse(null))));
            StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> items =
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<SizedFluidIngredient>> fluids =
                    SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> stacks = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<FluidStack>> fluidStacks = FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, Optional<Vein>> veins = ByteBufCodecs.optional(Vein.STREAM_CODEC);
            // Written out: StreamCodec.composite stops at six fields and this has seven.
            this.streamCodec = StreamCodec.of((buffer, recipe) -> {
                items.encode(buffer, recipe.ingredients());
                fluids.encode(buffer, recipe.fluidIngredients());
                stacks.encode(buffer, recipe.results());
                fluidStacks.encode(buffer, recipe.fluidResults());
                buffer.writeVarInt(recipe.ticks());
                buffer.writeVarInt(recipe.beam());
                veins.encode(buffer, Optional.ofNullable(recipe.vein()));
            }, buffer -> new ChemicalRecipe(kind, items.decode(buffer), fluids.decode(buffer), stacks.decode(buffer),
                    fluidStacks.decode(buffer), buffer.readVarInt(), buffer.readVarInt(), veins.decode(buffer).orElse(null)));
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
