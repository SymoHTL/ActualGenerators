package dev.symo.actualgenerators.logistics;

import org.jetbrains.annotations.Nullable;

import java.util.AbstractList;
import java.util.List;
import java.util.RandomAccess;

/**
 * The receivers one sender tries, in order: highest priority first, nearest first within it.
 *
 * <p>Priority is the rule and no spread goes round it. The list knows where every run of equal
 * priority starts and ends, so a spread that takes turns takes them INSIDE a run
 * ({@link #turned}) and an even split shares a run at a time ({@link #runEnd}): a pad of a lower
 * priority is reached only behind every pad above it. Until 2026-12-20 the turning spreads moved
 * the front of the whole list along and an even split shared among all of it, so an overflow
 * chest at a lower priority took its turn and its share like any other.
 *
 * <p>Sorted once and kept on the sender's link until a pad on the network changes; read, never
 * changed.
 */
final class Receivers extends AbstractList<PadFace> implements RandomAccess {
    private final PadFace[] faces;
    /** For every place, where the run of equal priority it stands in starts, and where it ends. */
    private final int[] starts;
    private final int[] ends;
    private final boolean oneRun;
    /** The same list for what a block pushes into the pad: without the pads on that block. */
    private final @Nullable Receivers forPushes;

    /**
     * @param runs      a number for every face, in the faces' order: faces that stand side by side with the same one take turns
     * @param forPushes null when it is this list
     */
    Receivers(PadFace[] faces, int[] runs, @Nullable Receivers forPushes) {
        this.faces = faces;
        this.forPushes = forPushes;
        this.starts = new int[faces.length];
        this.ends = new int[faces.length];
        int start = 0;
        for (int index = 1; index <= faces.length; index++) {
            if (index == faces.length || runs[index] != runs[start]) {
                for (int at = start; at < index; at++) {
                    starts[at] = start;
                    ends[at] = index;
                }
                start = index;
            }
        }
        this.oneRun = faces.length == 0 || ends[0] == faces.length;
    }

    Receivers forPushes() {
        return forPushes == null ? this : forPushes;
    }

    @Override
    public PadFace get(int index) {
        return faces[index];
    }

    @Override
    public int size() {
        return faces.length;
    }

    /**
     * This list with every run of equal priority read from another starting point: the turn a
     * round robin or a random spread is at. Nothing is copied, and nothing leaves its run.
     */
    List<PadFace> turned(int turn) {
        if (faces.length < 2 || oneRun && Math.floorMod(turn, faces.length) == 0) {
            return this;
        }
        return new Turned(turn);
    }

    /**
     * Where the run of equal priority that holds {@code index} ends. A list that is not a
     * sender's own (a test's, a single pad) is one run.
     */
    static int runEnd(List<PadFace> receivers, int index) {
        if (receivers instanceof Receivers sorted) {
            return sorted.ends[index];
        }
        if (receivers instanceof Turned turned) {
            return turned.sorted().ends[index];
        }
        return receivers.size();
    }

    private final class Turned extends AbstractList<PadFace> implements RandomAccess {
        private final int turn;

        private Turned(int turn) {
            this.turn = turn;
        }

        private Receivers sorted() {
            return Receivers.this;
        }

        @Override
        public PadFace get(int index) {
            int start = starts[index];
            int length = ends[index] - start;
            return length < 2 ? faces[index] : faces[start + (index - start + Math.floorMod(turn, length)) % length];
        }

        @Override
        public int size() {
            return faces.length;
        }
    }
}
