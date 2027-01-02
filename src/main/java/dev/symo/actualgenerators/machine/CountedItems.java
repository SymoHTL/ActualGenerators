package dev.symo.actualgenerators.machine;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Predicate;

/**
 * An inventory that says itself how many it has of an item, because its slots do not: a system shows none of what it
 * holds, and a Depot shows iron in one form, or a number of it in several, while every form goes in and comes out.
 */
public interface CountedItems extends IItemHandler {
    /** How many of this item could be made of what is in it. */
    long held(ItemStack what);

    /** One whose slots each hold one kind, in whichever of its forms is wanted. */
    interface InForms extends CountedItems {
        /**
         * What a slot shows to whoever wants only some things: its own form where that may
         * pass, or else the first other form that may. Empty where none of them does.
         */
        ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets);
    }

    /** How many of an item any inventory has. In a long: a drawer's slot holds more than a stack and two of them more than an int. */
    static long in(IItemHandler items, ItemStack what) {
        if (items instanceof CountedItems counted) {
            return counted.held(what);
        }
        long held = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack inSlot = items.getStackInSlot(slot);
            if (ItemStack.isSameItemSameComponents(inSlot, what)) {
                held += inSlot.getCount();
            }
        }
        return held;
    }
}
