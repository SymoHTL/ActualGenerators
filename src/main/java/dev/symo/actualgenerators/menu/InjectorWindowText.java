package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Where the Energy Injector's window has what is its own, and every line it writes there, the way {@link PadWindowText}
 * has the pad window's: the network, what comes and goes a tick, both over the last two minutes, and the reach beside
 * the two slots that make it. {@code StatisticsWindowTests.everyLineOfAnInjectorFits} measures them in every language.
 */
public final class InjectorWindowText {
    /** So much taller than a machine's window; what stands at the foot of one stands at the foot of this one. */
    static final int TALLER = 46;
    public static final int HEIGHT = MachineLayout.HEIGHT + TALLER;

    public static final MachineLayout.Box NETWORK = new MachineLayout.Box("network button", 9, 24, 138, 14);
    public static final MachineLayout.Box IN = new MachineLayout.Box("in", 9, 43, 138, 8);
    public static final MachineLayout.Box OUT = new MachineLayout.Box("out", 9, 53, 138, 8);
    /** A second to a column. */
    public static final ChartPlace CHART = new ChartPlace(new MachineLayout.Box("chart", 9, 65, 138, 44), EnergyInjectorMenu.FLOW_SECONDS,
            StatisticsMenu.GRID);
    private static final MachineLayout.Box FROM = new MachineLayout.Box("from", 9, 111, 80, 8);
    private static final MachineLayout.Box NOW = new MachineLayout.Box("now", 97, 111, 50, 8);
    private static final MachineLayout.Box REACH = new MachineLayout.Box("reach", 47, 124, 84, 8);
    private static final MachineLayout.Box REACH_EXTENT = new MachineLayout.Box("reach's extent", 47, 133, 84, 8);

    static final MachineLayout.Box ENERGY_FILL = new MachineLayout.Box(MachineLayout.ENERGY_FILL.name(), MachineLayout.ENERGY_FILL.x(),
            MachineLayout.ENERGY_FILL.y(), MachineLayout.ENERGY_FILL.width(), 97);

    /** Room for the square of a row's colour before its word. */
    private static final int ROW_LEAD = 10;
    private static final int RATE_WIDTH = 80;
    /** How much of the network button, from its right edge, the count of its pads has. */
    private static final int COUNT_WIDTH = 60;

    private InjectorWindowText() {
    }

    /** All of it, for the tests that look whether two things stand in one place. */
    public static List<MachineLayout.Box> chrome() {
        return List.of(NETWORK, IN, OUT, CHART.box(), FROM, NOW, REACH, REACH_EXTENT);
    }

    public static MachineLayout.Box row(boolean in) {
        return in ? IN : OUT;
    }

    /** The square of a row's colour, which is its line's in the chart. */
    public static MachineLayout.Box square(boolean in) {
        return PadWindowText.part(row(in), "colour", 1, 1, 5, 5);
    }

    // ------------------------------------------------------------------ the network

    /** Its name, cut before the count of its pads, or that there is none. */
    public static Line network(boolean linked, String name) {
        MachineLayout.Box text = PadWindowText.part(NETWORK, "text", 4, 3, NETWORK.width() - 8 - (linked ? COUNT_WIDTH + 2 : 0), 8);
        return linked ? PadWindowText.named(text, Tone.LIGHT, name, shown -> shown)
                : PadWindowText.line(text, Tone.BAD, Component.translatable("gui.actualgenerators.link.unlinked"));
    }

    /** The pads it pays for. */
    public static Line pads(int count) {
        return PadWindowText.aligned(PadWindowText.part(NETWORK, "pads", NETWORK.width() - 4 - COUNT_WIDTH, 3, COUNT_WIDTH, 8), Align.RIGHT, 0,
                Tone.LIGHT, Component.translatable(Counted.key("gui.actualgenerators.link.pads", count), PadWindowText.count(count)));
    }

    /** What the button says while a second press takes the injector off. */
    public static Line leaving() {
        return PadWindowText.leaving(PadWindowText.part(NETWORK, "text", 4, 3, NETWORK.width() - 8, 8));
    }

    // ------------------------------------------------------------------ what comes and goes

    public static Line way(boolean in) {
        MachineLayout.Box row = row(in);
        return PadWindowText.line(PadWindowText.part(row, "word", ROW_LEAD, 0, row.width() - ROW_LEAD - RATE_WIDTH - 2, 8), Tone.MUTED,
                Component.translatable("gui.actualgenerators.link.button." + (in ? "in" : "out")));
    }

    public static Line rate(boolean in, double perTick) {
        MachineLayout.Box row = row(in);
        return PadWindowText.aligned(PadWindowText.part(row, "rate", row.width() - RATE_WIDTH, 0, RATE_WIDTH, 8), Align.RIGHT, 0, Tone.TEXT,
                Component.translatable("gui.actualgenerators.overview.rate.energy", StatisticsWindowText.number(perTick)));
    }

    public static Line from() {
        return PadWindowText.line(FROM, Tone.MUTED, StatisticsWindowText.ago(EnergyInjectorMenu.FLOW_SECONDS));
    }

    public static Line now() {
        return StatisticsWindowText.now(NOW);
    }

    /** Under the column the mouse is on, in place of the two ends' words: the chart is too low for words over its lines. */
    public static Line moment(int column) {
        return StatisticsWindowText.moment(CHART.momentBelow(column, 2), EnergyInjectorMenu.secondsAgo(column));
    }

    /** In the chart until the first second is over. */
    public static Line nothingYet() {
        return StatisticsWindowText.chartEmpty(CHART, "empty.new");
    }

    // ------------------------------------------------------------------ the reach

    public static Line reachWord() {
        return PadWindowText.line(REACH, Tone.MUTED, Component.translatable("gui.actualgenerators.injector.reach"));
    }

    public static Line reach(LinkReach reach) {
        return reach.wholeDimension() && !reach.unbound()
                ? PadWindowText.line(REACH_EXTENT, Tone.TEXT, reach.extent(), Component.translatable("gui.actualgenerators.link.reach.dimension.short"))
                : PadWindowText.line(REACH_EXTENT, Tone.TEXT, reach.extent());
    }
}
