package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.processing.BeamShow.Moment;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * How the hum of a Particle Collider sounds in a moment of its light ({@link BeamShow}), so that the sound keeps to
 * the speed. The clip itself is one steady chord. All that is heard to move in it is worked out here from the light
 * one sees: the pitch says how fast that goes, it is loudest when the light is nearest to the ear, once a round, and
 * it comes from where the light is. As the light becomes one band the swells go out of it, and what is left is the
 * highest note.
 *
 * <p>Without a class of the client in it: {@code BeamLightTests} listens to whole rides.
 *
 * @param swell what is left of its loudness, 1 when the light is nearest
 * @param from  where the light is, in the shape's own places
 * @param told  how far one light is told from the ring, 0 for a dark ring and for one band of light: then the hum is the whole ring's
 */
public record BeamHum(float pitch, float swell, Vector3f from, float told) {
    /** What is left of it while the light is at its farthest. */
    static final float LEAST = 0.3F;
    /** Places of the ring that are asked how far off the light can get. */
    private static final int LOOKS = 24;
    /** From the middle of a ring all of it is as far, and nothing swells: a ring counts whole where it is this many blocks farther than near. */
    private static final float SPREAD = 4;

    /** @param ear where it is heard, in the shape's own places */
    public static BeamHum of(RingLight ring, Moment moment, Vector3f ear) {
        double round = moment.round();
        float pitch = (float) Mth.clampedLerp(ParticleColliderBlockEntity.SLOWEST_PITCH, ParticleColliderBlockEntity.FASTEST_PITCH,
                moment.pace() / BeamLight.fastest(round));
        Vector3f from = ring.at(moment.phase());
        float told = moment.light() * (1 - moment.laid(round / 2));
        float nearest = Float.MAX_VALUE;
        float farthest = 0;
        for (int look = 0; look < LOOKS; look++) {
            float far = ring.at(look * round / LOOKS).distance(ear);
            nearest = Math.min(nearest, far);
            farthest = Math.max(farthest, far);
        }
        float spread = farthest - nearest;
        float away = spread <= 0 ? 0 : Math.clamp((from.distance(ear) - nearest) / spread, 0, 1);
        return new BeamHum(pitch, 1 - told * Math.min(1, spread / SPREAD) * (1 - LEAST) * Mth.sqrt(away), from, told);
    }
}
