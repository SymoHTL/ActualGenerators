package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.world.LightQuads;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * What a black hole looks like, in numbers: how far its disc goes and how far off it bends the light, what of it is drawn where the bent
 * picture is not, the ring that runs over a force field, and the way of a block that falls in. Without a class of the client in it, so that
 * a test can ask.
 */
public final class HoleLook {
    /** How the disc lies: nearly level. The same numbers stand in {@code black_hole.fsh}. */
    public static final Vector3f AXIS = new Vector3f(0.16F, 1, -0.05F).normalize();
    /** Where the disc begins, in radii of the ball. */
    public static final float DISC_BEGINS = 2.9F;
    /** How large the ball is seen, in radii of the ball: light that passes closer falls in. The plain form is as large, or it jumped where one gives way to the other. */
    private static final float SHADOW = 2.6F;
    /** In a cell the disc ends this far from the middle, in blocks: short of the force field. */
    private static final double WITHIN_THE_CELL = 2.42;
    private static final double DISC_LOOSE = 9;

    private static final int ROUND = 48;
    private static final int BALL_HIGH = 12;

    /** How long a ring runs over a force field, in ticks. */
    public static final int RIPPLES = 15;
    /** Its squares, in blocks: two dots of a texture. */
    private static final float SQUARE = 0.125F;
    private static final float FIELD = CellShape.SIZE / 2.0F;

    private HoleLook() {
    }

    /** Where the disc ends, in radii of the ball. */
    public static double disc(double radius, boolean loose) {
        return loose ? DISC_LOOSE : Math.min(WITHIN_THE_CELL / Math.max(radius, 0.01), DISC_LOOSE);
    }

    /** How far from the middle it still bends the light, in blocks. */
    public static double bends(double radius, double disc) {
        return Math.min(disc * 1.7, 15) * radius;
    }

    /**
     * The part of the screen that a ball in the world covers, each edge from -1 to 1: left, bottom, right, top. Null where none of it is on
     * the screen.
     *
     * @param toScreen what the game draws with, for places counted from the camera
     */
    public static float @Nullable [] onScreen(Matrix4f toScreen, Vector3f middle, float radius) {
        float left = 1;
        float bottom = 1;
        float right = -1;
        float top = -1;
        int behind = 0;
        for (int corner = 0; corner < 8; corner++) {
            Vector4f at = toScreen.transform(new Vector4f(middle.x + ((corner & 1) == 0 ? -radius : radius),
                    middle.y + ((corner & 2) == 0 ? -radius : radius), middle.z + ((corner & 4) == 0 ? -radius : radius), 1));
            if (at.w < 0.05F) {
                behind++;
                continue;
            }
            left = Math.min(left, at.x / at.w);
            right = Math.max(right, at.x / at.w);
            bottom = Math.min(bottom, at.y / at.w);
            top = Math.max(top, at.y / at.w);
        }
        if (behind > 0) {
            // It is about the eye, and nobody knows where its edge is.
            return behind < 8 ? new float[] {-1, -1, 1, 1} : null;
        }
        left = Math.max(left, -1);
        bottom = Math.max(bottom, -1);
        right = Math.min(right, 1);
        top = Math.min(top, 1);
        return left < right && bottom < top ? new float[] {left, bottom, right, top} : null;
    }

    // ------------------------------------------------------------------ what lies behind it

    /**
     * How deep the plane lies that goes through a place and faces the camera, as the depth of the frame counts, from 0 to 1. 0 where the
     * camera is at it or past it: all that is seen lies behind it then.
     *
     * @param toScreen what the game draws with, for places counted from the camera
     */
    public static float plane(Matrix4f toScreen, Vector3f place) {
        Vector4f at = toScreen.transform(new Vector4f(place, 1));
        return at.w < 0.06F ? 0 : Math.clamp(at.z / at.w * 0.5F + 0.5F, 0, 1);
    }

    /** The same for the plane behind the whole cell that holds a hole. */
    public static float planeBehindTheCell(Matrix4f toScreen, Vector3f middle) {
        Vector3f away = new Vector3f(toScreen.m03(), toScreen.m13(), toScreen.m23()).normalize();
        float reaches = FIELD * (Math.abs(away.x) + Math.abs(away.y) + Math.abs(away.z));
        return plane(toScreen, new Vector3f(middle).fma(reaches, away));
    }

    /**
     * What the game draws with, cut off at two depths: the card throws away what lies before the one or behind the other. Together with a
     * depth range of the same two, everything between them has the depth it always has. Counted in doubles: both depths are nearly 1.
     */
    public static Matrix4f between(Matrix4f projection, float from, float to) {
        double near = from * 2.0 - 1;
        double far = to * 2.0 - 1;
        Matrix4d cut = new Matrix4d().m22(2 / (far - near)).m32(-(far + near) / (far - near));
        return new Matrix4f(cut.mul(new Matrix4d(projection)));
    }

    // ------------------------------------------------------------------ the plain form

    /** The black ball, round the middle and as large as it is seen: {@value #ROUND} times {@value #BALL_HIGH} faces. */
    public static void ball(LightQuads quads, float radius) {
        for (int high = 0; high < BALL_HIGH; high++) {
            for (int at = 0; at < ROUND; at++) {
                ballCorner(quads, radius * SHADOW, at, high);
                ballCorner(quads, radius * SHADOW, at, high + 1);
                ballCorner(quads, radius * SHADOW, at + 1, high + 1);
                ballCorner(quads, radius * SHADOW, at + 1, high);
            }
        }
    }

    private static void ballCorner(LightQuads quads, float radius, int at, int high) {
        double up = Math.PI * high / BALL_HIGH;
        double round = 2 * Math.PI * at / ROUND;
        quads.corner((float) (radius * Math.sin(up) * Math.cos(round)), (float) (radius * Math.cos(up)), (float) (radius * Math.sin(up) * Math.sin(round)),
                0, 0, 0, 1);
    }

    /** The disc, flat: yellow where it begins, red and faint where it ends, and a little brighter on one side, which goes round. */
    public static void flatDisc(LightQuads quads, float radius, double disc, float ticks) {
        Vector3f across = new Vector3f(AXIS).cross(0, 0, 1).normalize();
        Vector3f along = new Vector3f(AXIS).cross(across);
        int rings = 6;
        for (int ring = 0; ring < rings; ring++) {
            double in = DISC_BEGINS + (disc - DISC_BEGINS) * ring / rings;
            double out = DISC_BEGINS + (disc - DISC_BEGINS) * (ring + 1) / rings;
            for (int at = 0; at < ROUND; at++) {
                discCorner(quads, across, along, radius, in, disc, at, ticks);
                discCorner(quads, across, along, radius, out, disc, at, ticks);
                discCorner(quads, across, along, radius, out, disc, at + 1, ticks);
                discCorner(quads, across, along, radius, in, disc, at + 1, ticks);
            }
        }
    }

    private static void discCorner(LightQuads quads, Vector3f across, Vector3f along, float radius, double r, double disc, int at, float ticks) {
        double round = 2 * Math.PI * at / ROUND;
        float x = (float) (radius * r * Math.cos(round));
        float y = (float) (radius * r * Math.sin(round));
        double far = Math.clamp((r - DISC_BEGINS) / (disc - DISC_BEGINS), 0, 1);
        double light = 0.85 + 0.15 * Math.cos(round - ticks * 0.06);
        quads.corner(across.x * x + along.x * y, across.y * x + along.y * y, across.z * x + along.z * y,
                (float) light, (float) (light * (0.86 - 0.5 * far)), (float) (light * (0.58 - 0.45 * far)), (float) (0.95 * Math.pow(1 - far, 1.3)));
    }

    // ------------------------------------------------------------------ the force field

    /**
     * The ring that runs over a force field from where something went through it, in squares.
     *
     * @param through where that was, counted from the middle of the cell
     * @param eye     the camera, counted the same way: the ring lies on its side of the field
     * @param age     ticks since
     */
    public static void ripple(LightQuads quads, Vector3f through, Vector3f eye, float age) {
        if (age < 0 || age >= RIPPLES) {
            return;
        }
        int axis = Math.abs(through.x) >= FIELD - 0.01F ? 0 : Math.abs(through.y) >= FIELD - 0.01F ? 1 : 2;
        float side = Math.signum(through.get(axis)) * FIELD;
        float lies = side + (eye.get(axis) > side ? 0.01F : -0.01F);
        int one = axis == 0 ? 2 : 0;
        int two = axis == 1 ? 2 : 1;
        float u = through.get(one);
        float v = through.get(two);
        float seconds = age / 20;
        float runs = seconds * 2.6F;
        float strength = 0.75F * Math.max(0, 1 - seconds * 1.3F);
        int reach = (int) Math.ceil((runs + 0.4F) / SQUARE);
        // The bottom course is the base, and no field.
        float lowest = axis == 1 ? -FIELD : 1 - FIELD;
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                float a = (float) (Math.floor(u / SQUARE) + i) * SQUARE;
                float b = (float) (Math.floor(v / SQUARE) + j) * SQUARE;
                if (a < -FIELD || a + SQUARE > FIELD || b < lowest || b + SQUARE > FIELD) {
                    continue;
                }
                float off = ((float) Math.hypot(a + SQUARE / 2 - u, b + SQUARE / 2 - v) - runs) / 0.16F;
                float alpha = strength * (float) Math.exp(-off * off);
                if (alpha > 0.03F) {
                    for (int corner = 0; corner < 4; corner++) {
                        float p = corner == 1 || corner == 2 ? a + SQUARE : a;
                        float q = corner >= 2 ? b + SQUARE : b;
                        quads.corner(axis == 0 ? lies : p, axis == 1 ? lies : q, axis == 2 ? lies : axis == 0 ? p : q, 0.66F, 0.70F, 1, alpha);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ what falls in

    /** A block on its way in, as it is seen: round and round, flatter and smaller, and gone at the ball. */
    public static final class Falling {
        private double far;
        private double turned;
        private double high;
        private double farBefore;
        private double turnedBefore;
        private double highBefore;
        private int age;

        /** @param from where it was, counted from the middle of the hole */
        public Falling(Vector3f from) {
            far = Math.max(0.01, Math.hypot(from.x, from.z));
            turned = Math.atan2(from.z, from.x);
            high = from.y;
            keep();
        }

        private void keep() {
            farBefore = far;
            turnedBefore = turned;
            highBefore = high;
        }

        /** One tick. Whether it is still on its way to a ball of that radius. */
        public boolean tick(double radius) {
            keep();
            age++;
            far *= 0.965 - 0.02 / (far + 0.2);
            turned += 0.35 / (far + 0.6);
            high *= 0.955;
            return Math.hypot(far, high) > radius * 1.1;
        }

        public Vector3f at(float partialTick) {
            double r = farBefore + (far - farBefore) * partialTick;
            double a = turnedBefore + (turned - turnedBefore) * partialTick;
            return new Vector3f((float) (r * Math.cos(a)), (float) (highBefore + (high - highBefore) * partialTick), (float) (r * Math.sin(a)));
        }

        /** Of a block's own size. */
        public float size(float partialTick) {
            Vector3f at = at(partialTick);
            return (float) Math.min(1, at.length() / 2.5 + 0.15) * 0.9F;
        }

        /** How far it has turned over itself. */
        public float spin(float partialTick) {
            return (age + partialTick) * 0.11F;
        }
    }
}
