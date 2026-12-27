package dev.symo.actualgenerators.menu;

import java.util.Locale;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import java.util.List;

/**
 * Where the fixed parts of a machine window sit.
 *
 * <p>Screens are client-only, so a test running on a server cannot ask one where it drew things.
 * The coordinates therefore live here, on the menu side, and the screens read them. That is the
 * whole point of this class: one place says where the energy bar, the overclock bar, the buttons
 * and the gauge are, so a slot laid on top of one of them is a clash a test can find rather than
 * something a player has to notice.
 *
 * <p>Boxes are the area actually drawn, frames included, in window coordinates.
 */
public final class MachineLayout {
    public static final int WIDTH = 176;
    public static final int HEIGHT = 194;

    /** A rectangle in window coordinates, named so a clash can say what clashed with what. */
    public record Box(String name, int x, int y, int width, int height) {
        /** The same box with a border of {@code amount} pixels on every side. */
        public Box grow(int amount) {
            return new Box(name, x - amount, y - amount, width + amount * 2, height + amount * 2);
        }

        /** The same box lower down. */
        public Box down(int pixels) {
            return pixels == 0 ? this : new Box(name, x, y + pixels, width, height);
        }

        /** Touching edge to edge is fine — adjacent slot frames share their border pixel. */
        public boolean overlaps(Box other) {
            return x < other.x + other.width && other.x < x + width
                    && y < other.y + other.height && other.y < y + height;
        }

        public boolean fitsInWindow() {
            return fitsInWindow(WIDTH, HEIGHT);
        }

        /** For a window that is not the standard machine size — the pad's is taller. */
        public boolean fitsInWindow(int windowWidth, int windowHeight) {
            return x >= 0 && y >= 0 && x + width <= windowWidth && y + height <= windowHeight;
        }

        /**
         * For what a window draws beside itself as well: inside the window's height, and no
         * farther out on either side than {@link #ROOM_BESIDE}, the room the narrowest screen
         * leaves there.
         */
        public boolean fitsOnScreen(int windowHeight) {
            return x >= -ROOM_BESIDE && x + width <= WIDTH + ROOM_BESIDE && y >= 0 && y + height <= windowHeight;
        }

        /** Whether {@code other} lies wholly inside this box. */
        public boolean holds(Box other) {
            return other.x >= x && other.y >= y && other.x + other.width <= x + width
                    && other.y + other.height <= y + height;
        }
    }

    /** The coloured part of each gauge; each is drawn inside a frame one pixel wider all round. */
    public static final Box ENERGY_FILL = new Box("energy bar", 152, 18, 12, 53);
    public static final Box OVERCLOCK_FILL = new Box("overclock bar", 84, 78, 46, 16);
    public static final Box GAUGE_FILL = new Box("gauge", 130, 18, 16, 53);
    /** A fluid tank the same shape as the gauge, to its left, for the machines that hold one. */
    public static final Box TANK_FILL = new Box("tank", 108, 18, 16, 53);

    /** The left-to-right progress arrow, where a machine that has one draws it. */
    public static final Box PROGRESS_ARROW = new Box("progress arrow", 69, 36, 24, 13);

    /**
     * The bay hanging off a controller window's right edge, and how wide it is.
     *
     * <p>Mekanism's side tabs: the row along the bottom is full of the preview's own controls, and
     * a window is 176 pixels wide because the vanilla texture is. The pad's export and import
     * tabs hang off its window the same way.
     */
    public static final int BAY_WIDTH = 24;
    /**
     * The side configuration panel, off the right edge: the kind tabs, the cross of faces, the two
     * auto toggles. Drawn beside the window, so it is a box here for the same reason the bay tabs
     * are: the layout test sees it, and JEI is told about it.
     */
    public static final Box SIDE_PANEL = new Box("side panel", WIDTH + 4, 8, 62, 96);
    /** The Build or Resize tab: under the side panel, which a hatch's window opens with. */
    public static final Box BUILD_TAB = new Box("build tab", WIDTH, SIDE_PANEL.y() + SIDE_PANEL.height() + 4, BAY_WIDTH, 24);
    /**
     * The upgrade tab, first in the bay: the same place where the pad's window keeps Export.
     */
    public static final Box UPGRADE_TAB = new Box("upgrade tab", WIDTH, 6, BAY_WIDTH, 22);
    /**
     * The side panel in a window that has the upgrade tab: under the tab, which the panel at its
     * usual height would cover. Only one-block machines have both; a hatch has no upgrades and a
     * controller no side panel, so the Build tab never meets it.
     */
    public static final Box SIDE_PANEL_UNDER_TAB = new Box("side panel", SIDE_PANEL.x(),
            UPGRADE_TAB.y() + UPGRADE_TAB.height() + 4, SIDE_PANEL.width(), SIDE_PANEL.height());
    /**
     * How many pixels of screen stand beside a machine window at the smallest it is ever shown:
     * auto GUI scale on a 2560x1440 or a 3840x2160 screen is a screen of 426, and (426 - 176) / 2
     * is this. Whatever a window draws beside itself, a panel or a bay, ends inside it.
     */
    public static final int ROOM_BESIDE = 125;

    private static final int UPGRADE_PANEL_WIDTH = 116;
    private static final int UPGRADE_PANEL_GAP = 4;
    private static final int UPGRADE_HEADER = 16;
    /** A row of the upgrade panel: a slot, and three lines of text beside it. */
    public static final int UPGRADE_ROW = 30;
    public static final int UPGRADE_ROW_LINES = 3;

    /**
     * The upgrade panel, off the window's LEFT edge: a row a slot, the tier's first. On the right
     * it would lie on a controller's Build tab and could not stand open beside the side panel.
     */
    public static Box upgradePanel(int rows) {
        return new Box("upgrade panel", -UPGRADE_PANEL_GAP - UPGRADE_PANEL_WIDTH, SIDE_PANEL.y(),
                UPGRADE_PANEL_WIDTH, UPGRADE_HEADER + rows * UPGRADE_ROW + 4);
    }

    /** The panel's one heading. */
    public static Box upgradeTitle() {
        Box panel = upgradePanel(0);
        return new Box("upgrade panel title", panel.x() + 6, panel.y() + 5, panel.width() - 12, LINE_HEIGHT);
    }

    /** Where the slot of a row stands (the slot itself, its frame is a pixel wider all round). */
    public static int upgradeSlotX() {
        return upgradePanel(0).x() + 6;
    }

    public static int upgradeSlotY(int row) {
        return upgradePanel(0).y() + UPGRADE_HEADER + row * UPGRADE_ROW + 7;
    }

    /** One of the three lines beside a row's slot. */
    public static Box upgradeLine(int row, int line) {
        Box panel = upgradePanel(0);
        return new Box("upgrade row " + (row + 1) + " line " + (line + 1), panel.x() + 25,
                panel.y() + UPGRADE_HEADER + row * UPGRADE_ROW + 2 + line * LINE_HEIGHT,
                panel.width() - 25 - 3, LINE_HEIGHT);
    }

    /**
     * Why the machine is not working ({@code machine/Halt}): one line in the row of the
     * "Inventory" label, right of it, the same place in every machine's window. Empty while it
     * works.
     */
    public static final Box STATUS = new Box("status line", 60, 100, 108, 9);

    /** The status line of a window this tall. */
    public static Box status(int windowHeight) {
        return STATUS.down(windowHeight - HEIGHT);
    }

    /** Where the readout's lines start, and the baseline of each of the three. */
    public static final int TEXT_X = 12;
    public static final int[] LINE_Y = {26, 40, 54};
    /** A line of text is the font's height; the rest of the gap is air. */
    public static final int LINE_HEIGHT = 9;

    /**
     * One line of the readout, as wide as what stands to the right of it allows.
     *
     * <p>A line is a Box like everything else, so the layout test sees it: text drawn free with
     * no box is text that overlaps a gauge the day somebody adds one, and that is exactly how
     * every window's readout came to run onto the tank.
     */
    /**
     * Where a window with item slots down its middle writes instead: under them.
     *
     * <p>The standard column starts at the top left, which is where the crusher and the combustor
     * keep their input. Drawing a line across a slot is what {@code assertNothingOverlaps} is for,
     * and both of them did it.
     */
    public static Box belowSlots(int index) {
        return new Box("readout line " + (index + 1), 8, 56 + index * 10, 140, LINE_HEIGHT);
    }

    public static Box readoutLine(int index, int rightEdge) {
        return new Box("readout line " + (index + 1), TEXT_X, LINE_Y[index],
                Math.max(0, rightEdge - TEXT_X), LINE_HEIGHT);
    }

    /** Buttons draw their own border, so these are already the full extent. */
    public static final Box REDSTONE_BUTTON = new Box("redstone button", 151, 77, 18, 18);
    public static final Box CONFIG_BUTTON = new Box("side config button", 133, 77, 18, 18);

    /**
     * The bottom row of a multiblock controller's window, left of the redstone button: the preview
     * button and the three size steppers before the box stands. It covers the ramp bar, so a
     * controller shows one or the other.
     */
    public static final Box MULTIBLOCK_ROW = new Box("multiblock row", 8, 77, 124, 18);
    public static final Box PREVIEW_BUTTON = new Box("preview button", 8, 77, 18, 18);

    /** One size stepper: a letter, the number, and two arrows. */
    public static Box stepper(MultiblockControllerBlockEntity.Extent extent) {
        return new Box(extent.name().toLowerCase(Locale.ROOT) + " stepper", 28 + extent.ordinal() * 35, 77, 33, 18);
    }
    public static final Box MODE_BUTTON = new Box("mode button", 115, 77, 18, 18);
    /** The mode button of a window that has the ramp beside it: left of the ramp. */
    public static final Box MODE_BUTTON_BY_THE_RAMP = new Box("mode button", 62, 77, 18, 18);
    /** Off the right edge, under where the side panel ends: opens the area a world machine works in. */
    public static final Box AREA_TAB = new Box("area tab", 176, 132, 24, 24);
    /** The tab that opens a block's statistics, last in the bay: under a store's Resize tab and under where the side panel ends. */
    public static final Box STATISTICS_TAB = new Box("statistics tab", WIDTH, BUILD_TAB.y() + BUILD_TAB.height() + 2, BAY_WIDTH, 22);

    /**
     * Everything every machine window draws, whatever machine it belongs to; a window with no
     * redstone mode ({@code MachineMenu.hasRedstoneButton()} false) draws no {@link #REDSTONE_BUTTON}.
     */
    public static List<Box> chrome() {
        return chrome(HEIGHT);
    }

    /** The same for a window this tall: "Inventory" stands lower. */
    public static List<Box> chrome(int windowHeight) {
        return List.of(WindowText.TITLE, WindowText.inventoryBox(windowHeight), ENERGY_FILL.grow(1), REDSTONE_BUTTON, CONFIG_BUTTON);
    }

    /** The progress arrow, drawn only by machines with an operation to be part way through. */
    public static Box arrow() {
        return PROGRESS_ARROW;
    }

    /** The ramp bar, drawn only by machines that have a speed to ramp. */
    public static Box ramp() {
        return OVERCLOCK_FILL.grow(1);
    }

    /** The tall gauge, drawn only by generator windows that have a level worth showing. */
    public static Box gauge() {
        return GAUGE_FILL.grow(1);
    }

    /** The tank, drawn only by machines that hold a fluid. */
    public static Box tank() {
        return TANK_FILL.grow(1);
    }

    /** The frame a slot draws, which is one pixel bigger than the 16x16 slot on every side. */
    public static Box slotFrame(String name, int x, int y) {
        return new Box(name, x - 1, y - 1, 18, 18);
    }

    private MachineLayout() {
    }
}
