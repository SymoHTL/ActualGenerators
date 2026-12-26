package dev.symo.actualgenerators.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The bootstrap tool: an ingot, an ore or a lump of coal in a crafting grid with it comes out as
 * dust, and the hammer stays in the grid one use the worse. The Resonance Crusher does the same
 * job in bulk with a bonus, but the crusher needs a Machine Casing, the casing needs steel,
 * steel needs dust, and something has to make the first dust.
 */
public class HammerItem extends Item {
    public static final int USES = 64;

    public HammerItem(Properties properties) {
        super(properties.durability(USES).setNoRepair());
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    /** The hammer, one use older; gone when the last use is spent. */
    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        ItemStack worn = stack.copy();
        worn.setDamageValue(worn.getDamageValue() + 1);
        return worn.getDamageValue() >= worn.getMaxDamage() ? ItemStack.EMPTY : worn;
    }
}
