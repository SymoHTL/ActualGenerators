package dev.symo.actualgenerators.menu;

import org.jetbrains.annotations.Nullable;

/**
 * What a mouse chooses in a text: a press sets the cursor, a held one chooses from there on, a second press in the same
 * place takes the word and goes on by words, and one with shift chooses up to it. The box to type in says where in the
 * text the pointer is and shows what comes back.
 */
public final class TextPick {
    /** How soon a second press in the same place is a double click. */
    public static final long TWICE_MILLIS = 350;

    /** @param gap the gap between two letters nearest the pointer; @param letter the letter it is on */
    public record Spot(int gap, int letter) {
    }

    /** What is chosen: from where it was begun to where the cursor stands. */
    public record Choice(int anchor, int cursor) {
    }

    private Spot pressed = new Spot(-1, -1);
    private long pressedAt;
    /** Whether the last press was the first of its place: a third is a plain one again. */
    private boolean first;
    private int from;
    private int to;
    private boolean words;
    private boolean moved;

    /** @param extendsFrom with shift held, where what is chosen already begins; -1 without */
    public Choice press(String text, Spot spot, int extendsFrom, long now) {
        boolean twice = first && spot.letter() == pressed.letter() && now - pressedAt <= TWICE_MILLIS && extendsFrom < 0;
        first = !twice;
        pressed = spot;
        pressedAt = now;
        words = twice;
        moved = false;
        if (words) {
            from = wordStart(text, spot.letter());
            to = wordEnd(text, spot.letter());
            return new Choice(from, to);
        }
        from = to = extendsFrom >= 0 ? extendsFrom : spot.gap();
        return new Choice(from, spot.gap());
    }

    /** The mouse, still held, is here now; null while it has not left the letter it was pressed on, so a shaken click changes nothing. */
    public @Nullable Choice pull(String text, Spot spot) {
        if (!moved && spot.gap() == pressed.gap()) {
            return null;
        }
        moved = true;
        first = false;
        if (!words) {
            return new Choice(from, spot.gap());
        }
        return spot.letter() < from ? new Choice(to, wordStart(text, spot.letter()))
                : new Choice(from, Math.max(to, spot.letter() < to ? to : wordEnd(text, spot.letter())));
    }

    private static int wordStart(String text, int letter) {
        int on = letterAt(text, letter);
        int at = on;
        while (at > 0 && kind(text.charAt(at - 1)) == kind(text.charAt(on))) {
            at--;
        }
        return at;
    }

    private static int wordEnd(String text, int letter) {
        int on = letterAt(text, letter);
        int at = on;
        while (at < text.length() && kind(text.charAt(at)) == kind(text.charAt(on))) {
            at++;
        }
        return at;
    }

    /** Past the end of a line it is the line's last word. */
    private static int letterAt(String text, int letter) {
        int at = Math.clamp(letter, 0, text.length());
        return at > 0 && (at == text.length() || text.charAt(at) == '\n') ? at - 1 : at;
    }

    /** Letters and digits are a word, so are the gaps between two, and signs that stand together. */
    private static int kind(char letter) {
        return Character.isLetterOrDigit(letter) || letter == '_' ? 0 : letter == '\n' ? 1 : Character.isWhitespace(letter) ? 2 : 3;
    }
}
