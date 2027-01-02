package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.item.FilterItem;
import net.minecraft.world.item.ItemStack;

/** A slot of a machine for one Filter and nothing else: closed to pipes and pads, opened in place by its window. */
public abstract class OneFilter extends LazySlots {
    OneFilter() {
        super(1);
    }

    @Override
    public final int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public final boolean isItemValid(int slot, ItemStack stack) {
        return stack.getItem() instanceof FilterItem;
    }
}
