package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.FilterContents;

/**
 * How far in front of the window its things stand. The game draws an item far off the ground it
 * is drawn on, and whatever comes after it lower down is hidden by it, however late it is drawn,
 * as the tag icon was below the item icon in the filter preview. A window lifts
 * by these and by no number of its own.
 */
public final class Layers {
    /** Where {@code GuiGraphics.renderItem} puts an item by itself. */
    public static final float ITEM = 150.0F;
    /** How far a block's picture reaches out of that, to either side: it is drawn 16 long and seen from a corner. */
    public static final float ITEM_REACH = 16.0F;
    /** What a flat item's own small picture is lifted by, over what an item stands at already: before the item and behind its number. */
    public static final float ON_PICTURE = 25.0F;
    /** What lies on an item: its number, the sign of what stands for many, a cross, the arrow of a side. */
    public static final float ON_ITEM = 200.0F;
    /** The light under the mouse, over the item and its number. */
    public static final float LIGHT = 250.0F;
    /** What the game lifts a window's slots by: the item in one stands at 250, its number at 300. */
    public static final float SLOT = 100.0F;
    /** What lies on the item in a slot and is drawn after all of the slots. */
    public static final float ON_SLOT = SLOT + ON_ITEM;
    /**
     * What lies over a window, slots and all, and under the tooltips at 400: a popover, a list. Over every shadowed word
     * too: a shadow puts its text 0.03 above the ground it sits on, which is how the ramp's percentage once showed
     * through the resize popover.
     */
    public static final float OVERLAY = 300.0F;

    /** A text that is there for a moment, over all of a window, its tooltips too: where the game puts its toasts. */
    public static final float MESSAGE = 800.0F;

    private Layers() {
    }

    /** How far an entry's picture is lifted to stand where an item does: an item does by itself, a fluid and a chemical lie flat. */
    public static float lift(FilterContents.Entry entry) {
        return isItem(entry) ? 0 : ITEM;
    }

    /** Whether the entry's picture is an item's, as {@code Chrome.drawEntry} chooses it. */
    public static boolean isItem(FilterContents.Entry entry) {
        return !entry.isFluid() && !entry.isChemical() && !entry.item().isEmpty();
    }
}
