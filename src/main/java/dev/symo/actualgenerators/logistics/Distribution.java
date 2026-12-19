package dev.symo.actualgenerators.logistics;

import java.util.Locale;

/**
 * How a sending pad spreads what it has across the pads willing to take it.
 *
 * <p>All of them are ordered by priority first; that is not a distribution mode, it is the rule.
 * This only decides what happens between pads of <em>equal</em> priority.
 *
 * <p>Three of the four hand a whole send to ONE pad and cost one insert; even split shares every
 * send out across all of them and costs one insert per pad, which is the price of three chests
 * filling together rather than in turn. The order is the order the pad window's button goes
 * through them, the default first, and the order a save writes them in.
 */
public enum Distribution {
    /** The closest pad is filled before the next one is offered anything. The default. */
    NEAREST_FIRST("NF"),
    /** Each send goes whole to the next pad in line, the line moving along by one each send. */
    ROUND_ROBIN("RR"),
    /** Each send goes whole to a pad picked at random. */
    RANDOM("RN"),
    /** Everyone gets a share of every send, and who is served first moves along by one each send. */
    EVEN_SPLIT("ES");

    private static final Distribution[] VALUES = values();

    private final String shortLabel;

    Distribution(String shortLabel) {
        this.shortLabel = shortLabel;
    }

    /** Two letters for the button. */
    public String shortLabel() {
        return shortLabel;
    }

    /** Whether a send is shared out across every receiver rather than handed to one. */
    public boolean splits() {
        return this == EVEN_SPLIT;
    }

    /** Whether the front of the queue moves between sends. */
    public boolean rotates() {
        return this != NEAREST_FIRST;
    }

    public Distribution next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    /** The one before: what a right click on a button that cycles gives. */
    public Distribution previous() {
        return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
    }

    public static Distribution byOrdinal(int ordinal) {
        return VALUES[Math.floorMod(ordinal, VALUES.length)];
    }

    public String translationKey() {
        return "gui.actualgenerators.link.distribution." + name().toLowerCase(Locale.ROOT);
    }
}
