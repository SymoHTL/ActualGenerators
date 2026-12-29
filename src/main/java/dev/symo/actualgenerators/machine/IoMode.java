package dev.symo.actualgenerators.machine;

import java.util.List;

/**
 * What a side does with one kind of thing. Two questions, and only {@link #NONE} answers them differently: what anybody else may do
 * through it ({@link #canInput}, {@link #canOutput}), and what the machine does itself while its automatic input or output is on
 * ({@link #pulls}, {@link #pushes}).
 */
public enum IoMode {
    DISABLED,
    INPUT,
    OUTPUT,
    BOTH,
    /** Open to everybody else, both ways, and nothing the machine does itself. Last here, because a save keeps the number of each. */
    NONE;

    private static final IoMode[] VALUES = values();
    /** The order a button goes through them in. */
    public static final List<IoMode> IN_ORDER = List.of(DISABLED, NONE, INPUT, OUTPUT, BOTH);

    /** Whether a pipe, a hopper, a pad or another machine may put something in through it. */
    public boolean canInput() {
        return this == INPUT || this == BOTH || this == NONE;
    }

    /** Whether they may take something out through it. */
    public boolean canOutput() {
        return this == OUTPUT || this == BOTH || this == NONE;
    }

    /** Whether the machine itself takes in through it, once it is set to pull. */
    public boolean pulls() {
        return this == INPUT || this == BOTH;
    }

    /** Whether the machine itself gives out through it, once it is set to push. */
    public boolean pushes() {
        return this == OUTPUT || this == BOTH;
    }

    /** Whether the machine itself uses it at all: any side but one that is shut and one that is left to the others. */
    public boolean isWorked() {
        return pulls() || pushes();
    }

    /** Whether anything passes at all. */
    public boolean isActive() {
        return this != DISABLED;
    }

    /** Cycles through the modes, for click-to-configure UI. */
    public IoMode next() {
        return step(IN_ORDER, false);
    }

    /** The one before: what a right click on a button that cycles gives. */
    public IoMode previous() {
        return step(IN_ORDER, true);
    }

    /** One on or one back among {@code choices}, for a side that has not all of them; from one that is none of them to the first. */
    public IoMode step(List<IoMode> choices, boolean back) {
        int at = choices.indexOf(this);
        return at < 0 ? choices.getFirst() : choices.get(Math.floorMod(at + (back ? -1 : 1), choices.size()));
    }

    public static IoMode byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : DISABLED;
    }
}
