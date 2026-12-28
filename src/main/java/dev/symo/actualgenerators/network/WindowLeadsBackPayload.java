package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.Windows;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The window with this id was opened out of another one, and leads back to it. */
public record WindowLeadsBackPayload(int containerId) implements CustomPacketPayload {
    public static final Type<WindowLeadsBackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "window_leads_back"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WindowLeadsBackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WindowLeadsBackPayload::containerId,
            WindowLeadsBackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WindowLeadsBackPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu.containerId == payload.containerId()) {
                Windows.markLeadingBack(context.player().containerMenu);
            }
        });
    }
}
