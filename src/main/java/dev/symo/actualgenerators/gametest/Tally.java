package dev.symo.actualgenerators.gametest;

import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.minecraft.server.level.ServerLevel;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.CrateContents;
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
    /** The world whose recipes say what is a piece of what; null where every item counts as itself. */
    private final @Nullable ServerLevel recipes;
    /** The first stack past what one stack of it may hold, where nothing may be larger. */
    private String tooLarge;

    Tally() {
        this((ServerLevel) null);
    }

    private Tally(@Nullable ServerLevel recipes) {
        this.all = new TreeMap<>();
        this.recipes = recipes;
    }

    Tally(Tally from) {
        all = new TreeMap<>(from.all);
        recipes = from.recipes;
        tooLarge = from.tooLarge;
    }

    /** One that counts a metal in its smallest piece: a Crate hands out ingots where a block went in. */
    static Tally inSmallestPieces(ServerLevel level) {
        return new Tally(level);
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
        addPieces(stack, many);
        CrateContents crate = stack.get(ModDataComponents.CRATE.get());
        if (crate != null) {
            // A filled bucket or a tank in there counts like one anywhere else.
            add(crate.item().copyWithCount(1), many * crate.count());
        }
        for (SimpleFluidContent fluid : stack.getOrDefault(ModDataComponents.FLUIDS.get(), List.<SimpleFluidContent>of())) {
            if (!fluid.isEmpty()) {
                add(fluid(fluid.copy()), many * fluid.getAmount());
            }
        }
        for (var part : List.of(ModDataComponents.SLOTS.get(), DataComponents.CONTAINER)) {
            stack.getOrDefault(part, ItemContainerContents.EMPTY).nonEmptyItems().forEach(inside -> add(inside, many));
        }
        stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).items().forEach(inside -> add(inside, many));
    }

    private void addPieces(ItemStack stack, long many) {
        ItemFamily family = recipes == null || stack.isEmpty() ? null : ItemFamily.of(recipes, stack);
        if (family == null || family.forms().size() == 1) {
            add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), many);
        } else {
            add("the smallest of " + family.forms().stream().map(form -> BuiltInRegistries.ITEM.getKey(form.getItem()).getPath()).sorted().toList(),
                    many * family.unit(family.formOf(stack)));
        }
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

    long many(String what) {
        return all.getOrDefault(what, 0L);
    }

    void addAll(Tally more) {
        more.all.forEach(this::merge);
    }

    /** What was piped out of the place that is counted. */
    void take(ItemStack stack) {
        add(stack, -1);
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
