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

import java.util.HashSet;
import java.util.Set;

/**
 * Two ways in that end in one store: the two halves of a double chest, a block that hands on what
 * another block offers, two doors of one storage system. A send between them moves nothing and would
 * go round for ever, for a fee, and what one of them says it takes is the other's room as well.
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
        if (from == to || SystemItems.areOne(from, to)) {
            return true;
        }
        if (from.getSlots() != to.getSlots() || slot >= to.getSlots()) {
            return false;
        }
        ItemStack held = from.getStackInSlot(slot);
        return !held.isEmpty() && held == to.getStackInSlot(slot);
    }

    /** Whether what is in the one is in the other, slot by slot: two sides of one block need not show the same slots. */
    static boolean showTheSame(IItemHandler one, IItemHandler other) {
        if (one == other || SystemItems.areOne(one, other)) {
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
        if (from == to || SystemFluids.areOne(from, to)) {
            return true;
        }
        Object held = from.getTanks() == to.getTanks() ? heldBy(from) : null;
        return held != null && held == heldBy(to);
    }

    static boolean areOne(ChemicalStore from, ChemicalStore to) {
        return from.handler() == to.handler() || SystemChemicals.areOne(from, to);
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
