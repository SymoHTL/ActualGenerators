package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.CountedItems;
import net.minecraft.world.item.ItemStack;

/**
 * A whole system in the shape the movers know, to put into. Its slots are all empty and all the same way in: one
 * for a send, as many as a pattern has parts for a pattern, which seats one part a slot.
 */
record SystemItems(SystemStore system, int ways) implements CountedItems, WholeSystem {
    @Override
    public int getSlots() {
        return ways;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    /** A system knows at any time what it holds, whoever put it in. */
    @Override
    public long held(ItemStack what) {
        return system.held(what);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int in = stack.isEmpty() ? 0 : (int) system.insert(stack, stack.getCount(), simulate);
        return in <= 0 ? stack : stack.copyWithCount(stack.getCount() - in);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }
}
