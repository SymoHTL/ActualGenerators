package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A Containment Cell, five blocks each way round its hole: a base of magnets with a floor in it, a projector at each of its eight corners,
 * and a force field everywhere else in the outer layer. No posts and no beams, so one sees the hole from every side.
 *
 * <p>All round the base are its doors, the same three on each side and seen from outside in the same order: an energy hatch, what says how
 * large the hole is, an item hatch. The one in the middle is a redstone hatch, and on the front the controller, which gives the same signal.
 */
public final class CellShape {
    public static final int SIZE = 5;
    /** From the hole in the middle to the outer layer. */
    public static final int HALF = SIZE / 2;

    /** What belongs at a place of the box. */
    public enum Part {
        /** The round of the base between its corners: the controller and a hatch at every other place. */
        EDGE,
        FLOOR, PROJECTOR, FIELD, INSIDE
    }

    private CellShape() {
    }

    public static Part at(BlockPos min, BlockPos pos) {
        boolean x = isEnd(pos.getX() - min.getX());
        boolean y = isEnd(pos.getY() - min.getY());
        boolean z = isEnd(pos.getZ() - min.getZ());
        if (x && y && z) {
            return Part.PROJECTOR;
        }
        if (pos.getY() == min.getY()) {
            return x || z ? Part.EDGE : Part.FLOOR;
        }
        return x || y || z ? Part.FIELD : Part.INSIDE;
    }

    private static boolean isEnd(int along) {
        return along == 0 || along == SIZE - 1;
    }

    public static BlockPos min(BlockPos middle) {
        return middle.offset(-HALF, -HALF, -HALF);
    }

    /** Where the controller of a cell round this hole is: in the middle of the front of its base. */
    public static BlockPos controller(BlockPos middle, Direction front) {
        return middle.below(HALF).relative(front, HALF);
    }

    /** The hole's place, seen from the controller. */
    public static BlockPos middle(BlockPos controller, Direction front) {
        return controller.above(HALF).relative(front.getOpposite(), HALF);
    }

    /** What says how large the hole is on this side of the base: a redstone hatch in the middle of it, and on the front the controller. */
    public static BlockPos signal(BlockPos middle, Direction side) {
        return controller(middle, side);
    }

    /** The energy hatch in this side of the base: the left one of the three, seen from outside. */
    public static BlockPos power(BlockPos middle, Direction side) {
        return controller(middle, side).relative(side.getClockWise());
    }

    /** The item hatch in this side of the base: the right one of the three, seen from outside. */
    public static BlockPos food(BlockPos middle, Direction side) {
        return controller(middle, side).relative(side.getCounterClockWise());
    }

    private static BlockState edge(BlockPos middle, Direction front, BlockPos pos) {
        if (pos.equals(controller(middle, front))) {
            return ModBlocks.CONTAINMENT_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, front);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Block hatch = pos.equals(power(middle, side)) ? ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE).get()
                    : pos.equals(food(middle, side)) ? ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get()
                    : pos.equals(signal(middle, side)) ? ModBlocks.REDSTONE_HATCH.get() : null;
            if (hatch != null) {
                return hatch.defaultBlockState().setValue(HatchBlock.FACING, side);
            }
        }
        throw new IllegalArgumentException("not in the edge of the base: " + pos.subtract(middle).toShortString());
    }

    /**
     * Whether a cell with this front stands with this block in the edge of its base. In one that was copied mirrored the energy hatch and the
     * item hatch of a side have changed places.
     */
    public static boolean isEdge(BlockPos middle, Direction front, BlockPos pos, BlockState state) {
        Direction side = state.hasProperty(HatchBlock.FACING) ? state.getValue(HatchBlock.FACING) : front;
        BlockPos twin = pos.equals(power(middle, side)) ? food(middle, side) : pos.equals(food(middle, side)) ? power(middle, side) : pos;
        return state.is(edge(middle, front, pos).getBlock()) || state.is(edge(middle, front, twin).getBlock());
    }

    /** What a cell with this front has there; air for the room inside. */
    public static BlockState block(BlockPos middle, Direction front, BlockPos pos) {
        BlockPos min = min(middle);
        return switch (at(min, pos)) {
            case EDGE -> edge(middle, front, pos);
            case FLOOR -> ModBlocks.CONTAINMENT_BASE.get().defaultBlockState().setValue(ContainmentBaseBlock.EDGE, false);
            case PROJECTOR -> ModBlocks.CONTAINMENT_PROJECTOR.get().defaultBlockState();
            case FIELD -> ModBlocks.CONTAINMENT_FIELD.get().defaultBlockState()
                    .setValue(ContainmentFieldBlock.WEST, pos.getX() == min.getX()).setValue(ContainmentFieldBlock.EAST, pos.getX() == min.getX() + SIZE - 1)
                    .setValue(ContainmentFieldBlock.NORTH, pos.getZ() == min.getZ()).setValue(ContainmentFieldBlock.SOUTH, pos.getZ() == min.getZ() + SIZE - 1)
                    .setValue(ContainmentFieldBlock.UP, pos.getY() == min.getY() + SIZE - 1);
            case INSIDE -> Blocks.AIR.defaultBlockState();
        };
    }

    /**
     * Where something that went from one place to another got through the force field, each place counted from the middle of the cell: none,
     * one, or two where it flew in and out again. The base is no field.
     */
    public static List<Vector3f> passed(Vector3f from, Vector3f to) {
        float half = SIZE / 2.0F;
        float in = Float.NEGATIVE_INFINITY;
        float out = Float.POSITIVE_INFINITY;
        for (int axis = 0; axis < 3; axis++) {
            float begins = from.get(axis);
            float goes = to.get(axis) - begins;
            if (Math.abs(goes) < 1.0e-6F) {
                if (Math.abs(begins) > half) {
                    return List.of();
                }
                continue;
            }
            float one = (-half - begins) / goes;
            float two = (half - begins) / goes;
            in = Math.max(in, Math.min(one, two));
            out = Math.min(out, Math.max(one, two));
        }
        List<Vector3f> places = new ArrayList<>(2);
        if (in < out) {
            for (float at : new float[] {in, out}) {
                Vector3f place = new Vector3f(to).sub(from).mul(at).add(from);
                if (at > 0 && at <= 1 && place.y > 1 - half) {
                    places.add(place);
                }
            }
        }
        return places;
    }

    /** All 125 places in the order they are laid: course by course from the ground, scattered in each, and the controller when all else stands. */
    static List<BlockPos> order(BlockPos middle, Direction front) {
        List<BlockPos> places = new ArrayList<>();
        BlockPos min = min(middle);
        BlockPos.betweenClosed(min, min.offset(SIZE - 1, SIZE - 1, SIZE - 1)).forEach(pos -> places.add(pos.immutable()));
        places.remove(controller(middle, front));
        places.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(pos -> Mth.murmurHash3Mixer((int) pos.asLong())));
        places.add(controller(middle, front));
        return places;
    }

    /** Whether it came with the cell: nobody gets it, and it goes with the cell. */
    static boolean isItsOwn(ServerLevel level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof CellPart || level.getBlockEntity(pos) instanceof HatchBlockEntity hatch && hatch.isBuiltIn();
    }

    /** Takes down all that came with the cell, and nothing else that got between its blocks. */
    static void takeDown(ServerLevel level, BlockPos middle) {
        BlockPos min = min(middle);
        for (BlockPos pos : BlockPos.betweenClosed(min, min.offset(SIZE - 1, SIZE - 1, SIZE - 1))) {
            if (isItsOwn(level, pos, level.getBlockState(pos))) {
                level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
