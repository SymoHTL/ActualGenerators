package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Every line of text the filter's window draws, each with the box it may draw in, the way
 * {@link PadWindowText} has the pad window's. The screen draws none of its own. Until
 * 2026-12-17 it did, and three of its texts left their place with nothing to see it: the hint
 * of an empty tag page ran 150 pixels past the window, an entry's name ran out of it when the
 * thing had a long one, and a filter renamed on an anvil wrote its name across the bay.
 *
 * <p>A line whose words are ours is held to fitting its box; one that carries a name, a tag or
 * a parser's error is cut at the box and the tooltip has it whole.
 * {@code PadWindowTests.everyLineOfTheFilterWindowFits} measures them all.
 */
public final class FilterWindowText {
    private static final String KEY = "gui.actualgenerators.filter.";

    private FilterWindowText() {
    }

    private static Component tr(String key) {
        return Component.translatable(KEY + key);
    }

    // ------------------------------------------------------------------ the list page

    /** The filter's own name; an anvil makes it as long as a player likes. */
    public static Line title(String name) {
        return PadWindowText.named(FilterMenu.TITLE, Tone.TEXT, name, shown -> shown);
    }

    public static Line inventory(Component label) {
        return PadWindowText.line(FilterMenu.INVENTORY_LABEL, Tone.TEXT, label);
    }

    public static Line add() {
        return PadWindowText.onButton(FilterMenu.ADD_BUTTON, Tone.LIGHT, tr("add"));
    }

    public static Line addItem() {
        return PadWindowText.onButton(FilterMenu.ADD_ITEM_BUTTON, Tone.LIGHT, tr("add.item"));
    }

    public static Line addTag() {
        return PadWindowText.onButton(FilterMenu.ADD_TAG_BUTTON, Tone.LIGHT, tr("add.tag"));
    }

    /** What a list with nothing in it says, across its first row. */
    public static Line empty() {
        return PadWindowText.line(FilterMenu.EMPTY_LINE, Tone.MUTED, tr("empty"));
    }

    /** What a row stands for: a thing's name or a tag, cut at the marks beside it. */
    public static Line rowLabel(int row, Component label) {
        return PadWindowText.cut(FilterMenu.rowLabel(row), Tone.TEXT, label);
    }

    /** A row's three marks, each in its own part of the marks' box: IN, OUT, and A or B. */
    public static List<Line> rowMarks(int row, boolean receive, boolean send, boolean block) {
        MachineLayout.Box marks = FilterMenu.rowMarks(row);
        return List.of(
                PadWindowText.line(PadWindowText.part(marks, "in", 0, 0, 12, 9), receive ? Tone.ON : Tone.MUTED,
                        tr("receive.short")),
                PadWindowText.line(PadWindowText.part(marks, "out", 14, 0, 18, 9), send ? Tone.ON : Tone.MUTED,
                        tr("send.short")),
                PadWindowText.line(PadWindowText.part(marks, "mode", 34, 0, 14, 9), block ? Tone.WARN : Tone.ON,
                        tr(block ? "mode.block.short" : "mode.allow.short")));
    }

    public static Line rowRemove(int row) {
        return PadWindowText.onButton(FilterMenu.rowRemove(row), Tone.LIGHT, Component.literal("×"));
    }

    // ------------------------------------------------------------------ the entry pages

    public static Line entryTitle(boolean tag) {
        return PadWindowText.line(FilterMenu.ENTRY_TITLE, Tone.TEXT, tr(tag ? "entry.tag" : "entry.item"));
    }

    /** Beside the picture slot while it is empty. */
    public static Line entrySlotEmpty() {
        return PadWindowText.line(FilterMenu.ENTRY_NAME, Tone.MUTED, tr("entry.slot.empty"));
    }

    /** Beside the picture: what the entry stands for. */
    public static Line entryName(Component label) {
        return PadWindowText.cut(FilterMenu.ENTRY_NAME, Tone.TEXT, label);
    }

    public static Line match(boolean match) {
        return PadWindowText.onButton(FilterMenu.ENTRY_MATCH_BUTTON, Tone.LIGHT, tr(match ? "entry.match" : "entry.ignore"));
    }

    public static Line receive() {
        return PadWindowText.onButton(FilterMenu.ENTRY_RECEIVE_BUTTON, Tone.LIGHT, tr("receive.short"));
    }

    public static Line send() {
        return PadWindowText.onButton(FilterMenu.ENTRY_SEND_BUTTON, Tone.LIGHT, tr("send.short"));
    }

    public static Line mode(boolean block) {
        return PadWindowText.onButton(FilterMenu.ENTRY_MODE_BUTTON, Tone.LIGHT, tr(block ? "mode.block" : "mode.allow"));
    }

    public static Line apply() {
        return PadWindowText.onButton(FilterMenu.ENTRY_APPLY_BUTTON, Tone.LIGHT, tr("entry.data.apply"));
    }

    /** What came of the last Apply: "Applied", or what the parser said. */
    public static Line dataStatus(Component status, boolean bad) {
        return PadWindowText.cut(FilterMenu.ENTRY_DATA_STATUS, bad ? Tone.BAD : Tone.TEXT, status);
    }

    public static Line back() {
        return PadWindowText.onButton(FilterMenu.ENTRY_BACK_BUTTON, Tone.LIGHT, tr("entry.back"));
    }

    public static Line remove() {
        return PadWindowText.onButton(FilterMenu.ENTRY_REMOVE_BUTTON, Tone.LIGHT, tr("remove.short"));
    }

    /**
     * The tag page with no tag to list: the picture has none, or there is no picture yet and
     * the page says the two ways to name a tag, over two rows.
     */
    public static List<Line> noTags(boolean pictureless) {
        if (!pictureless) {
            return List.of(PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr("entry.tags.none")));
        }
        return List.of(
                PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr("entry.tags.none.empty")),
                PadWindowText.line(FilterMenu.entryRow(1), Tone.MUTED, tr("entry.tags.none.empty.more")));
    }

    /** One of the picture's tags on its row; an id is as long as its mod made it. */
    public static Line tag(int row, String tag) {
        MachineLayout.Box box = FilterMenu.entryRow(row);
        return PadWindowText.named(PadWindowText.part(box, "text", 3, 1, box.width() - 6, 8), Tone.PLAIN, "#" + tag,
                shown -> shown);
    }

    /** Every line whose words are ours, in every state it has: each has to fit its box whole. */
    public static List<Line> fixed() {
        List<Line> lines = new ArrayList<>(List.of(add(), addItem(), addTag(), empty(), entryTitle(false), entryTitle(true),
                entrySlotEmpty(), match(true), match(false), receive(), send(), mode(false), mode(true), apply(), back(),
                remove()));
        lines.addAll(noTags(true));
        lines.addAll(noTags(false));
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            lines.add(rowRemove(row));
            for (int state = 0; state < 8; state++) {
                lines.addAll(rowMarks(row, (state & 1) != 0, (state & 2) != 0, (state & 4) != 0));
            }
        }
        return lines;
    }
}
