package dev.symo.actualgenerators.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Logic Pad in the hand. Ctrl and the middle button give a player in creative one with all its block holds, and the game puts
 * that over the whole block it is laid into. Six pads stand in one block, so a copy laid beside a pad took that pad's place.
 */
public class LogicPadItem extends BlockItem {
    public LogicPadItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
        return copyInto(level, pos, player, stack, state);
    }

    /** What the item brings along, for the pads just laid with it: by a hand, or by a machine of ours ({@code LaidByAMachine.rest}). */
    public static boolean copyInto(Level level, BlockPos pos, @Nullable Player player, ItemStack stack, BlockState state) {
        CustomData copied = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY);
        return !copied.isEmpty() && level.getBlockEntity(pos) instanceof LogicPadBlockEntity pads
                && pads.takeACopy(copied.copyTag(), state, player == null);
    }
}
