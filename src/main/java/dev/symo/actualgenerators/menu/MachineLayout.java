package dev.symo.actualgenerators.menu;

import java.util.Locale;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;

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

        /** The same box, that much higher from its top down. */
        public Box taller(int pixels) {
            return pixels == 0 ? this : new Box(name, x, y, width, height + pixels);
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
         * For a panel a window draws beside itself as well: inside the window's height, and no farther out than {@link #NARROWEST_SCREEN}
         * has room for with the window moved aside and its tabs in sight ({@link #windowX}).
         */
        public boolean fitsOnScreen(int windowHeight) {
            return x >= WIDTH + BAY_WIDTH - NARROWEST_SCREEN && x + width <= NARROWEST_SCREEN && y >= 0 && y + height <= windowHeight;
        }

        /** Whether {@code other} lies wholly inside this box. */
        public boolean holds(Box other) {
            return other.x >= x && other.y >= y && other.x + other.width <= x + width
                    && other.y + other.height <= y + height;
        }
    }

    // ------------------------------------------------------------------ the grid

    /**
     * Every window of a machine stands on one grid ({@code everyMachineWindowStandsOnTheGrid}): columns of 18 from
     * x {@link #COLUMN_X}, which are the player's own slots further down, and rows of 18 from y {@link #ROW_Y}. A frame,
     * a bar and a button begin on a column; three rows of slots stand exactly as high as the energy bar; what has two or
     * three things side by side has them round the middle, {@link #MIDDLE_X}.
     */
    public static final int COLUMN_X = 7;
    public static final int PITCH = 18;
    public static final int ROW_Y = 22;
    public static final int MIDDLE_X = WIDTH / 2;

    /** Where the frame of the slot in that column and row begins; the slot itself stands one further in. */
    public static int column(int index) {
        return COLUMN_X + index * PITCH;
    }

    public static int row(int index) {
        return ROW_Y + index * PITCH;
    }

    /** The header of a window as wide as a pad's, which has keys in it, and the first place in it: the picture of the window, or the key that leads back. */
    public static final int WIDE_HEADER_HEIGHT = 19;
    public static final Box WIDE_HEADER_PICTURE = new Box("header picture", 6, 4, 16, 16);
    public static final int HEADER_HEIGHT = 16;
    public static final Box HEADER_PICTURE = new Box("header picture", 6, 3, 16, 16);
    /** The glass a machine's own things stand on, and the glass under the player's slots. */
    public static final Box CONTENT = new Box("content", 5, 20, 166, 76);
    private static final Box PLAYER_GLASS = new Box("player's slots", 5, 110, 166, 80);

    public static Box content(int windowHeight) {
        return CONTENT.taller(windowHeight - HEIGHT);
    }

    public static Box playerGlass(int windowHeight) {
        return PLAYER_GLASS.down(windowHeight - HEIGHT);
    }

    /** The coloured part of each gauge; each is drawn inside a frame one pixel wider all round. */
    public static final Box ENERGY_FILL = new Box("energy bar", 152, 23, 16, 52);
    public static final Box OVERCLOCK_FILL = new Box("overclock bar", 80, 78, 51, 15);
    public static final Box GAUGE_FILL = new Box("gauge", 134, 23, 15, 52);
    /** A fluid tank the same shape as the gauge, to its left, for the machines that hold one. */
    public static final Box TANK_FILL = new Box("tank", 116, 23, 15, 52);

    /** The progress bar between a slot that goes in and one that comes out, round the window's middle. */
    public static final Box PROGRESS_ARROW = new Box("progress arrow", 70, 29, 36, 14);
    /** The progress bar of a window with a square of results at its right: in the middle row, between two edges. */
    public static Box progressInTheMiddleRow(int left, int right) {
        return new Box("progress arrow", left, ROW_Y + PITCH + 2, right - left, 14);
    }
    /** The same beside four rows of results: between the second and the third of them. */
    public static Box progressBesideFourRows(int left, int right) {
        return new Box("progress arrow", left, ROW_Y + 2 * PITCH - 7, right - left, 14);
    }
    /** The progress bar of a multiblock's window: under its lines, and how long it still takes beside it. */
    public static final Box PROGRESS_UNDER_THE_LINES = new Box("progress arrow", 8, 59, 74, 13);
    /** The slots of a window with one thing in and one out. */
    public static final int IN_SLOT_X = 44;
    public static final int OUT_SLOT_X = 116;
    public static final int IN_OUT_SLOT_Y = 28;

    /**
     * The bay hanging off a controller window's right edge, and how wide it is.
     *
     * <p>Mekanism's side tabs: the row along the bottom is full of the preview's own controls, and
     * a window is 176 pixels wide because the vanilla texture is. The pad's export and import
     * tabs hang off its window the same way.
     */
    public static final int BAY_WIDTH = 24;

    /** The knob of a slider, whose middle goes from half of it inside the left end to half of it inside the right. */
    public static final int SLIDER_KNOB = 6;

    /** Which of {@code steps} steps after nothing a slider is at with its knob under the pointer. */
    public static int sliderStep(Box slider, double x, int steps) {
        double share = (x - slider.x() - SLIDER_KNOB / 2.0) / (slider.width() - SLIDER_KNOB);
        return (int) Math.round(Math.clamp(share, 0, 1) * steps);
    }
    /**
     * The side configuration panel, off the right edge: the kind tabs, the cross of faces, the two
     * auto toggles. Drawn beside the window, so it is a box here for the same reason the bay tabs
     * are: the layout test sees it, and JEI is told about it.
     */
    public static final Box SIDE_PANEL = new Box("side panel", WIDTH + 4, 8, 74, 114);
    /** The Build or Resize tab: under the side panel, which a hatch's window opens with. */
    public static final Box BUILD_TAB = new Box("build tab", WIDTH, 30, BAY_WIDTH, 22);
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
     * The game takes the largest GUI scale that leaves this much, so "Auto" comes down to it: a game on half of a 1920 or a 2560 wide screen
     * has it, a whole 1920x1200 has 384, a whole 2560x1440 or 3840x2160 has 426.
     */
    public static final int NARROWEST_SCREEN = 320;

    /**
     * Where a window begins on a screen this wide: in the middle, or as far off it as what reaches past its left and its right edge needs to
     * be seen whole, as the game moves its own window for the recipe book.
     */
    public static int windowX(int screenWidth, int windowWidth, int left, int right) {
        return Math.max(left, Math.min((screenWidth - windowWidth) / 2, screenWidth - windowWidth - right));
    }

    /** Whether a window has room there for both. */
    public static boolean hasRoom(int screenWidth, int windowWidth, int left, int right) {
        return left + windowWidth + right <= screenWidth;
    }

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
    public static final Box STATUS = new Box("status line", 60, 99, 108, 9);

    /** The status line of a window this tall. */
    public static Box status(int windowHeight) {
        return STATUS.down(windowHeight - HEIGHT);
    }

    /** Where the readout's lines start, and the top of each: one under the other. */
    public static final int TEXT_X = 10;
    public static final int[] LINE_Y = {25, 36, 47, 58};
    /** The same in a window whose lines stand beside rows of slots: each in the middle of its row. */
    public static final int[] BESIDE_SLOTS_Y = {ROW_Y + 5, ROW_Y + PITCH + 5, ROW_Y + 2 * PITCH + 5};
    /** A line of text is the font's height; the rest of the gap is air. */
    public static final int LINE_HEIGHT = 9;

    /**
     * Where a window with item slots down its middle writes instead: under them.
     *
     * <p>The standard column starts at the top left, which is where the crusher and the combustor
     * keep their input. Drawing a line across a slot is what {@code assertNothingOverlaps} is for,
     * and both of them did it.
     */
    public static Box belowSlots(int index) {
        return new Box("readout line " + (index + 1), TEXT_X, 51 + index * 11, 138, LINE_HEIGHT);
    }

    /**
     * One line of the readout, as wide as what stands to the right of it allows.
     *
     * <p>A line is a Box like everything else, so the layout test sees it: text drawn free with
     * no box is text that overlaps a gauge the day somebody adds one, and that is exactly how
     * every window's readout came to run onto the tank.
     */
    public static Box readoutLine(int index, int top, int rightEdge) {
        return new Box("readout line " + (index + 1), TEXT_X, top,
                Math.max(0, rightEdge - TEXT_X), LINE_HEIGHT);
    }

    /** Buttons draw their own border, so these are already the full extent. */
    public static final Box REDSTONE_BUTTON = new Box("redstone button", 151, 77, 18, 17);
    public static final Box CONFIG_BUTTON = new Box("side config button", 133, 77, 17, 17);

    /**
     * The bottom row of a multiblock controller's window, left of the redstone button: the preview
     * button and the three size steppers before the box stands. It covers the ramp bar, so a
     * controller shows one or the other.
     */
    public static final Box MULTIBLOCK_ROW = new Box("multiblock row", 7, 77, 125, 17);
    public static final Box PREVIEW_BUTTON = new Box("preview button", 7, 77, 17, 17);

    /** One size stepper: a letter, the number, and two arrows. */
    public static Box stepper(MultiblockControllerBlockEntity.Extent extent) {
        return new Box(extent.name().toLowerCase(Locale.ROOT) + " stepper", 25 + extent.ordinal() * 36, 77, 35, 17);
    }
    public static final Box MODE_BUTTON = new Box("mode button", 115, 77, 17, 17);
    /** The mode button of a window that has the ramp beside it: left of the ramp. */
    public static final Box MODE_BUTTON_BY_THE_RAMP = new Box("mode button", 61, 77, 17, 17);
    /** Off the right edge, under the upgrade tab: opens the area a world machine works in; its side panel stands under it. */
    public static final Box AREA_TAB = new Box("area tab", WIDTH, 30, BAY_WIDTH, 22);
    public static final Box SIDE_PANEL_UNDER_TWO_TABS = SIDE_PANEL_UNDER_TAB.down(24);
    /** The tab that opens a block's statistics, last in the bay: under the upgrade tab, or under the Build tab where there is one. */
    public static final Box STATISTICS_TAB = new Box("statistics tab", WIDTH, BUILD_TAB.y(), BAY_WIDTH, 22);
    public static final Box STATISTICS_TAB_UNDER_TWO = STATISTICS_TAB.down(24);

    /** The tall gauge, drawn only by generator windows that have a level worth showing. */
    public static Box gauge() {
        return GAUGE_FILL.grow(1);
    }

    /** The room an arrow of a stepper takes at its end: down at the left, up at the right, the number between them. */
    public static final int STEP_ARROW = 8;

    /** The half of a stepper a press on which moves its number that way. */
    public static Box stepHalf(Box stepper, boolean up) {
        int half = stepper.width() / 2;
        return up ? new Box(stepper.name() + " up", stepper.x() + half, stepper.y(), stepper.width() - half, stepper.height())
                : new Box(stepper.name() + " down", stepper.x(), stepper.y(), half, stepper.height());
    }

    /** Where a stepper's words stand: all of it but its two arrows. */
    public static Box stepWords(Box stepper) {
        return new Box(stepper.name() + " number", stepper.x() + STEP_ARROW, stepper.y() + (stepper.height() - 7) / 2,
                stepper.width() - 2 * STEP_ARROW, 8);
    }

    /** How much smaller a number in a slot's corner is drawn: as wide as the slot at the most. */
    public static float countScale(int textWidth) {
        return Math.min(1, 16F / textWidth);
    }

    /** The frame a slot draws, which is one pixel bigger than the 16x16 slot on every side. */
    public static Box slotFrame(String name, int x, int y) {
        return new Box(name, x - 1, y - 1, 18, 18);
    }

    private MachineLayout() {
    }
}
