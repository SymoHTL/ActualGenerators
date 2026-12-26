package dev.symo.actualgenerators.item.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * What a Tuning Drill has cut, kind by kind, the most first (Symo's concept: a drill that tunes
 * itself to what it digs, {@code design/world-storage-tools.md}, section 6).
 *
 * <p>It remembers {@link GearStats#tuningKinds} of them, and one more takes the place of the one cut
 * least: a drill is tuned to what its owner digs, not to everything it ever touched. A count stops where the drill is fully
 * tuned, so nothing on the item changes any more once it is.
 */
public record Tuning(List<Kind> kinds) {
    /** As many as the config may ask for; a longer list, out of a command, is cut: no client can be sent one. */
    private static final int MOST_KINDS = 64;
    public static final Tuning NONE = new Tuning(List.of());

    /** One kind of block and how many of it the drill has cut. */
    public record Kind(ResourceLocation block, int cut) {
        static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Kind::block),
                Codec.INT.fieldOf("cut").forGetter(Kind::cut)).apply(instance, Kind::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Kind::block, ByteBufCodecs.VAR_INT, Kind::cut, Kind::new);
    }

    public static final Codec<Tuning> CODEC = Kind.CODEC.listOf().xmap(Tuning::new, Tuning::kinds);
    public static final StreamCodec<RegistryFriendlyByteBuf, Tuning> STREAM_CODEC =
            Kind.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_KINDS)).map(Tuning::new, Tuning::kinds);

    public Tuning {
        kinds = List.copyOf(kinds.size() > MOST_KINDS ? kinds.subList(0, MOST_KINDS) : kinds);
    }

    public int cut(BlockState state) {
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        for (Kind kind : kinds) {
            if (kind.block().equals(block)) {
                return kind.cut();
            }
        }
        return 0;
    }

    /** One more of this block; the same object when the drill is fully tuned to it already. */
    public Tuning withOneMore(BlockState state, int most) {
        int cut = cut(state);
        if (cut >= most) {
            return this;
        }
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        List<Kind> next = new ArrayList<>(kinds);
        next.removeIf(kind -> kind.block().equals(block));
        while (next.size() >= GearStats.tuningKinds()) {
            next.removeLast();
        }
        int place = 0;
        while (place < next.size() && next.get(place).cut() > cut) {
            place++;
        }
        next.add(place, new Kind(block, cut + 1));
        return new Tuning(next);
    }
}
