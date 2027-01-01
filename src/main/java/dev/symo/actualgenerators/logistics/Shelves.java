package dev.symo.actualgenerators.logistics;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.Direction;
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

    /** A block has six sides, and each can show other slots of it. */
    private static final int MOST_VIEWS = Direction.values().length;

    private @Nullable Object store;
    /**
     * By how many slots the sending pad sees, and by the slot as that one counts it: two sides of a block can show different
     * ones. A block whose slots change in number (a storage with one more chest on it) leaves the last number behind, and
     * the oldest goes: what it still was good for is found out again with the next send.
     */
    private final Int2ObjectLinkedOpenHashMap<Int2ObjectMap<Shelf>> views = new Int2ObjectLinkedOpenHashMap<>(0);
    /** What came straight back, by how much of it the block showed then. */
    private final Map<Object, Long> cameBack = new HashMap<>(2);

    private void open(Object store) {
        if (this.store != store) {
            this.store = store;
            views.clear();
            cameBack.clear();
        }
    }

    boolean has(IItemHandler store, IItemHandler source, int slot, ItemStack thing, FilterRule under) {
        open(store);
        Int2ObjectMap<Shelf> view = views.get(source.getSlots());
        Shelf shelf = view == null ? null : view.get(slot);
        return shelf != null && ItemStack.isSameItemSameComponents(shelf.thing(), thing) && shelf.under().equals(under);
    }

    void put(IItemHandler store, IItemHandler source, int slot, ItemStack thing, FilterRule under) {
        open(store);
        int slots = source.getSlots();
        Int2ObjectMap<Shelf> view = views.get(slots);
        if (view == null) {
            if (views.size() >= MOST_VIEWS) {
                views.removeFirst();
            }
            view = new Int2ObjectOpenHashMap<>();
            views.put(slots, view);
        }
        view.put(slot, new Shelf(thing.copyWithCount(1), under));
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
