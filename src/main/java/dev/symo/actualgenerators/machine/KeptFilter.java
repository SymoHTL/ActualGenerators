package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.PadAction;
import net.minecraft.world.item.ItemStack;

/**
 * The slot of a machine for a second Filter, which says what of its drops it keeps. What that turns down is destroyed: the one way to lose
 * an item that is wanted here, and none is lost while the slot is empty or the Filter in it blank. Experience is no item and never asked
 * about. Gate: {@code KeptFilterTests}.
 *
 * <p>The entries for In count, as for everything a machine takes in.
 */
public final class KeptFilter extends OneFilter {
    private final MachineBlockEntity machine;

    /** @param machine told when another Filter lies in the slot, or the one in it says something else */
    KeptFilter(MachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override
    protected void onContentsChanged(int slot) {
        machine.keptFilterChanged();
    }

    /** Whether it sorts anything: an empty slot and a blank Filter keep all there is. */
    public boolean sorts() {
        return !FilterItem.contents(getStackInSlot(0)).isBlank();
    }

    /** Asked about the stack and not its kind: its name, its wear and what is in it count as on any other Filter. */
    public boolean keeps(ItemStack drop) {
        return FilterItem.allowsItem(getStackInSlot(0), drop, PadAction.IN);
    }
}
