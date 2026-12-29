package dev.symo.actualgenerators.item;

import net.minecraft.world.item.ItemStack;

/**
 * An item that stacks and has a bar. The game draws every item's bar at its foot, over the lower half of a
 * stack's number, which makes the number hard to read. One alone keeps its bar where every item has it; a
 * stack has the same bar right above its number, drawn by {@code client/StackBar} in every slot of every
 * window. The number is white, so nothing but glass is bright in the rows it stands in.
 */
public interface StackedBar {
    /** The first row of the picture the bar takes on a stack, a little below the top edge. */
    int TOP = 6;
    int HEIGHT = 2;
    /** The first row of the picture the game writes a stack's number in. */
    int NUMBER_TOP = 9;
    /** How far before the window it is drawn: an item's picture is 150 before it, a stack's number 200. */
    int BEFORE_THE_ITEM = 200;

    /** Whether the bar stands at the foot, where the game draws it: what {@code isBarVisible} answers. */
    static boolean atTheFoot(ItemStack stack) {
        return stack.getCount() == 1;
    }

    /** What a window that writes the number itself hands the game for {@code count} of an item, so the bar stands where that number is not. */
    static ItemStack pile(ItemStack one, long count) {
        return count > 1 && one.getItem() instanceof StackedBar ? one.copyWithCount(2) : one;
    }
}
