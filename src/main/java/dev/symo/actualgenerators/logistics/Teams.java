package dev.symo.actualgenerators.logistics;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Who plays together, asked of whatever mod knows (compat/ftbteams): the one door, so nothing out
 * here names that mod. It is asked at every use of a team's network and never written down: a list
 * of our own would go stale the moment somebody leaves.
 */
public final class Teams {
    /** The players' teams, as the mod that has them answers. */
    public interface Book {
        /** Whether an answer can be had now: not before that mod has read its own save. */
        boolean canTell();

        boolean together(UUID one, UUID other);
    }

    private static volatile @Nullable Book book;

    private Teams() {
    }

    /** Puts a mod's book in the door; what was there before comes back (a test puts it back). */
    public static @Nullable Book open(@Nullable Book teams) {
        Book before = book;
        book = teams;
        return before;
    }

    /** Whether there are teams at all, so whether a network can be set to one. */
    public static boolean exist() {
        return book != null;
    }

    /**
     * Whether nobody can say right now who is in whose team: no such mod any more, or it has not
     * read its save yet. Nobody is let in then, and nobody's pads are taken off either.
     */
    public static boolean unknown() {
        Book teams = book;
        return teams == null || !teams.canTell();
    }

    /** Whether two players are in one team; not when nobody can say. */
    public static boolean together(@Nullable UUID one, @Nullable UUID other) {
        Book teams = book;
        return one != null && other != null && teams != null && teams.canTell() && teams.together(one, other);
    }
}
