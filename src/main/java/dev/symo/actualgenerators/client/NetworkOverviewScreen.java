package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.NetworkTraffic;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A network, read: what it moves, its pads, its injectors, a tab each. The menu decides and this
 * draws: every word is one of {@link OverviewWindowText}'s, every place one of {@link
 * NetworkOverviewMenu}'s.
 *
 * <p>What has to walk the whole list (the search, the chart's columns) is worked out when the
 * server said something new or something was typed, never per frame; a frame draws the rows in
 * sight and nothing else. A plain screen: nothing here is a slot.
 */
public class NetworkOverviewScreen extends Screen implements MenuAccess<NetworkOverviewMenu> {
    private static final int IN_REACH = 0xFF4CA86B;
    private static final int OUT_OF_REACH = 0xFFE04040;
    private static final int UNLOADED = 0xFF8A8A8A;
    private static final int FLASH_ON = 0xFFFF4040;
    private static final int FLASH_OFF = 0xFF802020;
    private static final int CHART_BACK = 0xFF2B2B2B;
    private static final String SEPARATOR = " · ";

    /** The list as it was when a pad's window was opened from it, for coming back; read once. */
    private record Left(UUID network, String searched, int[] scroll) {
    }

    private static @Nullable Left leftOff;

    private final NetworkOverviewMenu menu;
    private int left;
    private int top;
    private @Nullable EditBox searchField;
    private String searched = "";
    /** How far each tab's list is scrolled; on the Live tab, the channels. */
    private final int[] scroll = new int[Tab.values().length];

    // Worked out once per news from the server.
    private int seenVersion = -1;
    private List<Integer> found = List.of();
    private List<NetworkOverview.Channel> channels = List.of();
    private final long[] columns = new long[NetworkOverviewMenu.CHART_SECONDS];
    private long peak;
    private double total;

    public NetworkOverviewScreen(NetworkOverviewMenu menu, Inventory playerInventory, Component title) {
        super(title);
        this.menu = menu;
        if (leftOff != null && menu.tab() == Tab.PADS && menu.overview().id().equals(leftOff.network())) {
            searched = leftOff.searched();
            System.arraycopy(leftOff.scroll(), 0, scroll, 0, scroll.length);
        }
        leftOff = null;
    }

    @Override
    public NetworkOverviewMenu getMenu() {
        return menu;
    }

    @Override
    protected void init() {
        left = (width - NetworkOverviewMenu.WIDTH) / 2;
        top = (height - NetworkOverviewMenu.HEIGHT) / 2;
        MachineLayout.Box box = NetworkOverviewMenu.SEARCH;
        searchField = new EditBox(font, left + box.x() + 3, top + box.y() + 3, box.width() - 6, box.height() - 6,
                Component.translatable("gui.actualgenerators.overview.search"));
        searchField.setBordered(false);
        searchField.setHint(OverviewWindowText.search().fit(font::width).copy().withStyle(ChatFormatting.DARK_GRAY));
        searchField.setValue(searched);
        searchField.setResponder(this::search);
        addRenderableWidget(searchField);
        seenVersion = -1;
        catchUp();
    }

    private void search(String typed) {
        if (!typed.equals(searched)) {
            searched = typed;
            scroll[Tab.PADS.ordinal()] = 0;
            found = menu.found(typed);
        }
    }

    /** What the server said last, worked out for drawing. */
    private void catchUp() {
        if (seenVersion == menu.version()) {
            return;
        }
        seenVersion = menu.version();
        found = menu.found(searched);
        channels = menu.channels();
        peak = 0;
        for (int ago = 0; ago < columns.length; ago++) {
            columns[ago] = menu.second(menu.channel(), ago);
            peak = Math.max(peak, columns[ago]);
        }
        total = menu.perTick(menu.channel());
        if (searchField != null) {
            searchField.visible = menu.tab() == Tab.PADS;
            if (!searchField.visible && getFocused() == searchField) {
                setFocused(null);
            }
        }
        if (menu.tab() != Tab.PADS || allHere()) {
            scrollBy(0);
        }
    }

    /** Whether every pad has arrived: they come in parts, and a list still growing keeps the place it was left at. */
    private boolean allHere() {
        return menu.pads().size() >= menu.overview().pads();
    }

    // ------------------------------------------------------------------ the lists

    /** How many lines the open tab's list has, and how many of them are in sight. */
    private int size() {
        return switch (menu.tab()) {
            case LIVE -> channels.size() + 1;
            case PADS -> found.size();
            case INJECTORS -> menu.injectors().size();
        };
    }

    private int rows() {
        return menu.tab() == Tab.LIVE ? channelRows() : NetworkOverviewMenu.rows(menu.tab());
    }

    private int channelRows() {
        return energy() ? NetworkOverviewMenu.ENERGY_CHANNEL_ROWS : NetworkOverviewMenu.CHANNEL_ROWS;
    }

    private boolean energy() {
        return menu.kind() == TransferKind.ENERGY;
    }

    private int scrolled() {
        return scroll[menu.tab().ordinal()];
    }

    private void scrollBy(int lines) {
        scroll[menu.tab().ordinal()] = Mth.clamp(scrolled() + lines, 0, Math.max(0, size() - rows()));
    }

    /** The line a row shows, or -1 for a row past the list's end. */
    private int at(int row) {
        int index = scrolled() + row;
        return index < size() ? index : -1;
    }

    /** The channel a row of the Live tab stands for: the whole network first. */
    private int channelAt(int line) {
        return line == 0 ? NetworkTraffic.EVERY_CHANNEL : channels.get(line - 1).channel();
    }

    private NetworkOverview.@Nullable Pad padAt(int line) {
        return menu.pads().get(found.get(line));
    }

    /** What a click on a row of the pads or the injectors lights in the world. */
    private @Nullable GlobalPos targetAt(int line) {
        if (menu.tab() == Tab.INJECTORS) {
            return menu.injectors().get(line).at();
        }
        NetworkOverview.Pad pad = padAt(line);
        return pad == null ? null : pad.at();
    }

    // ------------------------------------------------------------------ drawing

    /** The panel goes under the widgets, so it is part of the background. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Chrome.panel(graphics, left, top, NetworkOverviewMenu.WIDTH, NetworkOverviewMenu.HEIGHT);
        drawHead(graphics, mouseX, mouseY);
        switch (menu.tab()) {
            case LIVE -> drawLive(graphics, mouseX, mouseY);
            case PADS -> drawPads(graphics, mouseX, mouseY);
            case INJECTORS -> drawInjectors(graphics, mouseX, mouseY);
        }
        Chrome.box(graphics, left, top, NetworkOverviewMenu.BACK_BUTTON, Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
        draw(graphics, OverviewWindowText.back());
        if (menu.refused()) {
            draw(graphics, OverviewWindowText.refused());
        }
    }

    private void draw(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, left, top, line);
    }

    private void drawHead(GuiGraphics graphics, int mouseX, int mouseY) {
        NetworkOverview overview = menu.overview();
        int x = left + NetworkOverviewMenu.TITLE.x();
        int y = top + NetworkOverviewMenu.TITLE.y();
        graphics.fill(x, y, x + 8, y + 8, Chrome.networkColour(overview.colour()));
        draw(graphics, OverviewWindowText.title(overview.name(), overview.pads(), overview.injectors()));
        LinkNetworkManager.Access access = overview.access();
        draw(graphics, OverviewWindowText.owner(access.ownerName(), access.sharing()));
        draw(graphics, OverviewWindowText.centre(Mth.floor(overview.center().x), Mth.floor(overview.center().y),
                Mth.floor(overview.center().z)));
        for (Tab tab : Tab.values()) {
            boolean open = tab == menu.tab();
            Chrome.box(graphics, left, top, NetworkOverviewMenu.tab(tab), open ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    open ? Chrome.ACCENT : Chrome.DARK, open ? -1 : mouseX, open ? -1 : mouseY);
            draw(graphics, OverviewWindowText.tab(tab));
        }
    }

    private void drawLive(GuiGraphics graphics, int mouseX, int mouseY) {
        List<TransferKind> kinds = NetworkOverviewMenu.shownKinds();
        for (int index = 0; index < kinds.size(); index++) {
            TransferKind kind = kinds.get(index);
            boolean open = kind == menu.kind();
            MachineLayout.Box box = NetworkOverviewMenu.kind(index);
            int fill = open ? Chrome.ACCENT : Chrome.DARK;
            Chrome.box(graphics, left, top, box, open ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, fill, open ? -1 : mouseX, open ? -1 : mouseY);
            String[] glyph = LogicPadScreen.GLYPHS[kind.ordinal()];
            Chrome.glyph(graphics, glyph, left + box.x() + (box.width() - glyph[0].length()) / 2,
                    top + box.y() + (box.height() - glyph.length) / 2, LogicPadScreen.kindInk(kind, Chrome.INK_LIGHT));
        }
        draw(graphics, OverviewWindowText.total(menu.kind(), total));
        drawChart(graphics, mouseX, mouseY);
        drawChannels(graphics, mouseX, mouseY);
        if (energy()) {
            return;
        }
        draw(graphics, OverviewWindowText.busiest(menu.powered(), menu.overview().injectors(), menu.kept(), !menu.things().isEmpty()));
        for (int index = 0; index < menu.things().size() && index < NetworkOverviewMenu.CELLS; index++) {
            MachineLayout.Box cell = NetworkOverviewMenu.cell(index);
            Chrome.slotFrame(graphics, left + cell.x() + 1, top + cell.y() + 1);
            Chrome.drawEntry(graphics, menu.things().get(index), left + cell.x() + 1, top + cell.y() + 1);
            if (Chrome.isOver(mouseX, mouseY, left, top, cell)) {
                graphics.fill(left + cell.x() + 1, top + cell.y() + 1, left + cell.x() + 17, top + cell.y() + 17, Chrome.HOVER);
            }
        }
    }

    /** A column a second, the last one at the right, as high as the busiest second in sight lets it be. */
    private void drawChart(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box chart = NetworkOverviewMenu.CHART;
        int x = left + chart.x();
        int y = top + chart.y();
        graphics.fill(x, y, x + chart.width(), y + chart.height(), Chrome.BUTTON_EDGE);
        graphics.fill(x + 1, y + 1, x + chart.width() - 1, y + chart.height() - 1, CHART_BACK);
        if (menu.seconds() == 0) {
            draw(graphics, OverviewWindowText.chartEmpty());
            return;
        }
        int bottom = y + chart.height() - 1;
        int room = chart.height() - 3;
        int ink = LogicPadScreen.kindInk(menu.kind(), Chrome.ACCENT);
        for (int ago = 0; ago < menu.seconds(); ago++) {
            if (columns[ago] > 0) {
                int column = x + chart.width() - 2 - ago;
                graphics.fill(column, bottom - Math.max(1, (int) Math.round(room * (columns[ago] / (double) peak))), column + 1, bottom, ink);
            }
        }
        int hovered = secondUnder(mouseX, mouseY);
        if (hovered >= 0) {
            int column = x + chart.width() - 2 - hovered;
            graphics.fill(column, y + 1, column + 1, bottom, 0x80FFFFFF);
        }
        if (peak > 0) {
            draw(graphics, OverviewWindowText.peak(menu.kind(), peak / (double) NetworkTraffic.SECOND));
        }
    }

    /** How many seconds ago the column under the mouse was, or -1 for none. */
    private int secondUnder(int mouseX, int mouseY) {
        if (!Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.CHART)) {
            return -1;
        }
        int ago = left + NetworkOverviewMenu.CHART.x() + NetworkOverviewMenu.CHART.width() - 2 - mouseX;
        return ago >= 0 && ago < menu.seconds() ? ago : -1;
    }

    private void drawChannels(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int row = 0; row < channelRows(); row++) {
            int line = at(row);
            if (line < 0) {
                break;
            }
            int channel = channelAt(line);
            MachineLayout.Box box = NetworkOverviewMenu.channel(row);
            boolean picked = channel == menu.channel();
            Chrome.box(graphics, left, top, box, picked ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    picked ? Chrome.ACCENT : Chrome.DARK, picked ? -1 : mouseX, picked ? -1 : mouseY);
            if (channel != NetworkTraffic.EVERY_CHANNEL) {
                graphics.fill(left + box.x() + 3, top + box.y() + 3, left + box.x() + 9, top + box.y() + 9,
                        Chrome.channelColour(channel) | 0xFF000000);
            }
            draw(graphics, OverviewWindowText.channelName(row, channel, line == 0 ? "" : channels.get(line - 1).name()));
            draw(graphics, OverviewWindowText.channelRate(row, menu.kind(), menu.perTick(channel)));
        }
        if (channels.isEmpty()) {
            draw(graphics, OverviewWindowText.channelsNone());
        }
        drawBar(graphics, NetworkOverviewMenu.channelBar(channelRows()));
    }

    private void drawPads(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.box(graphics, left, top, NetworkOverviewMenu.SEARCH, Chrome.BUTTON_EDGE, 0xFF000000, -1, -1);
        if (found.isEmpty() && allHere()) {
            draw(graphics, OverviewWindowText.padsNone(!searched.isBlank()));
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            NetworkOverview.Pad pad = padAt(at(row));
            if (pad == null) {
                continue;
            }
            drawRow(graphics, row, pad.at(), !pad.loaded() ? UNLOADED : pad.inReach() ? IN_REACH : OUT_OF_REACH,
                    pad.loaded() ? new ItemStack(pad.host()) : ItemStack.EMPTY, mouseX, mouseY);
            draw(graphics, OverviewWindowText.padName(row, pad));
            draw(graphics, OverviewWindowText.padState(row, menu.overview(), pad));
            if (menu.canOpen(pad)) {
                Chrome.iconButton(graphics, left, top, NetworkOverviewMenu.openButton(row), Chrome.STEPPER,
                        NetworkOverviewMenu.openIcon(), mouseX, mouseY);
            }
        }
        drawBar(graphics, NetworkOverviewMenu.listBar(Tab.PADS));
    }

    private void drawInjectors(GuiGraphics graphics, int mouseX, int mouseY) {
        // Only what was counted is said: the list comes with the first news after the tab was picked.
        if (menu.injectors().isEmpty() && menu.overview().injectors() == 0) {
            draw(graphics, OverviewWindowText.injectorsNone());
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            NetworkOverview.Injector injector = menu.injectors().get(at(row));
            drawRow(graphics, row, injector.at(), !injector.loaded() ? UNLOADED : injector.stored() > 0 ? IN_REACH : OUT_OF_REACH,
                    new ItemStack(ModItems.ENERGY_INJECTOR.get()), mouseX, mouseY);
            draw(graphics, OverviewWindowText.injectorPlace(row, menu.overview(), injector));
            draw(graphics, OverviewWindowText.injectorState(row, injector));
        }
        drawBar(graphics, NetworkOverviewMenu.listBar(Tab.INJECTORS));
    }

    /** A row's ground, the bar that says how the block stands, and its picture. It blinks in step with the block it lit in the world. */
    private void drawRow(GuiGraphics graphics, int row, GlobalPos at, int state, ItemStack picture, int mouseX, int mouseY) {
        MachineLayout.Box box = NetworkOverviewMenu.row(menu.tab(), row);
        boolean flashing = LinkOverlayRenderer.isHighlighted(at);
        int red = LinkOverlayRenderer.flashOn() ? FLASH_ON : FLASH_OFF;
        Chrome.box(graphics, left, top, box, flashing ? red : Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
        int x = left + box.x();
        int y = top + box.y();
        graphics.fill(x + 1, y + 1, x + 3, y + box.height() - 1, flashing ? red : state);
        graphics.renderFakeItem(picture.isEmpty() ? new ItemStack(ModItems.LOGIC_PAD.get()) : picture, x + 4, y + 1);
    }

    private void drawBar(GuiGraphics graphics, MachineLayout.Box bar) {
        if (size() <= rows()) {
            return;
        }
        int x = left + bar.x();
        int y = top + bar.y();
        graphics.fill(x, y, x + bar.width(), y + bar.height(), Chrome.DARK);
        int thumb = Math.max(8, bar.height() * rows() / size());
        int most = size() - rows();
        int thumbY = y + (bar.height() - thumb) * Math.min(scrolled(), most) / most;
        graphics.fill(x, thumbY, x + bar.width(), thumbY + thumb, Chrome.ACCENT);
    }

    // ------------------------------------------------------------------ tooltips

    /** The tooltip goes over the widgets, so it comes last. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = tooltip(mouseX, mouseY);
        if (!tooltip.isEmpty()) {
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        }
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.actualgenerators.overview." + key, args);
    }

    private List<Component> tooltip(int mouseX, int mouseY) {
        if (menu.refused() && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.NOTICE)) {
            return List.of(tr("refused.tip"));
        }
        if (menu.tab() == Tab.LIVE) {
            return liveTooltip(mouseX, mouseY);
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            if (!Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.row(menu.tab(), row))) {
                continue;
            }
            if (menu.tab() == Tab.INJECTORS) {
                return injectorTooltip(menu.injectors().get(at(row)));
            }
            NetworkOverview.Pad pad = padAt(at(row));
            if (pad == null) {
                return List.of();
            }
            return menu.canOpen(pad) && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.openButton(row))
                    ? List.of(tr("open")) : padTooltip(pad);
        }
        return List.of();
    }

    private List<Component> liveTooltip(int mouseX, int mouseY) {
        List<TransferKind> kinds = NetworkOverviewMenu.shownKinds();
        for (int index = 0; index < kinds.size(); index++) {
            if (Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.kind(index))) {
                return List.of(OverviewWindowText.kindName(kinds.get(index)));
            }
        }
        if (Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.TOTAL)) {
            return List.of(tr("total.tip"));
        }
        int ago = secondUnder(mouseX, mouseY);
        if (ago >= 0) {
            Component rate = OverviewWindowText.rateText(menu.kind(), columns[ago] / (double) NetworkTraffic.SECOND);
            return List.of(ago == 0 ? tr("chart.now", rate) : tr("chart.ago", Numbers.grouped(ago), rate));
        }
        for (int row = 0; row < channelRows() && at(row) >= 0; row++) {
            if (at(row) > 0 && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.channel(row))) {
                return channelTooltip(channels.get(at(row) - 1));
            }
        }
        for (int index = 0; !energy() && index < menu.things().size() && index < NetworkOverviewMenu.CELLS; index++) {
            if (Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.cell(index))) {
                FilterContents.Entry thing = menu.things().get(index);
                return List.of(Chrome.entryName(thing), OverviewWindowText.rateText(menu.kind(), menu.thingPerTick(index))
                        .copy().withStyle(ChatFormatting.GRAY));
            }
        }
        return List.of();
    }

    private List<Component> channelTooltip(NetworkOverview.Channel channel) {
        NetworkOverview.Users users = channel.users(menu.pads());
        return List.of(Chrome.channelName(channel.channel()), OverviewWindowText.kindsOf(channel).copy().withStyle(ChatFormatting.GRAY),
                tr("channel.counts.tip", Numbers.grouped(users.senders()), Numbers.grouped(users.receivers()))
                        .withStyle(ChatFormatting.DARK_GRAY));
    }

    private List<Component> padTooltip(NetworkOverview.Pad pad) {
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(OverviewWindowText.padName(pad));
        if (pad.loaded() && !pad.label().isEmpty()) {
            tooltip.add(pad.host().getName().withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(OverviewWindowText.position(menu.overview(), pad.at()).append(SEPARATOR)
                .append(Component.translatable("gui.actualgenerators.facing." + pad.face().getName())).withStyle(ChatFormatting.GRAY));
        Component extent = menu.overview().reach().extent();
        if (!pad.loaded()) {
            tooltip.add(tr("pad.unloaded").withStyle(ChatFormatting.GRAY));
        } else if (pad.inReach()) {
            tooltip.add(tr("pad.reach", extent).withStyle(ChatFormatting.GREEN));
        } else {
            tooltip.add(tr("pad.out", extent).withStyle(ChatFormatting.RED));
        }
        if (pad.loaded() && pad.paused()) {
            tooltip.add(Component.translatable("gui.actualgenerators.link.pause.paused").withStyle(ChatFormatting.RED));
        }
        if (pad.loaded() && pad.links().isEmpty()) {
            tooltip.add(tr("pad.idle").withStyle(ChatFormatting.GRAY));
        }
        if (pad.systemOff()) {
            tooltip.add(tr("pad.system.off.tip").withStyle(ChatFormatting.RED));
        }
        for (NetworkOverview.Link link : pad.links()) {
            tooltip.add(linkLine(link));
        }
        addFlashHint(tooltip, pad.at());
        return tooltip;
    }

    /** The row has a kind letter and arrows in the channel's colour; here it is in words. */
    private static Component linkLine(NetworkOverview.Link link) {
        MutableComponent line = Chrome.channelName(link.channel()).copy().append(SEPARATOR).append(OverviewWindowText.kindName(link.kind()));
        String joiner = SEPARATOR;
        for (String role : new String[] {link.send() ? "sends" : "", link.receive() ? "receives" : "", link.push() ? "door" : ""}) {
            if (!role.isEmpty()) {
                line.append(joiner).append(tr("link." + role));
                joiner = ", ";
            }
        }
        return line.withStyle(style -> style.withColor(OverviewWindowText.channelColour(link.channel())));
    }

    private List<Component> injectorTooltip(NetworkOverview.Injector injector) {
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(OverviewWindowText.position(menu.overview(), injector.at()));
        if (injector.loaded()) {
            tooltip.add(tr("injector.tip", Numbers.grouped(injector.stored()), Numbers.grouped(injector.capacity())).withStyle(ChatFormatting.GRAY));
            tooltip.add(tr("injector.pays.tip").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(tr("pad.unloaded").withStyle(ChatFormatting.GRAY));
        }
        addFlashHint(tooltip, injector.at());
        return tooltip;
    }

    private static void addFlashHint(List<Component> tooltip, GlobalPos at) {
        tooltip.add(LinkOverlayRenderer.isHighlighted(at) ? tr("row.flashing").withStyle(ChatFormatting.RED)
                : tr("row.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        setFocused(null);
        return button == 0 && minecraft != null && clicked(mouseX, mouseY);
    }

    private boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, left, top, box);
    }

    private boolean press(int button) {
        Chrome.press(minecraft, menu.containerId, button);
        return true;
    }

    private boolean clicked(double mouseX, double mouseY) {
        if (over(mouseX, mouseY, NetworkOverviewMenu.BACK_BUTTON)) {
            return press(NetworkOverviewMenu.BUTTON_BACK);
        }
        for (Tab tab : Tab.values()) {
            if (tab != menu.tab() && over(mouseX, mouseY, NetworkOverviewMenu.tab(tab))) {
                return press(NetworkOverviewMenu.BUTTON_TAB_BASE + tab.ordinal());
            }
        }
        if (menu.tab() == Tab.LIVE) {
            return clickedLive(mouseX, mouseY);
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            if (!over(mouseX, mouseY, NetworkOverviewMenu.row(menu.tab(), row))) {
                continue;
            }
            NetworkOverview.Pad pad = menu.tab() == Tab.PADS ? padAt(at(row)) : null;
            if (pad != null && menu.canOpen(pad) && over(mouseX, mouseY, NetworkOverviewMenu.openButton(row))) {
                leftOff = new Left(menu.overview().id(), searched, scroll);
                return press(NetworkOverviewMenu.BUTTON_PAD_BASE + found.get(at(row)));
            }
            // The block flashes red in the world for a while, through walls, so it can be found.
            GlobalPos target = targetAt(at(row));
            if (target != null) {
                LinkOverlayRenderer.highlight(target);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return false;
    }

    private boolean clickedLive(double mouseX, double mouseY) {
        List<TransferKind> kinds = NetworkOverviewMenu.shownKinds();
        for (int index = 0; index < kinds.size(); index++) {
            if (kinds.get(index) != menu.kind() && over(mouseX, mouseY, NetworkOverviewMenu.kind(index))) {
                return press(NetworkOverviewMenu.BUTTON_KIND_BASE + NetworkOverviewMenu.KINDS.indexOf(kinds.get(index)));
            }
        }
        for (int row = 0; row < channelRows() && at(row) >= 0; row++) {
            int channel = channelAt(at(row));
            if (channel != menu.channel() && over(mouseX, mouseY, NetworkOverviewMenu.channel(row))) {
                return press(NetworkOverviewMenu.BUTTON_CHANNEL_BASE + 1 + channel);
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollBy(-(int) Math.signum(scrollY));
        return true;
    }

    @Override
    public void onClose() {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.closeContainer();
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
