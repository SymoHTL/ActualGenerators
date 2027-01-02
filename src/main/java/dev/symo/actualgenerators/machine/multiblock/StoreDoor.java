package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.CountedItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

/**
 * A way into a store of ours, or the store itself. What a door shows depends on its Filter and on which way it
 * goes, and an empty store shows nothing at any of them: whoever has to know that two ways end in one store asks
 * them, and does not compare what they show.
 */
public interface StoreDoor {
    /** The store behind it, to be compared as the object it is; null while the door opens onto none. */
    @Nullable Object storeBehind();

    /** A door for items. */
    interface Items extends CountedItems.InForms, StoreDoor, Room<ItemStack>, Goods<ItemStack> {
        @Override
        default void eachKind(ObjLongConsumer<ItemStack> told) {
            Items door = opened();
            for (int slot = 0; slot < door.getSlots(); slot++) {
                ItemStack shown = door.getStackInSlot(slot);
                if (!shown.isEmpty()) {
                    told.accept(shown, door.listed(slot));
                }
            }
        }

        /**
         * How many a slot lists of what it shows to whoever wants only some things, in a long. Of a kind that is listed in several
         * forms each has what the larger ones have not counted: all slots together are what there is, and nothing is told twice.
         */
        long listed(int slot, Predicate<ItemStack> lets);

        default long listed(int slot) {
            return listed(slot, any -> true);
        }

        /** Takes out the form that {@link #getStackInSlot(int, Predicate)} shows: as many as the whole kind has, whatever the slot lists. */
        ItemStack extractItem(int slot, int amount, boolean simulate, Predicate<ItemStack> lets);

        /**
         * The slot a thing goes into: each kind has one of its own, and a new one or another form of it goes into the first empty one.
         * Whoever puts one in asks here, and not a store of three hundred kinds slot by slot.
         */
        int slotFor(ItemStack thing);

        /** The same door for the length of one send: it looks the store behind it up now, and not at every call. Never to be kept. */
        default Items opened() {
            return this;
        }

        /** The same for somebody with a Filter of his own: what comes out is what gets past that one too, in the form it asks for. */
        default Items opened(Predicate<ItemStack> lets) {
            return new FilteredDoor(opened(), lets);
        }
    }

    /** A door for fluids. */
    interface Fluids extends IFluidHandler, StoreDoor, Room<FluidStack>, Goods<FluidStack> {
        /** How much of a fluid there is, of those this door shows. */
        long held(FluidStack what);

        @Override
        default void eachKind(ObjLongConsumer<FluidStack> told) {
            for (int tank = 0; tank < getTanks(); tank++) {
                FluidStack shown = getFluidInTank(tank);
                if (!shown.isEmpty()) {
                    told.accept(shown, held(shown));
                }
            }
        }
    }

    /**
     * What a door gives out in the numbers there really are: a slot and a tank say no more than an int holds, and a slot gives
     * one stack at a time.
     */
    interface Goods<T> {
        /** Whether anything comes out here, whatever is in the store at the moment. */
        boolean gives();

        /**
         * Every kind the door shows, as its slot or tank shows it, and how much of it that slot stands for, in longs. The stack says as
         * much as an int holds: what somebody who adds up the slots misses is the difference.
         */
        void eachKind(ObjLongConsumer<T> told);

        /** Takes up to so much of a kind out, in any form that may pass, whichever the door shows; how much that is. */
        long take(T kind, long amount, boolean simulate);
    }

    /** What its slots and tanks do not say of a store. */
    interface Room<T> {
        /** Null while nothing goes in here at all. */
        @Nullable Trial<T> trial();

        /** Whether this door lets a thing in, whatever is in the store at the moment. */
        boolean isFor(T thing);

        /** How many of these things have a place in the store once it is empty. */
        int placesFor(List<T> things);
    }

    /**
     * The store as it would be after things that nobody has moved yet. All it holds shares one room, so what it
     * takes of one thing depends on what else is to go in, and a simulated insert knows nothing of that. Good
     * for as long as nothing is moved in earnest.
     */
    interface Trial<T> {
        /** Puts as much of a thing in as goes beside all that was put in before; how much that is. */
        int put(T thing, int amount);
    }
}
