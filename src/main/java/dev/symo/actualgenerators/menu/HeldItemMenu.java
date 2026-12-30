package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.WornCurios;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * The window of something the player carries, with slots that are kept on the stack itself.
 *
 * <p>The item goes on working while its window is open, so what is in its slots can change under the
 * window: every way in reads them from the item first ({@link ItemContents#refreshFromItem}).
 */
public abstract class HeldItemMenu extends AbstractContainerMenu {
    /** From here down a place in the slots of Curios ({@link WornCurios}), where the numbers of the inventory's slots end. */
    private static final int WORN = PlayerSlots.NONE_LOCKED - 1;

    protected final Inventory playerInventory;
    /** Where the item sits in the player's inventory, or {@link #worn}; the stack itself is fetched on demand. */
    protected final int hostSlot;
    protected final ItemContents contents;
    /** What the window was opened on; anything else in that slot closes it. */
    private final Predicate<ItemStack> isHost;
    private int ownSlots;

    protected HeldItemMenu(MenuType<?> type, int containerId, Inventory playerInventory, int hostSlot, int slots, Predicate<ItemStack> isHost) {
        super(type, containerId);
        this.playerInventory = playerInventory;
        this.hostSlot = hostSlot;
        this.isHost = isHost;
        this.contents = new ItemContents(this::host, slots);
    }

    /** The host slot of what is worn in this place of {@link WornCurios}. */
    public static int worn(int place) {
        return WORN - place;
    }

    /** After the item's own slots: whatever is there by now is the item's. */
    protected final void addPlayerSlots(int x, int y, int hotbarY) {
        ownSlots = slots.size();
        PlayerSlots.add(this::addSlot, playerInventory, x, y, hotbarY, hostSlot);
    }

    /** The item this window is open on, read back from the inventory each time it is needed; empty once it is gone. */
    protected final ItemStack host() {
        ItemStack stack = hostSlot <= WORN ? WornCurios.at(playerInventory.player, WORN - hostSlot) : playerInventory.getItem(hostSlot);
        return isHost.test(stack) ? stack : ItemStack.EMPTY;
    }

    /** How many of the slots are the item's own; the rest are the player's. */
    public final int ownSlots() {
        return ownSlots;
    }

    @Override
    public boolean stillValid(Player player) {
        return !host().isEmpty();
    }

    /** {@link #clicked} and {@link #removed} read the item again too: the pass comes after this. */
    @Override
    public void broadcastChanges() {
        contents.refreshFromItem();
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        contents.refreshFromItem();
        super.removed(player);
        contents.writeToItem();
    }

    /** Every click (a shift-click comes through here too) starts from what is on the item now. */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (LockedSlot.isSwappedAway(clickType, button, hostSlot)) {
            return;
        }
        contents.refreshFromItem();
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!(index < ownSlots ? moveItemStackTo(stack, ownSlots, ownSlots + PlayerSlots.SHOWN, true) : moveItemStackTo(stack, 0, ownSlots, false))) {
            return ItemStack.EMPTY;
        }
        return BlockSlot.movedByAShiftClick(slot, stack, original);
    }
}
