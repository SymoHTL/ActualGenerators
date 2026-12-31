package dev.symo.actualgenerators.world;

import com.mojang.serialization.MapCodec;
import dev.symo.actualgenerators.machine.MachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Two blocks tall: the foot is the
 * machine, with its slots, its power and its sides; the ball on the upper half belongs to it, and
 * a click on it is a click on the machine. Neither half stands without the other.
 */
public class ArcPylonBlock extends AreaMachineBlock {
    public static final MapCodec<ArcPylonBlock> CODEC = simpleCodec(ArcPylonBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    /**
     * A box round the block's middle, half its width across and along, and the same a quarter
     * turned: what the block model, the outline and the texture script's check all go by.
     */
    public record Part(int across, int along, int low, int high) {
    }

    /** The foot, the wide coil on it and the shaft. */
    public static final List<Part> LOWER = List.of(new Part(8, 8, 0, 3), new Part(7, 7, 3, 4),
            new Part(6, 4, 4, 7), new Part(5, 5, 4, 7), new Part(3, 2, 7, 16));
    /** The end of the shaft and the ball. */
    public static final List<Part> UPPER = List.of(new Part(3, 2, 0, 5), new Part(6, 1, 9, 11),
            new Part(5, 3, 8, 12), new Part(5, 2, 7, 13), new Part(4, 4, 7, 13), new Part(4, 3, 6, 14),
            new Part(3, 2, 5, 15), new Part(1, 1, 4, 16));

    private static final VoxelShape LOWER_SHAPE = shapeOf(LOWER);
    private static final VoxelShape UPPER_SHAPE = shapeOf(UPPER);

    public ArcPylonBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    private static VoxelShape shapeOf(List<Part> parts) {
        VoxelShape shape = Shapes.empty();
        for (Part part : parts) {
            shape = Shapes.or(shape,
                    Block.box(8 - part.across(), part.low(), 8 - part.along(), 8 + part.across(), part.high(), 8 + part.along()),
                    Block.box(8 - part.along(), part.low(), 8 - part.across(), 8 + part.along(), part.high(), 8 + part.across()));
        }
        return shape;
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isUpper(state) ? UPPER_SHAPE : LOWER_SHAPE;
    }

    /** No full block and still in the way: a mob goes round it, as round a lantern. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType how) {
        return false;
    }

    private static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    @Override
    public BlockPos mainPos(BlockState state, BlockPos pos) {
        return isUpper(state) ? pos.below() : pos;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new ArcPylonBlockEntity(pos, state);
    }

    // ------------------------------------------------------------------ both halves or none

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        return !context.getLevel().isOutsideBuildHeight(above)
                && context.getLevel().getBlockState(above).canBeReplaced(context) ? super.getStateForPlacement(context) : null;
    }

    /** While the game still holds the place event back, so a claim is asked for both halves at once. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Set by a command, a structure or a machine: nobody else brings the upper half. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !isUpper(state) && !oldState.is(this) && level.getBlockState(pos.above()).isAir()) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState other = level.getBlockState(isUpper(state) ? pos.below() : pos.above());
        return isOtherHalf(state, other) || !isUpper(state) && !level.isOutsideBuildHeight(pos.above()) && other.canBeReplaced();
    }

    private boolean isOtherHalf(BlockState state, BlockState other) {
        return other.is(this) && isUpper(other) != isUpper(state);
    }

    /** The upper half turns with the foot; a half whose other one is gone goes too. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level,
                                     BlockPos pos, BlockPos besidePos) {
        if (side != (isUpper(state) ? Direction.DOWN : Direction.UP)) {
            return super.updateShape(state, side, beside, level, pos, besidePos);
        }
        // /clone … move puts a barrier where each block was before it takes the blocks away: the half that
        // still stood broke, and what it held lay on the floor and was in the copy too.
        if (beside.is(Blocks.BARRIER)) {
            return state;
        }
        if (!isOtherHalf(state, beside)) {
            return Blocks.AIR.defaultBlockState();
        }
        return isUpper(state) ? state.setValue(FACING, beside.getValue(FACING)) : state;
    }

    /**
     * The upper half broken by somebody who gets no block for it: the foot goes without one too,
     * and gives back what it held. The game does the same with a door.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos foot = pos.below();
        if (!level.isClientSide && isUpper(state) && isOtherHalf(state, level.getBlockState(foot))
                && (player.isCreative() || !player.hasCorrectToolForDrops(state, level, pos))) {
            level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, foot, Block.getId(level.getBlockState(foot)));
            level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
