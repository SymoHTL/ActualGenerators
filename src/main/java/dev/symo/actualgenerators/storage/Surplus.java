package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What a store destroys of what comes in, as its Void Add-on is set: of a kind it has, and never of what lies in it.
 *
 * @param by   the add-on, for its Filter and which of the two it does
 * @param keep how many of a kind stay, in the form people work with, or mB; only for one that works above a number
 */
record Surplus(StoreAddOnBlockEntity by, long keep) {
    boolean lets(ItemStack stack) {
        return by.lets(stack);
    }

    boolean lets(FluidStack fluid) {
        return by.lets(fluid);
    }

    /**
     * How many of what is offered go in where there is room: all of them, or what is missing to the number that stays.
     *
     * @param held how many of its smallest form there are, {@code main} how many of those the number counts as one, and
     *             {@code each} how many one of what is offered is
     */
    int wants(long held, long main, long each, int offered) {
        if (!by.isAbove()) {
            return offered;
        }
        long missing = Math.max(0, LongMath.saturatedMultiply(keep, main) - held);
        return (int) Math.min(offered, Math.ceilDiv(missing, each));
    }

    /** How many of the rest are destroyed: all of them, but none as long as there are fewer than are to stay. */
    int destroys(int offered, int wanted, int stored) {
        return by.isAbove() && stored < wanted ? 0 : offered - stored;
    }

    /** Whether whatever more comes in of this kind is taken, room or not. */
    boolean takesAll(long held, long main) {
        return !by.isAbove() || held >= LongMath.saturatedMultiply(keep, main);
    }
}
