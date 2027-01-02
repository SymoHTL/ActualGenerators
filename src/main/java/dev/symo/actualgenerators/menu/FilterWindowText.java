package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
    private static final String DOT = " \u00b7 ";

    private FilterWindowText() {
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    // ------------------------------------------------------------------ the list page

    /** The filter's own name; an anvil makes it as long as a player likes. */
    public static Line title(String name) {
        return PadWindowText.named(FilterMenu.TITLE, Tone.TEXT, name, shown -> shown);
    }

    /** What a list with nothing in it says. */
    public static Line empty() {
        return PadWindowText.aligned(FilterMenu.EMPTY_LINE, Align.CENTRE, 0, Tone.MUTED, tr("empty"));
    }

    /** What a row stands for: a thing's name or a tag, cut at the button that removes it. */
    public static Line rowLabel(int row, Component label) {
        return PadWindowText.cut(FilterMenu.rowLabel(row), Tone.PLAIN, label);
    }

    /** Whether it lets through or stops, at the front of a row's second line. */
    public static Line rowMode(int row, FilterContents.Entry entry) {
        return PadWindowText.line(PadWindowText.part(FilterMenu.rowMarks(row), "mode", 0, 0, 30, 8), entry.blacklist() ? Tone.WARN : Tone.ON,
                mode(entry));
    }

    /** Where a row has the arrow for one of the three things its entry counts for; null for one it does not. */
    public static @Nullable MachineLayout.Box rowArrow(int row, FilterContents.Entry entry, PadAction action) {
        return !entry.on(action) ? null : PadWindowText.part(FilterMenu.rowMarks(row), "arrow " + action, 31 + 8 * action.ordinal(), 1, 7, 5);
    }

    /** What else the entry says, as short as it goes; where not all of it fits, the first and how many more there are. */
    public static Line rowTerms(int row, FilterContents.Entry entry) {
        List<Component> said = said(entry, true);
        MutableComponent all = Component.empty();
        for (Component each : said) {
            all.append(all.getSiblings().isEmpty() ? "" : DOT).append(each);
        }
        MachineLayout.Box marks = FilterMenu.rowMarks(row);
        MachineLayout.Box box = PadWindowText.part(marks, "terms", 58, 0, marks.width() - 58, 8);
        Component many = Component.literal("+" + Numbers.grouped(said.size()));
        return said.size() < 2 ? PadWindowText.line(box, Tone.QUIET, all, many)
                : PadWindowText.line(box, Tone.QUIET, all, said.getFirst().copy().append(" +" + Numbers.grouped(said.size() - 1)), many);
    }

    /** The conditions of an open entry, a line each, under More. */
    public static List<Line> said(FilterContents.Entry entry) {
        List<Line> lines = new ArrayList<>();
        for (Component each : said(entry, false)) {
            if (lines.size() < FilterMenu.SAID_ROWS) {
                lines.add(PadWindowText.cut(FilterMenu.said(lines.size()), Tone.MUTED, each));
            }
        }
        return lines;
    }

    /** What an entry says, each as short as it can be said. {@code numbers}: its Amount too; its Keep stands in the corner of its picture. */
    private static List<Component> said(FilterContents.Entry entry, boolean numbers) {
        FilterTerms terms = entry.terms();
        List<Component> said = new ArrayList<>();
        if (numbers && terms.amount() > 0 && entry.saysAmount()) {
            said.add(tr("row.amount", PadWindowText.compact(terms.amount())));
        }
        if (!terms.slots().isAll() && entry.saysSlots()) {
            said.add(tr("row.slots", terms.slots().text()));
        }
        if (!terms.mod().isEmpty()) {
            said.add(Component.literal(FilterThings.modName(terms.mod())));
        }
        if (!terms.name().isBlank() && entry.kind() != FilterContents.Kind.NAME) {
            said.add(Component.literal("\"" + terms.name().text() + "\""));
        }
        if (terms.enchanted() != FilterTerms.Enchanted.ANY) {
            said.add(tr("row.enchanted." + terms.enchanted().getSerializedName()));
        }
        if (terms.asksForWear()) {
            said.add(tr("row.durability", Numbers.sent(terms.from()), Numbers.sent(terms.to())));
        }
        return said;
    }

    /** In, Out or Push: the words the pad's own window has on its three buttons. */
    private static MutableComponent word(PadAction action) {
        return Component.translatable("gui.actualgenerators.link.button." + switch (action) {
            case IN -> "in";
            case OUT -> "out";
            case PUSH -> "push";
        });
    }

    private static MutableComponent mode(FilterContents.Entry entry) {
        return tr(entry.blacklist() ? "mode.block" : "mode.allow");
    }

    /** A row's second line in one sentence, for the tooltip over it: "Allow, for In, Push". */
    public static Component counts(FilterContents.Entry entry) {
        MutableComponent on = Component.empty();
        boolean any = false;
        for (PadAction action : PadAction.values()) {
            if (entry.on(action)) {
                on.append(any ? ", " : "").append(word(action));
                any = true;
            }
        }
        return any ? tr("marks", mode(entry), on) : tr("marks.none");
    }

    // ------------------------------------------------------------------ with no entry open

    /** On the key in the header, which closes the open entry for the ways to add one, and over those. */
    public static Line add() {
        return PadWindowText.onButton(FilterMenu.ADD_BUTTON, Tone.LIGHT, tr("add"));
    }

    public static Line addTitle() {
        return PadWindowText.line(FilterMenu.ADD_TITLE, Tone.MUTED, tr("add"));
    }

    /** One of the ways to add an entry, its picture before its word. */
    public static Line addWord(FilterMenu.Way way) {
        MachineLayout.Box button = addButton(way);
        return PadWindowText.line(PadWindowText.part(button, "word", 26, 7, button.width() - 29, 8), Tone.LIGHT, tr("add." + key(way)));
    }

    /** What is added by it, for its tooltip. */
    public static Component addTip(FilterMenu.Way way) {
        return tr("add." + key(way) + ".tip");
    }

    private static String key(FilterMenu.Way way) {
        return way.name().toLowerCase(Locale.ROOT);
    }

    public static MachineLayout.Box addButton(FilterMenu.Way way) {
        return switch (way) {
            case ITEM -> FilterMenu.ADD_ITEM_BUTTON;
            case TAG -> FilterMenu.ADD_TAG_BUTTON;
            case MOD -> FilterMenu.ADD_MOD_BUTTON;
            case NAME -> FilterMenu.ADD_NAME_BUTTON;
            case MOB -> FilterMenu.ADD_MOB_BUTTON;
        };
    }

    /** Where the picture on one of them stands. */
    public static MachineLayout.Box addPicture(FilterMenu.Way way) {
        return PadWindowText.part(addButton(way), "picture", 4, 1, 20, 20);
    }

    /** Where they stood, once the list holds no more. */
    public static Line full() {
        return PadWindowText.line(FilterMenu.FULL_LINE, Tone.TEXT, tr("full", Numbers.sent(FilterContents.MAX_ENTRIES)));
    }

    /** Under them, while there is a row to click. */
    public static List<Line> editHint() {
        return List.of(PadWindowText.line(FilterMenu.hint(0, false), Tone.MUTED, tr("edit")),
                PadWindowText.line(FilterMenu.hint(1, false), Tone.MUTED, tr("edit.more")));
    }

    // ------------------------------------------------------------------ the open entry

    public static Line entryTitle(FilterMenu.Way way) {
        return PadWindowText.line(FilterMenu.ENTRY_TITLE, Tone.MUTED, tr("entry." + key(way)));
    }

    /**
     * Under the picture slot while nothing stands there yet: what to do with it, or that something else does.
     *
     * @param viewer whether there is a list of everything beside the window to drag from
     */
    public static List<Line> newEntry(FilterMenu.Way way, boolean viewer) {
        String key = "entry.new." + key(way);
        if (!viewer && way == FilterMenu.Way.ITEM) {
            return List.of(PadWindowText.line(FilterMenu.hint(0, true), Tone.TEXT, tr(key)),
                    PadWindowText.line(FilterMenu.hint(1, true), Tone.TEXT, tr(key + ".two.alone")));
        }
        return List.of(PadWindowText.line(FilterMenu.hint(0, true), Tone.TEXT, tr(key)),
                PadWindowText.line(FilterMenu.hint(1, true), Tone.TEXT, tr(key + ".two")),
                PadWindowText.line(FilterMenu.hint(2, true), Tone.TEXT, tr(key + ".three")));
    }

    /** Beside the picture: what the entry stands for. */
    public static Line entryName(Component label) {
        return PadWindowText.cut(FilterMenu.ENTRY_NAME, Tone.TEXT, label);
    }

    /** In the name's place, when nothing in the game could match what the entry asks for. */
    public static Line entryNothing() {
        return PadWindowText.line(FilterMenu.ENTRY_NAME, Tone.BAD, tr("entry.nothing"));
    }

    public static Line written() {
        return PadWindowText.onButton(FilterMenu.ENTRY_WRITTEN_BUTTON, Tone.LIGHT, tr("entry.written"));
    }

    public static Line match() {
        return PadWindowText.onButton(FilterMenu.ENTRY_MATCH_BUTTON, Tone.LIGHT, tr("entry.match"));
    }

    /** The word on one of the three buttons that say what an entry counts for, after its arrow. */
    public static Line counts(PadAction action) {
        MachineLayout.Box button = button(action);
        return PadWindowText.aligned(PadWindowText.part(button, "text", 2, 3, button.width() - 4, 8), Align.CENTRE, ARROW, Tone.LIGHT, word(action));
    }

    /** Before the word on such a button. */
    private static final int ARROW = 9;

    public static MachineLayout.Box button(PadAction action) {
        return switch (action) {
            case IN -> FilterMenu.ENTRY_RECEIVE_BUTTON;
            case OUT -> FilterMenu.ENTRY_SEND_BUTTON;
            case PUSH -> FilterMenu.ENTRY_PUSH_BUTTON;
        };
    }

    /** What one of the three buttons does right now, for its tooltip. */
    public static Component explained(PadAction action, boolean on) {
        return tr(switch (action) {
            case IN -> on ? "receive.on" : "receive.off";
            case OUT -> on ? "send.on" : "send.off";
            case PUSH -> on ? "push.on" : "push.off";
        });
    }

    public static Line mode(boolean block) {
        return PadWindowText.onButton(FilterMenu.ENTRY_MODE_BUTTON, Tone.LIGHT, tr(block ? "mode.block" : "mode.allow"));
    }

    /** The tag, the mod or the name an entry stands for, with a pencil behind it: another can be picked. */
    public static Line key(FilterContents.Entry entry) {
        MachineLayout.Box box = FilterMenu.ENTRY_KEY_BUTTON;
        return PadWindowText.cut(PadWindowText.part(box, "text", 4, 3, box.width() - 16, 8), Tone.NAME, keyWhole(entry));
    }

    /** The same however long it is, for the tooltip. */
    public static Component keyWhole(FilterContents.Entry entry) {
        return Component.literal(entry.tag().map(tag -> "#" + tag).or(() -> entry.mod().map(FilterThings::modName)).orElse(entry.terms().name().text()));
    }

    /** Where the pencil stands on that, and on the data's button. */
    public static MachineLayout.Box pencil(MachineLayout.Box button) {
        return PadWindowText.part(button, "pencil", button.width() - 11, 3, 7, 7);
    }

    public static Line data(boolean any) {
        MachineLayout.Box box = FilterMenu.ENTRY_DATA_BUTTON;
        return PadWindowText.line(PadWindowText.part(box, "text", 4, 3, box.width() - 16, 8), any ? Tone.NAME : Tone.DIM,
                tr(any ? "entry.data" : "entry.data.none"));
    }

    public static Line more() {
        return PadWindowText.onButton(FilterMenu.ENTRY_MORE_BUTTON, Tone.LIGHT, tr("entry.more"));
    }

    public static Line remove() {
        return PadWindowText.onButton(FilterMenu.ENTRY_REMOVE_BUTTON, Tone.LIGHT, tr("remove.short"));
    }

    // ------------------------------------------------------------------ in the list's place

    public static Line apply() {
        return PadWindowText.onButton(FilterMenu.DATA_APPLY_BUTTON, Tone.LIGHT, tr("entry.data.apply"));
    }

    /** What came of the last Apply: "Applied", or what the parser said. */
    public static Line dataStatus(Component status, boolean bad) {
        return PadWindowText.cut(FilterMenu.DATA_STATUS, bad ? Tone.BAD : Tone.TEXT, status);
    }

    public static Line moreTitle() {
        return PadWindowText.line(FilterMenu.TERMS_TITLE, Tone.MUTED, tr("entry.terms"));
    }

    /**
     * With no tag to list: the picture has none, or there is no picture yet and the two ways to name a tag are said,
     * over two rows.
     */
    public static List<Line> noTags(boolean pictureless) {
        if (!pictureless) {
            return List.of(said(0, "entry.tags.none"));
        }
        return List.of(said(0, "entry.tags.none.empty"), said(1, "entry.tags.none.empty.more"));
    }

    private static Line said(int row, String key) {
        MachineLayout.Box box = FilterMenu.pickRow(row);
        return PadWindowText.line(PadWindowText.part(box, "text", 2, 2, box.width() - 4, 8), Tone.MUTED, tr(key));
    }

    /** One tag on its row; an id is as long as its mod made it. */
    public static Line tag(int row, String tag) {
        return onRow(row, Tone.PLAIN, "#" + tag);
    }

    /** One mod on its row, by the name it gives itself. */
    public static Line mod(int row, String name) {
        return onRow(row, Tone.PLAIN, name);
    }

    /** One mob on its row, after its egg. */
    public static Line mob(int row, String name) {
        MachineLayout.Box box = FilterMenu.mobRow(row);
        return PadWindowText.named(PadWindowText.part(box, "text", 21, 4, box.width() - 24, 8), Tone.PLAIN, name, shown -> shown);
    }

    /** Where the egg stands on that, or the sign of a mob that has none. */
    public static MachineLayout.Box mobPicture(int row) {
        return PadWindowText.part(FilterMenu.mobRow(row), "picture", 1, 0, 16, 16);
    }

    /** With no mob of the typed name. */
    public static Line noMobs() {
        return said(0, "entry.mobs.none");
    }

    /** One thing a name fits: to look at, not to click, so it has no box around it. */
    public static Line found(int row, String name) {
        return onRow(row, Tone.TEXT, name);
    }

    private static Line onRow(int row, Tone tone, String text) {
        MachineLayout.Box box = FilterMenu.pickRow(row);
        return PadWindowText.named(PadWindowText.part(box, "text", 3, 2, box.width() - 6, 8), tone, text, shown -> shown);
    }

    /** With no mod of the typed name. */
    public static Line noMods() {
        return said(0, "entry.mods.none");
    }

    /** Before a name is typed: the three ways to write one, a row each. */
    public static List<Line> namesExplained() {
        return List.of(said(0, "entry.name.part"), said(1, "entry.name.star"), said(2, "entry.name.either"));
    }

    /**
     * With nothing the name fits. {@code written}: it may still be on an item. {@code elsewhere}: the server reads
     * names in a language of its own, so this side cannot say that nothing fits.
     */
    public static List<Line> nothingFound(boolean written, boolean elsewhere) {
        if (written || elsewhere) {
            String key = written ? "entry.name.written" : "entry.name.elsewhere";
            return List.of(said(0, key), said(1, key + ".more"));
        }
        return List.of(said(0, "entry.nothing"));
    }

    // ------------------------------------------------------------------ the numbers and further conditions

    public static Line caption(FilterTermsLayout.Placed placed) {
        return PadWindowText.line(placed.caption(), Tone.TEXT, tr("term." + placed.term().key()));
    }

    /** What stands in a box nothing is typed into: whose word counts then. */
    public static Line hint(FilterTermsLayout.Placed placed) {
        MachineLayout.Box box = placed.control();
        return PadWindowText.line(PadWindowText.part(box, "text", 3, 3, box.width() - 6, 8), Tone.HINT, tr(switch (placed.term()) {
            case KEEP, AMOUNT -> "term.hint.pad";
            case SLOTS -> "term.hint.slots";
            case MOD, NAME, ENCHANTED -> "term.hint.any";
            case FROM -> "term.hint.from";
            case TO -> "term.hint.to";
        }));
    }

    public static Line enchanted(MachineLayout.Box button, FilterTerms.Enchanted state) {
        return PadWindowText.onButton(button, Tone.LIGHT, tr("term.enchanted." + state.getSerializedName()));
    }

    /** What a number or a condition does, for the tooltip over it: a line, and a second where there is more to say. */
    public static List<Component> explained(FilterTermsLayout.Term term) {
        String key = "term." + term.key() + ".tip";
        return switch (term) {
            case KEEP, SLOTS, NAME -> List.of(tr(key), tr(key + ".more").withStyle(ChatFormatting.GRAY));
            case FROM, TO -> List.of(tr("term.from.tip"));
            case AMOUNT, MOD, ENCHANTED -> List.of(tr(key));
        };
    }

    /** What an entry says beyond its name, a line each, for the tooltip of its row. */
    public static List<Component> termsOf(FilterContents.Entry entry) {
        FilterTerms terms = entry.terms();
        List<Component> lines = new ArrayList<>();
        if (!terms.mod().isEmpty()) {
            lines.add(tr("says.mod", FilterThings.modName(terms.mod())));
        }
        if (!terms.name().isBlank() && entry.kind() != FilterContents.Kind.NAME) {
            lines.add(tr("says.name", terms.name().text()));
        }
        if (terms.written() && !terms.name().isBlank()) {
            lines.add(tr("says.written"));
        }
        if (terms.enchanted() != FilterTerms.Enchanted.ANY) {
            lines.add(tr("says.enchanted." + terms.enchanted().getSerializedName()));
        }
        if (terms.asksForWear()) {
            lines.add(tr("says.durability", Numbers.sent(terms.from()), Numbers.sent(terms.to())));
        }
        if (!terms.slots().isAll() && entry.saysSlots()) {
            lines.add(tr("says.slots", terms.slots().text()));
        }
        if (terms.keep() > 0 && entry.saysKeep()) {
            lines.add(tr("says.keep", Numbers.sent(terms.keep())));
        }
        if (terms.amount() > 0 && entry.saysAmount()) {
            lines.add(tr("says.amount", Numbers.sent(terms.amount())));
        }
        return lines;
    }

    /** Every line whose words are ours, in every state it has: each has to fit its box whole. */
    public static List<Line> fixed() {
        List<Line> lines = new ArrayList<>(List.of(add(), addTitle(), full(), empty(), moreTitle(), entryNothing(), written(), more(),
                noMods(), noMobs(), match(), mode(false), mode(true), apply(), data(true), data(false), remove()));
        for (FilterMenu.Way way : FilterMenu.Way.values()) {
            lines.add(entryTitle(way));
            lines.add(addWord(way));
            lines.addAll(newEntry(way, true));
            lines.addAll(newEntry(way, false));
        }
        lines.addAll(editHint());
        for (PadAction action : PadAction.values()) {
            lines.add(counts(action));
        }
        lines.addAll(namesExplained());
        lines.addAll(nothingFound(false, false));
        lines.addAll(nothingFound(true, false));
        lines.addAll(nothingFound(false, true));
        lines.addAll(noTags(true));
        lines.addAll(noTags(false));
        FilterContents.Entry entry = FilterContents.Entry.ofMod("minecraft");
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            lines.add(rowMode(row, entry));
            lines.add(rowMode(row, entry.withBlacklist(true)));
        }
        return lines;
    }
}
