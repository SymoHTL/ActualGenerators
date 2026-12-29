package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The controller of a Flux Vault: the charge of every Flux Rack inside is this block's, and none of it is on its item. */
public class FluxVaultBlock extends MultiblockControllerBlock {
    public static final MapCodec<FluxVaultBlock> CODEC = simpleCodec(FluxVaultBlock::new);

    public FluxVaultBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluxVaultBlockEntity(pos, state);
    }
}
