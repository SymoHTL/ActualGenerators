package dev.symo.actualgenerators.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.function.Consumer;

/** The player's own slots in a window of ours: three rows of nine and the hotbar under them, in this order in every one. */
final class PlayerSlots {
    /** Every slot of the player's can be used. */
    static final int NONE_LOCKED = -1;
    private static final int PITCH = 18;
    private static final int COLUMNS = Inventory.getSelectionSize();

    private PlayerSlots() {
    }

    /**
     * @param window the window's {@code addSlot}
     * @param locked the slot of what the window is open on, which stays where it is meanwhile
     */
    static void add(Consumer<Slot> window, Inventory inventory, int x, int y, int hotbarY, int locked) {
        for (int index = COLUMNS; index < Inventory.INVENTORY_SIZE; index++) {
            window.accept(slot(inventory, index, x + index % COLUMNS * PITCH, y + (index / COLUMNS - 1) * PITCH, locked));
        }
        for (int index = 0; index < COLUMNS; index++) {
            window.accept(slot(inventory, index, x + index * PITCH, hotbarY, locked));
        }
    }

    private static Slot slot(Inventory inventory, int index, int x, int y, int locked) {
        return index == locked ? new LockedSlot(inventory, index, x, y) : new Slot(inventory, index, x, y);
    }
}
