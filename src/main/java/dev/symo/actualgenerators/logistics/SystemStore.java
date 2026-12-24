package dev.symo.actualgenerators.logistics;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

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

    /** @return how many of it went in */
    long insert(ItemStack item, long count, boolean simulate);

    /** @return how many of it came out */
    long extract(ItemStack item, long count, boolean simulate);

    /** How many of exactly this item could be taken out now. */
    long held(ItemStack item);

    /** @return how many millibuckets of it went in */
    long insert(FluidStack fluid, long amount, boolean simulate);

    /** @return how many millibuckets of it came out */
    long extract(FluidStack fluid, long amount, boolean simulate);

    /** How many millibuckets of exactly this fluid could be taken out now. */
    long held(FluidStack fluid);

    /** One of every item in it, up to {@link SystemStores#LISTED_FOR} ticks old; the same list until it is made anew. */
    List<ItemStack> items();

    /** One of every fluid in it, as {@link #items}. */
    List<FluidStack> fluids();
}
