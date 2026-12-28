package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.Numbers;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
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
    private OverviewWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    // ------------------------------------------------------------------ the head

    /** The network's name, past its colour. */
    public static Line title(String name) {
        MachineLayout.Box box = NetworkOverviewMenu.TITLE;
        return PadWindowText.named(PadWindowText.part(box, "text", 11, 0, box.width() - 11, box.height()), Tone.TEXT, name, shown -> shown);
    }

    /** What is on it, as the picker's rows say it. */
    public static Line counts(int pads, int injectors) {
        return PadWindowText.aligned(NetworkOverviewMenu.COUNTS, Align.RIGHT, 0, Tone.MUTED, PickerWindowText.countForms(pads, injectors));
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

    /** Where reach is measured from; the bare numbers where the word does not fit. */
    public static Line centre(int x, int y, int z) {
        return PadWindowText.aligned(NetworkOverviewMenu.CENTRE, Align.RIGHT, 0, Tone.MUTED, tr("centre", Numbers.unmarked(x), Numbers.unmarked(y),
                Numbers.unmarked(z)), Component.literal(Numbers.place(x, y, z)));
    }

    /** Where the centre stands, when the pad asked for did not open. */
    public static Line refused() {
        return PadWindowText.aligned(NetworkOverviewMenu.CENTRE, Align.RIGHT, 0, Tone.BAD, tr("refused"));
    }

    public static Component tab(Tab tab) {
        return tr("tab." + tab.name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ the Live tab

    /** On a kind's tab, after its picture. */
    public static Line kind(TransferKind kind) {
        MachineLayout.Box tab = NetworkOverviewMenu.kind(kind);
        return PadWindowText.line(PadWindowText.part(tab, "word", 18, 5, tab.width() - 20, 8), Tone.LIGHT, kindName(kind));
    }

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
        return PadWindowText.line(NetworkOverviewMenu.TOTAL, Tone.TEXT, rate(kind, perTick));
    }

    /** What the highest column of the chart stands for, a tick. */
    public static Line peak(TransferKind kind, double perTick) {
        return PadWindowText.aligned(NetworkOverviewMenu.PEAK, Align.RIGHT, 0, Tone.MUTED, tr("peak", rate(kind, perTick)[0]));
    }

    /** In the chart until its first second is over: nothing was counted before the window opened. */
    public static Line chartEmpty() {
        MachineLayout.Box chart = NetworkOverviewMenu.CHART;
        return PadWindowText.aligned(PadWindowText.part(chart, "text", 3, chart.height() / 2 - 4, chart.width() - 6, 8), Align.CENTRE, 0, Tone.NAME, tr("chart.empty"));
    }

    /** A channel's name: what the network calls it, or its colour; the whole network for {@link NetworkLedger#EVERY_CHANNEL}. */
    public static Line channelName(int index, boolean energy, int channel, String name) {
        MachineLayout.Box row = NetworkOverviewMenu.channel(index, energy);
        MachineLayout.Box box = PadWindowText.part(row, "name", 6, 2, energy ? 150 : 64, 8);
        if (channel == NetworkLedger.EVERY_CHANNEL) {
            return PadWindowText.line(box, Tone.LIGHT, tr("channel.all"));
        }
        return name.isEmpty() ? PadWindowText.line(box, Tone.QUIET, PadWindowText.colourName(channel))
                : PadWindowText.named(box, Tone.LIGHT, name, shown -> shown);
    }

    /** What it moves a tick, at the row's end; muted for nothing. */
    public static Line channelRate(int index, TransferKind kind, double perTick) {
        MachineLayout.Box row = NetworkOverviewMenu.channel(index, kind == TransferKind.ENERGY);
        int from = kind == TransferKind.ENERGY ? 158 : 71;
        Component[] rate = rate(kind, perTick);
        return PadWindowText.aligned(PadWindowText.part(row, "rate", from, 2, row.width() - from - 3, 8), Align.RIGHT, 0,
                perTick > 0 ? Tone.LIGHT : Tone.QUIET, rate[0], rate[1], Component.literal(PadWindowText.compact(Math.round(perTick))));
    }

    /** Under "All channels" when none carries the kind. */
    public static Line channelsNone(boolean energy) {
        MachineLayout.Box row = NetworkOverviewMenu.channel(1, energy);
        return PadWindowText.line(PadWindowText.part(row, "text", 2, 2, row.width() - 4, 8), Tone.MUTED,
                tr("channels.none"));
    }

    /** How much of one of the busiest things came in, beside its picture, in four signs at the most; the tooltip has it whole. */
    public static Line cellAmount(int index, long amount) {
        MachineLayout.Box cell = NetworkOverviewMenu.cell(index);
        return PadWindowText.aligned(PadWindowText.part(cell, "amount", 17, 6, cell.width() - 18, 8), Align.RIGHT, 0, Tone.SOFT,
                Component.literal(inFourSigns(amount)));
    }

    /** "999", "1.3k", "88k", "0.1M": a unit is left before its number has three figures. */
    private static String inFourSigns(long amount) {
        double scaled = amount;
        for (String unit : List.of("", "k", "M", "G")) {
            if (scaled < (unit.isEmpty() ? 1_000 : 99.5)) {
                return (scaled < 9.95 ? Numbers.trimmed(scaled, 1) : Numbers.grouped(Math.round(scaled))) + unit;
            }
            scaled /= 1_000;
        }
        return (scaled < 9.95 ? Numbers.trimmed(scaled, 1) : Numbers.grouped(Math.round(scaled))) + "T";
    }

    /** The same in its tooltip, in the kind's own unit. */
    public static Component cellTip(TransferKind kind, long amount, int seconds) {
        return tr("busiest.tip", kind.inMillibuckets() ? PadWindowText.buckets(amount) : Numbers.grouped(amount), Numbers.grouped(seconds));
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

    public static Line search() {
        MachineLayout.Box box = NetworkOverviewMenu.SEARCH;
        return PadWindowText.line(PadWindowText.part(box, "text", 3, 3, box.width() - 6, 8), Tone.HINT, tr("search"));
    }

    /** In the first row when nothing is left of the list. */
    public static Line padsNone(boolean searching) {
        MachineLayout.Box row = NetworkOverviewMenu.row(Tab.PADS, 0);
        return PadWindowText.line(PadWindowText.part(row, "text", 5, 6, row.width() - 10, 8), Tone.MUTED,
                tr(searching ? "search.none" : "pads.none"));
    }

    /** A pad's label, or the block it is on. An unloaded one is only a place, which its second line has. */
    public static Component padName(NetworkOverview.Pad pad) {
        return !pad.label().isEmpty() ? Component.literal(pad.label()).withStyle(ChatFormatting.AQUA)
                : pad.loaded() ? pad.host().getName() : Component.translatable("block.actualgenerators.logic_pad");
    }

    public static Line padName(int index, NetworkOverview.Pad pad) {
        return PadWindowText.cut(NetworkOverviewMenu.padLine(index, 0, !pad.links().isEmpty()), pad.loaded() ? Tone.LIGHT : Tone.QUIET, padName(pad));
    }

    /** Why the pad moves nothing whatever its switches say, or null for a pad that can. */
    public static @Nullable Component trouble(NetworkOverview.Pad pad) {
        return !pad.loaded() ? tr("pad.unloaded") : !pad.inReach() ? tr("pad.out.short") : pad.paused() ? tr("pad.paused")
                : pad.links().isEmpty() ? tr("pad.idle") : pad.systemOff() ? tr("pad.system.off") : null;
    }

    /** How a pad stands, whole, for its tooltip: its reach, and under each thing that keeps it from moving what to do about it. */
    public static List<Component> standing(NetworkOverview.Pad pad, Component extent) {
        if (!pad.loaded()) {
            return List.of(tr("pad.unloaded").withStyle(ChatFormatting.GRAY), advice(StandingPads.Why.UNLOADED));
        }
        List<Component> lines = new ArrayList<>();
        if (pad.inReach()) {
            lines.add(tr("pad.reach", extent).withStyle(ChatFormatting.GREEN));
        } else {
            lines.add(tr("pad.out", extent).withStyle(ChatFormatting.RED));
            lines.add(advice(StandingPads.Why.OUT_OF_REACH));
        }
        if (pad.paused()) {
            lines.add(tr("pad.paused").withStyle(ChatFormatting.RED));
            lines.add(advice(StandingPads.Why.PAUSED));
        }
        if (pad.links().isEmpty()) {
            lines.add(tr("pad.idle").withStyle(ChatFormatting.GRAY));
            lines.add(advice(StandingPads.Why.UNSET));
        }
        if (pad.systemOff()) {
            lines.add(tr("pad.system.off").withStyle(ChatFormatting.RED));
            lines.add(advice(StandingPads.Why.SYSTEM_OFF));
        }
        return lines;
    }

    private static Component advice(StandingPads.Why why) {
        return StatisticsWindowText.advice(why).copy().withStyle(ChatFormatting.GRAY);
    }

    /** How a pad stands, in its colour, then where it is. What is wrong with it comes first and is never what is cut. */
    public static Line padState(int index, NetworkOverview overview, NetworkOverview.Pad pad) {
        Component trouble = trouble(pad);
        Tone tone = !pad.loaded() ? Tone.QUIET : trouble == null ? Tone.GOOD : Tone.ALERT;
        MutableComponent state = (trouble == null ? tr("pad.in.short") : trouble.copy()).withStyle(style -> style.withColor(tone.colour));
        return PadWindowText.cut(NetworkOverviewMenu.padLine(index, 1, !pad.links().isEmpty()), Tone.SOFT, Component.empty().append(state).append(DOT)
                .append(position(overview, pad.at())).append(" ")
                .append(Component.translatable("gui.actualgenerators.facing.short." + pad.face().getName())));
    }

    /** After a pad's links, when not all of them had room. */
    public static Line moreLinks(int index, List<MachineLayout.Box> shown, int more) {
        return PadWindowText.line(NetworkOverviewMenu.moreLinks(index, shown), Tone.SOFT, Component.literal("+" + Numbers.grouped(more)));
    }

    /** Instead of the list of injectors: what a network without one still does, energy and redstone being free. */
    public static Line injectorsNone() {
        MachineLayout.Box row = NetworkOverviewMenu.row(Tab.INJECTORS, 0);
        return PadWindowText.line(PadWindowText.part(row, "text", 5, 6, row.width() - 10, 8), Tone.BAD, tr("injectors.none.list"));
    }

    public static Line injectorPlace(int index, NetworkOverview overview, NetworkOverview.Injector injector) {
        return PadWindowText.cut(NetworkOverviewMenu.rowLine(Tab.INJECTORS, index, 0), injector.loaded() ? Tone.LIGHT : Tone.QUIET,
                position(overview, injector.at()));
    }

    /** What an injector holds and what it can; what gives way is the unit. */
    public static Line injectorState(int index, NetworkOverview.Injector injector) {
        MachineLayout.Box box = NetworkOverviewMenu.rowLine(Tab.INJECTORS, index, 1);
        if (!injector.loaded()) {
            return PadWindowText.line(box, Tone.QUIET, tr("pad.unloaded"));
        }
        String stored = PadWindowText.compact(injector.stored());
        String capacity = PadWindowText.compact(injector.capacity());
        return PadWindowText.line(box, injector.stored() <= 0 ? Tone.ALERT : Tone.SOFT, tr("injector.energy", stored, capacity),
                Component.literal(stored + " / " + capacity));
    }

    /** Under how full it is: what the network's sends take from it a tick. */
    public static Line injectorPays(int index, NetworkOverview.Injector injector) {
        return PadWindowText.line(NetworkOverviewMenu.rowPays(index), Tone.SOFT,
                tr("injector.pays", PadWindowText.rate(injector.paid() / (double) NetworkLedger.SECOND)));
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

    /** A channel's dye as a text colour. */
    public static int channelColour(int channel) {
        return WindowColours.rgb(DyeColor.byId(Math.floorMod(channel, 16)).getTextureDiffuseColor());
    }
}
