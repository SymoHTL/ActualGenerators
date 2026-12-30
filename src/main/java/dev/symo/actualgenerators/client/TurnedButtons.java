package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Wheel;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

/**
 * The buttons that are turned, by a click or by the mouse wheel, in every window of ours. {@link WindowScreen},
 * {@link SlotlessScreen} and {@link DialogScreen} bring the clicks and the wheel here, and which buttons there are is
 * the menu's word ({@link dev.symo.actualgenerators.menu.Turns}): a window has nothing more to do. Gates
 * {@code checkCyclesGoBothWays} and {@code WheelTests}.
 */
final class TurnedButtons {
    interface Window {
        /** The one under the mouse as the window stands, or null. */
        @Nullable Turn turnAt(double mouseX, double mouseY);

        /** A press of one of its ids, with the sound a button makes. */
        void pressTurn(int id);
    }

    private final Window window;
    private final Wheel wheel = new Wheel();

    TurnedButtons(Window window) {
        this.window = window;
    }

    /** Which of its steps a number goes by: Ctrl is the big one, Shift (or the right button) the middle one. */
    static int stepSize(boolean right) {
        if (Screen.hasControlDown()) {
            return 2;
        }
        return right || Screen.hasShiftDown() ? 1 : 0;
    }

    /** The same where a number has two steps only. */
    static boolean isBigStep(boolean right) {
        return stepSize(right) > 0;
    }

    /** How far the wheel was turned. A Mac turns it sideways while Shift is held; the game's own hotbar reads that the same way. */
    static double notches(double sideways, double by) {
        return by == 0 ? -sideways : by;
    }

    /** @return whether the click was one of theirs */
    boolean click(double mouseX, double mouseY, int button) {
        Turn turn = window.turnAt(mouseX, mouseY);
        int id = turn == null ? Turn.NOTHING : wheel.click(turn, button, Util.getMillis());
        if (id != Turn.NOTHING) {
            window.pressTurn(id);
        }
        return id != Turn.NOTHING;
    }

    /** @return whether the mouse is on one of theirs, which keeps the wheel though there may be nothing left to press */
    boolean scroll(double mouseX, double mouseY, double by) {
        Turn turn = by == 0 ? null : window.turnAt(mouseX, mouseY);
        int id = turn == null ? Turn.NOTHING : wheel.scroll(turn.by(stepSize(false)), by, Util.getMillis());
        if (id != Turn.NOTHING) {
            window.pressTurn(id);
        }
        // One the wheel leaves alone is as if there were none: the list it lies in scrolls on.
        return turn != null && !turn.asks();
    }
}
