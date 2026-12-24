package dev.symo.actualgenerators.logistics;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * A whole system in the shape the movers know. As a store to put into, its slots are all empty and all the
 * same way in: one for a send, as many as a pattern has parts for a pattern, which seats one part a slot. As a
 * store to take from, every slot is one item the pad's filter lets out ({@link SystemViews#itemsOut}).
 */
final class SystemItems implements IItemHandler {
    private final SystemStore system;
    private final int ways;
    private final List<ItemStack> out;

    private SystemItems(SystemStore system, int ways, List<ItemStack> out) {
        this.system = system;
        this.ways = ways;
        this.out = out;
    }

    static SystemItems into(SystemStore system, int ways) {
        return new SystemItems(system, ways, List.of());
    }

    static SystemItems outOf(SystemStore system, List<ItemStack> out) {
        return new SystemItems(system, out.size(), out);
    }

    SystemStore system() {
        return system;
    }

    /** Whether both are the same system: carrying between two ways into one moves nothing. */
    static boolean areOne(IItemHandler from, IItemHandler to) {
        return from instanceof SystemItems a && to instanceof SystemItems b && a.system.identity() == b.system.identity();
    }

    @Override
    public int getSlots() {
        return ways;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot >= out.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack item = out.get(slot);
        return item.copyWithCount(LinkTransfer.clampToInt(system.held(item)));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int in = stack.isEmpty() ? 0 : (int) system.insert(stack, stack.getCount(), simulate);
        return in <= 0 ? stack : stack.copyWithCount(stack.getCount() - in);
    }

    /** At most a stack a call, as a drawer gives: what it goes into may be a mod's that takes a stack for a stack. */
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot >= out.size() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack item = out.get(slot);
        int came = (int) system.extract(item, Math.min(amount, item.getMaxStackSize()), simulate);
        return came <= 0 ? ItemStack.EMPTY : item.copyWithCount(came);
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
