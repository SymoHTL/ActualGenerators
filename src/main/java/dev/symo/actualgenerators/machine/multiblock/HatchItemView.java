package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.MachineItemHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.items.IItemHandler;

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
            if (hatch.isRemoved()) {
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

    @Override
    public int getSlots() {
        int total = 0;
        for (HatchBlockEntity hatch : hatches) {
            if (!hatch.isRemoved()) {
                total += hatch.items().getSlots();
            }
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
        for (int slot = 0; slot < getSlots(); slot++) {
            total += getStackInSlot(slot).getCount();
        }
        return total;
    }

    /** What every slot could hold, added up. */
    public long capacity() {
        long total = 0;
        for (int slot = 0; slot < getSlots(); slot++) {
            total += getSlotLimit(slot);
        }
        return total;
    }

    /** Whether any hatch's Filter lets this one in. */
    public boolean lets(ItemStack sample) {
        for (HatchBlockEntity hatch : hatches) {
            if (!hatch.isRemoved() && hatch.lets(sample)) {
                return true;
            }
        }
        return false;
    }

    /** How many more of this could go in right now: empty slots and slots already holding the same. */
    public int roomFor(ItemStack sample) {
        long room = 0;
        for (int slot = 0; slot < getSlots(); slot++) {
            ItemStack held = getStackInSlot(slot);
            if (!isItemValid(slot, sample)) {
                // Its hatch has a Filter that keeps this one out.
                continue;
            }
            if (held.isEmpty()) {
                room += at(slot, 0, (handler, local) -> handler.limitFor(local, sample));
            } else if (ItemStack.isSameItemSameComponents(held, sample)) {
                room += Math.max(0, at(slot, 0, (handler, local) -> handler.limitFor(local, held)) - held.getCount());
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /** Takes up to {@code count} of whatever the ingredient accepts, across slots; how many came out. */
    public int take(Ingredient ingredient, int count) {
        return take(ingredient, count, stack -> {
        });
    }

    /** The same, handing every stack taken to {@code taken}: a lot that can be given back keeps its charge. */
    public int take(Ingredient ingredient, int count, java.util.function.Consumer<ItemStack> taken) {
        int total = 0;
        for (int slot = 0; slot < getSlots() && total < count; slot++) {
            ItemStack held = getStackInSlot(slot);
            if (held.isEmpty() || !ingredient.test(held)) {
                continue;
            }
            ItemStack out = extractItem(slot, count - total, false);
            total += out.getCount();
            if (!out.isEmpty()) {
                taken.accept(out);
            }
        }
        return total;
    }

    /** The first slot holding something the test accepts, or -1. */
    public int find(Predicate<ItemStack> test) {
        for (int slot = 0; slot < getSlots(); slot++) {
            ItemStack held = getStackInSlot(slot);
            if (!held.isEmpty() && test.test(held)) {
                return slot;
            }
        }
        return -1;
    }
}
