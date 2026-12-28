package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.Windows;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Escape or the back key in a window that was opened out of another one: that one is wanted again. */
public record WindowBackPayload(int containerId) implements CustomPacketPayload {
    public static final Type<WindowBackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "window_back"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WindowBackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WindowBackPayload::containerId,
            WindowBackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WindowBackPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && ModNetwork.openWindow(player, payload.containerId(), AbstractContainerMenu.class) != null) {
                Windows.back(player);
            }
        });
    }
}
