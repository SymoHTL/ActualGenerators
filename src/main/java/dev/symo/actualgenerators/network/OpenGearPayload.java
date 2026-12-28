package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.GearMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The key for the window of a tool or of the Arc Suit was pressed. It says nothing more: which of the player's own things
 * that opens is looked up here, so there is nothing in it to name wrongly.
 */
public record OpenGearPayload() implements CustomPacketPayload {
    public static final Type<OpenGearPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "open_gear"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenGearPayload> STREAM_CODEC = StreamCodec.unit(new OpenGearPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenGearPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() && !GearMenu.openAtHand(player)) {
                player.displayClientMessage(Component.translatable("message.actualgenerators.gear.nothing_at_hand"), true);
            }
        });
    }
}
