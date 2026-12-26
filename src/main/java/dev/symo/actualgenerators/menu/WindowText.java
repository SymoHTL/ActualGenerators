package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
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
    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 8, 6, 160, 9);
    /** "Inventory" above the player's slots, up to where the status line starts. */
    public static final MachineLayout.Box INVENTORY = new MachineLayout.Box("inventory label", 8, 100, 52, 9);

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
        return PadWindowText.line(inventoryBox(windowHeight), Tone.TEXT, label);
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
    public static final int FACE = 18;
    private static final int TAB_PITCH = 20;
    private static final int AUTO_WIDTH = 26;

    /** The tab of the {@code index}th kind the machine moves, along the top of the panel. */
    public static MachineLayout.Box kindTab(MachineLayout.Box panel, int index) {
        return new MachineLayout.Box("kind tab " + index, panel.x() + 2 + index * TAB_PITCH, panel.y() + 2, 18, 14);
    }

    public static Line kindLetter(MachineLayout.Box panel, int index, TransferKind kind, boolean active) {
        return PadWindowText.line(PadWindowText.part(kindTab(panel, index), "letter", 6, 3, 10, 8),
                active ? Tone.PLAIN : Tone.TEXT, Component.literal(OverviewWindowText.kindLetter(kind)));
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
                panel.x() + 4 + column * FACE, panel.y() + 20 + row * FACE, FACE, FACE);
    }

    /** An item's picture is sixteen wide; in a face's cell it is drawn this wide, so the mode's colour stays round it. */
    public static final int FACE_PICTURE = 11;

    /** Where the block at a face is drawn: in the middle of the cell's colour. */
    public static MachineLayout.Box facePicture(MachineLayout.Box panel, RelativeSide side) {
        return PadWindowText.part(face(panel, side), "picture", 3, 3, FACE_PICTURE, FACE_PICTURE);
    }

    /** The face's letter, where no block stands at it. */
    public static Line faceLetter(MachineLayout.Box panel, RelativeSide side, boolean blocked) {
        return PadWindowText.line(PadWindowText.part(face(panel, side), "letter", 5, 5, 11, 8),
                blocked ? Tone.MUTED : Tone.DARK, Component.literal(letter(side)));
    }

    /** One of the two toggles under the cross: pull in on the left, push out on the right. */
    public static MachineLayout.Box auto(MachineLayout.Box panel, boolean push) {
        return new MachineLayout.Box(push ? "auto out" : "auto in",
                panel.x() + 4 + (push ? AUTO_WIDTH + 2 : 0), panel.y() + 76, AUTO_WIDTH, 16);
    }

    public static Line autoWord(MachineLayout.Box panel, boolean push, boolean on) {
        MachineLayout.Box button = auto(panel, push);
        return PadWindowText.aligned(PadWindowText.part(button, "text", 2, 4, button.width() - 4, 8), Align.CENTRE, 0,
                on ? Tone.PLAIN : Tone.TEXT, Component.literal(push ? "OUT" : "IN"));
    }

    private static String letter(RelativeSide side) {
        return switch (side) {
            case FRONT -> "F";
            case BACK -> "B";
            case LEFT -> "L";
            case RIGHT -> "R";
            case TOP -> "U";
            case BOTTOM -> "D";
        };
    }
}
