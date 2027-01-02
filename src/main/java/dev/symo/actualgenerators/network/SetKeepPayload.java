package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.VoidAddOnMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** How many of each kind a Void Add-on leaves, as it was typed: a menu button carries no such number. */
public record SetKeepPayload(int containerId, long keep) implements CustomPacketPayload {
    public static final Type<SetKeepPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "set_keep"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetKeepPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetKeepPayload::containerId,
            ByteBufCodecs.VAR_LONG, SetKeepPayload::keep,
            SetKeepPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only through the window the player has open. */
    public static void handle(SetKeepPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            VoidAddOnMenu menu = ModNetwork.openWindow(context.player(), payload.containerId(), VoidAddOnMenu.class);
            if (menu != null) {
                menu.setKeep(payload.keep());
            }
        });
    }
}
