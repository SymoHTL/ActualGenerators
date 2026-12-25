package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Flow;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Live;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

/** What a network moved in the last second, for the player who has its overview open: once a second. */
public record OverviewLivePayload(int containerId, Live live) implements CustomPacketPayload {
    public static final Type<OverviewLivePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "overview_live"));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Flow>> FLOWS =
            StreamCodec.<RegistryFriendlyByteBuf, Flow, Integer, TransferKind, Long>composite(
                    ByteBufCodecs.VAR_INT, Flow::channel,
                    NetworkOverview.KIND_STREAM_CODEC, Flow::kind,
                    ByteBufCodecs.VAR_LONG, Flow::amount,
                    Flow::new).apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<List<FilterContents.Entry>>> THINGS =
            ByteBufCodecs.optional(FilterContents.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()));
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<NetworkOverview>> OVERVIEW =
            ByteBufCodecs.optional(NetworkOverview.STREAM_CODEC);

    // Twelve fields: more than composite takes, so written out.
    public static final StreamCodec<RegistryFriendlyByteBuf, OverviewLivePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                Live live = payload.live;
                buffer.writeVarInt(payload.containerId);
                buffer.writeByte(live.tab().ordinal());
                NetworkOverview.KIND_STREAM_CODEC.encode(buffer, live.kind());
                buffer.writeByte(live.channel());
                buffer.writeVarInt(live.second());
                buffer.writeVarInt(live.kept());
                FLOWS.encode(buffer, live.flows());
                buffer.writeBoolean(live.powered());
                THINGS.encode(buffer, live.things());
                buffer.writeCollection(live.amounts(), (to, amount) -> to.writeVarLong(amount));
                NetworkOverview.Injector.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, live.injectors());
                OVERVIEW.encode(buffer, live.overview());
                buffer.writeBoolean(live.refused());
            },
            buffer -> new OverviewLivePayload(buffer.readVarInt(), new Live(
                    NetworkOverviewMenu.Tab.byOrdinal(buffer.readByte()),
                    NetworkOverview.KIND_STREAM_CODEC.decode(buffer),
                    buffer.readByte(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    FLOWS.decode(buffer),
                    buffer.readBoolean(),
                    THINGS.decode(buffer),
                    buffer.readList(from -> from.readVarLong()),
                    NetworkOverview.Injector.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer),
                    OVERVIEW.decode(buffer),
                    buffer.readBoolean())));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(OverviewLivePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof NetworkOverviewMenu menu && menu.containerId == payload.containerId()) {
                menu.accept(payload.live());
            }
        });
    }
}
