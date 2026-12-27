package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * How much there is of everything, thing by thing: items with what is inside of them, and fluids, a full bucket being a
 * bucket and its thousand. Two tallies of a closed world are equal, whatever was moved in between.
 */
final class Tally {
    private final Map<String, Long> all;
    /** The first stack past what one stack of it may hold, where nothing may be larger. */
    private String tooLarge;

    Tally() {
        all = new TreeMap<>();
    }

    Tally(Tally from) {
        all = new TreeMap<>(from.all);
        tooLarge = from.tooLarge;
    }

    void add(ItemStack stack) {
        add(stack, 1);
    }

    /** The same for a place that may hold no more than the item's own stack: a hand, a player's slot, the floor. */
    void addPiece(ItemStack stack, String where) {
        add(stack, 1);
        if (stack.getCount() > stack.getMaxStackSize()) {
            tooLarge = stack + " in one piece " + where;
        }
    }

    private void add(ItemStack stack, long times) {
        if (stack.isEmpty()) {
            return;
        }
        long many = times * stack.getCount();
        if (stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            merge(BuiltInRegistries.ITEM.getKey(Items.BUCKET).toString(), many);
            merge(fluid(new FluidStack(bucket.content, 1)), many * FluidType.BUCKET_VOLUME);
            return;
        }
        merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), many);
        for (var part : List.of(ModDataComponents.SLOTS.get(), DataComponents.CONTAINER)) {
            stack.getOrDefault(part, ItemContainerContents.EMPTY).nonEmptyItems().forEach(inside -> add(inside, many));
        }
        stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).items().forEach(inside -> add(inside, many));
    }

    void add(FluidStack fluid) {
        if (!fluid.isEmpty()) {
            merge(fluid(fluid), fluid.getAmount());
        }
    }

    /** Something counted in a measure of its own, a metal in nuggets. */
    void add(String what, long many) {
        if (many != 0) {
            merge(what, many);
        }
    }

    void addAll(Tally more) {
        more.all.forEach(this::merge);
    }

    /** What went out of the world on purpose: a tank's block broken with something in it. */
    void take(FluidStack fluid) {
        if (!fluid.isEmpty()) {
            merge(fluid(fluid), -fluid.getAmount());
        }
    }

    /** Of this fluid there may be less from here on, never more. */
    void fallTo(Tally now, Fluid fluid) {
        String what = fluid(new FluidStack(fluid, 1));
        long gone = all.getOrDefault(what, 0L) - now.all.getOrDefault(what, 0L);
        if (gone > 0) {
            merge(what, -gone);
        }
    }

    private static String fluid(FluidStack fluid) {
        return "mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid());
    }

    private void merge(String what, long many) {
        // Nothing left is the same as never there.
        all.merge(what, many, (one, other) -> one + other == 0 ? null : one + other);
    }

    String tooLarge() {
        return tooLarge;
    }

    /** What is more or less than in {@code before}: "thing=was -> is" for each. */
    String since(Tally before) {
        Map<String, String> lines = new TreeMap<>();
        Map<String, Long> either = new TreeMap<>(before.all);
        either.putAll(all);
        for (String what : either.keySet()) {
            long was = before.all.getOrDefault(what, 0L);
            long is = all.getOrDefault(what, 0L);
            if (was != is) {
                lines.put(what, was + " -> " + is);
            }
        }
        return lines.toString();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Tally tally && all.equals(tally.all);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(all);
    }

    @Override
    public String toString() {
        return all.toString();
    }
}
