package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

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

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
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

    public static Line addMod() {
        return PadWindowText.onButton(FilterMenu.ADD_MOD_BUTTON, Tone.LIGHT, tr("add.mod"));
    }

    public static Line addName() {
        return PadWindowText.onButton(FilterMenu.ADD_NAME_BUTTON, Tone.LIGHT, tr("add.name"));
    }

    /** Back to the window of the pad the Filter lies in. */
    public static Line toThePad() {
        return PadWindowText.onButton(FilterMenu.PAD_BUTTON, Tone.LIGHT, tr("pad"));
    }

    /** Where Add stood, once the list holds no more. */
    public static Line full() {
        return PadWindowText.line(FilterMenu.FULL_LINE, Tone.MUTED, tr("full", Numbers.sent(FilterContents.MAX_ENTRIES)));
    }

    /** What a list with nothing in it says, across its first row. */
    public static Line empty() {
        return PadWindowText.line(FilterMenu.EMPTY_LINE, Tone.MUTED, tr("empty"));
    }

    /** What a row stands for: a thing's name or a tag, cut at the button that removes it. */
    public static Line rowLabel(int row, Component label) {
        return PadWindowText.cut(FilterMenu.rowLabel(row), Tone.TEXT, label);
    }

    /** A row's second line, each word in its own part of the marks' box: Allow or Block, and what it counts for. */
    public static List<Line> rowMarks(int row, FilterContents.Entry entry) {
        MachineLayout.Box marks = FilterMenu.rowMarks(row);
        return List.of(
                PadWindowText.line(PadWindowText.part(marks, "mode", 0, 0, 32, 9), entry.blacklist() ? Tone.WARN : Tone.ON,
                        mode(entry)),
                mark(PadWindowText.part(marks, "in", 36, 0, 12, 9), entry, PadAction.IN),
                mark(PadWindowText.part(marks, "out", 50, 0, 18, 9), entry, PadAction.OUT),
                mark(PadWindowText.part(marks, "push", 70, 0, 28, 9), entry, PadAction.PUSH));
    }

    /** Green where the entry counts; grey and struck out where it does not, so the two are told apart without the green. */
    private static Line mark(MachineLayout.Box box, FilterContents.Entry entry, PadAction action) {
        return entry.on(action) ? PadWindowText.line(box, Tone.ON, word(action))
                : PadWindowText.line(box, Tone.MUTED, word(action).withStyle(ChatFormatting.STRIKETHROUGH));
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

    public static Line rowRemove(int row) {
        return PadWindowText.onButton(FilterMenu.rowRemove(row), Tone.LIGHT, Component.literal("×"));
    }

    // ------------------------------------------------------------------ the entry pages

    public static Line entryTitle(FilterContents.Kind kind) {
        return PadWindowText.line(FilterMenu.ENTRY_TITLE, Tone.TEXT, tr(switch (kind) {
            case TAG -> "entry.tag";
            case MOD -> "entry.mod";
            case NAME -> "entry.name";
            case EXACT, DAMAGED, ENCHANTED -> "entry.item";
        }));
    }

    public static Line moreTitle() {
        return PadWindowText.line(FilterMenu.ENTRY_TITLE, Tone.TEXT, tr("entry.terms"));
    }

    /** Beside the picture slot while it is empty. */
    public static Line entrySlotEmpty() {
        return PadWindowText.line(FilterMenu.ENTRY_NAME, Tone.MUTED, tr("entry.slot.empty"));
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

    /** The word on one of the three buttons that say what an entry counts for. */
    public static Line counts(PadAction action) {
        return PadWindowText.onButton(button(action), Tone.LIGHT, word(action));
    }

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

    public static Line more() {
        return PadWindowText.onButton(FilterMenu.ENTRY_MORE_BUTTON, Tone.LIGHT, tr("entry.more"));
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

    /** One tag on its row; an id is as long as its mod made it. */
    public static Line tag(int row, String tag) {
        return onRow(row, Tone.PLAIN, "#" + tag);
    }

    /** One mod on its row, by the name it gives itself. */
    public static Line mod(int row, String name) {
        return onRow(row, Tone.PLAIN, name);
    }

    /** One thing a name fits: to look at, not to click, so it has no box around it. */
    public static Line found(int row, String name) {
        return onRow(row, Tone.TEXT, name);
    }

    private static Line onRow(int row, Tone tone, String text) {
        MachineLayout.Box box = FilterMenu.entryRow(row);
        return PadWindowText.named(PadWindowText.part(box, "text", 3, 1, box.width() - 6, 8), tone, text, shown -> shown);
    }

    /** The mod page with no mod of the typed name. */
    public static Line noMods() {
        return PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr("entry.mods.none"));
    }

    /** The name page before anything is typed: the three ways to write a name, a row each. */
    public static List<Line> namesExplained() {
        return List.of(
                PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr("entry.name.part")),
                PadWindowText.line(FilterMenu.entryRow(1), Tone.MUTED, tr("entry.name.star")),
                PadWindowText.line(FilterMenu.entryRow(2), Tone.MUTED, tr("entry.name.either")));
    }

    /**
     * The name page with nothing the name fits. {@code written}: it may still be on an item. {@code elsewhere}: the
     * server reads names in a language of its own, so this side cannot say that nothing fits.
     */
    public static List<Line> nothingFound(boolean written, boolean elsewhere) {
        if (written || elsewhere) {
            String key = written ? "entry.name.written" : "entry.name.elsewhere";
            return List.of(PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr(key)),
                    PadWindowText.line(FilterMenu.entryRow(1), Tone.MUTED, tr(key + ".more")));
        }
        return List.of(PadWindowText.line(FilterMenu.entryRow(0), Tone.MUTED, tr("entry.nothing")));
    }

    // ------------------------------------------------------------------ the numbers and further conditions

    public static Line caption(FilterTermsLayout.Placed placed) {
        return PadWindowText.line(placed.caption(), Tone.TEXT, tr("term." + placed.term().key()));
    }

    /** What stands in a box nothing is typed into: whose word counts then. */
    public static Line hint(FilterTermsLayout.Placed placed) {
        MachineLayout.Box box = placed.control();
        return PadWindowText.line(PadWindowText.part(box, "text", 3, 2, box.width() - 6, 9), Tone.HINT, tr(switch (placed.term()) {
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
            case KEEP, SLOTS, NAME -> List.of(tr(key), tr(key + ".more").withStyle(ChatFormatting.DARK_GRAY));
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
        List<Line> lines = new ArrayList<>(List.of(add(), addItem(), addTag(), addMod(), addName(), full(), empty(), moreTitle(),
                entrySlotEmpty(), entryNothing(), written(), more(), noMods(), match(), mode(false), mode(true), apply(), back(),
                remove()));
        for (FilterContents.Kind kind : FilterContents.Kind.values()) {
            lines.add(entryTitle(kind));
        }
        for (PadAction action : PadAction.values()) {
            lines.add(counts(action));
        }
        lines.addAll(namesExplained());
        lines.addAll(nothingFound(false, false));
        lines.addAll(nothingFound(true, false));
        lines.addAll(nothingFound(false, true));
        lines.addAll(noTags(true));
        lines.addAll(noTags(false));
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            lines.add(rowRemove(row));
            FilterContents.Entry entry = FilterContents.Entry.ofMod("minecraft");
            lines.addAll(rowMarks(row, entry));
            lines.addAll(rowMarks(row, entry.withBlacklist(true).withDirections(false, false, false)));
        }
        return lines;
    }
}
