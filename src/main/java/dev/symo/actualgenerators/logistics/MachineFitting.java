package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The upgrades and Filters of a Config Card on one machine: what each of its slots would take and give back, and the doing of
 * it. Every slot that both have ends up as it was in the machine that was copied, an emptied one too, as far as what there is
 * goes; one there is nothing for keeps what is in it. A Filter is written on and never taken out.
 */
final class MachineFitting {
    /**
     * What happens to one slot.
     *
     * @param pays    what it takes, or nothing
     * @param back    what comes out of it, or nothing
     * @param written what its Filter is set to; null for a slot of upgrades
     */
    record Change(CardContents.Slot slot, ItemStack pays, ItemStack back, @Nullable FilterContents written) {
        private ItemStackHandler handler() {
            return slot.handler();
        }
    }

    private MachineFitting() {
    }

    /** @param free whether a network has room for the one upgrade that one of its machines has for all; null where the slot knows */
    static List<Change> changes(MachineConfigSnapshot card, MachineBlockEntity machine, @Nullable Predicate<CardContents.Slot> free) {
        List<Change> changes = new ArrayList<>();
        for (CardContents.Slot slot : CardContents.of(machine).slots()) {
            Change change = !card.carries(slot.part()) ? null
                    : slot.part() == CardPart.FILTER ? written(card, slot) : fitted(card, slot, free);
            if (change != null) {
                changes.add(change);
            }
        }
        return changes;
    }

    private static @Nullable Change written(MachineConfigSnapshot card, CardContents.Slot slot) {
        FilterContents wanted = card.filters().get(slot.key());
        ItemStack have = slot.handler().getStackInSlot(slot.slot());
        if (wanted == null || have.getItem() instanceof FilterItem && FilterItem.contents(have).equals(wanted)) {
            return null;
        }
        return new Change(slot, have.isEmpty() ? new ItemStack(ModItems.FILTER.get()) : ItemStack.EMPTY, ItemStack.EMPTY, wanted);
    }

    private static @Nullable Change fitted(MachineConfigSnapshot card, CardContents.Slot slot,
                                            @Nullable Predicate<CardContents.Slot> free) {
        MachineConfigSnapshot.Fitted fitted = card.fitted().get(slot.key());
        ItemStack wanted = fitted == null ? null : fitted.stack();
        if (wanted == null) {
            return null;
        }
        ItemStackHandler handler = slot.handler();
        ItemStack have = handler.getStackInSlot(slot.slot()).copy();
        wanted.setCount(Math.min(wanted.getCount(), handler.getSlotLimit(slot.slot())));
        if (wanted.isEmpty()) {
            return have.isEmpty() || fitted.count() > 0 ? null : new Change(slot, ItemStack.EMPTY, have, null);
        }
        boolean same = have.is(wanted.getItem());
        int lacks = wanted.getCount() - (same ? have.getCount() : 0);
        if (same && lacks <= 0) {
            return lacks == 0 ? null : new Change(slot, ItemStack.EMPTY, have.copyWithCount(-lacks), null);
        }
        if (slot.onePerNetwork() && free != null ? !free.test(slot) : !handler.isItemValid(slot.slot(), wanted)) {
            return null;
        }
        return same && ItemStack.isSameItemSameComponents(have, wanted)
                ? new Change(slot, wanted.copyWithCount(lacks), ItemStack.EMPTY, null)
                : new Change(slot, wanted, have, null);
    }

    /**
     * Sets a machine up, out of the supply and back into it. Its Filters come first: one that is to have a Filter nobody can pay for would
     * work on everything there is, so it is not told where and at what to work either. Its upgrades come last, for the network it is put
     * in may have one of them already. Says whether it got all it was to have.
     */
    static boolean setUp(MachineConfigSnapshot card, MachineBlockEntity machine, @Nullable Player by, PadSupply supply) {
        boolean whole = true;
        for (Change change : changes(card, machine, null)) {
            whole &= change.written() == null || write(change, supply);
        }
        card.applySettings(machine, by, whole);
        for (Change change : changes(card, machine, null)) {
            whole &= change.written() != null || fit(change, supply);
        }
        return whole;
    }

    private static boolean write(Change change, PadSupply supply) {
        int slot = change.slot().slot();
        ItemStack filter = change.pays().isEmpty() ? change.handler().getStackInSlot(slot).copy() : supply.takeBlankFilter();
        if (filter.isEmpty()) {
            return false;
        }
        FilterItem.setContents(filter, change.written());
        change.handler().setStackInSlot(slot, filter);
        return true;
    }

    private static boolean fit(Change change, PadSupply supply) {
        int slot = change.slot().slot();
        if (change.pays().isEmpty()) {
            out(change, supply);
            return true;
        }
        // In hand before the old one leaves: a machine is never left with less than it had for want of the new.
        ItemStack came = supply.take(change.pays(), change.pays().getCount());
        for (ItemStack more = came; !more.isEmpty() && came.getCount() < change.pays().getCount(); ) {
            more = supply.take(change.pays(), change.pays().getCount() - came.getCount());
            came.grow(more.getCount());
        }
        if (!isWorthIt(change, came.getCount())) {
            supply.giveBack(came);
            return false;
        }
        boolean whole = came.getCount() >= change.pays().getCount();
        if (!came.isEmpty()) {
            out(change, supply);
            supply.giveBack(change.handler().insertItem(slot, came, false));
        }
        return whole;
    }

    /** Whether the old one leaves for so many of the new: for none it stays, and for fewer of the same upgrade, which then goes by another name. */
    static boolean isWorthIt(Change change, long came) {
        return came > 0 && !(change.pays().is(change.back().getItem()) && came < change.back().getCount());
    }

    private static void out(Change change, PadSupply supply) {
        int left = change.back().getCount();
        while (left > 0) {
            ItemStack old = change.handler().extractItem(change.slot().slot(), left, false);
            if (old.isEmpty()) {
                return;
            }
            left -= old.getCount();
            supply.giveBack(old);
        }
    }
}
