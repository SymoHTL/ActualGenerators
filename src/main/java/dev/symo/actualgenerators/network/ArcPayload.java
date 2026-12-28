package dev.symo.actualgenerators.network;

import io.netty.buffer.ByteBuf;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * The arcs that were just thrown, each as the points it went through, for whoever sees them: an Arc
 * Pylon's, an Arc Cutter's, or an Arc Caster's with the barrel it left. A picture and nothing else:
 * a lost one changes nothing.
 */
public record ArcPayload(List<List<Vector3f>> arcs, Optional<Barrel> barrel) implements CustomPacketPayload {
    /** Whose Arc Caster, and in which arm. Where its tip is only the client knows that draws it. */
    public record Barrel(int shooter, boolean left) {
        private static final StreamCodec<ByteBuf, Barrel> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Barrel::shooter, ByteBufCodecs.BOOL, Barrel::left, Barrel::new);
    }

    /** Arcs that start where their first point is. */
    public ArcPayload(List<List<Vector3f>> arcs) {
        this(arcs, Optional.empty());
    }

    public static final Type<ArcPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "arcs"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VECTOR3F.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), ArcPayload::arcs,
            ByteBufCodecs.optional(Barrel.STREAM_CODEC), ArcPayload::barrel, ArcPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(ArcPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showArcs(payload));
    }
}
