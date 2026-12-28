package dev.symo.actualgenerators.item.gear;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Where an Arc Caster's arc begins: at the tip of its barrel, wherever that is seen. Without a class of the client in it.
 *
 * <p>In the hand of a first person the barrel is not in the world at all: the game draws the hand after the world, with a field of view, a
 * bobbing and a swing of its own. {@link #seen} says where on the screen the tip came out, {@link #inTheWorld} the place in the world that is
 * seen at the same spot and as far from the eye.
 */
public final class CasterMuzzle {
    /**
     * The tip in the item's model, in blocks: the middle of the slug's outermost pixel between the ends of the two rails (the fifteenth from the
     * left in the second row), half as deep as the item is thick. The same in all six pictures. Gate:
     * {@code WorldLightTests.theMuzzleIsTheTipOfTheBarrelInEveryPicture}.
     */
    public static final float X = 14.5F / 16;
    public static final float Y = 1 - 1.5F / 16;
    public static final float Z = 0.5F;

    /** How wide an arc is at the barrel, and how many blocks from there it is as wide as any. */
    private static final float AT_THE_TIP = 0.15F;
    private static final float FULL_AFTER = 4;

    private CasterMuzzle() {
    }

    /** The tip under the matrix the item is drawn with, its middle in the origin as the game lays it there. */
    public static Vector3f under(Matrix4fc pose) {
        return pose.transformPosition(new Vector3f(X - 0.5F, Y - 0.5F, Z - 0.5F));
    }

    /** The tip as it comes out on the screen. */
    public static Vector4f seen(Matrix4fc projection, Matrix4fc view, Matrix4fc pose) {
        return projection.transform(view.transform(new Vector4f(under(pose), 1)));
    }

    /** The place in the world, counted from the camera, that comes out at the same spot of the screen and as far from the eye. */
    public static Vector3f inTheWorld(Matrix4fc projection, Matrix4fc view, Vector4f seen) {
        Matrix4f back = projection.mul(view, new Matrix4f());
        Vector4f from = back.invert(new Matrix4f()).transform(new Vector4f(seen.x / seen.w, seen.y / seen.w, -1, 1));
        Vector4f to = back.invert(new Matrix4f()).transform(new Vector4f(seen.x / seen.w, seen.y / seen.w, 1, 1));
        Vector3f near = new Vector3f(from.x, from.y, from.z).div(from.w);
        Vector3f along = new Vector3f(to.x, to.y, to.z).div(to.w).sub(near);
        // How far a place is from the eye is the last number of what the matrix makes of it, and it grows evenly along a line.
        float there = back.transform(new Vector4f(near, 1)).w;
        float onward = back.transform(new Vector4f(along, 0)).w;
        return near.fma((seen.w - there) / onward, along);
    }

    /** How wide an arc is so many blocks from the barrel: a barrel is no wider than its arc, and in a first person's hand it is before the eye. */
    public static float width(float blocks) {
        return Math.min(1, AT_THE_TIP + (1 - AT_THE_TIP) * blocks / FULL_AFTER);
    }
}
