package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.NetworkTraffic;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.Numbers;
import org.jetbrains.annotations.Nullable;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;

/**
 * Every line of text the network overview draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. The screen draws none of its own. Until
 * 2026-12-17 it did, cutting each at the last word that fitted: the line under the title was
 * owner, access and centre in one, and the centre's three numbers never fitted, so the window
 * said "Centre" and stopped.
 *
 * <p>What the window says itself is held to fitting: its head, its tabs, every rate. A row of a
 * list is as long as its network made it (a label, a place, a mark for every link), so it is cut
 * at its row and the tooltip has it whole. {@code PadWindowTests.everyLineOfTheOverviewFits}
 * measures both.
 */
public final class OverviewWindowText {
    private static final String KEY = "gui.actualgenerators.overview.";
    private static final String DOT = " · ";
    /** Left of a list row's words: the bar that says how the pad stands, and its picture. */
    public static final int ROW_LEAD = 21;
    /** Right of a pad row's words: the button that opens it. */
    private static final int ROW_TAIL = 17;

    private OverviewWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    // ------------------------------------------------------------------ the head

    /**
     * The network's name and what is on it, past the colour swatch: the counts written out
     * while the name fits beside them, as two bare numbers otherwise, the name cut after that.
     */
    public static Line title(String name, int pads, int injectors) {
        MachineLayout.Box box = NetworkOverviewMenu.TITLE;
        Component full = PickerWindowText.counts(pads, injectors);
        Component brief = Component.literal(PadWindowText.compact(pads) + DOT + PadWindowText.compact(injectors));
        return PadWindowText.named(PadWindowText.part(box, "text", 11, 0, box.width() - 11, box.height()), Tone.TEXT, name,
                shown -> Component.empty().append(shown).append(DOT).append(full),
                shown -> Component.empty().append(shown).append(DOT).append(brief));
    }

    /** Whose it is and who may use it; the owner's name is what gives way. */
    public static Line owner(String ownerName, Sharing sharing) {
        Component access = Component.translatable(sharing.key());
        if (ownerName.isEmpty()) {
            return PadWindowText.line(NetworkOverviewMenu.SUBTITLE, Tone.MUTED,
                    Component.translatable("gui.actualgenerators.picker.owner.none").append(DOT).append(access));
        }
        return PadWindowText.named(NetworkOverviewMenu.SUBTITLE, Tone.MUTED, ownerName,
                name -> Component.translatable("gui.actualgenerators.picker.owner", name).append(DOT).append(access));
    }

    /** Where reach is measured from, on a line of its own; the bare numbers where the word does not fit. */
    public static Line centre(int x, int y, int z) {
        return PadWindowText.line(NetworkOverviewMenu.CENTRE, Tone.MUTED, tr("centre", Numbers.unmarked(x), Numbers.unmarked(y),
                Numbers.unmarked(z)), Component.literal(Numbers.place(x, y, z)));
    }

    public static Line back() {
        return PadWindowText.onButton(NetworkOverviewMenu.BACK_BUTTON, Tone.LIGHT, tr("back"));
    }

    /** Beside Back, when the pad asked for did not open. */
    public static Line refused() {
        return PadWindowText.line(NetworkOverviewMenu.NOTICE, Tone.BAD, tr("refused"));
    }

    public static Line tab(Tab tab) {
        return PadWindowText.onButton(NetworkOverviewMenu.tab(tab), Tone.LIGHT,
                tr("tab." + tab.name().toLowerCase(Locale.ROOT)));
    }

    // ------------------------------------------------------------------ the Live tab

    /** A rate in the kind's own unit, and without the unit's name where that does not fit. */
    private static Component[] rate(TransferKind kind, double perTick) {
        String amount = PadWindowText.rate(perTick);
        Component brief = tr("rate", kind.inMillibuckets() && perTick >= 1000
                ? PadWindowText.buckets(Math.round(perTick)) : PadWindowText.compact(Math.round(perTick)));
        Component full = tr("rate." + kind.name().toLowerCase(Locale.ROOT), amount);
        return perTick < 1000 ? new Component[] {full, tr("rate", amount)} : new Component[] {full, brief};
    }

    /** A rate in a tooltip: with its unit, whole. */
    public static Component rateText(TransferKind kind, double perTick) {
        return rate(kind, perTick)[0];
    }

    /** What the picked channel moves, over the chart. */
    public static Line total(TransferKind kind, double perTick) {
        return PadWindowText.aligned(NetworkOverviewMenu.TOTAL, Align.RIGHT, 0, Tone.TEXT, rate(kind, perTick));
    }

    /** What the highest column of the chart stands for, a tick. */
    public static Line peak(TransferKind kind, double perTick) {
        return PadWindowText.line(NetworkOverviewMenu.PEAK, Tone.MUTED, Component.literal(perTick < 10 ? PadWindowText.rate(perTick)
                : kind.inMillibuckets() ? PadWindowText.buckets(Math.round(perTick)) : PadWindowText.compact(Math.round(perTick))));
    }

    /** In the chart until its first second is over: nothing was counted before the window opened. */
    public static Line chartEmpty() {
        MachineLayout.Box chart = NetworkOverviewMenu.CHART;
        return PadWindowText.aligned(PadWindowText.part(chart, "text", 3, 15, chart.width() - 6, 8), Align.CENTRE, 0, Tone.NAME, tr("chart.empty"));
    }

    /** A channel's name: what the network calls it, or its colour; the whole network for {@link NetworkTraffic#EVERY_CHANNEL}. */
    public static Line channelName(int index, int channel, String name) {
        MachineLayout.Box row = NetworkOverviewMenu.channel(index);
        MachineLayout.Box box = PadWindowText.part(row, "name", 11, 2, 77, 8);
        if (channel == NetworkTraffic.EVERY_CHANNEL) {
            return PadWindowText.line(box, Tone.LIGHT, tr("channel.all"));
        }
        return name.isEmpty() ? PadWindowText.line(box, Tone.QUIET, PadWindowText.colourName(channel))
                : PadWindowText.named(box, Tone.LIGHT, name, shown -> shown);
    }

    /** What it moves a tick, at the row's end; muted for nothing. */
    public static Line channelRate(int index, TransferKind kind, double perTick) {
        MachineLayout.Box row = NetworkOverviewMenu.channel(index);
        return PadWindowText.aligned(PadWindowText.part(row, "rate", 90, 2, row.width() - 92, 8), Align.RIGHT, 0,
                perTick > 0 ? Tone.LIGHT : Tone.QUIET, rate(kind, perTick));
    }

    /** Under "All channels" when none carries the kind. */
    public static Line channelsNone() {
        MachineLayout.Box row = NetworkOverviewMenu.channel(1);
        return PadWindowText.line(PadWindowText.part(row, "text", 2, 2, row.width() - 4, 8), Tone.MUTED,
                tr("channels.none"));
    }

    /** Over the busiest things; why no pad can send, where that is so. What is pushed into a pad is counted all the same. */
    public static Line busiest(boolean powered, int injectors, int seconds, boolean any) {
        if (seconds == 0) {
            return PadWindowText.line(NetworkOverviewMenu.BUSIEST, Tone.MUTED, tr("chart.empty"));
        }
        if (!powered) {
            return PadWindowText.line(NetworkOverviewMenu.BUSIEST, Tone.BAD, tr(injectors == 0 ? "injectors.none" : "injectors.flat"));
        }
        return PadWindowText.line(NetworkOverviewMenu.BUSIEST, Tone.MUTED, tr(any ? "busiest" : "busiest.none", Numbers.grouped(seconds)));
    }

    // ------------------------------------------------------------------ the lists

    private static MachineLayout.Box words(Tab tab, int index, String name, int line) {
        MachineLayout.Box row = NetworkOverviewMenu.row(tab, index);
        return PadWindowText.part(row, name, ROW_LEAD, 1 + 9 * line, row.width() - ROW_LEAD - (tab == Tab.PADS ? ROW_TAIL : 2), 8);
    }

    public static Line search() {
        MachineLayout.Box box = NetworkOverviewMenu.SEARCH;
        return PadWindowText.line(PadWindowText.part(box, "text", 3, 3, box.width() - 6, 8), Tone.HINT, tr("search"));
    }

    /** In the first row when nothing is left of the list. */
    public static Line padsNone(boolean searching) {
        MachineLayout.Box row = NetworkOverviewMenu.row(Tab.PADS, 0);
        return PadWindowText.line(PadWindowText.part(row, "text", 2, 5, row.width() - 4, 8), Tone.MUTED,
                tr(searching ? "search.none" : "pads.none"));
    }

    /** A pad's label, or the block it is on. An unloaded one is only a place, which its second line has. */
    public static Component padName(NetworkOverview.Pad pad) {
        return !pad.label().isEmpty() ? Component.literal(pad.label()).withStyle(ChatFormatting.AQUA)
                : pad.loaded() ? pad.host().getName() : Component.translatable("block.actualgenerators.logic_pad");
    }

    public static Line padName(int index, NetworkOverview.Pad pad) {
        return PadWindowText.cut(words(Tab.PADS, index, "name", 0), pad.loaded() ? Tone.LIGHT : Tone.QUIET, padName(pad));
    }

    /** Why the pad moves nothing whatever its switches say, or null for a pad that can. */
    public static @Nullable Component trouble(NetworkOverview.Pad pad) {
        return !pad.loaded() ? tr("pad.unloaded") : !pad.inReach() ? tr("pad.out.short") : pad.paused() ? tr("pad.paused")
                : pad.links().isEmpty() ? tr("pad.idle") : pad.systemOff() ? tr("pad.system.off") : null;
    }

    /** What is wrong with a pad, if anything is; then where it is, and a letter with arrows for every link, in the channel's colour. */
    public static Line padState(int index, NetworkOverview overview, NetworkOverview.Pad pad) {
        Component trouble = trouble(pad);
        MutableComponent text = Component.empty();
        if (trouble != null) {
            text.append(trouble).append(DOT);
        }
        text.append(position(overview, pad.at())).append(" ")
                .append(Component.translatable("gui.actualgenerators.facing.short." + pad.face().getName()));
        for (NetworkOverview.Link link : pad.links()) {
            String marks = (link.send() ? "▲" : "") + (link.receive() ? "▼" : "") + (link.push() ? "»" : "");
            text.append(" ").append(Component.literal(kindLetter(link.kind()) + marks)
                    .withStyle(style -> style.withColor(channelColour(link.channel()))));
        }
        return PadWindowText.cut(words(Tab.PADS, index, "state", 1), !pad.loaded() ? Tone.QUIET : trouble == null ? Tone.SOFT : Tone.ALERT, text);
    }

    /** Instead of the list of injectors: what a network without one still does, energy and redstone being free. */
    public static Line injectorsNone() {
        MachineLayout.Box row = NetworkOverviewMenu.row(Tab.INJECTORS, 0);
        return PadWindowText.line(PadWindowText.part(row, "text", 2, 5, row.width() - 4, 8), Tone.BAD, tr("injectors.none.list"));
    }

    public static Line injectorPlace(int index, NetworkOverview overview, NetworkOverview.Injector injector) {
        return PadWindowText.cut(words(Tab.INJECTORS, index, "place", 0), injector.loaded() ? Tone.LIGHT : Tone.QUIET,
                position(overview, injector.at()));
    }

    /** What it holds, what it can, and what the network's sends take from it a tick; what gives way is the capacity, then the unit. */
    public static Line injectorState(int index, NetworkOverview.Injector injector) {
        MachineLayout.Box box = words(Tab.INJECTORS, index, "state", 1);
        if (!injector.loaded()) {
            return PadWindowText.line(box, Tone.QUIET, tr("pad.unloaded"));
        }
        String stored = PadWindowText.compact(injector.stored());
        String capacity = PadWindowText.compact(injector.capacity());
        Component pays = tr("injector.pays", PadWindowText.rate(injector.paid() / (double) NetworkTraffic.SECOND));
        return PadWindowText.line(box, injector.stored() <= 0 ? Tone.ALERT : Tone.SOFT,
                tr("injector.energy", stored, capacity).append(DOT).append(pays),
                Component.literal(stored + " / " + capacity).append(DOT).append(pays),
                Component.literal(stored).append(DOT).append(pays),
                tr("injector.energy", stored, capacity));
    }

    /** "x y z", and the dimension when it is not the network's home. */
    public static MutableComponent position(NetworkOverview overview, GlobalPos at) {
        MutableComponent text = Component.literal(Numbers.place(at.pos().getX(), at.pos().getY(), at.pos().getZ()));
        if (!at.dimension().equals(overview.home())) {
            text.append(DOT).append(at.dimension().location().getPath());
        }
        return text;
    }

    /** What a channel carries, written out, for its tooltip. */
    public static Component kindsOf(NetworkOverview.Channel channel) {
        MutableComponent text = Component.empty();
        String joiner = "";
        for (TransferKind kind : TransferKind.listed()) {
            if (channel.carries(kind)) {
                text.append(joiner).append(kindName(kind));
                joiner = ", ";
            }
        }
        return text;
    }

    public static Component kindName(TransferKind kind) {
        return Component.translatable("gui.actualgenerators.link.kind." + kind.name().toLowerCase(Locale.ROOT));
    }

    public static String kindLetter(TransferKind kind) {
        return switch (kind) {
            case ITEM -> "I";
            case FLUID -> "F";
            case ENERGY -> "E";
            case REDSTONE -> "R";
            case CHEMICAL -> "C";
        };
    }

    /** A channel's dye as a text colour. */
    public static int channelColour(int channel) {
        return WindowColours.rgb(DyeColor.byId(Math.floorMod(channel, 16)).getTextureDiffuseColor());
    }
}
