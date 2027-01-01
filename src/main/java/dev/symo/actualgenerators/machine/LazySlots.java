package dev.symo.actualgenerators.machine;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Collections;

/**
 * Slots that stay empty on most blocks: the upgrades of a machine, the Filters of a pad. Until something goes into one, every
 * block's slots are the same list of nothing; a pad's 64 Filter slots alone were over three hundred bytes on every pad.
 *
 * <p>A subclass that writes {@link #stacks} itself writes a list of its own ({@link #setSize}). Gate: {@code MachineMemoryTests}.
 */
public class LazySlots extends ItemStackHandler {
    /** By size, as far as anything here has slots: a save says how many it had, and may say anything. */
    private static final Nothing[] BY_SIZE = new Nothing[128];

    /** As the game's own slots call them, since those read them. */
    private static final String KEY_ITEMS = "Items";
    private static final String KEY_SIZE = "Size";

    public LazySlots(int size) {
        super(nothing(size));
    }

    /** So many empty slots, the same for whoever asks. */
    private static final class Nothing extends NonNullList<ItemStack> {
        private Nothing(int size) {
            super(Collections.nCopies(size, ItemStack.EMPTY), ItemStack.EMPTY);
        }

        @Override
        public ItemStack set(int slot, ItemStack stack) {
            if (!stack.isEmpty()) {
                throw new IllegalStateException(stack + " put into the empty slots every block shares");
            }
            return ItemStack.EMPTY;
        }
    }

    private static NonNullList<ItemStack> nothing(int size) {
        if (size >= BY_SIZE.length) {
            return NonNullList.withSize(size, ItemStack.EMPTY);
        }
        // Two threads that come here at once make two of them, and either will do.
        Nothing nothing = BY_SIZE[size];
        if (nothing == null) {
            nothing = new Nothing(size);
            BY_SIZE[size] = nothing;
        }
        return nothing;
    }

    /** Something is about to lie in one of them. */
    private void makeOwn() {
        if (stacks instanceof Nothing) {
            setSize(stacks.size());
        }
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (!stack.isEmpty()) {
            makeOwn();
        }
        super.setStackInSlot(slot, stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!simulate && stacks instanceof Nothing && super.insertItem(slot, stack, true).getCount() < stack.getCount()) {
            makeOwn();
        }
        return super.insertItem(slot, stack, simulate);
    }

    /** Nothing is written of slots with nothing in them, and the game saves the chunks that changed every few seconds, a whole one in a tick. */
    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        if (!(stacks instanceof Nothing)) {
            return super.serializeNBT(registries);
        }
        CompoundTag tag = new CompoundTag();
        tag.put(KEY_ITEMS, new ListTag());
        tag.putInt(KEY_SIZE, stacks.size());
        return tag;
    }

    /** They came out of a save. */
    @Override
    protected void onLoad() {
        if (stacks.stream().allMatch(ItemStack::isEmpty)) {
            stacks = nothing(stacks.size());
        }
    }
}
