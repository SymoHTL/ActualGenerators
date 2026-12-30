package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The machine there has begun to work or has stood still for a while: its lights go on or off. Sent once for each, to whoever has
 * its chunk; somebody who comes later reads it off the block itself.
 */
public record WorkLightPayload(BlockPos machine, boolean on) implements CustomPacketPayload {
    public static final Type<WorkLightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "work_light"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkLightPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WorkLightPayload::machine, ByteBufCodecs.BOOL, WorkLightPayload::on, WorkLightPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(WorkLightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showWorkLight(payload));
    }
}
