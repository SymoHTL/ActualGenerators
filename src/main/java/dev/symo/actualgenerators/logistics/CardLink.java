package dev.symo.actualgenerators.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.network.ClientTag;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What ties a Config Card to a storage system of another mod, so that what it sets up is paid out of that system too: which mod's,
 * and the block the card was linked at. Whether the system lets this player in is asked every time ({@link LinkedSystems}).
 *
 * @param system the name {@link LinkedSystems.Kind#id} gives that mod's systems
 */
public record CardLink(String system, GlobalPos at) {
    public static final Codec<CardLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ClientTag.LINE.fieldOf("system").forGetter(CardLink::system),
            GlobalPos.CODEC.fieldOf("at").forGetter(CardLink::at)
    ).apply(instance, CardLink::new));

    public static final StreamCodec<ByteBuf, CardLink> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CardLink::system,
            GlobalPos.STREAM_CODEC, CardLink::at,
            CardLink::new);
}
