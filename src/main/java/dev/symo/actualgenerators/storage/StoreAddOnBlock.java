package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.AddOnBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.Windows;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * An add-on of a store ({@link StoreAddOn}), let into its floor or its crown where a hatch could be. The store finds
 * it on the same walk that finds its hatches; the block ticks never and does nothing by itself. Used, it opens the
 * store's window on its own page.
 */
public class StoreAddOnBlock extends AddOnBlock implements EntityBlock {
    private final StoreAddOn kind;

    public StoreAddOnBlock(Properties properties, StoreAddOn kind) {
        super(properties);
        this.kind = kind;
    }

    public StoreAddOn kind() {
        return kind;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoreAddOnBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof StoreAddOnBlockEntity addOn) {
            if (addOn.store() != null) {
                Windows.open(server, addOn);
            } else {
                boolean isSpare = MultiblockControllerBlockEntity.standingAround(level, pos) instanceof StoreBlockEntity store && store.has(kind);
                server.displayClientMessage((isSpare ? Component.translatable("message.actualgenerators.add_on.spare", kind.title())
                        : Component.translatable("message.actualgenerators.add_on.no_store")).withStyle(ChatFormatting.RED), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** What the game opens for a spectator, who never gets to the block's own click. */
    @Override
    protected @Nullable MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StoreAddOnBlockEntity addOn && addOn.store() != null ? addOn : null;
    }

    /** The Filter in it lies on the floor, as a hatch's does. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof StoreAddOnBlockEntity addOn) {
            addOn.dropContents(level);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
