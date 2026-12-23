package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Every piece of text the pad's window draws, each with the box it has to stay inside.
 *
 * <p>The window drew its text free for a long time, and text a test cannot see is text that runs
 * out of its box (Symo, 2026-12-10: "some text gets rendered outside"). So a line here is a box,
 * an alignment, a tone and one or more FORMS, longest first: the screen draws the first form that
 * fits, and a line that carries a name a player typed (a label, a network) cuts the NAME, never
 * the facts after it. {@code PadWindowTests.everyLineOfThePadWindowFits} builds every line at its
 * widest (the longest names, the biggest numbers, every state) in every language we ship and
 * checks the form the window would pick fits its box.
 *
 * <p>Names and numbers go into a line as {@code Component.literal}, written the way the window
 * shows them, so the test measures exactly what is drawn and not a stand-in.
 */
public final class PadWindowText {
    private static final String KEY = "gui.actualgenerators.link.";
    /** What a cut name ends in. Three dots: vanilla's font has no single ellipsis glyph in the ASCII page. */
    public static final String CUT = "...";
    /** Between the facts of the network line. */
    private static final String DOT = " · ";

    private PadWindowText() {
    }

    public enum Align {LEFT, CENTRE, RIGHT}

    /** A line's colour, and whether it is drawn with vanilla's shadow (white on a coloured button). */
    public enum Tone {
        TEXT(0x404040, false),
        MUTED(0x707070, false),
        LIGHT(0xFFFFFF, true),
        /** A count beside a name on a dark row. */
        SOFT(0xCCCCCC, true),
        BAD(0xA02020, false),
        /** Red on the dark label box: the banner. */
        ALERT(0xFF5050, false),
        /** A name a player typed, on a dark box. */
        NAME(0xF0E68C, false),
        /** A number that is the tier's or switched off, on a light value box. */
        FADED(0x3A3A3A, false),
        /** A channel's dye name where the network has not named it. */
        QUIET(0xA0A0A0, false),
        /** An unpicked segment's letters. */
        DIM(0x9A9A9A, false),
        /** A caption whose number means nothing for the open kind. */
        NA(0xA8A8A8, false),
        /** A mark of something switched on, on the light panel. */
        ON(0x4CA86B, false),
        /** A mark of something set to refuse, on the light panel. */
        WARN(0xA05050, false),
        /** A letter on a dark box, beside the number it names. */
        INK(0xF4F4F4, false),
        /** White with no shadow: a row of a dark list. */
        PLAIN(0xFFFFFF, false),
        /** A face's letter on its mode's colour. */
        DARK(0x202020, false),
        /** A figure that is better than usual: the weather over a Tesla Array. */
        ACCENT(0x6FA8DC, false),
        /** A figure that pays: what flows into a vault. */
        GOOD(0x1E7A34, false);

        public final int colour;
        public final boolean shadow;

        Tone(int colour, boolean shadow) {
            this.colour = colour;
            this.shadow = shadow;
        }
    }

    /**
     * One line: where it may draw, how, and its forms. {@code lead} is room kept at the front for
     * a small picture the screen draws before the text (a role's triangle). A line with a
     * {@code name} hands each form the name as a component; one without hands it nothing.
     */
    public record Line(MachineLayout.Box box, Align align, int lead, Tone tone, @Nullable String name,
                       List<Function<Component, Component>> forms) {

        public int room() {
            return box.width() - lead;
        }

        /**
         * The form the window draws, measured by {@code width}: the first that fits whole; for a
         * named line, then the last form with the name cut a character at a time; and if even that
         * does not fit, the last form with only the cut mark where the name was.
         */
        public Component fit(ToIntFunction<Component> width) {
            int room = room();
            Component full = name == null ? Component.empty() : Component.literal(name);
            for (Function<Component, Component> form : forms) {
                Component text = form.apply(full);
                if (width.applyAsInt(text) <= room) {
                    return text;
                }
            }
            Function<Component, Component> last = forms.getLast();
            if (name == null) {
                return last.apply(full);
            }
            int[] points = name.codePoints().toArray();
            for (int keep = points.length - 1; keep > 0; keep--) {
                Component text = last.apply(Component.literal(new String(points, 0, keep).stripTrailing() + CUT));
                if (width.applyAsInt(text) <= room) {
                    return text;
                }
            }
            return last.apply(Component.literal(CUT));
        }

        /** Where the run starts (the lead picture, then the text), for text {@code textWidth} wide. */
        public int x(int textWidth) {
            return switch (align) {
                case LEFT -> box.x();
                case CENTRE -> box.x() + (box.width() - lead - textWidth) / 2;
                case RIGHT -> box.x() + box.width() - lead - textWidth;
            };
        }
    }

    public static Line line(MachineLayout.Box box, Tone tone, Component... forms) {
        return aligned(box, Align.LEFT, 0, tone, forms);
    }

    public static Line aligned(MachineLayout.Box box, Align align, int lead, Tone tone, Component... forms) {
        List<Function<Component, Component>> fixed = new java.util.ArrayList<>(forms.length);
        for (Component form : forms) {
            fixed.add(ignored -> form);
        }
        return new Line(box, align, lead, tone, null, fixed);
    }

    /**
     * A line whose text has no ceiling (a tag's id, a thing's name, an error a parser wrote):
     * one form, cut at the box by whoever draws it, the whole of it in the tooltip. A test can
     * hold it to its place and to room for a few letters and the cut mark, never to fitting.
     */
    static Line cut(MachineLayout.Box box, Tone tone, Component text) {
        return aligned(box, Align.LEFT, 0, tone, text);
    }

    /** A word on a button, centred: two pixels in from either side, on the middle line. */
    static Line onButton(MachineLayout.Box button, Tone tone, Component word) {
        return aligned(new MachineLayout.Box(button.name() + " text", button.x() + 2,
                button.y() + (button.height() - 8) / 2 + 1, button.width() - 4, 8), Align.CENTRE, 0, tone, word);
    }

    /** A box inside another: {@code dx}, {@code dy} from its corner, for a piece of text set into it. */
    public static MachineLayout.Box part(MachineLayout.Box box, String name, int dx, int dy, int width, int height) {
        return new MachineLayout.Box(box.name() + " " + name, box.x() + dx, box.y() + dy, width, height);
    }

    @SafeVarargs
    static Line named(MachineLayout.Box box, Tone tone, String name, Function<Component, Component>... forms) {
        return new Line(box, Align.LEFT, 0, tone, name, List.of(forms));
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private static Component literal(String text) {
        return Component.literal(text);
    }

    // ------------------------------------------------------------------ numbers as the window writes them

    /**
     * A count short enough for a value box: as it is up to 9,999, then k, M and G with one
     * decimal while that is under ten of the unit ("1.5M", "157k", "2.1G"). The letters are the
     * ones {@code AmountExpression} reads, so what is shown can be typed back.
     */
    public static String compact(long value) {
        if (Math.abs(value) < 10_000) {
            return Numbers.grouped(value);
        }
        String[] units = {"k", "M", "G", "T"};
        double scaled = value;
        for (String unit : units) {
            scaled /= 1000.0;
            if (Math.abs(scaled) < 999.5) {
                return shortDecimal(scaled) + unit;
            }
        }
        return shortDecimal(scaled) + "T";
    }

    private static String shortDecimal(double value) {
        if (Math.abs(value) < 9.95) {
            String text = String.format(Locale.ROOT, "%.1f", value);
            return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        }
        return String.valueOf(Math.round(value));
    }

    /** Millibuckets: "250mB" under a bucket, then buckets with as many decimals as fit ("1.25B", "12.5B", "999B"). */
    public static String buckets(long millibuckets) {
        if (Math.abs(millibuckets) < 1000) {
            return millibuckets + "mB";
        }
        double buckets = millibuckets / 1000.0;
        String text;
        if (Math.abs(buckets) < 10) {
            text = stripZeros(String.format(Locale.ROOT, "%.2f", buckets));
        } else if (Math.abs(buckets) < 100) {
            text = stripZeros(String.format(Locale.ROOT, "%.1f", buckets));
        } else if (Math.abs(buckets) < 1000) {
            text = String.valueOf(Math.round(buckets));
        } else {
            return compact(Math.round(buckets)) + "B";
        }
        return text + "B";
    }

    private static String stripZeros(String decimal) {
        String text = decimal;
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    /** A rate per tick: grouped with one decimal from one up, two decimals under one, "<0.01" for a trickle. */
    public static String rate(double perTick) {
        if (perTick <= 0) {
            return "0";
        }
        if (perTick >= 1_000_000) {
            return compact(Math.round(perTick));
        }
        if (perTick >= 1) {
            String text = String.format(Locale.ROOT, "%,.1f", perTick);
            return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        }
        if (perTick < 0.01) {
            return "<0.01";
        }
        return stripZeros(String.format(Locale.ROOT, "%.2f", perTick));
    }

    /** A count of pads or the like, grouped: "32,767". */
    public static String count(long value) {
        return Numbers.grouped(value);
    }

    // ------------------------------------------------------------------ the label box and its popover

    /** The pad's label, cut when it is longer than the box. */
    public static Line label(MachineLayout.Box box, String label) {
        return named(box, Tone.NAME, label, name -> name);
    }

    public static Line labelEmpty(MachineLayout.Box box) {
        return line(box, Tone.MUTED, tr("label.empty"));
    }

    /** Pads wearing this label that were not given a filter. */
    public static Line banner(MachineLayout.Box box, int filters) {
        Component count = literal(compact(filters));
        return line(box, Tone.ALERT,
                Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.filters", filters), count),
                tr("label.banner.filters.short", count));
    }

    /** A row of the popover's list: a label the network knows. */
    public static Line labelRow(MachineLayout.Box box, String label) {
        return named(box, Tone.NAME, label, name -> name);
    }

    /** Over the two answers: which label the question is about. */
    public static Line labelCaption(MachineLayout.Box box, String label) {
        return named(box, Tone.MUTED, label,
                name -> tr("label.exists", name),
                name -> tr("label.exists.short", name));
    }

    /** In place of the list when it is empty: nothing on the network, or nothing that starts like the typing. */
    public static Line labelNone(MachineLayout.Box box, boolean networkHasLabels) {
        return networkHasLabels
                ? line(box, Tone.MUTED, tr("label.nomatch"), tr("label.nomatch.short"))
                : line(box, Tone.MUTED, tr("label.none"), tr("label.none.short"));
    }

    /** One of the popover's two answers, white on its button. */
    public static Line popover(MachineLayout.Box box, String key) {
        return aligned(box, Align.CENTRE, 0, Tone.LIGHT, Component.translatable(key));
    }

    // ------------------------------------------------------------------ the channel

    /** The name of a channel's dye, in our own words so every language we ship carries it. */
    public static Component colourName(int channel) {
        return tr("colour." + DyeColor.byId(Math.floorMod(channel, 16)).getName());
    }

    /** The band under the palette: the network's name for the channel, or the dye's, quieter. */
    public static Line band(MachineLayout.Box box, int channel, String name) {
        if (name.isEmpty()) {
            return line(box, Tone.QUIET, colourName(channel));
        }
        return named(box, Tone.NAME, name, given -> given);
    }

    // ------------------------------------------------------------------ the open tab

    /** Room before a role's word for its triangle: five pixels and a gap. */
    public static final int ROLE_LEAD = 7;

    /** IN, OUT or PUSH on its button, white, after its picture. */
    public static Line role(MachineLayout.Box box, String key) {
        return aligned(box, Align.CENTRE, ROLE_LEAD, Tone.LIGHT, tr("button." + key));
    }

    /** Two letters on a segment of a strip (a source, a spread): white when it is the one in use. */
    public static Line segment(MachineLayout.Box box, String letters, boolean picked) {
        return aligned(box, Align.CENTRE, 0, picked ? Tone.LIGHT : Tone.DIM, literal(letters));
    }

    private static final String[] CAPTIONS = {"caption.keep", "caption.amount", "caption.priority", "caption.delay"};

    /** A number's caption; Keep's on the redstone tab is the stock source's "Full". */
    public static Line caption(MachineLayout.Box box, int field, TransferKind kind) {
        boolean applies = LogicPadMenu.fieldApplies(field, kind);
        String key = field == LogicPadMenu.FIELD_KEEP && kind == TransferKind.REDSTONE ? "caption.full" : CAPTIONS[field];
        return line(box, applies ? Tone.MUTED : Tone.NA, tr(key));
    }

    /**
     * A number in its box, right-aligned: quiet when it is the tier's, off, or meaningless for the
     * kind, white when the player set it.
     */
    public static Line value(MachineLayout.Box box, int field, TransferKind kind, int value, boolean auto) {
        boolean applies = LogicPadMenu.fieldApplies(field, kind);
        boolean quiet = !applies || auto || (field == LogicPadMenu.FIELD_KEEP && value == 0);
        return aligned(box, Align.RIGHT, 0, quiet ? Tone.FADED : Tone.LIGHT,
                applies ? valueText(field, kind, value) : literal("-"));
    }

    /** A number as its box shows it: "64", "40t", "1.5k", "250mB", "off". */
    public static Component valueText(int field, TransferKind kind, int value) {
        if (field == LogicPadMenu.FIELD_PRIORITY) {
            return literal(String.valueOf(value));
        }
        if (field == LogicPadMenu.FIELD_DELAY) {
            return literal(value + "t");
        }
        if (field == LogicPadMenu.FIELD_KEEP && value == 0) {
            return tr(kind == TransferKind.REDSTONE ? "value.any" : "value.off");
        }
        return literal(kind.inMillibuckets() ? buckets(value) : compact(value));
    }

    /** What the open link does, for the rate line: the state words, or the flow it moves. */
    public record Flow(boolean linked, boolean carried, boolean paused, boolean insert, boolean extract,
                       boolean push, SignalSource source, int amount, int delay) {
        public boolean participates() {
            return insert || extract || push;
        }
    }

    /**
     * The line under the numbers: what this pad moves on the open tab, per tick, with the sum it
     * comes from ("0.4 items/t (4/10t)"); or, when it moves nothing by the clock, why not.
     */
    public static Line rate(MachineLayout.Box box, TransferKind kind, Flow flow) {
        String state = null;
        if (!flow.linked() && !flow.participates()) {
            state = "none";
        } else if (flow.linked() && !flow.carried()) {
            state = "uncarried";
        } else if (!flow.participates()) {
            state = "none";
        } else if (flow.paused()) {
            state = "paused";
        } else if (kind == TransferKind.REDSTONE) {
            state = flow.extract() ? flow.source().name().toLowerCase(Locale.ROOT) : "gives";
        } else if (flow.push() && !flow.insert() && !flow.extract()) {
            state = "push";
        }
        if (state != null) {
            return line(box, Tone.MUTED, tr("rate." + state));
        }
        int delay = Math.max(1, flow.delay());
        String amount = kind.inMillibuckets() ? buckets(flow.amount()) : compact(flow.amount());
        return line(box, Tone.TEXT, tr("rate." + kind.name().toLowerCase(Locale.ROOT),
                literal(rate(flow.amount() / (double) delay)), literal(amount), literal(String.valueOf(delay))));
    }

    // ------------------------------------------------------------------ the network line

    /** The network as the line sees it; null for a pad on none. */
    public record Network(String name, int pads, int injectors, boolean inReach) {
    }

    /**
     * The network's name, then as many of its counts as fit; "out of reach" is never dropped, and
     * a name too long for the shortest form is cut (the tooltip has it whole).
     */
    public static Line network(MachineLayout.Box box, @Nullable Network network) {
        if (network == null) {
            return line(box, Tone.BAD, tr("unlinked"));
        }
        Component pads = Component.translatable(Counted.key("gui.actualgenerators.link.pads", network.pads()),
                literal(count(network.pads())));
        Component injectors = Component.translatable(Counted.key("gui.actualgenerators.link.injectors", network.injectors()),
                literal(count(network.injectors())));
        Component away = tr("out_of_reach");
        if (network.inReach()) {
            return named(box, Tone.LIGHT, network.name(),
                    name -> joined(name, pads, injectors),
                    name -> joined(name, pads),
                    name -> name);
        }
        return named(box, Tone.LIGHT, network.name(),
                name -> joined(name, pads, away),
                name -> joined(name, away));
    }

    private static Component joined(Component first, Component... rest) {
        MutableComponent text = Component.empty().append(first);
        for (Component part : rest) {
            text.append(DOT).append(part);
        }
        return text;
    }
}
