package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.WorkSound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a Particle Collider tells those who see it: how fast its particle is, how fast it will be, and what has just happened. Said with
 * every beat of its hum and in the moment of an insertion or a collision that is heard, so the light goes with the sound.
 *
 * @param now      the speed as a share of light's
 * @param soon     the speed it will have in {@code in} ticks, after which it stays there until the next beat
 * @param in       ticks until then, one beat at most
 * @param inserted whether the particle is on its way into the collision
 * @param left     ticks until that collision if the ring goes on as it does now, nought with no batch in work: the light is a band by a share
 *                 of the way there, however long the batch is
 */
public record BeamNews(float now, float soon, int in, boolean inserted, int left, What what) {
    /** What is heard at the same time. */
    public enum What {
        NOTHING, INSERTION, COLLISION
    }

    public static final StreamCodec<ByteBuf, BeamNews> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, BeamNews::now,
            ByteBufCodecs.FLOAT, BeamNews::soon,
            ByteBufCodecs.VAR_INT, BeamNews::in,
            ByteBufCodecs.BOOL, BeamNews::inserted,
            ByteBufCodecs.VAR_INT, BeamNews::left,
            ByteBufCodecs.VAR_INT.map(what -> What.values()[Math.floorMod(what, What.values().length)], What::ordinal), BeamNews::what,
            BeamNews::new);

    /** The speed so many ticks after it was said. */
    public double speedAfter(double ticks) {
        return now + (soon - now) * Math.clamp(ticks / Math.clamp(in, 1, WorkSound.BEAT_TICKS), 0.0, 1.0);
    }
}
