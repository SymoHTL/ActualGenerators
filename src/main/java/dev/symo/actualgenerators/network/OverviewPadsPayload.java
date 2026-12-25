package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Pads of an open network overview that are new, changed or gone, for the player who has it open. */
public record OverviewPadsPayload(int containerId, List<NetworkOverviewMenu.Row> rows) implements CustomPacketPayload {
    public static final Type<OverviewPadsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "overview_pads"));

    private static final StreamCodec<RegistryFriendlyByteBuf, NetworkOverviewMenu.Row> ROW = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NetworkOverviewMenu.Row::index,
            ByteBufCodecs.optional(NetworkOverview.Pad.STREAM_CODEC), NetworkOverviewMenu.Row::pad,
            NetworkOverviewMenu.Row::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, OverviewPadsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OverviewPadsPayload::containerId,
            ROW.apply(ByteBufCodecs.list()), OverviewPadsPayload::rows,
            OverviewPadsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(OverviewPadsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof NetworkOverviewMenu menu && menu.containerId == payload.containerId()) {
                menu.acceptPads(payload.rows());
            }
        });
    }
}
