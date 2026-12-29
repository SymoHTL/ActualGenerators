package dev.symo.actualgenerators.item;

import net.minecraft.world.item.ItemStack;

/**
 */
public interface StackedBar {
    /** The first row of the picture the bar takes on a stack. */
    int TOP = 0;
    int HEIGHT = 2;
    /** The first row of the picture the game writes a stack's number in. */
    int NUMBER_TOP = 9;

    /** Whether the bar stands at the foot, where the game draws it: what {@code isBarVisible} answers. */
    static boolean atTheFoot(ItemStack stack) {
        return stack.getCount() == 1;
    }

    /** What a window that writes the number itself hands the game for {@code count} of an item, so the bar stands where that number is not. */
    static ItemStack pile(ItemStack one, long count) {
        return count > 1 && one.getItem() instanceof StackedBar ? one.copyWithCount(2) : one;
    }
}
