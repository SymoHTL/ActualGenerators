package dev.symo.actualgenerators.machine;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * What of a machine a Config Card takes along to the next one, each on or off by itself in the card's window. Saved on the
 * card by its name.
 */
public enum CardPart implements StringRepresentable {
    /** What each side does, and the automatic transfer. */
    SIDES("sides"),
    /** When it works, and what a Redstone Hatch tells. */
    REDSTONE("redstone"),
    /** How it works: its area, its mode, the size it is built in. */
    WORK("work"),
    /** What it found out by itself: the recipes of a Resonance Crusher, the blocks of a Block Shifter. */
    LEARNED("learned"),
    /** The network an Energy Injector feeds. */
    NETWORK("network"),
    /** What its Filter lets through; paid with a blank Filter where the next machine has none. */
    FILTER("filter"),
    /** Every upgrade and the tier; paid one by one. */
    UPGRADES("upgrades");

    public static final Codec<CardPart> CODEC = StringRepresentable.fromEnum(CardPart::values);
    private static final CardPart[] ALL = values();
    public static final StreamCodec<ByteBuf, CardPart> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(index -> ALL[Math.floorMod(index, ALL.length)], CardPart::ordinal);

    private final String name;

    CardPart(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
