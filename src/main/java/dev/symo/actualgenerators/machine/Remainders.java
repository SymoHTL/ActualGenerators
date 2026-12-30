package dev.symo.actualgenerators.machine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * What an item leaves behind once a machine has used it up: the bucket of a bucketful, the bottle of a potion. A crafting grid
 * gives it back, and so does every machine that uses items up. None of the mod's own recipes takes such an item; a pack's may.
 */
public final class Remainders {
    private Remainders() {
    }

    /**
     * What one operation has to find room for: a recipe's results, and what its ingredients leave behind. Of an ingredient that
     * several items fit, one that leaves something counts whichever of them is there.
     */
    public static List<ItemStack> with(List<ItemStack> results, List<SizedIngredient> ingredients) {
        List<ItemStack> all = results;
        for (SizedIngredient ingredient : ingredients) {
            for (ItemStack item : ingredient.ingredient().getItems()) {
                if (item.hasCraftingRemainingItem()) {
                    if (all == results) {
                        all = new ArrayList<>(results);
                    }
                    all.add(of(item.copyWithCount(ingredient.count())));
                    break;
                }
            }
        }
        return all;
    }

    /** All that is left of this many of them; empty for nearly every item. */
    public static ItemStack of(ItemStack used) {
        if (used.isEmpty() || !used.hasCraftingRemainingItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack one = used.getCraftingRemainingItem();
        return one.copyWithCount((int) Math.min(Integer.MAX_VALUE, (long) one.getCount() * used.getCount()));
    }
}
