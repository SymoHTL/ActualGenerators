package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * The items of a store, as its hatches see them: slots for whoever asks for slots, and one call that
 * puts a stack wherever its kind belongs, so that a hatch pulling into three hundred slots walks none.
 *
 * <p>What is one kind in several forms (an ingot, its block and its nuggets) lies in ONE slot, in one of
 * them: whoever counts what is there, as an AE2 network does, would else count it three times. Where somebody wants to see all of
 * them, each has a slot, and the slots share the number between them.
 */
public interface StoreItems extends StoreDoor.Items {
    /** Puts as many of a stack in as go; how many that are. */
    int insert(ItemStack stack, int amount, boolean simulate);

    /** Takes up to so many of a kind out, in any form that may pass; how many that are. */
    long take(ItemStack kind, long amount, boolean simulate, Predicate<ItemStack> lets);

    /** How many of that form the slot holds at the most. */
    int getSlotLimit(int slot, Predicate<ItemStack> lets);
}
