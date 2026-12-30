package dev.symo.actualgenerators.machine;

import net.minecraft.world.item.ItemStack;

/**
 * What an item leaves behind once a machine has used it up: the bucket of a bucketful, the bottle of a potion. A crafting grid
 * gives it back, and so does every machine that uses items up. None of the mod's own recipes takes such an item; a pack's may.
 */
public final class Remainders {
    private Remainders() {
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
