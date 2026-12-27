package dev.symo.actualgenerators.logistics;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What a receiving pad knows of its block, for the pads on the same block that send to it: which slot is the place
 * of the thing that lies in it, and which fluid went out of the block and came straight back. Such a thing is left
 * where it is ({@link OwnBlock}). Never saved: after a load the block is asked again.
 */
final class Shelves {
    /** One slot with the thing whose place it is, as long as the pad's filter says the same of that thing. */
    private record Shelf(ItemStack thing, FilterRule under) {
    }

    private @Nullable Object store;
    /** By the slot as the sending pad counts it, and by how many slots that one sees: two sides of a block can show different ones. */
    private final Long2ObjectMap<Shelf> shelves = new Long2ObjectOpenHashMap<>(0);
    /** What came straight back, by how much of it the block showed then. */
    private final Map<Object, Long> cameBack = new HashMap<>(2);

    private void open(Object store) {
        if (this.store != store) {
            this.store = store;
            shelves.clear();
            cameBack.clear();
        }
    }

    private static long key(IItemHandler source, int slot) {
        return (long) source.getSlots() << Integer.SIZE | slot;
    }

    boolean has(IItemHandler store, IItemHandler source, int slot, ItemStack thing, FilterRule under) {
        open(store);
        Shelf shelf = shelves.get(key(source, slot));
        return shelf != null && ItemStack.isSameItemSameComponents(shelf.thing(), thing) && shelf.under().equals(under);
    }

    void put(IItemHandler store, IItemHandler source, int slot, ItemStack thing, FilterRule under) {
        open(store);
        shelves.put(key(source, slot), new Shelf(thing.copyWithCount(1), under));
    }

    /** Whether this fluid or chemical came straight back the last time, and the block shows as much of it now as it did then. */
    boolean cameBack(Object store, Object fluid, long held) {
        open(store);
        Long then = cameBack.get(fluid);
        return then != null && then == held;
    }

    void rememberItCameBack(Object store, Object fluid, long held) {
        open(store);
        cameBack.put(fluid, held);
    }
}
