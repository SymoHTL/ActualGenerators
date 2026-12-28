package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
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
 * out of its box. So a line here is a box, an alignment, a tone and one or more FORMS, longest
 * first: the screen draws the first form that fits, and a line that carries a name a player typed
 * (a label, a network) cuts the NAME, never the facts after it.
 * {@code PadWindowTests.everyLineOfThePadWindowFits} builds every line at its widest (the longest
 * names, the biggest numbers, every state) in every language we ship and checks the form the
 * window would pick fits its box.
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
        TEXT(WindowColours.TEXT, false, WindowColours.PANEL),
        MUTED(WindowColours.TEXT_MUTED, false, WindowColours.PANEL),
        /** White with vanilla's shadow, on a button's colour or a dark row. */
        LIGHT(WindowColours.INK_WHITE, true, WindowColours.ROW),
        /** A count beside a name on a dark row. */
        SOFT(WindowColours.TEXT_SOFT, true, WindowColours.ROW),
        BAD(WindowColours.TEXT_BAD, false, WindowColours.PANEL),
        /** Red in a box or a row that has trouble: that one is dark all over, red on grey is not read. */
        ALERT(WindowColours.TEXT_ALERT, false, WindowColours.WELL),
        /** A name a player typed, on a dark box. */
        NAME(WindowColours.TEXT_NAME, false, WindowColours.ROW),
        /** A number that is the tier's or switched off, on a light value box. */
        FADED(WindowColours.TEXT_FADED, false, WindowColours.VALUE),
        /** Quieter than a name on the same dark box: a channel's dye, a box with nothing in it. */
        QUIET(WindowColours.TEXT_QUIET, false, WindowColours.ROW),
        /** An unpicked segment's letters. */
        DIM(WindowColours.TEXT_DIM, false, WindowColours.WELL),
        /** What a box to type in says while it is empty. */
        HINT(WindowColours.HINT, false, WindowColours.WELL),
        /** A caption whose number means nothing for the open kind. */
        NA(WindowColours.TEXT_NOT_HERE, false, WindowColours.PANEL),
        /** A mark of something switched on. */
        ON(WindowColours.TEXT_GOOD, false, WindowColours.PANEL),
        /** A mark of something set to refuse. */
        WARN(WindowColours.TEXT_WARN, false, WindowColours.PANEL),
        /** A letter on a dark box, beside the number it names. */
        INK(WindowColours.INK_LIGHT, false, WindowColours.ROW),
        /** White with no shadow: a row of a dark list. */
        PLAIN(WindowColours.INK_WHITE, false, WindowColours.ROW),
        /** A figure that is better than usual: the weather over a Tesla Array. */
        ACCENT(WindowColours.TEXT_GOOD, false, WindowColours.PANEL),
        /** A figure that pays: what flows into a vault. */
        GOOD(WindowColours.TEXT_GOOD, false, WindowColours.PANEL);

        public final int colour;
        public final boolean shadow;
        /**
         * What a line in this tone stands on, opaque. A box whose words can be of two kinds (a label or its banner,
         * a pad that works or one in trouble) is filled with this, so the ground goes with the words.
         */
        public final int ground;

        Tone(int colour, boolean shadow, int ground) {
            this.colour = WindowColours.rgb(colour);
            this.shadow = shadow;
            this.ground = ground;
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

    /** A line in the middle of its box. */
    static Line centred(Line line) {
        return new Line(line.box(), Align.CENTRE, line.lead(), line.tone(), line.name(), line.forms());
    }

    /** A line in another tone. */
    static Line toned(Line line, Tone tone) {
        return new Line(line.box(), line.align(), line.lead(), tone, line.name(), line.forms());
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
            return Numbers.trimmed(value, 1);
        }
        return Numbers.grouped(Math.round(value));
    }

    public static String buckets(long millibuckets) {
        if (Math.abs(millibuckets) < 1000) {
            return Numbers.grouped(millibuckets) + "mB";
        }
        double buckets = millibuckets / 1000.0;
        String text;
        if (Math.abs(buckets) < 10) {
            text = Numbers.trimmed(buckets, 2);
        } else if (Math.abs(buckets) < 100) {
            text = Numbers.trimmed(buckets, 1);
        } else if (Math.abs(buckets) < 1000) {
            text = Numbers.grouped(Math.round(buckets));
        } else {
            return compact(Math.round(buckets)) + "B";
        }
        return text + "B";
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
            return Numbers.trimmed(perTick, 1);
        }
        if (perTick < 0.01) {
            return "<" + Numbers.decimal(0.01, 2);
        }
        return Numbers.trimmed(perTick, 2);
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
        return line(box, Tone.QUIET, tr("label.empty"));
    }

    /** The same words in the box while a label is typed. */
    public static Line labelHint() {
        return line(LogicPadMenu.LABEL_TEXT, Tone.HINT, tr("label.empty"));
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

    /** {@link #banner} where there is only a header's room: past the forms with the number one that says what is missing, and the tooltip the number. */
    public static Line bannerInHeader(MachineLayout.Box box, int filters) {
        Component count = literal(compact(filters));
        return line(box, Tone.ALERT,
                Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.filters", filters), count),
                tr("label.banner.filters.short", count), tr("label.banner.filters.bare"));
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

    /** A channel's number in its cell. */
    public static Line channelCell(MachineLayout.Box box, int channel, boolean used) {
        return line(box, used ? Tone.TEXT : Tone.DIM, literal(Numbers.grouped(channel + 1)));
    }

    /** Which one the band is about, at its right end: "Channel 1". */
    public static Line channelNumber(MachineLayout.Box box, int channel) {
        return aligned(box, Align.RIGHT, 0, Tone.SOFT, tr("band.number", literal(Numbers.grouped(channel + 1))));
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
            return literal(Numbers.grouped(value));
        }
        if (field == LogicPadMenu.FIELD_DELAY) {
            return literal(Numbers.grouped(value) + "t");
        }
        if (field == LogicPadMenu.FIELD_KEEP && value == 0) {
            return tr(kind == TransferKind.REDSTONE ? "value.any" : "value.off");
        }
        return literal(kind.inMillibuckets() ? buckets(value) : compact(value));
    }

    /** What the open link does, for the rate line: the state words, or the flow it moves. */
    public record Flow(boolean linked, boolean carried, boolean paused, @Nullable RedstoneMode waits, boolean insert,
                       boolean extract, boolean push, SignalSource source, int amount, int delay) {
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
        } else if (flow.waits() != null) {
            // Every Out of a fresh pad is here until it has a signal, and nothing else in the window says so.
            return line(box, Tone.BAD, tr(flow.waits() == RedstoneMode.WITHOUT_SIGNAL ? "rate.waits.off" : "rate.waits"));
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
                literal(rate(flow.amount() / (double) delay)), literal(amount), literal(Numbers.grouped(delay))));
    }

    /** The open tab's kind; one whose name is too long in a language has a short one. */
    public static Line tabWord(MachineLayout.Box box, TransferKind kind) {
        String key = "kind." + kind.name().toLowerCase(Locale.ROOT);
        return kind == TransferKind.CHEMICAL ? line(box, Tone.LIGHT, tr(key), tr(key + ".short")) : line(box, Tone.LIGHT, tr(key));
    }

    /** Room before a role's word for its picture and a gap: a triangle's five pixels, or the thirteen of Push's. */
    public static int roleLead(PadAction action) {
        return action == PadAction.PUSH ? 16 : 8;
    }

    /** In, Out or Push on its key: white on a lit one, quieter on one that is off. */
    public static Line roleWord(MachineLayout.Box box, PadAction action, boolean on) {
        return aligned(box, Align.CENTRE, roleLead(action), on ? Tone.LIGHT : Tone.SOFT, tr("button." + action.name().toLowerCase(Locale.ROOT)));
    }

    /** What a redstone sender reads, in a word. */
    public static Line sourceWord(MachineLayout.Box box, SignalSource source, boolean picked) {
        return aligned(box, Align.CENTRE, 0, picked ? Tone.LIGHT : Tone.SOFT, tr("source." + source.name().toLowerCase(Locale.ROOT) + ".word"));
    }

    /** How a pad spreads, in a word. */
    public static Line spreadWord(MachineLayout.Box box, Distribution spread) {
        return line(box, Tone.SOFT, tr("distribution." + spread.name().toLowerCase(Locale.ROOT) + ".word"));
    }

    // ------------------------------------------------------------------ the Filter's glass

    public static Line filterWord(MachineLayout.Box box) {
        return line(box, Tone.MUTED, tr("filter.word"));
    }

    /** How many entries it has, at the right end of its line. */
    public static Line filterCount(MachineLayout.Box box, int entries) {
        return aligned(box, Align.RIGHT, 0, Tone.TEXT,
                Component.translatable(Counted.key("gui.actualgenerators.link.filter.entries", entries), literal(Numbers.grouped(entries))));
    }

    /** What a tab does with no Filter, or with an empty one, in two lines; on energy's that it takes none. */
    public static List<Line> filterSays(MachineLayout.Box first, MachineLayout.Box second, TransferKind kind, boolean there) {
        boolean energy = kind == TransferKind.ENERGY;
        String what = energy ? "filter.energy" : there ? "filter.blank" : "filter.none";
        String so = energy ? "filter.energy.so" : kind == TransferKind.REDSTONE ? "filter.counts" : "filter.passes";
        return List.of(aligned(first, Align.CENTRE, 0, Tone.MUTED, tr(what)), aligned(second, Align.CENTRE, 0, Tone.MUTED, tr(so)));
    }

    // ------------------------------------------------------------------ the network line

    /** The network as the line sees it, its colour RGB; null for a pad on none. */
    public record Network(String name, int pads, int injectors, boolean inReach, int colour) {
    }

    /**
     * The button under a network line, in every window: filled with the network's colour, red out of its reach; on no
     * network the bare panel in a red frame.
     */
    public static WindowColours.Look networkLook(boolean linked, boolean inReach, int colour) {
        return !linked ? new WindowColours.Look(WindowColours.WARN, WindowColours.PANEL)
                : new WindowColours.Look(WindowColours.EDGE, inReach ? WindowColours.opaque(colour) : WindowColours.WARN);
    }

    /** What the network line says while a second press leaves the network. */
    public static Line leaving(MachineLayout.Box box) {
        return line(box, Tone.LIGHT, tr("network.leave.armed"), tr("network.leave.armed.short"));
    }

    /**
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

    /** What a network's key says: its name at the left and, at the right, what is on it; no counts where there is no network. */
    public record NetworkWords(Line name, @Nullable Line counts) {
        public List<Line> lines() {
            return counts == null ? List.of(name) : List.of(name, counts);
        }
    }

    /** Between a network's name and its counts, and what a long name keeps before the counts are said shorter. */
    private static final int NETWORK_GAP = 6;
    private static final int NETWORK_NAME_LEAST = 40;

    /**
     * {@link #network} on a key in a header, in two runs. The counts are shortened first, down to the pads or to "out of
     * reach", which is never dropped; the name has what is left, and is cut there.
     */
    public static NetworkWords networkInHeader(MachineLayout.Box box, @Nullable Network network, ToIntFunction<Component> width) {
        if (network == null) {
            return new NetworkWords(line(box, Tone.BAD, tr("unlinked")), null);
        }
        Component pads = Component.translatable(Counted.key("gui.actualgenerators.link.pads", network.pads()),
                literal(count(network.pads())));
        Component injectors = Component.translatable(Counted.key("gui.actualgenerators.link.injectors", network.injectors()),
                literal(count(network.injectors())));
        Component away = tr("out_of_reach");
        int name = Math.min(NETWORK_NAME_LEAST, width.applyAsInt(literal(network.name()))) + NETWORK_GAP;
        Component whole = network.inReach() ? joined(pads, injectors) : joined(pads, away);
        Component counts = width.applyAsInt(whole) + name <= box.width() ? whole : network.inReach() ? pads : away;
        int counted = Math.min(width.applyAsInt(counts), box.width() - name);
        return new NetworkWords(named(part(box, "name", 0, 0, box.width() - counted - NETWORK_GAP, box.height()), Tone.LIGHT, network.name(), given -> given),
                aligned(part(box, "counts", box.width() - counted, 0, counted, box.height()), Align.LEFT, 0, Tone.LIGHT, counts));
    }
}
