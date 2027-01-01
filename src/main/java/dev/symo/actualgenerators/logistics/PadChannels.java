package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

/**
 * What a pad is set to: a card for each channel and kind somebody has set, and a mark where one lies. There are eighty places and
 * a pad is set up on one or two, so a row with room for all of them was the largest thing a thousand pads kept.
 *
 * <p>The cards lie in the order of their places, so one is found by counting the marks before its own.
 */
public final class PadChannels {
    private static final int KINDS = TransferKind.all().length;
    private static final PadChannel[] NONE = new PadChannel[0];

    @NotSaved("marked again as each card is loaded")
    private long first;
    /** The places past the sixty-fourth. */
    @NotSaved("marked again as each card is loaded")
    private long rest;
    private PadChannel[] cards = NONE;

    private static int place(int channel, TransferKind kind) {
        return Math.floorMod(channel, PadFace.CHANNELS) * KINDS + kind.ordinal();
    }

    public @Nullable PadChannel at(int channel, TransferKind kind) {
        int place = place(channel, kind);
        return ((place < Long.SIZE ? first : rest) & 1L << place) == 0 ? null : cards[before(place)];
    }

    /** Lays a card on its place, where none is yet. */
    public void add(PadChannel card) {
        int place = place(card.index(), card.kind());
        int at = before(place);
        // Another row, not this one made longer: whoever walks it now walks it to its end.
        PadChannel[] longer = new PadChannel[cards.length + 1];
        System.arraycopy(cards, 0, longer, 0, at);
        longer[at] = card;
        System.arraycopy(cards, at, longer, at + 1, cards.length - at);
        cards = longer;
        if (place < Long.SIZE) {
            first |= 1L << place;
        } else {
            rest |= 1L << place;
        }
    }

    /** Every card there is, to look at: by channel, then by kind. */
    public PadChannel[] all() {
        return cards;
    }

    public void clear() {
        first = 0;
        rest = 0;
        cards = NONE;
    }

    /** How many cards lie before this place. A shift counts its last six bits, so it reads the same in the second mark. */
    private int before(int place) {
        long below = (1L << place) - 1;
        return place < Long.SIZE ? Long.bitCount(first & below) : Long.bitCount(first) + Long.bitCount(rest & below);
    }
}
