package dev.symo.actualgenerators.logistics;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;


/**
 * The whole storage of another mod's network, reached through a block that is a way into it: an
 * ME system or a Refined Storage network behind an Interface of theirs ({@link SystemStores}). A pad on such a
 * block works on the system itself and not on the block's few slots, and the system decides by its own
 * rules where a thing goes, what it refuses and what that costs it ({@code design/pads-many-machines.md}, 4).
 *
 * <p>A system that is off, or whose way in has no channel, takes nothing, gives nothing and holds nothing.
 * Nothing handed in is kept or changed, and nothing handed out may be.
 */
public interface SystemStore {
    /** The system itself: the same object for every way into it. */
    Object identity();

    /** Whether it takes and gives anything at the moment: not while it has no power, or its Interface no channel. */
    boolean on();

    /** @return how many of it went in */
    long insert(ItemStack item, long count, boolean simulate);

    /** @return how many of it came out */
    long extract(ItemStack item, long count, boolean simulate);

    /**
     * How many of exactly this item are in it: what Keep, a stock and a blocking pusher count. Not all of them need
     * come out, from a storage that only takes in or without the power for it: {@link #extract} says what would.
     */
    long held(ItemStack item);

    /** @return how many millibuckets of it went in */
    long insert(FluidStack fluid, long amount, boolean simulate);

    /** @return how many millibuckets of it came out */
    long extract(FluidStack fluid, long amount, boolean simulate);

    /** How many millibuckets of exactly this fluid are in it, as {@link #held(ItemStack)}. */
    long held(FluidStack fluid);

    /**
     * Whether chemicals are kept in it like items and fluids. Neither mod does so itself; an ME system does with an add-on
     * that taught it to. One that does not is no way in for a chemical, and its block's own tanks are.
     */
    default boolean keepsChemicals() {
        return false;
    }

    /** @return how many millibuckets of it went in */
    default long insertChemical(ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }

    /** @return how many millibuckets of it came out */
    default long extractChemical(ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }

    /** How many millibuckets of this chemical are in it, as {@link #held(ItemStack)}. */
    default long heldOfChemical(ResourceLocation chemical) {
        return 0;
    }

    /** All that is in it, up to {@link SystemStores#LISTED_FOR} ticks old; the same object until it is made anew. */
    SystemStores.Listing listed();
}
