package dev.symo.actualgenerators.machine;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Moving things between two handlers, the way every machine face and every hatch does it.
 *
 * <p>Items go slot by slot and whole, a slot asked again for as long as the other side took all
 * it gave; energy goes in one capped call per tick the pass covers,
 * because every {@code receiveEnergy} is capped at the receiver's own per-tick rate and a single
 * call carrying ten ticks' worth moves a tenth of it; fluid goes in one go, as much as the
 * destination takes of what the source gives.
 */
public final class Movers {
    /**
     * How often one slot is asked in one pass. Most handlers hand out a stack a call, so a drawer
     * or a stack-upgraded chest gave 64 items a pass and the largest Electric Blast Furnace ran
     * lots of 44 where it takes 1,575 ({@code OwnPassTests}). A slot is asked again while the
     * other side took all it gave; the bound is for the item a stack of one: 256 asks are 16,384
     * items of a 64-stack, nine passes' worth of what the hungriest hatch eats, and 25 a tick of
     * a stack of one. One side of every call is ours and finite, so the loop ends without it too.
     */
    public static final int ASKS_PER_SLOT = 256;

    private Movers() {
    }

    /** Everything extractable from {@code from} that {@code to} accepts. */
    public static boolean pushItems(IItemHandler from, IItemHandler to) {
        boolean moved = false;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            for (int ask = 0; ask < ASKS_PER_SLOT; ask++) {
                ItemStack extractable = from.extractItem(slot, Integer.MAX_VALUE, true);
                if (extractable.isEmpty()) {
                    break;
                }
                ItemStack leftover = ItemHandlerHelper.insertItem(to, extractable, false);
                int count = extractable.getCount() - leftover.getCount();
                if (count <= 0) {
                    break;
                }
                from.extractItem(slot, count, false);
                moved = true;
                if (!leftover.isEmpty()) {
                    // The other side left some of it; asking the slot again would only offer it again.
                    break;
                }
            }
        }
        return moved;
    }

    /**
     * As much of a stack as another inventory takes, in one insert; what it left comes back, a stack of our own and never more
     * than was offered, whatever that inventory says.
     */
    public static ItemStack give(IItemHandler to, ItemStack stack) {
        int left = ItemHandlerHelper.insertItem(to, stack.copy(), false).getCount();
        return stack.copyWithCount(Math.clamp(left, 0, stack.getCount()));
    }

    /**
     * How many of a stack another inventory may be counted on for: the most any ONE slot says it takes. Not added up, as nothing
     * is put in between two simulated answers, and a store that answers for the whole of itself on every slot has that room once.
     */
    public static int promised(IItemHandler to, ItemStack stack) {
        int most = 0;
        for (int slot = 0; slot < to.getSlots() && most < stack.getCount(); slot++) {
            most = Math.max(most, stack.getCount() - to.insertItem(slot, stack.copy(), true).getCount());
        }
        return Math.min(most, stack.getCount());
    }

    /** As much of a fluid as another tank takes, in one fill; what it left comes back. */
    public static FluidStack give(IFluidHandler to, FluidStack fluid) {
        int took = to.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
        return fluid.copyWithAmount(fluid.getAmount() - Math.clamp(took, 0, fluid.getAmount()));
    }

    /** Everything extractable from {@code from} that {@code into} has room for, the room checked first. */
    public static boolean pullItems(IItemHandler into, IItemHandler from) {
        boolean moved = false;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            moved |= pullSlot(from, slot, Long.MAX_VALUE, (stack, simulate) -> ItemHandlerHelper.insertItem(into, stack, simulate)) > 0;
        }
        return moved;
    }

    /** Where what a slot gives is laid: what did not go in comes back. */
    public interface Into {
        ItemStack lay(ItemStack stack, boolean simulate);
    }

    /**
     */
    public static long pullSlot(IItemHandler from, int slot, long want, Into into) {
        long moved = 0;
        for (int ask = 0; ask < ASKS_PER_SLOT && moved < want; ask++) {
            ItemStack offered = from.extractItem(slot, offerable(want - moved), true);
            int room = offered.isEmpty() ? 0 : offered.getCount() - into.lay(offered, true).getCount();
            ItemStack taken = room <= 0 ? ItemStack.EMPTY : from.extractItem(slot, room, false);
            if (taken.isEmpty()) {
                break;
            }
            int got = taken.getCount();
            ItemStack rest = into.lay(taken, false);
            if (!rest.isEmpty()) {
                ItemHandlerHelper.insertItem(from, rest, false);
            }
            moved += got - rest.getCount();
            if (room < offered.getCount() || got < room || !rest.isEmpty()) {
                break;
            }
        }
        return moved;
    }

    /** Whether no slot holds anything. */
    public static boolean isEmpty(IItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (!handler.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Whether some slot could take more of what it holds, or anything at all. */
    public static boolean hasRoom(IItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack held = handler.getStackInSlot(slot);
            if (held.isEmpty() || held.getCount() < handler.getSlotLimit(slot)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Up to {@code rate} FE a tick out of one storage into another through one door, one capped
     * call per tick covered, or one call for a door served every tick ({@link PerTickDoors}).
     *
     * @param push whether {@code from} is ours: the side that stopping marks a door as served
     *             every tick is the other one
     */
    public static long moveEnergy(IEnergyStorage from, IEnergyStorage to, int rate, int ticks,
                                  PerTickDoors doors, Direction side, boolean push) {
        int calls = doors.calls(side, push, ticks);
        long remaining = (long) rate * calls;
        long moved = 0;
        boolean stopped = false;
        for (int call = 0; call < calls && remaining > 0; call++) {
            int offer = from.extractEnergy(offerable(remaining), true);
            int accepted = offer <= 0 ? 0 : to.receiveEnergy(offer, true);
            if (accepted <= 0) {
                // Theirs stopped while ours could go on: theirs refused what ours offered, or
                // gave nothing where ours had room.
                stopped = push ? offer > 0 : offer <= 0 && to.receiveEnergy(1, true) > 0;
                break;
            }
            // Theirs acts first and ours by what it did: another mod's storage may take or give
            // less than it said a moment ago, and that must neither vanish nor appear.
            int taken;
            if (push) {
                taken = Math.clamp(to.receiveEnergy(accepted, false), 0, accepted);
                from.extractEnergy(taken, false);
            } else {
                taken = from.extractEnergy(accepted, false);
                to.receiveEnergy(taken, false);
            }
            if (taken <= 0) {
                stopped = true;
                break;
            }
            moved += taken;
            remaining -= taken;
        }
        doors.after(side, push, moved, stopped);
        return moved;
    }

    /**
     * As much as {@code to} takes of what {@code from} gives, in one go. A tank that holds several
     * fluids offers its first one, and one that nobody takes would keep all the others in: each is
     * offered in turn, and the first that goes is the pass's.
     */
    public static boolean moveFluid(IFluidHandler from, IFluidHandler to) {
        // Whole tanks a pass; a fluid rate config when someone wants a slow hatch.
        if (!FluidUtil.tryFluidTransfer(to, from, Integer.MAX_VALUE, true).isEmpty()) {
            return true;
        }
        int tanks = from.getTanks();
        for (int tank = 0; tanks > 1 && tank < tanks; tank++) {
            FluidStack held = from.getFluidInTank(tank);
            if (!held.isEmpty() && !FluidUtil.tryFluidTransfer(to, from, held.copy(), true).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** A budget as the capability can express it: one transfer call is int-bound whatever we hold. */
    public static int offerable(long amount) {
        return (int) Math.clamp(amount, 0, Integer.MAX_VALUE);
    }
}
