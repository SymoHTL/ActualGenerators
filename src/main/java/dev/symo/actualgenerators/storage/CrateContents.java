package dev.symo.actualgenerators.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What a Crate that came off holds, on its item: one kind of item, in its smallest form, and how
 * many of it. {@code shown} is the form a player is told it in and {@code each} what one of that
 * is worth in the smallest: a client has no table of {@link ItemFamily families} to ask.
 */
public record CrateContents(ItemStack item, long count, ItemStack shown, long each) {
    public static final Codec<CrateContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(CrateContents::item),
            Codec.LONG.fieldOf("count").forGetter(CrateContents::count),
            ItemStack.SINGLE_ITEM_CODEC.fieldOf("shown").forGetter(CrateContents::shown),
            Codec.LONG.fieldOf("each").forGetter(CrateContents::each)
    ).apply(instance, CrateContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrateContents> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, CrateContents::item,
            ByteBufCodecs.VAR_LONG, CrateContents::count,
            ItemStack.STREAM_CODEC, CrateContents::shown,
            ByteBufCodecs.VAR_LONG, CrateContents::each,
            CrateContents::new);

    /** How many of {@link #shown} it is, whole ones. */
    public long shownCount() {
        return count / Math.max(1, each);
    }

    /** Stacks have no equals of their own, and two Crates that hold the same are to stack. */
    @Override
    public boolean equals(Object other) {
        return other instanceof CrateContents contents && count == contents.count
                && ItemStack.isSameItemSameComponents(item, contents.item);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashItemAndComponents(item) + Long.hashCode(count);
    }
}
