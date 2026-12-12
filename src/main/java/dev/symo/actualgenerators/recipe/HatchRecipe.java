package dev.symo.actualgenerators.recipe;

import com.mojang.serialization.MapCodec;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * A hatch crafted into another hatch (the other direction, or the grade above) keeps what the
 * hatch that went in carried. A fluid hatch broken full carries its fluid on the item
 * ({@code ModDataComponents.FLUIDS}), and a plain crafting recipe makes a fresh hatch, so the
 * fluid was gone. These are the plain shaped and shapeless recipes under a type of their own;
 * only {@code assemble} differs, handing the made hatch every component of the one that went in
 * (the way vanilla's shulker box dyeing keeps the box's contents). Datagen writes the hatch
 * recipes through {@code ModRecipeProvider.keepingWhatAHatchCarries}; the gate is
 * {@code CraftingTests.aHatchCraftedIntoAnotherKeepsWhatItCarries}.
 */
public final class HatchRecipe {
    private HatchRecipe() {
    }

    /** What the grid makes, carrying everything the hatch in it carried. */
    static ItemStack carried(CraftingInput input, ItemStack made) {
        for (ItemStack in : input.items()) {
            if (in.getItem() instanceof HatchBlockItem) {
                return in.transmuteCopy(made.getItem(), made.getCount());
            }
        }
        return made;
    }

    public static final class Shaped extends ShapedRecipe {
        public Shaped(ShapedRecipe plain) {
            super(plain.getGroup(), plain.category(), plain.pattern, plain.getResultItem(RegistryAccess.EMPTY),
                    plain.showNotification());
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return carried(input, super.assemble(input, registries));
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return ModRecipes.HATCH_SHAPED.get();
        }
    }

    public static final class Shapeless extends ShapelessRecipe {
        public Shapeless(ShapelessRecipe plain) {
            super(plain.getGroup(), plain.category(), plain.getResultItem(RegistryAccess.EMPTY), plain.getIngredients());
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return carried(input, super.assemble(input, registries));
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return ModRecipes.HATCH_SHAPELESS.get();
        }
    }

    /** The shaped recipe's own codec, read into a {@link Shaped}. */
    public static final class ShapedSerializer implements RecipeSerializer<Shaped> {
        private final MapCodec<Shaped> codec = RecipeSerializer.SHAPED_RECIPE.codec().xmap(Shaped::new, recipe -> recipe);
        private final StreamCodec<RegistryFriendlyByteBuf, Shaped> streamCodec =
                RecipeSerializer.SHAPED_RECIPE.streamCodec().map(Shaped::new, recipe -> recipe);

        @Override
        public MapCodec<Shaped> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Shaped> streamCodec() {
            return streamCodec;
        }
    }

    /** The shapeless recipe's own codec, read into a {@link Shapeless}. */
    public static final class ShapelessSerializer implements RecipeSerializer<Shapeless> {
        private final MapCodec<Shapeless> codec =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(Shapeless::new, recipe -> recipe);
        private final StreamCodec<RegistryFriendlyByteBuf, Shapeless> streamCodec =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(Shapeless::new, recipe -> recipe);

        @Override
        public MapCodec<Shapeless> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Shapeless> streamCodec() {
            return streamCodec;
        }
    }
}
