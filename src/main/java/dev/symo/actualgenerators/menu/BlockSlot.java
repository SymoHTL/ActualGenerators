package dev.symo.actualgenerators.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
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
 *
 * <p>And a block's slot holds what the BLOCK says it holds, which is more than a stack in a fitted
 * machine and in every graded hatch. {@code SlotItemHandler} offers the handler one stack of the
 * item and calls the answer the slot's size, so a hand put sixty-four into a slot of 1,024 and no
 * more; with more than that
 * already in it the room came out NEGATIVE, and a click with one more of the item grew the stack on
 * the cursor past a stack. Here the slot takes by hand what the handler takes
 * ({@link #getMaxStackSize(ItemStack)}), gives a stack at a time ({@link #remove}), and the two
 * clicks of vanilla's that move a slot's whole stack whatever its size are answered in
 * {@link #clickedPastAStack}: a stack over ninety-nine in a player's inventory cannot be saved.
 * Gate {@code MachineFrameworkTests.everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime}.
 */
public class BlockSlot extends SlotItemHandler {
    public BlockSlot(IItemHandler handler, int index, int x, int y) {
        super(handler, index, x, y);
    }

    /**
     * Nothing else goes into a slot with more than a stack in it: vanilla turns a drag over one slot into a click and swaps
     * the two past {@link #clickedPastAStack}, and the pile on the cursor cannot be saved.
     */
    @Override
    public boolean mayPlace(ItemStack stack) {
        ItemStack held = getItem();
        return (held.getCount() <= held.getMaxStackSize() || ItemStack.isSameItemSameComponents(held, stack)) && super.mayPlace(stack);
    }

    /** Hands the stack, changed in place or not, back to the handler, so the block hears of it. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (getItemHandler() instanceof IItemHandlerModifiable handler) {
            handler.setStackInSlot(getSlotIndex(), getItem());
        }
    }

    /**
     * What the slot holds of this item when it is full: nothing more than it has of what it
     * refuses, so a shift-click's merge cannot top that up, and otherwise what the handler takes,
     * asked with as much as the handler says a slot holds. Never under what is in it, so the room
     * a click works out is never negative.
     */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        int held = getItem().getCount();
        return mayPlace(stack) ? Math.max(held, whatTheHandlerTakes(stack)) : held;
    }

    private int whatTheHandlerTakes(ItemStack stack) {
        IItemHandler handler = getItemHandler();
        int slot = getSlotIndex();
        ItemStack held = handler.getStackInSlot(slot);
        if (!held.isEmpty() && !ItemStack.isSameItemSameComponents(held, stack)) {
            // Another item: what the slot would take of it were it empty, which only a swap asks.
            return super.getMaxStackSize(stack);
        }
        int offered = Math.max(stack.getMaxStackSize(), handler.getSlotLimit(slot));
        int refused = handler.insertItem(slot, stack.copyWithCount(offered), true).getCount();
        return held.getCount() + offered - refused;
    }

    /**
     * The end of a menu's {@code quickMoveStack}: what is left goes back to the slot, and the answer says whether
     * anything moved.
     *
     * <p>Vanilla shift-clicks the same slot again for as long as it is told that something moved. A slot that takes an
     * item and has room for none of it (the upgrades of a kind the server config counts none of) made vanilla's
     * {@code moveItemStackTo} say so every time, and the server never came out of the click (found 2026-12-27 with the
     * config at its lowest). Gate: {@code MachineFrameworkTests.aShiftClickThatMovesNothingSaysSo}.
     */
    public static ItemStack movedByAShiftClick(Slot slot, ItemStack stack, ItemStack original) {
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** A hand takes a stack at a time, whatever the slot holds. */
    @Override
    public ItemStack remove(int amount) {
        return super.remove(Math.min(amount, getItem().getMaxStackSize()));
    }

    /**
     * Answers the two clicks that would carry more than a stack out of a block slot in one piece:
     * a number key or the off-hand key, which puts the slot's whole stack into the inventory, and
     * a click with another item on the cursor, which swaps the two. On a slot holding more than a
     * stack the key moves ONE stack into an empty hotbar or off-hand slot and does nothing when
     * that slot is taken, and the swap does nothing. A menu with block slots calls this first in
     * {@code clicked} and goes on to vanilla only when it says no.
     *
     * @return whether the click was dealt with here
     */
    public static boolean clickedPastAStack(AbstractContainerMenu menu, int slotId, int button, ClickType type,
                                            Player player) {
        if (slotId < 0 || slotId >= menu.slots.size() || !(menu.slots.get(slotId) instanceof BlockSlot slot)) {
            return false;
        }
        ItemStack held = slot.getItem();
        if (held.getCount() <= held.getMaxStackSize()) {
            return false;
        }
        if (type == ClickType.SWAP) {
            Inventory inventory = player.getInventory();
            boolean aKey = button >= 0 && button < Inventory.getSelectionSize() || button == Inventory.SLOT_OFFHAND;
            if (aKey && inventory.getItem(button).isEmpty() && slot.mayPickup(player)) {
                ItemStack taken = slot.remove(held.getMaxStackSize());
                inventory.setItem(button, taken);
                slot.onTake(player, taken);
            }
            return true;
        }
        if (type == ClickType.PICKUP) {
            ItemStack carried = menu.getCarried();
            return !carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, held);
        }
        return false;
    }
}
