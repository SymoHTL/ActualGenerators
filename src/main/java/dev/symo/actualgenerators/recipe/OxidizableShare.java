package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * How much of a full block a block that oxidizes is made of: a quarter for cut copper, of which a stonecutter makes four out of one
 * block, an eighth for a slab of it. A Corrosion Cell pays by it, or cutting the copper first would pay many times over.
 *
 * <p>Read off the recipes and never off a list of names, so that the blocks another mod or a data pack adds have their share too: of all
 * the ways a crafting table and a stonecutter have to a block the one that takes the least. A block no recipe makes of copper or of
 * another one that oxidizes counts as a full one, and nothing counts as more. Every stage of a block has the share of its first.
 *
 * <p>One table for the server, built at the first question and again once the recipes were reloaded.
 */
public final class OxidizableShare {
    private static final TagKey<Item> NUGGETS_COPPER = ModTags.Items.common("nuggets/copper");
    private static final double INGOT = 1 / 9.0;
    private static final double NUGGET = INGOT / 9;
    /** So often the recipes are gone through at the most: each block's cheapest way rests on its ingredients'. */
    private static final int ROUNDS = 8;

    private static @Nullable OxidizableShare current;

    private final WeakReference<RecipeManager> recipes;
    /** By the first stage; a full block is not in it. */
    private final Map<Block, Double> shares = new IdentityHashMap<>();

    /** A recipe that makes so many of a block that oxidizes. */
    private record Way(Block makes, int count, List<Ingredient> takes) {
    }

    private OxidizableShare(RecipeManager recipes, HolderLookup.Provider registries) {
        this.recipes = new WeakReference<>(recipes);
        List<Way> ways = new ArrayList<>();
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe.getType() != RecipeType.STONECUTTING && (recipe.getType() != RecipeType.CRAFTING || recipe.isSpecial())) {
                continue;
            }
            ItemStack result = recipe.getResultItem(registries);
            Block makes = result.isEmpty() ? null : firstStage(result.getItem());
            if (makes != null) {
                ways.add(new Way(makes, result.getCount(), recipe.getIngredients()));
            }
        }
        boolean cheaper = true;
        for (int round = 0; round < ROUNDS && cheaper; round++) {
            cheaper = false;
            for (Way way : ways) {
                double each = way.takes().stream().mapToDouble(this::least).sum() / way.count();
                if (each > 0 && each < shares.getOrDefault(way.makes(), 1.0) - 1.0e-9) {
                    shares.put(way.makes(), each);
                    cheaper = true;
                }
            }
        }
    }

    private static OxidizableShare of(RecipeManager recipes, HolderLookup.Provider registries) {
        OxidizableShare table = current;
        if (table == null || table.recipes.get() != recipes) {
            table = new OxidizableShare(recipes, registries);
            current = table;
        }
        return table;
    }

    /** The share of a full block that is in one of these, over nought and one at the most. */
    public static double of(ItemStack stack, RecipeManager recipes, HolderLookup.Provider registries) {
        Block first = firstStage(stack.getItem());
        return first == null ? 1 : of(recipes, registries).shares.getOrDefault(first, 1.0);
    }

    /** The cheapest of what an ingredient may be. */
    private double least(Ingredient ingredient) {
        double least = Double.MAX_VALUE;
        for (ItemStack stack : ingredient.getItems()) {
            least = Math.min(least, holds(stack));
        }
        return least == Double.MAX_VALUE ? 0 : least;
    }

    private double holds(ItemStack stack) {
        Block first = firstStage(stack.getItem());
        return first != null ? shares.getOrDefault(first, 1.0) : stack.is(Tags.Items.INGOTS_COPPER) ? INGOT
                : stack.is(NUGGETS_COPPER) ? NUGGET : 0;
    }

    /** The block an item was before it began to oxidize, or null for one that does not and never did. */
    private static @Nullable Block firstStage(Item item) {
        Block block = Block.byItem(item);
        if (block == Blocks.AIR) {
            return null;
        }
        Block before = DataMapHooks.getPreviousOxidizedStage(block);
        if (before == null) {
            return DataMapHooks.getNextOxidizedStage(block) == null ? null : block;
        }
        // A data pack may make a ring of them.
        for (int stage = 0; stage < ROUNDS && before != null; stage++) {
            block = before;
            before = DataMapHooks.getPreviousOxidizedStage(block);
        }
        return block;
    }
}
