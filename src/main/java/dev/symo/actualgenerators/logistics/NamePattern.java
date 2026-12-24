package dev.symo.actualgenerators.logistics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a player types to find things by their name ({@link FilterContents.Kind#NAME}): part of a name or of
 * an id, upper and lower case alike. A {@code *} stands for anything and then the whole name has to fit,
 * so {@code raw *} is what begins with "raw "; a {@code |} between two of them means either.
 *
 * <p>Never a regular expression: a player's text runs on the server for every kind of thing a pad
 * looks at, and some expressions take minutes on one name.
 */
public final class NamePattern {
    public static final int LONGEST = 64;
    public static final NamePattern NONE = new NamePattern("");

    private final String text;
    /** Per choice the pieces between its stars; one piece alone is looked for anywhere in a name. */
    private final List<String[]> choices = new ArrayList<>();

    private NamePattern(String text) {
        this.text = text;
        for (String choice : text.toLowerCase(Locale.ROOT).split("\\|")) {
            if (!choice.isBlank()) {
                choices.add(choice.strip().split("\\*", -1));
            }
        }
    }

    public static NamePattern of(String text) {
        String kept = text.strip();
        if (kept.length() > LONGEST) {
            kept = kept.substring(0, LONGEST).strip();
        }
        NamePattern pattern = new NamePattern(kept);
        return pattern.choices.isEmpty() ? NONE : pattern;
    }

    /** As it was typed. */
    public String text() {
        return text;
    }

    /** Nothing was typed: then there is no name to ask for. */
    public boolean isBlank() {
        return choices.isEmpty();
    }

    /** Whether it fits what a thing always is, whatever a player has named it. */
    boolean fitsId(ThingNames thing) {
        return fitsOneOf(thing.ids());
    }

    boolean fits(ThingNames thing, boolean written) {
        return fitsId(thing) || fits(thing.name()) || written && fitsOneOf(thing.written());
    }

    private boolean fitsOneOf(List<String> names) {
        for (String name : names) {
            if (fits(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean fits(String name) {
        for (String[] pieces : choices) {
            if (pieces.length == 1 ? name.contains(pieces[0]) : fits(name, pieces)) {
                return true;
            }
        }
        return false;
    }

    /** The first piece begins the name, the last ends it, and those between follow one another. */
    private static boolean fits(String name, String[] pieces) {
        String last = pieces[pieces.length - 1];
        if (!name.startsWith(pieces[0]) || !name.endsWith(last)) {
            return false;
        }
        int from = pieces[0].length();
        int until = name.length() - last.length();
        for (int piece = 1; piece < pieces.length - 1; piece++) {
            int at = name.indexOf(pieces[piece], from);
            if (at < 0) {
                return false;
            }
            from = at + pieces[piece].length();
        }
        return from <= until;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NamePattern pattern && text.equals(pattern.text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }

    @Override
    public String toString() {
        return text;
    }
}
