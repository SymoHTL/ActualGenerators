package dev.symo.actualgenerators.menu;

import org.jetbrains.annotations.Nullable;

/**
 * What a click and the mouse wheel press on a button that is turned ({@link Turn}). A notch down is a left click and a
 * notch up a right one; a switch is put on by a notch up and off by a notch down, and pressed only where that changes it; a
 * number goes up with a notch up.
 */
public final class Wheel {
    /** How long a switch counts as what it was last asked to be: until the server's answer shows on it. */
    public static final long MILLIS = 1000;
    /** A touchpad sends a notch in small pieces, and ten tenths are a little less than one. */
    private static final double NOTCH = 1 - 1.0E-4;

    private MachineLayout.@Nullable Box over;
    private double turned;
    private int asked = Turn.NOTHING;
    private boolean wanted;
    private long until;

    /** The id a click presses, or {@link Turn#NOTHING}: on a number it is for its arrows to say, which are half of it each. */
    public int click(Turn turn, int button, long now) {
        int id = turn.isNumber() ? Turn.NOTHING : button == 0 ? turn.on() : button == 1 ? turn.back() : Turn.NOTHING;
        if (id != Turn.NOTHING && turn.isSwitch()) {
            ask(turn, !isOn(turn, now), now);
        }
        return id;
    }

    /**
     * The id the wheel presses, or {@link Turn#NOTHING}: one press at most, however far it went at once.
     *
     * @param by how far, up above zero
     */
    public int scroll(Turn turn, double by, long now) {
        if (turn.asks()) {
            return Turn.NOTHING;
        }
        if (!turn.box().equals(over) || turned * by < 0) {
            turned = 0;
        }
        over = turn.box();
        turned += by;
        if (Math.abs(turned) < NOTCH) {
            return Turn.NOTHING;
        }
        boolean up = turned > 0;
        turned = 0;
        if (!turn.isSwitch()) {
            return up ? turn.back() : turn.on();
        }
        if (isOn(turn, now) == up) {
            return Turn.NOTHING;
        }
        ask(turn, up, now);
        return turn.on();
    }

    private boolean isOn(Turn turn, long now) {
        return turn.on() == asked && now < until ? wanted : Boolean.TRUE.equals(turn.lit());
    }

    private void ask(Turn turn, boolean on, long now) {
        asked = turn.on();
        wanted = on;
        until = now + MILLIS;
    }
}
