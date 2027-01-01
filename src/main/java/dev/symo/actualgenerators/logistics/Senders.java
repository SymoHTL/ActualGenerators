package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * The pads of a network that send on one channel and kind, and the tick each of them is tried in next.
 *
 * <p>A network with a thousand senders has one or two dozen of them due in a tick, and has such a tick nearly every time. To ask
 * every pad for its clock then cost more than all that was sent (the benchmark of a thousand chests into one ME Interface,
 * 2027-01-01). Here the ticks stand in one row, and a pad that waits is not looked at.
 *
 * <p>A pad's clock is moved by its own send alone ({@link PadChannel#sentAt}, {@link PadChannel#movedNothing}), which writes the new
 * tick down here. Whatever else moves it, a setting, an upgrade, a pad that comes or goes, drops the whole list
 * ({@link ChannelSettings#forgetPads()}), and a network that is woken has every pad asked again. {@link #late} is what
 * {@code RandomPadTests} holds that to.
 */
final class Senders {
    private static final long ASK = Long.MIN_VALUE;

    private final List<PadFace> pads;
    private final long[] triedAt;
    /** The waking of the network the ticks are of: a pad that lies quiet is due again after every one. */
    private long woken;

    Senders(List<PadFace> pads) {
        this.pads = pads;
        this.triedAt = new long[pads.size()];
        Arrays.fill(triedAt, ASK);
    }

    /** In the order they are tried. */
    List<PadFace> pads() {
        return pads;
    }

    int size() {
        return triedAt.length;
    }

    /** Whether the pad in this place is known to wait for a later tick than this one; {@code wake} is the network's count of its wakings. */
    boolean waits(int place, long time, long wake) {
        if (wake != woken) {
            Arrays.fill(triedAt, ASK);
            woken = wake;
        }
        return triedAt[place] > time;
    }

    /** The tick the pad in this place is tried in next, as it said when it was last asked. */
    long triedAt(int place) {
        return triedAt[place];
    }

    void triedAt(int place, long tick) {
        triedAt[place] = tick;
    }

    /** A pad that would be passed over although its time has come, in words, or null; for tests. */
    @Nullable String late(int channel, TransferKind kind, long wake) {
        for (int place = 0; wake == woken && place < triedAt.length; place++) {
            PadChannel link = pads.get(place).linkIfSet(channel, kind);
            long due = link == null ? ASK : link.nextTryAt(wake);
            if (triedAt[place] > due) {
                return "the pad " + pads.get(place).ref() + " is down for tick " + triedAt[place] + " on channel " + channel + " for " + kind + ", and is due in tick " + due;
            }
        }
        return null;
    }
}
