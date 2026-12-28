package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.FilterTermsLayout.Placed;
import dev.symo.actualgenerators.menu.FilterTermsLayout.Term;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.WhatFits;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * An open entry's own numbers, and its further conditions while More is open: a box or a button each.
 * Which there are, where they stand and what a text in them means is {@link FilterTermsLayout}'s; this
 * draws them and holds the boxes. The boxes are the window's widgets, which adds and removes them.
 */
final class FilterTermsPage {
    private final Map<Term, EditBox> boxes = new EnumMap<>(Term.class);
    private List<Placed> rows = List.of();

    /** Makes the boxes an entry has; {@code typed} hears of every key in one of them. */
    Collection<EditBox> open(Font font, int left, int top, FilterContents.Entry entry, boolean more, Runnable typed) {
        boxes.clear();
        rows = rows(entry, more);
        for (Placed placed : rows) {
            if (placed.term().isTyped()) {
                EditBox box = new EditBox(font, left + placed.control().x() + 3, top + placed.control().y() + 3,
                        placed.control().width() - 6, 9, FilterWindowText.caption(placed).fit(font::width));
                Chrome.dressTextBox(box, FilterWindowText.hint(placed).fit(font::width));
                box.setMaxLength(FilterTermsLayout.longest(placed.term()));
                box.setValue(FilterTermsLayout.written(placed.term(), entry.terms(), false));
                box.setResponder(text -> {
                    box.setTextColor(Chrome.TYPED);
                    typed.run();
                });
                boxes.put(placed.term(), box);
            }
        }
        return boxes.values();
    }

    Collection<EditBox> boxes() {
        return boxes.values();
    }

    private static List<Placed> rows(FilterContents.Entry entry, boolean more) {
        return more ? FilterTermsLayout.of(entry) : FilterTermsLayout.numbers(entry);
    }

    boolean has(EditBox box) {
        return boxes.containsValue(box);
    }

    /** Whether the entry has other rows than were opened: a switch took some away or brought some. */
    boolean isOutdated(FilterContents.Entry entry, boolean more) {
        return !rows.equals(rows(entry, more));
    }

    /** What the entry says reaches every box nobody is typing in. */
    void show(FilterContents.Entry entry) {
        boxes.forEach((term, box) -> {
            String text = FilterTermsLayout.written(term, entry.terms(), false);
            if (!box.isFocused() && !text.equals(box.getValue())) {
                box.setValue(text);
            }
        });
    }

    /** A box that was just clicked: a number stands in it without its marks, all of it chosen, so typing replaces it. */
    void entered(EditBox entered, FilterContents.Entry entry) {
        boxes.forEach((term, box) -> {
            if (box == entered && (term == Term.KEEP || term == Term.AMOUNT)) {
                box.setValue(FilterTermsLayout.written(term, entry.terms(), true));
                box.moveCursorToEnd(false);
                box.setHighlightPos(0);
            }
        });
    }

    /** The entry with what stands in one of these boxes, or null when that says nothing there. */
    @Nullable FilterContents.Entry typed(EditBox typed, FilterContents.Entry entry, FilterThings things) {
        for (Map.Entry<Term, EditBox> each : boxes.entrySet()) {
            if (each.getValue() == typed) {
                return FilterTermsLayout.typed(each.getKey(), typed.getValue(), entry, things);
            }
        }
        return null;
    }

    /** What one of these boxes takes. */
    WhatFits whatFits(EditBox box) {
        for (Map.Entry<Term, EditBox> each : boxes.entrySet()) {
            if (each.getValue() == box) {
                return FilterTermsLayout.whatFits(each.getKey());
            }
        }
        return WhatFits.NUMBER;
    }

    /** The box after this one, round to the first. */
    @Nullable EditBox after(EditBox current, boolean backwards) {
        List<EditBox> all = List.copyOf(boxes.values());
        int at = all.indexOf(current);
        return at < 0 ? null : all.get(Math.floorMod(at + (backwards ? -1 : 1), all.size()));
    }

    void drawGrounds(GuiGraphics graphics, int left, int top, int mouseX, int mouseY) {
        for (Placed placed : rows) {
            if (placed.term().isTyped()) {
                Chrome.typingGround(graphics, left, top, placed.control());
            } else {
                Chrome.box(graphics, left, top, placed.control(), Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
            }
        }
    }

    void drawWords(GuiGraphics graphics, Font font, int left, int top, FilterContents.Entry entry) {
        for (Placed placed : rows) {
            Chrome.drawLine(graphics, font, left, top, FilterWindowText.caption(placed));
            if (!placed.term().isTyped()) {
                Chrome.drawLine(graphics, font, left, top, FilterWindowText.enchanted(placed.control(), entry.terms().enchanted()));
            }
        }
    }

    /** The button under the mouse, or null; the boxes take their clicks themselves. */
    @Nullable Term buttonAt(double mouseX, double mouseY, int left, int top) {
        for (Placed placed : rows) {
            if (!placed.term().isTyped() && Chrome.isOver(mouseX, mouseY, left, top, placed.control())) {
                return placed.term();
            }
        }
        return null;
    }

    List<Component> tooltip(double mouseX, double mouseY, int left, int top) {
        for (Placed placed : rows) {
            boolean typing = boxes.containsKey(placed.term()) && boxes.get(placed.term()).isFocused();
            if (!typing && (Chrome.isOver(mouseX, mouseY, left, top, placed.control())
                    || Chrome.isOver(mouseX, mouseY, left, top, placed.caption()))) {
                return FilterWindowText.explained(placed.term());
            }
        }
        return List.of();
    }
}
