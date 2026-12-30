package dev.symo.actualgenerators.storage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * The item of a block that keeps what is in it ({@link KeepsContents}). One with something in it outlasts lava, fire and
 * explosions on the ground, and lies there for as long as it takes: everything in it would be gone with it. The game spills
 * a shulker box there, and a Crate holds more than the ground does.
 */
public class StoreItem extends BlockItem {
    public StoreItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !KeepsContents.holds(stack) && super.canBeHurtBy(stack, source);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return KeepsContents.holds(stack) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }
}
