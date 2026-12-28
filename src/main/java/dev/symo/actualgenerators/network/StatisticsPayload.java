package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.menu.StatisticsMenu.Told;
import dev.symo.actualgenerators.stats.Range;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What an open statistics window shows, for the player who has it open: once a second, and at once after a click. */
public record StatisticsPayload(int containerId, Told told) implements CustomPacketPayload {
    public static final Type<StatisticsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "statistics"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Row> ROW = StreamCodec.of(
            (buffer, row) -> {
                buffer.writeVarInt(row.id());
                buffer.writeByte(row.place());
                buffer.writeByte(row.pick());
                buffer.writeByte(row.why());
                buffer.writeByte(row.columns().length);
                for (long column : row.columns()) {
                    buffer.writeVarLong(column);
                }
            },
            buffer -> {
                int id = buffer.readVarInt();
                byte place = buffer.readByte();
                byte pick = buffer.readByte();
                byte why = buffer.readByte();
                long[] columns = new long[buffer.readUnsignedByte()];
                for (int column = 0; column < columns.length; column++) {
                    columns[column] = buffer.readVarLong();
                }
                return new Row(id, place, pick, why, columns);
            });
    private static final StreamCodec<RegistryFriendlyByteBuf, Name> NAME = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Name::id,
            FilterContents.Entry.STREAM_CODEC, Name::picture,
            ByteBufCodecs.STRING_UTF8, Name::label,
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), Name::at,
            Name::new);

    // Eight fields: more than composite takes, so written out.
    public static final StreamCodec<RegistryFriendlyByteBuf, StatisticsPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                Told told = payload.told;
                buffer.writeVarInt(payload.containerId);
                buffer.writeByte(told.page().ordinal());
                buffer.writeByte(told.range().ordinal());
                buffer.writeVarInt(told.scroll());
                buffer.writeVarInt(told.scrolls());
                buffer.writeVarInt(told.second());
                buffer.writeVarInt(told.standing());
                ROW.apply(ByteBufCodecs.list()).encode(buffer, told.rows());
                NAME.apply(ByteBufCodecs.list()).encode(buffer, told.names());
            },
            buffer -> new StatisticsPayload(buffer.readVarInt(), new Told(
                    Page.byOrdinal(buffer.readByte()),
                    Range.byOrdinal(buffer.readByte()),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    ROW.apply(ByteBufCodecs.list()).decode(buffer),
                    NAME.apply(ByteBufCodecs.list()).decode(buffer))));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(StatisticsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof StatisticsMenu menu && menu.containerId == payload.containerId()) {
                menu.accept(payload.told());
            }
        });
    }
}
