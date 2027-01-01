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
 * A pad as it is now and everything it is set to, for a player who has its window open. The block's own update tells only
 * what is seen of the pad in the world ({@link dev.symo.actualgenerators.logistics.LogicPadBlockEntity#tagOf}).
 */
public record OpenPadPayload(int containerId, CompoundTag pad) implements CustomPacketPayload {
    public static final Type<OpenPadPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "open_pad"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenPadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenPadPayload::containerId,
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, OpenPadPayload::pad,
            OpenPadPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(OpenPadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof LogicPadMenu menu && menu.containerId == payload.containerId()) {
                menu.acceptPad(payload.pad());
            }
        });
    }
}
