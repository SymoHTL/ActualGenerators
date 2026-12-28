package dev.symo.actualgenerators.stats;

import dev.symo.actualgenerators.config.ServerConfig;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * All that is counted of one network or one block: a {@link Book} for each {@link Subject} it has
 * something of, and what it held where it is a store. {@link Counting} says when there is one.
 *
 * <p>It has a clock of its own, seconds since it began, so every second in it is a whole one.
 */
public class Ledger {
    /** Ticks in a second. */
    public static final int SECOND = 20;

    private long began;
    private long time;
    private long now;
    private final Book<?>[] books = new Book<?>[Subject.all().size()];
    private Series stored = Series.level();

    public Ledger(long time) {
        began = time;
        this.time = time;
    }

    /** Sets its clock to a game time. One that lies before the beginning begins it anew: nothing in it is older than now. */
    final void at(long time) {
        if (time < began) {
            began = time;
            close();
            stored = Series.level();
        }
        this.time = time;
        now = (time - began) / SECOND;
    }

    /** Lets go of everything: a line somebody still holds is then a name and nothing more. */
    final void close() {
        for (Book<?> book : books) {
            if (book != null) {
                book.close();
            }
        }
        Arrays.fill(books, null);
    }

    /** The game time it was last set to. */
    public final long time() {
        return time;
    }

    /** The game time it began at: nothing before it was counted. */
    public final long began() {
        return began;
    }

    /** The second that is running: as many are over as this says. */
    public final long now() {
        return now;
    }

    @SuppressWarnings("unchecked")
    public final <K> Book<K> book(Subject<K> subject) {
        Book<K> book = (Book<K>) books[subject.index()];
        if (book == null) {
            book = new Book<>(this, subject, ServerConfig.tuning().statisticsThings());
            books[subject.index()] = book;
        }
        return book;
    }

    /** The same, or null where nothing was ever written: asking makes no empty one. */
    @SuppressWarnings("unchecked")
    public final <K> @Nullable Book<K> written(Subject<K> subject) {
        return (Book<K>) books[subject.index()];
    }

    /** What the store holds now. */
    public final void holds(long amount) {
        stored.set(now, amount);
    }

    /** What it held over time. */
    public final Series stored() {
        return stored;
    }

    /** What it weighs, in bytes, the things' own names left out: for a rig that says what counting costs. */
    public final long weight() {
        long weight = stored.weight() + 64;
        for (Book<?> book : books) {
            weight += book == null ? 4 : 4 + 120 + book.weight();
        }
        return weight;
    }
}
