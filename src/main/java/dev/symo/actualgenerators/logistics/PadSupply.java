package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Where the pads, filters and upgrades somebody sets pads up with come from, and where what comes out of a
 * pad goes: the player's inventory, and for a run over many machines the ME or Refined Storage system of the
 * card's network behind it (Symo's pick of 2026-12-24, "Inventory + ME/RS"). Nothing is ever crafted for it.
 *
 * <p>No slot packet of its own: the player's open window sends what changed on its next broadcast, and a
 * player with no connection (a gametest's) would otherwise throw.
 */
public final class PadSupply {
    private final Player player;
    private final Supplier<@Nullable SystemStore> system;
    /** Whoever builds in creative pays nothing, on a run. */
    private final boolean endless;

    private PadSupply(Player player, Supplier<@Nullable SystemStore> system, boolean endless) {
        this.player = player;
        this.system = system;
        this.endless = endless;
    }

    /** What the player carries: what one pad is set up from, whichever way. */
    static PadSupply of(Player player) {
        return new PadSupply(player, () -> null, false);
    }

    /** What a run over many machines is paid with. */
    static PadSupply forARun(Player player, Supplier<@Nullable SystemStore> system) {
        return new PadSupply(player, system, player.hasInfiniteMaterials());
    }

    public Player player() {
        return player;
    }

    public boolean endless() {
        return endless;
    }

    /** One of what this item is paid with: a Filter is always a blank one, a set one is somebody's and is never taken. */
    static boolean pays(ItemStack stack, ItemStack sample) {
        return sample.getItem() instanceof FilterItem
                ? stack.getItem() instanceof FilterItem && !FilterItem.isConfigured(stack)
                : ItemStack.isSameItemSameComponents(stack, sample);
    }

    /** How many the player carries. */
    public long carried(ItemStack sample) {
        Inventory inventory = player.getInventory();
        long count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && pays(stack, sample)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** How many the system has to give. */
    public long stored(ItemStack sample) {
        SystemStore store = system.get();
        return store == null ? 0 : Math.max(0, store.held(sample));
    }

    public boolean has(ItemStack sample, int count) {
        if (endless) {
            return true;
        }
        long carried = carried(sample);
        return carried >= count || carried + stored(sample) >= count;
    }

    /** One blank Filter, or nothing. */
    ItemStack takeBlankFilter() {
        return take(new ItemStack(ModItems.FILTER.get()), 1);
    }

    /** Up to {@code count} of the sample as one stack, the player's own first; fewer when there are fewer. */
    ItemStack take(ItemStack sample, int count) {
        if (endless) {
            return sample.copyWithCount(count);
        }
        Inventory inventory = player.getInventory();
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < inventory.getContainerSize() && count > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !pays(stack, sample)) {
                continue;
            }
            ItemStack part = inventory.removeItem(slot, Math.min(count, stack.getCount()));
            count -= part.getCount();
            if (taken.isEmpty()) {
                taken = part;
            } else {
                taken.grow(part.getCount());
            }
        }
        SystemStore store = count > 0 ? system.get() : null;
        if (store != null) {
            int more = (int) Math.min(count, store.extract(sample, count, false));
            if (more > 0) {
                if (taken.isEmpty()) {
                    taken = sample.copyWithCount(more);
                } else {
                    taken.grow(more);
                }
            }
        }
        return taken;
    }

    /** Into the inventory, what does not fit into the system, and the rest at the player's feet. */
    void giveBack(ItemStack stack) {
        SystemStore store = stack.isEmpty() ? null : system.get();
        if (store != null) {
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                stack.shrink((int) Math.min(stack.getCount(), store.insert(stack, stack.getCount(), false)));
            }
        }
        PadSnapshot.giveBack(player, stack);
    }
}
