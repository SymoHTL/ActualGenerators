package dev.symo.actualgenerators.machine;

import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

/**
 * What a machine sounds like while it works. The server says it once every {@link #BEAT_TICKS}
 * while the machine works, which is the only thing a machine at work sends to anybody; the client
 * keeps the loop going from one beat to the next and lets it fade when the beats stop.
 *
 * @param volume 0 to 1: past 1 the game would carry it further than sixteen blocks
 * @param pitch  half to double, the game's own bounds
 */
public record WorkSound(Supplier<SoundEvent> sound, float volume, float pitch) {
    /** Two seconds between beats. Not a balance number and not in the config: nobody hears it. */
    public static final int BEAT_TICKS = 40;
    /** At least a second between two strikes of one machine, however fast it works. */
    public static final int STRIKE_TICKS = 20;

    public static WorkSound of(Supplier<SoundEvent> sound, float volume) {
        return new WorkSound(sound, volume, 1.0F);
    }

    /** The same sound at a pitch that stands {@code share} (0 to 1) of the way from {@code low} to {@code high}, as an ear counts it. */
    public WorkSound at(double share, float low, float high) {
        return pitched(pitchAt(share, low, high));
    }

    /** The same sound at this pitch. */
    public WorkSound pitched(float pitch) {
        return new WorkSound(sound, volume, pitch);
    }

    public static float pitchAt(double share, float low, float high) {
        return (float) (low * Math.pow(high / low, Math.clamp(share, 0.0, 1.0)));
    }
}
