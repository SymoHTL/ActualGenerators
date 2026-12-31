package dev.symo.actualgenerators.machine;

import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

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

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<Class<?>> BROKE_ITS_WORD = ConcurrentHashMap.newKeySet();

    private Movers() {
    }

    /** Everything extractable from {@code from} that {@code to} accepts. */
    public static boolean pushItems(IItemHandler from, IItemHandler to) {
        boolean moved = false;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            for (int ask = 0; ask < ASKS_PER_SLOT && slot < from.getSlots(); ask++) {
                ItemStack extractable = from.extractItem(slot, Integer.MAX_VALUE, true);
                if (extractable.isEmpty()) {
                    break;
                }
                ItemStack leftover = give(to, extractable);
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

    /** As much of a fluid as another tank takes, in one fill; what it left comes back, a stack of our own. */
    public static FluidStack give(IFluidHandler to, FluidStack fluid) {
        int took = to.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
        return fluid.copyWithAmount(fluid.getAmount() - Math.clamp(took, 0, fluid.getAmount()));
    }

    /** As much FE as another storage takes, in one call: how much that was, never more than was offered. */
    public static int give(IEnergyStorage to, int offered) {
        return Math.clamp(to.receiveEnergy(offered, false), 0, offered);
    }

    /** Up to so much FE out of another storage, in one call; what it gives beyond that goes back into it. */
    public static int draw(IEnergyStorage from, int want) {
        int drawn = from.extractEnergy(want, false);
        handBack(from, drawn - want, from);
        return Math.clamp(drawn, 0, want);
    }

    /**
     * FE that found no room goes back into the storage it came out of, in one call. What that takes not either is gone, as a fluid is.
     *
     * @param store the one that did not do what it had said
     * @return how much is gone
     */
    public static int handBack(IEnergyStorage from, int over, Object store) {
        if (over <= 0) {
            return 0;
        }
        int gone = over - give(from, over);
        if (gone > 0) {
            lost(gone, "FE", store);
        }
        return gone;
    }

    /**
     * Everything extractable from {@code from} that {@code into} has room for, the room checked first; {@code floor} as for
     * {@link #pullSlot}.
     */
    public static boolean pullItems(IItemHandler into, IItemHandler from, Consumer<ItemStack> floor) {
        boolean moved = false;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            moved |= pullSlot(from, slot, Long.MAX_VALUE, (stack, simulate) -> ItemHandlerHelper.insertItem(into, stack, simulate), floor) > 0;
        }
        return moved;
    }

    /** Where what a slot gives is laid: what did not go in comes back. */
    public interface Into {
        ItemStack lay(ItemStack stack, boolean simulate);
    }

    /**
     * Up to {@code want} items out of one slot of another inventory, the room for them asked first and the
     * slot asked again while all it gave went in ({@link #ASKS_PER_SLOT}). Another mod's slot may
     * give more than the amount requested: what did not go in after all goes back, and what that block
     * does not take back lies on the {@code floor}. And its places may be a list, the last of them gone with what
     * lay in it: none is asked for twice without a look at how many there are. What moved up into the place is
     * offered to {@code into} like the first, which has to know what it may take. How many it moved.
     */
    public static long pullSlot(IItemHandler from, int slot, long want, Into into, Consumer<ItemStack> floor) {
        long moved = 0;
        for (int ask = 0; ask < ASKS_PER_SLOT && moved < want && slot < from.getSlots(); ask++) {
            ItemStack offered = from.extractItem(slot, offerable(want - moved), true);
            int room = offered.isEmpty() ? 0 : offered.getCount() - into.lay(offered, true).getCount();
            ItemStack taken = room <= 0 ? ItemStack.EMPTY : from.extractItem(slot, room, false);
            if (taken.isEmpty()) {
                break;
            }
            int got = taken.getCount();
            ItemStack rest = into.lay(taken, false);
            ItemStack back = rest.isEmpty() ? ItemStack.EMPTY : give(from, rest);
            if (!back.isEmpty()) {
                floor.accept(back);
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
                taken = give(to, accepted);
                from.extractEnergy(taken, false);
            } else {
                taken = draw(from, accepted);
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
     *
     * @param push whether {@code from} is ours
     */
    public static boolean moveFluid(IFluidHandler from, IFluidHandler to, boolean push) {
        // Whole tanks a pass; a fluid rate config when someone wants a slow hatch.
        if (moveFluid(from, to, from.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE), push)) {
            return true;
        }
        int tanks = from.getTanks();
        for (int tank = 0; tanks > 1 && tank < Math.min(tanks, from.getTanks()); tank++) {
            FluidStack held = from.getFluidInTank(tank);
            if (!held.isEmpty() && moveFluid(from, to, from.drain(held.copy(), IFluidHandler.FluidAction.SIMULATE), push)) {
                return true;
            }
        }
        return false;
    }

    /** Theirs acts first and ours by what it did, as FE does. */
    private static boolean moveFluid(IFluidHandler from, IFluidHandler to, FluidStack offered, boolean push) {
        if (offered.isEmpty()) {
            return false;
        }
        if (push) {
            int took = offered.getAmount() - give(to, offered).getAmount();
            if (took > 0) {
                from.drain(offered.copyWithAmount(took), IFluidHandler.FluidAction.EXECUTE);
            }
            return took > 0;
        }
        int room = Math.min(to.fill(offered.copy(), IFluidHandler.FluidAction.SIMULATE), offered.getAmount());
        FluidStack taken = room <= 0 ? FluidStack.EMPTY : from.drain(offered.copyWithAmount(room), IFluidHandler.FluidAction.EXECUTE);
        if (taken.isEmpty()) {
            return false;
        }
        FluidStack rest = give(to, taken);
        if (!rest.isEmpty()) {
            lost(give(from, rest).getAmount(), BuiltInRegistries.FLUID.getKey(rest.getFluid()), from);
        }
        return rest.getAmount() < taken.getAmount();
    }

    /**
     * What neither end of a move would hold and no floor can: said in the log, the first time for each kind of store
     * that gave more than the amount requested, or refused what it had promised to take.
     */
    public static void lost(long amount, ResourceLocation what, Object store) {
        if (amount > 0) {
            lost(amount, "mB of " + what, store);
        }
    }

    private static void lost(long amount, String what, Object store) {
        if (BROKE_ITS_WORD.add(store.getClass())) {
            LOGGER.warn("{} {} are gone: a store did not do what it had said ({}), and the store they came out of took them not back. "
                    + "Said once for that kind of store", amount, what, store.getClass().getName());
        }
    }

    /** A budget as the capability can express it: one transfer call is int-bound whatever we hold. */
    public static int offerable(long amount) {
        return (int) Math.clamp(amount, 0, Integer.MAX_VALUE);
    }
}
