package dev.symo.actualgenerators.logistics;

import org.jetbrains.annotations.Nullable;

import java.util.BitSet;

/**
 * The slots of a block a filter entry is about, the way a player writes them: {@code 1-9, 12}, the first
 * slot being 1. Nothing written means every slot.
 */
public final class SlotList {
    /** The highest slot that can be written: a wall of the largest store of ours has fewer. */
    public static final int HIGHEST = 9999;
    /** The longest a list may be written: it goes to everybody who sees the Filter, and a text over 32,767 characters throws them out. */
    public static final int LONGEST = 256;
    public static final SlotList ALL = new SlotList(new BitSet());

    /** The slots from nought, as a block numbers them; empty for all of them. */
    private final BitSet slots;

    private SlotList(BitSet slots) {
        this.slots = slots;
    }

    /** What was typed, or null for a text that is no list of slots, or one longer than {@link #LONGEST} at its shortest. */
    public static @Nullable SlotList parse(String text) {
        BitSet slots = new BitSet();
        for (String part : text.split(",")) {
            String written = part.strip();
            if (written.isEmpty()) {
                continue;
            }
            int dash = written.indexOf('-');
            int from = number(dash < 0 ? written : written.substring(0, dash));
            int to = dash < 0 ? from : number(written.substring(dash + 1));
            if (from < 1 || to < from) {
                return null;
            }
            slots.set(from - 1, to);
        }
        if (slots.isEmpty()) {
            return ALL;
        }
        SlotList list = new SlotList(slots);
        return list.text().length() > LONGEST ? null : list;
    }

    private static int number(String text) {
        String digits = text.strip();
        if (digits.isEmpty() || digits.length() > 4 || !digits.chars().allMatch(letter -> letter >= '0' && letter <= '9')) {
            return -1;
        }
        return Integer.parseInt(digits);
    }

    /** What was saved or sent; a text nobody could have typed counts as nothing written. */
    static SlotList read(String text) {
        SlotList slots = parse(text);
        return slots == null ? ALL : slots;
    }

    /** Every slot of the block, because none is named. */
    public boolean isAll() {
        return slots.isEmpty();
    }

    public boolean has(int slot) {
        return slots.isEmpty() || slots.get(slot);
    }

    /** The slots of both; for two lists that each name some. */
    SlotList with(SlotList other) {
        BitSet both = (BitSet) slots.clone();
        both.or(other.slots);
        return new SlotList(both);
    }

    /** The shortest way to write it: {@code 1-9, 12}. */
    public String text() {
        StringBuilder text = new StringBuilder();
        for (int from = slots.nextSetBit(0); from >= 0; ) {
            int to = slots.nextClearBit(from);
            text.append(text.isEmpty() ? "" : ", ").append(from + 1);
            if (to > from + 1) {
                text.append('-').append(to);
            }
            from = slots.nextSetBit(to);
        }
        return text.toString();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SlotList list && slots.equals(list.slots);
    }

    @Override
    public int hashCode() {
        return slots.hashCode();
    }

    @Override
    public String toString() {
        return text();
    }
}
