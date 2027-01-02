package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hatch in the hand: used on a casing or on a hatch of another kind while sneaking, it takes that block's
 * place and hands the old block back ({@link WallSwap}), so a wall is built plain and given its doors afterwards
 * without breaking anything. Anywhere else it is a block like any other.
 *
 * <p>Before the block, not after it: a hatch opens the controller's window on a plain click, so
 * a click on one would never reach an item's {@code useOn}.
 */
public class HatchBlockItem extends BlockItem {
    public HatchBlockItem(HatchBlock block, Properties properties) {
        super(block, properties);
    }

    /** An add-on goes into a wall as a hatch does. */
    public HatchBlockItem(AddOnBlock block, Properties properties) {
        super(block, properties);
    }

    /** Whether this click would put a hatch into or onto a structure that has all of its own. One that opens a window there is none of those. */
    private boolean hasNoPlaceIn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return getBlock() instanceof HatchBlock && context.getPlayer() != null && ComesWhole.isAt(level, pos)
                && (context.getPlayer().isShiftKeyDown() || !(level.getBlockState(pos).getBlock() instanceof EntityBlock));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (hasNoPlaceIn(context)) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.actualgenerators.hatch.built_in"), true);
                return InteractionResult.FAIL;
            }
            return InteractionResult.SUCCESS;
        }
        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        Block held = getBlock();
        BlockState placed = held.defaultBlockState().trySetValue(HatchBlock.FACING, context.getHorizontalDirection().getOpposite());
        return WallSwap.onSneakClick(stack, context, there.getBlock() instanceof MultiblockCasingBlock || there.getBlock() instanceof HatchBlock,
                placed, (level, pos) -> {
                    MultiblockControllerBlockEntity noDoor = MultiblockControllerBlockEntity.whoTakesNoHatchAt(level, pos, held);
                    // The heating coil, the glass wall, a fluid hatch in a vault: the swap would bring down what stands.
                    return noDoor == null ? null : noDoor.takesInItsWall(held)
                            ? Component.translatable("message.actualgenerators.hatch.not_here", noDoor.getBlockState().getBlock().getName())
                            : Component.translatable("message.actualgenerators.hatch.not_this_kind", held.getName());
                });
    }
}
