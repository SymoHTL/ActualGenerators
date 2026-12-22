package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A casing that also knows which piece of a ring it is while its structure stands
 * ({@link CoilPiece#COIL}), set by the controller along with {@code FORMED}: the plate under a
 * Geothermal Fissure Tap, and the tube the Particle Collider's beam goes through.
 */
public class RingCasingBlock extends MultiblockCasingBlock {
    public RingCasingBlock(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FORMED, false).setValue(CoilPiece.COIL, CoilPiece.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CoilPiece.COIL);
    }
}
