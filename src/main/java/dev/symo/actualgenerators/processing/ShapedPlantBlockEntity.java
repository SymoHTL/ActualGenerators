package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.PlantShape.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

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

    /** What the shape has at a position of a box of its size, or null for nothing. */
    public final @Nullable Part partAt(BlockPos min, BlockPos max, BlockPos pos) {
        int stop = stopAcross(Math.min(max.getX() - min.getX(), max.getZ() - min.getZ()) + 1);
        return stop == 0 ? null : shape(stop).partAt(worldPosition, facing(getBlockState()), pos);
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
        return farthestFirst(min, max.atY(min.getY()), pos -> partAt(min, max, pos) == Part.CASING);
    }
}
