package dev.symo.actualgenerators.machine;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.function.IntSupplier;

/**
 * A machine's item slots, which hold more than a stack once the machine works in bigger lots.
 *
 * <p>The limit is a supplier, so it follows the stack upgrades and the tier as they come and go:
 * an input slot holds a configured number of operations' worth of items, an output slot as many
 * operations' worth of results, in whole stacks. That is what makes a machine's throughput the
 * batch and only the batch. An AE2 pattern provider pushes until insertion is refused, so the slot
 * limit <em>is</em> the items per tick a machine can be fed, and a slot capped at sixty-four would
 * cap a netherite machine at sixty-four a tick whatever its batch said. More slots would only move
 * the same ceiling; a bigger slot removes it.
 *
 * <p>Two things vanilla does at sixty-four are undone here. Its stack codec refuses a count over
 * ninety-nine and {@code ItemStack.save} throws on it, so the count is written beside the item
 * rather than inside it, the way AE2 and Sophisticated Storage do ({@link OversizedStacks}); the
 * shape a plain handler wrote before still loads. And extraction is not capped at the item's stack size, because the machine
 * takes a whole operation out at once; everything outside asks for what it can hold anyway.
 */
public class MachineItemHandler extends ItemStackHandler {
    private static final String KEY_ITEMS = "Items";
    private static final String KEY_SIZE = "Size";
    private static final String KEY_SLOT = "Slot";

    /**
     * The most a slot holds, whatever a config or a batch says: a broken block drops a stack for every sixty-four of it, and
     * each item on the floor looks at every other beside it, every tick. A hatch of eighteen such slots is 2,304 of them; with
     * 65,536 to a slot it was 18,432, and the server stood until they were gone.
     */
    public static final int MOST_PER_SLOT = 8_192;

    private final IntSupplier limit;
    private final Runnable onChange;

    public MachineItemHandler(int slots, IntSupplier limit, Runnable onChange) {
        super(slots);
        this.limit = limit;
        this.onChange = onChange;
    }

    @Override
    public int getSlotLimit(int slot) {
        return Math.clamp(limit.getAsInt(), 64, MOST_PER_SLOT);
    }

    /** The item's own stack size is not the ceiling here; an unstackable item still stays one. */
    @Override
    protected int getStackLimit(int slot, ItemStack stack) {
        return stack.isStackable() ? getSlotLimit(slot) : 1;
    }

    /** The same rule, for whoever sizes a batch against the room a slot has. */
    public int limitFor(int slot, ItemStack stack) {
        return getStackLimit(slot, stack);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        validateSlotIndex(slot);
        ItemStack existing = stacks.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int taken = Math.min(amount, existing.getCount());
        if (!simulate) {
            if (taken == existing.getCount()) {
                stacks.set(slot, ItemStack.EMPTY);
            } else {
                existing.shrink(taken);
            }
            onContentsChanged(slot);
        }
        return existing.copyWithCount(taken);
    }

    /** Whether all of these go in together, nothing left over: asked before what yields them is gone. */
    public boolean takesAll(List<ItemStack> incoming) {
        if (incoming.isEmpty()) {
            return true;
        }
        if (incoming.size() == 1) {
            return ItemHandlerHelper.insertItemStacked(this, incoming.getFirst(), true).isEmpty();
        }
        ItemStack[] kinds = new ItemStack[stacks.size()];
        int[] counts = new int[stacks.size()];
        for (int slot = 0; slot < kinds.length; slot++) {
            kinds[slot] = stacks.get(slot);
            counts[slot] = stacks.get(slot).getCount();
        }
        for (ItemStack stack : incoming) {
            int left = stack.getCount();
            for (int slot = 0; slot < kinds.length && left > 0; slot++) {
                if (counts[slot] > 0 && ItemStack.isSameItemSameComponents(kinds[slot], stack) && isItemValid(slot, stack)) {
                    int more = Math.clamp(limitFor(slot, stack) - counts[slot], 0, left);
                    counts[slot] += more;
                    left -= more;
                }
            }
            for (int slot = 0; slot < kinds.length && left > 0; slot++) {
                if (counts[slot] == 0 && isItemValid(slot, stack)) {
                    kinds[slot] = stack;
                    counts[slot] = Math.min(left, limitFor(slot, stack));
                    left -= counts[slot];
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    /** Puts in what {@link #takesAll} said goes in. */
    public void putAll(List<ItemStack> incoming) {
        for (ItemStack stack : incoming) {
            ItemHandlerHelper.insertItemStacked(this, stack, false);
        }
    }

    @Override
    protected void onContentsChanged(int slot) {
        onChange.run();
    }

    // ------------------------------------------------------------------ persistence

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        ListTag items = new ListTag();
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStack stack = stacks.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putInt(KEY_SLOT, slot);
            items.add(OversizedStacks.write(entry, stack, provider));
        }
        CompoundTag tag = new CompoundTag();
        tag.put(KEY_ITEMS, items);
        tag.putInt(KEY_SIZE, stacks.size());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        setSize(tag.contains(KEY_SIZE, Tag.TAG_INT) ? tag.getInt(KEY_SIZE) : stacks.size());
        for (Tag element : tag.getList(KEY_ITEMS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            int slot = entry.getInt(KEY_SLOT);
            if (slot < 0 || slot >= stacks.size()) {
                continue;
            }
            stacks.set(slot, OversizedStacks.read(entry, provider));
        }
        onLoad();
    }
}
