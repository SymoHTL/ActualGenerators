package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.WallSwap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** An add-on in the hand: sneak-clicked on a casing of a store's floor or crown it takes that block's place ({@link WallSwap}). */
public class StoreAddOnItem extends BlockItem {
    private final StoreAddOn kind;

    public StoreAddOnItem(StoreAddOnBlock block, Properties properties) {
        super(block, properties);
        this.kind = block.kind();
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Block there = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
        BlockState placed = getBlock().defaultBlockState();
        InteractionResult done = WallSwap.onSneakClick(stack, context, there instanceof MultiblockCasingBlock || there instanceof HatchBlock, placed, (level, pos) -> {
            MultiblockControllerBlockEntity stands = MultiblockControllerBlockEntity.whoTakesNoHatchAt(level, pos, getBlock());
            return stands == null ? null : stands.takesInItsWall(getBlock())
                    ? Component.translatable("message.actualgenerators.add_on.not_here")
                    : Component.translatable("message.actualgenerators.hatch.not_this_kind", kind.title());
        });
        if (done == InteractionResult.CONSUME && context.getPlayer() != null
                && MultiblockControllerBlockEntity.standingAround(context.getLevel(), context.getClickedPos()) instanceof StoreBlockEntity store
                && store.has(kind)) {
            context.getPlayer().displayClientMessage(Component.translatable("message.actualgenerators.add_on.spare", kind.title()), true);
        }
        return done;
    }
}
