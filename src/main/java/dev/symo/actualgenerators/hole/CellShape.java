package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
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
 * and a force field everywhere else in the outer layer. No posts and no beams, so one sees the hole from every side. In the middle of each
 * side of the base is a redstone hatch that says how large the hole is; on the front the controller is there, and the hatch to its right.
 */
public final class CellShape {
    public static final int SIZE = 5;
    /** From the hole in the middle to the outer layer. */
    public static final int HALF = SIZE / 2;

    /** What belongs at a place of the box. */
    public enum Part {
        /** The round of the base, where the controller and every hatch are. */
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

    /** The redstone hatch a new cell has on this side of its base. */
    public static BlockPos signal(BlockPos middle, Direction front, Direction side) {
        BlockPos pos = controller(middle, side);
        return side == front ? pos.relative(front.getCounterClockWise()) : pos;
    }

    /** What a new cell with this front has there; air for the room inside. */
    public static BlockState block(BlockPos middle, Direction front, BlockPos pos) {
        if (pos.equals(controller(middle, front))) {
            return ModBlocks.CONTAINMENT_CELL.get().defaultBlockState().setValue(MachineBlock.FACING, front);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (pos.equals(signal(middle, front, side))) {
                return ModBlocks.REDSTONE_HATCH.get().defaultBlockState().setValue(HatchBlock.FACING, side);
            }
        }
        BlockPos min = min(middle);
        return switch (at(min, pos)) {
            case EDGE -> ModBlocks.CONTAINMENT_BASE.get().defaultBlockState();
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

    /** Takes down all that came with the cell. A hatch somebody put in stays where it is. */
    static void takeDown(ServerLevel level, BlockPos middle) {
        BlockPos min = min(middle);
        for (BlockPos pos : BlockPos.betweenClosed(min, min.offset(SIZE - 1, SIZE - 1, SIZE - 1))) {
            if (isItsOwn(level, pos, level.getBlockState(pos))) {
                level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
