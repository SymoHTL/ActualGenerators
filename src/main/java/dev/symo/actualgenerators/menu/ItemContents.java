package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The slots of an item as a plain container, kept in step with the component on the item: what the
 * window of a Flux Coupler, a tool or a piece of the Arc Suit works on.
 *
 * <p>Vanilla's own menu code takes the stack a slot hands out and edits it in place, which works
 * for a container holding live stacks and silently destroys items for a component-backed handler,
 * because what that hands out is a copy of something immutable. So this holds the live stacks and
 * every change writes straight through: if the window is closed, the game quits, or the item is
 * handed to someone else, what is on the item is what was on the screen.
 *
 * <p>The item goes on working while its window is open and changes the component under this. Its
 * menu calls {@link #refreshFromItem} on every tick, before every click and before the close.
 */
class ItemContents extends SimpleContainer {
    /** The item, fetched each time; empty once it is not where the window was opened on it. */
    private final Supplier<ItemStack> host;
    /** The component as we last read or wrote it, so the item's own edits can be told apart. */
    private @Nullable ItemContainerContents known;
    /** Set while the slots are read in: half of the new and half of the old is nothing to write down. */
    private boolean reading;

    ItemContents(Supplier<ItemStack> host, int slots) {
        super(slots);
        this.host = host;
        refreshFromItem();
    }

    /** Reloads from the item when something other than this container changed it. */
    void refreshFromItem() {
        ItemStack item = host.get();
        if (item.isEmpty()) {
            return;
        }
        ItemContainerContents current = item.getOrDefault(ModDataComponents.SLOTS.get(), ItemContainerContents.EMPTY);
        if (current == known) {
            return;
        }
        reading = true;
        for (int slot = 0; slot < getContainerSize(); slot++) {
            // Trailing empty slots are not stored, so the component can be shorter than the slots.
            setItem(slot, slot < current.getSlots() ? current.getStackInSlot(slot) : ItemStack.EMPTY);
        }
        reading = false;
        known = current;
    }

    void writeToItem() {
        ItemStack item = host.get();
        if (reading || item.isEmpty()) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>(getContainerSize());
        for (int slot = 0; slot < getContainerSize(); slot++) {
            stacks.add(getItem(slot));
        }
        ItemContainerContents written = ItemContainerContents.fromItems(stacks);
        item.set(ModDataComponents.SLOTS.get(), written);
        known = written;
    }

    /** Putting in and taking out come through here. */
    @Override
    public void setChanged() {
        super.setChanged();
        writeToItem();
    }

    /** The one way of taking that vanilla does not call a change. */
    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = super.removeItemNoUpdate(slot);
        writeToItem();
        return removed;
    }
}
