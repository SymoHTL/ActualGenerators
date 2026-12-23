package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.Locale;

/**
 * Every line of text the network overview draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. The screen draws none of its own. Until
 * 2026-12-17 it did, cutting each at the last word that fitted: the line under the title was
 * owner, access and centre in one, and the centre's three numbers never fitted, so the window
 * said "Centre" and stopped; a channel that carried three kinds lost its counts the same way.
 *
 * <p>The head of the window is held to fitting. A row of the list is as long as its network
 * made it (a position, a dimension, a label, a mark for every link), so it is cut at its row
 * and the tooltip has it whole. {@code PadWindowTests.everyLineOfTheOverviewFits} measures both.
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
    public static Line owner(String ownerName, boolean shared) {
        Component access = Component.translatable(shared
                ? "gui.actualgenerators.picker.shared.public" : "gui.actualgenerators.picker.shared.private");
        if (ownerName.isEmpty()) {
            return PadWindowText.line(NetworkOverviewMenu.SUBTITLE, Tone.MUTED,
                    Component.translatable("gui.actualgenerators.picker.owner.none").append(DOT).append(access));
        }
        return PadWindowText.named(NetworkOverviewMenu.SUBTITLE, Tone.MUTED, ownerName,
                name -> Component.translatable("gui.actualgenerators.picker.owner", name).append(DOT).append(access));
    }

    /** Where reach is measured from, on a line of its own; the bare numbers where the word does not fit. */
    public static Line centre(int x, int y, int z) {
        return PadWindowText.line(NetworkOverviewMenu.CENTRE, Tone.MUTED, tr("centre", Numbers.coordinate(x), Numbers.coordinate(y),
                Numbers.coordinate(z)), Component.literal(Numbers.place(x, y, z)));
    }

    public static Line back() {
        return PadWindowText.onButton(NetworkOverviewMenu.BACK_BUTTON, Tone.LIGHT, tr("back"));
    }

    // ------------------------------------------------------------------ the list

    /**
     * One entry of the list, before it has a place: its tone, whether a dot stands before it,
     * and its forms, longest first. {@link #line} sets it on a row of the window.
     */
    public record Row(Tone tone, boolean dot, List<Component> forms) {

        /** The entry on the row it is scrolled to: past the dot, two pixels clear of the row's end. */
        public Line line(int index) {
            MachineLayout.Box row = NetworkOverviewMenu.row(index);
            int lead = dot ? 11 : 2;
            return PadWindowText.aligned(PadWindowText.part(row, "text", lead, 2, row.width() - lead - 2, 8), Align.LEFT, 0,
                    tone, forms.toArray(Component[]::new));
        }
    }

    public static Row channelsHeader() {
        return new Row(Tone.MUTED, false, List.of(tr("channels")));
    }

    /** No channel is set to carry anything; the shorter form where the whole sentence does not fit. */
    public static Row channelsNone() {
        return new Row(Tone.MUTED, false, List.of(tr("channels.none"), tr("channels.none.short")));
    }

    /** A heading with its count in brackets after it: "Pads (1)" needs no form for one. The key is named whole. */
    public static Row padsHeader(int pads) {
        return new Row(Tone.MUTED, false, List.of(Component.translatable(KEY + "pads", Numbers.grouped(pads))));
    }

    /** As {@link #padsHeader}. */
    public static Row injectorsHeader(int injectors) {
        return new Row(Tone.MUTED, false, List.of(Component.translatable(KEY + "injectors", Numbers.grouped(injectors))));
    }

    public static Row injectorsNone() {
        return new Row(Tone.BAD, false, List.of(tr("injectors.none")));
    }

    /**
     * A channel: its colour, what it carries and how many pads send and receive on it. The
     * kinds are written out, then as the letters the pad rows use, then as those letters with
     * nothing between them, and last without the colour's name (the dot before the row is the
     * colour and the tooltip names it), so the counts at the end stay on the row.
     */
    public static Row channel(NetworkOverview.Channel channel) {
        return new Row(Tone.LIGHT, true, List.of(channelText(channel, 0), channelText(channel, 1), channelText(channel, 2),
                channelText(channel, 3)));
    }

    private static Component channelText(NetworkOverview.Channel channel, int brevity) {
        MutableComponent text = brevity < 3 ? PadWindowText.colourName(channel.channel()).copy() : Component.empty();
        String joiner = brevity < 3 ? DOT : "";
        for (TransferKind kind : TransferKind.listed()) {
            if (!channel.carries(kind)) {
                continue;
            }
            text.append(joiner).append(brevity == 0 ? kindName(kind) : Component.literal(kindLetter(kind)));
            joiner = brevity == 0 ? ", " : brevity == 1 ? " " : "";
        }
        return text.append(DOT).append(tr("channel.counts", Numbers.grouped(channel.senders()), Numbers.grouped(channel.receivers())));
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

    /** A pad: where it is, the face it is on, its label, and a letter with arrows for every link, in the channel's colour. */
    public static Row pad(NetworkOverview overview, NetworkOverview.Pad pad) {
        MutableComponent text = position(overview, pad.at()).append(" ")
                .append(Component.translatable("gui.actualgenerators.facing.short." + pad.face().getName()));
        if (!pad.label().isEmpty()) {
            text.append(" ").append(Component.literal(pad.label()).withStyle(ChatFormatting.AQUA));
        }
        for (NetworkOverview.Link link : pad.links()) {
            String marks = (link.send() ? "▲" : "") + (link.receive() ? "▼" : "") + (link.push() ? "»" : "");
            text.append(" ").append(Component.literal(kindLetter(link.kind()) + marks)
                    .withStyle(style -> style.withColor(channelColour(link.channel()))));
        }
        return new Row(pad.loaded() ? Tone.LIGHT : Tone.MUTED, true, List.of(text));
    }

    /**
     * An injector: where it is and what it holds. Held and capacity with the unit while that
     * fits, then without the unit, then what it holds alone, then only where it is (the row's
     * tone still says whether it is empty); the tooltip has both figures to the FE.
     */
    public static Row injector(NetworkOverview overview, NetworkOverview.Injector injector) {
        if (!injector.loaded()) {
            return new Row(Tone.MUTED, true, List.of(
                    position(overview, injector.at()).append(DOT).append(tr("pad.unloaded")), position(overview, injector.at())));
        }
        String stored = PadWindowText.compact(injector.stored());
        String capacity = PadWindowText.compact(injector.capacity());
        return new Row(injector.stored() <= 0 ? Tone.BAD : Tone.LIGHT, true, List.of(
                position(overview, injector.at()).append(DOT).append(tr("injector.energy", stored, capacity)),
                position(overview, injector.at()).append(DOT).append(stored + " / " + capacity),
                position(overview, injector.at()).append(DOT).append(stored),
                position(overview, injector.at())));
    }

    /** "x y z", and the dimension when it is not the network's home. */
    public static MutableComponent position(NetworkOverview overview, GlobalPos at) {
        MutableComponent text = Component.literal(Numbers.place(at.pos().getX(), at.pos().getY(), at.pos().getZ()));
        if (!at.dimension().equals(overview.home())) {
            text.append(DOT).append(at.dimension().location().getPath());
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
        return DyeColor.byId(Math.floorMod(channel, 16)).getTextureDiffuseColor() & 0xFFFFFF;
    }
}
