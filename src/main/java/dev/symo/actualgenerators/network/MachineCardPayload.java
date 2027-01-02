package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the open window of a Config Card on a machine shows after a press. */
public record MachineCardPayload(int containerId, MachineCardMenu.State state) implements CustomPacketPayload {
    public static final Type<MachineCardPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "machine_card"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineCardPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MachineCardPayload::containerId,
            MachineCardMenu.State.STREAM_CODEC, MachineCardPayload::state,
            MachineCardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window the player still has open. */
    public static void handle(MachineCardPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof MachineCardMenu menu && menu.containerId == payload.containerId()) {
                menu.update(payload.state());
            }
        });
    }
}
