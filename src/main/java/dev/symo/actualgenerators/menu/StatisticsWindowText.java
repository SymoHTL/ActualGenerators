package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every line of text the statistics window draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. {@code StatisticsWindowTests.everyLineFits} measures
 * all of it in every language we ship; a thing's name has no longest one and is cut at its row.
 */
public final class StatisticsWindowText {
    private static final String KEY = "gui.actualgenerators.statistics.";
    private static final String DOT = " · ";
    /** Left of a row's name: its picture. */
    public static final int ROW_LEAD = 19;
    /** Left of the name of a list's head, which has none. */
    private static final int HEAD_LEAD = 5;
    /** How much of a row, from its right edge, its rate has. */
    private static final int RATE_WIDTH = 42;
    private static final int ROW_TAIL = 3;
    /** Room for a tab's picture before its word. */
    private static final int TAB_LEAD = 19;

    private StatisticsWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    // ------------------------------------------------------------------ the head

    /** What it is of, and that these are statistics; where both do not fit, the name. */
    public static Line title(String name) {
        return PadWindowText.named(StatisticsMenu.TITLE, Tone.TEXT, name,
                shown -> Component.empty().append(shown).append(DOT).append(tr("title")),
                shown -> shown);
    }

    public static Line range(Range range) {
        return PadWindowText.onButton(StatisticsMenu.range(range), Tone.LIGHT, time(range.columnSeconds() * (long) Series.COLUMNS));
    }

    public static Line tab(List<Page> pages, Page page) {
        MachineLayout.Box box = StatisticsMenu.tab(pages, page);
        return PadWindowText.line(PadWindowText.part(box, "text", TAB_LEAD, 5, box.width() - TAB_LEAD - 1, 8), Tone.LIGHT, word(page));
    }

    /** What a page is about. */
    public static Component word(Page page) {
        return page.kind() != null ? OverviewWindowText.kindName(page.kind()) : tr("page." + page.name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ the chart

    /** Up to 999 of anything as a rate is written, over that in three figures and the letter of its size. */
    static String number(double value) {
        return value < 1000 ? PadWindowText.rate(value) : Numbers.scaled((long) value);
    }

    /** What the numbers of a page count; short, for under the chart's own. */
    public static Line unit(StatisticsMenu menu) {
        return PadWindowText.aligned(StatisticsMenu.UNIT, Align.RIGHT, 0, Tone.MUTED, unit(menu.kind(), menu.isLevel()));
    }

    private static Component unit(@Nullable TransferKind kind, boolean level) {
        boolean items = kind == null || kind == TransferKind.ITEM;
        if (level && items) {
            // A bare number is so many items everywhere in the game.
            return Component.empty();
        }
        return tr((level ? "unit.held." : "unit.") + (items ? "item" : kind.inMillibuckets() ? "fluid" : "energy"));
    }

    /** The number at a line across the chart, the lowest being nought. */
    public static Line mark(int line, double step) {
        return PadWindowText.aligned(StatisticsMenu.mark(line), Align.RIGHT, 0, Tone.MUTED, Component.literal(number(step * line)));
    }

    public static Line from(Range range) {
        return PadWindowText.line(StatisticsMenu.FROM, Tone.MUTED, ago(range.columnSeconds() * (long) Series.COLUMNS));
    }

    public static Line now() {
        return now(StatisticsMenu.NOW);
    }

    static Line now(MachineLayout.Box box) {
        return PadWindowText.aligned(box, Align.RIGHT, 0, Tone.MUTED, tr("now"));
    }

    /** Over the column the mouse is on: how long it is over. */
    public static Line moment(int column, long secondsAgo) {
        MachineLayout.Box box = StatisticsMenu.CHART.moment(column);
        return moment(PadWindowText.part(box, "text", 2, 2, box.width() - 4, 8), secondsAgo);
    }

    static Line moment(MachineLayout.Box box, long secondsAgo) {
        return PadWindowText.aligned(box, Align.CENTRE, 0, Tone.LIGHT, secondsAgo == 0 ? tr("now") : ago(secondsAgo));
    }

    static Component ago(long seconds) {
        return tr("ago", time(seconds));
    }

    /** "50 s", "1 min 30 s", "10 h": the two largest of its units, the second only where it says something. */
    static Component time(long seconds) {
        return seconds < 60 ? time("s", seconds) : seconds < 3600 ? time("min", seconds / 60, "s", seconds % 60)
                : time("h", seconds / 3600, "min", seconds % 3600 / 60);
    }

    private static MutableComponent time(String unit, long count) {
        return Component.translatable("gui.actualgenerators.time." + unit, Numbers.grouped(count));
    }

    private static Component time(String unit, long count, String smaller, long rest) {
        return rest == 0 ? time(unit, count) : time(unit, count).append(" ").append(time(smaller, rest));
    }

    /** In the chart where there is no line to draw. */
    public static Line chartEmpty(boolean counted, boolean anything) {
        return chartEmpty(StatisticsMenu.CHART, !counted ? "empty.new" : anything ? "empty.picks" : "empty.quiet");
    }

    static Line chartEmpty(ChartPlace chart, String why) {
        MachineLayout.Box box = chart.box();
        return PadWindowText.aligned(PadWindowText.part(box, "text", 3, box.height() / 2 - 4, box.width() - 6, 8), Align.CENTRE, 0, Tone.NAME, tr(why));
    }

    // ------------------------------------------------------------------ the list

    /** What a row is called. */
    public static Component name(Row row, @Nullable Name name, int standing) {
        if (name != null) {
            // A pad by its label where it has one; else by its block, as a thing by itself.
            return name.label().isEmpty() ? name.picture().pictureName() : Component.literal(name.label()).withStyle(ChatFormatting.AQUA);
        }
        return switch (row.id()) {
            case StatisticsMenu.TOTAL_IN -> tr("total.in");
            case StatisticsMenu.TOTAL_OUT -> tr("total.out");
            case StatisticsMenu.ALL_PADS -> tr("all_pads");
            case StatisticsMenu.STORED -> tr("page.stored");
            case StatisticsMenu.STANDING -> standing < 0 ? tr("standing.looking") : standing == 0 ? tr("standing.none")
                    : Component.translatable(Counted.key(KEY + "standing", standing), Numbers.grouped(standing));
            case StatisticsMenu.OTHERS_IN, StatisticsMenu.OTHERS_OUT -> tr("others");
            case StatisticsMenu.DESTROYED -> tr("destroyed");
            default -> Component.empty();
        };
    }

    public static Line rowName(Row row, @Nullable Name name, int standing) {
        MachineLayout.Box box = StatisticsMenu.row(row.place());
        int lead = name == null ? HEAD_LEAD : ROW_LEAD;
        boolean rate = row.hasLine();
        MachineLayout.Box text = PadWindowText.part(box, "name", lead, row.why() >= 0 ? 1 : rate ? 4 : 5,
                box.width() - lead - ROW_TAIL - (rate ? RATE_WIDTH + 1 : 0), 8);
        // What the window says itself fits; a thing's name is as long as its mod made it.
        return name == null ? PadWindowText.line(text, Tone.LIGHT, name(row, null, standing)) : PadWindowText.cut(text, Tone.LIGHT, name(row, name, standing));
    }

    /** What went by a tick, or what there is; muted for nothing. */
    public static Line rowRate(Row row, double value, boolean level) {
        MachineLayout.Box box = StatisticsMenu.row(row.place());
        return PadWindowText.aligned(PadWindowText.part(box, "rate", box.width() - ROW_TAIL - RATE_WIDTH, 4, RATE_WIDTH, 8), Align.RIGHT, 0,
                value > 0 ? Tone.LIGHT : Tone.QUIET, level ? Component.literal(number(value))
                        : Component.translatable("gui.actualgenerators.overview.rate", number(value)));
    }

    /** Under the name of a pad that stands still: why. */
    public static Line rowReason(Row row) {
        MachineLayout.Box box = StatisticsMenu.row(row.place());
        StandingPads.Why why = StandingPads.Why.byOrdinal(row.why());
        return PadWindowText.line(PadWindowText.part(box, "reason", ROW_LEAD, 10, box.width() - ROW_LEAD - ROW_TAIL, 8),
                why.stuck() ? Tone.ALERT : Tone.QUIET, reason(why));
    }

    public static Component reason(StandingPads.Why why) {
        return switch (why) {
            case OUT_OF_REACH -> Component.translatable("gui.actualgenerators.overview.pad.out.short");
            case SYSTEM_OFF -> Component.translatable("gui.actualgenerators.overview.pad.system.off");
            case PAUSED -> Component.translatable("gui.actualgenerators.overview.pad.paused");
            case UNSET -> Component.translatable("gui.actualgenerators.overview.pad.idle");
            case UNLOADED -> Component.translatable("gui.actualgenerators.overview.pad.unloaded");
            default -> tr("why." + why.name().toLowerCase(Locale.ROOT));
        };
    }

    /** What to do about it, or what it waits for: every reason has a line of its own. */
    public static Component advice(StandingPads.Why why) {
        return switch (why) {
            case OUT_OF_REACH -> Component.translatable("gui.actualgenerators.link.held.too_far.hint");
            case SYSTEM_OFF -> Component.translatable("gui.actualgenerators.overview.pad.system.off.tip");
            case REDSTONE -> Component.translatable("gui.actualgenerators.link.held.no_signal.hint");
            case NO_POWER, NO_RECEIVER, NO_ROOM, NO_SENDER, PAUSED, EMPTY, WAITING, UNSET, UNLOADED, UNCLEAR ->
                    tr("why." + why.name().toLowerCase(Locale.ROOT) + ".tip");
        };
    }

    // ------------------------------------------------------------------ tooltips

    /** A row, whole: its name, where it is, how much in its own unit, and what a click does. */
    public static List<Component> tooltip(StatisticsMenu menu, Row row, double value) {
        Name name = menu.name(row);
        List<Component> lines = new ArrayList<>();
        lines.add(name(row, name, menu.standing()));
        if (name != null && !name.label().isEmpty()) {
            lines.add(name.picture().pictureName().copy().withStyle(ChatFormatting.GRAY));
        }
        if (name != null) {
            name.at().ifPresent(at -> lines.add(Component.literal(Numbers.place(at.pos().getX(), at.pos().getY(), at.pos().getZ()))
                    .append(DOT).append(at.dimension().location().getPath()).withStyle(ChatFormatting.GRAY)));
        }
        if (row.why() >= 0) {
            StandingPads.Why why = StandingPads.Why.byOrdinal(row.why());
            lines.add(reason(why).copy().withStyle(why.stuck() ? ChatFormatting.RED : ChatFormatting.GRAY));
            lines.add(advice(why).copy().withStyle(ChatFormatting.GRAY));
        }
        if (row.hasLine()) {
            lines.add(amount(menu.kind(), value, menu.isLevel()).copy().withStyle(ChatFormatting.GRAY));
            if (menu.page() == Page.PADS) {
                lines.add(tr("all_pads.tip", Numbers.grouped(PadChannel.unitFor(TransferKind.ENERGY))).withStyle(ChatFormatting.GRAY));
            }
            if (row.id() == StatisticsMenu.OTHERS_IN || row.id() == StatisticsMenu.OTHERS_OUT) {
                lines.add(tr("others.tip").withStyle(ChatFormatting.GRAY));
            }
            if (row.id() == StatisticsMenu.DESTROYED) {
                lines.add(tr("destroyed.tip").withStyle(ChatFormatting.GRAY));
            }
            lines.add(tr(row.isPicked() ? "row.off" : "row.on").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** With its unit, whole. */
    static Component amount(@Nullable TransferKind kind, double value, boolean level) {
        if (level) {
            return tr(kind == null || kind == TransferKind.ITEM ? "held.item" : kind.inMillibuckets() ? "held.fluid" : "held.energy",
                    Numbers.grouped((long) value));
        }
        return OverviewWindowText.rateText(kind == null ? TransferKind.ITEM : kind, value);
    }
}
