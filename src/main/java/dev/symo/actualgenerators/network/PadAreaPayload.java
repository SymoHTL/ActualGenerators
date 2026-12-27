package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the open window of a Config Card's box shows now: after a press, and while its run goes on. */
public record PadAreaPayload(int containerId, PadAreaMenu.State state) implements CustomPacketPayload {
    public static final Type<PadAreaPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "pad_area"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PadAreaPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PadAreaPayload::containerId,
            PadAreaMenu.State.STREAM_CODEC, PadAreaPayload::state,
            PadAreaPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window the player still has open. */
    public static void handle(PadAreaPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PadAreaMenu menu && menu.containerId == payload.containerId()) {
                menu.update(payload.state());
            }
        });
    }
}
