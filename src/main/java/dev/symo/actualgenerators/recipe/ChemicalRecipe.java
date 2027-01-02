package dev.symo.actualgenerators.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.registry.ModRecipes;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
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
 * into the JSON.
 *
 * @param beam    the beam a collision asks for, in TeV; nought for every other kind
 * @param vein    where the Drilling Rig finds it and how often; null for every other kind
 * @param outcome what a collision comes to, where that is not the results alone
 */
public record ChemicalRecipe(Kind kind,
                             List<SizedIngredient> ingredients,
                             List<SizedFluidIngredient> fluidIngredients,
                             List<ItemStack> results,
                             List<FluidStack> fluidResults,
                             int ticks,
                             long beam,
                             @Nullable Vein vein,
                             Outcome outcome) implements LotRecipe {

    public static final int DEFAULT_TICKS = 100;

    public ChemicalRecipe(Kind kind, List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients,
                          List<ItemStack> results, List<FluidStack> fluidResults, int ticks) {
        this(kind, ingredients, fluidIngredients, results, fluidResults, ticks, 0, null);
    }

    public ChemicalRecipe(Kind kind, List<SizedIngredient> ingredients, List<SizedFluidIngredient> fluidIngredients,
                          List<ItemStack> results, List<FluidStack> fluidResults, int ticks, long beam, @Nullable Vein vein) {
        this(kind, ingredients, fluidIngredients, results, fluidResults, ticks, beam, vein, Outcome.ITEMS);
    }

    /** What the particles of a colliding recipe come to. */
    public enum Outcome implements StringRepresentable {
        /** The results, as in every recipe. */
        ITEMS("items"),
        /** No item: a black hole opens where they meet. One collision at a time, however large the ring. */
        BLACK_HOLE("black_hole"),
        /** The results, out of the ingredients of every slower recipe ({@link BreakUp}); it has none of its own. */
        BREAK_UP("break_up");

        static final Codec<Outcome> CODEC = StringRepresentable.fromEnum(Outcome::values);
        static final StreamCodec<ByteBuf, Outcome> STREAM_CODEC = ByteBufCodecs.idMapper(
                ByIdMap.continuous(Outcome::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Outcome::ordinal);

        private final String id;

        Outcome(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** What a black hole is called where a result's name would stand. */
    public static MutableComponent blackHole() {
        return Component.translatable("gui.actualgenerators.black_hole");
    }

    /** Where it comes to be, and what to have ready. */
    public static MutableComponent blackHoleHint() {
        return Component.translatable("gui.actualgenerators.black_hole.hint");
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

    /** One without ingredients of its own is never what lies in the hatches: the ring makes it out of another ({@link BreakUp}). */
    @Override
    public boolean matches(MultiblockRecipeInput input, Level level) {
        return outcome != Outcome.BREAK_UP && LotRecipe.super.matches(input, level);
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
            this.codec = RecordCodecBuilder.<ChemicalRecipe>mapCodec(instance -> instance.group(
                    SizedIngredient.FLAT_CODEC.listOf().optionalFieldOf("ingredients", List.of())
                            .forGetter(ChemicalRecipe::ingredients),
                    SizedFluidIngredient.FLAT_CODEC.listOf().optionalFieldOf("fluid_ingredients", List.of())
                            .forGetter(ChemicalRecipe::fluidIngredients),
                    ItemStack.CODEC.listOf().optionalFieldOf("results", List.of()).forGetter(ChemicalRecipe::results),
                    FluidStack.CODEC.listOf().optionalFieldOf("fluid_results", List.of())
                            .forGetter(ChemicalRecipe::fluidResults),
                    Codec.INT.optionalFieldOf("ticks", DEFAULT_TICKS).forGetter(ChemicalRecipe::ticks),
                    Codec.LONG.validate(beam -> beam >= 0 ? DataResult.success(beam) : DataResult.error(() -> "a beam of " + beam + " TeV"))
                            .optionalFieldOf("beam", 0L).forGetter(ChemicalRecipe::beam),
                    Vein.CODEC.optionalFieldOf("vein").forGetter(recipe -> Optional.ofNullable(recipe.vein())),
                    Outcome.CODEC.optionalFieldOf("outcome", Outcome.ITEMS).forGetter(ChemicalRecipe::outcome)
            ).apply(instance, (ingredients, fluids, results, fluidResults, ticks, beam, vein, outcome) ->
                    new ChemicalRecipe(kind, ingredients, fluids, results, fluidResults, ticks, beam, vein.orElse(null), outcome)))
                    .validate(Serializer::whole);
            StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> items =
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<SizedFluidIngredient>> fluids =
                    SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> stacks = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, List<FluidStack>> fluidStacks = FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list());
            StreamCodec<RegistryFriendlyByteBuf, Optional<Vein>> veins = ByteBufCodecs.optional(Vein.STREAM_CODEC);
            // Written out: StreamCodec.composite stops at six fields and this has eight.
            this.streamCodec = StreamCodec.of((buffer, recipe) -> {
                items.encode(buffer, recipe.ingredients());
                fluids.encode(buffer, recipe.fluidIngredients());
                stacks.encode(buffer, recipe.results());
                fluidStacks.encode(buffer, recipe.fluidResults());
                buffer.writeVarInt(recipe.ticks());
                buffer.writeVarLong(recipe.beam());
                veins.encode(buffer, Optional.ofNullable(recipe.vein()));
                Outcome.STREAM_CODEC.encode(buffer, recipe.outcome());
            }, buffer -> new ChemicalRecipe(kind, items.decode(buffer), fluids.decode(buffer), stacks.decode(buffer),
                    fluidStacks.decode(buffer), buffer.readVarInt(), buffer.readVarLong(), veins.decode(buffer).orElse(null),
                    Outcome.STREAM_CODEC.decode(buffer)));
        }

        /**
         * One that takes nothing never ends, and one that gives nothing eats what lies in the hatches. A drilling takes nothing
         * by its nature, and one that brings nothing up is in no chunk ({@code ChunkOres.canBringUp}). A black hole is what comes
         * of its recipe and no item, and what breaks up is another recipe's: either says so for itself, and only a collision has it.
         */
        private static DataResult<ChemicalRecipe> whole(ChemicalRecipe recipe) {
            if (recipe.outcome() != Outcome.ITEMS && (recipe.kind() != Kind.COLLIDING || recipe.beam() <= 0)) {
                return DataResult.error(() -> "a " + recipe.kind().path() + " recipe with the outcome " + recipe.outcome().id + " and no beam");
            }
            if (recipe.kind() == Kind.DRILLING) {
                return DataResult.success(recipe);
            }
            boolean takes = !recipe.ingredients().isEmpty() || !recipe.fluidIngredients().isEmpty();
            if (takes == (recipe.outcome() == Outcome.BREAK_UP)) {
                return DataResult.error(() -> "a " + recipe.kind().path() + (takes
                        ? " recipe with ingredients, where those of the others break up" : " recipe with no ingredients"));
            }
            boolean gives = !recipe.results().isEmpty() || !recipe.fluidResults().isEmpty();
            return gives == (recipe.outcome() == Outcome.BLACK_HOLE) ? DataResult.error(() -> "a " + recipe.kind().path()
                    + (gives ? " recipe with results beside its black hole" : " recipe with no results")) : DataResult.success(recipe);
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
