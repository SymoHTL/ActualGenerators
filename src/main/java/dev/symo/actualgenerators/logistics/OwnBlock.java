package dev.symo.actualgenerators.logistics;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One send of items out of a block into the same block, over the other pads on it. A machine's output goes on into
 * its own input, and a chest's stack to the slots a filter names. What lies where one of the block's own
 * receiving pads would put it stays there, or it would go round for ever, for a fee: only a pad of a higher priority takes it from
 * there, so a thing goes up through the priorities and never back.
 *
 * <p>No block is known by name here, so the block is asked. A slot that takes one more of what is in it is the
 * thing's place. A full slot says no whether it is a chest's or a machine's output, and so does a brewing stand's with one
 * bottle in it. One is moved out of such a slot, and the slot is asked again: if it takes one now, it gets that one back.
 * A block that shows only copies, or shows the receiving pad other slots than the sending one, gives no sign of which slot is which.
 * There the sending pad looks at what it sees before and after, and what has arrived somewhere stays there.
 */
final class OwnBlock {
    /** The answer for a thing that lies where it belongs: nothing was moved, and the pad did not refuse the thing. */
    static final int STAYS = -2;
    /** Slots looked through for the one another side of the block shows at another place. */
    private static final int MOST_SLOTS = 128;

    /** One of the block's receiving pads, with what it says of the slot that is asked about. */
    private static final class Door {
        final PadChannel link;
        final IItemHandler store;
        FilterRule taking = FilterRule.STOP;
        /** Where this pad sees that slot, or below nought when it does not. */
        int slot = -1;

        Door(PadChannel link, IItemHandler store) {
            this.link = link;
            this.store = store;
        }

        boolean takesOne(ItemStack thing) {
            return slot >= 0 && slot < store.getSlots() && taking.passes() && taking.slot(slot) && store.insertItem(slot, thing.copyWithCount(1), true).isEmpty();
        }
    }

    private final PadChannel sender;
    private final IItemHandler source;
    private final List<Door> doors = new ArrayList<>(2);

    /** @param slot one of the source's slots that holds something */
    OwnBlock(PadChannel sender, IItemHandler source, int slot, List<PadFace> receivers, int channel) {
        this.sender = sender;
        this.source = source;
        for (PadFace receiver : receivers) {
            IItemHandler store = receiver.targetItems();
            if (store != null && !OneStore.isItsOwnSystem(sender, store) && isOne(sender, source, slot, receiver, store)) {
                doors.add(new Door(receiver.link(channel, sender.kind()), store));
            }
        }
    }

    /** Whether the receiver puts things into the very block the sender takes them out of. */
    static boolean isOne(PadChannel sender, IItemHandler source, int slot, PadFace receiver, IItemHandler store) {
        return sender.isOnTheBlockOf(receiver) || OneStore.areOne(source, store, slot);
    }

    private Door door(PadChannel link, IItemHandler store) {
        for (Door door : doors) {
            if (door.link == link) {
                return door;
            }
        }
        Door found = new Door(link, store);
        doors.add(found);
        return found;
    }

    /** Whether the thing in this slot is not to go to this receiver, since it lies in the place one of the block's pads has for it. */
    boolean keeps(int slot, ItemStack thing, PadChannel into, IItemHandler store) {
        door(into, store);
        ItemStack held = slot < source.getSlots() ? source.getStackInSlot(slot) : ItemStack.EMPTY;
        boolean keeps = false;
        for (Door door : doors) {
            door.taking = LinkTransfer.at(door.store, door.link.itemRule(thing, PadAction.IN));
            door.slot = door.store == source ? slot : slotOf(door.store, held, slot);
            if (door.link.priority() < into.priority() || !door.taking.passes()) {
                continue;
            }
            if (door.takesOne(thing)) {
                door.link.shelves().put(door.store, source, slot, thing, door.taking);
            }
            keeps |= door.link.shelves().has(door.store, source, slot, thing, door.taking);
        }
        return keeps;
    }

    /**
     * Moves what {@link #keeps} has let go.
     *
     * @return how many are somewhere else now, {@link #STAYS}, or {@link LinkTransfer#REFUSED}
     */
    int move(int slot, ItemStack thing, int offered, PadChannel link, IItemHandler store) {
        Door into = door(link, store);
        FilterRule taking = LinkTransfer.at(store, into.taking);
        boolean perhapsItsPlace = doors.stream().anyMatch(door -> door.link.priority() >= link.priority()
                && door.slot >= 0 && door.taking.passes() && door.taking.slot(door.slot));
        int[] before = into.slot >= 0 ? null : counts(thing);
        int arrived = LinkTransfer.hand(sender, source, slot, thing, perhapsItsPlace ? 1 : offered, link, store, taking);
        if (perhapsItsPlace && arrived == 1) {
            Door shelf = placeOf(thing, link.priority());
            if (shelf != null) {
                shelf.link.shelves().put(shelf.store, source, slot, thing, shelf.taking);
                if (putBack(shelf, slot, thing, store, link.slotHint())) {
                    return STAYS;
                }
            } else if (offered > 1) {
                arrived += Math.max(0, LinkTransfer.hand(sender, source, slot, thing, offered - 1, link, store, taking));
            }
        }
        return before == null || arrived <= 0 ? arrived : settle(before, slot, thing, arrived, into);
    }

    /** The pad that would put the thing into the slot one of it has just left. */
    private @Nullable Door placeOf(ItemStack thing, int priority) {
        for (Door door : doors) {
            if (door.link.priority() >= priority && door.takesOne(thing)) {
                return door;
            }
        }
        return null;
    }

    /** Fetches the one that went out from where it landed, through either pad; false when neither gets it out of there. */
    private boolean putBack(Door shelf, int slot, ItemStack thing, IItemHandler landedIn, int landed) {
        ItemStack back = takeOne(landedIn, landed, thing);
        if (back.isEmpty() && landed < landedIn.getSlots()) {
            back = takeOne(source, slotOf(source, landedIn.getStackInSlot(landed), landed), thing);
        }
        if (back.isEmpty()) {
            return false;
        }
        ItemStack refused = shelf.slot < shelf.store.getSlots() ? shelf.store.insertItem(shelf.slot, back, false) : back;
        if (!refused.isEmpty()) {
            LinkTransfer.giveBack(sender, source, slot, refused);
        }
        return true;
    }

    private static ItemStack takeOne(IItemHandler store, int slot, ItemStack thing) {
        return slot >= 0 && slot < store.getSlots() && ItemStack.isSameItemSameComponents(store.extractItem(slot, 1, true), thing) ? store.extractItem(slot, 1, false) : ItemStack.EMPTY;
    }

    /** What the sending pad sees more of the thing in now is the thing's place from here on. */
    private int settle(int[] before, int slot, ItemStack thing, int arrived, Door into) {
        // The store may show more places than before the send, or fewer.
        int[] now = Arrays.copyOf(counts(thing), before.length);
        int gone = Math.min(arrived, before[slot] - now[slot]);
        for (int at = 0; at < now.length; at++) {
            if (now[at] > before[at] || at == slot && gone < arrived) {
                into.link.shelves().put(into.store, source, at, thing, into.taking);
            }
        }
        return gone <= 0 ? STAYS : gone;
    }

    private int[] counts(ItemStack thing) {
        int[] counts = new int[source.getSlots()];
        for (int slot = 0; slot < counts.length; slot++) {
            ItemStack held = source.getStackInSlot(slot);
            counts[slot] = ItemStack.isSameItemSameComponents(held, thing) ? held.getCount() : 0;
        }
        return counts;
    }

    /** Where a store shows this very stack, the object and not one like it: most often at the same place. */
    private static int slotOf(IItemHandler store, ItemStack held, int likely) {
        int slots = store.getSlots();
        if (held.isEmpty()) {
            return -1;
        }
        if (likely < slots && store.getStackInSlot(likely) == held) {
            return likely;
        }
        for (int slot = 0; slot < Math.min(slots, MOST_SLOTS); slot++) {
            if (store.getStackInSlot(slot) == held) {
                return slot;
            }
        }
        return -1;
    }
}
