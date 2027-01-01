package dev.symo.actualgenerators.logistics;

import com.mojang.serialization.MapCodec;
import dev.symo.actualgenerators.machine.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class EnergyInjectorBlock extends MachineBlock {
    public static final MapCodec<EnergyInjectorBlock> CODEC = simpleCodec(EnergyInjectorBlock::new);

    public EnergyInjectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyInjectorBlockEntity(pos, state);
    }

    /** Remembers who placed it, so a network that stops admitting them can take it off. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
            LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
            injector.setPlacer(manager.whoseCopy(injector.networkId(), player));
            // A copy made in creative is on the network of the one it was made from, and that may not take this player.
            if (manager.takesACopy(injector.networkId(), player)) {
                manager.refreshInjector(injector);
            } else {
                manager.leaveInjector(injector);
            }
        }
    }

    /** A linked injector is its network's: the window is for the owner and the invited. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector
                && !LinkNetworkManager.admits(serverPlayer, injector)) {
            return InteractionResult.CONSUME;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    /** An injector that is broken stops paying for its network, so it has to leave it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
            LinkNetworkManager.get(serverLevel.getServer()).leaveInjector(injector);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
