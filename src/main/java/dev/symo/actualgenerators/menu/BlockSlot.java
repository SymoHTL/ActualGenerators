package dev.symo.actualgenerators.menu;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A window's slot over a block's own items, which tells the block whenever a click changed them.
 *
 * <p>Vanilla's shift-click ({@code AbstractContainerMenu.moveItemStackTo}) changes a slot's stack
 * in place: it shrinks the stack it moves out of and grows the one it merges into, and then calls
 * {@code Slot.setChanged()}. A plain {@code SlotItemHandler} passes that call to nobody, so the
 * handler's {@code onContentsChanged} never ran: the block was not marked, its chunk was not saved
 * with the change, and a partial shift-click out of a machine came back on the next load while the
 * player kept the items (found by reading, 2026-12-09; gate
 * {@code MachineFrameworkTests.everyWindowTellsItsBlockWhatAShiftClickMoved}). Here
 * {@link #setChanged()} hands the stack back to the handler, which notices it.
 *
 * <p>The same move merges into any slot that already holds the item and asks {@code mayPlace} only
 * of empty ones, so an output slot holding dust took dust out of the inventory. A slot that refuses
 * the item offers no room for it ({@link #getMaxStackSize(ItemStack)}).
 */
public class BlockSlot extends SlotItemHandler {
    public BlockSlot(IItemHandler handler, int index, int x, int y) {
        super(handler, index, x, y);
    }

    /** Hands the stack, changed in place or not, back to the handler, so the block hears of it. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (getItemHandler() instanceof IItemHandlerModifiable handler) {
            handler.setStackInSlot(getSlotIndex(), getItem());
        }
    }

    /** No room for what the slot refuses, so a shift-click's merge cannot top it up. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        return mayPlace(stack) ? super.getMaxStackSize(stack) : getItem().getCount();
    }
}
