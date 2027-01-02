package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Properties;

/** The base of a Containment Cell: magnets round its edge, where a hatch may take the place of one, and dark plates for a floor. */
public class ContainmentBaseBlock extends MultiblockCasingBlock implements CellPart {
    public static final BooleanProperty EDGE = BooleanProperty.create("edge");
    /** What a hatch beside one is rimmed as: a magnet. */
    public static final String SURFACE = "beam_magnet";

    public ContainmentBaseBlock(Properties properties) {
        super(properties, SURFACE);
        registerDefaultState(defaultBlockState().setValue(EDGE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EDGE);
    }
}
