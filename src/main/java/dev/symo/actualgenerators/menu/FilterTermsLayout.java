package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/**
 * An entry's own numbers, which stand beside the list while the entry is open, and its further conditions, which are
 * opened with More: a row each.
 *
 * <p>Only what can mean something for the entry has a row: a Block entry keeps no stock, an entry for pushes alone
 * neither, a single item has no mod to narrow down, a fluid has no slots and wears nothing out. The rows close up, so a page
 * with two of them has no gaps. What is typed into a box is read here and written out here, on either side
 * of the wire, so a test can type into every one of them.
 */
public final class FilterTermsLayout {
    /** One thing the page can set. */
    public enum Term {
        KEEP("keep"), AMOUNT("amount"), SLOTS("slots"), MOD("mod"), NAME("name"), ENCHANTED("enchanted"), FROM("from"), TO("to");

        private final String key;

        Term(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        /** Whether it is a box to type into; the other is a button that goes through its states. */
        public boolean isTyped() {
            return this != ENCHANTED;
        }
    }

    /** One term where it stands: its caption and the box or button beside it. */
    public record Placed(Term term, MachineLayout.Box caption, MachineLayout.Box control) {
    }

    private static final int CONTROL_HEIGHT = 14;
    // Beside the list.
    private static final int NUMBER_X = 180;
    private static final int NUMBER_Y = 106;
    private static final int NUMBER_HEIGHT = 16;
    // Over it.
    private static final int ROW_X = 10;
    private static final int ROW_Y = 46;
    private static final int ROW_HEIGHT = 18;

    private FilterTermsLayout() {
    }

    /** Everything an entry can say, from the top. */
    public static List<Placed> of(FilterContents.Entry entry) {
        List<Placed> rows = new ArrayList<>(numbers(entry));
        rows.addAll(further(entry));
        return rows;
    }

    /** Its own Keep and Amount. */
    public static List<Placed> numbers(FilterContents.Entry entry) {
        List<Placed> rows = new ArrayList<>();
        if (!entry.isEmpty() && entry.saysKeep()) {
            rows.add(placed(Term.KEEP, NUMBER_X, NUMBER_Y, 42, 44, 63));
            if (entry.saysAmount()) {
                rows.add(placed(Term.AMOUNT, NUMBER_X, NUMBER_Y + NUMBER_HEIGHT, 42, 44, 63));
            }
        }
        return rows;
    }

    /** What stands under More. */
    public static List<Placed> further(FilterContents.Entry entry) {
        List<Placed> rows = new ArrayList<>();
        if (entry.isEmpty()) {
            return rows;
        }
        int y = ROW_Y;
        boolean ofItems = entry.isAbout(TransferKind.ITEM);
        if (entry.saysSlots()) {
            rows.add(placed(Term.SLOTS, ROW_X, y, 60, 62, 98));
            y += ROW_HEIGHT;
        }
        if (entry.isGroup() && entry.kind() != FilterContents.Kind.MOD) {
            rows.add(placed(Term.MOD, ROW_X, y, 60, 62, 98));
            y += ROW_HEIGHT;
        }
        if (entry.isGroup() && entry.kind() != FilterContents.Kind.NAME) {
            rows.add(placed(Term.NAME, ROW_X, y, 60, 62, 98));
            y += ROW_HEIGHT;
        }
        if (ofItems) {
            rows.add(placed(Term.ENCHANTED, ROW_X, y, 60, 62, 98));
            y += ROW_HEIGHT;
        }
        if (ofItems && (entry.isGroup() || entry.item().isDamageableItem())) {
            rows.add(placed(Term.FROM, ROW_X, y, 60, 62, 38));
            rows.add(placed(Term.TO, ROW_X + 103, y, 16, 19, 38));
        }
        return rows;
    }

    /** @param dx where the control begins, from the caption's left edge */
    private static Placed placed(Term term, int x, int y, int captionWidth, int dx, int width) {
        return new Placed(term, new MachineLayout.Box("term " + term.key + " caption", x, y + 3, captionWidth, 9),
                new MachineLayout.Box("term " + term.key, x + dx, y, width, CONTROL_HEIGHT));
    }

    /** Whether the entry has a name it asks for, so that where else to look for it is a question at all. */
    public static boolean asksWhereToLook(FilterContents.Entry entry) {
        return entry.isAbout(TransferKind.ITEM) && !entry.terms().name().isBlank();
    }

    /** How much can be typed into a term's box: never less than an entry can hold there, or opening its page would cut it. */
    public static int longest(Term term) {
        return switch (term) {
            case SLOTS -> SlotList.LONGEST;
            case NAME -> NamePattern.LONGEST;
            case MOD -> 256;
            case KEEP, AMOUNT, FROM, TO, ENCHANTED -> 64;
        };
    }

    /** What stands in a term's box; nothing for one that asks for nothing. {@code typing}: without marks, to go on from. */
    public static String written(Term term, FilterTerms terms, boolean typing) {
        return switch (term) {
            case KEEP -> number(terms.keep(), typing);
            case AMOUNT -> number(terms.amount(), typing);
            case SLOTS -> terms.slots().text();
            case MOD -> terms.mod().isEmpty() ? "" : FilterThings.modName(terms.mod());
            case NAME -> terms.name().text();
            case FROM -> terms.asksForWear() ? Numbers.unmarked(terms.from()) : "";
            case TO -> terms.asksForWear() ? Numbers.unmarked(terms.to()) : "";
            case ENCHANTED -> "";
        };
    }

    private static String number(int value, boolean typing) {
        return value == 0 ? "" : typing ? Numbers.unmarked(value) : Numbers.grouped(value);
    }

    /** The entry with what was typed into one of its boxes, or null for a text that says nothing there. */
    public static @Nullable FilterContents.Entry typed(Term term, String text, FilterContents.Entry entry, FilterThings things) {
        FilterTerms terms = entry.terms();
        String typed = text.strip();
        FilterTerms next = switch (term) {
            case KEEP, AMOUNT -> {
                OptionalLong value = typed.isEmpty() ? OptionalLong.of(0) : AmountExpression.parse(typed, unitOf(entry));
                if (value.isEmpty() || value.getAsLong() < 0) {
                    yield null;
                }
                int number = (int) Math.min(Integer.MAX_VALUE, value.getAsLong());
                yield term == Term.KEEP ? terms.withKeep(number) : terms.withAmount(number);
            }
            case SLOTS -> {
                SlotList slots = SlotList.parse(typed);
                yield slots == null ? null : terms.withSlots(slots);
            }
            case MOD -> {
                List<String> mods = typed.isEmpty() ? List.of("") : things.mods(typed);
                yield mods.isEmpty() ? null : terms.withMod(mods.getFirst());
            }
            case NAME -> terms.withName(NamePattern.of(typed));
            case FROM, TO -> {
                OptionalLong value = typed.isEmpty() ? OptionalLong.of(term == Term.FROM ? 0 : 100)
                        : AmountExpression.parse(typed.replace("%", ""), null);
                if (value.isEmpty() || value.getAsLong() < 0) {
                    yield null;
                }
                int percent = (int) Math.min(100, value.getAsLong());
                yield term == Term.FROM ? terms.withDurability(percent, Math.max(percent, terms.to()))
                        : terms.withDurability(Math.min(percent, terms.from()), percent);
            }
            case ENCHANTED -> null;
        };
        return next == null ? null : entry.withTerms(next);
    }

    /** What a term's box takes, said while a text in it does not fit. */
    public static WhatFits whatFits(Term term) {
        return switch (term) {
            case SLOTS -> WhatFits.SLOTS;
            case MOD -> WhatFits.MOD;
            case NAME -> WhatFits.NAME;
            case FROM, TO -> WhatFits.PERCENT;
            case KEEP, AMOUNT, ENCHANTED -> WhatFits.NUMBER;
        };
    }

    /** The entry after a click on its Enchanted button, one state on or one back. */
    public static FilterContents.Entry turned(FilterContents.Entry entry, boolean back) {
        FilterTerms.Enchanted now = entry.terms().enchanted();
        return entry.withTerms(entry.terms().withEnchanted(back ? now.previous() : now.next()));
    }

    /** What a number of the entry counts in: "4B" is typed for a fluid only. */
    private static @Nullable TransferKind unitOf(FilterContents.Entry entry) {
        return !entry.hasPicture() ? null : entry.isAbout(TransferKind.FLUID) ? TransferKind.FLUID
                : entry.isAbout(TransferKind.CHEMICAL) ? TransferKind.CHEMICAL : TransferKind.ITEM;
    }
}
