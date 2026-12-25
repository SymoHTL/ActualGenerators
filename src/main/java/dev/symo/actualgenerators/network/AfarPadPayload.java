package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A pad as it is now, for the player who has its window open from afar: their level may not hold
 * the block, so the update every other client gets for it does not reach them.
 */
public record AfarPadPayload(int containerId, CompoundTag pad) implements CustomPacketPayload {
    public static final Type<AfarPadPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "afar_pad"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AfarPadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AfarPadPayload::containerId,
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, AfarPadPayload::pad,
            AfarPadPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(AfarPadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof LogicPadMenu menu && menu.containerId == payload.containerId()) {
                menu.acceptPad(payload.pad());
            }
        });
    }
}
