package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 */
public interface StackedBar {
    /** The first row of the picture the bar takes on a stack. */
    int TOP = 0;
    int HEIGHT = 2;
    /** The first row of the picture the game writes a stack's number in. */
    int NUMBER_TOP = 9;
    /** The item property the model reads: 1 for a stack, 0 for one alone. */
    ResourceLocation STACKED = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "stacked");

    /** Whether the bar stands at the foot, where the game draws it: what {@code isBarVisible} answers. */
    static boolean atTheFoot(ItemStack stack) {
        return stack.getCount() == 1;
    }

    /** What {@link #STACKED} reads of a stack. */
    static int stacked(ItemStack stack) {
        return atTheFoot(stack) ? 0 : 1;
    }

    /** A picture of {@code count} of an item, for a window that writes the number itself. */
    static ItemStack picture(ItemStack one, long count) {
        return count > 1 && one.getItem() instanceof StackedBar ? one.copyWithCount(2) : one;
    }
}
