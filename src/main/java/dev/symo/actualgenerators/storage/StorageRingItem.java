package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.WallSwap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** A Storage Ring in the hand: sneak-clicked on a store's wall at half its height it takes that block's place ({@link WallSwap}). */
public class StorageRingItem extends BlockItem {
    public StorageRingItem(StorageRingBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        return WallSwap.onSneakClick(stack, context, there.getBlock() instanceof MultiblockCasingBlock, getBlock().defaultBlockState(), (level, pos) -> {
            MultiblockControllerBlockEntity stands = MultiblockControllerBlockEntity.whoTakesNoBandAt(level, pos, getBlock());
            return stands == null ? null : stands instanceof StoreBlockEntity
                    ? Component.translatable("message.actualgenerators.ring.not_here")
                    : Component.translatable("message.actualgenerators.ring.no_store", stands.getBlockState().getBlock().getName());
        });
    }
}
