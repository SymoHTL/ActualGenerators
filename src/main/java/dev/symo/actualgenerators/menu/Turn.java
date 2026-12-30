package dev.symo.actualgenerators.menu;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A button that is turned: one that goes through its settings, a left click one on and a right click one back, or a
 * switch, which a click flips. The mouse wheel turns every one of them too ({@link Wheel}). A window's menu names
 * them ({@link Turns}), and from there alone the screen's clicks and its wheel know them, so a new button has both
 * by being named.
 *
 * <p>A number is counted up by a notch up and down by one down, by as much as a press of its arrows; a click on it
 * is its arrows' own. What does something once (Build, Reset, a tab) and one row of several to pick from are none.
 *
 * @param on   the id a left click presses, and a notch down
 * @param back the id a right click presses, or {@link #NOTHING}
 * @param lit  whether a switch is on; null for a button that goes through its settings
 * @param asks whether one of its presses asks for a second one first ({@link SecondPress}). The wheel leaves such a button to the
 *             clicks: a hand that scrolls a list and comes over it has decided nothing
 * @param steps the presses of a number's arrows; null for whatever is no number
 */
public record Turn(MachineLayout.Box box, int on, int back, @Nullable Boolean lit, boolean asks, @Nullable Steps steps) {
    /** No id of a button: ids below zero are the presses a screen keeps to itself. */
    public static final int NOTHING = Integer.MIN_VALUE;

    /** What the arrows beside a number press. */
    public interface Steps {
        /**
         * @param size 0 for the small step, 1 for the one with Shift, 2 for the one with Ctrl
         * @return the id of the press, or {@link #NOTHING} at the end of the number
         */
        int press(int size, boolean up);
    }

    /** A button that goes through its settings, both ways. */
    public static Turn cycle(MachineLayout.Box box, int on, int back) {
        return new Turn(box, on, back, null, false, null);
    }

    /** A number with an arrow either way, both of them and what is between them. */
    public static Turn number(MachineLayout.Box box, Steps steps) {
        return new Turn(box, NOTHING, NOTHING, null, false, steps).by(0);
    }

    /** The same number with steps of this size; anything else as it is. */
    public Turn by(int size) {
        return steps == null ? this : new Turn(box, steps.press(size, false), steps.press(size, true), null, asks, steps);
    }

    /** The same button, while a press of it takes something that does not come back by turning on. */
    public Turn asking(boolean asks) {
        return new Turn(box, on, back, lit, asks, steps);
    }

    /** A switch that only a left click flips. */
    public static Turn toggle(MachineLayout.Box box, int id, boolean lit) {
        return new Turn(box, id, NOTHING, lit, false, null);
    }

    /** A switch that either click flips. */
    public static Turn eitherWay(MachineLayout.Box box, int id, boolean lit) {
        return new Turn(box, id, id, lit, false, null);
    }

    public boolean isSwitch() {
        return lit != null;
    }

    public boolean isNumber() {
        return steps != null;
    }

    /** The first of them under a point of the window, or null. */
    public static @Nullable Turn at(List<Turn> turns, double x, double y) {
        for (Turn turn : turns) {
            MachineLayout.Box box = turn.box;
            if (x >= box.x() && x < box.x() + box.width() && y >= box.y() && y < box.y() + box.height()) {
                return turn;
            }
        }
        return null;
    }
}
