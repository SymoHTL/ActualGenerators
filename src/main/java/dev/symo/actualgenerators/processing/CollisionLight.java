package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * What is seen of a collision, in the places of {@link PlantShape}: a small flash in the detector and two thin rings
 * of light that run out from it together, one level just over the ground and one upright along the tube. Calm on
 * purpose, and without the tracks it once had: the two shock waves are all there is beside the flash.
 */
public final class CollisionLight {
    /** Ticks a collision is seen: less than the second that is between two of one ring. */
    public static final int TICKS = 12;
    /** Blocks from the middle of the detector the two waves run. */
    public static final float REACH = 6;

    private static final int FLASH_TICKS = 5;
    private static final float FLASH = 1.05F;
    private static final int DISC_CUTS = 16;
    /** Pieces of a wave: at its widest, and seen from five blocks away, each is a dot of the screen off the circle. */
    private static final int WAVE_CUTS = 72;
    private static final float WAVE_FROM = 0.6F;
    private static final float WAVE_STRENGTH = 0.68F;
    /** Blocks from the middle of a wave's line to its edge, and at least so many for each block to the eye, or it would be a row of dots from far off. */
    public static final float WAVE_WIDTH = 0.13F;
    private static final float WAVE_WIDTH_A_BLOCK = 0.003F;
    /** Blocks over the ground the level wave runs at, and from where on the upright one has all its light. */
    private static final float LEVEL = 0.3F;
    /** The middle of the box the beams meet in is this far out of it to every side, and a bit. */
    private static final float OUT_OF_THE_BOX = 2.4F;

    private static final Vector3f BACK = new Vector3f(0, 0, 1);

    private CollisionLight() {
    }

    /** The middle of the detector, for a ring that is so many blocks across. */
    public static Vector3f middle(int across) {
        return new Vector3f(across / 2.0F, 1.5F, 1.5F);
    }

    public static void write(LightQuads to, Vector3f eye, int across, RingLight ring, Moment moment, float lift) {
        double ticks = moment.sinceHit();
        if (!moment.collides()) {
            return;
        }
        Vector3f middle = middle(across);
        if (ticks < FLASH_TICKS) {
            float bright = bright(ticks) * moment.flash();
            ring.detector(to, lift, 0.72F, 0.92F, 1, 0.50F * bright);
            Vector3f before = RingLight.forward(middle, eye, OUT_OF_THE_BOX);
            // As large to the eye as it would be in the middle of the box: never as wide as the detector.
            float wide = flash(ticks) * before.distance(eye) / Math.max(0.1F, middle.distance(eye));
            disc(to, before, eye, wide, 0.42F, 0.82F, 1, 0.55F * bright);
            disc(to, before, eye, 0.45F * wide, 1, 1, 1, 0.95F * bright);
        }
        float strength = strength(ticks) * moment.waves();
        wave(to, eye, new Vector3f(middle.x, LEVEL, middle.z), BACK, RingLight.UP, 0, wave(ticks), strength);
        // Drawn as far before its place as the flash is: the box and the magnets stand in its plane and would hide all of it but the top.
        wave(to, eye, middle, RingLight.UP, BACK, OUT_OF_THE_BOX, wave(ticks), strength);
    }

    /** Blocks from the middle of the detector to either wave, so many ticks after the collision: fast at first. */
    public static float wave(double ticks) {
        float left = 1 - (float) ticks / TICKS;
        return Mth.lerp(1 - left * left, WAVE_FROM, REACH);
    }

    /** How strong the lines of the two waves are so many ticks after the collision: how much of what is behind them they hide. */
    public static float strength(double ticks) {
        float gone = (float) ticks / TICKS;
        return WAVE_STRENGTH * (1 - gone * gone);
    }

    /** What is left of the flash so many ticks after the collision. */
    public static float bright(double ticks) {
        return 1 - BeamLight.smooth(0.5, FLASH_TICKS, ticks);
    }

    /** Blocks from the middle of the flash to its edge, so many ticks after the collision. */
    public static float flash(double ticks) {
        return ticks < FLASH_TICKS ? FLASH * (1 + 0.08F * (float) ticks) : 0;
    }

    /** A round light that turns to the eye. It ends where the ground begins, or the ground would cut it off in a hard line. */
    static void disc(LightQuads to, Vector3f at, Vector3f eye, float wide, float red, float green, float blue, float alpha) {
        Vector3f look = new Vector3f(eye).sub(at);
        if (look.lengthSquared() < 1.0E-4F) {
            return;
        }
        Vector3f side = Math.abs(look.y) > 0.99F * look.length() ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(look).normalize();
        Vector3f up = new Vector3f(look).cross(side).normalize();
        for (int cut = 0; cut < DISC_CUTS; cut += 2) {
            to.corner(at.x, at.y, at.z, red, green, blue, alpha);
            for (int next = 0; next <= 2; next++) {
                float turn = Mth.TWO_PI * (cut + next) / DISC_CUTS;
                Vector3f rim = new Vector3f(side).mul(Mth.cos(turn)).fma(Mth.sin(turn), up);
                rim.mul(rim.y * wide < -at.y ? -at.y / rim.y : wide).add(at);
                to.corner(rim.x, rim.y, rim.z, red, green, blue, 0);
            }
        }
    }

    /**
     * A ring of light round the middle, along the tube one way and along {@code other} the other. Its line turns to the eye at every place, so it is
     * as wide seen along its own plane as from before it.
     *
     * @param normal across the ring's plane
     * @param nearer blocks it is drawn before its place, towards the eye
     */
    private static void wave(LightQuads to, Vector3f eye, Vector3f middle, Vector3f other, Vector3f normal, float nearer, float wide, float strength) {
        Vector3f last = null;
        Vector3f lastSide = null;
        float lastLight = 0;
        for (int cut = 0; cut <= WAVE_CUTS; cut++) {
            float turn = Mth.TWO_PI * cut / WAVE_CUTS;
            Vector3f at = new Vector3f(middle).add(wide * Mth.cos(turn), 0, 0).fma(wide * Mth.sin(turn), other);
            Vector3f along = new Vector3f(-Mth.sin(turn), 0, 0).fma(Mth.cos(turn), other);
            float far = eye.distance(at);
            Vector3f side = RingLight.aside(at, along, eye, normal).mul(Math.max(WAVE_WIDTH, WAVE_WIDTH_A_BLOCK * far));
            // None of it below the ground, and little where it runs through the one who looks: that near it would be all there is on the screen.
            float light = strength * BeamLight.smooth(0, LEVEL, at.y) * BeamLight.smooth(1, 5, far);
            at = RingLight.forward(at, eye, nearer);
            if (last != null && lastLight + light > 0) {
                if (side.dot(lastSide) < 0) {
                    side.negate();
                }
                for (int half = -1; half <= 1; half += 2) {
                    to.corner(last.x, last.y, last.z, 0.86F, 0.97F, 1, lastLight);
                    to.corner(at.x, at.y, at.z, 0.86F, 0.97F, 1, light);
                    to.corner(at.x + half * side.x, at.y + half * side.y, at.z + half * side.z, 0.45F, 0.82F, 1, 0);
                    to.corner(last.x + half * lastSide.x, last.y + half * lastSide.y, last.z + half * lastSide.z, 0.45F, 0.82F, 1, 0);
                }
            }
            last = at;
            lastSide = side;
            lastLight = light;
        }
    }
}
