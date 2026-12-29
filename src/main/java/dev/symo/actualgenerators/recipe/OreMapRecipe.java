package dev.symo.actualgenerators.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The craft of an Ore Map: its {@code base}, an empty map as shipped, and one of the ore, anywhere in the grid. An ore is
 * whatever a drilling recipe of the loaded ones brings up ({@link ChunkOres#all}), so a pack that adds an ore to the rig has
 * its map without a recipe for it, and one that takes the ore out has none. What the base is stands in the recipe's file.
 */
public class OreMapRecipe extends CustomRecipe {
    private final Ingredient base;

    public OreMapRecipe(CraftingBookCategory category, Ingredient base) {
        super(category);
        this.base = base;
    }

    public Ingredient base() {
        return base;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack ore = besideTheBase(input);
        return ore != null && ChunkOres.all(level.getRecipeManager()).contains(ore.getItem());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack ore = besideTheBase(input);
        return ore == null ? ItemStack.EMPTY : OreMapItem.of(ore.getItem());
    }

    /** The other of the two things in the grid, or null where there are not two or none of them is the base. */
    private @Nullable ItemStack besideTheBase(CraftingInput input) {
        if (input.ingredientCount() != 2) {
            return null;
        }
        List<ItemStack> laid = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        return base.test(laid.getFirst()) ? laid.getLast() : base.test(laid.getLast()) ? laid.getFirst() : null;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    /** One that names no ore: which one it is for is the grid's to say. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(ModItems.ORE_MAP.get());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ORE_MAP.get();
    }

    /** What a recipe viewer shows for it: one plain craft for every ore there is a map for. */
    public static List<RecipeHolder<CraftingRecipe>> crafts(RecipeManager recipes) {
        List<RecipeHolder<CraftingRecipe>> crafts = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (holder.value() instanceof OreMapRecipe recipe) {
                for (Item ore : ChunkOres.all(recipes)) {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(ore);
                    crafts.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID,
                            "jei/" + holder.id().getNamespace() + "/" + holder.id().getPath() + "/" + id.getNamespace() + "/" + id.getPath()),
                            new ShapelessRecipe("", CraftingBookCategory.MISC, OreMapItem.of(ore),
                                    NonNullList.of(Ingredient.EMPTY, recipe.base, Ingredient.of(ore)))));
                }
            }
        }
        return crafts;
    }

    public static class Serializer implements RecipeSerializer<OreMapRecipe> {
        private static final MapCodec<OreMapRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC).forGetter(OreMapRecipe::category),
                Ingredient.CODEC_NONEMPTY.fieldOf("base").forGetter(OreMapRecipe::base)
        ).apply(instance, OreMapRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, OreMapRecipe> STREAM_CODEC = StreamCodec.composite(
                CraftingBookCategory.STREAM_CODEC, OreMapRecipe::category,
                Ingredient.CONTENTS_STREAM_CODEC, OreMapRecipe::base,
                OreMapRecipe::new);

        @Override
        public MapCodec<OreMapRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, OreMapRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
