package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.InventoryNewsText;
import dev.symo.actualgenerators.menu.Layers;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * The flat drawing the logistics windows share: a panel, a button, a slot frame, a colour per
 * channel and per network. Nothing here knows what it is drawing for.
 */
final class Chrome {
    static final int PANEL = WindowColours.PANEL;
    static final int TEXT = WindowColours.rgb(WindowColours.TEXT);

    static final int BUTTON_EDGE = WindowColours.EDGE;
    static final int ON = WindowColours.ON;
    static final int OFF = WindowColours.OFF;
    static final int DARK = WindowColours.ROW;
    static final int STEPPER = WindowColours.STEPPER;
    static final int ACCENT = WindowColours.ACCENT;
    static final int WARN = WindowColours.WARN;
    static final int SELECTED_EDGE = WindowColours.PICKED_EDGE;
    static final int HOVER = WindowColours.HOVER;
    /** Under what is typed, behind a picture, under a row in trouble. */
    static final int WELL = WindowColours.WELL;
    static final int INK_LIGHT = WindowColours.INK_LIGHT;
    static final int REDSTONE_RED = WindowColours.REDSTONE_RED;

    private Chrome() {
    }

    /** The panel of upgrades or modules off a window's left edge, with a line above each of its rows. */
    static void upgradePanel(GuiGraphics graphics, int left, int top, MachineLayout.Box panel, int rows) {
        panel(graphics, left + panel.x(), top + panel.y(), panel.width(), panel.height());
        for (int row = 0; row < rows; row++) {
            Paint.fill(graphics, left + panel.x() + 4, top + MachineLayout.upgradeSlotY(row) - 7, panel.width() - 8, 1, WindowColours.PANEL_LINE);
        }
    }

    /** A plain vanilla-looking panel, so a window owes the machine sheet nothing. */
    static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        Paint.hull(graphics, x, y, width, height);
        Paint.glass(graphics, x + 3, y + 3, width - 6, height - 6, WindowColours.EDGE);
    }

    /** A window's own ground: the steel, and the line its name stands on in the machine's colour. */
    static void window(GuiGraphics graphics, int x, int y, int width, int height, int header, int accent) {
        Paint.hull(graphics, x, y, width, height);
        Paint.header(graphics, x + 3, y + 3, width - 6, header, accent);
    }

    /** The glass under a group of things, its corners lit when it is what the window is about. */
    static void glass(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int corners) {
        Paint.glass(graphics, left + box.x(), top + box.y(), box.width(), box.height(), corners);
    }

    /** The player's own slots on their glass. */
    static void playerSlots(GuiGraphics graphics, int left, int top, Iterable<Slot> slots) {
        for (Slot slot : slots) {
            if (slot.container instanceof Inventory && slot.isActive()) {
                Paint.slot(graphics, left + slot.x, top + slot.y);
            }
        }
    }

    /** The frame round a 16x16 slot at the given slot position. */
    static void slotFrame(GuiGraphics graphics, int x, int y) {
        Paint.slot(graphics, x, y);
    }

    /** Light in and round a slot whose item has a place in what the window is about; drawn after every frame. */
    static void slotMark(GuiGraphics graphics, int x, int y, int accent) {
        Paint.fill(graphics, x, y, 16, 16, WindowColours.at(accent, 70));
        Paint.ring(graphics, x - 1, y - 1, 18, 18, accent);
        Paint.glow(graphics, x - 1, y - 1, 18, 18, accent, 120);
    }

    /** A faded picture of what an empty slot takes. */
    static void slotHint(GuiGraphics graphics, int x, int y, ItemStack picture) {
        graphics.renderItem(picture, x, y);
        graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, WindowColours.GHOST);
    }

    /** A small sign in the corner of a slot, on a dark ground: over the item that lies there, and on the empty slot alike. */
    static void sign(GuiGraphics graphics, int left, int top, MachineLayout.Box box, Icons.Icon icon) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Layers.ON_SLOT);
        Paint.fill(graphics, left + box.x(), top + box.y(), box.width(), box.height(), WindowColours.PANEL);
        glyph(graphics, icon, left + box.x() + 1, top + box.y() + 1, WindowColours.INK_LIGHT);
        graphics.pose().popPose();
    }

    /** The pencil on an item that a click there opens: over the item, on a dark ground that lights under the mouse. */
    static void pencil(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Layers.ON_SLOT);
        Paint.fill(graphics, left + box.x(), top + box.y(), box.width(), box.height(), WindowColours.PANEL);
        glyph(graphics, Icons.PENCIL, left + box.x() + 1, top + box.y() + 1,
                isOver(mouseX, mouseY, left, top, box) ? WindowColours.INK_LIGHT : WindowColours.INK_ASIDE);
        graphics.pose().popPose();
    }

    /** An item at half its size, eight pixels of the window. */
    static void small(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.5F, 0.5F, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    /** The dark hollow a gauge or a bar fills, with its edge a pixel wider all round. */
    static void well(GuiGraphics graphics, int left, int top, MachineLayout.Box fill) {
        Paint.well(graphics, left + fill.x() - 1, top + fill.y() - 1, fill.width() + 2, fill.height() + 2);
    }

    /** A buffer's charge, filled from the bottom; nothing for what holds none. */
    static void charge(GuiGraphics graphics, int left, int top, MachineLayout.Box bar, Glide shown, long stored, long capacity, boolean flows) {
        Paint.energy(graphics, left + bar.x(), top + bar.y(), bar.width(), bar.height(),
                shown.at(capacity <= 0 ? 0 : stored / (double) capacity, Util.getMillis()), flows);
    }

    /**
     * How far a thing in work is: the bar with stripes that point the way, filled from the left. Every window and every
     * recipe page draws it here.
     */
    static void progress(GuiGraphics graphics, int left, int top, MachineLayout.Box box, double fraction, boolean runs) {
        Paint.progress(graphics, left + box.x(), top + box.y(), box.width(), box.height(), fraction, runs);
    }

    /** Where a thing only moves on and nothing is worked at: the way it goes. */
    static void way(GuiGraphics graphics, int left, int top, MachineLayout.Box box) {
        Paint.progress(graphics, left + box.x(), top + box.y(), box.width(), box.height(), 0, false);
    }

    /** A box with an edge and a fill, lit when the mouse is over it. */
    static void box(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int edge, int fill,
                    int mouseX, int mouseY) {
        int x = left + box.x();
        int y = top + box.y();
        boolean hovered = isOver(mouseX, mouseY, left, top, box);
        if (fill == WELL) {
            Paint.well(graphics, x, y, box.width(), box.height());
            if (hovered) {
                Paint.fill(graphics, x + 1, y + 1, box.width() - 2, box.height() - 2, HOVER);
            }
        } else {
            Paint.key(graphics, x, y, box.width(), box.height(), fill, hovered);
        }
        if (edge == SELECTED_EDGE || edge == WARN) {
            Paint.ring(graphics, x, y, box.width(), box.height(), edge);
        }
    }

    /** A button in the look its menu gives it. */
    static void box(GuiGraphics graphics, int left, int top, MachineLayout.Box box, WindowColours.Look look, int mouseX, int mouseY) {
        box(graphics, left, top, box, look.edge(), look.fill(), mouseX, mouseY);
    }

    /** A button with a label centred on it. */
    static void button(GuiGraphics graphics, Font font, int left, int top, MachineLayout.Box box, int fill,
                       Component label, int mouseX, int mouseY) {
        box(graphics, left, top, box, BUTTON_EDGE, fill, mouseX, mouseY);
        centred(graphics, font, left, top, box, label, WindowColours.rgb(inkFor(fill)), false);
    }

    static void centred(GuiGraphics graphics, Font font, int left, int top, MachineLayout.Box box,
                        Component text, int colour, boolean shadow) {
        int x = left + box.x() + (box.width() - font.width(text)) / 2;
        int y = top + box.y() + (box.height() - 8) / 2 + 1;
        graphics.drawString(font, text, x, y, colour, shadow);
    }

    /**
     * A line of the pad window, in the form that fits its box, at its alignment, in its tone.
     * The form is picked by the font that draws it; should a language the test never measured
     * still overflow, the run is cut at the box rather than drawn past it. Returns where the run
     * starts on screen, for the picture a line with a lead draws before its text.
     */
    static int drawLine(GuiGraphics graphics, Font font, int left, int top, PadWindowText.Line line) {
        Component text = line.fit(font::width);
        int width = font.width(text);
        FormattedCharSequence run;
        if (width > line.room()) {
            run = Language.getInstance().getVisualOrder(FormattedText.composite(
                    font.substrByWidth(text, line.room() - font.width(PadWindowText.CUT)),
                    FormattedText.of(PadWindowText.CUT)));
            width = line.room();
        } else {
            run = text.getVisualOrderText();
        }
        int x = left + line.x(width);
        graphics.drawString(font, run, x + line.lead(), top + line.box().y(), line.tone().colour, line.tone().shadow);
        return x;
    }

    /**
     * A text over the hotbar, its lines laid out from {@code top}. Over the world it has behind it what the game's own line there
     * has, nothing as the game is shipped; over a window it has a dark strip, or nobody could read it.
     */
    static void message(GuiGraphics graphics, Font font, int top, List<PadWindowText.Line> lines, boolean overAWindow) {
        int wide = lines.stream().mapToInt(line -> font.width(line.fit(font::width))).max().orElse(0);
        int behind = overAWindow ? WindowColours.OVER_A_WINDOW : Minecraft.getInstance().options.getBackgroundColor(0.0F);
        int left = (graphics.guiWidth() - wide) / 2 - InventoryNewsText.STRIP;
        graphics.pose().pushPose();
        if (overAWindow) {
            graphics.pose().translate(0, 0, Layers.MESSAGE);
        }
        if (behind != 0) {
            int from = top - InventoryNewsText.STRIP;
            graphics.fill(left, from, left + wide + 2 * InventoryNewsText.STRIP, from + InventoryNewsText.height(lines.size()), behind);
        }
        lines.forEach(line -> drawLine(graphics, font, 0, top, line));
        graphics.pose().popPose();
    }

    /** How small a readout that will not fit is drawn before it is cut instead. */
    static final float SQUEEZE = 0.75F;

    /** A window's name: a long one, such as a netherite hatch's in German, is drawn as much smaller as its line asks, never under {@link #SQUEEZE}. */
    static void drawTitle(GuiGraphics graphics, Font font, int left, int top, PadWindowText.Line line) {
        Component text = line.fit(font::width);
        int width = font.width(text);
        if (width <= line.room() || width * SQUEEZE > line.room()) {
            drawLine(graphics, font, left, top, line);
            return;
        }
        float scale = line.room() / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(left + line.box().x() + line.lead(), top + line.box().y() + (1 - scale) * MachineLayout.LINE_HEIGHT / 2, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, line.tone().colour, line.tone().shadow);
        graphics.pose().popPose();
    }

    /**
     * A readout of a machine window in its box: at full size where that fits, at three quarters
     * where that does, and past that cut short with an ellipsis. Says whether it was cut, for
     * the tooltip that then carries the whole line.
     */
    static boolean drawSqueezed(GuiGraphics graphics, Font font, int left, int top, MachineMenu.TextLine text, int colour) {
        Component line = text.text();
        MachineLayout.Box box = text.box();
        if (line.getString().isEmpty()) {
            return false;
        }
        int x = left + box.x();
        int y = top + box.y();
        int width = font.width(line);
        if (width <= box.width()) {
            graphics.drawString(font, line, text.right() ? x + box.width() - width : x, y, colour, false);
            return false;
        }
        if (width * SQUEEZE <= box.width()) {
            graphics.pose().pushPose();
            graphics.pose().translate(text.right() ? x + box.width() - width * SQUEEZE : x, y + (1 - SQUEEZE) * MachineLayout.LINE_HEIGHT / 2, 0);
            graphics.pose().scale(SQUEEZE, SQUEEZE, 1);
            graphics.drawString(font, line, 0, 0, colour, false);
            graphics.pose().popPose();
            return false;
        }
        int room = Math.max(0, box.width() - font.width("..."));
        graphics.drawString(font, font.plainSubstrByWidth(line.getString(), room) + "...", x, y, colour, false);
        return true;
    }

    /**
     * A line that says a thing and its number ("Usage: 40 FE/t"): what it is quietly at the left, how much at the right edge
     * of its box. A line without a colon, and one with no room for the two, is drawn as it is written.
     */
    static boolean drawReadout(GuiGraphics graphics, Font font, int left, int top, MachineLayout.Box box, Component line, int colour) {
        String words = line.getString();
        int colon = words.indexOf(": ");
        if (colon > 0) {
            String name = words.substring(0, colon);
            Component value = Component.literal(words.substring(colon + 2)).withStyle(line.getStyle());
            int valueWidth = font.width(value);
            if (font.width(name) + READOUT_GAP + valueWidth <= box.width()) {
                graphics.drawString(font, name, left + box.x(), top + box.y(), WindowColours.rgb(WindowColours.TEXT_MUTED), false);
                graphics.drawString(font, value, left + box.x() + box.width() - valueWidth, top + box.y(), colour, false);
                return false;
            }
        }
        return drawSqueezed(graphics, font, left, top, new MachineMenu.TextLine(box, line), colour);
    }

    private static final int READOUT_GAP = 6;
    /** The room of a pill left of its words: its edge, the lamp, a gap. And over and under them. */
    private static final int PILL_LEAD = 11;
    private static final int PILL_END = 3;

    /**
     * Why a machine stands, or that it works: a lamp and the words, in a pill that ends where the box of the words does.
     * Returns where it begins, so nothing else is written under it.
     */
    static int pill(GuiGraphics graphics, Font font, int left, int top, MachineMenu.TextLine line, boolean breathes) {
        MachineLayout.Box box = line.box();
        int width = font.width(line.text());
        float scale = Math.min(1, box.width() / (float) width);
        int drawn = (int) Math.ceil(width * scale);
        int colour = line.text().getStyle().getColor() == null ? WindowColours.TEXT : WindowColours.opaque(line.text().getStyle().getColor().getValue());
        int x = left + box.x() + box.width() - drawn - PILL_LEAD;
        int y = top + box.y() - 2;
        int whole = drawn + PILL_LEAD + PILL_END;
        Paint.round(graphics, x, y, whole, 12, WindowColours.at(colour, 44));
        Paint.ring(graphics, x, y, whole, 12, WindowColours.at(colour, 110));
        Paint.lamp(graphics, x + 4, y + 4, colour, breathes);
        graphics.pose().pushPose();
        graphics.pose().translate(x + PILL_LEAD, y + 2 + (1 - scale) * 4, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, line.text().getString(), 0, 0, WindowColours.rgb(WindowColours.towards(colour, WindowColours.INK_WHITE, 0.45F)), false);
        graphics.pose().popPose();
        return x - left;
    }

    /** {@link #drawLine} in another ink than its tone's: words on a key that is lit in a colour of its own. */
    static void drawLine(GuiGraphics graphics, Font font, int left, int top, PadWindowText.Line line, int ink) {
        Component text = line.fit(font::width);
        graphics.drawString(font, text, left + line.x(font.width(text)) + line.lead(), top + line.box().y(), WindowColours.rgb(ink), line.tone().shadow);
    }

    /** Where the run of a line starts, for the picture before its words when that is drawn with the grounds. */
    static int lineStart(Font font, PadWindowText.Line line) {
        return line.x(font.width(line.fit(font::width)));
    }

    /** Where the pill of that line begins, without drawing it. */
    static int pillStart(Font font, MachineMenu.TextLine line) {
        return line.box().x() + line.box().width() - Math.min(font.width(line.text()), line.box().width()) - PILL_LEAD;
    }

    /** "Inventory", unless the pill of the status line beside it lies on the word. */
    static void inventoryLabel(GuiGraphics graphics, Font font, Component label, int windowHeight, @Nullable MachineMenu.TextLine status) {
        MachineLayout.Box box = WindowText.inventoryBox(windowHeight);
        if (status == null || pillStart(font, status) > box.x() + Math.min(box.width(), font.width(label)) + 2) {
            drawLine(graphics, font, 0, 0, WindowText.inventory(label, windowHeight));
        }
    }

    static boolean isOver(double mouseX, double mouseY, int left, int top, MachineLayout.Box box) {
        return mouseX >= left + box.x() && mouseX < left + box.x() + box.width()
                && mouseY >= top + box.y() && mouseY < top + box.y() + box.height();
    }

    /** One ear of a window with a picture on it, in the window's own colour. */
    static void bayTab(GuiGraphics graphics, int left, int top, MachineLayout.Box tab, Icons.Icon icon, boolean lit, int accent,
                       boolean hovered) {
        bayEar(graphics, left, top, tab, lit, accent, hovered);
        Paint.icon(graphics, icon.rows(), left + tab.x() + (tab.width() - icon.width()) / 2 - 1, top + tab.y() + (tab.height() - icon.height()) / 2,
                WindowColours.pictureInk(accent), WindowColours.pictureShade(accent));
    }

    /** An ear: a piece of the window's frame hanging off the right edge, in that colour while what it opens is open. */
    static void bayEar(GuiGraphics graphics, int left, int top, MachineLayout.Box tab, boolean lit, int accent, boolean hovered) {
        int x = left + tab.x() - 4;
        int y = top + tab.y();
        Paint.hull(graphics, x, y, tab.width() + 4, tab.height());
        // Open towards the window: the ear is a piece of its frame.
        Paint.fill(graphics, x, y + 1, 4, tab.height() - 2, WindowColours.HULL);
        if (lit || hovered) {
            Paint.fill(graphics, x + 2, y + 3, tab.width() - 1, tab.height() - 6, WindowColours.at(accent, lit ? 60 : 30));
            Paint.ring(graphics, x + 1, y + 2, tab.width() + 1, tab.height() - 4, lit ? accent : WindowColours.EDGE_HOVERED);
        }
    }

    static void earItem(GuiGraphics graphics, int left, int top, MachineLayout.Box tab, ItemStack picture) {
        graphics.renderItem(picture, left + tab.x() + (tab.width() - 16) / 2 - 1, top + tab.y() + (tab.height() - 16) / 2);
    }

    /** How far a thing is turned up, from nothing at the left to all of it at the right, with a knob to take hold of. */
    static void slider(GuiGraphics graphics, int left, int top, MachineLayout.Box box, double share, int accent, boolean hovered) {
        int x = left + box.x();
        int y = top + box.y();
        int knob = (int) Math.round((box.width() - MachineLayout.SLIDER_KNOB) * Math.clamp(share, 0, 1));
        Paint.well(graphics, x, y + 2, box.width(), box.height() - 4);
        if (knob > 0) {
            Paint.fill(graphics, x + 1, y + 3, knob, box.height() - 6, accent);
        }
        Paint.key(graphics, x + knob, y, MachineLayout.SLIDER_KNOB, box.height(), accent, hovered);
    }

    /** The same where no hand sets it: as full, with nothing to take hold of. */
    static void fixedSlider(GuiGraphics graphics, int left, int top, MachineLayout.Box box, double share, int accent) {
        int x = left + box.x();
        int y = top + box.y();
        Paint.well(graphics, x, y + 2, box.width(), box.height() - 4);
        Paint.fill(graphics, x + 1, y + 3, (int) Math.round((box.width() - 2) * Math.clamp(share, 0, 1)), box.height() - 6, accent);
    }

    /** A tab of a panel under it: shut it is grey and lights under the mouse, open it is the panel's own and runs into it. */
    static void tab(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean open, int mouseX, int mouseY) {
        box(graphics, left, top, box, BUTTON_EDGE, tabGround(open), open ? -1 : mouseX, open ? -1 : mouseY);
    }

    /** What a tab's marks stand on. */
    static int tabGround(boolean open) {
        return open ? ACCENT : WindowColours.SHUT_TAB;
    }

    /**
     * The glass of a card and its head, which a click switches: lit in the card's colour while it is on, with a line of it
     * round the whole; off it keeps its colour at the left end of the head.
     */
    static void card(GuiGraphics graphics, int left, int top, MachineLayout.Box card, MachineLayout.Box head, int colour, boolean on, boolean hovered) {
        Paint.glass(graphics, left + card.x(), top + card.y(), card.width(), card.height(), WindowColours.PANEL_LINE);
        // A lit head covers the line round its card, one that is off lies inside it.
        int under = on ? 0 : 1;
        int x = left + head.x() + 1;
        int y = top + head.y() + under;
        int width = head.width() - 2;
        int height = head.height() - under;
        if (on) {
            Paint.ring(graphics, left + card.x(), top + card.y(), card.width(), card.height(), WindowColours.towards(colour, WindowColours.PANEL, 0.45F));
        }
        Paint.fill(graphics, x, y, width, height, WindowColours.headGround(colour, on));
        if (on) {
            Paint.across(graphics, x, y, width, height, WindowColours.at(colour, WindowColours.HEAD_LIGHT), WindowColours.at(colour, 0));
        }
        Paint.fill(graphics, x, y, 3, height, on ? colour : WindowColours.towards(colour, WindowColours.PANEL, 0.35F));
        if (hovered) {
            Paint.fill(graphics, x, y, width, height, HOVER);
        }
    }

    /** A switch in its two places: on, its knob is light and at the right, in a groove of the colour. */
    static void toggle(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int colour, boolean on) {
        int x = left + box.x();
        int y = top + box.y();
        Paint.round(graphics, x, y, box.width(), box.height(), on ? colour : WindowColours.EDGE);
        Paint.round(graphics, x + 1, y + 1, box.width() - 2, box.height() - 2, on ? WindowColours.between(colour, WELL) : WELL);
        int knob = (box.width() - 4) / 2;
        Paint.round(graphics, x + (on ? box.width() - 1 - knob : 1), y + 1, knob, box.height() - 2,
                on ? WindowColours.towards(colour, WindowColours.INK_WHITE, 0.75F) : WindowColours.INK_UNLIT);
    }

    /** One of several, or a row of a list that is picked with a click: there is nothing to light on the one that is. */
    static void choice(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean picked, int mouseX, int mouseY) {
        box(graphics, left, top, box, WindowColours.Look.picked(picked), picked ? -1 : mouseX, picked ? -1 : mouseY);
    }

    /**
     * A number with an arrow at each end, down at the left and up at the right. An arrow is there only while a press moves
     * the number that way; the half a press would land on lights up.
     */
    static void stepper(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean down, boolean up, int mouseX, int mouseY) {
        box(graphics, left, top, box, WindowColours.Look.plain(STEPPER), -1, -1);
        for (boolean way : new boolean[]{false, true}) {
            if (!(way ? up : down)) {
                continue;
            }
            MachineLayout.Box half = MachineLayout.stepHalf(box, way);
            boolean over = isOver(mouseX, mouseY, left, top, half);
            if (over) {
                swatch(graphics, left + half.x() + 1, top + half.y() + 1, half.width() - 2, half.height() - 2, HOVER);
            }
            Icons.Icon arrow = way ? Icons.UP : Icons.DOWN;
            glyph(graphics, arrow, left + (way ? box.x() + box.width() - 2 - arrow.width() : box.x() + 2),
                    top + box.y() + (box.height() - arrow.height()) / 2, over ? WindowColours.INK_WHITE : WindowColours.TEXT_SOFT);
        }
    }

    /** A fluid in its glass, as high as the tank is full. */
    static void tank(GuiGraphics graphics, int left, int top, MachineLayout.Box fill, FluidStack fluid, long amount, long capacity) {
        well(graphics, left, top, fill);
        if (!fluid.isEmpty() && capacity > 0) {
            int height = Math.max(1, (int) (fill.height() * (double) Math.min(amount, capacity) / capacity));
            // A fluid's sprite is a picture of its own: what lies under it has to be on the screen first.
            graphics.flush();
            drawFluidColumn(graphics, fluid, left + fill.x(), top + fill.y() + fill.height() - height, fill.width(), height);
        }
        Paint.pane(graphics, left + fill.x(), top + fill.y(), fill.width(), fill.height());
    }

    /** The hollow a number stands in that can be clicked and typed over. */
    static void value(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean lit) {
        box(graphics, left, top, box, BUTTON_EDGE, WELL, -1, -1);
        if (lit) {
            swatch(graphics, left + box.x() + 1, top + box.y() + 1, box.width() - 2, box.height() - 2, HOVER);
        }
    }

    /** A plain piece of one colour: a network's or a channel's sample, a bar that says how a block stands, a chart's column. */
    static void swatch(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        graphics.fill(x, y, x + width, y + height, colour);
    }

    /** A picture drawn from rows of '#', one pixel per character. */
    static void glyph(GuiGraphics graphics, String[] rows, int x, int y, int colour) {
        Paint.icon(graphics, rows, x, y, colour, colour);
    }

    static void glyph(GuiGraphics graphics, Icons.Icon icon, int x, int y, int colour) {
        Paint.icon(graphics, icon.rows(), x, y, colour, WindowColours.towards(colour, WindowColours.PANEL, 0.45F));
    }

    /** A button's picture where {@link Icons.Icon#in} says it stands; nothing for no picture. */
    static void icon(GuiGraphics graphics, int left, int top, MachineLayout.Box button, @Nullable Icons.Icon icon,
                     int key) {
        if (icon == null) {
            return;
        }
        MachineLayout.Box at = icon.in(button);
        Paint.icon(graphics, icon, left + at.x(), top + at.y(), key);
    }

    /** A button in its colour wearing the picture its menu names, in the ink that reads on that colour. */
    static void iconButton(GuiGraphics graphics, int left, int top, MachineLayout.Box button, int fill,
                           @Nullable Icons.Icon icon, int mouseX, int mouseY) {
        box(graphics, left, top, button, BUTTON_EDGE, fill, mouseX, mouseY);
        icon(graphics, left, top, button, icon, fill);
    }

    /** Sends a menu button to the server, with the click a button makes. */
    static void press(Minecraft minecraft, int containerId, int button) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(containerId, button);
        }
        click(minecraft);
    }

    /**
     * A press of a button the menu may ask about first ({@link SecondPress}): true when this one only asks, which it
     * does with the click a button makes. The button is drawn {@link WindowColours.Look#ARMED} while {@link #isArmed},
     * with {@link #askedAgain} for its tooltip.
     */
    static boolean onlyAsks(Minecraft minecraft, SecondPress asked, SecondPress.Asks menu, int button) {
        if (asked.goesThrough(menu, button, Util.getMillis())) {
            return false;
        }
        click(minecraft);
        return true;
    }

    static boolean isArmed(SecondPress asked, int button) {
        return asked.isArmed(button, Util.getMillis());
    }

    /** The tooltip of a button that has asked: what the second press does, in red, and what is lost with it. */
    static List<Component> askedAgain(SecondPress.Asks menu, int button) {
        List<Component> lines = new ArrayList<>();
        for (Component line : menu.askedAgain(button)) {
            lines.add(line.copy().withStyle(lines.isEmpty() ? ChatFormatting.RED : ChatFormatting.GRAY));
        }
        return lines;
    }

    /** The click a button makes, for a press that is no menu button or has only been asked back about. */
    static void click(Minecraft minecraft) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ------------------------------------------------------------------ boxes to type in

    /**
     * How every box to type in looks: no border of its own, light text, and a hint that reads. What it stands on
     * is {@link #typingGround}. Only a {@link TextBox} calls it. Gate {@code checkPadWindowsDrawThroughChrome}.
     */
    static void dressTextBox(EditBox box, @Nullable Component hint) {
        box.setBordered(false);
        box.setTextColor(TYPED);
        if (hint != null) {
            box.setHint(hint.copy().withColor(WindowColours.rgb(WindowColours.HINT)));
        }
    }

    /** The ink of what is typed, and the red it turns while it cannot be taken. */
    static final int TYPED = INK_LIGHT;
    static final int TYPED_BAD = WindowColours.TEXT_ALERT;

    /** What a box takes, right under it for as long as the text in it is red: Enter did nothing, and this is why. */
    static void sayWhatFits(GuiGraphics graphics, Font font, EditBox box, WhatFits fits) {
        // The game puts a tooltip 12 to the right of the pointer and 12 over it.
        graphics.renderTooltip(font, fits.line(), box.getX() - 9, box.getY() + box.getHeight() + 18);
    }

    /** The dark ground under a box to type in, with its edge. */
    static void typingGround(GuiGraphics graphics, int left, int top, MachineLayout.Box box) {
        box(graphics, left, top, box, BUTTON_EDGE, WELL, -1, -1);
    }

    // ------------------------------------------------------------------ the kinds' pictures

    /**
     * A kind's picture in its own colour, with its corner at the given place.
     */
    static void kindPicture(GuiGraphics graphics, TransferKind kind, int x, int y) {
        glyph(graphics, Icons.kind(kind), x, y, WindowColours.kindInk(kind));
    }

    // ------------------------------------------------------------------ colours

    /** A channel is a dye colour, which is quicker to tell apart than a number. */
    static int channelColour(int channel) {
        return WindowColours.opaque(DyeColor.byId(channel).getTextureDiffuseColor());
    }

    /** A channel's dye, in the pad window's own words, so every language we ship names all sixteen. */
    static Component channelName(int channel) {
        return PadWindowText.colourName(channel);
    }

    /** A network's colour as the manager hands it down (RGB), made opaque for drawing. */
    static int networkColour(int rgb) {
        return WindowColours.opaque(rgb);
    }

    /** A count in the corner of a slot, smaller where it would run out of it. */
    static void drawCount(GuiGraphics graphics, String text, int x, int y) {
        drawCount(graphics, text, x, y, WindowColours.INK_WHITE);
    }

    static void drawCount(GuiGraphics graphics, String text, int x, int y, int ink) {
        Font font = Minecraft.getInstance().font;
        float scale = MachineLayout.countScale(font.width(text));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 17 - font.width(text) * scale, y + 17 - 8 * scale, Layers.ON_ITEM);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, ink, true);
        graphics.pose().popPose();
    }

    static int dim(int colour) {
        int r = ((colour >> 16) & 0xFF) / 2 + 0x20;
        int g = ((colour >> 8) & 0xFF) / 2 + 0x20;
        int b = (colour & 0xFF) / 2 + 0x20;
        return WindowColours.opaque(r << 16 | g << 8 | b);
    }

    /** Dark ink on a light colour, light ink on a dark one, so yellow and black both read. */
    static int inkFor(int colour) {
        return WindowColours.inkFor(colour);
    }

    /** A redstone mode's name. */
    public static Component redstoneName(RedstoneMode mode) {
        return Component.translatable("gui.actualgenerators.redstone." + mode.name().toLowerCase(Locale.ROOT));
    }

    /**
     * The tooltip of a button that cycles, the same for every one of them: what it is set to,
     * every choice with the one in use marked, and, where there are more than two, how a click
     * steps (left on, right back).
     */
    public static <T> List<Component> cycleTooltip(Component title, List<T> choices, T inUse,
                                                    Function<? super T, ? extends Component> name) {
        List<Component> lines = new ArrayList<>();
        lines.add(title);
        for (T each : choices) {
            boolean picked = each == inUse;
            lines.add(Component.literal(picked ? "> " : "- ").append(name.apply(each))
                    .withStyle(picked ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        }
        if (choices.size() > 2) {
            lines.add(Component.translatable("gui.actualgenerators.cycle.hint").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    static int redstoneColour(RedstoneMode mode) {
        return switch (mode) {
            case ALWAYS -> WindowColours.MODE_ALWAYS;
            case WITH_SIGNAL -> WindowColours.MODE_WITH_SIGNAL;
            case WITHOUT_SIGNAL -> WindowColours.MODE_WITHOUT_SIGNAL;
        };
    }

    // ------------------------------------------------------------------ filter entries

    /** A filter entry as it looks in a slot: the item, or the fluid's or the chemical's own still texture. */
    static void drawEntry(GuiGraphics graphics, FilterContents.Entry entry, int x, int y) {
        if (entry.isFluid()) {
            drawFluid(graphics, entry.fluid(), x, y);
        } else if (entry.isChemical()) {
            drawChemical(graphics, entry.chemical().orElseThrow(), x, y);
        } else if (Layers.isItem(entry)) {
            graphics.renderItem(entry.item(), x, y);
        } else if (!entry.isEmpty()) {
            // A tag, a mod or a name with nothing under it: a sign where the picture would be.
            graphics.drawString(Minecraft.getInstance().font, switch (entry.kind()) {
                case TAG -> "#";
                case MOD -> "@";
                default -> "?";
            }, x + 5, y + 4, TEXT, false);
        }
    }

    /** How long the picture of a tag, a mod or a name rests on each thing under it. */
    private static final long CYCLE_MILLIS = 1000;

    /**
     * What to show for an entry right now. One that stands for many things walks through them, one a second,
     * JEI's way, so the player sees what it lets through rather than the one item it was set from. Shown
     * only: the entry keeps its own picture, and nothing here reaches the server.
     */
    static FilterContents.Entry shownNow(FilterContents.Entry entry, List<FilterContents.Entry> under) {
        return under.isEmpty() ? entry : under.get((int) (Util.getMillis() / CYCLE_MILLIS % under.size()));
    }

    /** An entry's own stock, small in the corner of its picture, where a stack has its count. */
    static void drawKeep(GuiGraphics graphics, int keep, int x, int y) {
        drawCount(graphics, Numbers.scaled(keep), x, y);
    }

    static Component entryName(FilterContents.Entry entry) {
        return entry.pictureName();
    }

    /** How wide a tooltip of ours grows before a line of it goes on in the next. */
    private static final int TOOLTIP_WIDTH = 200;

    /** Every tooltip of our windows: as long as it is, no line runs off a small screen. */
    static void tooltip(GuiGraphics graphics, Font font, List<? extends Component> lines, int mouseX, int mouseY) {
        graphics.renderTooltip(font, lines.stream().flatMap(line -> font.split(line, TOOLTIP_WIDTH).stream()).toList(), mouseX, mouseY);
    }

    /** The same with things shown by their pictures under its first line. */
    static void tooltip(GuiGraphics graphics, Font font, List<Component> lines, @Nullable PictureRows pictures, int mouseX, int mouseY) {
        if (pictures == null) {
            tooltip(graphics, font, lines, mouseX, mouseY);
        } else {
            graphics.renderTooltip(font, lines, Optional.of(pictures), mouseX, mouseY);
        }
    }

    /** A tooltip's lines, as the game draws them. */
    static List<FormattedCharSequence> lines(Component... lines) {
        return Arrays.stream(lines).map(Component::getVisualOrderText).toList();
    }

    /**
     * The part of a text that fits the width, the rest cut off. Never {@code font.split(...).get(0)}:
     * an empty text splits into no lines at all and that throws in the middle of a frame (a filter
     * entry whose item has an empty name). Gate {@code checkNoFirstLineOfASplit} in {@code ./gradlew build}.
     */
    static FormattedCharSequence firstLine(Font font, FormattedText text, int width) {
        java.util.List<FormattedCharSequence> lines = font.split(text, Math.max(1, width));
        return lines.isEmpty() ? FormattedCharSequence.EMPTY : lines.get(0);
    }

    static Component entryLabel(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case EXACT -> entry.matchComponents()
                    ? entryName(entry).copy().append(" \u00b7 ").append(Component.translatable("gui.actualgenerators.filter.nbt"))
                    : entryName(entry);
            case TAG -> Component.translatable("gui.actualgenerators.filter.tag",
                    "#" + entry.tag().map(ResourceLocation::toString).orElse("?"));
            case MOD -> Component.translatable("gui.actualgenerators.filter.mod", FilterThings.modName(entry.mod().orElse("?")));
            case NAME -> Component.translatable("gui.actualgenerators.filter.name", entry.terms().name().text());
            case DAMAGED -> Component.translatable("gui.actualgenerators.filter.damaged");
            case ENCHANTED -> Component.translatable("gui.actualgenerators.filter.enchanted");
        };
    }

    /**
     * {@link #drawEntry} as high over the window as an item stands, so that one {@link #fade} goes over all of them,
     * whatever they are, and a sign on one ({@link #drawCount}) over it.
     */
    static void drawRaised(GuiGraphics graphics, FilterContents.Entry entry, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Layers.lift(entry));
        drawEntry(graphics, entry, x, y);
        graphics.pose().popPose();
    }

    /** Takes what stands over the window in that box some way back into its ground; the ground itself stays as it is. */
    static void fade(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int colour) {
        graphics.fill(RenderType.guiGhostRecipeOverlay(), left + box.x(), top + box.y(), left + box.x() + box.width(), top + box.y() + box.height(), colour);
    }

    /** The sign of an entry that stands for a tag, a mod or a name, for the corner of its picture; nothing for one thing. */
    static String groupSign(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case TAG -> "#";
            case MOD -> "@";
            case NAME -> "?";
            default -> "";
        };
    }

    /** A column of the fluid's still sprite, tiled up from the bottom and cut to the height asked for. */
    static void drawFluidColumn(GuiGraphics graphics, FluidStack fluid, int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
        for (int row = y + height - 16; row > y - 16; row -= 16) {
            for (int column = x; column < x + width; column += 16) {
                drawFluid(graphics, fluid, column, row);
            }
        }
        graphics.disableScissor();
    }

    /** A chemical's own sprite in its own colour; a question mark for one no mod in this game has. */
    private static void drawChemical(GuiGraphics graphics, ResourceLocation chemical, int x, int y) {
        Chemicals.Picture picture = Chemicals.picture(chemical);
        if (picture == null) {
            graphics.drawString(Minecraft.getInstance().font, "?", x + 5, y + 4, TEXT, false);
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(picture.sprite());
        int tint = picture.tint();
        graphics.blit(x, y, 0, 16, 16, sprite,
                ((tint >> 16) & 0xFF) / 255.0F, ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, 1.0F);
    }

    private static void drawFluid(GuiGraphics graphics, FluidStack fluid, int x, int y) {
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation still = extensions.getStillTexture(fluid);
        if (still == null) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        int tint = extensions.getTintColor(fluid);
        float alpha = ((tint >>> 24) & 0xFF) / 255.0F;
        graphics.blit(x, y, 0, 16, 16, sprite,
                ((tint >> 16) & 0xFF) / 255.0F, ((tint >> 8) & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F,
                alpha == 0 ? 1.0F : alpha);
    }
}
