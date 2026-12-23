package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Locale;

/**
 * What a block of the tap's plate is once the plate stands: part of a ring of fins, or the plain
 * plate between rings. The rings run round the plate every second block from its edge inwards,
 * square or not, so the plate reads as one coil from above whatever angle it is seen from. A corner
 * is named for where it lies from the centre; a ring piece for the axis its fins run along.
 */
public enum CoilPiece implements StringRepresentable {
    NONE,
    PLAIN,
    RING_X,
    RING_Z,
    CORNER_NE,
    CORNER_SE,
    CORNER_SW,
    CORNER_NW;

    public static final EnumProperty<CoilPiece> COIL = EnumProperty.create("coil", CoilPiece.class);

    /**
     * The piece a plate block at ({@code dx}, {@code dz}) from the centre of a plate is, which
     * runs {@code halfX} and {@code halfZ} blocks from there to its edges: the edge wears fins,
     * every second ring inward does too, and the middle, where a ring has no room to turn, never.
     */
    public static CoilPiece at(int dx, int dz, int halfX, int halfZ) {
        int fromSide = halfX - Math.abs(dx);
        int fromFront = halfZ - Math.abs(dz);
        int in = Math.min(fromSide, fromFront);
        if (in % 2 == 1 || in >= Math.min(halfX, halfZ)) {
            return PLAIN;
        }
        if (fromSide == fromFront) {
            return dx > 0 ? (dz > 0 ? CORNER_SE : CORNER_NE) : (dz > 0 ? CORNER_SW : CORNER_NW);
        }
        return fromFront == in ? RING_X : RING_Z;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
