package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.CountedItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A way into a store of ours, or the store itself. What a door shows depends on its Filter and on which way it
 * goes, and an empty store shows nothing at any of them: whoever has to know that two ways end in one store asks
 * them, and does not compare what they show.
 */
public interface StoreDoor {
    /** The store behind it, to be compared as the object it is; null while the door opens onto none. */
    @Nullable Object storeBehind();

    /** A door for items. */
    interface Items extends CountedItems.InForms, StoreDoor, Room<ItemStack> {
        /**
         * The slot a thing goes into: each kind has one of its own, and a new one or another form of it goes into the first empty one.
         * Whoever puts one in asks here, and not a store of three hundred kinds slot by slot.
         */
        int slotFor(ItemStack thing);

        /** The same door for the length of one send: it looks the store behind it up now, and not at every call. Never to be kept. */
        default Items opened() {
            return this;
        }
    }

    /** A door for fluids. */
    interface Fluids extends IFluidHandler, StoreDoor, Room<FluidStack> {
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
