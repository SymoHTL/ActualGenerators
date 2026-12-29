package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * One fluid of a Stratum Tank and how much of it is there. A {@code FluidStack} counts in an int, which
 * ends at 2.1 million buckets, and a large tank holds more: {@link #fluid} is the kind, one millibucket
 * of it that nobody changes, and {@link #amount} counts.
 */
public record FluidLayer(FluidStack fluid, long amount) {
    /** Nothing: what a line of the window without a fluid answers. */
    public static final FluidLayer EMPTY = new FluidLayer(FluidStack.EMPTY, 0);

    public static final Codec<FluidLayer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FluidStack.fixedAmountCodec(1).fieldOf("fluid").forGetter(FluidLayer::fluid),
            Codec.LONG.fieldOf("amount").forGetter(FluidLayer::amount)
    ).apply(instance, FluidLayer::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidLayer> STREAM_CODEC = StreamCodec.composite(
            FluidStack.STREAM_CODEC, FluidLayer::fluid,
            ByteBufCodecs.VAR_LONG, FluidLayer::amount,
            FluidLayer::new);

    /** All of a stack. */
    public static FluidLayer of(FluidStack stack) {
        return new FluidLayer(stack.copyWithAmount(1), stack.getAmount());
    }

    public boolean isEmpty() {
        return fluid.isEmpty() || amount <= 0;
    }

    public boolean is(FluidStack kind) {
        return FluidStack.isSameFluidSameComponents(fluid, kind);
    }

    public FluidLayer with(long other) {
        return new FluidLayer(fluid, other);
    }

    public Component name() {
        return fluid.getHoverName();
    }

    /**
     * What the item of a Stratum Tank holds: its layers, or in one that came off before a tank could hold
     * more than an int of a fluid, its fluids.
     */
    public static List<FluidLayer> onItem(ItemStack stack) {
        return onItem(stack.get(ModDataComponents.FLUID_LAYERS.get()), stack.get(ModDataComponents.FLUIDS.get()));
    }

    /** The same from the two components, of which one is there or none. */
    static List<FluidLayer> onItem(@Nullable List<FluidLayer> layers, @Nullable List<SimpleFluidContent> old) {
        Stream<FluidLayer> held = layers != null ? layers.stream() : old == null ? Stream.empty() : old.stream().map(fluid -> of(fluid.copy()));
        return held.filter(layer -> !layer.isEmpty()).toList();
    }

    /** All of them together, and no more than a long counts. */
    public static long sum(List<FluidLayer> layers) {
        long all = 0;
        for (FluidLayer layer : layers) {
            all = LongMath.saturatedAdd(all, layer.amount());
        }
        return all;
    }

    /** A stack has no equals of its own, and two tanks that hold the same are to stack. */
    @Override
    public boolean equals(Object other) {
        return other instanceof FluidLayer layer && amount == layer.amount && is(layer.fluid);
    }

    @Override
    public int hashCode() {
        return 31 * FluidStack.hashFluidAndComponents(fluid) + Long.hashCode(amount);
    }
}
