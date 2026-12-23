package dev.symo.actualgenerators.network;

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

/**
 * The arcs an Arc Pylon just threw, each as the points it went through, for whoever sees the
 * pylon. A picture and nothing else: a lost one changes nothing.
 */
public record ArcPayload(List<List<Vector3f>> arcs) implements CustomPacketPayload {
    public static final Type<ArcPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "arcs"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcPayload> STREAM_CODEC =
            ByteBufCodecs.VECTOR3F.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list())
                    .map(ArcPayload::new, ArcPayload::arcs).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(ArcPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showArcs(payload.arcs()));
    }
}
