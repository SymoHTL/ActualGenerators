package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.processing.BeamNews;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What the Particle Collider with its controller there does just now, for whoever sees it: the light in its tube. A picture and nothing
 * else: a lost one is made good by the next, two seconds later at most.
 */
public record BeamPayload(BlockPos controller, BeamNews news) implements CustomPacketPayload {
    public static final Type<BeamPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "beam"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BeamPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BeamPayload::controller, BeamNews.STREAM_CODEC, BeamPayload::news, BeamPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(BeamPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showBeam(payload));
    }
}
