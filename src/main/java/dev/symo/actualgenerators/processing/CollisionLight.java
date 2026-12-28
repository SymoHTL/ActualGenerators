package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import dev.symo.actualgenerators.world.LightQuads;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * <p>Nothing of it is kept: every track follows from the number of the collision.
 */
public final class CollisionLight {
    /** Ticks a collision is seen: less than the second that is between two of one ring. */
    public static final int TICKS = 14;
    /** Blocks from the middle of the detector the ring of light runs. No track comes that far. */
    public static final float REACH = 7;
    /** The most tracks of one collision, and the fewest. */
    public static final int TRACKS = 8;
    private static final int FEWEST_TRACKS = 6;
    /** Blocks of the way a track goes: most stay near the short end. */
    private static final float SHORTEST = 2.8F;
    public static final float LONGEST = 5.6F;

    private static final int FLASH_TICKS = 5;
    private static final int WAVE_TICKS = 8;
    private static final int WAVE_CUTS = 40;
    private static final int DISC_CUTS = 16;
    /** Pieces a track is drawn in, and one that curls up. */
    private static final int TRACK_CUTS = 10;
    private static final int CURL_CUTS = 22;
    private static final float CURL_RADIUS = 1.35F;
    private static final float CURL_TIGHTER = 0.6F;
    /** In one collision of so many a slow particle curls up, and in one of so many there is a warm track. */
    private static final int CURLS_IN = 4;
    private static final int WARM_IN = 3;
    /** The middle of the box the beams meet in is this far out of it to every side, and a bit. */
    private static final float OUT_OF_THE_BOX = 2.4F;
    private static final float ON_THE_GROUND = 0.07F;
    /** Blocks from the middle of a line of light to its edge: a track's core and glow, the ring's glow, the flash. */
    private static final float THIN = 0.024F;
    private static final float THIN_A_BLOCK = 0.0012F;
    private static final float GLOW = 0.09F;
    private static final float WAVE_WIDTH = 0.12F;
    private static final float FLASH = 1.05F;
    /** What a track may look like: ice blue, nearly white, the blue of the tube. The warm one is the rare one. */
    private static final int[] COLD = {0x8FDCFF, 0xE4F6FF, 0x5CC8FF};
    private static final int WARM = 0xFFB45C;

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
            ring.detector(to, lift, 0.72F, 0.92F, 1, 0.50F * bright);
            Vector3f before = RingLight.forward(middle, eye, OUT_OF_THE_BOX);
            // As large to the eye as it would be in the middle of the box: never as wide as the detector.
            float wide = flash(ticks) * before.distance(eye) / Math.max(0.1F, middle.distance(eye));
            disc(to, before, eye, wide, 0.42F, 0.82F, 1, 0.55F * bright);
            disc(to, before, eye, 0.45F * wide, 1, 1, 1, 0.95F * bright);
        }
        if (ticks < WAVE_TICKS) {
            shockwave(to, eye, middle, (float) ticks / WAVE_TICKS, moment.flash());
        }
        float left = (0.5F + 0.5F * moment.flash()) * (1 - BeamLight.smooth(5, TICKS, ticks));
        for (Track track : tracks(moment.seed())) {
            track(to, eye, middle, track, (float) ticks, left);
        }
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

    /** One thin line of light round the detector just over the ground, that turns to the eye: as thin from above as for who stands beside it. */
    private static void shockwave(LightQuads to, Vector3f eye, Vector3f middle, float share, float flash) {
        float wide = 1.5F + (REACH - 1.5F) * (1 - (1 - share) * (1 - share));
        float alpha = 0.42F * (1 - share) * (0.4F + 0.6F * flash);
        for (int cut = 0; cut < WAVE_CUTS; cut++) {
            for (int half = -1; half <= 1; half += 2) {
                wave(to, eye, middle, cut, wide, 0, alpha);
                wave(to, eye, middle, cut + 1, wide, 0, alpha);
                wave(to, eye, middle, cut + 1, wide, half * WAVE_WIDTH, 0);
                wave(to, eye, middle, cut, wide, half * WAVE_WIDTH, 0);
            }
        }
    }

    /** It is faint where it runs through the one who looks: a light that near would be all there is on the screen. */
    private static void wave(LightQuads to, Vector3f eye, Vector3f middle, int cut, float wide, float aside, float alpha) {
        float turn = Mth.TWO_PI * cut / WAVE_CUTS;
        Vector3f at = new Vector3f(middle.x + wide * Mth.cos(turn), WAVE_WIDTH + ON_THE_GROUND, middle.z + wide * Mth.sin(turn));
        float near = alpha <= 0 ? 0 : BeamLight.smooth(1, 5, eye.distance(at));
        at.fma(aside, RingLight.aside(at, new Vector3f(-Mth.sin(turn), 0, Mth.cos(turn)), eye));
        to.corner(at.x, at.y, at.z, 0.62F, 0.90F, 1, alpha * near);
    }

    /**
     * One track, in pieces of the same turn: round a circle upright and across the beam's box, and evenly on out of it.
     *
     * @param turn    where it leaves to, in radians from the right upwards
     * @param step    radians each of its pieces turns by, to either side
     * @param tighter what of its radius it loses on the way, as what gets slower does
     */
    public record Track(float turn, float step, float radius, float tighter, int cuts, float forward, int colour) {
        /** Blocks of way from the middle of the detector to its end. */
        public float length() {
            return Math.abs(step) * radius * cuts * (1 - tighter / 2);
        }

        /** Radians it bends by on its whole way. */
        public float bend() {
            return Math.abs(step) * cuts;
        }

        public boolean warm() {
            return colour == WARM;
        }

        /** The piece of it so many pieces on. */
        private Vector3f piece(int cut) {
            float then = turn + step * (cut + 0.5F);
            return new Vector3f(Mth.cos(then), Mth.sin(then), forward).normalize(Math.abs(step) * radius * (1 - tighter * (cut + 0.5F) / cuts));
        }
    }

    /** What comes out of a collision: always the same for the same number. */
    public static List<Track> tracks(int hit) {
        int seed = hit * 7919;
        int count = FEWEST_TRACKS + (int) (hash(seed++) * (TRACKS - FEWEST_TRACKS + 0.99F));
        int warm = hash(seed++) * WARM_IN < 1 ? (int) (hash(seed) * (count - 0.01F)) : -1;
        seed++;
        int curl = hash(seed++) * CURLS_IN < 1 ? count / 2 : -1;
        List<Track> tracks = new ArrayList<>(count);
        for (int track = 0; track < count; track++) {
            int colour = track == warm ? WARM : COLD[(int) (hash(seed++) * (COLD.length - 0.01F))];
            float forward = Mth.lerp(hash(seed++), -0.4F, 0.4F);
            float side = hash(seed++) < 0.5F ? -1 : 1;
            float wide = hash(seed++);
            float small = hash(seed++);
            // Spread over what is above the ground, or two of them would now and then be one thick one.
            float turn = Mth.lerp((track + 0.15F + 0.7F * hash(seed++)) / count, -0.35F, Mth.PI + 0.35F);
            if (track == curl) {
                float length = Mth.lerp(wide, 4.6F, LONGEST);
                float step = length / (CURL_RADIUS * CURL_CUTS * (1 - CURL_TIGHTER / 2));
                tracks.add(new Track(turn, side * step, CURL_RADIUS, CURL_TIGHTER, CURL_CUTS, forward, colour));
            } else {
                float length = Mth.lerp(small * small * small, SHORTEST, LONGEST);
                float radius = Mth.lerp(wide * wide, 4, 16);
                tracks.add(new Track(turn, side * length / radius / TRACK_CUTS, radius, 0, TRACK_CUTS, forward, colour));
            }
        }
        return tracks;
    }

    /** It is drawn as far before its place as the flash is, or the box would hide where all of them begin. */
    private static void track(LightQuads to, Vector3f eye, Vector3f middle, Track track, float ticks, float bright) {
        float head = track.length() * BeamLight.smooth(-2, 4, ticks);
        float end = track.length() * BeamLight.smooth(5, TICKS + 2, ticks);
        // Never thinner than a line of the screen, or it would be a row of dots from far off.
        float thin = Math.max(THIN, eye.distance(middle) * THIN_A_BLOCK);
        Vector3f at = new Vector3f(middle);
        float gone = 0;
        for (int cut = 0; cut < track.cuts() && gone < head; cut++) {
            Vector3f along = track.piece(cut);
            if (at.y + along.y < ON_THE_GROUND + GLOW) {
                // The ground would cut it off in a hard line.
                return;
            }
            float across = along.length();
            float from = Math.clamp((end - gone) / across, 0, 1);
            float until = Math.clamp((head - gone) / across, 0, 1);
            if (from < until) {
                Vector3f here = RingLight.forward(new Vector3f(at).fma(from, along), eye, OUT_OF_THE_BOX);
                Vector3f there = RingLight.forward(new Vector3f(at).fma(until, along), eye, OUT_OF_THE_BOX);
                Vector3f side = RingLight.aside(here, along, eye);
                float alpha = bright * (0.6F + 0.4F * gone / head);
                line(to, here, there, side, 0, GLOW, track.colour(), 0, 0.34F * alpha, 0);
                line(to, here, there, side, 0, -GLOW, track.colour(), 0, 0.34F * alpha, 0);
                line(to, here, there, side, -thin, thin, track.colour(), track.warm() ? 0.25F : 0.5F, 0.95F * alpha, 0.95F * alpha);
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
