package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Where the pads, filters and upgrades somebody sets pads up with come from, and where what comes out of a
 * pad goes: the player's inventory, and behind it the ME or Refined Storage system the card is linked to or, for a run
 * over many machines, that of the card's network. Nothing is ever crafted for it.
 *
 * <p>No slot packet of its own: the player's open window sends what changed on its next broadcast, and a
 * player with no connection (a gametest's) would otherwise throw.
 */
public class PadSupply {
    private final Player player;
    private final Supplier<@Nullable SystemStore> system;
    /** Whoever builds in creative pays nothing, on a run. */
    private final boolean endless;
    /** What this takes out of the inventory and brings back into it is told to the player. */
    private final InventoryNews news;

    private PadSupply(Player player, Supplier<@Nullable SystemStore> system, boolean endless, InventoryNews news) {
        this.player = player;
        this.system = system;
        this.endless = endless;
        this.news = news;
    }

    /** What the player carries: what one pad is set up from, whichever way. */
    static PadSupply of(Player player) {
        return new PadSupply(player, () -> null, false, InventoryNews.ofThePress(player));
    }

    /** What a Config Card sets up one pad with, or the few it is used on: what the player carries, and the system it is linked to. */
    public static PadSupply ofACard(ServerPlayer player, ItemStack card) {
        return new PadSupply(player, LinkedSystems.payingFor(player, LinkedSystems.linkOf(card), () -> null), false, InventoryNews.ofThePress(player));
    }

    /** What a run over many machines is paid with; the run tells of it at its end ({@link #news}). */
    static PadSupply forARun(Player player, Supplier<@Nullable SystemStore> system) {
        return new PadSupply(player, system, player.hasInfiniteMaterials(), new InventoryNews(player));
    }

    InventoryNews news() {
        return news;
    }

    public Player player() {
        return player;
    }

    public boolean endless() {
        return endless;
    }

    /**
     * Whether the player can pay and be paid. Whoever left was saved with what they carried before their window
     * closed, and whoever is dead has dropped it: what is taken from them is there twice, and what they are given is
     * gone.
     */
    static boolean isThere(Player player) {
        return player.isAlive() && !player.isRemoved() && !(player instanceof ServerPlayer there && there.hasDisconnected());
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

    /** More than anybody has: a system without an end says {@link Long#MAX_VALUE}, and what the player carries is added to it. */
    private static final long MOST_STORED = Long.MAX_VALUE >> 1;

    /** How many the system would give now: what lies in it and does not come out of it pays for nothing. */
    public long stored(ItemStack sample) {
        SystemStore store = system.get();
        return store == null ? 0 : Math.clamp(store.extract(sample, Long.MAX_VALUE, true), 0, MOST_STORED);
    }

    /** Whether what comes out of a machine is there for the next one: in the inventory or in the system, and not at the player's feet. */
    boolean keeps(ItemStack stack) {
        Inventory inventory = player.getInventory();
        if (inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0) {
            return true;
        }
        SystemStore store = system.get();
        return store != null && store.insert(stack, 1, true) > 0;
    }

    public boolean has(ItemStack sample, int count) {
        if (endless) {
            return true;
        }
        long carried = carried(sample);
        return carried >= count || carried + stored(sample) >= count;
    }

    /**
     * Takes all of these there and then, to set up one pad with and nothing else. A system may give less than it
     * said it would, and a pad set up on its word would be one nobody has paid for. When not all of them come,
     * what did is given back and {@link Paid#lacked} names the first that did not.
     *
     * @param wanted one entry a thing, as {@link PadSnapshot.Parts} lists them
     */
    Paid paying(List<ItemStack> wanted) {
        Paid paid = new Paid(this);
        for (ItemStack each : wanted) {
            int count = 0;
            ItemStack came;
            do {
                came = take(each, each.getCount() - count);
                count += came.getCount();
                if (!came.isEmpty()) {
                    paid.things.add(came);
                }
            } while (!came.isEmpty() && count < each.getCount());
            if (count < each.getCount()) {
                paid.lacked = each;
                paid.giveBackTheRest();
                break;
            }
        }
        return paid;
    }

    /** One blank Filter, or nothing. */
    ItemStack takeBlankFilter() {
        return take(new ItemStack(ModItems.FILTER.get()), 1);
    }

    /**
     * Up to {@code count} of the sample as one stack, the player's own first; fewer when there are fewer or the next ones are
     * named otherwise ({@link InventoryNews#take}), none from a player who is gone.
     */
    ItemStack take(ItemStack sample, int count) {
        if (!isThere(player)) {
            return ItemStack.EMPTY;
        }
        if (endless) {
            return sample.copyWithCount(count);
        }
        ItemStack taken = news.take(stack -> pays(stack, sample), count);
        count -= taken.getCount();
        SystemStore store = count > 0 && (taken.isEmpty() || ItemStack.isSameItemSameComponents(taken, sample)) ? system.get() : null;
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
            news.put(stack);
            if (!stack.isEmpty()) {
                stack.shrink((int) Math.min(stack.getCount(), store.insert(stack, stack.getCount(), false)));
            }
        }
        news.giveBack(stack);
    }

    /** What was taken for one pad ({@link #paying}). What that pad gives back goes where it would have gone without. */
    static final class Paid extends PadSupply {
        private final List<ItemStack> things = new ArrayList<>();
        private ItemStack lacked = ItemStack.EMPTY;

        private Paid(PadSupply from) {
            super(from.player, from.system, from.endless, from.news);
        }

        /** What nobody gave after all, or nothing when everything is here. */
        ItemStack lacked() {
            return lacked;
        }

        @Override
        ItemStack take(ItemStack sample, int count) {
            for (ItemStack thing : things) {
                if (!thing.isEmpty() && pays(thing, sample)) {
                    return thing.split(count);
                }
            }
            return ItemStack.EMPTY;
        }

        /** What the pad had no use for. */
        void giveBackTheRest() {
            if (!endless()) {
                things.forEach(this::giveBack);
            }
            things.clear();
        }
    }
}
