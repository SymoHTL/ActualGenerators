package dev.symo.actualgenerators.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.config.ServerConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Optional;

/**
 * The corners a Config Card that holds a pad was used on: one, or two and with them a box of machines
 * to put that pad on ({@code design/pads-many-machines.md}, 1). A box is of one dimension.
 */
public record PadArea(ResourceKey<Level> dimension, BlockPos first, Optional<BlockPos> second) {
    public static final Codec<PadArea> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(PadArea::dimension),
            BlockPos.CODEC.fieldOf("first").forGetter(PadArea::first),
            BlockPos.CODEC.optionalFieldOf("second").forGetter(PadArea::second)
    ).apply(instance, PadArea::new));

    public static final StreamCodec<ByteBuf, PadArea> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), PadArea::dimension,
            BlockPos.STREAM_CODEC, PadArea::first,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), PadArea::second,
            PadArea::new);

    /** How many blocks a box may have. */
    public static int mostBlocks() {
        return ServerConfig.valueOr(ServerConfig.LINK_AREA_BLOCKS, 32_768);
    }

    /** How many pads one run sets up or takes off. */
    public static int mostPads() {
        return ServerConfig.valueOr(ServerConfig.LINK_AREA_PADS, 2_048);
    }

    /** The box from the first corner to {@code to}, both of them in it. */
    public BoundingBox boxTo(BlockPos to) {
        return BoundingBox.fromCorners(first, to);
    }

    /** The box, once it has both its corners. */
    public Optional<BoundingBox> box() {
        return second.map(this::boxTo);
    }

    public long blocksTo(BlockPos to) {
        BoundingBox box = boxTo(to);
        return (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    /** Whether this is a whole box and that block is in it. */
    public boolean holds(ResourceKey<Level> where, BlockPos pos) {
        return dimension.equals(where) && box().filter(box -> box.isInside(pos)).isPresent();
    }
}
