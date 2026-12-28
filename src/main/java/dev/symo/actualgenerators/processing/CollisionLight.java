package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * What is seen of a collision, in the places of {@link PlantShape}: a flash in the detector, the tracks of what came out of it, bent by a magnetic
 * field as on the pictures of real detectors, and a ring of light that runs outwards.
 *
 * <p>Nothing of it is kept: every track follows from the number of the collision.
 */
public final class CollisionLight {
    /** Ticks a collision is seen: less than the second that is between two of one ring. */
    public static final int TICKS = 18;
    /** Blocks from the detector the ring of light and the longest track run. */
    public static final float REACH = 13;

    private static final int FLASH_TICKS = 7;
    private static final int WAVE_TICKS = 11;
    private static final int WAVE_CUTS = 40;
    private static final int DISC_CUTS = 16;
    private static final int TRACKS = 24;
    /** Pieces a track is drawn in, and one that curls up. */
    private static final int TRACK_CUTS = 14;
    private static final int CURL_CUTS = 34;
    /** Radians each of the pieces of a curl turns by: a good two times round. */
    private static final float CURL_TURN = 0.40F;
    /** The middle of the box the beams meet in is this far out of it to every side, and a bit. */
    private static final float OUT_OF_THE_BOX = 2.4F;
    private static final float ON_THE_GROUND = 0.07F;
    /** What a track may look like: gold, cyan, pink, green, orange, violet. */
    private static final int[] COLOURS = {0xFFD24A, 0x5CE6FF, 0xFF5CA8, 0x7CFF6B, 0xFF8A3C, 0xB08CFF};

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
            float bright = (1 - BeamLight.smooth(0.5, FLASH_TICKS, ticks)) * moment.flash();
            ring.detector(to, lift, 1, 1, 1, 0.95F * bright);
            Vector3f before = RingLight.forward(middle, eye, OUT_OF_THE_BOX);
            // Whoever stands right at it is not to be blinded.
            float near = Math.clamp(before.distance(eye) / 7, 0.35F, 1);
            float wide = 1 + 0.25F * (float) ticks;
            disc(to, before, eye, 4.2F * wide, 0.30F, 0.74F, 1, 0.62F * bright * near);
            disc(to, before, eye, 2.0F * wide, 1, 1, 1, 0.97F * bright * near);
        }
        if (ticks < WAVE_TICKS) {
            shockwave(to, eye, middle, (float) ticks / WAVE_TICKS, moment.flash());
        }
        tracks(to, eye, middle, (float) ticks, moment.seed(), 0.5F + 0.5F * moment.flash());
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

    /** A wall of light as high as the tube, seen by who stands on the ground, and a flat trail behind it on the ground, seen from above. */
    private static void shockwave(LightQuads to, Vector3f eye, Vector3f middle, float share, float flash) {
        float ease = 1 - (1 - share) * (1 - share);
        float wide = 1.5F + (REACH - 1.5F) * ease;
        float trail = Math.max(0.5F, wide - 0.6F - 3 * ease);
        float alpha = 0.70F * (1 - share) * (0.4F + 0.6F * flash);
        for (int cut = 0; cut < WAVE_CUTS; cut++) {
            float turn = Mth.TWO_PI * cut / WAVE_CUTS;
            float then = Mth.TWO_PI * (cut + 1) / WAVE_CUTS;
            for (int half = -1; half <= 1; half += 2) {
                wave(to, eye, middle, turn, wide, middle.y, alpha);
                wave(to, eye, middle, then, wide, middle.y, alpha);
                wave(to, eye, middle, then, wide, middle.y + half * 0.9F, 0);
                wave(to, eye, middle, turn, wide, middle.y + half * 0.9F, 0);
            }
            wave(to, eye, middle, turn, trail, ON_THE_GROUND, 0);
            wave(to, eye, middle, then, trail, ON_THE_GROUND, 0);
            wave(to, eye, middle, then, wide, ON_THE_GROUND, 0.8F * alpha);
            wave(to, eye, middle, turn, wide, ON_THE_GROUND, 0.8F * alpha);
        }
    }

    /** It is faint where it runs through the one who looks: a light that near would be all there is on the screen. */
    private static void wave(LightQuads to, Vector3f eye, Vector3f middle, float turn, float wide, float high, float alpha) {
        float x = middle.x + wide * Mth.cos(turn);
        float z = middle.z + wide * Mth.sin(turn);
        float near = alpha <= 0 ? 0 : BeamLight.smooth(1, 6, eye.distance(x, high, z));
        to.corner(x, high, z, 0.62F, 0.90F, 1, alpha * near);
    }

    private static void tracks(LightQuads to, Vector3f eye, Vector3f middle, float ticks, int hit, float bright) {
        float left = bright * (1 - BeamLight.smooth(8, TICKS, ticks));
        int seed = hit * 7919;
        for (int track = 0; track < TRACKS; track++) {
            int colour = COLOURS[(int) (hash(seed++) * COLOURS.length) % COLOURS.length];
            float forward = Mth.lerp(hash(seed++), -0.7F, 0.7F);
            float side = hash(seed++) < 0.5F ? -1 : 1;
            float wide = hash(seed++);
            float where = hash(seed++);
            float length = hash(seed++);
            if (track % 4 == 0) {
                // A slow one curls up, over the box and not into the ground: out to one side a little upwards, and round.
                float turn = Mth.lerp(where, -0.2F, 0.7F);
                track(to, eye, middle, side > 0 ? turn : Mth.PI - turn, side * CURL_TURN, Mth.lerp(wide, 1.7F, 2.8F), 0.8F, CURL_CUTS, forward, ticks, colour, left);
            } else {
                // More of them upwards and to the sides than into the ground.
                float radius = Mth.lerp(wide * wide, 5, 22);
                float reach = REACH * 0.85F * Mth.lerp(length, 0.55F, 1);
                track(to, eye, middle, Mth.lerp((track + where) / TRACKS, -0.4F, Mth.PI + 0.4F), side * reach / radius / TRACK_CUTS, radius, 0, TRACK_CUTS,
                        forward, ticks, colour, left);
            }
        }
    }

    /**
     * One track, in pieces of the same turn: round a circle upright and across the beam's box, and evenly on out of it.
     *
     * @param tighter what of its radius it loses on the way, as what gets slower does
     */
    private static void track(LightQuads to, Vector3f eye, Vector3f middle, float turn, float step, float radius, float tighter, int cuts, float forward,
                              float ticks, int colour, float bright) {
        float reach = Math.abs(step) * radius * cuts * (1 - tighter / 2);
        float head = reach * BeamLight.smooth(-3, 7, ticks);
        float end = reach * BeamLight.smooth(5, TICKS + 4, ticks);
        Vector3f at = new Vector3f(middle);
        float gone = 0;
        for (int cut = 0; cut < cuts && gone < head; cut++) {
            float across = Math.abs(step) * radius * (1 - tighter * (cut + 0.5F) / cuts);
            float then = turn + step * (cut + 0.5F);
            Vector3f along = new Vector3f(Mth.cos(then), Mth.sin(then), forward * 0.6F).mul(across);
            float from = Math.clamp((end - gone) / across, 0, 1);
            float until = Math.clamp((head - gone) / across, 0, 1);
            if (from < until) {
                Vector3f here = new Vector3f(at).fma(from, along);
                Vector3f there = new Vector3f(at).fma(until, along);
                Vector3f side = RingLight.aside(here, along, eye);
                float alpha = bright * (0.4F + 0.6F * gone / head);
                line(to, here, there, side, 0, 0.16F, colour, 0, 0.42F * alpha, 0);
                line(to, here, there, side, 0, -0.16F, colour, 0, 0.42F * alpha, 0);
                line(to, here, there, side, -0.035F, 0.035F, colour, 0.6F, alpha, alpha);
            }
            at.add(along);
            gone += across;
        }
    }

    /** A strip along a line, from so far beside it to so far, with a strength at each of its two edges. */
    private static void line(LightQuads to, Vector3f from, Vector3f next, Vector3f side, float one, float other, int colour, float white, float alpha, float then) {
        float red = Mth.lerp(white, (colour >> 16 & 255) / 255F, 1);
        float green = Mth.lerp(white, (colour >> 8 & 255) / 255F, 1);
        float blue = Mth.lerp(white, (colour & 255) / 255F, 1);
        to.corner(from.x + side.x * one, from.y + side.y * one, from.z + side.z * one, red, green, blue, alpha);
        to.corner(next.x + side.x * one, next.y + side.y * one, next.z + side.z * one, red, green, blue, alpha);
        to.corner(next.x + side.x * other, next.y + side.y * other, next.z + side.z * other, red, green, blue, then);
        to.corner(from.x + side.x * other, from.y + side.y * other, from.z + side.z * other, red, green, blue, then);
    }

    /** 0 to 1, the same for the same seed. */
    private static float hash(int seed) {
        int mixed = seed * 0x9E3779B1;
        mixed ^= mixed >>> 15;
        mixed *= 0x85EBCA77;
        mixed ^= mixed >>> 13;
        return (mixed & 0xFFFF) / 65_535.0F;
    }
}
