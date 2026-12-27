package dev.symo.actualgenerators.stats;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything one {@link Ledger} has counted of one {@link Subject}: a total, a total for each lane (a
 * network's channels) and a line for each thing by name.
 *
 * <p>There is room for so many lines and no more. A thing that comes when the book is full gets the line
 * of the one that moved least in all the time it knows of, and what that one had goes to {@link #others},
 * so the lines and the others together are the total at any time. That happens a few times a second at the
 * most: a chest of a thousand enchanted books is a thousand things, and past that they are in the others
 * at once.
 *
 * <p>Whoever writes keeps the line it used last and hands it in again: then the thing is compared once
 * and never hashed. A line that was let go, or is another ledger's, is found out and looked up anew.
 */
public final class Book<K> {
    /** How far back a lane goes, in seconds. */
    public static final int LANE_SECONDS = 10;
    /** How many lines a full book gives to another thing in one second. */
    static final int LET_GO_A_SECOND = 8;

    /** One thing by name. */
    public static final class Line<K> {
        private static int made;

        private final int id = made++;
        private final K what;
        private Series flow;
        private Series @Nullable [] lanes;
        /** The book it is in; null once it was let go. */
        private @Nullable Book<K> book;

        /** Out of the book. Whoever kept it to hand it in again must not keep the numbers with it. */
        private void letGo() {
            book = null;
            flow = null;
            lanes = null;
        }

        private Line(Book<K> book, K what, Series flow) {
            this.book = book;
            this.what = what;
            this.flow = flow;
        }

        /** Another number for every line there ever was since the game was started. */
        public int id() {
            return id;
        }

        public K what() {
            return what;
        }

        public Series flow() {
            return flow;
        }
    }

    private final Ledger ledger;
    private final Subject<K> subject;
    private final int room;
    private final Object2ObjectOpenCustomHashMap<K, Line<K>> lines;
    private final Series total = Series.flow();
    private @Nullable Series others;
    private Series @Nullable [] lanes;
    /** The second lines were last let go in, and how many. */
    private long letGoAt;
    private int letGo;

    Book(Ledger ledger, Subject<K> subject, int things) {
        this.ledger = ledger;
        this.subject = subject;
        this.room = Math.max(1, subject.room(things));
        this.lines = new Object2ObjectOpenCustomHashMap<>(subject.same());
    }

    // ------------------------------------------------------------------ writing

    /** So much went by that nobody asks the name of. */
    public void add(long amount) {
        total.add(ledger.now(), amount);
    }

    /**
     * So much of a thing went by, on a lane or, with a negative one, on none.
     *
     * @param last the line this writer used last, whatever it was
     * @return the line to hand in the next time; null while there is none for this thing
     */
    public @Nullable Line<K> add(@Nullable Line<?> last, K thing, int lane, long amount) {
        if (amount <= 0) {
            return known(last);
        }
        Line<K> line = known(last);
        if (line == null || !subject.same().equals(line.what, thing)) {
            line = find(thing);
        }
        addTo(line, lane, amount);
        return line;
    }

    /** The line somebody kept, where it still is one of this book's. */
    @SuppressWarnings("unchecked")
    public @Nullable Line<K> known(@Nullable Line<?> line) {
        return line != null && line.book == this ? (Line<K>) line : null;
    }

    /** The line of a thing, looked up; a new one where it has none; null where there is no room for it. */
    public @Nullable Line<K> find(K thing) {
        Line<K> line = lines.get(thing);
        return line != null ? line : open(thing);
    }

    /** The same for a writer whose line stands for one thing for good; null for a line there was no room for. */
    public void addTo(@Nullable Line<K> line, int lane, long amount) {
        long now = ledger.now();
        total.add(now, amount);
        if (lane >= 0) {
            lanes = grown(lanes, lane);
            lanes[lane].add(now, amount);
        }
        if (line == null) {
            others().add(now, amount);
            return;
        }
        line.flow.add(now, amount);
        if (lane >= 0) {
            line.lanes = grown(line.lanes, lane);
            line.lanes[lane].add(now, amount);
        }
    }

    private @Nullable Line<K> open(K thing) {
        Series flow = lines.size() < room ? Series.flow() : letOneGo();
        if (flow == null) {
            return null;
        }
        Line<K> line = new Line<>(this, subject.copy(thing), flow);
        lines.put(line.what, line);
        return line;
    }

    /** @return the numbers of the line that moved least, emptied for another; null when enough were let go this second */
    private @Nullable Series letOneGo() {
        long now = ledger.now();
        if (now != letGoAt) {
            letGoAt = now;
            letGo = 0;
        }
        if (letGo >= LET_GO_A_SECOND) {
            return null;
        }
        letGo++;
        Line<K> least = null;
        long fewest = Long.MAX_VALUE;
        for (Line<K> line : lines.values()) {
            long known = line.flow.known(now);
            if (known < fewest) {
                fewest = known;
                least = line;
            }
        }
        lines.remove(least.what);
        Series flow = least.flow;
        least.letGo();
        others().absorb(flow, now);
        flow.clear();
        return flow;
    }

    void close() {
        lines.values().forEach(Line::letGo);
        lines.clear();
    }

    private Series others() {
        if (others == null) {
            others = Series.flow();
        }
        return others;
    }

    private static Series[] grown(Series @Nullable [] lanes, int lane) {
        if (lanes == null || lanes.length <= lane) {
            lanes = lanes == null ? new Series[lane + 1] : java.util.Arrays.copyOf(lanes, lane + 1);
        }
        if (lanes[lane] == null) {
            lanes[lane] = Series.brief(LANE_SECONDS);
        }
        return lanes;
    }

    // ------------------------------------------------------------------ reading

    /** All that went by, named or not. */
    public Series total() {
        return total;
    }

    /** What went by of the things that have no line; null while every one has. */
    public @Nullable Series nameless() {
        return others;
    }

    /** What went by on one lane in the last few seconds. */
    public long lane(int lane, int seconds) {
        return last(lanes, lane, seconds);
    }

    /** What went by of one thing on one lane in the last few seconds. */
    public long lane(Line<K> line, int lane, int seconds) {
        return last(line.lanes, lane, seconds);
    }

    private long last(Series @Nullable [] of, int lane, int seconds) {
        return of == null || lane < 0 || lane >= of.length || of[lane] == null ? 0 : of[lane].last(seconds, ledger.now());
    }

    /** Every thing that has a line, in no order. */
    public List<Line<K>> lines() {
        return new ArrayList<>(lines.values());
    }

    /** What it weighs, in bytes, the things themselves left out: a rig says how much a full one takes. */
    long weight() {
        long weight = total.weight() + (others == null ? 0 : others.weight()) + weight(lanes);
        for (Line<K> line : lines.values()) {
            // The line, its place in the table and the numbers.
            weight += 40 + 12 + line.flow.weight() + weight(line.lanes);
        }
        return weight;
    }

    private static long weight(Series @Nullable [] lanes) {
        long weight = 0;
        for (int lane = 0; lanes != null && lane < lanes.length; lane++) {
            weight += 4 + (lanes[lane] == null ? 0 : lanes[lane].weight());
        }
        return weight;
    }
}
