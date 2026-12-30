package dev.symo.actualgenerators.machine;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.function.Consumer;

/**
 * The one way a stack of ours goes into a save and comes back out: the count beside the item,
 * never inside it.
 *
 * <p>Vanilla's stack codec refuses a count over ninety-nine, and {@code ItemStack.save} throws on
 * one. A machine slot, a hatch slot, a furnace's lot and the charge it took all hold more than
 * that once the machine works in bigger lots. The Electric Blast Furnace's largest lot is 1,575
 * steel, and until its lot was written here it could not be saved, nor sent to a player, since
 * the update packet is built from the same save (2026-12-09; gate: every balance row in
 * {@code EnergyBalanceTests} saves, syncs and loads its machine fitted and working, through
 * {@code gametest/Saves}). The shape vanilla writes, the item's own {@code id} inline, still
 * loads, so what was saved before this reads. The build refuses a stack read anywhere else
 * ({@code checkStacksAreSavedOneWay} in {@code build.gradle}).
 */
public final class OversizedStacks {
    /** NeoForge's own name for the number of slots. */
    private static final String KEY_SIZE = "Size";
    private static final int MOST_SLOTS = 256;
    /** The most stacks a saved count stands for: a damaged one was 33 million of them on the floor when its block broke. */
    public static final int MOST_STACKS = 1_024;
    private static final String KEY_ITEM = "Item";
    private static final String KEY_COUNT = "Count";
    /** The shape vanilla writes carries the item's own id inline. */
    private static final String KEY_VANILLA_ID = "id";

    private OversizedStacks() {
    }

    /** Writes {@code stack} into {@code entry}, beside whatever else the entry carries; an empty stack writes nothing. */
    public static CompoundTag write(CompoundTag entry, ItemStack stack, HolderLookup.Provider registries) {
        if (!stack.isEmpty()) {
            entry.putInt(KEY_COUNT, stack.getCount());
            entry.put(KEY_ITEM, stack.copyWithCount(1).save(registries));
        }
        return entry;
    }

    /** A tag of its own holding {@code stack}; empty for an empty stack. */
    public static CompoundTag write(ItemStack stack, HolderLookup.Provider registries) {
        return write(new CompoundTag(), stack, registries);
    }

    /** The stack {@link #write} put into {@code entry}, or the one vanilla's shape holds; empty when there is none or its item is gone. */
    public static ItemStack read(CompoundTag entry, HolderLookup.Provider registries) {
        if (entry.contains(KEY_VANILLA_ID)) {
            return ItemStack.parseOptional(registries, entry);
        }
        ItemStack stack = ItemStack.parseOptional(registries, entry.getCompound(KEY_ITEM));
        if (!stack.isEmpty()) {
            stack.setCount(Math.clamp(entry.getInt(KEY_COUNT), 1, (int) Math.min(Integer.MAX_VALUE, (long) MOST_STACKS * stack.getMaxStackSize())));
        }
        return stack;
    }

    /** Every stack that is not empty, one entry each, in order. */
    public static ListTag writeAll(Iterable<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                list.add(write(stack, registries));
            }
        }
        return list;
    }

    /** Hands every stack in {@code list} that is not empty to {@code into}, in order. */
    public static void readAll(ListTag list, HolderLookup.Provider registries, Consumer<ItemStack> into) {
        for (Tag element : list) {
            if (element instanceof CompoundTag entry) {
                ItemStack stack = read(entry, registries);
                if (!stack.isEmpty()) {
                    into.accept(stack);
                }
            }
        }
    }

    /**
     * Reads slots back, where the save has them: a machine from before it had them keeps empty ones. The
     * saved number of slots counts only upwards, for a hatch whose config had more of them. A machine asks for
     * its own slots by number, and one fewer than it has, out of a command or another mod's hands, was a crash.
     */
    public static void load(CompoundTag tag, String key, ItemStackHandler slots, HolderLookup.Provider registries) {
        load(tag, key, slots, registries, slots.getSlots());
    }

    /** The same for slots that say themselves where a save with fewer of them had each stack. */
    public static void loadNarrower(CompoundTag tag, String key, ItemStackHandler slots, HolderLookup.Provider registries) {
        load(tag, key, slots, registries, 0);
    }

    private static void load(CompoundTag tag, String key, ItemStackHandler slots, HolderLookup.Provider registries, int fewest) {
        if (tag.contains(key, Tag.TAG_COMPOUND)) {
            CompoundTag saved = tag.getCompound(key).copy();
            saved.putInt(KEY_SIZE, Math.clamp(saved.getInt(KEY_SIZE), fewest, Math.max(slots.getSlots(), MOST_SLOTS)));
            slots.deserializeNBT(registries, saved);
        }
    }
}
