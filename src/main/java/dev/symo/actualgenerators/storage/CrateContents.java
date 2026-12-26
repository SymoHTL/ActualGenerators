package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * What a Crate that came off holds, on its item: one kind of item, in its smallest form, and how
 * many of it. {@code shown} is the form a player is told it in and {@code each} what one of that
 * is worth in the smallest: a client has no table of {@link ItemFamily families} to ask.
 */
public record CrateContents(ItemStack item, long count, ItemStack shown, long each) {
    public static final Codec<CrateContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(CrateContents::item),
            Codec.LONG.fieldOf("count").forGetter(CrateContents::count),
            ItemStack.SINGLE_ITEM_CODEC.optionalFieldOf("shown").forGetter(CrateContents::shownApart),
            Codec.LONG.fieldOf("each").forGetter(CrateContents::each)
    ).apply(instance, CrateContents::read));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrateContents> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, CrateContents::item,
            ByteBufCodecs.VAR_LONG, CrateContents::count,
            ByteBufCodecs.optional(ItemStack.STREAM_CODEC), CrateContents::shownApart,
            ByteBufCodecs.VAR_LONG, CrateContents::each,
            CrateContents::read);

    private static CrateContents read(ItemStack item, long count, Optional<ItemStack> shown, long each) {
        return new CrateContents(item, count, shown.orElse(item), each);
    }

    /**
     * The shown form where it is not the smallest itself. Written only then: what a stack holds would
     * stand there twice, and twice again in every Crate that one is carried in.
     */
    private Optional<ItemStack> shownApart() {
        return ItemStack.isSameItemSameComponents(item, shown) ? Optional.empty() : Optional.of(shown);
    }

    /** Things looked through before a stack counts as holding a full Crate: nothing a player packs comes near. */
    private static final int LOOKED_THROUGH = 4_096;

    /** Whether a stack is a full Crate or carries one, however deep: in a shulker box, in a bundle in one. */
    public static boolean isInside(ItemStack stack) {
        Deque<ItemStack> left = new ArrayDeque<>();
        left.add(stack);
        for (int seen = 0; !left.isEmpty(); seen++) {
            ItemStack next = left.poll();
            if (seen >= LOOKED_THROUGH || next.has(ModDataComponents.CRATE.get())) {
                return true;
            }
            ItemContainerContents box = next.get(DataComponents.CONTAINER);
            if (box != null) {
                box.nonEmptyItems().forEach(left::add);
            }
            BundleContents bundle = next.get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) {
                bundle.items().forEach(left::add);
            }
        }
        return false;
    }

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
