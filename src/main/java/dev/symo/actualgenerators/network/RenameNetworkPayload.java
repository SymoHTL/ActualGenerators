package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * "Call this network that" -- typed in the picker, in the network's own row. It names the network
 * and not the row: the list may be another one by the time the name is typed. The server decides
 * whether the sender may.
 */
public record RenameNetworkPayload(int containerId, UUID network, String name) implements CustomPacketPayload {
    public static final Type<RenameNetworkPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "rename_network"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RenameNetworkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameNetworkPayload::containerId,
            UUIDUtil.STREAM_CODEC, RenameNetworkPayload::network,
            ByteBufCodecs.stringUtf8(LinkNetworkManager.MAX_NAME_LENGTH), RenameNetworkPayload::name,
            RenameNetworkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only through the picker the player actually has open. */
    public static void handle(RenameNetworkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            NetworkPickerMenu menu = ModNetwork.openWindow(context.player(), payload.containerId(), NetworkPickerMenu.class);
            if (menu != null) {
                menu.rename(context.player(), payload.network(), payload.name());
            }
        });
    }
}
