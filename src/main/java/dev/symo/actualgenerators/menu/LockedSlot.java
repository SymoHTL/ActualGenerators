package dev.symo.actualgenerators.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The slot of the player's an open window's own item is in: it stays put while the window is open.
 * The window itself has to refuse {@link #isSwappedAway}.
 */
class LockedSlot extends Slot {
    LockedSlot(Inventory inventory, int index, int x, int y) {
        super(inventory, index, x, y);
    }

    /** A number key over any other slot trades that one with the item's: of the two the game asks only the slot under the pointer. */
    static boolean isSwappedAway(ClickType click, int button, int hostSlot) {
        return click == ClickType.SWAP && button == hostSlot;
    }

    /** What is worn or in the other hand has no place in a window: its slot is there for the client to be told of it. */
    @Override
    public boolean isActive() {
        return getContainerSlot() < PlayerSlots.SHOWN;
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }
}
