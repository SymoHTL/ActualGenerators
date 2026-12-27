package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * What the overview window says over its lists: whose the network is, where its centre is, how far
 * its pads reach, how many pads and injectors are on it and which channels carry something. It
 * rides the opening packet and is sent again when it is no longer what the window was told.
 *
 * <p>The pads are not in it. A network of two thousand is a list no one packet should hold, so
 * they follow as {@link Row}s, a part a tick ({@code menu/NetworkOverviewMenu}).
 */
public record NetworkOverview(UUID id, String name, int colour, LinkNetworkManager.Access access, ResourceKey<Level> home,
                              Vec3 center, LinkReach reach, int pads, int injectors, List<Channel> channels) {
    public static final NetworkOverview EMPTY = new NetworkOverview(new UUID(0, 0), "", 0,
            new LinkNetworkManager.Access("", Sharing.PRIVATE, false), Level.OVERWORLD, Vec3.ZERO, LinkReach.NONE, 0, 0, List.of());

    private static final StreamCodec<ByteBuf, Vec3> VEC3_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, vec -> vec.x,
            ByteBufCodecs.DOUBLE, vec -> vec.y,
            ByteBufCodecs.DOUBLE, vec -> vec.z,
            Vec3::new);
    private static final StreamCodec<ByteBuf, ResourceKey<Level>> DIMENSION_STREAM_CODEC =
            ResourceKey.streamCodec(Registries.DIMENSION);
    public static final StreamCodec<ByteBuf, TransferKind> KIND_STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(TransferKind::byOrdinal, TransferKind::ordinal);

    // Ten fields: more than composite takes, so written out.
    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkOverview> STREAM_CODEC = StreamCodec.of(
            (buffer, overview) -> {
                UUIDUtil.STREAM_CODEC.encode(buffer, overview.id);
                buffer.writeUtf(overview.name);
                buffer.writeInt(overview.colour);
                LinkNetworkManager.Access.STREAM_CODEC.encode(buffer, overview.access);
                DIMENSION_STREAM_CODEC.encode(buffer, overview.home);
                VEC3_STREAM_CODEC.encode(buffer, overview.center);
                LinkReach.STREAM_CODEC.encode(buffer, overview.reach);
                buffer.writeVarInt(overview.pads);
                buffer.writeVarInt(overview.injectors);
                Channel.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, overview.channels);
            },
            buffer -> new NetworkOverview(
                    UUIDUtil.STREAM_CODEC.decode(buffer),
                    buffer.readUtf(),
                    buffer.readInt(),
                    LinkNetworkManager.Access.STREAM_CODEC.decode(buffer),
                    DIMENSION_STREAM_CODEC.decode(buffer),
                    VEC3_STREAM_CODEC.decode(buffer),
                    LinkReach.STREAM_CODEC.decode(buffer),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    Channel.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer)));

    /** One link a pad has switched on: the channel, the kind, and which of its three switches are on. */
    public record Link(int channel, TransferKind kind, boolean send, boolean receive, boolean push) {
        public static final StreamCodec<ByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Link::channel,
                KIND_STREAM_CODEC, Link::kind,
                ByteBufCodecs.BOOL, Link::send,
                ByteBufCodecs.BOOL, Link::receive,
                ByteBufCodecs.BOOL, Link::push,
                Link::new);
    }

    /**
     * One pad, and the block it is on; {@code systemOff} for one on a way into a storage system that takes nothing at the
     * moment. An unloaded one is a position and a face, and nothing else is known of it.
     */
    public record Pad(GlobalPos at, Direction face, boolean loaded, boolean inReach, boolean paused, boolean systemOff, Block host,
                      List<Link> links, String label) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Block> BLOCK_STREAM_CODEC =
                ByteBufCodecs.registry(Registries.BLOCK);

        /** Nine fields: more than {@code composite} takes, so written out. */
        public static final StreamCodec<RegistryFriendlyByteBuf, Pad> STREAM_CODEC = StreamCodec.of(
                (buffer, pad) -> {
                    GlobalPos.STREAM_CODEC.encode(buffer, pad.at);
                    Direction.STREAM_CODEC.encode(buffer, pad.face);
                    buffer.writeByte((pad.loaded ? 1 : 0) | (pad.inReach ? 2 : 0) | (pad.paused ? 4 : 0) | (pad.systemOff ? 8 : 0));
                    BLOCK_STREAM_CODEC.encode(buffer, pad.host);
                    Link.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, pad.links);
                    ByteBufCodecs.STRING_UTF8.encode(buffer, pad.label);
                },
                buffer -> {
                    GlobalPos at = GlobalPos.STREAM_CODEC.decode(buffer);
                    Direction face = Direction.STREAM_CODEC.decode(buffer);
                    int flags = buffer.readByte();
                    return new Pad(at, face, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0,
                            BLOCK_STREAM_CODEC.decode(buffer),
                            Link.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer),
                            ByteBufCodecs.STRING_UTF8.decode(buffer));
                });

        /** A pad whose chunk is away. */
        public static Pad away(PadRef ref) {
            return new Pad(ref.at(), ref.face(), false, false, false, false, Blocks.AIR, List.of(), "");
        }
    }

    /** One injector, with what it holds and what the last second's sends took out of it, when it is loaded. */
    public record Injector(GlobalPos at, boolean loaded, long stored, long capacity, long paid) {
        public static final StreamCodec<ByteBuf, Injector> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Injector::at,
                ByteBufCodecs.BOOL, Injector::loaded,
                ByteBufCodecs.VAR_LONG, Injector::stored,
                ByteBufCodecs.VAR_LONG, Injector::capacity,
                ByteBufCodecs.VAR_LONG, Injector::paid,
                Injector::new);
    }

    /** One channel that carries something: its kinds as a bitmask, and what the network calls it, empty for nothing. */
    public record Channel(int channel, int kinds, String name) {
        public static final StreamCodec<ByteBuf, Channel> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Channel::channel,
                ByteBufCodecs.VAR_INT, Channel::kinds,
                ByteBufCodecs.STRING_UTF8, Channel::name,
                Channel::new);

        public boolean carries(TransferKind kind) {
            return (kinds & ChannelSettings.bit(kind)) != 0;
        }

        /**
         * How many of the listed pads send and receive on this channel, of any kind it carries: a
         * pad that does both is in both. Unloaded pads are in neither.
         */
        public Users users(Collection<Pad> pads) {
            int senders = 0;
            int receivers = 0;
            for (Pad pad : pads) {
                boolean sends = false;
                boolean receives = false;
                for (Link link : pad.links) {
                    if (link.channel == channel) {
                        sends |= PadLook.sends(link, carries(link.kind));
                        receives |= PadLook.receives(link, carries(link.kind));
                    }
                }
                senders += sends ? 1 : 0;
                receivers += receives ? 1 : 0;
            }
            return new Users(senders, receivers);
        }
    }

    public record Users(int senders, int receivers) {
    }
}
