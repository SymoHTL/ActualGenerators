package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Predicate;

/**
 * The items of a store, as its hatches see them: slots for whoever asks for slots, and one call that
 * puts a stack wherever its kind belongs, so that a hatch pulling into three hundred slots walks none.
 *
 * <p>What is one kind in several forms (an ingot, its block and its nuggets) lies in ONE slot, in one of
 * them: whoever counts what is there, as an AE2 network does, would else count it three times.
 */
public interface StoreItems extends IItemHandler {
    /** Puts as many of a stack in as go; how many that are. */
    int insert(ItemStack stack, int amount, boolean simulate);

    /**
     * What a slot shows at a door that lets only some things out: the form people work with where that
     * may pass, or else the first other form that may. Empty where none of them does.
     */
    ItemStack getStackInSlot(int slot, Predicate<ItemStack> lets);

    /** Takes that form out. */
    ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets);

    /** How many of that form the slot holds at the most. */
    int getSlotLimit(int slot, Predicate<ItemStack> lets);
}
