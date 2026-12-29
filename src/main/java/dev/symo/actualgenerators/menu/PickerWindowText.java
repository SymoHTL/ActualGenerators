package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Every line of text the network picker draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. The screen draws none of its own: a network's
 * name and the number of pads at the other end of its row were two strings with nothing between
 * them, and a name of any length ran under the number.
 */
public final class PickerWindowText {
    /** Clear pixels kept between a row's name and its owner. */
    public static final int GAP = 6;
    private static final String DOT = " \u00b7 ";

    private PickerWindowText() {
    }

    /** A network's row: its name and, at the other end of that line, whose it is, in boxes that do not meet; what is on it under them. */
    public record Row(Line name, @Nullable Line owner, Line count) {
        public List<Line> lines() {
            return owner == null ? List.of(name, count) : List.of(name, owner, count);
        }
    }

    public static Line title(Component title) {
        return PadWindowText.line(NetworkPickerMenu.TITLE, Tone.TEXT, title);
    }

    /** A button's word, centred on it. */
    public static Line button(MachineLayout.Box button, String key) {
        return PadWindowText.onButton(button, Tone.LIGHT, Component.translatable(key));
    }

    /** Who else may use the network, for a player who cannot change it. */
    public static Line shared(Sharing sharing) {
        return PadWindowText.line(NetworkPickerMenu.SHARED_LINE, Tone.MUTED, Component.translatable(sharing.key()));
    }

    /** The network the block is on, past its colour. */
    public static Line current(String name) {
        MachineLayout.Box box = NetworkPickerMenu.CURRENT;
        return PadWindowText.named(PadWindowText.part(box, "text", 11, 0, box.width() - 11, box.height()), Tone.TEXT, name, shown -> shown);
    }

    /** In that place while the block is on none: the fact, and under it what to do; the list says that itself while there is nothing in it. */
    public static List<Line> unlinked(boolean any) {
        List<Line> lines = new ArrayList<>();
        for (int line = 0; line < (any ? 3 : 1); line++) {
            lines.add(PadWindowText.line(NetworkPickerMenu.unlinkedLine(line), line == 0 ? Tone.TEXT : Tone.MUTED,
                    Component.translatable("gui.actualgenerators.picker.unlinked." + line)));
        }
        return lines;
    }

    /** What the list says in its first row while there is nothing in it: the fact, and what to do. */
    public static List<Line> empty() {
        return List.of(said(0, 1, "gui.actualgenerators.picker.empty"), said(0, 12, "gui.actualgenerators.picker.empty.hint"));
    }

    private static Line said(int row, int down, String key) {
        MachineLayout.Box box = NetworkPickerMenu.row(row);
        return PadWindowText.line(PadWindowText.part(box, "text " + down, 3, down, box.width() - 6, 8), Tone.MUTED, Component.translatable(key));
    }

    /** What the search box says until something is typed in it. */
    public static Line search() {
        return hint(NetworkPickerMenu.SEARCH_FIELD, "gui.actualgenerators.picker.search");
    }

    /** What the invite box says until a name is typed in it. */
    public static Line inviteName() {
        return hint(NetworkPickerMenu.INVITE_FIELD, "gui.actualgenerators.picker.invite.name");
    }

    private static Line hint(MachineLayout.Box field, String key) {
        return PadWindowText.line(field.grow(-3), Tone.HINT, Component.translatable(key));
    }

    /** What the list says while a search leaves nothing in it, in its first row under the search box. */
    public static Line nothingFound() {
        return said(1, 7, "gui.actualgenerators.picker.search.none");
    }

    /** The whole of what a row counts, for its tooltip: nothing of it is ever cut there. */
    public static Component counts(int pads, int injectors) {
        return Component.translatable(Counted.key("gui.actualgenerators.picker.pads", pads), PadWindowText.count(pads)).append(DOT)
                .append(Component.translatable(Counted.key("gui.actualgenerators.picker.injectors", injectors), PadWindowText.count(injectors)));
    }

    /** What is on a network, as long as there is room for: written out, with the longer word short, as two bare numbers. */
    public static Component[] countForms(int pads, int injectors) {
        return new Component[] {counts(pads, injectors), Component.translatable(Counted.key("gui.actualgenerators.picker.row", pads),
                PadWindowText.count(pads), PadWindowText.count(injectors)),
                Component.literal(PadWindowText.compact(pads) + DOT + PadWindowText.compact(injectors))};
    }

    /**
     * A row's lines. The name comes first: whose the network is stands at the end of its line in what room the name
     * leaves, and not at all where that is too little to say anything; the tooltip has both whole. The split is made with
     * the widths of the font that draws, so the two boxes never meet.
     */
    public static Row row(int index, LinkNetworkManager.Summary summary, ToIntFunction<Component> width) {
        MachineLayout.Box first = NetworkPickerMenu.rowLine(index, summary, 0);
        String owner = summary.access().ownerName();
        Component whose = owner.isEmpty() ? Component.translatable("gui.actualgenerators.picker.owner.none") : Component.literal(owner);
        int room = first.width() - GAP - Math.min(first.width(), width.applyAsInt(Component.literal(summary.name())));
        int ownerWidth = Math.min(room, width.applyAsInt(whose));
        boolean said = ownerWidth >= (owner.isEmpty() ? width.applyAsInt(whose) : Math.min(MIN_OWNER, width.applyAsInt(whose)));
        MachineLayout.Box name = PadWindowText.part(first, "name", 0, 0, said ? first.width() - ownerWidth - GAP : first.width(), first.height());
        MachineLayout.Box end = PadWindowText.part(first, "owner", first.width() - ownerWidth, 0, ownerWidth, first.height());
        return new Row(PadWindowText.named(name, Tone.LIGHT, summary.name(), shown -> shown),
                !said ? null : owner.isEmpty() ? PadWindowText.line(end, Tone.SOFT, whose) : PadWindowText.named(end, Tone.SOFT, owner, shown -> shown),
                PadWindowText.line(NetworkPickerMenu.rowLine(index, summary, 1), Tone.SOFT, summary.pads() + summary.injectors() == 0
                        ? new Component[] {Component.translatable("gui.actualgenerators.picker.row.empty")} : countForms(summary.pads(), summary.injectors())));
    }

    /** What an owner's name is said in at the least: a few letters and the cut mark. */
    public static final int MIN_OWNER = 30;

    /** Why a network's row has no bin; null where it has one, and for one that is nobody's and not the viewer's to run. */
    public static @Nullable Component whyNoBin(LinkNetworkManager.Summary summary) {
        if (NetworkPickerMenu.canDelete(summary) || !summary.access().mine() && summary.access().ownerName().isEmpty()) {
            return null;
        }
        return Component.translatable("gui.actualgenerators.picker.delete." + (summary.access().mine() ? "in_use" : "not_yours"));
    }

    /** Whose the network is; the name is what is cut. */
    public static Line owner(String ownerName) {
        MachineLayout.Box box = NetworkPickerMenu.OWNER_LINE;
        MachineLayout.Box text = new MachineLayout.Box(box.name() + " text", box.x(), box.y() + 2, box.width(), 8);
        return PadWindowText.named(text, Tone.MUTED, ownerName,
                name -> Component.translatable("gui.actualgenerators.picker.owner", name));
    }

    /** Over the invited, or that there are none. */
    public static Line members(boolean owns, boolean any) {
        return PadWindowText.line(NetworkPickerMenu.membersLine(owns), Tone.MUTED,
                Component.translatable("gui.actualgenerators.picker.members" + (any ? "" : ".none")));
    }

    /** An invited player's name on their row. */
    public static Line member(int index, boolean owns, String name) {
        MachineLayout.Box row = NetworkPickerMenu.memberRow(index, owns);
        MachineLayout.Box text = new MachineLayout.Box(row.name() + " name", row.x() + 3, row.y() + 3, row.width() - 5, 8);
        return PadWindowText.named(text, Tone.LIGHT, name, shown -> shown);
    }
}
