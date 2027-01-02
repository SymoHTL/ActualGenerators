package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which smelting recipe an item has, by its item. The game goes through every smelting recipe there is for one stack, some
 * thousands of them in a pack, and a blast furnace asks for every slot of its hatches whenever a lot starts.
 *
 * <p>One table for the server, built at the first question and again once the recipes were reloaded: a reload brings a recipe
 * manager of its own. Asked on the server's thread alone.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class SmeltingIndex {
    private static @Nullable SmeltingIndex current;

    private final RecipeManager recipes;
    /** Every recipe an item may have, in the game's own order: the first that matches is the one a furnace uses. */
    private final Map<Item, List<SmeltingRecipe>> byItem = new IdentityHashMap<>();
    /** What was found for an item whose every stack is smelted the same: a hatch asks for every slot of the store it pulls from. */
    private final Map<Item, Smelt> found = new IdentityHashMap<>();

    /**
     * One operation. It is handed out again and again, so nobody changes the stack in it.
     *
     * @param byItem whether every stack of the item is smelted the same, whatever else there is to it
     */
    public record Smelt(SizedIngredient takes, ItemStack makes, boolean byItem) {
    }

    private SmeltingIndex(RecipeManager recipes) {
        this.recipes = recipes;
        for (RecipeHolder<SmeltingRecipe> holder : recipes.getAllRecipesFor(RecipeType.SMELTING)) {
            for (Ingredient ingredient : holder.value().getIngredients()) {
                for (ItemStack stack : ingredient.getItems()) {
                    List<SmeltingRecipe> known = byItem.computeIfAbsent(stack.getItem(), item -> new ArrayList<>(1));
                    if (!known.contains(holder.value())) {
                        known.add(holder.value());
                    }
                }
            }
        }
    }

    /** The next world has recipes of its own, and this one's would be kept until somebody there smelts something. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        current = null;
    }

    public static SmeltingIndex of(RecipeManager recipes) {
        SmeltingIndex index = current;
        if (index == null || index.recipes != recipes) {
            index = new SmeltingIndex(recipes);
            current = index;
        }
        return index;
    }

    /**
     * What a furnace makes of one of these, or null for nothing. It takes this item alone and not all that the recipe's ingredient
     * fits: another of them may have a recipe that comes first.
     */
    public @Nullable Smelt find(ItemStack stack, ServerLevel level) {
        List<SmeltingRecipe> known = byItem.get(stack.getItem());
        if (known == null) {
            return null;
        }
        Smelt before = found.get(stack.getItem());
        if (before != null) {
            return before;
        }
        SingleRecipeInput one = new SingleRecipeInput(stack);
        boolean byItem = true;
        for (SmeltingRecipe recipe : known) {
            // A kind of recipe another mod made may look at the stack, and so may an ingredient: then only its like goes with it.
            byItem &= recipe.getClass() == SmeltingRecipe.class && recipe.getIngredients().stream().allMatch(Ingredient::isSimple);
            if (recipe.matches(one, level)) {
                ItemStack makes = recipe.assemble(one, level.registryAccess());
                if (makes.isEmpty()) {
                    return null;
                }
                Ingredient takes = byItem ? Ingredient.of(stack.getItem()) : DataComponentIngredient.of(true, stack);
                Smelt smelt = new Smelt(new SizedIngredient(takes, 1), makes, byItem);
                if (byItem) {
                    found.put(stack.getItem(), smelt);
                }
                return smelt;
            }
        }
        return null;
    }
}
