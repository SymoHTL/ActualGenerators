package dev.symo.actualgenerators.logistics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a Filter's entry pictures when the game does not know it, because the mod it came from is out of the pack: the item
 * or the fluid as it was saved. The entry lets nothing through and stays on the list, and is itself again once the
 * mod is back. Read as nothing it took the whole Filter with it, and a Filter without entries is open.
 *
 * @param fluid whether it was a fluid and not an item
 * @param saved the thing as its save has it, with an id in it
 */
public record LostPicture(boolean fluid, CompoundTag saved) {
    private static final String KEY_ID = "id";

    /** Anything with an id: what has none is nothing anybody could bring back. */
    static final Codec<CompoundTag> SAVED = Codec.PASSTHROUGH.comapFlatMap(
            read -> read.convert(NbtOps.INSTANCE).getValue() instanceof CompoundTag tag && idIn(tag) != null
                    ? DataResult.success(tag.copy()) : DataResult.error(() -> "neither a thing this game knows nor one with an id"),
            tag -> new Dynamic<>(NbtOps.INSTANCE, tag.copy()));

    public static final StreamCodec<ByteBuf, LostPicture> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, LostPicture::fluid, ByteBufCodecs.COMPOUND_TAG, LostPicture::saved, LostPicture::new);

    private static @Nullable ResourceLocation idIn(CompoundTag tag) {
        String id = tag.contains(KEY_ID, Tag.TAG_STRING) ? tag.getString(KEY_ID) : "";
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    /** Its id, or null in one a client made up. */
    public @Nullable ResourceLocation id() {
        return idIn(saved);
    }

    /** Only its data is what this game cannot read: the thing itself is there. */
    boolean isKnown() {
        ResourceLocation id = id();
        return id != null && (fluid ? BuiltInRegistries.FLUID.containsKey(id) : BuiltInRegistries.ITEM.containsKey(id));
    }

    /** One that names nothing at all: air, or no fluid. */
    boolean isNothing() {
        return isKnown() && (fluid ? BuiltInRegistries.FLUID.get(id()) == Fluids.EMPTY : BuiltInRegistries.ITEM.get(id()) == Items.AIR);
    }

    /** The item without its data, or none for a fluid. */
    ItemStack item() {
        return fluid || !isKnown() || isNothing() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id()));
    }

    /** The fluid without its data, or none for an item. */
    FluidStack liquid() {
        return !fluid || !isKnown() || isNothing() ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.get(id()), 1000);
    }

    /** The same with nothing but its id. */
    LostPicture withoutData() {
        CompoundTag bare = new CompoundTag();
        bare.putString(KEY_ID, saved.getString(KEY_ID));
        return new LostPicture(fluid, bare);
    }
}
