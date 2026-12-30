package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.storage.KeepsContents;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * A hatch crafted into another hatch (the other direction, or the grade above) keeps what the
 * hatch that went in carried. A fluid hatch broken full carries its fluid on the item
 * ({@code ModDataComponents.FLUIDS}), and a plain crafting recipe makes a fresh hatch, so the
 * fluid was gone. These are the plain shaped and shapeless recipes under a type of their own;
 * they take a loaded hatch only where it goes into one hatch ({@link #carriesOnce}), and
 * {@code assemble} differs, handing the made hatch every component of the one that went in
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
            // Of two hatches at most one carries something (carriesOnce), and it need not be the first.
            if (in.getItem() instanceof HatchBlockItem && !in.isComponentsPatchEmpty()) {
                return in.transmuteCopy(made.getItem(), made.getCount());
            }
        }
        return made;
    }

    /**
     * What a hatch carries goes into one hatch: a pack's recipe that makes two of one would hand it out
     * twice, and one that takes two hatches would lose what the second has. Neither takes a hatch with
     * anything on it. Nor does any take a full Crate, tank or rack: nothing they are made into has a place for what is in them.
     */
    static boolean carriesOnce(CraftingInput input, ItemStack made) {
        if (input.items().stream().anyMatch(KeepsContents::holds)) {
            return false;
        }
        long carrying = input.items().stream().filter(in -> in.getItem() instanceof HatchBlockItem && !in.isComponentsPatchEmpty()).count();
        return carrying == 0 || carrying == 1 && made.getCount() == 1;
    }

    public static final class Shaped extends ShapedRecipe {
        public Shaped(ShapedRecipe plain) {
            super(plain.getGroup(), plain.category(), plain.pattern, plain.getResultItem(RegistryAccess.EMPTY),
                    plain.showNotification());
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return super.matches(input, level) && carriesOnce(input, getResultItem(level.registryAccess()));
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
        public boolean matches(CraftingInput input, Level level) {
            return super.matches(input, level) && carriesOnce(input, getResultItem(level.registryAccess()));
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
