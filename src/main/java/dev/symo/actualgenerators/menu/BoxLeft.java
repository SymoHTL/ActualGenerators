package dev.symo.actualgenerators.menu;

/**
 * The ways out of a box to type in, one rule for every window: Enter takes what stands there and says so when it does
 * not fit, a click beside it takes it where it fits, and Escape throws it away.
 */
public enum BoxLeft {
    ENTER, CLICK, ESCAPE;

    /** Whether the text is taken. */
    public boolean takes(boolean fits) {
        return fits && this != ESCAPE;
    }

    /** Whether the box shuts: only Enter on a text that does not fit leaves it open, in red. */
    public boolean shuts(boolean fits) {
        return fits || this != ENTER;
    }
}
