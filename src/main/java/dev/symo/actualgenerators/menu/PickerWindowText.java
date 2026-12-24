package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Every line of text the network picker draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. The screen draws none of its own: a network's
 * name and its counts were two strings set at the two ends of one row with nothing between
 * them, and a name of any length ran under "68 pads \u00b7 1 inj" (Symo, 2026-12-17: "in the
 * network screen the names overlap with the amount of pads").
 */
public final class PickerWindowText {
    /** Clear pixels kept between a row's name and its counts. */
    public static final int GAP = 6;
    /** Where a row's text starts: past the colour swatch. */
    private static final int ROW_LEAD = 15;
    private static final int ROW_TAIL = 4;
    private static final String DOT = " \u00b7 ";

    private PickerWindowText() {
    }

    /** A network's row: the name on the left, its counts on the right, in boxes that do not meet. */
    public record Row(Line name, Line count) {
    }

    public static Line title(Component title) {
        return PadWindowText.line(NetworkPickerMenu.TITLE, Tone.TEXT, title);
    }

    /** A button's word, centred on it. */
    public static Line button(MachineLayout.Box button, String key) {
        return PadWindowText.onButton(button, Tone.LIGHT, Component.translatable(key));
    }

    /** A word where a button would be, for a player it is not a button for. */
    public static Line word(MachineLayout.Box button, String key) {
        return PadWindowText.onButton(button, Tone.MUTED, Component.translatable(key));
    }

    /** What the list says while there is nothing in it: the fact in the first row, what to do in the second. */
    public static List<Line> empty() {
        return List.of(
                PadWindowText.line(NetworkPickerMenu.row(0, false).grow(-2), Tone.MUTED,
                        Component.translatable("gui.actualgenerators.picker.empty")),
                PadWindowText.line(NetworkPickerMenu.row(1, false).grow(-2), Tone.MUTED,
                        Component.translatable("gui.actualgenerators.picker.empty.hint")));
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
        return PadWindowText.line(field.grow(-3), Tone.MUTED, Component.translatable(key));
    }

    /** What the list says while a search leaves nothing in it, in its first row under the search box. */
    public static Line nothingFound() {
        return PadWindowText.line(NetworkPickerMenu.row(1, false).grow(-2), Tone.MUTED,
                Component.translatable("gui.actualgenerators.picker.search.none"));
    }

    /** The whole of what a row counts, for its tooltip: nothing of it is ever cut there. */
    public static Component counts(int pads, int injectors) {
        return Component.translatable(Counted.key("gui.actualgenerators.picker.row", pads),
                PadWindowText.count(pads), PadWindowText.count(injectors));
    }

    /**
     * A row's two lines. The name comes first: the counts are written out ("68 pads \u00b7 1 inj")
     * only while the whole name fits beside them, and as two bare numbers ("68 \u00b7 1")
     * otherwise; a name too long even for that is cut, and the tooltip has it whole. The split
     * is made with the widths of the font that draws, so the two boxes never meet whatever the
     * language's "pads" is.
     */
    public static Row row(int index, boolean crossed, String name, int pads, int injectors, ToIntFunction<Component> width) {
        MachineLayout.Box row = NetworkPickerMenu.row(index, crossed);
        int x = row.x() + ROW_LEAD;
        int y = row.y() + 3;
        int room = row.width() - ROW_LEAD - ROW_TAIL;
        Component full = counts(pads, injectors);
        Component brief = Component.literal(PadWindowText.compact(pads) + DOT + PadWindowText.compact(injectors));
        int nameWidth = width.applyAsInt(Component.literal(name));
        boolean whole = nameWidth + GAP + width.applyAsInt(full) <= room;
        Component count = whole ? full : brief;
        // The bare numbers never take more than the row has past a first few letters of the name.
        int countWidth = whole ? width.applyAsInt(full) : Math.min(width.applyAsInt(brief), room - GAP - MIN_NAME);
        MachineLayout.Box countBox = new MachineLayout.Box("row " + index + " counts", x + room - countWidth, y, countWidth, 8);
        MachineLayout.Box nameBox = new MachineLayout.Box("row " + index + " name", x, y, room - countWidth - GAP, 8);
        return new Row(PadWindowText.named(nameBox, Tone.LIGHT, name, shown -> shown),
                PadWindowText.aligned(countBox, Align.RIGHT, 0, Tone.SOFT, count));
    }

    /** What a name keeps at the least: room for a letter or two and the cut mark. */
    public static final int MIN_NAME = 24;

    /** Whose the network is; the name is cut before the line reaches the button beside it. */
    public static Line owner(String ownerName) {
        MachineLayout.Box box = NetworkPickerMenu.OWNER_LINE;
        MachineLayout.Box text = new MachineLayout.Box(box.name() + " text", box.x() + 2, box.y() + 2, box.width() - 4, 8);
        return PadWindowText.named(text, Tone.MUTED, ownerName,
                name -> Component.translatable("gui.actualgenerators.picker.owner", name));
    }

    public static Line membersNone() {
        return PadWindowText.line(NetworkPickerMenu.memberRow(0).grow(-2), Tone.MUTED,
                Component.translatable("gui.actualgenerators.picker.members.none"));
    }

    /** An invited player's name on their row. */
    public static Line member(int index, String name) {
        MachineLayout.Box row = NetworkPickerMenu.memberRow(index);
        MachineLayout.Box text = new MachineLayout.Box(row.name() + " name", row.x() + 4, row.y() + 2, row.width() - 8, 8);
        return PadWindowText.named(text, Tone.LIGHT, name, shown -> shown);
    }
}
