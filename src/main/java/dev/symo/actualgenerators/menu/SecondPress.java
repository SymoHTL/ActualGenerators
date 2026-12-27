package dev.symo.actualgenerators.menu;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The one way a window asks before it does what cannot be taken back: the first press only asks, the button turns red
 * and its tooltip says what is lost, the second press within {@link #MILLIS} does it. The menu says which presses those
 * are ({@link Asks}), the screen keeps one of these and shows it.
 */
public final class SecondPress {
    /** How long the first press is remembered. */
    public static final long MILLIS = 3000;
    private static final int NONE = Integer.MIN_VALUE;

    private int asked = NONE;
    private long until;

    /** A window with presses that cannot be taken back. */
    public interface Asks {
        /** Whether the first press of this button only asks, as the window stands now. */
        boolean asksTwice(int button);

        /** The button's tooltip once it has asked: what a second press does, then what is lost with it. */
        List<Component> askedAgain(int button);
    }

    /** Whether the press goes through: at once where nothing is lost, else as the second one in time. */
    public boolean goesThrough(Asks menu, int button, long now) {
        boolean goes = !menu.asksTwice(button) || isArmed(button, now);
        asked = goes ? NONE : button;
        until = now + MILLIS;
        return goes;
    }

    public boolean isArmed(int button, long now) {
        return asked == button && now < until;
    }

    /** What the press was about is not there any more. */
    public void forget() {
        asked = NONE;
    }
}
