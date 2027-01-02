package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.TransferKind;

/**
 * Every colour a window is drawn with, each once: another look is other numbers here, and other drawing in the
 * client's {@code Chrome}. Beside the menus, so that a gametest on a dedicated server works the contrasts out
 * ({@code PadColourTests}).
 *
 * <p>Two numbers hold for every window: words want {@link #WORDS} to one against their ground, a picture or a mark
 * {@link #PICTURES}.
 */
public final class WindowColours {
    public static final double WORDS = 4.5;
    public static final double PICTURES = 3;

    /** The steel a window is made of: the line round it, its light and its dark edge, and the line its name stands on. */
    public static final int OUTLINE = 0xFF0A0C10;
    public static final int HULL = 0xFF2B313B;
    public static final int HULL_LIGHT = 0xFF56606F;
    public static final int HULL_DARK = 0xFF191D23;
    public static final int HEADER = 0xFF101318;

    /** The dark glass let into it, which every word stands on, and the line round that. */
    public static final int PANEL = 0xFF14171C;
    public static final int PANEL_LINE = 0xFF2E3540;
    /**
     * A key that is not lit. A row of a list, a switch that is off, a stepper, a tab that is shut: all of them are this one
     * colour, and a key in any other colour is lit in it ({@link #isPlain}).
     */
    public static final int KEY = 0xFF242A33;
    public static final int KEY_LIGHT = 0xFF3C4552;
    public static final int KEY_DARK = 0xFF181C22;
    /** A row of a list, a box that shows and is not typed into. */
    public static final int ROW = KEY;
    /** Under a number that is set with steppers. */
    public static final int VALUE = 0xFF0C0E12;
    /** A tab that is shut. */
    public static final int SHUT_TAB = KEY;
    /** Behind a chart's columns, and the light on the one under the mouse. */
    public static final int CHART = 0xFF0C0E12;
    public static final int CHART_PICKED = 0x80FFFFFF;
    /** The lines across a chart, and the one that stands under the mouse. */
    public static final int CHART_GRID = 0xFF1B222A;
    public static final int CHART_POINTER = 0xA07C8899;
    /** A row of a list that has a chart over it: a row's own line lights up in its line's colour. */
    public static final int CHART_ROW = 0xFF1B2028;
    /** What is typed into, a row in trouble, the plate behind a picture: whatever colour stands on it reads. */
    public static final int WELL = 0xFF0C0E12;
    /** What a box to type in says while it is empty. */
    public static final int HINT = 0xFF7C8899;

    /** A key's edge, and the edge of the one under the mouse; a lit key's is its own colour. */
    public static final int EDGE = 0xFF3A434F;
    public static final int EDGE_HOVERED = 0xFF7C8899;
    /** Round the one that is picked out of a list. */
    public static final int PICKED_EDGE = 0xFFC3CDD9;
    public static final int ON = 0xFF4FCB6B;
    public static final int OFF = KEY;
    public static final int WARN = 0xFFE5674A;
    /** A button that has asked and waits for its second press. */
    public static final int ARMED = 0xFFFF5A4A;
    /** What is picked out of a list, and what stands for a network that is not there yet. */
    public static final int ACCENT = 0xFF4FC3F0;
    /** The two buttons that change a number or a way, by what they do. */
    public static final int STEPPER = KEY;
    public static final int SPREAD = 0xFFB78CF2;
    /** Light over a button under the mouse, and over the faded picture in an empty slot. */
    public static final int HOVER = 0x20FFFFFF;
    public static final int GHOST = 0xA80C0E12;

    /** Behind a text that lies over a window for a moment, ours or another mod's light grey one. */
    public static final int OVER_A_WINDOW = 0xD0000000;

    /** A redstone mode's own colour. */
    public static final int MODE_ALWAYS = KEY;
    public static final int MODE_WITH_SIGNAL = 0xFFE5534B;
    public static final int MODE_WITHOUT_SIGNAL = 0xFF4FCB6B;

    /** What goes into a machine by a side, what comes out of it, and what a pad pushes. */
    public static final int WAY_IN = 0xFF4FB3F0;
    public static final int WAY_OUT = 0xFFF2994A;
    public static final int WAY_PUSH = 0xFFB78CF2;

    /** Energy from the bottom of its bar to the top, and the steps that are empty. */
    public static final int ENERGY_LOW = 0xFF1470B8;
    public static final int ENERGY_HIGH = 0xFF6FE0FF;
    public static final int UNLIT = 0xFF1A2027;
    /** What stands in a generator's gauge, at its foot and at its top: heat, water, a fall, light, the field. */
    public static final int HEAT_LOW = 0xFFA82C1C;
    public static final int HEAT_HIGH = 0xFFFFB050;
    public static final int WATER_LOW = 0xFF1B4E8C;
    public static final int WATER_HIGH = 0xFF6FC3FF;
    public static final int FALL_LOW = 0xFF8A4A12;
    public static final int FALL_HIGH = 0xFFFFC46B;
    public static final int LIGHT_LOW = 0xFF7A5A10;
    public static final int LIGHT_HIGH = 0xFFFFE08A;
    public static final int FIELD_LOW = 0xFF3A3FA0;
    public static final int FIELD_HIGH = 0xFFA9B4FF;
    public static final int HOLE_LOW = 0xFF2F1A5E;
    public static final int HOLE_HIGH = 0xFFA583F5;
    /** The striped bar of a machine at work, and its stripes where it has not come to yet. */
    public static final int PROGRESS = 0xFF4FCB6B;
    public static final int PROGRESS_DARK = 0xFF2C8A47;
    public static final int PROGRESS_LINE = 0xFFDFFFE4;
    public static final int UNLIT_STRIPE = 0xFF1B2229;
    public static final int UNLIT_GAP = 0xFF12161B;
    /** Something is well, or waits, or is wrong. */
    public static final int GOOD = 0xFF6FE39A;
    public static final int WAITS = 0xFFF5BF5B;
    public static final int WRONG = 0xFFFF7B72;

    /** How a block of a network stands: well, badly, away; and the two reds of a block that is being shown. */
    public static final int GOES = 0xFF6FE39A;
    public static final int STUCK = 0xFFFF7B72;
    public static final int AWAY = 0xFF8A93A0;
    public static final int FLASH_ON = 0xFFFF4040;
    public static final int FLASH_OFF = 0xFF802020;

    public static final int INK_LIGHT = 0xFFEDF2F7;
    public static final int INK_WHITE = 0xFFFFFFFF;
    /** A picture that is there and not lit, and a pencil or an arrow that only says a box can be typed in or opened. */
    public static final int INK_UNLIT = 0xFF7F8C9B;
    public static final int INK_ASIDE = 0xFF93A0B0;

    /** The lines of a chart, by their picks: told apart by colour-blind eyes too, on {@link #CHART} and in this order. */
    private static final int[] LINES = {0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05};

    // The words, by what they say. On the panel:
    public static final int TEXT = 0xFFEDF2F7;
    public static final int TEXT_MUTED = 0xFF93A0B0;
    public static final int TEXT_BAD = 0xFFFF7B72;
    public static final int TEXT_WARN = 0xFFF5BF5B;
    public static final int TEXT_GOOD = 0xFF6FE39A;
    public static final int TEXT_NOT_HERE = 0xFF5E6A79;
    // On a row, a button or a number's box:
    public static final int TEXT_SOFT = 0xFFC3CDD9;
    public static final int TEXT_QUIET = 0xFFC3CDD9;
    public static final int TEXT_NAME = 0xFFFFE08A;
    public static final int TEXT_FADED = 0xFF6B7786;
    // On the dark ground:
    public static final int TEXT_ALERT = 0xFFFF7B72;
    public static final int TEXT_DIM = 0xFF93A0B0;

    public static final int DROP_BLUE = 0xFF6FC3FF;
    public static final int BOLT_RED = 0xFFFF6B5E;
    public static final int REDSTONE_RED = 0xFFFF6A5C;
    public static final int FLASK_VIOLET = 0xFFC58BF2;
    /** The stick of a lever before a word. */
    public static final int LEVER = 0xFFC08A5A;

    private WindowColours() {
    }

    /** The colour of a chart's line. */
    public static int line(int pick) {
        return LINES[pick];
    }

    /** A network's name in the world, on the dark plate behind it. */
    public static int nameInTheWorld(int colour) {
        return readableOn(WELL, colour, WORDS);
    }

    /** A channel's triangles there. */
    public static int markInTheWorld(int colour) {
        return readableOn(WELL, colour, PICTURES);
    }

    /** How a button looks: its edge and its fill. */
    public record Look(int edge, int fill) {
        /** A button that has asked and waits for its second press. */
        public static final Look ARMED = lit(WindowColours.ARMED);

        /** A switch: lit green while it is on, its edge bright, so that on and off are told apart without the green. */
        public static Look switched(boolean on, int idle) {
            return on ? lit(ON) : new Look(EDGE, idle);
        }

        public static Look switched(boolean on) {
            return switched(on, OFF);
        }

        /** One of several, or a row of a list. */
        public static Look picked(boolean picked) {
            return picked ? lit(ACCENT) : new Look(EDGE, ROW);
        }

        /** A key in its colour: lit, or plain when the colour is no light. */
        public static Look plain(int fill) {
            return isPlain(fill) ? new Look(EDGE, fill) : lit(fill);
        }

        public static Look lit(int colour) {
            return new Look(opaque(colour), colour);
        }
    }

    /** Without its opacity, as a line of text carries it. */
    public static int rgb(int colour) {
        return colour & 0xFFFFFF;
    }

    /** A colour as a player's network or a dye has it, made to be drawn. */
    public static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    /** Halfway from one colour to another. */
    public static int between(int one, int other) {
        return towards(one, other, 0.5F);
    }

    /** A colour with that much of its opacity, of 255. */
    public static int at(int colour, int opacity) {
        return Math.clamp(opacity, 0, 255) << 24 | rgb(colour);
    }

    /** Whether a key in that colour is not lit. */
    public static boolean isPlain(int colour) {
        return opaque(rgb(colour)) == KEY;
    }

    /** What a key's words and pictures stand on: its own grey, or, lit, its colour taken well down into the dark. */
    public static int ground(int colour) {
        return isPlain(colour) ? KEY : towards(colour, DARKNESS, 0.62F);
    }

    /** The words on a key of that colour. */
    public static int inkFor(int colour) {
        return isPlain(colour) ? TEXT_SOFT : towards(colour, INK_WHITE, 0.72F);
    }

    /** A picture's own ink on a key of that colour. */
    public static int pictureInk(int colour) {
        return isPlain(colour) ? 0xFFDCE4EC : towards(colour, INK_WHITE, 0.8F);
    }

    /** A picture's second, quieter ink. */
    public static int pictureShade(int colour) {
        return isPlain(colour) ? INK_UNLIT : towards(colour, INK_WHITE, 0.3F);
    }

    private static final int DARKNESS = 0xFF0B0E12;

    /** The head of a card that can be switched: lit in its colour while it is on. */
    public static int headGround(int colour, boolean on) {
        return on ? towards(colour, PANEL, 0.72F) : HULL_DARK;
    }

    /** The light that falls from the left end of a lit head, out to nothing at its right. */
    public static final int HEAD_LIGHT = 60;

    /** The word and the arrow on it. */
    public static int headInk(int colour, boolean on) {
        return towards(colour, INK_WHITE, on ? 0.6F : 0.25F);
    }

    /** The colour a kind's picture is drawn in on its plate ({@link #WELL}): the drop's blue, the bolt's red, the flask's violet. */
    public static int kindInk(TransferKind kind) {
        return switch (kind) {
            case ITEM -> INK_LIGHT;
            case FLUID -> DROP_BLUE;
            case ENERGY -> BOLT_RED;
            case REDSTONE -> REDSTONE_RED;
            case CHEMICAL -> FLASK_VIOLET;
        };
    }

    /** A colour somebody picked as it reads on a ground: itself, or taken towards white until it is {@code least} apart. */
    public static int readableOn(int ground, int colour, double least) {
        for (int step = 0; step < LIFTS; step++) {
            int lifted = towards(colour, INK_WHITE, step / (float) LIFTS);
            if (contrast(lifted, ground) >= least) {
                return lifted;
            }
        }
        return INK_WHITE;
    }

    private static final int LIFTS = 32;

    /** That share of the way from one colour to another. */
    public static int towards(int from, int to, float share) {
        int red = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * share);
        int green = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * share);
        int blue = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * share);
        return opaque(red << 16 | green << 8 | blue);
    }

    /** How far two colours are apart in brightness, one to twenty-one, as WCAG counts it. */
    public static double contrast(int one, int other) {
        double a = brightness(one);
        double b = brightness(other);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double brightness(int colour) {
        return 0.2126 * linear(colour >> 16 & 0xFF) + 0.7152 * linear(colour >> 8 & 0xFF) + 0.0722 * linear(colour & 0xFF);
    }

    private static double linear(int part) {
        double share = part / 255.0;
        return share <= 0.03928 ? share / 12.92 : Math.pow((share + 0.055) / 1.055, 2.4);
    }
}
