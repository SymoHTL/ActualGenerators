package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PortFace;
import dev.symo.actualgenerators.menu.LinkPortMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A network's sixteen channel names, sent to every player with a window open on one of its pads
 * after somebody renamed a channel, so the palette says the same thing in every window.
 */
public record ChannelNamesPayload(int containerId, List<String> names) implements CustomPacketPayload {
    public static final Type<ChannelNamesPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "channel_names"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChannelNamesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChannelNamesPayload::containerId,
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(PortFace.CHANNELS)), ChannelNamesPayload::names,
            ChannelNamesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the pad window the player still has open. */
    public static void handle(ChannelNamesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof LinkPortMenu menu
                    && menu.containerId == payload.containerId()) {
                menu.acceptChannelNames(payload.names());
            }
        });
    }
}
