package dev.symo.actualgenerators.gametest;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.zip.Deflater;
import javax.management.JMException;
import javax.management.ObjectName;

/**
 * What something weighs that stands in a world: the objects that live on the server, and the bytes a player is sent. For a step
 * of a benchmark that is over, since a look takes longer than many ticks.
 */
final class Weights {
    /** A server's own default: what is smaller goes out as it is. */
    private static final int PACKED_FROM = 256;

    /** {@code bytes}: as they are written; {@code packed}: as they go over the wire. */
    record Sent(long packets, long bytes, long packed) {
        static final Sent NOTHING = new Sent(0, 0, 0);

        Sent and(Sent more) {
            return new Sent(packets + more.packets, bytes + more.bytes, packed + more.packed);
        }
    }

    private Weights() {
    }

    /**
     * Bytes of every object something still holds on to, counted one by one by the Java machine after it has thrown away the rest.
     * Twice, since the first look lets go of what was only weakly held.
     */
    static long live() {
        histogram();
        return histogram();
    }

    private static long histogram() {
        try {
            String text = (String) ManagementFactory.getPlatformMBeanServer().invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"),
                    "gcClassHistogram", new Object[] {null}, new String[] {String[].class.getName()});
            // The last line: "Total  <objects>  <bytes>".
            String[] total = text.strip().substring(text.strip().lastIndexOf('\n') + 1).trim().split("\\s+");
            if (total.length < 3 || !total[0].equals("Total")) {
                throw new GameTestAssertException("the rig: no total in the count of all objects: " + String.join(" ", total));
            }
            return Long.parseLong(total[2]);
        } catch (JMException e) {
            throw new GameTestAssertException("the rig: this Java does not count its objects: " + e);
        }
    }

    /** What a player is sent of those chunks on arriving: the blocks, and what every block entity in them tells. */
    static Sent chunks(ServerLevel level, List<ChunkPos> chunks) {
        Sent all = Sent.NOTHING;
        for (ChunkPos chunk : chunks) {
            all = all.and(of(level.registryAccess(), new ClientboundLevelChunkWithLightPacket(level.getChunk(chunk.x, chunk.z), level.getLightEngine(), null, null)));
        }
        return all;
    }

    static Sent of(RegistryAccess registries, Packet<?> packet) {
        if (packet instanceof BundlePacket<?> bundle) {
            Sent all = Sent.NOTHING;
            for (Packet<?> part : bundle.subPackets()) {
                all = all.and(of(registries, part));
            }
            return all;
        }
        ByteBuf buffer = Unpooled.buffer();
        try {
            codec(registries).encode(buffer, packet);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return new Sent(1, bytes.length, bytes.length < PACKED_FROM ? bytes.length : packed(bytes));
        } finally {
            buffer.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static StreamCodec<ByteBuf, Packet<?>> codec(RegistryAccess registries) {
        return (StreamCodec<ByteBuf, Packet<?>>) (Object) GameProtocols.CLIENTBOUND_TEMPLATE
                .bind(RegistryFriendlyByteBuf.decorator(registries, ConnectionType.NEOFORGE)).codec();
    }

    private static long packed(byte[] bytes) {
        Deflater deflater = new Deflater();
        try {
            deflater.setInput(bytes);
            deflater.finish();
            byte[] into = new byte[8192];
            long length = 0;
            while (!deflater.finished()) {
                length += deflater.deflate(into);
            }
            return length;
        } finally {
            deflater.end();
        }
    }
}
