package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.processing.BeamShow.Moment;
import org.joml.Vector3f;

/**
 * How the hum of a Particle Collider sounds in a moment of its light ({@link BeamShow}), so that the sound keeps to
 * the speed. The clip itself is one steady chord, and its pitch says how fast the particle is. While the light goes round slowly enough to be
 * followed the hum goes with it: a little louder when it is near the ear, and a little from its side.
 *
 * <p>Both are rounded hills that are gone by the time the light comes by once a second. A hum that got louder and softer a few times a
 * second would be a beat, and one that changed sides with every pass a knock: that is what hurts to listen to. From there on it is one
 * steady note of the whole ring. {@link Played} is what the client plays of it.
 *
 * <p>Without a class of the client in it: {@code BeamHumTests} listens to whole rides.
 *
 * @param swell what is left of its loudness, 1 when the light is nearest
 * @param from  where it is heard from, in the shape's own places
 */
public record BeamHum(float pitch, float swell, Vector3f from) {
    /** What is left of it while a slow light is at its farthest. */
    static final float LEAST = 0.5F;
    /** How far from the middle of the ring towards a slow light the hum comes from. */
    static final float WANDERS = 0.25F;
    /**
     * Blocks over the middle of the ring a hum has its place. Right in the middle a step to one side would bring all of it to the other ear; from above
     * it is in both.
     */
    public static final float OVERHEAD = 3;
    /** Rounds a second up to which the hum goes with the light as far as it ever does, and from which on it is the whole ring's. */
    private static final double FOLLOWED = 0.2;
    static final double STEADY = 0.95;
    /** Places of the ring that are asked how far off the light can get. */
    private static final int LOOKS = 24;
    /** From the middle of a ring all of it is as far, and nothing swells: a ring counts whole where it is this many blocks farther than near. */
    private static final float SPREAD = 8;

    /** @param ear where it is heard, in the shape's own places */
    public static BeamHum of(RingLight ring, Moment moment, Vector3f ear) {
        double round = moment.round();
        Vector3f light = ring.at(moment.phase());
        Vector3f over = new Vector3f(ring.middle()).add(0, OVERHEAD, 0);
        float pitch = ParticleColliderBlockEntity.pitchAt(moment.speed());
        float followed = moment.light() * (1 - BeamLight.smooth(FOLLOWED, STEADY, moment.rounds()));
        if (followed <= 0) {
            return new BeamHum(pitch, 1, over);
        }
        float nearest = Float.MAX_VALUE;
        float farthest = 0;
        for (int look = 0; look < LOOKS; look++) {
            float far = ring.at(look * round / LOOKS).distance(ear);
            nearest = Math.min(nearest, far);
            farthest = Math.max(farthest, far);
        }
        float spread = farthest - nearest;
        followed *= BeamLight.smooth(0, SPREAD, spread);
        float away = spread <= 0 ? 0 : BeamLight.smooth(nearest, farthest, light.distance(ear));
        return new BeamHum(pitch, 1 - followed * (1 - LEAST) * away, over.fma(followed * WANDERS, light.sub(ring.middle())));
    }

    /**
     * What is played of it, tick by tick. The game changes a sound once a tick, so a step too large is heard as a knock: whatever a ring does and however
     * fast somebody moves, no tick goes further than this.
     */
    public static final class Played {
        /** Of the pitch, which is 1 for the clip as it is: from the top to the bottom after a collision in a second. */
        static final float PITCH_A_TICK = 0.08F;
        /** The same on the way up, with the light in sight: what the fastest particle gets higher by in the first tick of the shortest climb there is, so no climb is ever held back. */
        static final float RISE_A_TICK = ParticleColliderBlockEntity.pitchAt(BeamSpeed.FASTEST / ParticleColliderBlockEntity.RIDE_TICKS)
                - ParticleColliderBlockEntity.SLOWEST_PITCH + 1.0E-4F;
        static final float SWELL_A_TICK = 0.025F;
        /** Blocks the place it comes from moves. */
        static final float PLACE_A_TICK = 0.3F;

        private float pitch;
        private float swell = 1;
        private final Vector3f off = new Vector3f(0, OVERHEAD, 0);

        public Played(float pitch) {
            this.pitch = pitch;
        }

        /** What a ring is heard at whose light nobody sees: all of it, from over its middle. */
        public void follow(float pitch) {
            follow(pitch, PITCH_A_TICK, 1, new Vector3f(0, OVERHEAD, 0));
        }

        /** @param wanted from the middle of the ring to where it is to come from */
        public void follow(float pitch, float swell, Vector3f wanted) {
            follow(pitch, RISE_A_TICK, swell, wanted);
        }

        private void follow(float pitch, float rise, float swell, Vector3f wanted) {
            this.pitch += Math.clamp(pitch - this.pitch, -PITCH_A_TICK, rise);
            this.swell += Math.clamp(swell - this.swell, -SWELL_A_TICK, SWELL_A_TICK);
            Vector3f way = new Vector3f(wanted).sub(off);
            off.add(way.length() > PLACE_A_TICK ? way.normalize(PLACE_A_TICK) : way);
        }

        public float pitch() {
            return pitch;
        }

        public float swell() {
            return swell;
        }

        /** From the middle of the ring to where it comes from now. */
        public Vector3f off() {
            return off;
        }
    }
}
