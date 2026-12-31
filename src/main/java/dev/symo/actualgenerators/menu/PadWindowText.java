package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntFunction;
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
        /** A number that is the tier's or switched off, in its box. */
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
        String[] units = {"k", "M", "G", "T", "P"};
        double scaled = value;
        for (String unit : units) {
            scaled /= 1000.0;
            if (Math.abs(scaled) < 999.5) {
                return shortDecimal(scaled) + unit;
            }
        }
        return shortDecimal(scaled) + "P";
    }

    private static String shortDecimal(double value) {
        if (Math.abs(value) < 9.95) {
            return Numbers.trimmed(value, 1);
        }
        return Numbers.grouped(Math.round(value));
    }

    /** The unit behind a number of buckets: "12B", and "2M B" with a gap where a letter ends the number. */
    private static String inBuckets(String number) {
        return number + (Character.isLetter(number.charAt(number.length() - 1)) ? " B" : "B");
    }

    /**
     * Millibuckets: "250mB" under a bucket, then buckets with as many decimals as fit ("1.25B", "12.5B", "999B"), and "2M B"
     * from ten thousand on: without the gap that is a megabyte to read and two millibuckets to type.
     */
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
            text = compact(Math.round(buckets));
        }
        return inBuckets(text);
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

    /**
     * Pads wearing this label that were not given a filter, or have another tier than it, or some of each. Pads of
     * another tier are counted in every form; where both stand the tooltip has the numbers.
     */
    public static Line bannerInHeader(MachineLayout.Box box, int filters, int tiers) {
        if (filters > 0 && tiers > 0) {
            return line(box, Tone.ALERT, tr("label.banner.both"));
        }
        if (tiers > 0) {
            Component count = literal(compact(tiers));
            return line(box, Tone.ALERT,
                    Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.tiers", tiers), count),
                    tr("label.banner.tiers.short", count), tr("label.banner.tiers.bare", count));
        }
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

    /** What the network calls the chosen channel, or, quieter, that it could have a name. */
    public static Line channelName(MachineLayout.Box box, String name) {
        return name.isEmpty() ? line(box, Tone.HINT, tr("channel.name")) : named(box, Tone.NAME, name, given -> given);
    }

    /** A channel's number in the middle of its cell. */
    public static Line channelCell(MachineLayout.Box box, int channel, boolean used) {
        return aligned(box, Align.CENTRE, 0, used ? Tone.TEXT : Tone.DIM, literal(Numbers.grouped(channel + 1)));
    }

    // ------------------------------------------------------------------ the kinds and the cards

    /** Room before a word for a small picture and a gap: a kind's on its tab, a card's arrow, the fork of a spread, the lever. */
    public static final int TAB_LEAD = 11;
    public static final int ROLE_LEAD = 9;
    public static final int KEY_LEAD = 10;

    /** A kind on its tab, after its picture. */
    public static Line tabWord(MachineLayout.Box box, TransferKind kind, boolean open) {
        return aligned(box, Align.CENTRE, TAB_LEAD, open ? Tone.LIGHT : Tone.QUIET, tr("kind." + key(kind)));
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** In, Out or Push in the head of its card: light on a lit one, quieter on one that is off. */
    public static Line roleWord(MachineLayout.Box box, PadAction action, boolean on) {
        return aligned(box, Align.LEFT, ROLE_LEAD, on ? Tone.LIGHT : Tone.QUIET, tr("button." + key(action)));
    }

    /** Why a card that is on moves nothing, in a word. */
    public static Line held(MachineLayout.Box box, LogicPadMenu.Held held) {
        return aligned(box, Align.RIGHT, 0, Tone.WARN, tr("held." + held.key()));
    }

    /** What a card moves in a tick, in the kind's unit; on the redstone tab its level. Quiet while that is nothing. */
    public static Line moved(MachineLayout.Box box, TransferKind kind, float moved) {
        Tone tone = moved > 0 ? Tone.GOOD : Tone.QUIET;
        if (kind == TransferKind.REDSTONE) {
            return aligned(box, Align.RIGHT, 0, tone, tr("level", literal(Numbers.grouped(Math.round(moved)))));
        }
        String unit = "gui.actualgenerators.overview.rate." + key(kind);
        long whole = Math.round((double) moved);
        return aligned(box, Align.RIGHT, 0, tone, Component.translatable(unit, literal(rate(moved))), Component.translatable(unit, literal(compact(whole))),
                Component.translatable("gui.actualgenerators.overview.rate", literal(kind.inMillibuckets() ? buckets(whole) : compact(whole))));
    }

    /**
     * What a card does, in the lines its box has: said on it while it is off, and on the redstone tab under In's one
     * setting. Each line is a line of the language's own, broken where that one breaks; where a kind's noun is too long
     * for the end of a line, the word after it goes to the next.
     */
    static List<Line> sentence(IntFunction<MachineLayout.Box> box, PadAction action, TransferKind kind) {
        if (kind == TransferKind.REDSTONE) {
            return says(box, "redstone." + key(action), action == PadAction.IN ? 2 : 3, Component.empty());
        }
        Component noun = tr("noun." + key(kind));
        return switch (action) {
            case IN -> kind == TransferKind.CHEMICAL || kind == TransferKind.ENERGY ? says(box, "in.long", 3, noun) : says(box, "in", 2, noun);
            case OUT -> says(box, "out", 4, noun);
            case PUSH -> List.of(line(box.apply(0), Tone.MUTED, tr("says.push", noun), tr("says.push.short", noun)));
        };
    }

    private static List<Line> says(IntFunction<MachineLayout.Box> box, String what, int lines, Component noun) {
        List<Line> said = new ArrayList<>(lines);
        for (int index = 0; index < lines; index++) {
            said.add(line(box.apply(index), Tone.MUTED, tr("says." + what + "." + (index + 1), noun)));
        }
        return said;
    }

    private static final String[] CAPTIONS = {"caption.keep", "caption.amount", "caption.priority", "caption.delay", "caption.keep.out"};

    /** A number's caption; Out's Keep on the redstone tab is the stock source's "Full". */
    public static Line caption(MachineLayout.Box box, int field, TransferKind kind) {
        return line(box, Tone.QUIET, tr(captionKey(field, kind)));
    }

    /** The same for whoever reads the window out while the number is typed. */
    public static Component captionOf(int field, TransferKind kind) {
        return tr(captionKey(field, kind));
    }

    private static String captionKey(int field, TransferKind kind) {
        return field == LogicPadMenu.FIELD_KEEP_OUT && kind == TransferKind.REDSTONE ? "caption.full" : CAPTIONS[field];
    }

    /** What stands before a key: "Redstone", or for the spread "To". */
    public static Line keyName(MachineLayout.Box box, boolean redstone) {
        return line(box, Tone.QUIET, tr(redstone ? "kind.redstone" : "caption.spread"));
    }

    /** A number in the middle of its box: quiet when it is the tier's or off, light when the player set it. */
    public static Line value(MachineLayout.Box box, int field, TransferKind kind, int value, boolean auto) {
        Tone tone = auto || value == 0 && isKeep(field) ? Tone.FADED : Tone.TEXT;
        Component text = valueText(field, kind, value);
        return field == LogicPadMenu.FIELD_DELAY ? aligned(box, Align.CENTRE, 0, tone, text, literal(Numbers.grouped(value) + "t"))
                : aligned(box, Align.CENTRE, 0, tone, text);
    }

    private static boolean isKeep(int field) {
        return field == LogicPadMenu.FIELD_KEEP_IN || field == LogicPadMenu.FIELD_KEEP_OUT;
    }

    /** A number as its box shows it: "64", "40 t", "1.5k", "250mB", "off". */
    public static Component valueText(int field, TransferKind kind, int value) {
        if (field == LogicPadMenu.FIELD_PRIORITY) {
            return literal(Numbers.grouped(value));
        }
        if (field == LogicPadMenu.FIELD_DELAY) {
            return literal(Numbers.grouped(value) + " t");
        }
        if (isKeep(field) && value == 0) {
            return tr(kind == TransferKind.REDSTONE ? "value.any" : field == LogicPadMenu.FIELD_KEEP_OUT ? "value.off.out" : "value.off");
        }
        return literal(kind.inMillibuckets() ? buckets(value) : compact(value));
    }

    /** The same to the last item for the tooltip, where the field itself says "12k" of 12,345. */
    public static Component wholeValueText(int field, TransferKind kind, int value) {
        if (value < 10_000 || field == LogicPadMenu.FIELD_PRIORITY || field == LogicPadMenu.FIELD_DELAY) {
            return valueText(field, kind, value);
        }
        return literal(!kind.inMillibuckets() ? Numbers.grouped(value)
                : value % 1000 == 0 ? Numbers.grouped(value / 1000) + "B" : Numbers.grouped(value) + "mB");
    }

    /** What Out may send at the most, with the sum it comes from: "0.4 items/t (4/10t)". */
    public static Component mostSent(TransferKind kind, int amount, int delay) {
        int ticks = Math.max(1, delay);
        return tr("rate." + key(kind), literal(rate(amount / (double) ticks)),
                literal(kind.inMillibuckets() ? buckets(amount) : compact(amount)), literal(Numbers.grouped(ticks)));
    }

    /** What a redstone sender reads, in a word. */
    public static Line sourceWord(MachineLayout.Box box, SignalSource source, boolean picked) {
        return aligned(box, Align.CENTRE, 0, picked ? Tone.LIGHT : Tone.QUIET, tr("source." + key(source) + ".word"));
    }

    /** How a card spreads, in a word after the fork. */
    public static Line spreadWord(MachineLayout.Box box, Distribution spread) {
        return aligned(box, Align.CENTRE, KEY_LEAD, Tone.QUIET, tr("distribution." + key(spread) + ".word"));
    }

    /** What a card listens to, in a word after the lever; light while that holds it, its key is lit then. */
    public static Line redstoneWord(MachineLayout.Box box, RedstoneMode mode, boolean holds) {
        return aligned(box, Align.CENTRE, KEY_LEAD, holds ? Tone.LIGHT : Tone.QUIET, redstoneMode(mode));
    }

    /** What a redstone key says, in its tooltip's list too. */
    public static Component redstoneMode(RedstoneMode mode) {
        return tr("redstone." + key(mode) + ".word");
    }

    // ------------------------------------------------------------------ the Filter's glass

    public static Line filterWord(MachineLayout.Box box) {
        return line(box, Tone.QUIET, tr("filter.word"));
    }

    /** Under it: what a click does, or that there is none yet to click. */
    public static Line filterClick(MachineLayout.Box box, boolean there) {
        return line(box, Tone.MUTED, tr(there ? "filter.click" : "filter.put_in"));
    }

    /** How many entries it has, at the right end of its line. */
    public static Line filterCount(MachineLayout.Box box, int entries) {
        return aligned(box, Align.RIGHT, 0, Tone.TEXT, literal(Numbers.grouped(entries)));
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
    /** What a pad does on a channel, kind by kind: "This pad: Items In, Out · Fluids Push". */
    public static Component doneOn(PadFace face, int channel) {
        MutableComponent all = null;
        for (TransferKind kind : TransferKind.listed()) {
            MutableComponent said = null;
            for (PadAction action : LogicPadMenu.ways()) {
                if (isOn(face.linkIfSet(channel, kind), action)) {
                    said = said == null ? kindName(kind).append(" ") : said.append(", ");
                    said.append(tr("button." + key(action)));
                }
            }
            if (said != null) {
                all = all == null ? said : all.append(DOT).append(said);
            }
        }
        return tr("tab.role", all == null ? tr("role.none") : all);
    }

    /** What all the pads of its network do on a channel together. */
    public static Component carriedOn(int kinds) {
        MutableComponent all = null;
        for (TransferKind kind : TransferKind.listed()) {
            if ((kinds & ChannelSettings.bit(kind)) != 0) {
                all = all == null ? kindName(kind) : all.append(", ").append(kindName(kind));
            }
        }
        return tr("channel.carries", all == null ? tr("kind.none") : all);
    }

    static boolean isOn(@Nullable PadChannel link, PadAction action) {
        return link != null && switch (action) {
            case IN -> link.insertEnabled();
            case OUT -> link.extractEnabled();
            case PUSH -> link.pushEnabled();
        };
    }

    private static MutableComponent kindName(TransferKind kind) {
        return tr("kind." + kind.name().toLowerCase(Locale.ROOT));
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
