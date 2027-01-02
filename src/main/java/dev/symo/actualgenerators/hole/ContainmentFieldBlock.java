package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Properties;
import java.util.function.UnaryOperator;

/**
 * The force field of a Containment Cell. What is thrown goes through it both ways: things that lie about, arrows and everything else that
 * flies, experience. Whoever lives does not, and neither does a boat with somebody in it. It wears a pane on each side where the cell ends.
 *
 * <p>Nobody can break it. One that stands on its own, its cell carried off by another mod, goes out by itself.
 */
public class ContainmentFieldBlock extends Block implements CellPart {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;

    public ContainmentFieldBlock(Properties properties) {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false)
                .setValue(WEST, false).setValue(UP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP);
    }

    /** Whether it goes through. Asked for nobody, as an arrow asks whether it sticks in something, it is not there. */
    public static boolean lets(@Nullable Entity entity) {
        return entity == null || entity instanceof ItemEntity || entity instanceof Projectile || entity instanceof ExperienceOrb;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context instanceof EntityCollisionContext whose && !lets(whose.getEntity()) ? Shapes.block() : Shapes.empty();
    }

    /** The camera goes through it. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int around = CellShape.SIZE;
        if (MultiblockControllerBlockEntity.standingAround(level, pos) == null
                && LiveChunks.isThereBetween(level, pos.offset(-around, 0, -around), pos.offset(around, 0, around))
                && BlackHoles.nearest(level, pos.getCenter(), around) == null) {
            level.removeBlock(pos, false);
        }
    }

    private static BlockState turned(BlockState state, UnaryOperator<Direction> way) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(way.apply(side)), state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        }
        return turned;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }
}
