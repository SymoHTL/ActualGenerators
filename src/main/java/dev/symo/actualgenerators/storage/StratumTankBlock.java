package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.registry.ModDataComponents;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The controller of a Stratum Tank: the fluids inside are this block's. */
public class StratumTankBlock extends MultiblockControllerBlock implements KeepsContents {
    public static final MapCodec<StratumTankBlock> CODEC = simpleCodec(StratumTankBlock::new);

    public StratumTankBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    public DataComponentType<?> contents() {
        return ModDataComponents.FLUID_LAYERS.get();
    }

    /** One that came off before a tank had layers says it another way. */
    @Override
    public boolean isHolding(ItemStack stack) {
        return !FluidLayer.onItem(stack).isEmpty();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        KeepsContents.dropWhereNoLootIs(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StratumTankBlockEntity(pos, state);
    }
}
