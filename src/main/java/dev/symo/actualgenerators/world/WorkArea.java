package dev.symo.actualgenerators.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;

/**
 * The box a world machine works in: how long it is and how far its middle stands from the
 * machine, for each axis of the world (Symo, 2026-12-22: "they all have configurable ranges
 * (x,y,z)").
 *
 * <p>An even length has no middle block, so the block it has more of lies on the axis's positive
 * side. What a player set is kept as it was set, and {@link #within} is what a machine works by:
 * a tier taken out makes the area smaller and a tier put back gives the old one back.
 */
public record WorkArea(int sizeX, int sizeY, int sizeZ, int offsetX, int offsetY, int offsetZ) {
    /** The numbers there are, in the order the window and the card go through them. */
    public static final int NUMBERS = 6;

    /** One block, {@code away} blocks from the machine. */
    public static WorkArea blockAt(Direction side) {
        return new WorkArea(1, 1, 1, side.getStepX(), side.getStepY(), side.getStepZ());
    }

    /** The area as far as an edge allows: no side longer, no offset further than that many blocks. */
    public WorkArea within(int edge) {
        return new WorkArea(Math.clamp(sizeX, 1, edge), Math.clamp(sizeY, 1, edge), Math.clamp(sizeZ, 1, edge),
                Math.clamp(offsetX, -edge, edge), Math.clamp(offsetY, -edge, edge), Math.clamp(offsetZ, -edge, edge));
    }

    public BoundingBox around(BlockPos machine) {
        int x = first(machine.getX(), offsetX, sizeX);
        int y = first(machine.getY(), offsetY, sizeY);
        int z = first(machine.getZ(), offsetZ, sizeZ);
        return new BoundingBox(x, y, z, x + sizeX - 1, y + sizeY - 1, z + sizeZ - 1);
    }

    private static int first(int machine, int offset, int size) {
        return machine + offset - (size - 1) / 2;
    }

    /** One of the six numbers: the three lengths, then the three offsets, x, y, z each. */
    public int number(int index) {
        return numbers()[index];
    }

    public WorkArea with(int index, int value) {
        int[] numbers = numbers();
        numbers[index] = value;
        return of(numbers);
    }

    public int[] numbers() {
        return new int[] {sizeX, sizeY, sizeZ, offsetX, offsetY, offsetZ};
    }

    /** The other way round of {@link #numbers()}; an array of another length is the block itself. */
    public static WorkArea of(int[] numbers) {
        int[] six = Arrays.copyOf(numbers, NUMBERS);
        return new WorkArea(Math.max(1, six[0]), Math.max(1, six[1]), Math.max(1, six[2]), six[3], six[4], six[5]);
    }
}
