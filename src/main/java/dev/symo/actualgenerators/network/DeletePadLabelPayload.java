package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The bin of a label in a pad's window, pressed the second time: the label goes off every pad of the
 * pad's network. By name, since the list a window shows is the one it opened with.
 */
public record DeletePadLabelPayload(int containerId, String label) implements CustomPacketPayload {
    public static final Type<DeletePadLabelPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "delete_pad_label"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DeletePadLabelPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeletePadLabelPayload::containerId,
            ByteBufCodecs.stringUtf8(64), DeletePadLabelPayload::label,
            DeletePadLabelPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only through the pad window the player actually has open. */
    public static void handle(DeletePadLabelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            LogicPadMenu menu = ModNetwork.openWindow(context.player(), payload.containerId(), LogicPadMenu.class);
            if (menu != null) {
                menu.deleteLabel(payload.label());
            }
        });
    }
}
