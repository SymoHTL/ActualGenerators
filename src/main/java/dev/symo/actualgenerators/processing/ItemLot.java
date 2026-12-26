package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * The items of the lot a multiblock is at. Consume first: what a lot takes leaves the input
 * hatches when it starts and is kept here until its work is done, and what it makes goes into the
 * output hatches when it ends. So a controller broken before the work is done gives back what it
 * took and never what it was to make: until 2026-12-19 the Crude Blast Furnace spilled the steel
 * a tick into the lot (Symo, 2026-12-18: "breaking a multiblock while its working drops the
 * finished output, this could be abused, it should drop the inputs").
 */
final class ItemLot {
    /** What the lot took, until its work is done; then empty. */
    private final List<ItemStack> charge = new ArrayList<>();
    /** What the lot will put into the output hatches when it ends; empty between lots. */
    private final List<ItemStack> pending = new ArrayList<>();

    /** How many operations' results the output hatches have room for, {@code upTo} at most. */
    static int roomFor(HatchItemView outputs, List<ItemStack> results, int upTo) {
        int room = upTo;
        for (ItemStack result : results) {
            room = Math.min(room, outputs.roomFor(result) / Math.max(1, result.getCount()));
        }
        return room;
    }

    /** Takes what this many operations need out of the input hatches, and owes what they make. */
    void start(HatchItemView inputs, List<SizedIngredient> ingredients, List<ItemStack> results, int operations) {
        for (SizedIngredient ingredient : ingredients) {
            inputs.take(ingredient.ingredient(), ingredient.count() * operations, charge::add);
        }
        for (ItemStack result : results) {
            pending.add(result.copyWithCount(result.getCount() * operations));
        }
    }

    /** The work is done: from here the lot owes its products and nothing else. */
    void workDone() {
        charge.clear();
    }

    /** Puts what it owes into the output hatches; room was there when the lot started, and what does not fit now stays owed. */
    void deliver(HatchItemView outputs) {
        pending.replaceAll(stack -> ItemHandlerHelper.insertItem(outputs, stack, false));
        pending.removeIf(ItemStack::isEmpty);
    }

    boolean holdsCharge() {
        return !charge.isEmpty();
    }

    /** What the lot owes the output hatches. */
    List<ItemStack> owed() {
        return pending;
    }

    /** What falls out with the controller: what the lot took while the work is not {@code done}, what it made once it is. */
    List<ItemStack> leavings(boolean done) {
        return done ? pending : charge;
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
