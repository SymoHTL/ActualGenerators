package dev.symo.actualgenerators.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.function.Consumer;

/**
 * The player's own slots in a window of ours: three rows of nine and the hotbar under them, in this order in every one.
 *
 * <p>A window opened on an item of the player's has five more, which nobody sees or reaches: what is worn and what is in the
 * other hand. While a window is open the server tells a client of that window's slots and of nothing else the player has, so
 * without them a press that changed a worn piece was not seen before the window was shut.
 */
final class PlayerSlots {
    /** Every slot of the player's can be used. */
    static final int NONE_LOCKED = -1;
    /** How many of them are shown. They come first. */
    static final int SHOWN = Inventory.INVENTORY_SIZE;
    private static final int PITCH = 18;
    private static final int COLUMNS = Inventory.getSelectionSize();

    private PlayerSlots() {
    }

    /**
     * @param window the window's {@code addSlot}
     * @param locked the slot of what the window is open on, which stays where it is meanwhile, or {@link #NONE_LOCKED}
     */
    static void add(Consumer<Slot> window, Inventory inventory, int x, int y, int hotbarY, int locked) {
        for (int index = COLUMNS; index < Inventory.INVENTORY_SIZE; index++) {
            window.accept(slot(inventory, index, x + index % COLUMNS * PITCH, y + (index / COLUMNS - 1) * PITCH, locked));
        }
        for (int index = 0; index < COLUMNS; index++) {
            window.accept(slot(inventory, index, x + index * PITCH, hotbarY, locked));
        }
        for (int index = SHOWN; locked != NONE_LOCKED && index <= Inventory.SLOT_OFFHAND; index++) {
            window.accept(new LockedSlot(inventory, index, 0, 0));
        }
    }

    private static Slot slot(Inventory inventory, int index, int x, int y, int locked) {
        return index == locked ? new LockedSlot(inventory, index, x, y) : new Slot(inventory, index, x, y);
    }
}
