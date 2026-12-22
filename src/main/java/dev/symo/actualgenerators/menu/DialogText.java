package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The three windows made of the game's own buttons: the config card's question, the Linking
 * Tool's overlay switches and the calculator's goal. None has a menu, so their boxes and words are here, measured from
 * the dialog's top left corner, and the screens place their buttons and their title by them. The
 * game scrolls a button's word when it is wider than the button less four pixels; a line here
 * is held to fitting whole ({@code MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox}),
 * so no button of ours scrolls.
 */
public final class DialogText {
    private static final int BUTTON_HEIGHT = 20;
    private static final int PITCH = 24;

    private DialogText() {
    }

    private static Line title(MachineLayout.Box box, String key) {
        return PadWindowText.aligned(box, Align.CENTRE, 0, Tone.LIGHT, Component.translatable(key));
    }

    // ------------------------------------------------------------------ the config card's question

    /**
     * As wide as its longest word needs: at 220 "This pad and every touching pad on the same
     * face" was 257 pixels on a button with room for 216, and the game scrolled it. The dialog
     * stands alone on the screen, so it is the button that grew, not the sentence that the
     * guide quotes that shrank.
     */
    public static final int APPLY_WIDTH = 264;
    public static final MachineLayout.Box APPLY_TITLE = new MachineLayout.Box("title", 0, 0, APPLY_WIDTH, 9);
    public static final MachineLayout.Box APPLY_THIS = new MachineLayout.Box("this pad", 0, 20, APPLY_WIDTH, BUTTON_HEIGHT);
    public static final MachineLayout.Box APPLY_FLOOD =
            new MachineLayout.Box("touching pads", 0, 20 + PITCH, APPLY_WIDTH, BUTTON_HEIGHT);
    public static final MachineLayout.Box APPLY_CANCEL =
            new MachineLayout.Box("cancel", 0, 20 + PITCH * 2 + 6, APPLY_WIDTH, BUTTON_HEIGHT);
    public static final int APPLY_HEIGHT = APPLY_CANCEL.y() + BUTTON_HEIGHT;

    public static List<MachineLayout.Box> applyChrome() {
        return List.of(APPLY_TITLE, APPLY_THIS, APPLY_FLOOD, APPLY_CANCEL);
    }

    public static Line applyTitle() {
        return title(APPLY_TITLE, "gui.actualgenerators.card.apply.title");
    }

    public static Line applyThis() {
        return PadWindowText.onButton(APPLY_THIS, Tone.LIGHT, Component.translatable("gui.actualgenerators.card.apply.this"));
    }

    public static Line applyFlood() {
        return PadWindowText.onButton(APPLY_FLOOD, Tone.LIGHT, Component.translatable("gui.actualgenerators.card.apply.flood"));
    }

    public static Line applyCancel() {
        return PadWindowText.onButton(APPLY_CANCEL, Tone.LIGHT, CommonComponents.GUI_CANCEL);
    }

    // ------------------------------------------------------------------ the overlay's switches

    public static final int OVERLAY_WIDTH = 150;
    /** The switches in the order they stand; each is a key under {@code gui.actualgenerators.link.overlay.}. */
    public static final List<String> OVERLAY_SWITCHES = List.of("pads", "lines", "sphere", "through_walls");
    public static final MachineLayout.Box OVERLAY_TITLE = new MachineLayout.Box("title", 0, 0, OVERLAY_WIDTH, 9);
    public static final MachineLayout.Box OVERLAY_DONE = new MachineLayout.Box("done", 0,
            18 + PITCH * OVERLAY_SWITCHES.size() + 6, OVERLAY_WIDTH, BUTTON_HEIGHT);
    public static final int OVERLAY_HEIGHT = OVERLAY_DONE.y() + BUTTON_HEIGHT;

    public static MachineLayout.Box overlaySwitch(int index) {
        return new MachineLayout.Box("switch " + OVERLAY_SWITCHES.get(index), 0, 18 + PITCH * index, OVERLAY_WIDTH, BUTTON_HEIGHT);
    }

    public static List<MachineLayout.Box> overlayChrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(OVERLAY_TITLE, OVERLAY_DONE));
        for (int index = 0; index < OVERLAY_SWITCHES.size(); index++) {
            boxes.add(overlaySwitch(index));
        }
        return boxes;
    }

    public static Line overlayTitle() {
        return title(OVERLAY_TITLE, "gui.actualgenerators.link.overlay.options");
    }

    /** What a switch is called; the game writes "name: ON" or "name: OFF" on its button. */
    public static Component overlayCaption(int index) {
        return Component.translatable("gui.actualgenerators.link.overlay." + OVERLAY_SWITCHES.get(index));
    }

    public static Line overlayDone() {
        return PadWindowText.onButton(OVERLAY_DONE, Tone.LIGHT, CommonComponents.GUI_DONE);
    }

    /** A switch's button at its longer word, the way the game composes it. */
    public static Line overlaySwitchWord(int index) {
        return PadWindowText.onButton(overlaySwitch(index), Tone.LIGHT,
                Component.empty().append(overlayCaption(index)).append(": OFF"));
    }

    // ------------------------------------------------------------------ the calculator's goal

    public static final int RATE_WIDTH = 150;
    public static final MachineLayout.Box RATE_TITLE = new MachineLayout.Box("title", 0, 0, RATE_WIDTH, 9);
    public static final MachineLayout.Box RATE_FIELD = new MachineLayout.Box("the rate", 0, 16, RATE_WIDTH, BUTTON_HEIGHT);
    public static final MachineLayout.Box RATE_FIND = new MachineLayout.Box("find", 0, 16 + PITCH, 74, BUTTON_HEIGHT);
    public static final MachineLayout.Box RATE_CANCEL = new MachineLayout.Box("cancel", 76, 16 + PITCH, 74, BUTTON_HEIGHT);
    public static final int RATE_HEIGHT = RATE_CANCEL.y() + BUTTON_HEIGHT;
    /** What a goal is counted in, each a key under {@code jei.actualgenerators.calculator.rate.}. */
    public static final List<String> RATE_UNITS = List.of("items", "fluid", "energy");

    public static List<MachineLayout.Box> rateChrome() {
        return List.of(RATE_TITLE, RATE_FIELD, RATE_FIND, RATE_CANCEL);
    }

    public static Line rateTitle(String unit) {
        return title(RATE_TITLE, "jei.actualgenerators.calculator.rate." + unit);
    }

    public static Line rateFind() {
        return PadWindowText.onButton(RATE_FIND, Tone.LIGHT, Component.translatable("jei.actualgenerators.calculator.find"));
    }

    public static Line rateCancel() {
        return PadWindowText.onButton(RATE_CANCEL, Tone.LIGHT, CommonComponents.GUI_CANCEL);
    }
}
