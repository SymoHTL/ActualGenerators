package dev.symo.actualgenerators.logistics;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where the lines a held Linking Tool writes for one pad stand: the network's name, the triangles
 * and the pad's label, top to bottom, as a stack clear of the plate. They stood a third of a
 * block in front of the plate's middle, over the ring they describe (Symo, 2026-12-17: "the debug
 * text when holding the linking tool is too close to the pad, hard to make out").
 *
 * <p>A pad on a wall has its lines above its plate and half a block out from it, a pad on top of
 * a block above it, a pad under a block below it. No client class is named here, so a gametest
 * holds the placing; the drawing is {@code client/LinkOverlayRenderer}'s.
 */
public final class PadOverlayLayout {
    /** How far out from the plate, away from the block the pad is on, the lines stand. */
    public static final double OUT = 0.5;
    /** From one line's top to the next: a name tag's line and a gap. */
    public static final double LINE = 0.25;
    /** A line's own height: ten of a name tag's pixels, nine of text and one of plate. */
    public static final double LINE_HEIGHT = 0.2;
    /** Between a wall pad's plate and the line nearest to it. */
    public static final double CLEAR = 0.1;

    private PadOverlayLayout() {
    }

    /**
     * The top middle of line {@code index} of {@code count}, 0 the uppermost, for a pad whose
     * plate lies against the block in {@code host}'s direction.
     */
    public static Vec3 line(AABB plate, Direction host, int index, int count) {
        Vec3 middle = plate.getCenter();
        if (host == Direction.UP) {
            // Under a block: the stack hangs below the plate.
            return new Vec3(middle.x, plate.minY - OUT - index * LINE, middle.z);
        }
        double below = (count - 1 - index) * LINE + LINE_HEIGHT;
        if (host == Direction.DOWN) {
            // On top of a block: the stack stands above the plate.
            return new Vec3(middle.x, plate.maxY + OUT + below, middle.z);
        }
        return new Vec3(middle.x - host.getStepX() * OUT, plate.maxY + CLEAR + below, middle.z - host.getStepZ() * OUT);
    }
}
