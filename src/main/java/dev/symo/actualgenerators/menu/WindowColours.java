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

    /** The light panel of a window, and the frame round it. */
    public static final int PANEL = 0xFFC6C6C6;
    public static final int PANEL_LIGHT = 0xFFFFFFFF;
    public static final int PANEL_DARK = 0xFF555555;
    public static final int PANEL_EDGE = 0xFF000000;
    /** A row of a list, a box that shows and is not typed into. */
    public static final int ROW = 0xFF5A5A5A;
    /** Under a number that is set with steppers, and the light on the far side of that hollow. */
    public static final int VALUE = 0xFF8B8B8B;
    public static final int VALUE_LIGHT = 0xFFFFFFFF;
    /** A tab that is shut. */
    public static final int SHUT_TAB = 0xFF8B8B8B;
    /** Behind a chart's columns, and the light on the one under the mouse. */
    public static final int CHART = 0xFF2B2B2B;
    public static final int CHART_PICKED = 0x80FFFFFF;
    /** What is typed into, a row in trouble, the plate behind a picture: whatever colour stands on it reads. */
    public static final int WELL = 0xFF202020;
    /** What a box to type in says while it is empty. */
    public static final int HINT = 0xFFAAAAAA;

    /** A button's edge, and the edge of the one that is on or picked. */
    public static final int EDGE = 0xFF373737;
    public static final int PICKED_EDGE = 0xFFFFFFFF;
    public static final int ON = 0xFF4CA86B;
    public static final int OFF = 0xFF6B6B6B;
    public static final int WARN = 0xFFA05050;
    /** A button that has asked and waits for its second press. */
    public static final int ARMED = 0xFFC02020;
    /** What is picked out of a list, and what stands for a network that is not there yet. */
    public static final int ACCENT = 0xFF6FA8DC;
    /** The two buttons that change a number or a way, by what they do. */
    public static final int STEPPER = 0xFF7A6A55;
    public static final int SPREAD = 0xFF8B6FD4;
    /** Light over a button under the mouse, and over the faded picture in an empty slot. */
    public static final int HOVER = 0x40FFFFFF;
    public static final int GHOST = 0x30FFFFFF;

    /** A redstone mode's own colour. */
    public static final int MODE_ALWAYS = 0xFF8B8B8B;
    public static final int MODE_WITH_SIGNAL = 0xFFC03030;
    public static final int MODE_WITHOUT_SIGNAL = 0xFF50A050;

    /** How a block of a network stands: well, badly, away; and the two reds of a block that is being shown. */
    public static final int GOES = 0xFF4CA86B;
    public static final int STUCK = 0xFFE04040;
    public static final int AWAY = 0xFF8A8A8A;
    public static final int FLASH_ON = 0xFFFF4040;
    public static final int FLASH_OFF = 0xFF802020;

    /** Ink on a colour somebody picked ({@link #inkFor}), and the ink of a picture on a button that keeps its colour. */
    public static final int INK_DARK = 0xFF202020;
    public static final int INK_LIGHT = 0xFFF4F4F4;
    public static final int INK_WHITE = 0xFFFFFFFF;
    /** A picture that is there and not lit, and a pencil or an arrow that only says a box can be typed in or opened. */
    public static final int INK_UNLIT = 0xFF9A9A9A;
    public static final int INK_ASIDE = 0xFFA0A0A0;

    // The words, by what they say. On the panel:
    public static final int TEXT = 0xFF404040;
    public static final int TEXT_MUTED = 0xFF505050;
    public static final int TEXT_BAD = 0xFFA02020;
    public static final int TEXT_WARN = 0xFF8A2A2A;
    public static final int TEXT_GOOD = 0xFF125C26;
    public static final int TEXT_NOT_HERE = 0xFFA8A8A8;
    // On a row, a button or a number's box:
    public static final int TEXT_SOFT = 0xFFD6D6D6;
    public static final int TEXT_QUIET = 0xFFE0E0E0;
    public static final int TEXT_NAME = 0xFFF0E68C;
    public static final int TEXT_FADED = 0xFF3A3A3A;
    // On the dark ground:
    public static final int TEXT_ALERT = 0xFFFF5050;
    public static final int TEXT_DIM = 0xFF9A9A9A;

    public static final int DROP_BLUE = 0xFF6FC3FF;
    public static final int BOLT_RED = 0xFFE83030;
    /** The torch: a lit head on a stick, so it is not another red bolt. */
    public static final int REDSTONE_RED = 0xFFFF3B3B;
    public static final int TORCH_BROWN = 0xFF7A4A24;
    public static final int FLASK_VIOLET = 0xFFA45AE0;

    private WindowColours() {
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
        public static final Look ARMED = new Look(PICKED_EDGE, WindowColours.ARMED);

        /** A switch: green in a white edge while it is on, so that on and off are told apart without the green. */
        public static Look switched(boolean on, int idle) {
            return on ? new Look(PICKED_EDGE, ON) : new Look(EDGE, idle);
        }

        public static Look switched(boolean on) {
            return switched(on, OFF);
        }

        /** One of several, or a row of a list. */
        public static Look picked(boolean picked) {
            return picked ? new Look(PICKED_EDGE, ACCENT) : new Look(EDGE, ROW);
        }

        /** A plain button in its colour. */
        public static Look plain(int fill) {
            return new Look(EDGE, fill);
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

    /** Dark ink on a light colour, light ink on a dark one, so yellow and black both read. */
    public static int inkFor(int colour) {
        return contrast(INK_DARK, colour) >= contrast(INK_LIGHT, colour) ? INK_DARK : INK_LIGHT;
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

    private static int towards(int from, int to, float share) {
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
