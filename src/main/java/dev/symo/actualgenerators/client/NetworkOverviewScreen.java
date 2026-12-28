package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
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
 * <p>What has to walk the whole list (the search, the chart's columns) and every word of the rows in
 * sight is worked out when the server said something new, something was typed or the list was scrolled,
 * never per frame. A plain screen: nothing here is a slot.
 */
public class NetworkOverviewScreen extends SlotlessScreen<NetworkOverviewMenu> {
    private static final String SEPARATOR = " · ";

    /** The list as it was when a pad's window was opened from it, for coming back; read once. */
    private record Left(UUID network, String searched, int[] scroll) {
    }

    private static @Nullable Left leftOff;

    private static final ItemStack PAD = new ItemStack(ModItems.LOGIC_PAD.get());
    private static final ItemStack INJECTOR = new ItemStack(ModItems.ENERGY_INJECTOR.get());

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
    /** Every word the window shows, but those of a tooltip. */
    private final List<PadWindowText.Line> words = new ArrayList<>();
    /** The pads in sight, with the pieces for their links. */
    private final List<PadRow> padRows = new ArrayList<>();

    /** A row of the pads' list as it is drawn. */
    private record PadRow(int row, NetworkOverview.Pad pad, ItemStack picture, List<MachineLayout.Box> links) {
    }

    public NetworkOverviewScreen(NetworkOverviewMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, NetworkOverviewMenu.WIDTH, NetworkOverviewMenu.HEIGHT);
        if (leftOff != null && menu.tab() == Tab.PADS && menu.overview().id().equals(leftOff.network())) {
            searched = leftOff.searched();
            System.arraycopy(leftOff.scroll(), 0, scroll, 0, scroll.length);
        }
        leftOff = null;
    }

    @Override
    protected void init() {
        super.init();
        MachineLayout.Box box = NetworkOverviewMenu.SEARCH;
        searchField = new EditBox(font, left + box.x() + 3, top + box.y() + 3, box.width() - 6, box.height() - 6,
                Component.translatable("gui.actualgenerators.overview.search"));
        Chrome.dressTextBox(searchField, OverviewWindowText.search().fit(font::width));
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
            word();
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
        if (searchField != null) {
            searchField.visible = menu.tab() == Tab.PADS;
            if (!searchField.visible && getFocused() == searchField) {
                setFocused(null);
            }
        }
        if (menu.tab() != Tab.PADS || allHere()) {
            scrollBy(0);
        } else {
            word();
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
        return menu.tab() == Tab.LIVE ? NetworkOverviewMenu.CHANNEL_ROWS : NetworkOverviewMenu.rows(menu.tab());
    }

    private boolean energy() {
        return menu.kind() == TransferKind.ENERGY;
    }

    private int scrolled() {
        return scroll[menu.tab().ordinal()];
    }

    private void scrollBy(int lines) {
        scroll[menu.tab().ordinal()] = Mth.clamp(scrolled() + lines, 0, Math.max(0, size() - rows()));
        word();
    }

    /** The line a row shows, or -1 for a row past the list's end. */
    private int at(int row) {
        int index = scrolled() + row;
        return index < size() ? index : -1;
    }

    /** The channel a row of the Live tab stands for: the whole network first. */
    private int channelAt(int line) {
        return line == 0 ? NetworkLedger.EVERY_CHANNEL : channels.get(line - 1).channel();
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

    // ------------------------------------------------------------------ the words

    /** Writes every line again: after news, a scroll or something typed. */
    private void word() {
        words.clear();
        padRows.clear();
        NetworkOverview overview = menu.overview();
        LinkNetworkManager.Access access = overview.access();
        words.add(OverviewWindowText.title(overview.name()));
        words.add(OverviewWindowText.counts(overview.pads(), overview.injectors()));
        words.add(OverviewWindowText.owner(access.ownerName(), access.sharing()));
        words.add(menu.refused() ? OverviewWindowText.refused() : OverviewWindowText.centre(Mth.floor(overview.center().x),
                Mth.floor(overview.center().y), Mth.floor(overview.center().z)));
        switch (menu.tab()) {
            case LIVE -> wordLive();
            case PADS -> wordPads();
            case INJECTORS -> wordInjectors();
        }
    }

    private void wordLive() {
        TransferKind open = menu.kind();
        NetworkOverviewMenu.shownKinds().forEach(kind -> words.add(OverviewWindowText.kind(kind)));
        words.add(OverviewWindowText.total(open, menu.perTick(menu.channel())));
        if (menu.seconds() == 0) {
            words.add(OverviewWindowText.chartEmpty());
        } else if (peak > 0) {
            words.add(OverviewWindowText.peak(open, peak / (double) NetworkLedger.SECOND));
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            int line = at(row);
            int channel = channelAt(line);
            words.add(OverviewWindowText.channelName(row, energy(), channel, line == 0 ? "" : channels.get(line - 1).name()));
            words.add(OverviewWindowText.channelRate(row, open, menu.perTick(channel)));
        }
        if (channels.isEmpty()) {
            words.add(OverviewWindowText.channelsNone(energy()));
        }
        if (!energy()) {
            words.add(OverviewWindowText.busiest(menu.powered(), menu.overview().injectors(), menu.kept(), !menu.things().isEmpty()));
            for (int index = 0; index < cells(); index++) {
                words.add(OverviewWindowText.cellAmount(index, menu.thingAmount(index)));
            }
        }
    }

    private void wordPads() {
        if (found.isEmpty() && allHere()) {
            words.add(OverviewWindowText.padsNone(!searched.isBlank()));
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            NetworkOverview.Pad pad = padAt(at(row));
            if (pad == null) {
                continue;
            }
            ItemStack host = pad.loaded() ? new ItemStack(pad.host()) : ItemStack.EMPTY;
            List<MachineLayout.Box> links = NetworkOverviewMenu.links(row, pad.links());
            padRows.add(new PadRow(row, pad, host.isEmpty() ? PAD : host, links));
            words.add(OverviewWindowText.padName(row, pad));
            words.add(OverviewWindowText.padState(row, menu.overview(), pad));
            if (links.size() < pad.links().size()) {
                words.add(OverviewWindowText.moreLinks(row, links, pad.links().size() - links.size()));
            }
        }
    }

    private void wordInjectors() {
        // Only what was counted is said: the list comes with the first news after the tab was picked.
        if (menu.injectors().isEmpty() && menu.overview().injectors() == 0) {
            words.add(OverviewWindowText.injectorsNone());
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            NetworkOverview.Injector injector = menu.injectors().get(at(row));
            words.add(OverviewWindowText.injectorPlace(row, menu.overview(), injector));
            words.add(OverviewWindowText.injectorState(row, injector));
            if (injector.loaded()) {
                words.add(OverviewWindowText.injectorPays(row, injector));
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected MachineLayout.Box firstPlace() {
        return MachineLayout.WIDE_HEADER_PICTURE;
    }

    /** The window goes under the widgets, so it is part of the background: the grounds in one draw, then the pictures, then the words. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Paint.together(graphics, () -> {
            Chrome.window(graphics, left, top, NetworkOverviewMenu.WIDTH, NetworkOverviewMenu.HEIGHT, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
            groundHead(graphics, mouseX, mouseY);
            switch (menu.tab()) {
                case LIVE -> groundLive(graphics, mouseX, mouseY);
                case PADS -> groundPads(graphics, mouseX, mouseY);
                case INJECTORS -> groundInjectors(graphics, mouseX, mouseY);
            }
        });
        drawPictures(graphics);
        Paint.together(graphics, () -> words.forEach(line -> Chrome.drawLine(graphics, font, left, top, line)));
    }

    private void groundHead(GuiGraphics graphics, int mouseX, int mouseY) {
        if (WayBack.leads(menu)) {
            WayBack.draw(graphics, left, top, firstPlace(), mouseX, mouseY);
        } else {
            Chrome.icon(graphics, left, top, firstPlace(), Icons.EYE, Accents.PADS);
        }
        MachineLayout.Box title = NetworkOverviewMenu.TITLE;
        Chrome.swatch(graphics, left + title.x(), top + title.y(), 8, 8, Chrome.networkColour(menu.overview().colour()));
        for (Tab tab : Tab.values()) {
            MachineLayout.Box ear = NetworkOverviewMenu.tab(tab);
            boolean open = tab == menu.tab();
            boolean hovered = over(mouseX, mouseY, ear);
            if (tab == Tab.LIVE) {
                Chrome.bayTab(graphics, left, top, ear, Icons.STATISTICS, open, Accents.PADS, hovered);
            } else {
                Chrome.bayEar(graphics, left, top, ear, open, Accents.PADS, hovered);
            }
        }
    }

    private void groundLive(GuiGraphics graphics, int mouseX, int mouseY) {
        for (TransferKind kind : NetworkOverviewMenu.shownKinds()) {
            MachineLayout.Box tab = NetworkOverviewMenu.kind(kind);
            Chrome.tab(graphics, left, top, tab, kind == menu.kind(), mouseX, mouseY);
            MachineLayout.Box at = Icons.kind(kind).in(StatisticsMenu.tabPicture(tab));
            Chrome.kindPicture(graphics, kind, left + at.x(), top + at.y());
        }
        Chrome.glass(graphics, left, top, NetworkOverviewMenu.CHART_GLASS, Accents.PADS);
        groundChart(graphics, mouseX, mouseY);
        Chrome.glass(graphics, left, top, NetworkOverviewMenu.channelsGlass(energy()), WindowColours.EDGE);
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            int channel = channelAt(at(row));
            MachineLayout.Box box = NetworkOverviewMenu.channel(row, energy());
            Chrome.choice(graphics, left, top, box, channel == menu.channel(), mouseX, mouseY);
            if (channel != NetworkLedger.EVERY_CHANNEL) {
                Paint.fill(graphics, left + box.x() + 1, top + box.y() + 1, 3, box.height() - 2, Chrome.channelColour(channel));
            }
        }
        drawBar(graphics, NetworkOverviewMenu.channelBar(energy()));
        if (energy()) {
            return;
        }
        Chrome.glass(graphics, left, top, NetworkOverviewMenu.BUSIEST_GLASS, WindowColours.EDGE);
        for (int index = 0; index < cells(); index++) {
            MachineLayout.Box cell = NetworkOverviewMenu.cell(index);
            boolean hovered = over(mouseX, mouseY, cell);
            Paint.round(graphics, left + cell.x(), top + cell.y(), cell.width(), cell.height(), WindowColours.CHART_ROW);
            Paint.ring(graphics, left + cell.x(), top + cell.y(), cell.width(), cell.height(),
                    hovered ? WindowColours.EDGE_HOVERED : WindowColours.PANEL_LINE);
        }
    }

    /** How many of the busiest things there are to show. */
    private int cells() {
        return Math.min(menu.things().size(), NetworkOverviewMenu.CELLS);
    }

    /** A column a second, the last one at the right, as high as the busiest second in sight lets it be. */
    private void groundChart(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box chart = NetworkOverviewMenu.CHART;
        int x = left + chart.x();
        int y = top + chart.y();
        Paint.fill(graphics, x, y, chart.width(), chart.height(), WindowColours.CHART);
        for (int line = 1; line <= NetworkOverviewMenu.GRID; line++) {
            Paint.fill(graphics, x, y + chart.height() - 1 - line * (chart.height() - 2) / NetworkOverviewMenu.GRID, chart.width(), 1, WindowColours.CHART_GRID);
        }
        int bottom = y + chart.height();
        int room = chart.height() - 1;
        int ink = menu.kind() == TransferKind.ITEM ? WindowColours.ACCENT : WindowColours.kindInk(menu.kind());
        for (int ago = 0; ago < menu.seconds(); ago++) {
            if (columns[ago] > 0) {
                int from = left + NetworkOverviewMenu.columnX(ago);
                int width = left + NetworkOverviewMenu.columnX(ago - 1) - from;
                int height = Math.max(1, (int) Math.round(room * (columns[ago] / (double) peak)));
                Paint.down(graphics, from, bottom - height, width, height, WindowColours.at(ink, 150), WindowColours.at(ink, 40));
                Paint.fill(graphics, from, bottom - height, width, 1, ink);
            }
        }
        int hovered = secondUnder(mouseX, mouseY);
        if (hovered >= 0) {
            int from = NetworkOverviewMenu.columnX(hovered);
            Paint.fill(graphics, left + from, y, NetworkOverviewMenu.columnX(hovered - 1) - from, chart.height(), WindowColours.CHART_PICKED);
        }
    }

    /** How many seconds ago the column under the mouse was, or -1 for none. */
    private int secondUnder(int mouseX, int mouseY) {
        if (!over(mouseX, mouseY, NetworkOverviewMenu.CHART)) {
            return -1;
        }
        for (int ago = 0; ago < menu.seconds(); ago++) {
            if (mouseX - left >= NetworkOverviewMenu.columnX(ago)) {
                return mouseX - left < NetworkOverviewMenu.columnX(ago - 1) ? ago : -1;
            }
        }
        return -1;
    }

    private void groundPads(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.glass(graphics, left, top, NetworkOverviewMenu.LIST_GLASS, Accents.PADS);
        Chrome.typingGround(graphics, left, top, NetworkOverviewMenu.SEARCH);
        for (PadRow each : padRows) {
            NetworkOverview.Pad pad = each.pad();
            MachineLayout.Box open = NetworkOverviewMenu.openButton(each.row());
            boolean opens = menu.canOpen(pad);
            groundRow(graphics, each.row(), pad.at(), !pad.loaded() ? WindowColours.AWAY : OverviewWindowText.trouble(pad) == null ? WindowColours.GOES : WindowColours.STUCK,
                    opens && over(mouseX, mouseY, open), mouseX, mouseY);
            for (int link = 0; link < each.links().size(); link++) {
                groundLink(graphics, each.links().get(link), pad.links().get(link));
            }
            if (opens) {
                Chrome.iconButton(graphics, left, top, open, Chrome.STEPPER, NetworkOverviewMenu.openIcon(), mouseX, mouseY);
            }
        }
        drawBar(graphics, NetworkOverviewMenu.listBar(Tab.PADS));
    }

    /** What a pad does on one channel: its colour, the kind, and an arrow for each way that is on. */
    private void groundLink(GuiGraphics graphics, MachineLayout.Box box, NetworkOverview.Link link) {
        int x = left + box.x();
        int y = top + box.y();
        int colour = Chrome.channelColour(link.channel());
        Paint.round(graphics, x, y, box.width(), box.height(), NetworkOverviewMenu.linkGround(link.channel()));
        Paint.fill(graphics, x, y + 1, 2, box.height() - 2, colour);
        Icons.Icon kind = Icons.kind(link.kind());
        Paint.icon(graphics, kind, x + 3, y + (box.height() - kind.height()) / 2, colour);
        int at = x + 17;
        for (PadAction action : NetworkOverviewMenu.arrows(link)) {
            Icons.Icon arrow = FilterMenu.icon(action);
            Chrome.glyph(graphics, arrow.rows(), at + (NetworkOverviewMenu.ARROW_PITCH - 1 - arrow.width()) / 2, y + (box.height() - arrow.height()) / 2,
                    NetworkOverviewMenu.arrowInk(link.channel(), action));
            at += NetworkOverviewMenu.ARROW_PITCH;
        }
    }

    private void groundInjectors(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.glass(graphics, left, top, NetworkOverviewMenu.LIST_GLASS, Accents.PADS);
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            NetworkOverview.Injector injector = menu.injectors().get(at(row));
            groundRow(graphics, row, injector.at(), !injector.loaded() ? WindowColours.AWAY : injector.stored() > 0 ? WindowColours.GOES : WindowColours.STUCK,
                    false, mouseX, mouseY);
            if (injector.loaded() && injector.capacity() > 0) {
                MachineLayout.Box energy = NetworkOverviewMenu.rowEnergy(row);
                Paint.energyAcross(graphics, left + energy.x(), top + energy.y(), energy.width(), energy.height(),
                        injector.stored() / (double) injector.capacity(), injector.paid() > 0);
            }
        }
        drawBar(graphics, NetworkOverviewMenu.listBar(Tab.INJECTORS));
    }

    /** A row's ground and the bar that says how the block stands. It blinks in step with the block it lit in the world. */
    private void groundRow(GuiGraphics graphics, int row, GlobalPos at, int state, boolean elsewhere, int mouseX, int mouseY) {
        MachineLayout.Box box = NetworkOverviewMenu.row(menu.tab(), row);
        MachineLayout.Box bar = NetworkOverviewMenu.rowBar(menu.tab(), row);
        Chrome.box(graphics, left, top, box, Chrome.BUTTON_EDGE, WindowColours.ROW, elsewhere ? -1 : mouseX, elsewhere ? -1 : mouseY);
        int colour = state;
        if (LinkOverlayRenderer.isHighlighted(at)) {
            colour = LinkOverlayRenderer.flashOn() ? WindowColours.FLASH_ON : WindowColours.FLASH_OFF;
            Paint.ring(graphics, left + box.x(), top + box.y(), box.width(), box.height(), colour);
        }
        Paint.fill(graphics, left + bar.x(), top + bar.y(), bar.width(), bar.height(), colour);
    }

    private void drawPictures(GuiGraphics graphics) {
        Chrome.earItem(graphics, left, top, NetworkOverviewMenu.tab(Tab.PADS), PAD);
        Chrome.earItem(graphics, left, top, NetworkOverviewMenu.tab(Tab.INJECTORS), INJECTOR);
        switch (menu.tab()) {
            case LIVE -> {
                for (int index = 0; !energy() && index < cells(); index++) {
                    MachineLayout.Box cell = NetworkOverviewMenu.cell(index);
                    Chrome.drawEntry(graphics, menu.things().get(index), left + cell.x() + 2, top + cell.y() + 2);
                }
            }
            case PADS -> padRows.forEach(each -> drawPicture(graphics, each.row(), each.picture()));
            case INJECTORS -> {
                for (int row = 0; row < rows() && at(row) >= 0; row++) {
                    drawPicture(graphics, row, INJECTOR);
                }
            }
        }
    }

    private void drawPicture(GuiGraphics graphics, int row, ItemStack picture) {
        MachineLayout.Box box = NetworkOverviewMenu.rowPicture(menu.tab(), row);
        graphics.renderFakeItem(picture, left + box.x(), top + box.y());
    }

    private void drawBar(GuiGraphics graphics, MachineLayout.Box bar) {
        Chrome.scrollbar(graphics, left, top, bar, scrolled(), size(), rows());
    }

    // ------------------------------------------------------------------ tooltips

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.actualgenerators.overview." + key, args);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        if (menu.refused() && over(mouseX, mouseY, NetworkOverviewMenu.CENTRE)) {
            return List.of(tr("refused.tip"));
        }
        for (Tab tab : Tab.values()) {
            if (over(mouseX, mouseY, NetworkOverviewMenu.tab(tab))) {
                return List.of(OverviewWindowText.tab(tab));
            }
        }
        if (menu.tab() == Tab.LIVE) {
            return liveTooltip(mouseX, mouseY);
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            if (!over(mouseX, mouseY, NetworkOverviewMenu.row(menu.tab(), row))) {
                continue;
            }
            if (menu.tab() == Tab.INJECTORS) {
                return injectorTooltip(menu.injectors().get(at(row)));
            }
            NetworkOverview.Pad pad = padAt(at(row));
            if (pad == null) {
                return List.of();
            }
            return menu.canOpen(pad) && over(mouseX, mouseY, NetworkOverviewMenu.openButton(row))
                    ? List.of(tr("open")) : padTooltip(pad);
        }
        return List.of();
    }

    private List<Component> liveTooltip(int mouseX, int mouseY) {
        if (over(mouseX, mouseY, NetworkOverviewMenu.TOTAL)) {
            return List.of(tr("total.tip"));
        }
        int ago = secondUnder(mouseX, mouseY);
        if (ago >= 0) {
            Component rate = OverviewWindowText.rateText(menu.kind(), columns[ago] / (double) NetworkLedger.SECOND);
            return List.of(ago == 0 ? tr("chart.now", rate) : tr("chart.ago", Numbers.grouped(ago), rate));
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            if (at(row) > 0 && over(mouseX, mouseY, NetworkOverviewMenu.channel(row, energy()))) {
                return channelTooltip(channels.get(at(row) - 1));
            }
        }
        for (int index = 0; !energy() && index < cells(); index++) {
            if (over(mouseX, mouseY, NetworkOverviewMenu.cell(index))) {
                FilterContents.Entry thing = menu.things().get(index);
                return List.of(Chrome.entryName(thing),
                        OverviewWindowText.cellTip(menu.kind(), menu.thingAmount(index), menu.kept()).copy().withStyle(ChatFormatting.GRAY),
                        OverviewWindowText.rateText(menu.kind(), menu.thingPerTick(index)).copy().withStyle(ChatFormatting.GRAY));
            }
        }
        return List.of();
    }

    private List<Component> channelTooltip(NetworkOverview.Channel channel) {
        NetworkOverview.Users users = channel.users(menu.pads());
        return List.of(Chrome.channelName(channel.channel()), OverviewWindowText.kindsOf(channel).copy().withStyle(ChatFormatting.GRAY),
                tr("channel.counts.tip", Numbers.grouped(users.senders()), Numbers.grouped(users.receivers()))
                        .withStyle(ChatFormatting.GRAY));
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

    /** The row has a picture and arrows in the channel's colour; here it is in words. */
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
                : tr("row.hint").withStyle(ChatFormatting.GRAY));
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

    private boolean press(int button) {
        Chrome.press(minecraft, menu.containerId, button);
        return true;
    }

    private boolean clicked(double mouseX, double mouseY) {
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
        for (TransferKind kind : NetworkOverviewMenu.shownKinds()) {
            if (kind != menu.kind() && over(mouseX, mouseY, NetworkOverviewMenu.kind(kind))) {
                return press(NetworkOverviewMenu.BUTTON_KIND_BASE + NetworkOverviewMenu.KINDS.indexOf(kind));
            }
        }
        for (int row = 0; row < rows() && at(row) >= 0; row++) {
            int channel = channelAt(at(row));
            if (channel != menu.channel() && over(mouseX, mouseY, NetworkOverviewMenu.channel(row, energy()))) {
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
}
