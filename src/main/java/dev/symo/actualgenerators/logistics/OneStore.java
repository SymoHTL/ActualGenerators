package dev.symo.actualgenerators.logistics;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

/**
 * Two ways in that end in one store: the two halves of a double chest, a block that hands on what
 * another block offers, two doors of one storage system. What one of them says it takes is the other's
 * room as well, and what lies in the store where the receiving door would put it is left there: it would
 * go round for ever, for a fee. A machine's output goes on into its own input, and a chest's stack to the
 * slots a filter names.
 *
 * <p>No block is known by name here. The two are one when they are the same object, or when they show
 * the very same stack, the object and not one like it, in the same slot: a chest makes a new view of
 * itself for everybody who asks, and all of them show the chest's own stacks. A store that shows copies of
 * what it holds, or holds nothing yet, is not found out that way, and is served as two.
 */
final class OneStore {
    /** Slots looked through for one that holds something, before a store counts as empty. */
    private static final int MOST_SLOTS = 128;

    private OneStore() {
    }

    /** @param slot one of the slots of {@code from} that holds something */
    static boolean areOne(IItemHandler from, IItemHandler to, int slot) {
        if (from == to) {
            return true;
        }
        if (from.getSlots() != to.getSlots() || slot >= to.getSlots()) {
            return false;
        }
        ItemStack held = from.getStackInSlot(slot);
        return !held.isEmpty() && held == to.getStackInSlot(slot);
    }

    /**
     * What a receiving pad has learnt of its block while another pad on that block sends to it. A thing whose own
     * slot takes it lies where it belongs. A machine's output slot does not take back what it gives, and the
     * thing goes on into the machine's input. A full slot takes nothing either way and does not say which of the two
     * it is, so one thing is moved out of it and the slot is asked again; a shelf gets it back at once.
     */
    static final class Shelves {
        private @Nullable IItemHandler store;
        private final BitSet known = new BitSet();

        /** Whether the receiver could name the slot for this thing at all: one its filter leaves out, or that is not for the thing, is no shelf. */
        static boolean mayBe(IItemHandler to, int slot, ItemStack thing, FilterRule taking) {
            return taking.slot(slot) && to.isItemValid(slot, thing);
        }

        boolean has(IItemHandler to, int slot, ItemStack thing) {
            if (store != to) {
                store = to;
                known.clear();
            }
            if (!known.get(slot) && takesOne(to, slot, thing)) {
                known.set(slot);
            }
            return known.get(slot);
        }

        /** After one thing went out of the full slot into another: puts it back if that slot is a shelf. */
        boolean takesBack(IItemHandler from, IItemHandler to, int slot, int landed, ItemStack thing) {
            if (!has(to, slot, thing) || !ItemStack.isSameItemSameComponents(from.extractItem(landed, 1, true), thing)) {
                return false;
            }
            return to.insertItem(slot, from.extractItem(landed, 1, false), false).isEmpty();
        }

        private static boolean takesOne(IItemHandler to, int slot, ItemStack thing) {
            return to.insertItem(slot, thing.copyWithCount(1), true).isEmpty();
        }
    }

    /**
     * Whether what a pad takes out of the few slots of an Interface would go into the very system that stocks them:
     * round for ever, for a fee.
     */
    static boolean isItsOwnSystem(PadChannel sender, Object store) {
        SystemStore into = store instanceof WholeSystem whole ? whole.system() : null;
        SystemStore of = into == null ? null : sender.system();
        return of != null && of.identity() == into.identity();
    }

    /** What a store of several tanks holds in each: the same before and after a send into itself, and the send did nothing. */
    static long[] amounts(IFluidHandler store) {
        long[] amounts = new long[store.getTanks()];
        for (int tank = 0; tank < amounts.length; tank++) {
            amounts[tank] = store.getFluidInTank(tank).getAmount();
        }
        return amounts;
    }

    static long[] amounts(ChemicalStore store) {
        long[] amounts = new long[store.tanks()];
        for (int tank = 0; tank < amounts.length; tank++) {
            amounts[tank] = store.amountIn(tank);
        }
        return amounts;
    }

    /** Whether what is in the one is in the other, slot by slot: two sides of one block need not show the same slots. */
    static boolean showTheSame(IItemHandler one, IItemHandler other) {
        if (one == other) {
            return true;
        }
        int slots = one.getSlots();
        if (slots != other.getSlots()) {
            return false;
        }
        for (int slot = 0; slot < slots; slot++) {
            if (!ItemStack.matches(one.getStackInSlot(slot), other.getStackInSlot(slot))) {
                return false;
            }
        }
        return true;
    }

    static boolean areOne(IFluidHandler from, IFluidHandler to) {
        if (from == to) {
            return true;
        }
        Object held = from.getTanks() == to.getTanks() ? heldBy(from) : null;
        return held != null && held == heldBy(to);
    }

    static boolean areOne(ChemicalStore from, ChemicalStore to) {
        return from.handler() == to.handler();
    }

    static boolean areOne(IEnergyStorage from, IEnergyStorage to) {
        return from == to;
    }

    /** The block a pad serves, told apart from the one at the same place in another dimension. */
    static GlobalPos placeOf(PadFace pad) {
        return GlobalPos.of(pad.level().dimension(), pad.targetPos());
    }

    /** The first stack a store shows, as the object it is; null for one that shows nothing. */
    static @Nullable ItemStack heldBy(IItemHandler store) {
        int slots = Math.min(store.getSlots(), MOST_SLOTS);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack held = store.getStackInSlot(slot);
            if (!held.isEmpty()) {
                return held;
            }
        }
        return null;
    }

    private static @Nullable FluidStack heldBy(IFluidHandler store) {
        int tanks = Math.min(store.getTanks(), MOST_SLOTS);
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack held = store.getFluidInTank(tank);
            if (!held.isEmpty()) {
                return held;
            }
        }
        return null;
    }

    /**
     * The stores a simulated push has an answer of already: nothing is put in between two simulated
     * calls, so asking one of them through a second pad would count the same room twice.
     */
    static final class Asked {
        private final Set<GlobalPos> places = new HashSet<>();
        private final ReferenceSet<Object> stores = new ReferenceOpenHashSet<>();

        boolean before(PadFace receiver, IItemHandler store) {
            return before(receiver, store, heldBy(store));
        }

        boolean before(PadFace receiver, IFluidHandler store) {
            return before(receiver, store, heldBy(store));
        }

        boolean before(PadFace receiver, ChemicalStore store) {
            return before(receiver, store.handler(), null);
        }

        boolean before(PadFace receiver, IEnergyStorage store) {
            return before(receiver, store, null);
        }

        private boolean before(PadFace receiver, Object store, @Nullable Object held) {
            SystemStore system = receiver.targetSystem();
            if (system != null) {
                return !stores.add(system.identity());
            }
            boolean anotherPlace = places.add(placeOf(receiver));
            boolean anotherStore = stores.add(store);
            return !(held == null || stores.add(held)) || !anotherPlace || !anotherStore;
        }
    }
}
