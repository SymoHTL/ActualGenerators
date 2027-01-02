package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.machine.SoundPlace;
import dev.symo.actualgenerators.registry.ModSounds;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Vector3f;

/** Something befell a black hole, for everybody who could see it: the flash and the shaking ground. A picture and nothing else. */
public record HoleEventPayload(Vector3f at, Kind kind) implements CustomPacketPayload {
    /** What befell it. Its place in this list goes over the wire. */
    public enum Kind {
        BORN, BROKE_OUT, FELL_IN, FADED;

        private static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
                number -> values()[Math.clamp(number, 0, values().length - 1)], Kind::ordinal);

        private SoundEvent sound() {
            return switch (this) {
                case BORN -> ModSounds.HOLE_BORN.get();
                case BROKE_OUT -> ModSounds.HOLE_BREAKS_OUT.get();
                case FELL_IN, FADED -> ModSounds.HOLE_ENDS.get();
            };
        }
    }

    /** How far off its light is still seen, in blocks. */
    public static final double SEEN_FROM = 192;

    public static final Type<HoleEventPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "hole_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoleEventPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VECTOR3F, HoleEventPayload::at, Kind.STREAM_CODEC, HoleEventPayload::kind, HoleEventPayload::new);

    /**
     * Tells everybody near, and lets them hear it.
     *
     * @param near so many blocks from it the sound does not fade yet
     */
    public static void tell(ServerLevel level, Vec3 at, Kind kind, double near) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, SEEN_FROM, new HoleEventPayload(at.toVector3f(), kind));
        level.playSound(null, at.x, at.y, at.z, new SoundPlace(at, near).sent(kind.sound()), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(HoleEventPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showHoleEvent(payload));
    }
}
