package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.LinkPortMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A channel's name typed in a pad's window, for the pad's whole network. An empty name takes it off. */
public record SetChannelNamePayload(int containerId, int channel, String name) implements CustomPacketPayload {
    public static final Type<SetChannelNamePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "set_channel_name"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetChannelNamePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetChannelNamePayload::containerId,
            ByteBufCodecs.VAR_INT, SetChannelNamePayload::channel,
            ByteBufCodecs.stringUtf8(64), SetChannelNamePayload::name,
            SetChannelNamePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only through the pad window the player actually has open. */
    public static void handle(SetChannelNamePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            LinkPortMenu menu = ModNetwork.openWindow(context.player(), payload.containerId(), LinkPortMenu.class);
            if (menu != null) {
                menu.setChannelName(payload.channel(), payload.name());
            }
        });
    }
}
