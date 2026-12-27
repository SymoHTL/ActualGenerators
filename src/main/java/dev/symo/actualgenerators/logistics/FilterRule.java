package dev.symo.actualgenerators.logistics;

import org.jetbrains.annotations.Nullable;

/**
 * What a filter says about one thing in one direction, all its entries taken together: whether it passes, how
 * much of it stays or fills up to, how much of it a send carries, and through which slots it may go.
 *
 * @param passes whether it may go this way at all
 * @param keep   what the block keeps of it; nought leaves that to the pad
 * @param amount the most of it one send carries; nought leaves that to the pad
 * @param only   the slots it is held to, or null for every one
 * @param never  the slots it never uses, or null for none
 */
public record FilterRule(boolean passes, int keep, int amount, @Nullable SlotList only, @Nullable SlotList never) {
    /** Goes, under the pad's own numbers. */
    public static final FilterRule PASS = new FilterRule(true, 0, 0, null, null);
    public static final FilterRule STOP = new FilterRule(false, 0, 0, null, null);

    /** Whether it may use this slot of a block, counted from nought. */
    public boolean slot(int slot) {
        return (only == null || only.has(slot)) && (never == null || !never.has(slot));
    }

    /** The same rule for a store whose slots are nobody's: a whole system has none that a player could count. */
    FilterRule inAnySlot() {
        return only == null && never == null ? this : new FilterRule(passes, keep, amount, null, null);
    }
}
