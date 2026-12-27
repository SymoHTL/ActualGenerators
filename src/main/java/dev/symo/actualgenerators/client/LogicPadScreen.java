package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.BoxLeft;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.ImportPadConfigPayload;
import dev.symo.actualgenerators.network.SetChannelNamePayload;
import dev.symo.actualgenerators.network.SetPadLabelPayload;
import dev.symo.actualgenerators.network.SetPadNumberPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/**
 * The pad's window, drawn from the job it does.
 *
 * <p>Along the top the label box and the three upgrade slots; under them the palette of sixteen
 * channels, each cell the channel's colour with a triangle for what this pad sends and receives
 * on it, the chosen one standing taller; under that the band with the channel's name, which a
 * click opens for typing. Then four tabs, one per kind, each with a box that says whether the
 * channel carries the kind, and the panel the open tab joins: In, Out and Push, under each the
 * button for the redstone mode it listens to and beside them the one for the spread, the Filter
 * slot, the four numbers with their steppers, and the rate they make. The network line sits where the inventory's caption
 * was. The redstone tab trades Push for the three sources and drops the spread.
 *
 * <p>No text is drawn here but through {@link Chrome#drawLine}: every line is the menu's, with the
 * box it must stay in, so {@code PadWindowTests.everyLineOfThePadWindowFits} sees what is drawn
 * (and {@code checkPadWindowTextIsFitted} in the build refuses a {@code drawString} in this file).
 *
 * <p>A left click does the thing. A right click is the bigger step on a stepper, the choice
 * before on a button that cycles and leaving on the network line, nothing else. A click on a number opens it for typing, with sums and
 * suffixes ({@code 400k}, {@code 64*3}); Enter sets it, Escape leaves it.
 */
public class LogicPadScreen extends AbstractContainerScreen<LogicPadMenu> {

    private static final String[] EXPORT_GLYPH = {
            "...#...",
            "..###..",
            ".#.#.#.",
            "...#...",
            "...#...",
            "#.....#",
            "#######"};
    private static final String[] IMPORT_GLYPH = {
            "...#...",
            "...#...",
            "...#...",
            ".#.#.#.",
            "..###..",
            "#..#..#",
            "#######"};
    private static final String[] GUIDE_GLYPH = {
            "..###..",
            ".#...#.",
            ".....#.",
            "....#..",
            "...#...",
            ".......",
            "...#..."};
    /** The Guide tab is there only in a game with GuideME; the guide is never needed. */
    private static final boolean HAS_GUIDE = net.neoforged.fml.ModList.get().isLoaded("guideme");
    private static final String[] PAUSE_GLYPH = {
            ".##.##.",
            ".##.##.",
            ".##.##.",
            ".##.##.",
            ".##.##.",
            ".##.##.",
            ".##.##."};
    private static final String[] PLAY_GLYPH = {
            ".#.....",
            ".##....",
            ".###...",
            ".####..",
            ".###...",
            ".##....",
            ".#....."};
    static final String[] CHECK_GLYPH = {
            "....#",
            "...#.",
            "#.#..",
            ".#..."};
    static final String[] PENCIL_GLYPH = {
            "...##",
            "..#.#",
            ".#.#.",
            "#.#..",
            "##..."};
    /** Push: a double chevron, what comes in goes straight on. */
    private static final String[] PUSH_GLYPH = {
            "#.#..",
            ".#.#.",
            "..#.#",
            ".#.#.",
            "#.#.."};
    /** The spread strip's caption: one line forking into three. */
    private static final String[] FORK_GLYPH = {
            "...#...",
            "...#...",
            "...#...",
            "..#.#..",
            ".#...#.",
            "#.....#",
            "......."};
    /** One picture per redstone mode, by ordinal: a flat line, a lit dot, an unlit ring, a cross. */
    private static final String[][] REDSTONE_ICONS = {
            {
                    ".....",
                    ".....",
                    "#####",
                    ".....",
                    "....."},
            {
                    ".###.",
                    "#####",
                    "#####",
                    "#####",
                    ".###."},
            {
                    ".###.",
                    "#...#",
                    "#...#",
                    "#...#",
                    ".###."},
            {
                    "#...#",
                    ".#.#.",
                    "..#..",
                    ".#.#.",
                    "#...#"}};

    /** A redstone button's picture: the torch, a gap, the mode's seven-wide chip. */
    private static final int REDSTONE_ART_WIDTH = 17;
    /** The chosen palette cell stands this much taller than the rest, down into the band. */
    private static final int SELECTED_DROP = 3;

    /** The number being typed, while one is; or the label or the channel's name, by {@link #editing}. */
    private @Nullable EditBox editor;
    private int editing = -1;
    private static final int EDIT_LABEL = -2;
    private static final int EDIT_CHANNEL = -3;
    private static final int SUGGESTIONS = 6;
    /** A label the network already knows, typed or picked: the two-way question stands until it is answered. */
    private @Nullable String chosenLabel;
    /** The banner counts the player has already looked at, packed; the banner hides until they change. */
    private int bannerSeen;
    /** Reset, Import over a pad that has something set, and leaving the network ask before they do it. */
    private final SecondPress asked = new SecondPress();
    /** What stood in the box when it opened, and whether what stands in it now was refused. */
    private String openedWith = "";
    private boolean refused;

    public LogicPadScreen(LogicPadMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = LogicPadMenu.WIDTH;
        this.imageHeight = LogicPadMenu.HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        editor = null;
        editing = -1;
        chosenLabel = null;
        asked.forget();
        refused = false;
    }

    /** The box that is being typed in is up again after it, with what was typed. */
    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        int typing = editing;
        String chosen = chosenLabel;
        TypedText.keep(this, () -> {
            super.resize(minecraft, width, height);
            if (typing == EDIT_LABEL) {
                openLabelEditor();
            } else if (typing == EDIT_CHANNEL) {
                openChannelEditor();
            } else if (typing >= 0) {
                openEditor(typing);
            }
        });
        chosenLabel = chosen;
    }

    /** No title and no "Inventory": the label box stands where the one would be, the network line where the other was. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Raised above the slot items and every shadowed string, the way MachineScreen lifts its overlay.
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        drawLabelList(graphics, mouseX, mouseY);
        graphics.pose().popPose();
        if (editing == EDIT_LABEL) {
            return; // The popover has the window: nothing under it explains itself while it is up.
        }
        List<Component> lines = tooltipAt(mouseX, mouseY);
        if (refused && editor != null && editing >= 0) {
            Chrome.sayWhatFits(graphics, font, editor, LogicPadMenu.whatFits(editing));
        } else if (!lines.isEmpty()) {
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Chrome.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
        MachineLayout.Box panel = LogicPadMenu.LINK_PANEL;
        Chrome.box(graphics, leftPos, topPos, panel, Chrome.BUTTON_EDGE, Chrome.PANEL, -1, -1);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
            }
        }
        // Empty slots show a faded picture of what they take, so none is a mystery.
        for (Slot slot : menu.slots) {
            if (slot.isActive() && !slot.hasItem()) {
                if (slot instanceof LogicPadMenu.FilterSlot) {
                    hint(graphics, slot, ModItems.FILTER.toStack());
                } else if (slot instanceof LogicPadMenu.UpgradeSlot) {
                    hint(graphics, slot, ModItems.IRON_TIER_UPGRADE.toStack());
                }
            }
        }

        PadFace pad = menu.face();
        drawBand(graphics, mouseX, mouseY);
        drawPalette(graphics, pad, mouseX, mouseY);
        drawTabs(graphics, pad, mouseX, mouseY);
        drawRoles(graphics, mouseX, mouseY);
        drawStrips(graphics, mouseX, mouseY);
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            drawField(graphics, field, mouseX, mouseY);
        }
        line(graphics, menu.rateLine());
        drawNetwork(graphics, mouseX, mouseY);
        drawLabelBox(graphics, mouseX, mouseY);
        drawBay(graphics, mouseX, mouseY);
    }

    /** A line of the menu's, drawn where it belongs; returns where its run starts. */
    private int line(GuiGraphics graphics, PadWindowText.Line line) {
        return Chrome.drawLine(graphics, font, leftPos, topPos, line);
    }

    private void glyph(GuiGraphics graphics, String[] rows, int x, int y, int colour) {
        Chrome.glyph(graphics, rows, leftPos + x, topPos + y, colour);
    }

    // ------------------------------------------------------------------ the label box and the bay

    private void drawLabelBox(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = LogicPadMenu.LABEL_BOX;
        if (editing == EDIT_LABEL) {
            Chrome.typingGround(graphics, leftPos, topPos, box);
        } else {
            PadWindowText.Line words = menu.labelLine(showsBanner());
            Chrome.box(graphics, leftPos, topPos, box, Chrome.BUTTON_EDGE, words.tone().ground, mouseX, mouseY);
            line(graphics, words);
        }
        glyph(graphics, Chrome.DOWN, box.x() + box.width() - 8, box.y() + 5, WindowColours.INK_UNLIT);
    }

    private boolean showsBanner() {
        int banner = menu.missingFilters();
        return banner != 0 && banner != bannerSeen;
    }

    /**
     * Under the open label box, on a panel of its own over the palette: the network's labels that
     * start with what is typed, the hovered one lit, or the two-way question with the label named
     * over it. Nothing under the panel can be seen or reached while it is up.
     */
    private void drawLabelList(GuiGraphics graphics, int mouseX, int mouseY) {
        if (editing != EDIT_LABEL || editor == null) {
            return;
        }
        if (chosenLabel != null) {
            MachineLayout.Box last = LogicPadMenu.LABEL_PUSH_BUTTON;
            popoverPanel(graphics, last.y() + last.height());
            line(graphics, PadWindowText.labelCaption(LogicPadMenu.LABEL_CAPTION, chosenLabel));
            popoverButton(graphics, LogicPadMenu.LABEL_PULL_BUTTON, Chrome.ACCENT, "gui.actualgenerators.link.label.pull", mouseX, mouseY);
            popoverButton(graphics, LogicPadMenu.LABEL_PUSH_BUTTON, Chrome.STEPPER, "gui.actualgenerators.link.label.push", mouseX, mouseY);
            return;
        }
        List<String> rows = suggestions();
        MachineLayout.Box last = LogicPadMenu.labelRow(Math.max(0, rows.size() - 1));
        popoverPanel(graphics, last.y() + last.height());
        if (rows.isEmpty()) {
            line(graphics, PadWindowText.labelNone(LogicPadMenu.labelRowText(0), !menu.labels().isEmpty()));
            return;
        }
        for (int index = 0; index < rows.size(); index++) {
            MachineLayout.Box row = LogicPadMenu.labelRow(index);
            boolean hovered = over(mouseX, mouseY, row);
            Chrome.box(graphics, leftPos, topPos, row, hovered ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    hovered ? Chrome.ACCENT : Chrome.DARK, mouseX, mouseY);
            line(graphics, PadWindowText.labelRow(LogicPadMenu.labelRowText(index), rows.get(index)));
        }
    }

    /** The popover's own panel: from under the label box down to {@code bottom} (window-relative), a little wider than its rows. */
    private void popoverPanel(GuiGraphics graphics, int bottom) {
        MachineLayout.Box box = LogicPadMenu.LABEL_BOX;
        int top = box.y() + box.height() - 1;
        Chrome.panel(graphics, leftPos + box.x() - 3, topPos + top, box.width() + 6, bottom - top + 3);
    }

    private void popoverButton(GuiGraphics graphics, MachineLayout.Box box, int fill, String key, int mouseX, int mouseY) {
        boolean hovered = over(mouseX, mouseY, box);
        Chrome.box(graphics, leftPos, topPos, box, hovered ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
        line(graphics, PadWindowText.popover(LogicPadMenu.buttonText(box), key));
    }

    /** The network's labels that start with what is typed (every one while nothing is), at most six. */
    private List<String> suggestions() {
        String typed = editor == null ? "" : editor.getValue().strip().toLowerCase(Locale.ROOT);
        List<String> rows = new ArrayList<>();
        for (String label : menu.labels()) {
            if (rows.size() < SUGGESTIONS && label.toLowerCase(Locale.ROOT).startsWith(typed)) {
                rows.add(label);
            }
        }
        return rows;
    }

    private static Component bannerText(int filters) {
        return Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.filters", filters), Numbers.grouped(filters));
    }

    private void drawBay(GuiGraphics graphics, int mouseX, int mouseY) {
        bayTab(graphics, LogicPadMenu.EXPORT_TAB, EXPORT_GLYPH, 0, mouseX, mouseY);
        bayTab(graphics, LogicPadMenu.IMPORT_TAB, IMPORT_GLYPH, armed(LogicPadMenu.PRESS_IMPORT) ? WindowColours.ARMED : 0, mouseX, mouseY);
        boolean paused = menu.paused();
        bayTab(graphics, LogicPadMenu.PAUSE_TAB, paused ? PLAY_GLYPH : PAUSE_GLYPH, paused ? Chrome.WARN : 0, mouseX, mouseY);
        bayTab(graphics, LogicPadMenu.RESET_TAB, Chrome.RESET_GLYPH, armed(LogicPadMenu.BUTTON_RESET) ? WindowColours.ARMED : 0, mouseX, mouseY);
        if (HAS_GUIDE) {
            bayTab(graphics, LogicPadMenu.GUIDE_TAB, GUIDE_GLYPH, 0, mouseX, mouseY);
        }
    }

    private void bayTab(GuiGraphics graphics, MachineLayout.Box tab, String[] glyph, int fill, int mouseX, int mouseY) {
        Chrome.bayTab(graphics, leftPos, topPos, tab, glyph, fill, over(mouseX, mouseY, tab));
    }

    private boolean armed(int button) {
        return Chrome.isArmed(asked, button);
    }

    private void hint(GuiGraphics graphics, Slot slot, ItemStack ghost) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 0.3F);
        graphics.renderFakeItem(ghost, leftPos + slot.x, topPos + slot.y);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ the channel

    /**
     * Sixteen cells: the colour, faded while the channel carries nothing, a triangle up when this
     * pad sends on it and one down when it receives. The chosen cell stands taller, framed white,
     * and reaches into the band under it.
     */
    private void drawPalette(GuiGraphics graphics, @Nullable PadFace pad, int mouseX, int mouseY) {
        int chosen = menu.activeChannel();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            MachineLayout.Box cell = LogicPadMenu.channelCell(channel);
            int colour = menu.channelKinds(channel) == 0 ? Chrome.dim(Chrome.channelColour(channel)) : Chrome.channelColour(channel);
            boolean selected = channel == chosen;
            MachineLayout.Box drawn = selected
                    ? new MachineLayout.Box(cell.name(), cell.x(), cell.y(), cell.width(), cell.height() + SELECTED_DROP)
                    : cell;
            Chrome.box(graphics, leftPos, topPos, drawn, selected ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    colour, mouseX, mouseY);
            LogicPadMenu.Arrows arrows = menu.arrows(channel);
            int ink = Chrome.inkFor(colour);
            if (arrows.sends()) {
                glyph(graphics, Chrome.UP, cell.x() + 2, cell.y() + 2, arrowInk(arrows.sendsHeld(), ink, colour));
            }
            if (arrows.receives()) {
                glyph(graphics, Chrome.DOWN, cell.x() + 2, cell.y() + 9, arrowInk(arrows.receivesHeld(), ink, colour));
            }
        }
    }

    /** The band: the channel's colour as a swatch, its name, a pencil; or, while it is typed, the editor. */
    private void drawBand(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box band = LogicPadMenu.CHANNEL_BAND;
        boolean nameable = menu.isLinked() && menu.mayChangeNetwork();
        Chrome.box(graphics, leftPos, topPos, band, Chrome.BUTTON_EDGE, Chrome.DARK, nameable ? mouseX : -1, nameable ? mouseY : -1);
        Chrome.swatch(graphics, leftPos + band.x() + 1, topPos + band.y() + 1, 5, band.height() - 2, Chrome.channelColour(menu.activeChannel()));
        if (editing == EDIT_CHANNEL) {
            MachineLayout.Box text = LogicPadMenu.BAND_TEXT;
            Chrome.swatch(graphics, leftPos + text.x() - 1, topPos + band.y() + 1, text.width() + 2, band.height() - 2, Chrome.WELL);
            return;
        }
        line(graphics, menu.bandLine());
        if (nameable) {
            glyph(graphics, PENCIL_GLYPH, band.x() + band.width() - 7, band.y() + 3, WindowColours.INK_ASIDE);
        }
    }

    /**
     * One tab per kind: light and joined to the panel when open, grey when not. On each, the box
     * that says whether the channel carries the kind (ticked in the network's colour), the kind's
     * picture, and a triangle for each way this pad moves it on this channel.
     */
    private void drawTabs(GuiGraphics graphics, @Nullable PadFace pad, int mouseX, int mouseY) {
        int channel = menu.activeChannel();
        for (TransferKind kind : LogicPadMenu.tabs()) {
            MachineLayout.Box box = LogicPadMenu.tabButton(kind);
            boolean open = kind == menu.activeKind();
            int fill = Chrome.tabGround(open);
            Chrome.tab(graphics, leftPos, topPos, box, open, mouseX, mouseY);
            int ink = Chrome.inkFor(fill);
            int x = box.x();
            int y = box.y();
            Chrome.kindPicture(graphics, kind, leftPos + x + LogicPadMenu.tabGlyph(), topPos + y + 3);
            LogicPadMenu.Arrows arrows = menu.arrows(channel, kind);
            if (arrows.sends()) {
                glyph(graphics, Chrome.UP, x + LogicPadMenu.tabArrow(), y + 3, arrowInk(arrows.sendsHeld(), ink, fill));
            }
            if (arrows.receives()) {
                glyph(graphics, Chrome.DOWN, x + LogicPadMenu.tabArrow(), y + 8, arrowInk(arrows.receivesHeld(), ink, fill));
            }

            MachineLayout.Box carry = LogicPadMenu.carryBox(kind);
            boolean carried = menu.channelCarries(channel, kind);
            int carryFill = carried ? networkFill() : Chrome.DARK;
            Chrome.box(graphics, leftPos, topPos, carry, Chrome.BUTTON_EDGE, carryFill, mouseX, mouseY);
            if (carried) {
                glyph(graphics, CHECK_GLYPH, carry.x() + 2, carry.y() + 3, Chrome.inkFor(carryFill));
            }
        }
    }

    /** A triangle's ink: halfway to what it stands on while the pad is paused, or waits for its signal, that way. */
    private static int arrowInk(boolean held, int ink, int ground) {
        return held ? WindowColours.between(ink, ground) : ink;
    }

    /** The network's colour once there is one, the accent before that. */
    private int networkFill() {
        PadFace pad = menu.face();
        return pad != null && pad.isLinked() ? Chrome.networkColour(pad.networkColour()) : Chrome.ACCENT;
    }

    // ------------------------------------------------------------------ the open tab

    /** In, Out and Push, green in a white edge when on; on the redstone tab the three sources stand where Push would. */
    private void drawRoles(GuiGraphics graphics, int mouseX, int mouseY) {
        PadChannel link = menu.link();
        role(graphics, LogicPadMenu.BUTTON_INSERT, mouseX, mouseY);
        role(graphics, LogicPadMenu.BUTTON_EXTRACT, mouseX, mouseY);
        if (menu.activeKind() != TransferKind.REDSTONE) {
            role(graphics, LogicPadMenu.BUTTON_PUSH, mouseX, mouseY);
            return;
        }
        SignalSource picked = link == null ? SignalSource.SIGNAL : link.signalSource();
        for (SignalSource source : SignalSource.values()) {
            boolean on = source == picked;
            PadWindowText.Line letters = menu.sourceLine(source);
            Chrome.box(graphics, leftPos, topPos, LogicPadMenu.sourceSegment(source),
                    on ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, on ? Chrome.STEPPER : letters.tone().ground, mouseX, mouseY);
            line(graphics, letters);
        }
    }

    private void role(GuiGraphics graphics, int button, int mouseX, int mouseY) {
        MachineLayout.Box box = LogicPadMenu.roleButton(button);
        Chrome.box(graphics, leftPos, topPos, box, menu.roleLook(button), mouseX, mouseY);
        int x = line(graphics, LogicPadMenu.roleLine(button));
        int y = topPos + box.y();
        int ink = WindowColours.INK_WHITE;
        switch (button) {
            case LogicPadMenu.BUTTON_INSERT -> Chrome.glyph(graphics, Chrome.DOWN, x, y + 5, ink);
            case LogicPadMenu.BUTTON_EXTRACT -> Chrome.glyph(graphics, Chrome.UP, x, y + 4, ink);
            default -> Chrome.glyph(graphics, PUSH_GLYPH, x, y + 3, ink);
        }
    }

    /**
     * Under each role the button for the redstone mode it listens to (a torch, and the mode's
     * picture on its colour), then, not on the redstone tab, the spread's: buttons that cycle.
     */
    private void drawStrips(GuiGraphics graphics, int mouseX, int mouseY) {
        TransferKind kind = menu.activeKind();
        for (PadAction action : PadAction.values()) {
            if (!LogicPadMenu.hasAction(kind, action)) {
                continue;
            }
            MachineLayout.Box box = LogicPadMenu.redstoneButton(action);
            RedstoneMode mode = menu.redstoneMode(action);
            // A role that is off keeps its mode and shows it unlit.
            boolean on = menu.roleOn(action);
            Chrome.box(graphics, leftPos, topPos, box, Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
            int x = box.x() + (box.width() - REDSTONE_ART_WIDTH) / 2;
            int y = box.y() + 2;
            glyph(graphics, Chrome.STICK, x, y, Chrome.TORCH_BROWN);
            glyph(graphics, Chrome.GLYPHS[TransferKind.REDSTONE.ordinal()], x, y, on ? Chrome.REDSTONE_RED : WindowColours.INK_UNLIT);
            int chip = on ? Chrome.redstoneColour(mode) : Chrome.DARK;
            Chrome.swatch(graphics, leftPos + x + 10, topPos + y, 7, 7, chip);
            glyph(graphics, REDSTONE_ICONS[mode.ordinal()], x + 11, y + 1, on ? Chrome.inkFor(chip) : WindowColours.INK_UNLIT);
        }
        if (kind == TransferKind.REDSTONE) {
            return;
        }
        MachineLayout.Box spread = LogicPadMenu.SPREAD_BUTTON;
        Chrome.box(graphics, leftPos, topPos, spread, Chrome.BUTTON_EDGE, Chrome.SPREAD, mouseX, mouseY);
        glyph(graphics, FORK_GLYPH, spread.x() + 3, spread.y() + 3, Chrome.inkFor(Chrome.SPREAD));
        line(graphics, menu.spreadLine());
    }

    /**
     * A number: its caption, a minus, its value sunk in a box, a plus. While it is typed, the
     * editor takes the caption's room and the minus's too: a sum needs more than a value's width.
     */
    private void drawField(GuiGraphics graphics, int field, int mouseX, int mouseY) {
        if (!LogicPadMenu.fieldApplies(field, menu.activeKind())) {
            return;
        }
        if (menu.canNudge(field, false)) {
            MachineLayout.Box minus = LogicPadMenu.fieldMinus(field);
            Chrome.box(graphics, leftPos, topPos, minus, Chrome.BUTTON_EDGE, Chrome.PANEL, mouseX, mouseY);
            glyph(graphics, Chrome.MINUS, minus.x() + 2, minus.y() + 4, WindowColours.TEXT);
        }
        if (menu.canNudge(field, true)) {
            MachineLayout.Box plus = LogicPadMenu.fieldPlus(field);
            Chrome.box(graphics, leftPos, topPos, plus, Chrome.BUTTON_EDGE, Chrome.PANEL, mouseX, mouseY);
            glyph(graphics, Chrome.PLUS, plus.x() + 2, plus.y() + 4, WindowColours.TEXT);
        }

        MachineLayout.Box caption = LogicPadMenu.fieldCaption(field);
        MachineLayout.Box value = LogicPadMenu.fieldValue(field);
        if (editing == field && editor != null) {
            Chrome.typingGround(graphics, leftPos, topPos, new MachineLayout.Box(value.name(), caption.x(), value.y(),
                    value.x() + value.width() - caption.x(), value.height()));
            return;
        }
        line(graphics, menu.captionLine(field));
        Chrome.value(graphics, leftPos, topPos, value, overAny(mouseX, mouseY, value, caption));
        line(graphics, menu.valueLine(field));
    }

    /** The network line is a button in the network's colour, red out of reach, and an outlined warning without one. */
    private void drawNetwork(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean leaving = menu.isLinked() && armed(LogicPadMenu.BUTTON_NETWORK_LEAVE);
        Chrome.box(graphics, leftPos, topPos, LogicPadMenu.NETWORK_BUTTON,
                leaving ? WindowColours.Look.ARMED : menu.networkLook(), mouseX, mouseY);
        line(graphics, leaving ? LogicPadMenu.leaveLine() : menu.networkLine());
    }

    private static Component kindName(@Nullable TransferKind kind) {
        return Component.translatable(kind == null
                ? "gui.actualgenerators.link.kind.none"
                : "gui.actualgenerators.link.kind." + kind.name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ typing

    private void openEditor(int field) {
        closeEditor();
        MachineLayout.Box caption = LogicPadMenu.fieldCaption(field);
        MachineLayout.Box value = LogicPadMenu.fieldValue(field);
        int width = value.x() + value.width() - caption.x() - 6;
        EditBox box = new EditBox(font, leftPos + caption.x() + 3, topPos + value.y() + 3, width, 9,
                Component.translatable("gui.actualgenerators.link.caption." + switch (field) {
                    case LogicPadMenu.FIELD_KEEP -> "keep";
                    case LogicPadMenu.FIELD_AMOUNT -> "amount";
                    case LogicPadMenu.FIELD_PRIORITY -> "priority";
                    default -> "delay";
                }));
        Chrome.dressTextBox(box);
        box.setMaxLength(32);
        box.setValue(Numbers.unmarked(menu.fieldValueOf(field)));
        // Everything selected, so typing replaces the old number; the colour comes back on a change.
        box.setCursorPosition(box.getValue().length());
        box.setHighlightPos(0);
        box.setResponder(text -> {
            box.setTextColor(Chrome.TYPED);
            refused = false;
        });
        openedWith = box.getValue();
        editor = addRenderableWidget(box);
        setFocused(box);
        editing = field;
    }

    private void closeEditor() {
        if (editor != null) {
            removeWidget(editor);
            editor = null;
        }
        editing = -1;
        chosenLabel = null;
        refused = false;
    }

    /** The band opens for typing the channel's name, for the whole network; Enter sends it, nothing typed clears it. */
    private void openChannelEditor() {
        closeEditor();
        MachineLayout.Box text = LogicPadMenu.BAND_TEXT;
        EditBox field = new EditBox(font, leftPos + text.x(), topPos + text.y(), text.width(), 9,
                Component.translatable("gui.actualgenerators.link.band.unnamed", PadWindowText.colourName(menu.activeChannel())));
        Chrome.dressTextBox(field);
        field.setMaxLength(ChannelSettings.MAX_NAME_LENGTH);
        field.setTextColor(WindowColours.TEXT_NAME);
        field.setValue(menu.channelName(menu.activeChannel()));
        openedWith = field.getValue();
        field.setCursorPosition(field.getValue().length());
        field.setHighlightPos(0);
        editor = addRenderableWidget(field);
        setFocused(field);
        editing = EDIT_CHANNEL;
    }

    /** The label box opens for typing, the network's labels listed under it; Enter is {@link #commitLabel}. */
    private void openLabelEditor() {
        closeEditor();
        MachineLayout.Box box = LogicPadMenu.LABEL_BOX;
        EditBox field = new EditBox(font, leftPos + box.x() + 3, topPos + box.y() + 2, box.width() - 14, 9,
                Component.translatable("gui.actualgenerators.link.label"));
        Chrome.dressTextBox(field, PadWindowText.labelHint().fit(font::width));
        field.setMaxLength(LinkNetworkManager.MAX_LABEL_LENGTH);
        field.setTextColor(WindowColours.TEXT_NAME);
        field.setValue(menu.label());
        openedWith = field.getValue();
        field.setCursorPosition(field.getValue().length());
        field.setHighlightPos(0);
        field.setResponder(text -> chosenLabel = null);
        editor = addRenderableWidget(field);
        setFocused(field);
        editing = EDIT_LABEL;
        chosenLabel = null;
    }

    /**
     * Enter in the label box. Nothing typed takes the label off; a label the network does not
     * know is this pad's from now on; one it does know asks which way the settings go, and Enter
     * on the question takes the label's, the answer that changes only this pad. The same is sent of a
     * label this window has not heard of: somebody may have made it since, and their pads keep theirs.
     */
    private void commitLabel() {
        if (editor == null) {
            return;
        }
        if (chosenLabel != null) {
            sendLabel(chosenLabel, false);
            return;
        }
        String typed = editor.getValue().strip();
        if (typed.isEmpty() || !typed.equals(menu.label()) && !menu.labels().contains(typed)) {
            sendLabel(typed, false);
            return;
        }
        pickLabel(typed);
    }

    /** A label the network knows: the pad's own again is nothing to ask about; another one is the two-way question. */
    private void pickLabel(String label) {
        if (label.equals(menu.label())) {
            closeEditor();
            return;
        }
        if (editor != null) {
            editor.setValue(label);
        }
        chosenLabel = label;
    }

    private void sendLabel(String label, boolean push) {
        PacketDistributor.sendToServer(new SetPadLabelPayload(menu.containerId, label, push));
        menu.labelGiven(label);
        closeEditor();
    }

    /** A click while the label box is open: a row of its list, one of the two answers, or none of the list's business. */
    private boolean clickLabelList(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        if (chosenLabel != null) {
            if (over(mouseX, mouseY, LogicPadMenu.LABEL_PULL_BUTTON)) {
                sendLabel(chosenLabel, false);
                return true;
            }
            if (over(mouseX, mouseY, LogicPadMenu.LABEL_PUSH_BUTTON)) {
                sendLabel(chosenLabel, true);
                return true;
            }
            return false;
        }
        List<String> rows = suggestions();
        for (int index = 0; index < rows.size(); index++) {
            if (over(mouseX, mouseY, LogicPadMenu.labelRow(index))) {
                pickLabel(rows.get(index));
                return true;
            }
        }
        return false;
    }

    /**
     * The box that is typed in is left ({@link BoxLeft}). What was typed, worked out, goes to the server; by a click
     * only what the player changed, since a number set again as it is stops following the tier. A label the network
     * knows is asked about first, and a click beside that question leaves everything as it was.
     */
    private void leaveEditor(BoxLeft how) {
        if (editor == null) {
            return;
        }
        String typed = editor.getValue();
        boolean takes = how == BoxLeft.ENTER || !typed.equals(openedWith) && chosenLabel == null;
        if (editing == EDIT_LABEL) {
            if (takes && how.takes(true)) {
                commitLabel();
            } else {
                closeEditor();
            }
            return;
        }
        if (editing == EDIT_CHANNEL) {
            if (takes && how.takes(true)) {
                PacketDistributor.sendToServer(new SetChannelNamePayload(menu.containerId, menu.activeChannel(), typed.strip()));
            }
            closeEditor();
            return;
        }
        OptionalLong value = LogicPadMenu.typed(editing, menu.activeKind(), typed);
        if (takes && how.takes(value.isPresent())) {
            PacketDistributor.sendToServer(new SetPadNumberPayload(menu.containerId, editing, value.getAsLong()));
        }
        if (how.shuts(value.isPresent())) {
            closeEditor();
        } else {
            editor.setTextColor(Chrome.TYPED_BAD);
            refused = true;
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (editor != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                leaveEditor(BoxLeft.ENTER);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                leaveEditor(BoxLeft.ESCAPE);
                return true;
            }
            if (key == GLFW.GLFW_KEY_TAB && editing == EDIT_LABEL) {
                // Tab takes the first suggestion into the box, as an address bar would.
                List<String> rows = suggestions();
                if (!rows.isEmpty()) {
                    editor.setValue(rows.get(0));
                }
                return true;
            }
            // Every other key is the editor's, the inventory key included.
            editor.keyPressed(key, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return editor != null ? editor.charTyped(character, modifiers) : super.charTyped(character, modifiers);
    }

    // ------------------------------------------------------------------ tooltips

    /** The Filter in the open slot says that a right click opens it. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (menu.opensFilter() && hoveredSlot != null && hoveredSlot == menu.openFilterSlot()) {
            lines.add(hint("gui.actualgenerators.link.filter.slot.open"));
        }
        return lines;
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        if (editing == EDIT_LABEL) {
            return List.of();
        }
        if (over(mouseX, mouseY, LogicPadMenu.LABEL_BOX)) {
            if (showsBanner()) {
                return List.of(bannerText(menu.missingFilters()), hint("gui.actualgenerators.link.label.banner.hint"));
            }
            return List.of(menu.label().isEmpty()
                    ? Component.translatable("gui.actualgenerators.link.label")
                    : Component.literal(menu.label()), hint("gui.actualgenerators.link.label.hint"));
        }
        if (over(mouseX, mouseY, LogicPadMenu.EXPORT_TAB)) {
            return List.of(Component.translatable("gui.actualgenerators.link.export"), hint("gui.actualgenerators.link.export.hint"));
        }
        if (over(mouseX, mouseY, LogicPadMenu.IMPORT_TAB)) {
            return armed(LogicPadMenu.PRESS_IMPORT) ? Chrome.askedAgain(menu, LogicPadMenu.PRESS_IMPORT)
                    : List.of(Component.translatable("gui.actualgenerators.link.import"), hint("gui.actualgenerators.link.import.hint"));
        }
        if (over(mouseX, mouseY, LogicPadMenu.PAUSE_TAB)) {
            return menu.paused()
                    ? List.of(tr("pause.paused").withStyle(ChatFormatting.RED), hint("gui.actualgenerators.link.pause.paused.hint"))
                    : List.of(tr("pause.running"), hint("gui.actualgenerators.link.pause.running.hint"));
        }
        if (over(mouseX, mouseY, LogicPadMenu.RESET_TAB)) {
            return armed(LogicPadMenu.BUTTON_RESET) ? Chrome.askedAgain(menu, LogicPadMenu.BUTTON_RESET)
                    : List.of(tr("reset"), hint("gui.actualgenerators.link.reset.hint"));
        }
        if (HAS_GUIDE && over(mouseX, mouseY, LogicPadMenu.GUIDE_TAB)) {
            return List.of(Component.translatable("gui.actualgenerators.link.guide"), hint("gui.actualgenerators.link.guide.hint"));
        }
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            if (over(mouseX, mouseY, LogicPadMenu.channelCell(channel))) {
                return channelTooltip(channel);
            }
        }
        if (editing != EDIT_CHANNEL && over(mouseX, mouseY, LogicPadMenu.CHANNEL_BAND)) {
            return bandTooltip();
        }
        for (TransferKind kind : LogicPadMenu.tabs()) {
            if (over(mouseX, mouseY, LogicPadMenu.carryHit(kind))) {
                return carryTooltip(kind);
            }
            if (over(mouseX, mouseY, LogicPadMenu.tabButton(kind))) {
                return tabTooltip(kind);
            }
        }
        if (hoveredSlot instanceof LogicPadMenu.FilterSlot && hoveredSlot.isActive() && !hoveredSlot.hasItem()) {
            boolean stock = menu.activeKind() == TransferKind.REDSTONE;
            return List.of(Component.translatable(stock
                            ? "gui.actualgenerators.link.filter.slot.stock" : "gui.actualgenerators.link.filter.slot"),
                    hint(stock ? "gui.actualgenerators.link.filter.slot.stock.hint" : "gui.actualgenerators.link.filter.slot.hint"));
        }

        TransferKind kind = menu.activeKind();
        PadChannel link = menu.link();
        if (over(mouseX, mouseY, LogicPadMenu.INSERT_BUTTON)) {
            return roleTooltip("insert", link != null && link.insertEnabled(), null);
        }
        if (over(mouseX, mouseY, LogicPadMenu.EXTRACT_BUTTON)) {
            return roleTooltip("extract", link != null && link.extractEnabled(), null);
        }
        if (kind != TransferKind.REDSTONE && over(mouseX, mouseY, LogicPadMenu.PUSH_BUTTON)) {
            return roleTooltip("push", link != null && link.pushEnabled(), tr("push.free"));
        }
        if (kind == TransferKind.REDSTONE) {
            SignalSource picked = link == null ? SignalSource.SIGNAL : link.signalSource();
            for (SignalSource source : SignalSource.values()) {
                if (over(mouseX, mouseY, LogicPadMenu.sourceSegment(source))) {
                    return List.of(tr("source", Component.translatable(source.translationKey())),
                            segmentHint(source == picked));
                }
            }
        }
        for (PadAction action : PadAction.values()) {
            if (LogicPadMenu.hasAction(kind, action) && over(mouseX, mouseY, LogicPadMenu.redstoneButton(action))) {
                RedstoneMode mode = menu.redstoneMode(action);
                return Chrome.cycleTooltip(tr("redstone." + action.name().toLowerCase(Locale.ROOT), Chrome.redstoneName(mode)),
                        List.of(RedstoneMode.values()), mode, Chrome::redstoneName);
            }
        }
        if (kind != TransferKind.REDSTONE && over(mouseX, mouseY, LogicPadMenu.SPREAD_BUTTON)) {
            Distribution spread = menu.spread();
            return Chrome.cycleTooltip(tr("spread", Component.translatable(spread.translationKey())),
                    List.of(Distribution.values()), spread, each -> Component.translatable(each.translationKey()));
        }
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            if (field == editing || !LogicPadMenu.fieldApplies(field, kind)) {
                continue;
            }
            if (overAny(mouseX, mouseY, LogicPadMenu.fieldCaption(field), LogicPadMenu.fieldValue(field))) {
                return fieldTooltip(field, kind, field == LogicPadMenu.FIELD_DELAY
                        ? "gui.actualgenerators.link.value.hint.delay" : "gui.actualgenerators.link.value.hint");
            }
            if (menu.canNudge(field, false) && over(mouseX, mouseY, LogicPadMenu.minusHit(field))
                    || menu.canNudge(field, true) && over(mouseX, mouseY, LogicPadMenu.plusHit(field))) {
                return fieldTooltip(field, kind, "gui.actualgenerators.link.stepper.hint");
            }
        }
        if (over(mouseX, mouseY, LogicPadMenu.NETWORK_BUTTON)) {
            return menu.isLinked() && armed(LogicPadMenu.BUTTON_NETWORK_LEAVE)
                    ? Chrome.askedAgain(menu, LogicPadMenu.BUTTON_NETWORK_LEAVE) : networkTooltip(menu.face());
        }
        if (menu.answer() != WindowAnswer.NONE && over(mouseX, mouseY, LogicPadMenu.RATE_LINE)) {
            return List.of(menu.answer().whole());
        }
        return List.of();
    }

    /** The channel's name (and its dye's), then what it carries with this pad's part in each kind. */
    private List<Component> channelTooltip(int channel) {
        String name = menu.channelName(channel);
        MutableComponent title = name.isEmpty()
                ? PadWindowText.colourName(channel).copy()
                : Component.literal(name).append(" (").append(PadWindowText.colourName(channel)).append(")");
        int kinds = menu.channelKinds(channel);
        PadFace pad = menu.face();
        if (kinds == 0) {
            title.append(": ").append(tr("carries.nothing"));
        } else {
            title.append(": ");
            boolean first = true;
            for (TransferKind kind : TransferKind.listed()) {
                if ((kinds & ChannelSettings.bit(kind)) == 0) {
                    continue;
                }
                if (!first) {
                    title.append(", ");
                }
                first = false;
                title.append(kindName(kind));
                if (pad != null) {
                    PadChannel link = pad.link(channel, kind);
                    if (link.insertEnabled()) {
                        title.append(" ▼");
                    }
                    if (link.extractEnabled() || link.pushEnabled()) {
                        title.append(" ▲");
                    }
                }
            }
        }
        return List.of(title, hint("gui.actualgenerators.link.channel.hint"));
    }

    private List<Component> bandTooltip() {
        int channel = menu.activeChannel();
        if (!menu.isLinked()) {
            return List.of(tr("band.unlinked"));
        }
        String name = menu.channelName(channel);
        Component headline = name.isEmpty()
                ? tr("band.unnamed", PadWindowText.colourName(channel))
                : tr("band.named", name);
        return List.of(headline, menu.mayChangeNetwork()
                ? hint("gui.actualgenerators.link.band.hint")
                : tr("no_access").withStyle(ChatFormatting.RED));
    }

    /** A tab: whether the channel carries its kind, what this pad does with it there, and that a click opens it. */
    private List<Component> tabTooltip(TransferKind kind) {
        List<Component> lines = new ArrayList<>();
        lines.add(carriedLine(kind));
        PadFace pad = menu.face();
        if (pad != null) {
            PadChannel link = pad.link(menu.activeChannel(), kind);
            boolean sends = link.extractEnabled() || link.pushEnabled();
            boolean receives = link.insertEnabled();
            String role = sends && receives ? "both" : sends ? "sends" : receives ? "receives" : "none";
            lines.add(tr("tab.role", tr("role." + role)).withStyle(ChatFormatting.GRAY));
        }
        lines.add(kind == menu.activeKind() ? hint("gui.actualgenerators.link.tab.open") : hint("gui.actualgenerators.link.tab.hint"));
        return lines;
    }

    /** The carry box: carried or not, and what a click does, for this pad alone or for the whole network. */
    private List<Component> carryTooltip(TransferKind kind) {
        boolean carried = menu.channelCarries(menu.activeChannel(), kind);
        List<Component> lines = new ArrayList<>();
        lines.add(carriedLine(kind));
        if (!menu.isLinked()) {
            lines.add(tr("kind.local").withStyle(ChatFormatting.GRAY));
            lines.add(hint(carried ? "gui.actualgenerators.link.carry.stop" : "gui.actualgenerators.link.carry.start"));
        } else if (!menu.mayChangeNetwork()) {
            lines.add(tr("no_access").withStyle(ChatFormatting.RED));
        } else {
            lines.add(hint(carried ? "gui.actualgenerators.link.carry.stop.network" : "gui.actualgenerators.link.carry.start.network"));
        }
        return lines;
    }

    private Component carriedLine(TransferKind kind) {
        boolean carried = menu.channelCarries(menu.activeChannel(), kind);
        return tr(carried ? "carry.on" : "carry.off", kindName(kind));
    }

    /** A role: on or off, then what a click does; turning one on where the kind is not carried carries it too. */
    private List<Component> roleTooltip(String role, boolean on, @Nullable Component note) {
        MutableComponent headline = tr(role, onOff(on));
        if (note != null) {
            headline.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY)).append(note.copy().withStyle(ChatFormatting.GRAY));
        }
        Component how;
        if (on) {
            how = hint("gui.actualgenerators.link.turn.off");
        } else if (!menu.activeCarried() && (menu.mayChangeNetwork() || !menu.isLinked())) {
            how = tr("role.also_carries", kindName(menu.activeKind())).withStyle(ChatFormatting.DARK_GRAY);
        } else {
            how = hint("gui.actualgenerators.link.turn.on");
        }
        return List.of(headline, how);
    }

    private static Component segmentHint(boolean inUse) {
        return hint(inUse ? "gui.actualgenerators.link.segment.in_use" : "gui.actualgenerators.link.segment.use");
    }

    private List<Component> fieldTooltip(int field, TransferKind kind, String how) {
        int value = menu.fieldValueOf(field);
        Component text = PadWindowText.valueText(field, kind, value);
        PadChannel link = menu.link();
        Component headline = switch (field) {
            case LogicPadMenu.FIELD_PRIORITY -> tr("priority", Numbers.grouped(value));
            case LogicPadMenu.FIELD_KEEP -> {
                if (kind == TransferKind.REDSTONE) {
                    yield value > 0 ? tr("full", text) : tr("full.off");
                }
                if (value <= 0) {
                    yield tr("keep.off");
                }
                boolean leaves = link != null && link.extractEnabled() && !link.insertEnabled();
                yield tr(leaves ? "keep.leaves" : "keep.stops", text);
            }
            case LogicPadMenu.FIELD_DELAY -> Component.translatable(menu.fieldIsAuto(field)
                            ? Counted.key("gui.actualgenerators.link.delay.auto", value)
                            : Counted.key("gui.actualgenerators.link.delay", value),
                    Numbers.grouped(value), Numbers.decimal(value / 20.0, 2));
            default -> tr(menu.fieldIsAuto(field) ? "amount.auto" : "amount", text);
        };
        return List.of(headline, hint(how));
    }

    /** The network whole (the line cuts it): name, pads and injectors, its reach, and what a click does. */
    private List<Component> networkTooltip(@Nullable PadFace pad) {
        List<Component> lines = new ArrayList<>();
        if (pad == null || !pad.isLinked()) {
            lines.add(tr("unlinked").withStyle(ChatFormatting.RED));
            lines.add(hint("gui.actualgenerators.link.unlinked.hint"));
            return lines;
        }
        int pads = menu.networkSize();
        int injectors = menu.injectorCount();
        MutableComponent headline = Component.literal(pad.networkName()).append(": ")
                .append(Component.translatable(Counted.key("gui.actualgenerators.link.pads", pads), PadWindowText.count(pads)))
                .append(", ")
                .append(Component.translatable(Counted.key("gui.actualgenerators.link.injectors", injectors),
                        PadWindowText.count(injectors)));
        lines.add(headline.withStyle(pad.inReach() ? ChatFormatting.WHITE : ChatFormatting.RED));
        lines.add(reachText(pad).withStyle(ChatFormatting.GRAY));
        if (!pad.inReach()) {
            lines.add(tr("out_of_reach.tip").withStyle(ChatFormatting.RED));
        }
        lines.add(hint(menu.isFromAfar() ? "gui.actualgenerators.link.network.afar.hint" : "gui.actualgenerators.link.network.hint"));
        return lines;
    }

    private static MutableComponent reachText(PadFace pad) {
        return pad.reach().describe().copy();
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.actualgenerators.link." + key, args);
    }

    private static Component hint(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY);
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "gui.actualgenerators.auto.on" : "gui.actualgenerators.auto.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    // ------------------------------------------------------------------ input

    /** The buttons that cycle, the redstone modes and the spread: a left click one on, a right click one back. */
    private boolean clickCycle(double mouseX, double mouseY, boolean back) {
        TransferKind kind = menu.activeKind();
        for (PadAction action : PadAction.values()) {
            if (LogicPadMenu.hasAction(kind, action) && over(mouseX, mouseY, LogicPadMenu.redstoneButton(action))) {
                press(LogicPadMenu.redstonePress(action, back));
                return true;
            }
        }
        if (kind != TransferKind.REDSTONE && over(mouseX, mouseY, LogicPadMenu.SPREAD_BUTTON)) {
            press(LogicPadMenu.spreadPress(back));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (editor != null && editing == EDIT_LABEL) {
            if (clickLabelList(mouseX, mouseY, button)) {
                return true;
            }
            if (editor.isMouseOver(mouseX, mouseY)) {
                editor.mouseClicked(mouseX, mouseY, button);
                return true;
            }
            // The popover has the window: a click anywhere else, either button, leaves it and reaches nothing under it.
            leaveEditor(BoxLeft.CLICK);
            return true;
        }
        if (editor != null) {
            if (editor.isMouseOver(mouseX, mouseY)) {
                return editor.mouseClicked(mouseX, mouseY, button);
            }
            // A click anywhere else is the player moving on, with what they typed.
            leaveEditor(BoxLeft.CLICK);
        }
        if (button == 1) {
            // A right click is the bigger step on a stepper, one back on a button that cycles, the window of the
            // Filter in the slot, and leaving on the network line, the second time; nothing else.
            if (menu.opensFilter() && hoveredSlot != null && hoveredSlot == menu.openFilterSlot()) {
                press(LogicPadMenu.BUTTON_FILTER);
                return true;
            }
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                if (LogicPadMenu.fieldApplies(field, menu.activeKind()) && clickStepper(field, mouseX, mouseY, true)) {
                    return true;
                }
            }
            if (clickCycle(mouseX, mouseY, true)) {
                return true;
            }
            if (over(mouseX, mouseY, LogicPadMenu.NETWORK_BUTTON)) {
                if (menu.isLinked()) {
                    pressAsked(LogicPadMenu.BUTTON_NETWORK_LEAVE);
                }
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (over(mouseX, mouseY, LogicPadMenu.LABEL_BOX)) {
            bannerSeen = menu.missingFilters();
            openLabelEditor();
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.EXPORT_TAB)) {
            press(LogicPadMenu.BUTTON_EXPORT);
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.IMPORT_TAB)) {
            if (minecraft != null && !Chrome.onlyAsks(minecraft, asked, menu, LogicPadMenu.PRESS_IMPORT)) {
                Chrome.click(minecraft);
                String text = minecraft.keyboardHandler.getClipboard();
                if (text.length() > PadSnapshot.LONGEST_TEXT) {
                    text = text.substring(0, PadSnapshot.LONGEST_TEXT);
                }
                PacketDistributor.sendToServer(new ImportPadConfigPayload(menu.containerId, text));
            }
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.PAUSE_TAB)) {
            press(LogicPadMenu.BUTTON_PAUSE);
            return true;
        }
        if (HAS_GUIDE && over(mouseX, mouseY, LogicPadMenu.GUIDE_TAB)) {
            if (minecraft != null && minecraft.player != null) {
                dev.symo.actualgenerators.compat.guideme.GuideCompat.open(minecraft.player, LogicPadMenu.GUIDE_PAGE);
            }
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.RESET_TAB)) {
            pressAsked(LogicPadMenu.BUTTON_RESET);
            return true;
        }
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            if (over(mouseX, mouseY, LogicPadMenu.channelCell(channel))) {
                press(LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
                return true;
            }
        }
        if (over(mouseX, mouseY, LogicPadMenu.CHANNEL_BAND)) {
            if (menu.isLinked() && menu.mayChangeNetwork()) {
                openChannelEditor();
            }
            return true;
        }
        for (TransferKind kind : LogicPadMenu.tabs()) {
            if (over(mouseX, mouseY, LogicPadMenu.carryHit(kind))) {
                press(LogicPadMenu.BUTTON_CARRY_BASE + kind.ordinal());
                return true;
            }
            if (over(mouseX, mouseY, LogicPadMenu.tabButton(kind))) {
                press(LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
                return true;
            }
        }
        TransferKind kind = menu.activeKind();
        if (over(mouseX, mouseY, LogicPadMenu.INSERT_BUTTON)) {
            press(LogicPadMenu.BUTTON_INSERT);
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.EXTRACT_BUTTON)) {
            press(LogicPadMenu.BUTTON_EXTRACT);
            return true;
        }
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                if (over(mouseX, mouseY, LogicPadMenu.sourceSegment(source))) {
                    press(LogicPadMenu.BUTTON_SOURCE_BASE + source.ordinal());
                    return true;
                }
            }
        } else if (over(mouseX, mouseY, LogicPadMenu.PUSH_BUTTON)) {
            press(LogicPadMenu.BUTTON_PUSH);
            return true;
        }
        if (clickCycle(mouseX, mouseY, false)) {
            return true;
        }
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            if (!LogicPadMenu.fieldApplies(field, kind)) {
                continue;
            }
            if (clickStepper(field, mouseX, mouseY, false)) {
                return true;
            }
            if (overAny(mouseX, mouseY, LogicPadMenu.fieldValue(field), LogicPadMenu.fieldCaption(field))) {
                openEditor(field);
                return true;
            }
        }
        if (over(mouseX, mouseY, LogicPadMenu.NETWORK_BUTTON)) {
            press(LogicPadMenu.BUTTON_NETWORK_PICK);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** A click on a field's minus or plus: the step by the modifiers, the bigger one for a right click. */
    private boolean clickStepper(int field, double mouseX, double mouseY, boolean right) {
        if (over(mouseX, mouseY, LogicPadMenu.plusHit(field))) {
            if (menu.canNudge(field, true)) {
                press(LogicPadMenu.nudgeButton(field, stepIndex(right), true));
            }
            return true;
        }
        if (over(mouseX, mouseY, LogicPadMenu.minusHit(field))) {
            if (menu.canNudge(field, false)) {
                press(LogicPadMenu.nudgeButton(field, stepIndex(right), false));
            }
            return true;
        }
        return false;
    }

    /** Ctrl is the big step, shift (or the right button) the middle one. */
    private static int stepIndex(boolean big) {
        if (Screen.hasControlDown()) {
            return 2;
        }
        return big || Screen.hasShiftDown() ? 1 : 0;
    }

    /** A press the menu asks about first. */
    private void pressAsked(int button) {
        if (minecraft != null && !Chrome.onlyAsks(minecraft, asked, menu, button)) {
            press(button);
        }
    }

    private void press(int button) {
        asked.forget();
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, button);
        }
    }

    private boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, box);
    }

    private boolean overAny(double mouseX, double mouseY, MachineLayout.Box... boxes) {
        for (MachineLayout.Box box : boxes) {
            if (over(mouseX, mouseY, box)) {
                return true;
            }
        }
        return false;
    }
}
