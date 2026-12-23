package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** A shell block you see through, the Drilling Rig's frame and Reactor Glass: no face between two of them, light and all goes through. */
public class LatticeBlock extends MultiblockCasingBlock {
    public LatticeBlock(Properties properties) {
        super(properties);
    }

    /** One that is a surface of its own, with a rim where its own kind ends. */
    public LatticeBlock(Properties properties, String surface) {
        super(properties, surface);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return beside.is(this) || super.skipRendering(state, beside, side);
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
