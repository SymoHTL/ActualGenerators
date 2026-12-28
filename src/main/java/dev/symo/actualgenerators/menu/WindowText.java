package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The words a window places that are neither a readout of the machine nor a line of the pad
 * windows: its name and "Inventory", the percentage written on a bar, the letters of the side
 * panel. Each is a line with the box it may draw in, the way {@link PadWindowText} has the pad
 * window's, and the screens draw none of their own. Until 2026-12-18 they did: the name and
 * "Inventory" were vanilla's labels, and the bar's percentage, the panel's letters and its "IN"
 * and "OUT" were strings a screen put at an x of its own, where no test measured them.
 * {@code MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox} measures them all, and the
 * side panel's tabs, faces and toggles are the boxes here for the drawing, the click and the test.
 */
public final class WindowText {
    /** A window's name, top left, where vanilla puts it. */
    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 25, 7, 142, 9);
    /** "Inventory" above the player's slots, up to where the status line starts. */
    public static final MachineLayout.Box INVENTORY = new MachineLayout.Box("inventory label", 8, 99, 52, 9);

    private WindowText() {
    }

    public static Line title(Component name) {
        return PadWindowText.line(TITLE, Tone.TEXT, name);
    }

    public static Line inventory(Component label) {
        return inventory(label, MachineLayout.HEIGHT);
    }

    /** The same in a window this tall. */
    public static Line inventory(Component label, int windowHeight) {
        return PadWindowText.line(inventoryBox(windowHeight), Tone.MUTED, label);
    }

    public static MachineLayout.Box inventoryBox(int windowHeight) {
        return INVENTORY.down(windowHeight - MachineLayout.HEIGHT);
    }

    /** The number written on a bar sixteen tall: centred, white on the fill. */
    public static Line barPercent(MachineLayout.Box bar, int percent) {
        return PadWindowText.aligned(PadWindowText.part(bar, "text", 0, 4, bar.width(), 8), Align.CENTRE, 0, Tone.LIGHT,
                Component.literal(Numbers.grouped(percent) + "%"));
    }

    // ------------------------------------------------------------------ the side panel

    /** A face of the cross, and the pitch of its cells. */
    public static final int FACE = 20;
    public static final int FACE_PITCH = 21;
    private static final int AUTO_WIDTH = 30;

    /** The tab of the {@code index}th kind the machine moves, along the top of the panel. */
    public static MachineLayout.Box kindTab(MachineLayout.Box panel, int index) {
        return new MachineLayout.Box("kind tab " + index, panel.x() + 6 + index * FACE_PITCH, panel.y() + 6, FACE, 17);
    }
    /**
     * A face's cell. The cube unfolded: front in the middle of the cross, back tucked into the
     * corner under the left face, which is where the rest of the genre puts it.
     */
    public static MachineLayout.Box face(MachineLayout.Box panel, RelativeSide side) {
        int column = switch (side) {
            case LEFT, BACK -> 0;
            case TOP, FRONT, BOTTOM -> 1;
            case RIGHT -> 2;
        };
        int row = switch (side) {
            case TOP -> 0;
            case LEFT, FRONT, RIGHT -> 1;
            case BACK, BOTTOM -> 2;
        };
        return new MachineLayout.Box("face " + side.name().toLowerCase(Locale.ROOT),
                panel.x() + 6 + column * FACE_PITCH, panel.y() + 27 + row * FACE_PITCH, FACE, FACE);
    }

    /** Where the block at a face is drawn, as sharp as in a slot; its way's colour stays round it. */
    public static MachineLayout.Box facePicture(MachineLayout.Box panel, RelativeSide side) {
        return PadWindowText.part(face(panel, side), "picture", 2, 2, 16, 16);
    }

    /** The face's letter, where no block stands at it. */
    public static Line faceLetter(MachineLayout.Box panel, RelativeSide side, boolean blocked) {
        return PadWindowText.aligned(PadWindowText.part(face(panel, side), "letter", 4, 6, 12, 8), Align.CENTRE, 0,
                blocked ? Tone.NA : Tone.PLAIN, letter(side));
    }

    /** One of the two toggles under the cross: pull in on the left, push out on the right. */
    public static MachineLayout.Box auto(MachineLayout.Box panel, boolean push) {
        return new MachineLayout.Box(push ? "auto out" : "auto in",
                panel.x() + 6 + (push ? AUTO_WIDTH + 2 : 0), panel.y() + 93, AUTO_WIDTH, 15);
    }

    public static Line autoWord(MachineLayout.Box panel, boolean push, boolean on) {
        return PadWindowText.line(PadWindowText.part(auto(panel, push), "text", 10, 4, AUTO_WIDTH - 11, 8), on ? Tone.PLAIN : Tone.SOFT,
                Component.translatable("gui.actualgenerators.link.button." + (push ? "out" : "in")));
    }

    private static Component letter(RelativeSide side) {
        return Component.translatable("gui.actualgenerators.side." + side.name().toLowerCase(Locale.ROOT) + ".letter");
    }
}
