package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What left a player's inventory, and what came back into it, without that player's own hand on that very item: a
 * label that fits its other pads, a Config Card, an import, a run over many machines, a build. The player is told of
 * each. It is the one way anything of ours takes something out of a bag by itself ({@link #take}), so whatever does
 * is told of: once a press, however many pads it changed, as a text over the hotbar that is seen over a window as
 * well ({@code client/InventoryMessage}, worded by {@link InventoryNewsText}).
 *
 * <p>What a press takes and gives back again is no news: only what the inventory has less or more of is told. A press
 * is over with its tick ({@link #ofThePress}); a run and a build, which take many, hold a tally of their own and tell
 * it at their end. Costs a map entry a press, and one small packet where something moved.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class InventoryNews {
    /** What the presses of this tick did, by player. */
    private static final Map<UUID, InventoryNews> PRESSES = new HashMap<>();

    private final Player player;
    /** By how much the inventory has more of each thing, less than nothing for what was taken. */
    private final Map<Thing, Integer> moved = new LinkedHashMap<>();
    private int fell;

    /** An item under the name it goes by: a Filter that comes back set is a Filter, one an anvil named is another thing. */
    private record Thing(Item item, Optional<Component> name) {
        private static Thing of(ItemStack stack) {
            return new Thing(stack.getItem(), Optional.ofNullable(stack.get(DataComponents.CUSTOM_NAME)));
        }
    }

    /** A tally of its own, for something that takes longer than a tick: {@link #tell} it when it is over. */
    public InventoryNews(Player player) {
        this.player = player;
    }

    /** The tally of whatever this player presses in this tick, told at its end. */
    public static InventoryNews ofThePress(Player player) {
        if (!(player instanceof ServerPlayer)) {
            return new InventoryNews(player);
        }
        // A block of another mod may play its owner under the owner's own id: what it does is not done with their pockets.
        return PRESSES.compute(player.getUUID(), (id, news) -> {
            if (news != null && news.player != player) {
                news.tell();
                news = null;
            }
            return news == null ? new InventoryNews(player) : news;
        });
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!PRESSES.isEmpty()) {
            List<InventoryNews> over = new ArrayList<>(PRESSES.values());
            PRESSES.clear();
            over.forEach(InventoryNews::tell);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PRESSES.clear();
    }

    /**
     * Up to {@code most} of what fits, as one stack, out of what the player carries. Nothing else of ours takes anything
     * out of a player's inventory (gate {@code checkWhatIsTakenIsTold}).
     *
     * <p>One stack is one thing: of two Filters named on an anvil the first comes, and who needs both asks again. Both as
     * one stack gave the second the name of the first.
     *
     */
    public ItemStack take(Predicate<ItemStack> which, int most) {
        Inventory inventory = player.getInventory();
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < inventory.getContainerSize() && most > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !which.test(stack) || !taken.isEmpty() && !ItemStack.isSameItemSameComponents(taken, stack)) {
                continue;
            }
            ItemStack part = inventory.removeItem(slot, Math.min(most, stack.getCount()));
            most -= part.getCount();
            took(part);
            if (taken.isEmpty()) {
                taken = part;
            } else {
                taken.grow(part.getCount());
            }
        }
        return taken;
    }

    /** This left the player some other way: off the cursor, say. */
    public void took(ItemStack stack) {
        count(stack, -stack.getCount());
    }

    /** As much of it as fits into the inventory; the rest is still in the stack. */
    public void put(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack kind = stack.copyWithCount(1);
        int all = stack.getCount();
        long before = carried(kind);
        player.getInventory().add(stack);
        int landed = (int) (carried(kind) - before);
        // Counted here: in creative the game empties the stack, and what had no room is gone.
        stack.setCount(all - landed);
        count(kind, landed);
    }

    /** Into the inventory, what has no room at the player's feet. */
    public void giveBack(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack kind = stack.copyWithCount(1);
        int all = stack.getCount();
        long before = carried(kind);
        PadSnapshot.giveBack(player, stack);
        int landed = (int) (carried(kind) - before);
        count(kind, landed);
        fell(all - landed);
    }

    /** Into this slot where nothing lies there any more, else as above. */
    public void giveBack(ItemStack stack, int slot) {
        if (!stack.isEmpty() && player.getInventory().getItem(slot).isEmpty()) {
            count(stack, stack.getCount());
            player.getInventory().setItem(slot, stack);
        } else {
            giveBack(stack);
        }
    }

    /** So many had no room and lie on the ground. */
    public void fell(int count) {
        fell += Math.max(0, count);
    }

    /** So many of those are off the ground again. */
    public void pickedUp(int count) {
        fell = Math.max(0, fell - count);
    }

    private long carried(ItemStack kind) {
        Inventory inventory = player.getInventory();
        long count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, kind)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private void count(ItemStack stack, int more) {
        if (!stack.isEmpty() && more != 0) {
            moved.merge(Thing.of(stack), more, Integer::sum);
        }
    }

    /** Says it to the player, once; nothing where the inventory is as it was, or where nobody is there to read it. */
    public void tell() {
        InventoryNewsPayload news = new InventoryNewsPayload(told(-1), told(1), fell);
        moved.clear();
        fell = 0;
        if (!news.isEmpty() && player instanceof ServerPlayer there && there.connection != null && !there.hasDisconnected() && !there.isFakePlayer()) {
            PacketDistributor.sendToPlayer(there, news);
        }
    }

    /** What went one way, the most of it first, as much as a wide screen shows. */
    private InventoryNewsPayload.Told told(int way) {
        List<InventoryNewsPayload.Kind> kinds = new ArrayList<>();
        moved.forEach((thing, more) -> {
            if (more * way > 0) {
                kinds.add(new InventoryNewsPayload.Kind(thing.item(), thing.name().map(InventoryNewsPayload.Kind::shortened).orElse(""), more * way));
            }
        });
        kinds.sort(Comparator.comparingInt(InventoryNewsPayload.Kind::count).reversed());
        int shown = Math.min(kinds.size(), InventoryNewsText.MOST_KINDS);
        return new InventoryNewsPayload.Told(List.copyOf(kinds.subList(0, shown)), kinds.size() - shown);
    }
}
