package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.PlantShape.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * A plant that is no box: the Growth Chamber, the Drilling Rig and the Particle Collider. Its
 * shape is a {@link PlantShape} a stop, and everything the finder, the hologram, Build, the
 * calculator and the guide ask about it is read out of that one.
 */
public abstract class ShapedPlantBlockEntity extends ChemicalPlantBlockEntity {

    protected ShapedPlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacityPerOperation) {
        super(type, pos, state, capacityPerOperation);
    }

    /** The shape at a stop, {@link #MIN_STOP} to {@link #MAX_STOP}. */
    public abstract PlantShape shape(int stop);

    /** How many blocks above the shape's floor the controller sits, in the middle of its front. */
    protected abstract int controllerHeight();

    /** The block a part is, for the parts that are neither casing nor air. */
    protected abstract Block blockOf(Part part);

    @Override
    public int sideAt(int stop) {
        return shape(stop).across();
    }

    @Override
    public int tallAt(int stop) {
        return shape(stop).tall();
    }

    @Override
    public int deepAt(int stop) {
        return shape(stop).deep();
    }

    @Override
    public int operationsAt(int stop) {
        return shape(stop).operations();
    }

    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        BlockPos[] box = super.bounds(width, height, depth);
        return new BlockPos[]{box[0].below(controllerHeight()), box[1].below(controllerHeight())};
    }

    /** What the shape has at a position of a box of its size, or null for nothing. */
    public final @Nullable Part partAt(BlockPos min, BlockPos max, BlockPos pos) {
        int across = Math.min(max.getX() - min.getX(), max.getZ() - min.getZ()) + 1;
        int stop = stopAcross(across);
        if (stop == 0) {
            return null;
        }
        Direction back = facing(getBlockState()).getOpposite();
        Direction right = facing(getBlockState()).getClockWise();
        int dx = pos.getX() - worldPosition.getX();
        int dz = pos.getZ() - worldPosition.getZ();
        return shape(stop).partAt(dx * right.getStepX() + dz * right.getStepZ() + across / 2, pos.getY() - min.getY(),
                dx * back.getStepX() + dz * back.getStepZ());
    }

    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        Part part = partAt(min, max, pos);
        if (part == null) {
            return Requirement.FREE;
        }
        return switch (part) {
            case CASING -> Requirement.SHELL;
            case INSIDE -> Requirement.INTERIOR;
            default -> Requirement.SPECIAL;
        };
    }

    @Override
    public @Nullable Block specialCasing(BlockPos min, BlockPos max, BlockPos pos) {
        Part part = partAt(min, max, pos);
        return part == null || part == Part.CASING || part == Part.INSIDE ? null : blockOf(part);
    }

    /** The casing of the floor, the farthest from the controller first: no smaller stop reaches there. */
    @Override
    protected List<BlockPos> landmarks(BlockPos min, BlockPos max) {
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max.atY(min.getY()))) {
            if (partAt(min, max, pos) == Part.CASING) {
                spots.add(pos.immutable());
            }
        }
        spots.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(worldPosition)).reversed());
        return spots;
    }
}
