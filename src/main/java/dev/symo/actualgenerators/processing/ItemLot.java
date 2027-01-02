package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The items of the lot a multiblock is at. Consume first: what a lot takes leaves the input
 * hatches when it starts and is kept here until its work is done, and what it makes goes into the
 * output hatches when it ends. So a controller broken before the work is done gives back what it
 * took and never what it was to make: until 2026-12-19 the Crude Blast Furnace spilled the steel
 * a tick into the lot, and breaking it early was a way around the work.
 */
final class ItemLot {
    /** What the lot took, until its work is done; then empty. */
    private final List<ItemStack> charge = new ArrayList<>();
    /** What the lot will put into the output hatches when it ends; empty between lots. */
    private final List<ItemStack> pending = new ArrayList<>();

    /** Takes what this many operations need out of the input hatches, and owes what they make. */
    void start(HatchItemView inputs, List<SizedIngredient> ingredients, List<ItemStack> results, int operations) {
        for (SizedIngredient ingredient : ingredients) {
            inputs.take(ingredient.ingredient(), ingredient.count() * operations, charge::add);
        }
        for (ItemStack result : results) {
            pending.add(result.copyWithCount(result.getCount() * operations));
        }
    }

    /** What the running lot brings out beside what its recipe makes. */
    void owe(ItemStack extra) {
        if (!extra.isEmpty()) {
            pending.add(extra);
        }
    }

    /** What the lot took while its work is not done; for the looks of it. */
    List<ItemStack> charge() {
        return charge;
    }

    /** The work is done: from here the lot owes its products, and what is left of the items it used up. */
    void workDone() {
        charge.stream().map(Remainders::of).filter(left -> !left.isEmpty()).forEach(pending::add);
        charge.clear();
    }

    /**
     * Brings out what it owes; room was there when the lot started, and what {@code out} gives back stays owed. The lot lets go of a
     * product before it is handed over: a controller that is broken in the middle of it does not drop it too.
     */
    void deliver(UnaryOperator<ItemStack> out) {
        List<ItemStack> made = List.copyOf(pending);
        pending.clear();
        for (ItemStack stack : made) {
            ItemStack left = out.apply(stack);
            if (!left.isEmpty()) {
                pending.add(left);
            }
        }
    }

    boolean holdsCharge() {
        return !charge.isEmpty();
    }

    /** It took something and will bring nothing: the mod its products came from is gone. */
    boolean isForNothing() {
        return pending.isEmpty() && !charge.isEmpty();
    }

    /** What the lot owes the output hatches. */
    List<ItemStack> owed() {
        return pending;
    }

    /** What falls out with the controller: what the lot took while the work is not {@code done}, what it made once it is. */
    void takeLeavings(boolean done, Consumer<ItemStack> to) {
        List.copyOf(done ? pending : charge).forEach(to);
        clear();
    }

    /** The lot is called off: it makes nothing any more. */
    void callOff() {
        pending.clear();
    }

    void clear() {
        charge.clear();
        pending.clear();
    }

    /** A lot is 1,575 steel in the largest furnace, and vanilla's stack codec stops at 99. */
    void save(CompoundTag tag, String pendingKey, String chargeKey, HolderLookup.Provider registries) {
        tag.put(pendingKey, OversizedStacks.writeAll(pending, registries));
        tag.put(chargeKey, OversizedStacks.writeAll(charge, registries));
    }

    void load(CompoundTag tag, String pendingKey, String chargeKey, HolderLookup.Provider registries) {
        clear();
        OversizedStacks.readAll(tag.getList(pendingKey, Tag.TAG_COMPOUND), registries, pending::add);
        OversizedStacks.readAll(tag.getList(chargeKey, Tag.TAG_COMPOUND), registries, charge::add);
    }
}
