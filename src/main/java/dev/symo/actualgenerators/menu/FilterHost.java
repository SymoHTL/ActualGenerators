package dev.symo.actualgenerators.menu;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** The window of a block with a Filter in it, which the Filter's own window was opened from: whatever is the block's to say is asked here. */
interface FilterHost {
    /** Whether the block still stands and is this player's to set. */
    boolean stillValid(Player player);

    /** Puts the Filter, written over, where it lay, as a hand does. */
    void writeFilter(IItemHandler filters, int slot, ItemStack written);

    /** Comes once a tick while the Filter is open: a block that owes somebody a word about it has the time to say it. */
    default void handOn() {
    }

    /** The Filter's window shuts: whatever is still owed is said now. */
    default void publishOwed() {
    }
}
