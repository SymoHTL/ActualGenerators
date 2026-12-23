package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Who is served next in one send (or one push into a pad), and how much that pad may be offered.
 * The one place the four spreads are walked, whatever is moved.
 *
 * <p>Every spread but {@link Distribution#EVEN_SPLIT} goes down the list once and offers all that is
 * left to whoever is next. An even split shares what is left among the pads of the highest priority,
 * and what some of them turned down goes round again among those that took their whole share, until
 * they are full or nothing is left. Only then is a lower priority asked. A pad at its Keep, behind a
 * filter that refuses or with no room counts as full.
 *
 * <p>Until 2026-12-23 a share turned down waited for the next send. One hungry Crystal Charger among
 * twenty-one full machines then got a twenty-second of every send, and the generator behind the pad
 * filled up (Symo: "spawner siphon is full of energy while the crystal charger is empty"). Gate:
 * {@code SpreadTests.aHungryReceiverAmongFullOnesGetsTheWholeSend}.
 */
final class Turns {
    /**
     * How often one send goes round the pads of one priority. Every round drops the pads that are
     * full, so two do in nearly every network; past this many the rest waits for the next send.
     */
    static final int ROUNDS = 4;

    private final List<PadFace> receivers;
    private final TransferKind kind;
    /** What each pad took of this send so far; null for a spread that goes down the list once. */
    private final long @Nullable [] took;
    /** The pads an even split asks no more: full, or with no block to write into. */
    private final boolean[] full;
    private int at = -1;
    private int runStart;
    private int runEnd;
    private int round;
    private long share;

    Turns(Distribution distribution, List<PadFace> receivers, TransferKind kind) {
        this.receivers = receivers;
        this.kind = kind;
        this.took = distribution.splits() ? new long[receivers.size()] : null;
        this.full = distribution.splits() ? new boolean[receivers.size()] : null;
    }

    /**
     * @param left what the send still has to give
     * @return the place of the next pad to serve, or -1 when the send is over
     */
    int next(long left) {
        if (left <= 0) {
            return -1;
        }
        if (took == null) {
            share = left;
            return ++at < receivers.size() ? at : -1;
        }
        while (true) {
            while (++at < runEnd) {
                if (!full[at]) {
                    // Full unless it says otherwise: a pad passed over for its filter or its Keep never does.
                    full[at] = true;
                    return at;
                }
            }
            int hungry = hungry();
            if (hungry > 0) {
                if (++round > ROUNDS) {
                    return -1;
                }
            } else {
                if (runEnd >= receivers.size()) {
                    return -1;
                }
                runStart = runEnd;
                runEnd = Receivers.runEnd(receivers, runStart);
                round = 1;
                for (int index = runStart; index < runEnd; index++) {
                    full[index] = !hasABlock(receivers.get(index));
                }
                hungry = hungry();
            }
            share = hungry == 0 ? left : Math.ceilDiv(left, hungry);
            at = runStart - 1;
        }
    }

    /** The most the pad just named may be offered. */
    long share() {
        return share;
    }

    /** What the pad just named took in the rounds before this one. */
    long took() {
        return took == null ? 0 : took[at];
    }

    /** The pad just named was offered so much of its share, before its Keep and its room, and took so much. */
    void offered(long due, long accepted) {
        if (took != null) {
            took[at] += accepted;
            full[at] = accepted < due;
        }
    }

    private int hungry() {
        int found = 0;
        for (int index = runStart; index < runEnd; index++) {
            if (!full[index]) {
                found++;
            }
        }
        return found;
    }

    private boolean hasABlock(PadFace receiver) {
        return switch (kind) {
            case ITEM -> receiver.targetItems() != null;
            case FLUID -> receiver.targetFluids() != null;
            case ENERGY -> receiver.targetEnergy() != null;
            case CHEMICAL -> receiver.targetChemicals() != null;
            case REDSTONE -> false;
        };
    }
}
