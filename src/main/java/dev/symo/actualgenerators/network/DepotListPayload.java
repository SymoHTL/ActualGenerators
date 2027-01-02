package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.DepotList;
import dev.symo.actualgenerators.menu.DepotMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What changed in a Depot, for the player who has its window or its Crafting Add-on's open: a row a kind, with its
 * items only the first time, and with none left when it is gone.
 */
public record DepotListPayload(int containerId, List<DepotMenu.Row> rows) implements CustomPacketPayload {
    public static final Type<DepotListPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "depot_list"));

    private static final StreamCodec<RegistryFriendlyByteBuf, DepotMenu.Row> ROW = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DepotMenu.Row::id,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), DepotMenu.Row::forms,
            ByteBufCodecs.VAR_LONG, DepotMenu.Row::count,
            ItemStack.OPTIONAL_STREAM_CODEC, DepotMenu.Row::odd,
            // One up, so that "all of them" is no long number.
            ByteBufCodecs.VAR_INT.map(sent -> sent - 1, form -> form + 1), DepotMenu.Row::shownAs,
            DepotMenu.Row::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, DepotListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DepotListPayload::containerId,
            ROW.apply(ByteBufCodecs.list()), DepotListPayload::rows,
            DepotListPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(DepotListPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof DepotList.Window window && context.player().containerMenu.containerId == payload.containerId()) {
                window.list().update(payload.rows());
            }
        });
    }
}
