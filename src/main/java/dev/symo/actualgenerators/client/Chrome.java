package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * The flat drawing the logistics windows share: a panel, a button, a slot frame, a colour per
 * channel and per network. Nothing here knows what it is drawing for.
 */
final class Chrome {
    static final ResourceLocation SHEET =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "textures/gui/machine.png");
    private static final int CHARGE_U = 176;
    private static final int CHARGE_V = 16;

    private static final int SLOT_SPRITE_U = 176;
    private static final int SLOT_SPRITE_V = 154;
    private static final int SLOT_SPRITE_SIZE = 18;

    static final int PANEL = WindowColours.PANEL;
    /** The progress bar on the window sheet ({@code art/mockups/generate_progress_bar.py}). */
    private static final int BAR_U = 176;
    private static final int BAR_TROUGH_U = 200;
    private static final int WAY_U = 224;
    private static final int PANEL_LIGHT = WindowColours.PANEL_LIGHT;
    private static final int PANEL_DARK = WindowColours.PANEL_DARK;
    private static final int PANEL_EDGE = WindowColours.PANEL_EDGE;

    static final int TEXT = WindowColours.rgb(WindowColours.TEXT);
    static final int BAD = WindowColours.rgb(WindowColours.TEXT_BAD);
    static final int LABEL = WindowColours.rgb(WindowColours.INK_WHITE);

    static final int BUTTON_EDGE = WindowColours.EDGE;
    static final int ON = WindowColours.ON;
    static final int OFF = WindowColours.OFF;
    static final int DARK = WindowColours.ROW;
    static final int STEPPER = WindowColours.STEPPER;
    static final int ACCENT = WindowColours.ACCENT;
    static final int SPREAD = WindowColours.SPREAD;
    static final int WARN = WindowColours.WARN;
    static final int SELECTED_EDGE = WindowColours.PICKED_EDGE;
    static final int HOVER = WindowColours.HOVER;
    /** Under what is typed, behind a picture, under a row in trouble. */
    static final int WELL = WindowColours.WELL;
    static final int INK_DARK = WindowColours.INK_DARK;
    static final int INK_LIGHT = WindowColours.INK_LIGHT;
    static final int BOLT_RED = WindowColours.BOLT_RED;
    static final int DROP_BLUE = WindowColours.DROP_BLUE;
    static final int REDSTONE_RED = WindowColours.REDSTONE_RED;
    static final int TORCH_BROWN = WindowColours.TORCH_BROWN;

    private Chrome() {
    }

    /** A plain vanilla-looking panel, so a window owes the machine sheet nothing. */
    static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, PANEL_EDGE);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, PANEL);
        graphics.fill(x + 1, y + 1, x + width - 2, y + 2, PANEL_LIGHT);
        graphics.fill(x + 1, y + 1, x + 2, y + height - 2, PANEL_LIGHT);
        graphics.fill(x + 2, y + height - 2, x + width - 1, y + height - 1, PANEL_DARK);
        graphics.fill(x + width - 2, y + 2, x + width - 1, y + height - 1, PANEL_DARK);
    }

    /** The frame round a 16x16 slot at the given slot position. */
    static void slotFrame(GuiGraphics graphics, int x, int y) {
        graphics.blit(SHEET, x - 1, y - 1, SLOT_SPRITE_U, SLOT_SPRITE_V, SLOT_SPRITE_SIZE, SLOT_SPRITE_SIZE);
    }

    /** A faded picture of what an empty slot takes. */
    static void slotHint(GuiGraphics graphics, int x, int y, ItemStack picture) {
        graphics.renderFakeItem(picture, x, y);
        graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, WindowColours.GHOST);
    }

    /** The dark hollow a gauge or a bar fills, with its edge a pixel wider all round. */
    static void well(GuiGraphics graphics, int left, int top, MachineLayout.Box fill) {
        int x = left + fill.x();
        int y = top + fill.y();
        graphics.fill(x - 1, y - 1, x + fill.width() + 1, y + fill.height() + 1, BUTTON_EDGE);
        graphics.fill(x, y, x + fill.width(), y + fill.height(), WELL);
    }

    /** A vanilla button in its box. */
    static Button placed(int left, int top, Button.Builder button, MachineLayout.Box box) {
        return button.bounds(left + box.x(), top + box.y(), box.width(), box.height()).build();
    }

    /** A buffer's charge, filled from the bottom; nothing for what holds none. */
    static void charge(GuiGraphics graphics, int left, int top, long stored, long capacity) {
        MachineLayout.Box bar = MachineLayout.ENERGY_FILL;
        int filled = capacity <= 0 ? 0 : (int) (bar.height() * Math.clamp(stored / (double) capacity, 0.0, 1.0));
        if (filled > 0) {
            int gone = bar.height() - filled;
            graphics.blit(SHEET, left + bar.x(), top + bar.y() + gone, CHARGE_U, CHARGE_V + gone, bar.width(), filled);
        }
    }

    /** Where in a list its window stands; nothing for a list that fits. */
    static void scrollbar(GuiGraphics graphics, int left, int top, MachineLayout.Box bar, int at, int total, int shown) {
        int most = total - shown;
        if (most <= 0) {
            return;
        }
        int x = left + bar.x();
        int y = top + bar.y();
        graphics.fill(x, y, x + bar.width(), y + bar.height(), DARK);
        int thumb = Math.max(8, bar.height() * shown / total);
        int from = y + (bar.height() - thumb) * Math.min(at, most) / most;
        graphics.fill(x, from, x + bar.width(), from + thumb, ACCENT);
    }

    /**
     * How far a thing in work is: the bar with stripes that point the way, filled from the left. Every window and every
     * recipe page draws it here.
     */
    static void progress(GuiGraphics graphics, int left, int top, MachineLayout.Box box, double fraction) {
        int x = left + box.x();
        int y = top + box.y();
        graphics.blit(SHEET, x, y, BAR_TROUGH_U, 0, box.width(), box.height());
        int filled = (int) (box.width() * Math.clamp(fraction, 0.0, 1.0));
        if (filled > 0) {
            graphics.blit(SHEET, x, y, BAR_U, 0, filled, box.height());
        }
    }

    /** Where a thing only moves on and nothing is worked at: the way it goes. */
    static void way(GuiGraphics graphics, int left, int top, MachineLayout.Box box) {
        graphics.blit(SHEET, left + box.x(), top + box.y(), WAY_U, 0, box.width(), box.height());
    }

    /** A box with an edge and a fill, lit when the mouse is over it. */
    static void box(GuiGraphics graphics, int left, int top, MachineLayout.Box box, int edge, int fill,
                    int mouseX, int mouseY) {
        int x = left + box.x();
        int y = top + box.y();
        graphics.fill(x, y, x + box.width(), y + box.height(), edge);
        graphics.fill(x + 1, y + 1, x + box.width() - 1, y + box.height() - 1, fill);
        if (isOver(mouseX, mouseY, left, top, box)) {
            graphics.fill(x + 1, y + 1, x + box.width() - 1, y + box.height() - 1, HOVER);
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
        centred(graphics, font, left, top, box, label, LABEL, true);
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

    /** How small a readout that will not fit is drawn before it is cut instead. */
    static final float SQUEEZE = 0.75F;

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

    static boolean isOver(double mouseX, double mouseY, int left, int top, MachineLayout.Box box) {
        return mouseX >= left + box.x() && mouseX < left + box.x() + box.width()
                && mouseY >= top + box.y() && mouseY < top + box.y() + box.height();
    }

    /** The Reset tab's picture, on the pad window and the filter window: an arrow coming round on itself. */
    static final String[] RESET_GLYPH = {
            "..###.#",
            ".#...##",
            "#...###",
            "#......",
            "#.....#",
            ".#...#.",
            "..###.."};

    /**
     * One tab of a window's bay: a small panel hanging off the window's right edge with a 7x7
     * glyph in the middle, lit when {@code fill} is not zero.
     */
    static void bayTab(GuiGraphics graphics, int left, int top, MachineLayout.Box tab, String[] glyph, int fill,
                       boolean hovered) {
        int x = left + tab.x() - 4;
        int y = top + tab.y();
        panel(graphics, x, y, tab.width() + 4, tab.height());
        if (fill != 0) {
            graphics.fill(x + 2, y + 2, x + tab.width() + 2, y + tab.height() - 2, fill);
        }
        glyph(graphics, glyph, left + tab.x() + (tab.width() - 7) / 2, y + (tab.height() - 7) / 2,
                fill != 0 ? inkFor(fill) : INK_DARK);
        if (hovered) {
            graphics.fill(x + 2, y + 2, x + tab.width() + 2, y + tab.height() - 2, HOVER);
        }
    }

    /** A tab of a panel under it: shut it is grey and lights under the mouse, open it is the panel's own and runs into it. */
    static void tab(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean open, int mouseX, int mouseY) {
        box(graphics, left, top, box, BUTTON_EDGE, tabGround(open), open ? -1 : mouseX, open ? -1 : mouseY);
        if (open) {
            swatch(graphics, left + box.x() + 1, top + box.y() + box.height() - 1, box.width() - 2, 2, PANEL);
        }
    }

    /** What a tab's marks stand on. */
    static int tabGround(boolean open) {
        return open ? PANEL : WindowColours.SHUT_TAB;
    }

    /** One of several, or a row of a list that is picked with a click: there is nothing to light on the one that is. */
    static void choice(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean picked, int mouseX, int mouseY) {
        box(graphics, left, top, box, WindowColours.Look.picked(picked), picked ? -1 : mouseX, picked ? -1 : mouseY);
    }

    /** The hollow a number stands in that can be clicked and typed over. */
    static void value(GuiGraphics graphics, int left, int top, MachineLayout.Box box, boolean lit) {
        int x = left + box.x();
        int y = top + box.y();
        swatch(graphics, x, y, box.width(), box.height(), BUTTON_EDGE);
        swatch(graphics, x + 1, y + 1, box.width() - 1, box.height() - 1, WindowColours.VALUE_LIGHT);
        swatch(graphics, x + 1, y + 1, box.width() - 2, box.height() - 2, WindowColours.VALUE);
        if (lit) {
            swatch(graphics, x + 1, y + 1, box.width() - 2, box.height() - 2, HOVER);
        }
    }

    /** A plain piece of one colour: a network's or a channel's sample, a bar that says how a block stands, a chart's column. */
    static void swatch(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        graphics.fill(x, y, x + width, y + height, colour);
    }

    /** What a pad does, up for sending and down for receiving, and the two marks of a stepper. */
    static final String[] UP = {"..#..", ".###.", "#####"};
    static final String[] DOWN = {"#####", ".###.", "..#.."};
    static final String[] MINUS = {".....", ".....", "#####", ".....", "....."};
    static final String[] PLUS = {"..#..", "..#..", "#####", "..#..", "..#.."};

    /** A picture drawn from rows of '#', one pixel per character. */
    static void glyph(GuiGraphics graphics, String[] rows, int x, int y, int colour) {
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                if (rows[row].charAt(column) == '#') {
                    graphics.fill(x + column, y + row, x + column + 1, y + row + 1, colour);
                }
            }
        }
    }

    /** A button's picture where {@link Icons.Icon#in} says it stands; nothing for no picture. */
    static void icon(GuiGraphics graphics, int left, int top, MachineLayout.Box button, @Nullable Icons.Icon icon,
                     int ink) {
        if (icon == null) {
            return;
        }
        MachineLayout.Box at = icon.in(button);
        glyph(graphics, icon.rows(), left + at.x(), top + at.y(), ink);
    }

    /** A button in its colour wearing the picture its menu names, in the ink that reads on that colour. */
    static void iconButton(GuiGraphics graphics, int left, int top, MachineLayout.Box button, int fill,
                           @Nullable Icons.Icon icon, int mouseX, int mouseY) {
        box(graphics, left, top, button, BUTTON_EDGE, fill, mouseX, mouseY);
        icon(graphics, left, top, button, icon, inkFor(fill));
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
            lines.add(line.copy().withStyle(lines.isEmpty() ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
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
     * is {@link #typingGround}. Gate {@code checkTextBoxesAreDressedOneWay} in {@code ./gradlew build}.
     */
    static void dressTextBox(EditBox box, Component hint) {
        dressTextBox(box);
        box.setHint(hint.copy().withColor(WindowColours.rgb(WindowColours.HINT)));
    }

    /** A box that never stands empty for long says nothing while it is. */
    static void dressTextBox(EditBox box) {
        box.setBordered(false);
        box.setTextColor(TYPED);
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

    /** Seven-by-seven pictures of the kinds, by ordinal, for tabs and rows: a chest, a drop, a bolt, a torch's head, a flask. */
    static final String[][] GLYPHS = {
            {
                    ".#####.",
                    "#.....#",
                    "#######",
                    "#..#..#",
                    "#.....#",
                    "#.....#",
                    ".#####."},
            {
                    "...#...",
                    "..###..",
                    ".#####.",
                    "#######",
                    "#######",
                    ".#####.",
                    "..###.."},
            {
                    "....##.",
                    "...##..",
                    "..##...",
                    ".#####.",
                    "...##..",
                    "..##...",
                    ".##...."},
            {
                    "..###..",
                    "..###..",
                    "..###..",
                    ".......",
                    ".......",
                    ".......",
                    "......."},
            {
                    ".#####.",
                    "..#.#..",
                    "..#.#..",
                    ".#...#.",
                    ".#####.",
                    "#######",
                    "#######"}};

    /** The torch's stick, drawn under its head in brown: a red silhouette alone was a second bolt. */
    static final String[] STICK = {
            ".......",
            ".......",
            ".......",
            "...#...",
            "...#...",
            "...#...",
            "...#..."};

    /**
     * A kind's picture with its corner at the given place, on a dark plate two pixels wider all round: the drop, the
     * bolt, the torch and the flask are as bright as the tabs and buttons they stand on.
     */
    static void kindPicture(GuiGraphics graphics, TransferKind kind, int x, int y) {
        graphics.fill(x - 2, y - 2, x + 9, y + 9, WELL);
        if (kind == TransferKind.REDSTONE) {
            glyph(graphics, STICK, x, y, TORCH_BROWN);
        }
        glyph(graphics, GLYPHS[kind.ordinal()], x, y, WindowColours.kindInk(kind));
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

    /** A slot count past three digits, written short so it stays inside the slot: "1.2k", "16k". */
    static String compactCount(long count) {
        if (count >= 1_000_000) {
            // "1.2M", "45M", "3.1G": never rounded up to an amount that is not there.
            long unit = count >= 1_000_000_000 ? 1_000_000_000 : 1_000_000;
            long tenths = count / (unit / 10);
            return (tenths < 100 ? Numbers.tenths(tenths) : Numbers.grouped(count / unit)) + (unit == 1_000_000 ? "M" : "G");
        }
        if (count < 1000) {
            return Numbers.grouped(count);
        }
        if (count < 10_000) {
            return Numbers.decimal(count / 1000.0, 1) + "k";
        }
        return Numbers.grouped(count / 1000) + "k";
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
            lines.add(Component.translatable("gui.actualgenerators.cycle.hint").withStyle(ChatFormatting.DARK_GRAY));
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
        } else if (!entry.item().isEmpty()) {
            graphics.renderFakeItem(entry.item(), x, y);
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
        Font font = Minecraft.getInstance().font;
        String text = Numbers.scaled(keep);
        float scale = Math.min(1, 16F / font.width(text));
        graphics.pose().pushPose();
        graphics.pose().translate(x + 17 - font.width(text) * scale, y + 17 - 8 * scale, 200);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, WindowColours.INK_WHITE, true);
        graphics.pose().popPose();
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
