package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.StoreDoor;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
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
 * another block offers, two doors of one storage system. What one of them says it takes is the other's
 * room as well, and what lies in the store where the receiving door would put it is left there: it would
 * go round for ever, for a fee ({@link OwnBlock}, for the pads on one block as well).
 *
 * <p>No block of another mod is known by name here. The two are one when they are the same object, or when they
 * show the very same stack, the object and not one like it, in the same slot: a chest makes a new view of
 * itself for everybody who asks, and all of them show the chest's own stacks. A store that shows copies of
 * what it holds, or holds nothing yet, is not found out that way, and is served as two. A store of ours tells
 * at every door which one it is ({@link StoreDoor}), empty or behind a Filter.
 */
final class OneStore {
    /** Slots looked through for one that holds something, before a store counts as empty. */
    private static final int MOST_SLOTS = 128;

    private OneStore() {
    }

    /** The store a way in names itself; null where it does not. */
    private static @Nullable Object toldBy(Object way) {
        return way instanceof WholeSystem whole ? whole.system().identity()
                : way instanceof ChemicalStore tanks ? tanks.handler()
                : way instanceof StoreDoor door ? door.storeBehind() : null;
    }

    /** What a way in goes by among others: the store it names, else itself. */
    static Object nameOf(Object way) {
        Object told = toldBy(way);
        return told == null ? way : told;
    }

    /** The same, where a store that names itself nowhere goes by the first thing it shows. */
    static Object nameByContents(IItemHandler way) {
        Object told = toldBy(way);
        ItemStack held = told == null ? heldBy(way) : null;
        return told != null ? told : held != null ? held : way;
    }

    /**
     * The store of ours a way in is a door of; null for everything else. Out of such a store and into itself nothing
     * is anywhere else afterwards, since all it holds lies in one room: no send and no push does that.
     */
    static @Nullable Object storeOf(@Nullable Object way) {
        return way instanceof StoreDoor door ? door.storeBehind() : null;
    }

    /** The way in itself where it is a door of such a store, and null for everything else: what comes out of it is held against it. */
    static <T> @Nullable T doorOf(@Nullable T way) {
        return storeOf(way) == null ? null : way;
    }

    /** Whether a pad is on a door of a store of ours, and what another one gives to ends in the same store. */
    static boolean leadIntoOneOfOurs(PadFace pad, PadFace receiver, TransferKind kind) {
        return switch (kind) {
            case ITEM -> doorOf(pad.targetItems()) instanceof IItemHandler own && receiver.targetItems() instanceof IItemHandler other && areOne(own, other);
            case FLUID -> doorOf(pad.targetFluids()) instanceof IFluidHandler own && receiver.targetFluids() instanceof IFluidHandler other && areOne(own, other);
            case ENERGY -> doorOf(pad.targetEnergy()) instanceof IEnergyStorage own && receiver.targetEnergy() instanceof IEnergyStorage other && areOne(own, other);
            default -> false;
        };
    }

    /**
     * What the names say of two ways in; null where they do not tell, and what they show has to. Two doors of ours say it all,
     * open or not; a door of ours and a block of another mod may still be one, where the block hands on what the door shows.
     */
    private static @Nullable Boolean byName(Object one, Object other) {
        if (one == other) {
            return true;
        }
        if (one instanceof StoreDoor != other instanceof StoreDoor) {
            return null;
        }
        Object name = toldBy(one);
        Object too = toldBy(other);
        return name == null && too == null ? null : name == too;
    }

    /** @param slot one of the slots of {@code from} that holds something */
    static boolean areOne(IItemHandler from, IItemHandler to, int slot) {
        Boolean named = byName(from, to);
        if (named != null) {
            return named;
        }
        if (from.getSlots() != to.getSlots() || slot >= to.getSlots()) {
            return false;
        }
        ItemStack held = from.getStackInSlot(slot);
        return !held.isEmpty() && held == to.getStackInSlot(slot);
    }

    /** The same for two stores nothing is taken out of: the first thing they show tells. */
    static boolean areOne(IItemHandler one, IItemHandler other) {
        Boolean named = byName(one, other);
        if (named != null) {
            return named;
        }
        ItemStack held = one.getSlots() == other.getSlots() ? heldBy(one) : null;
        return held != null && held == heldBy(other);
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

    /**
     * How a pad finds the fluid or chemical of the store it sends out of: how much of it is shown, and how much would come out.
     * A send into the same store has done something only when one of the two is less afterwards. What went out of a tank and into
     * the same one, or into another it can be taken out of just as well, would go round for ever.
     */
    record Level(long held, long given) {
        static Level of(IFluidHandler store, FluidStack fluid) {
            long held = PadChannel.amountOf(fluid, store);
            int most = LinkTransfer.clampToInt(Math.max(held, fluid.getAmount()));
            return new Level(held, store.drain(fluid.copyWithAmount(most), IFluidHandler.FluidAction.SIMULATE).getAmount());
        }

        static Level of(ChemicalStore store, ResourceLocation chemical) {
            long held = PadChannel.amountOf(chemical, store);
            return new Level(held, store.extract(chemical, Math.max(1, held), true));
        }

        boolean isBelow(Level before) {
            return held < before.held || given < before.given;
        }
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
        Boolean named = byName(from, to);
        if (named != null) {
            return named;
        }
        Object held = from.getTanks() == to.getTanks() ? heldBy(from) : null;
        return held != null && held == heldBy(to);
    }

    static boolean areOne(ChemicalStore from, ChemicalStore to) {
        return nameOf(from) == nameOf(to);
    }

    /** Surge Banks that touch are one store as well, each with a buffer of its own: out of one and into the next nothing is anywhere else. */
    static boolean areOne(IEnergyStorage from, IEnergyStorage to) {
        Object store = nameOf(from);
        Object other = nameOf(to);
        return store == other || store instanceof MachineEnergyStorage one && other instanceof MachineEnergyStorage another && one.isOnePoolWith(another);
    }

    /**
     * Two pads on one block. A machine's output goes back into its own input that way, and a pad may
     * send to the chest it is on. When its turn comes among receivers of the same priority is left
     * undefined.
     */
    static boolean areOnOneBlock(PadFace a, PadFace b) {
        // Asked for every receiver of a send: most stand too far apart, and that needs no new position to see.
        return a.level() == b.level() && a.hostPos().distManhattan(b.hostPos()) <= 2 && a.targetPos().equals(b.targetPos());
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
            return before(receiver, store, null);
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
            boolean anotherStore = stores.add(nameOf(store));
            return !(held == null || stores.add(held)) || !anotherPlace || !anotherStore;
        }
    }
}
