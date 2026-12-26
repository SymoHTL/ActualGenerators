package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.Largest;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Every slot of every item hatch of one kind in a shell, as one inventory.
 *
 * <p>A hatch holds its own slots (GregTech's way: an input bus is a chest with a door into the
 * machine), so what a controller works on is spread over however many hatches stand in its
 * walls. This lays them end to end: slot {@code n} is the {@code n}th slot counted hatch by
 * hatch, in the order the finder found them. The list is the controller's and is rebuilt on
 * every validation; a hatch that has been broken since is skipped until then.
 *
 * <p>Nothing here is gated by a face: the controller reaches its hatches from the inside, and
 * the faces gate what the world may do through them.
 */
public final class HatchItemView implements IItemHandler {
    private final List<HatchBlockEntity> hatches;

    public HatchItemView(List<HatchBlockEntity> hatches) {
        this.hatches = hatches;
    }

    private interface SlotCall<T> {
        T on(MachineItemHandler handler, int slot);
    }

    /** Finds the hatch a slot lands in and runs the call on it; {@code none} for a slot past the end. */
    private <T> T at(int slot, T none, SlotCall<T> call) {
        for (HatchBlockEntity hatch : hatches) {
            if (!hatch.isThere()) {
                continue;
            }
            MachineItemHandler items = hatch.items();
            int slots = items.getSlots();
            if (slot < slots) {
                return call.on(items, slot);
            }
            slot -= slots;
        }
        return none;
    }

    /** The slots of every hatch that is there, in the order of this view's own: what walks them all walks these. */
    private List<MachineItemHandler> handlers() {
        List<MachineItemHandler> handlers = new ArrayList<>(hatches.size());
        for (HatchBlockEntity hatch : hatches) {
            if (hatch.isThere()) {
                handlers.add(hatch.items());
            }
        }
        return handlers;
    }

    @Override
    public int getSlots() {
        int total = 0;
        for (MachineItemHandler items : handlers()) {
            total += items.getSlots();
        }
        return total;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return at(slot, ItemStack.EMPTY, IItemHandler::getStackInSlot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return at(slot, stack, (handler, local) -> handler.insertItem(local, stack, simulate));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return at(slot, ItemStack.EMPTY, (handler, local) -> handler.extractItem(local, amount, simulate));
    }

    @Override
    public int getSlotLimit(int slot) {
        return at(slot, 0, IItemHandler::getSlotLimit);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return at(slot, false, (handler, local) -> handler.isItemValid(local, stack));
    }

    /** Items held across every slot. */
    public int count() {
        int total = 0;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                total += items.getStackInSlot(slot).getCount();
            }
        }
        return total;
    }

    /** What every slot could hold, added up. */
    public long capacity() {
        long total = 0;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                total += items.getSlotLimit(slot);
            }
        }
        return total;
    }

    /** Whether any hatch's Filter lets this one in. */
    public boolean lets(ItemStack sample) {
        for (HatchBlockEntity hatch : hatches) {
            if (hatch.isThere() && hatch.lets(sample)) {
                return true;
            }
        }
        return false;
    }

    /** How many more of this could go in right now: empty slots and slots already holding the same. */
    public int roomFor(ItemStack sample) {
        long room = 0;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack held = items.getStackInSlot(slot);
                room += roomIn(items, slot, held, held.getCount(), sample);
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /** How much of a kind goes into a slot with this much of {@code held} in it; none where a Filter keeps it out. */
    private static int roomIn(MachineItemHandler items, int slot, ItemStack held, int count, ItemStack sample) {
        return !items.isItemValid(slot, sample) || !held.isEmpty() && !ItemStack.isSameItemSameComponents(held, sample)
                ? 0 : Math.max(0, items.limitFor(slot, sample) - count);
    }

    /** How many operations' results there is room for, {@code upTo} at most: for all they make together. */
    public int roomFor(List<ItemStack> results, int upTo) {
        int room = upTo;
        for (ItemStack result : results) {
            room = Math.min(room, roomFor(result) / Math.max(1, result.getCount()));
        }
        return results.size() < 2 ? room : Largest.thatFits(room, times -> fits(results, times));
    }

    /** Whether so many operations' results go in one after the other, laid the way {@link #lay} lays them. */
    private boolean fits(List<ItemStack> results, int times) {
        List<MachineItemHandler> handlers = handlers();
        int slots = getSlots();
        ItemStack[] kinds = new ItemStack[slots];
        int[] counts = new int[slots];
        for (int slot = 0; slot < slots; slot++) {
            kinds[slot] = getStackInSlot(slot);
            counts[slot] = kinds[slot].getCount();
        }
        for (ItemStack result : results) {
            long left = (long) result.getCount() * times;
            int at = 0;
            for (MachineItemHandler items : handlers) {
                for (int slot = 0; slot < items.getSlots() && left > 0; slot++) {
                    int put = (int) Math.min(left, roomIn(items, slot, kinds[at + slot], counts[at + slot], result));
                    if (put > 0) {
                        kinds[at + slot] = result;
                        counts[at + slot] += put;
                        left -= put;
                    }
                }
                at += items.getSlots();
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    /** Puts a stack in, the first slot that takes some of it first; what did not go in comes back. */
    public ItemStack lay(ItemStack stack) {
        ItemStack left = stack;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots() && !left.isEmpty(); slot++) {
                left = items.insertItem(slot, left, false);
            }
        }
        return left;
    }

    /** Takes up to {@code count} of whatever the ingredient accepts, across slots; how many came out. */
    public int take(Ingredient ingredient, int count) {
        return take(ingredient, count, stack -> {
        });
    }

    /** The same, handing every stack taken to {@code taken}: a lot that can be given back keeps its charge. */
    public int take(Ingredient ingredient, int count, java.util.function.Consumer<ItemStack> taken) {
        int total = 0;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots() && total < count; slot++) {
                ItemStack held = items.getStackInSlot(slot);
                if (held.isEmpty() || !ingredient.test(held)) {
                    continue;
                }
                ItemStack out = items.extractItem(slot, count - total, false);
                total += out.getCount();
                if (!out.isEmpty()) {
                    taken.accept(out);
                }
            }
        }
        return total;
    }

    /** The first slot holding something the test accepts, or -1. */
    public int find(Predicate<ItemStack> test) {
        int before = 0;
        for (MachineItemHandler items : handlers()) {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack held = items.getStackInSlot(slot);
                if (!held.isEmpty() && test.test(held)) {
                    return before + slot;
                }
            }
            before += items.getSlots();
        }
        return -1;
    }
}
