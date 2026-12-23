package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The items of a store, as its hatches see them: slots for whoever asks for slots, and one call that
 * puts a stack wherever its kind belongs, so that a hatch pulling into three hundred slots walks none.
 */
public interface StoreItems extends IItemHandler {
    /** Puts as many of a stack in as go; how many that are. */
    int insert(ItemStack stack, int amount, boolean simulate);
}
