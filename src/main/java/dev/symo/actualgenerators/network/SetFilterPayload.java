package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A filter entry set from something other than a click on the add slot: a drag out of JEI, or a
 * choice made in the entry window.
 *
 * <p>The add slot is filled by a click, and a click already reaches the server. Neither of the
 * others does: nothing is on the cursor and no vanilla packet carries an entry, so this one does.
 * An index on the list replaces that entry; any other index adds one at the end.
 *
 * <p>The pad window sends it too, for a drag out of JEI onto its filter slot: the entry goes on the
 * end of the Filter in the open slot ({@link LogicPadMenu#addToOpenFilter}), and the index is unused.
 */
public record SetFilterPayload(int containerId, int index, FilterContents.Entry entry) implements CustomPacketPayload {
    public static final Type<SetFilterPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "set_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetFilterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetFilterPayload::containerId,
            ByteBufCodecs.VAR_INT, SetFilterPayload::index,
            FilterContents.Entry.STREAM_CODEC, SetFilterPayload::entry,
            SetFilterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only to the filter or pad window the player actually has open. */
    public static void handle(SetFilterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(payload, player);
            }
        });
    }

    /** The Filter's own window writes an entry on the client's copy before it is sent; the pad's waits for the server. */
    public static void apply(SetFilterPayload payload, ServerPlayer player) {
        FilterMenu filter = ModNetwork.openWindow(player, payload.containerId(), FilterMenu.class);
        LogicPadMenu pad = ModNetwork.openWindow(player, payload.containerId(), LogicPadMenu.class);
        // The whole Filter is measured for one entry.
        boolean looked = Costly.allows(player);
        if (filter != null) {
            if (!looked || !filter.setEntry(payload.index(), payload.entry())) {
                filter.refused();
            }
        } else if (pad != null && looked) {
            pad.addToOpenFilter(payload.entry());
        }
    }
}
