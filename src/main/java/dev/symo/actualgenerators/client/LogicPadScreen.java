package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.BoxLeft;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.DeletePadLabelPayload;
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
 * <p>In the header the pad's picture or the way back, the label's box, the network's key and the tier. At the left the
 * sixteen channels, each cell with a strip of the channel's colour and a triangle for what this pad sends and receives on
 * it; beside them what the chosen one does: the band with its name, a tab for each kind with the lamp that says whether the
 * channel carries it, and of the open kind In, Out and Push, under each the redstone mode it listens to, the Filter slot,
 * the spread, the four numbers and the rate they make. The redstone tab trades Push for the three things a sender can
 * read and drops the spread. Under it the player's slots and what the slot's Filter holds.
 *
 * <p>Where a thing stands is the menu's, and what the mouse is on is {@link LogicPadMenu#targetAt}: a click and a tooltip
 * know no other place. No text is drawn here but through {@link Chrome#drawLine}: every line is the menu's, with the box it
 * must stay in, so {@code PadWindowTests.everyLineOfThePadWindowFits} sees what is drawn (and
 * {@code checkPadWindowTextIsFitted} in the build refuses a {@code drawString} in this file). The grounds go out in one
 * draw, then the items, then the words in one.
 *
 * <p>A left click does the thing. A right click is the bigger step on a stepper, the choice
 * before on a button that cycles, the window of the Filter in the slot and leaving on the network's key, nothing else. A
 * click on a number opens it for typing, with sums and
 * suffixes ({@code 400k}, {@code 64*3}); Enter sets it, Escape leaves it.
 */
public class LogicPadScreen extends WindowScreen<LogicPadMenu> {

    /** The Guide tab is there only in a game with GuideME; the guide is never needed. */
    private static final boolean HAS_GUIDE = net.neoforged.fml.ModList.get().isLoaded("guideme");
    /** How much of its own light an entry of the Filter's glass gives up to the ground behind it: shown, and not there to take. */
    private static final int ENTRY_FADE = WindowColours.at(WindowColours.WELL, 0x40);

    private final ItemStack padPicture = ModItems.LOGIC_PAD.toStack();
    private final ItemStack filterPicture = ModItems.FILTER.toStack();
    private final ItemStack tierPicture = ModItems.IRON_TIER_UPGRADE.toStack();

    /** The number being typed, while one is; or the label or the channel's name, by {@link #editing}. */
    private @Nullable EditBox editor;
    private int editing = -1;
    private static final int EDIT_LABEL = -2;
    private static final int EDIT_CHANNEL = -3;
    /** A label the network already knows, typed or picked: the two-way question stands until it is answered. */
    private @Nullable String chosenLabel;
    /** The banner counts the player has already looked at, packed; the banner hides until they change. */
    private long bannerSeen;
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

    /** No title and no "Inventory": the label's box stands where the one would be. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected MachineLayout.Box firstPlace() {
        return MachineLayout.WIDE_HEADER_PICTURE;
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        if (editing == EDIT_LABEL && editor != null) {
            // Raised above the slot items and every shadowed string, the way MachineScreen lifts its overlay.
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 300.0F);
            Paint.together(graphics, () -> drawLabelList(graphics, mouseX, mouseY));
            graphics.pose().popPose();
            List<Component> bin = binTooltip(mouseX, mouseY);
            if (!bin.isEmpty()) {
                Chrome.tooltip(graphics, font, bin, mouseX, mouseY);
            }
            return; // The popover has the window: nothing under it explains itself while it is up.
        }
        List<Component> lines = tooltipAt(mouseX, mouseY);
        if (refused && editor != null && editing >= 0) {
            Chrome.sayWhatFits(graphics, font, editor, LogicPadMenu.whatFits(editing));
        } else if (!lines.isEmpty()) {
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        LogicPadMenu.Target under = editing == EDIT_LABEL ? null : targetAt(mouseX, mouseY);
        Paint.together(graphics, () -> drawGrounds(graphics, under, mouseX, mouseY));
        drawPictures(graphics, mouseX, mouseY);
        Paint.together(graphics, () -> drawWords(graphics));
    }

    /** Everything under the items. */
    private void drawGrounds(GuiGraphics graphics, LogicPadMenu.@Nullable Target under, int mouseX, int mouseY) {
        drawBay(graphics, mouseX, mouseY);
        Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
        Chrome.glass(graphics, leftPos, topPos, LogicPadMenu.CHANNELS_GLASS, WindowColours.EDGE);
        Chrome.glass(graphics, leftPos, topPos, LogicPadMenu.LINK_PANEL, Accents.PADS);
        Chrome.glass(graphics, leftPos, topPos, LogicPadMenu.PLAYER_GLASS, WindowColours.EDGE);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
            }
        }
        drawLabelBox(graphics, mouseX, mouseY);
        drawNetwork(graphics, mouseX, mouseY);
        drawChannels(graphics, mouseX, mouseY);
        drawBand(graphics, under);
        drawTabs(graphics, under, mouseX, mouseY);
        drawRoles(graphics, mouseX, mouseY);
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            drawField(graphics, field, under, mouseX, mouseY);
        }
        PadWindowText.Tone state = menu.rateLine().tone();
        MachineLayout.Box lamp = LogicPadMenu.RATE_LAMP;
        Paint.lamp(graphics, leftPos + lamp.x(), topPos + lamp.y(),
                state == PadWindowText.Tone.MUTED ? WindowColours.INK_UNLIT : state.colour, state == PadWindowText.Tone.GOOD);
        drawFilterGlass(graphics, under);
    }

    /** The items: the header's, what an empty slot takes, and what the slot's Filter holds. */
    private void drawPictures(GuiGraphics graphics, int mouseX, int mouseY) {
        renderFirstPlace(graphics, padPicture, mouseX, mouseY);
        for (Slot slot : menu.slots) {
            if (slot.isActive() && !slot.hasItem() && (slot instanceof LogicPadMenu.FilterSlot || slot instanceof LogicPadMenu.UpgradeSlot)) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, slot instanceof LogicPadMenu.FilterSlot ? filterPicture : tierPicture);
            }
        }
        LogicPadMenu.FilterShown shown = menu.filterShown();
        List<FilterContents.Entry> entries = shown.entries();
        if (entries.isEmpty()) {
            return;
        }
        for (int place = 0; place < entries.size(); place++) {
            MachineLayout.Box box = LogicPadMenu.filterPlace(place);
            Chrome.drawRaised(graphics, entries.get(place), leftPos + box.x() + 1, topPos + box.y() + 1);
        }
        Chrome.fade(graphics, leftPos, topPos, LogicPadMenu.FILTER_WELL, ENTRY_FADE);
        Paint.together(graphics, () -> drawEntryMarks(graphics, shown));
    }

    /** Over the pictures of the Filter's glass: a cross on what is kept out, a sign on what stands for many, and how many more there are. */
    private void drawEntryMarks(GuiGraphics graphics, LogicPadMenu.FilterShown shown) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        for (int place = 0; place < shown.entries().size(); place++) {
            if (shown.entries().get(place).blacklist()) {
                MachineLayout.Box box = LogicPadMenu.filterPlace(place);
                Paint.fill(graphics, leftPos + box.x() + 1, topPos + box.y() + 1, 7, 7, WindowColours.WELL);
                glyph(graphics, Icons.BARRED, box.x() + 2, box.y() + 2, WindowColours.WRONG);
            }
        }
        graphics.pose().popPose();
        for (int place = 0; place < shown.entries().size(); place++) {
            FilterContents.Entry entry = shown.entries().get(place);
            String sign = entry.hasPicture() ? Chrome.groupSign(entry) : "";
            if (!sign.isEmpty()) {
                MachineLayout.Box box = LogicPadMenu.filterPlace(place);
                Chrome.drawCount(graphics, sign, leftPos + box.x() + 1, topPos + box.y() + 1);
            }
        }
        if (shown.more() > 0) {
            MachineLayout.Box last = LogicPadMenu.filterPlace(LogicPadMenu.FILTER_PLACES - 1);
            Chrome.drawCount(graphics, "+" + Numbers.grouped(shown.more()), leftPos + last.x() + 1, topPos + last.y() - 3);
        }
    }

    private void drawWords(GuiGraphics graphics) {
        if (editing != EDIT_LABEL) {
            line(graphics, menu.labelLine(showsBanner()));
        }
        drawNetworkWords(graphics);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            line(graphics, menu.cellLine(channel));
        }
        if (editing != EDIT_CHANNEL) {
            line(graphics, menu.bandLine());
        }
        line(graphics, menu.bandNumberLine());
        lineIfAny(graphics, menu.tabLine());
        TransferKind kind = menu.activeKind();
        for (PadAction action : PadAction.values()) {
            if (LogicPadMenu.hasAction(kind, action)) {
                line(graphics, LogicPadMenu.roleLine(action, menu.roleOn(action)));
            }
        }
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                line(graphics, LogicPadMenu.sourceLine(source, source == menu.source()));
            }
        } else {
            line(graphics, menu.spreadLine());
        }
        lineIfAny(graphics, menu.filterWordLine());
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            if (LogicPadMenu.fieldApplies(field, kind) && editing != field) {
                line(graphics, menu.captionLine(field));
                line(graphics, menu.valueLine(field));
            }
        }
        line(graphics, menu.rateLine());
        for (PadWindowText.Line words : menu.filterLines()) {
            line(graphics, words);
        }
    }

    private void line(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, leftPos, topPos, line);
    }

    private void lineIfAny(GuiGraphics graphics, PadWindowText.@Nullable Line line) {
        if (line != null) {
            line(graphics, line);
        }
    }

    private void glyph(GuiGraphics graphics, Icons.Icon icon, int x, int y, int colour) {
        Chrome.glyph(graphics, icon, leftPos + x, topPos + y, colour);
    }

    private void glyph(GuiGraphics graphics, Icons.Icon icon, MachineLayout.Box at, int colour) {
        glyph(graphics, icon, at.x(), at.y(), colour);
    }

    private static boolean is(LogicPadMenu.@Nullable Target target, LogicPadMenu.Part part, int which) {
        return target != null && target.part() == part && target.which() == which;
    }

    // ------------------------------------------------------------------ the header and the bay

    private void drawLabelBox(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = LogicPadMenu.LABEL_BOX;
        boolean typing = editing == EDIT_LABEL;
        Chrome.box(graphics, leftPos, topPos, box, Chrome.BUTTON_EDGE, Chrome.WELL, typing ? -1 : mouseX, typing ? -1 : mouseY);
        if (!typing) {
            glyph(graphics, Icons.PENCIL, LogicPadMenu.LABEL_PENCIL, WindowColours.INK_ASIDE);
        }
    }

    private boolean showsBanner() {
        long banner = banner();
        return banner != 0 && banner != bannerSeen;
    }

    private long banner() {
        return (long) menu.missingFilters() << Integer.SIZE | menu.otherTiers();
    }

    /** The network's key: lit in the network's colour, red out of its reach, and with no network dark in a red frame. */
    private void drawNetwork(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = LogicPadMenu.NETWORK_BUTTON;
        Chrome.box(graphics, leftPos, topPos, box, isLeaving() ? WindowColours.Look.ARMED : menu.networkLook(), mouseX, mouseY);
        if (menu.isLinked() && !isLeaving()) {
            PadFace pad = menu.face();
            MachineLayout.Box sample = LogicPadMenu.NETWORK_SAMPLE;
            Chrome.swatch(graphics, leftPos + sample.x(), topPos + sample.y(), sample.width(), sample.height(),
                    pad == null ? Chrome.ACCENT : Chrome.networkColour(pad.networkColour()));
        }
    }

    private void drawNetworkWords(GuiGraphics graphics) {
        if (isLeaving()) {
            line(graphics, LogicPadMenu.leaveLine());
            return;
        }
        PadWindowText.NetworkWords words = menu.networkWords(font::width);
        line(graphics, words.name());
        if (words.counts() != null) {
            Chrome.drawLine(graphics, font, leftPos, topPos, words.counts(), Chrome.inkFor(menu.networkLook().fill()));
        }
    }

    private boolean isLeaving() {
        return menu.isLinked() && armed(LogicPadMenu.BUTTON_NETWORK_LEAVE);
    }

    /**
     * Under the open label box, on a panel of its own over the channels: the network's labels that
     * start with what is typed, the hovered one lit, each with its bin beside it for whoever may use
     * the network, or the two-way question with the label named over it. Nothing under the panel can
     * be seen or reached while it is up.
     */
    private void drawLabelList(GuiGraphics graphics, int mouseX, int mouseY) {
        if (chosenLabel != null) {
            popoverPanel(graphics, LogicPadMenu.LABEL_PUSH_BUTTON, LogicPadMenu.LABEL_PUSH_BUTTON);
            popoverButton(graphics, LogicPadMenu.LABEL_PULL_BUTTON, Chrome.ACCENT, mouseX, mouseY);
            popoverButton(graphics, LogicPadMenu.LABEL_PUSH_BUTTON, Chrome.STEPPER, mouseX, mouseY);
            line(graphics, PadWindowText.labelCaption(LogicPadMenu.LABEL_CAPTION, chosenLabel));
            line(graphics, PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PULL_BUTTON), "gui.actualgenerators.link.label.pull"));
            line(graphics, PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PUSH_BUTTON), "gui.actualgenerators.link.label.push"));
            return;
        }
        List<String> rows = suggestions();
        int last = Math.max(0, rows.size() - 1);
        boolean bins = menu.mayDeleteLabels() && !rows.isEmpty();
        popoverPanel(graphics, LogicPadMenu.labelRow(last), bins ? LogicPadMenu.labelBin(last) : LogicPadMenu.labelRow(last));
        for (int index = 0; index < rows.size(); index++) {
            popoverButton(graphics, LogicPadMenu.labelRow(index), Chrome.DARK, mouseX, mouseY);
            if (bins) {
                // Its row's key with a red cross: six red keys on end are one red bar, and the one that asks is lost in it.
                MachineLayout.Box bin = LogicPadMenu.labelBin(index);
                boolean armed = armed(menu.binPress(rows.get(index)));
                if (armed) {
                    Chrome.box(graphics, leftPos, topPos, bin, WindowColours.Look.ARMED, mouseX, mouseY);
                } else {
                    popoverButton(graphics, bin, Chrome.DARK, mouseX, mouseY);
                }
                glyph(graphics, Icons.CROSS, Icons.CROSS.in(bin), armed ? WindowColours.INK_WHITE : WindowColours.WRONG);
            }
        }
        if (rows.isEmpty()) {
            line(graphics, PadWindowText.labelNone(LogicPadMenu.labelRowText(0), !menu.labels().isEmpty()));
        }
        for (int index = 0; index < rows.size(); index++) {
            line(graphics, PadWindowText.labelRow(LogicPadMenu.labelRowText(index), rows.get(index)));
        }
    }

    /** The popover's own panel: from under the label box down past its last row, a little wider than from there to what stands at its end. */
    private void popoverPanel(GuiGraphics graphics, MachineLayout.Box last, MachineLayout.Box end) {
        MachineLayout.Box box = LogicPadMenu.LABEL_BOX;
        int top = box.y() + box.height() - 1;
        Chrome.panel(graphics, leftPos + last.x() - 4, topPos + top, end.x() + end.width() - last.x() + 8, last.y() + last.height() - top + 4);
    }

    private void popoverButton(GuiGraphics graphics, MachineLayout.Box box, int fill, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, over(mouseX, mouseY, box) ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
    }

    /** The network's labels that start with what is typed (every one while nothing is), as many as there are rows. */
    private List<String> suggestions() {
        String typed = editor == null ? "" : editor.getValue().strip().toLowerCase(Locale.ROOT);
        List<String> rows = new ArrayList<>();
        for (String label : menu.labels()) {
            if (rows.size() < LogicPadMenu.LABEL_ROWS && label.toLowerCase(Locale.ROOT).startsWith(typed)) {
                rows.add(label);
            }
        }
        return rows;
    }

    /** What the banner counts, line by line, and what to do about it. */
    private List<Component> bannerTooltip() {
        int filters = menu.missingFilters();
        int tiers = menu.otherTiers();
        List<Component> lines = new ArrayList<>();
        if (filters > 0) {
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.filters", filters), Numbers.grouped(filters)));
        }
        if (tiers > 0 && menu.labelTier() instanceof MachineTier tier) {
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.link.label.banner.tiers.tip", tiers), Numbers.grouped(tiers), tier.displayName()));
        }
        lines.add(hint(tiers > 0 ? "gui.actualgenerators.link.label.banner.tiers.hint" : "gui.actualgenerators.link.label.banner.hint"));
        return lines;
    }

    /** The bin under the mouse in the label's list: whose it is, or once it has asked what a second click does. */
    private List<Component> binTooltip(int mouseX, int mouseY) {
        List<String> rows = suggestions();
        int row = binAt(rows, mouseX, mouseY);
        if (row < 0) {
            return List.of();
        }
        String label = rows.get(row);
        return armed(menu.binPress(label)) ? Chrome.askedAgain(menu, menu.binPress(label))
                : List.of(tr("label.delete", label), hint("gui.actualgenerators.link.label.delete.hint"));
    }

    /** The row whose bin the mouse is on, or -1. */
    private int binAt(List<String> rows, double mouseX, double mouseY) {
        if (chosenLabel == null && menu.mayDeleteLabels()) {
            for (int index = 0; index < rows.size(); index++) {
                if (over(mouseX, mouseY, LogicPadMenu.labelBin(index))) {
                    return index;
                }
            }
        }
        return -1;
    }

    private void drawBay(GuiGraphics graphics, int mouseX, int mouseY) {
        bayTab(graphics, LogicPadMenu.EXPORT_TAB, Icons.EXPORT, 0, mouseX, mouseY);
        bayTab(graphics, LogicPadMenu.IMPORT_TAB, Icons.IMPORT, armed(LogicPadMenu.PRESS_IMPORT) ? WindowColours.ARMED : 0, mouseX, mouseY);
        boolean paused = menu.paused();
        bayTab(graphics, LogicPadMenu.PAUSE_TAB, paused ? Icons.PLAY : Icons.PAUSE, paused ? Chrome.WARN : 0, mouseX, mouseY);
        bayTab(graphics, LogicPadMenu.RESET_TAB, Icons.RESET, armed(LogicPadMenu.BUTTON_RESET) ? WindowColours.ARMED : 0, mouseX, mouseY);
        if (HAS_GUIDE) {
            bayTab(graphics, LogicPadMenu.GUIDE_TAB, Icons.GUIDE, 0, mouseX, mouseY);
        }
        if (menu.isLinked()) {
            bayTab(graphics, LogicPadMenu.STATISTICS_TAB, Icons.STATISTICS, 0, mouseX, mouseY);
        }
    }

    private void bayTab(GuiGraphics graphics, MachineLayout.Box tab, Icons.Icon icon, int fill, int mouseX, int mouseY) {
        Chrome.bayTab(graphics, leftPos, topPos, tab, icon, fill != 0, fill != 0 ? fill : Accents.PADS, over(mouseX, mouseY, tab));
    }

    private boolean armed(int button) {
        return Chrome.isArmed(asked, button);
    }

    // ------------------------------------------------------------------ the channels

    /**
     * Sixteen cells: a strip of the colour and the number, dark while the channel carries nothing, a triangle up when this
     * pad sends on it and one down when it receives, each half as bright while it is held. The chosen one is lit in its
     * colour, lifted where that is too dark to be a light.
     */
    private void drawChannels(GuiGraphics graphics, int mouseX, int mouseY) {
        int chosen = menu.activeChannel();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            MachineLayout.Box cell = LogicPadMenu.channelCell(channel);
            int x = leftPos + cell.x();
            int y = topPos + cell.y();
            int colour = Chrome.channelColour(channel);
            boolean used = menu.channelKinds(channel) != 0;
            boolean hovered = over(mouseX, mouseY, cell);
            int ground = LogicPadMenu.cellGround(colour, used);
            if (channel == chosen) {
                int light = WindowColours.readableOn(WindowColours.PANEL, colour, WindowColours.PICTURES);
                Paint.glow(graphics, x, y, cell.width(), cell.height(), light, 80);
                Paint.round(graphics, x, y, cell.width(), cell.height(), light);
            } else {
                Paint.round(graphics, x, y, cell.width(), cell.height(), hovered ? WindowColours.EDGE_HOVERED : WindowColours.PANEL_LINE);
            }
            Paint.fill(graphics, x + 1, y + 1, cell.width() - 2, cell.height() - 2, ground);
            Paint.fill(graphics, x + 1, y + 1, LogicPadMenu.CELL_STRIP, cell.height() - 2, used ? colour : WindowColours.towards(colour, WindowColours.WELL, 0.55F));
            if (hovered && channel != chosen) {
                Paint.fill(graphics, x + 1, y + 1, cell.width() - 2, cell.height() - 2, WindowColours.HOVER);
            }
            LogicPadMenu.Arrows arrows = menu.arrows(channel);
            if (arrows.receives()) {
                glyph(graphics, Icons.DOWN, LogicPadMenu.cellArrow(channel, false, arrows.sends()), arrowInk(arrows.receivesHeld(), WindowColours.WAY_IN, ground));
            }
            if (arrows.sends()) {
                glyph(graphics, Icons.UP, LogicPadMenu.cellArrow(channel, true, arrows.receives()), arrowInk(arrows.sendsHeld(), WindowColours.WAY_OUT, ground));
            }
        }
    }

    /** A triangle's ink: halfway to what it stands on while the pad is paused, or waits for its signal, that way. */
    private static int arrowInk(boolean held, int ink, int ground) {
        return held ? WindowColours.between(ink, ground) : ink;
    }

    /** The band: the channel's colour washing out to the right under its name, a pencil where the name can be typed. */
    private void drawBand(GuiGraphics graphics, LogicPadMenu.@Nullable Target under) {
        MachineLayout.Box band = LogicPadMenu.CHANNEL_BAND;
        int x = leftPos + band.x();
        int y = topPos + band.y();
        int colour = Chrome.channelColour(menu.activeChannel());
        Paint.fill(graphics, x, y, band.width(), band.height(), WindowColours.WELL);
        if (editing == EDIT_CHANNEL) {
            Paint.fill(graphics, x, y, 3, band.height(), colour);
            return;
        }
        Paint.across(graphics, x, y, band.width(), band.height(), WindowColours.at(colour, LogicPadMenu.BAND_WASH), WindowColours.at(colour, 0));
        Paint.fill(graphics, x, y, 3, band.height(), colour);
        if (isNameable()) {
            if (is(under, LogicPadMenu.Part.BAND, 0)) {
                Paint.fill(graphics, x, y, band.width(), band.height(), WindowColours.HOVER);
            }
            glyph(graphics, Icons.PENCIL, LogicPadMenu.BAND_PENCIL, WindowColours.INK_ASIDE);
        }
    }

    private boolean isNameable() {
        return menu.isLinked() && menu.mayChangeNetwork();
    }

    /** One tab per kind: the open one lit, each with its lamp, green while the channel carries the kind, and the kind's picture. */
    private void drawTabs(GuiGraphics graphics, LogicPadMenu.@Nullable Target under, int mouseX, int mouseY) {
        TransferKind open = menu.activeKind();
        boolean chemicals = Chemicals.present();
        for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
            boolean overTheLamp = is(under, LogicPadMenu.Part.CARRY, kind.ordinal());
            // The lamp is a button of its own on the tab: under the mouse it lights, and not the tab.
            Chrome.tab(graphics, leftPos, topPos, LogicPadMenu.tabButton(kind, open, chemicals), kind == open, overTheLamp ? -1 : mouseX, overTheLamp ? -1 : mouseY);
            MachineLayout.Box lamp = LogicPadMenu.carryBox(kind, open, chemicals);
            int x = leftPos + lamp.x();
            int y = topPos + lamp.y();
            boolean carried = menu.channelCarries(menu.activeChannel(), kind);
            Paint.round(graphics, x, y, lamp.width(), lamp.height(), overTheLamp ? WindowColours.EDGE_HOVERED : WindowColours.OUTLINE);
            if (carried) {
                Paint.glow(graphics, x + 1, y + 1, lamp.width() - 2, lamp.height() - 2, WindowColours.GOOD, 70);
            }
            Paint.fill(graphics, x + 1, y + 1, lamp.width() - 2, lamp.height() - 2, carried ? WindowColours.GOOD : WindowColours.KEY_LIGHT);
            MachineLayout.Box picture = LogicPadMenu.tabPicture(kind, open, chemicals);
            glyph(graphics, Icons.kind(kind), picture.x(), picture.y(), LogicPadMenu.tabInk(kind, kind == open));
        }
    }

    // ------------------------------------------------------------------ the open tab

    /**
     * In, Out and Push, lit in the colour of their way when on, and under each the key for the redstone mode it listens to:
     * a role that is off keeps its mode and shows it unlit. Then the spread; on the redstone tab the three sources instead.
     */
    private void drawRoles(GuiGraphics graphics, int mouseX, int mouseY) {
        TransferKind kind = menu.activeKind();
        for (PadAction action : PadAction.values()) {
            if (!LogicPadMenu.hasAction(kind, action)) {
                continue;
            }
            MachineLayout.Box box = LogicPadMenu.roleButton(action);
            WindowColours.Look look = menu.roleLook(action);
            Chrome.box(graphics, leftPos, topPos, box, look, mouseX, mouseY);
            int x = Chrome.lineStart(font, LogicPadMenu.roleLine(action, menu.roleOn(action)));
            int ink = WindowColours.pictureInk(look.fill());
            switch (action) {
                case IN -> glyph(graphics, Icons.DOWN, x, box.y() + 6, ink);
                case OUT -> glyph(graphics, Icons.UP, x, box.y() + 6, ink);
                case PUSH -> glyph(graphics, Icons.PUSH, x, box.y() + 1, ink);
            }
            RedstoneMode mode = menu.redstoneMode(action);
            Chrome.iconButton(graphics, leftPos, topPos, LogicPadMenu.redstoneButton(action),
                    menu.roleOn(action) ? Chrome.redstoneColour(mode) : WindowColours.KEY, Icons.redstone(mode), mouseX, mouseY);
        }
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                Chrome.choice(graphics, leftPos, topPos, LogicPadMenu.sourceButton(source), source == menu.source(), mouseX, mouseY);
            }
            return;
        }
        MachineLayout.Box spread = LogicPadMenu.SPREAD_BUTTON;
        Chrome.box(graphics, leftPos, topPos, spread, WindowColours.Look.plain(WindowColours.KEY), mouseX, mouseY);
        glyph(graphics, Icons.FORK, spread.x() + 2, spread.y() + 3, WindowColours.pictureInk(WindowColours.KEY));
    }

    /**
     * A number: its caption, a minus, its value sunk in a box, a plus. While it is typed, the
     * editor takes the caption's room and the minus's too: a sum needs more than a value's width.
     */
    private void drawField(GuiGraphics graphics, int field, LogicPadMenu.@Nullable Target under, int mouseX, int mouseY) {
        if (!LogicPadMenu.fieldApplies(field, menu.activeKind())) {
            return;
        }
        boolean typing = editing == field && editor != null;
        if (menu.canNudge(field, false) && !typing) {
            stepper(graphics, LogicPadMenu.fieldMinus(field), Icons.MINUS, mouseX, mouseY);
        }
        if (menu.canNudge(field, true)) {
            stepper(graphics, LogicPadMenu.fieldPlus(field), Icons.PLUS, mouseX, mouseY);
        }
        if (typing) {
            Chrome.typingGround(graphics, leftPos, topPos, typingBox(field));
        } else {
            Chrome.value(graphics, leftPos, topPos, LogicPadMenu.fieldValue(field), is(under, LogicPadMenu.Part.NUMBER, field));
        }
    }

    private void stepper(GuiGraphics graphics, MachineLayout.Box box, Icons.Icon sign, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, WindowColours.Look.plain(Chrome.STEPPER), mouseX, mouseY);
        glyph(graphics, sign, box.x() + (box.width() - sign.width()) / 2, box.y() + (box.height() - sign.height()) / 2, WindowColours.TEXT);
    }

    /** Where a number is typed: from its caption to the end of its value. */
    private static MachineLayout.Box typingBox(int field) {
        MachineLayout.Box caption = LogicPadMenu.fieldCaption(field);
        MachineLayout.Box value = LogicPadMenu.fieldValue(field);
        return new MachineLayout.Box(value.name(), caption.x(), value.y(), value.x() + value.width() - caption.x(), value.height());
    }

    /** The glass of what the slot's Filter holds; it lights under the mouse while a click opens the Filter. */
    private void drawFilterGlass(GuiGraphics graphics, LogicPadMenu.@Nullable Target under) {
        boolean opens = menu.opensFilter();
        Chrome.glass(graphics, leftPos, topPos, LogicPadMenu.FILTER_GLASS, opens ? Accents.PADS : WindowColours.EDGE);
        MachineLayout.Box well = LogicPadMenu.FILTER_WELL;
        Paint.round(graphics, leftPos + well.x(), topPos + well.y(), well.width(), well.height(), WindowColours.WELL);
        if (opens && is(under, LogicPadMenu.Part.FILTER, 0)) {
            MachineLayout.Box glass = LogicPadMenu.FILTER_GLASS;
            Paint.fill(graphics, leftPos + glass.x() + 1, topPos + glass.y() + 1, glass.width() - 2, glass.height() - 2, WindowColours.HOVER);
        }
    }

    private static Component kindName(@Nullable TransferKind kind) {
        return Component.translatable(kind == null
                ? "gui.actualgenerators.link.kind.none"
                : "gui.actualgenerators.link.kind." + kind.name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ typing

    private void openEditor(int field) {
        closeEditor();
        MachineLayout.Box ground = typingBox(field);
        EditBox box = new EditBox(font, leftPos + ground.x() + 3, topPos + ground.y() + 4, ground.width() - 6, 9,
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
        if (editing == EDIT_LABEL) {
            asked.forget();
        }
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
        EditBox field = new EditBox(font, leftPos + box.x() + 4, topPos + box.y() + 4, box.width() - 8, 9,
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

    /** The first click only asks. What is typed stays, unless it is the label that is gone: Enter would bring it back. */
    private void pressBin(String label) {
        if (minecraft == null || editor == null || Chrome.onlyAsks(minecraft, asked, menu, menu.binPress(label))) {
            return;
        }
        Chrome.click(minecraft);
        PacketDistributor.sendToServer(new DeletePadLabelPayload(menu.containerId, label));
        menu.labelDeleted(label);
        if (label.equals(openedWith)) {
            openedWith = "";
        }
        if (label.equals(editor.getValue())) {
            editor.setValue(openedWith);
        }
    }

    /** A click while the label box is open: a row of its list or its bin, one of the two answers, or none of the list's business. */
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
        int bin = binAt(rows, mouseX, mouseY);
        if (bin >= 0) {
            pressBin(rows.get(bin));
            return true;
        }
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

    /** Escape shuts the box that is typed in, and what was typed is forgotten. */
    @Override
    protected boolean closeInner() {
        if (editor == null) {
            return false;
        }
        leaveEditor(BoxLeft.ESCAPE);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (editor != null && key != GLFW.GLFW_KEY_ESCAPE) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                leaveEditor(BoxLeft.ENTER);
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
        if (hoveredSlot instanceof LogicPadMenu.UpgradeSlot && menu.tierIsTheLabels()) {
            lines.add(hint("gui.actualgenerators.link.tier.label.out"));
        }
        return lines;
    }

    /** What the mouse is on; a tab of the bay that only one other mod gives something to do is not there without it. */
    private LogicPadMenu.@Nullable Target targetAt(double mouseX, double mouseY) {
        LogicPadMenu.Target target = menu.targetAt(mouseX - leftPos, mouseY - topPos);
        return target != null && target.part() == LogicPadMenu.Part.GUIDE && !HAS_GUIDE ? null : target;
    }

    @Override
    protected boolean isOverOwn(double mouseX, double mouseY) {
        return targetAt(mouseX, mouseY) != null;
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        LogicPadMenu.Target target = targetAt(mouseX, mouseY);
        if (target != null) {
            return tooltip(target, mouseX, mouseY);
        }
        if (hoveredSlot instanceof LogicPadMenu.FilterSlot && !hoveredSlot.hasItem()) {
            return emptySlotTooltip();
        }
        if (hoveredSlot instanceof LogicPadMenu.UpgradeSlot && !hoveredSlot.hasItem() && menu.face() instanceof PadFace pad) {
            List<Component> lines = new ArrayList<>(List.of(Component.translatable("gui.actualgenerators.tier.slot", pad.tier().displayName()), hint("gui.actualgenerators.tier.hint")));
            if (menu.tierIsTheLabels()) {
                lines.add(hint("gui.actualgenerators.link.tier.label.in"));
            }
            return lines;
        }
        if (menu.answer() != WindowAnswer.NONE && over(mouseX, mouseY, LogicPadMenu.RATE_LINE)) {
            return List.of(menu.answer().whole());
        }
        return List.of();
    }

    private List<Component> tooltip(LogicPadMenu.Target target, int mouseX, int mouseY) {
        TransferKind kind = menu.activeKind();
        int which = target.which();
        return switch (target.part()) {
            case LABEL -> showsBanner()
                    ? bannerTooltip()
                    : List.of(menu.label().isEmpty() ? Component.translatable("gui.actualgenerators.link.label") : Component.literal(menu.label()),
                            hint("gui.actualgenerators.link.label.hint"));
            case NETWORK -> isLeaving() ? Chrome.askedAgain(menu, LogicPadMenu.BUTTON_NETWORK_LEAVE) : networkTooltip(menu.face());
            case EXPORT -> List.of(Component.translatable("gui.actualgenerators.link.export"), hint("gui.actualgenerators.link.export.hint"));
            case IMPORT -> armed(LogicPadMenu.PRESS_IMPORT) ? Chrome.askedAgain(menu, LogicPadMenu.PRESS_IMPORT)
                    : List.of(Component.translatable("gui.actualgenerators.link.import"), hint("gui.actualgenerators.link.import.hint"));
            case PAUSE -> menu.paused()
                    ? List.of(tr("pause.paused").withStyle(ChatFormatting.RED), hint("gui.actualgenerators.link.pause.paused.hint"))
                    : List.of(tr("pause.running"), hint("gui.actualgenerators.link.pause.running.hint"));
            case RESET -> armed(LogicPadMenu.BUTTON_RESET) ? Chrome.askedAgain(menu, LogicPadMenu.BUTTON_RESET)
                    : List.of(tr("reset"), hint("gui.actualgenerators.link.reset.hint"));
            case GUIDE -> List.of(Component.translatable("gui.actualgenerators.link.guide"), hint("gui.actualgenerators.link.guide.hint"));
            case STATISTICS -> StatisticsScreen.tabTooltip();
            case CHANNEL -> channelTooltip(which);
            case BAND -> editing == EDIT_CHANNEL ? List.of() : bandTooltip();
            case CARRY -> carryTooltip(TransferKind.byOrdinal(which));
            case TAB -> tabTooltip(TransferKind.byOrdinal(which));
            case ROLE -> roleTooltip(PadAction.byOrdinal(which));
            case SOURCE -> {
                SignalSource source = SignalSource.byOrdinal(which);
                yield List.of(tr("source", Component.translatable(source.translationKey())), segmentHint(source == menu.source()));
            }
            case REDSTONE -> {
                PadAction action = PadAction.byOrdinal(which);
                RedstoneMode mode = menu.redstoneMode(action);
                yield Chrome.cycleTooltip(tr("redstone." + action.name().toLowerCase(Locale.ROOT), Chrome.redstoneName(mode)),
                        List.of(RedstoneMode.values()), mode, Chrome::redstoneName);
            }
            case SPREAD -> {
                Distribution spread = menu.spread();
                yield Chrome.cycleTooltip(tr("spread", Component.translatable(spread.translationKey())),
                        List.of(Distribution.values()), spread, each -> Component.translatable(each.translationKey()));
            }
            case NUMBER -> which == editing ? List.of() : fieldTooltip(which, kind, which == LogicPadMenu.FIELD_DELAY
                    ? "gui.actualgenerators.link.value.hint.delay" : "gui.actualgenerators.link.value.hint");
            case MINUS, PLUS -> which == editing ? List.of() : fieldTooltip(which, kind, "gui.actualgenerators.link.stepper.hint");
            case FILTER -> filterTooltip(mouseX, mouseY);
        };
    }

    /** The empty Filter slot: what a Filter in it is for, and that one goes there. */
    private List<Component> emptySlotTooltip() {
        boolean stock = menu.activeKind() == TransferKind.REDSTONE;
        return List.of(Component.translatable(stock ? "gui.actualgenerators.link.filter.slot.stock" : "gui.actualgenerators.link.filter.slot"),
                hint(stock ? "gui.actualgenerators.link.filter.slot.stock.hint" : "gui.actualgenerators.link.filter.slot.hint"));
    }

    /** The Filter's glass: the entry under the mouse by its name, and that a click opens the Filter. */
    private List<Component> filterTooltip(int mouseX, int mouseY) {
        LogicPadMenu.FilterShown shown = menu.filterShown();
        List<Component> lines = new ArrayList<>();
        for (int place = 0; place < shown.entries().size(); place++) {
            if (over(mouseX, mouseY, LogicPadMenu.filterPlace(place))) {
                FilterContents.Entry entry = shown.entries().get(place);
                lines.add(entry.blacklist() ? tr("filter.kept_out", Chrome.entryLabel(entry)).withStyle(ChatFormatting.RED) : Chrome.entryLabel(entry));
            }
        }
        if (menu.opensFilter()) {
            if (lines.isEmpty()) {
                lines.add(tr("filter.slot"));
            }
            lines.add(hint("gui.actualgenerators.link.filter.open"));
        }
        return lines;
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
    private List<Component> roleTooltip(PadAction action) {
        boolean on = menu.roleOn(action);
        MutableComponent headline = tr(switch (action) {
            case IN -> "insert";
            case OUT -> "extract";
            case PUSH -> "push";
        }, onOff(on));
        if (action == PadAction.PUSH) {
            headline.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY)).append(tr("push.free").withStyle(ChatFormatting.GRAY));
        }
        Component how;
        if (on) {
            how = hint("gui.actualgenerators.link.turn.off");
        } else if (!menu.activeCarried() && (menu.mayChangeNetwork() || !menu.isLinked())) {
            how = tr("role.also_carries", kindName(menu.activeKind())).withStyle(ChatFormatting.GRAY);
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
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "gui.actualgenerators.auto.on" : "gui.actualgenerators.auto.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    // ------------------------------------------------------------------ input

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
        LogicPadMenu.Target target = targetAt(mouseX, mouseY);
        if (button == 1) {
            // On the Filter in the slot its window; else what the place has for a right click, and nothing where it has none.
            if (menu.opensFilter() && hoveredSlot != null && hoveredSlot == menu.openFilterSlot()) {
                press(LogicPadMenu.BUTTON_FILTER);
                return true;
            }
            return target != null && pressRight(target) || super.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 0 && target != null) {
            pressLeft(target);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** A right click is the bigger step on a stepper, one back on a button that cycles, and leaving on the network's key, the second time. */
    private boolean pressRight(LogicPadMenu.Target target) {
        switch (target.part()) {
            case MINUS, PLUS -> press(LogicPadMenu.nudgeButton(target.which(), stepIndex(true), target.part() == LogicPadMenu.Part.PLUS));
            case REDSTONE -> press(LogicPadMenu.redstonePress(PadAction.byOrdinal(target.which()), true));
            case SPREAD -> press(LogicPadMenu.spreadPress(true));
            case NETWORK -> {
                if (menu.isLinked()) {
                    pressAsked(LogicPadMenu.BUTTON_NETWORK_LEAVE);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void pressLeft(LogicPadMenu.Target target) {
        int which = target.which();
        switch (target.part()) {
            case LABEL -> {
                bannerSeen = banner();
                openLabelEditor();
            }
            case NETWORK -> press(LogicPadMenu.BUTTON_NETWORK_PICK);
            case EXPORT -> press(LogicPadMenu.BUTTON_EXPORT);
            case IMPORT -> importClipboard();
            case PAUSE -> press(LogicPadMenu.BUTTON_PAUSE);
            case RESET -> pressAsked(LogicPadMenu.BUTTON_RESET);
            case GUIDE -> {
                if (minecraft != null && minecraft.player != null) {
                    dev.symo.actualgenerators.compat.guideme.GuideCompat.open(minecraft.player, LogicPadMenu.GUIDE_PAGE);
                }
            }
            case STATISTICS -> press(LogicPadMenu.BUTTON_STATISTICS);
            case CHANNEL -> press(LogicPadMenu.BUTTON_CHANNEL_BASE + which);
            case BAND -> {
                if (isNameable()) {
                    openChannelEditor();
                }
            }
            case CARRY -> press(LogicPadMenu.BUTTON_CARRY_BASE + which);
            case TAB -> press(LogicPadMenu.BUTTON_TAB_BASE + which);
            case ROLE -> press(LogicPadMenu.rolePress(PadAction.byOrdinal(which)));
            case REDSTONE -> press(LogicPadMenu.redstonePress(PadAction.byOrdinal(which), false));
            case SOURCE -> press(LogicPadMenu.BUTTON_SOURCE_BASE + which);
            case SPREAD -> press(LogicPadMenu.spreadPress(false));
            case NUMBER -> openEditor(which);
            case MINUS, PLUS -> press(LogicPadMenu.nudgeButton(which, stepIndex(false), target.part() == LogicPadMenu.Part.PLUS));
            case FILTER -> {
                if (menu.opensFilter()) {
                    press(LogicPadMenu.BUTTON_FILTER);
                }
            }
        }
    }

    private void importClipboard() {
        if (minecraft == null || Chrome.onlyAsks(minecraft, asked, menu, LogicPadMenu.PRESS_IMPORT)) {
            return;
        }
        Chrome.click(minecraft);
        String text = minecraft.keyboardHandler.getClipboard();
        if (text.length() > PadSnapshot.LONGEST_TEXT) {
            text = text.substring(0, PadSnapshot.LONGEST_TEXT);
        }
        PacketDistributor.sendToServer(new ImportPadConfigPayload(menu.containerId, text));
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
}
