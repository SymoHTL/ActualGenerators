package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A length of the Drilling Rig's string: a straight eight-sided pipe whose grooves wind on into the
 * next one, so that a stack of them reads as one drill. It lies the way it was put down, and in
 * a derrick that stands it is upright, with a {@link #COLLAR} where floor or beams hold it. Its model
 * is laid from the measures here (datagen's {@code drillPipe}), the outline and the collision too.
 *
 * <p>No cube: it hides nothing behind it and lets the light by, so the ground and the walls round it
 * are drawn.
 */
public class DrillPipeBlock extends MultiblockCasingBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    /** Whether a plate fills the block round the pipe: the hole in the derrick's floor, and between the beams under its crown. */
    public static final BooleanProperty COLLAR = BooleanProperty.create("collar");

    /** Pixels from the middle of the pipe to one of its eight sides. */
    public static final float HALF = 3.5F;
    /** The collar's underside and its top, a pixel below the floor it lies in. */
    public static final int COLLAR_LOW = 11;
    public static final int COLLAR_HIGH = 15;

    private static final Map<Direction.Axis, VoxelShape> PIPES = new EnumMap<>(Direction.Axis.class);
    private static final Map<Direction.Axis, VoxelShape> COLLARED = new EnumMap<>(Direction.Axis.class);

    static {
        for (Direction.Axis axis : Direction.Axis.values()) {
            VoxelShape pipe = box(axis, HALF, 0, 16);
            PIPES.put(axis, pipe);
            COLLARED.put(axis, Shapes.or(pipe, box(axis, 8, COLLAR_LOW, COLLAR_HIGH)));
        }
    }

    public DrillPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FORMED, false).setValue(AXIS, Direction.Axis.Y).setValue(COLLAR, false));
    }

    /** A box round the pipe from {@code low} to {@code high} along it, turned as the block state file turns the model: up is east, or north. */
    private static VoxelShape box(Direction.Axis axis, double half, double low, double high) {
        return switch (axis) {
            case X -> Block.box(low, 8 - half, 8 - half, high, 8 + half, 8 + half);
            case Y -> Block.box(8 - half, low, 8 - half, 8 + half, high, 8 + half);
            case Z -> Block.box(8 - half, 8 - half, 16 - high, 8 + half, 8 + half, 16 - low);
        };
    }

    /** No full block and still in the way: a mob goes round it, as round a chain. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType how) {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AXIS, COLLAR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return RotatedPillarBlock.rotatePillar(state, rotation);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(COLLAR) ? COLLARED : PIPES).get(state.getValue(AXIS));
    }

    /** The ends of two that run on into each other are inside the string. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return beside.is(this) && side.getAxis() == state.getValue(AXIS) && beside.getValue(AXIS) == state.getValue(AXIS)
                || super.skipRendering(state, beside, side);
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
