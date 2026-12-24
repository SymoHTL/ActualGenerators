package dev.symo.actualgenerators.client;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import org.jetbrains.annotations.Nullable;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * A network, read: one scrolling list of lines under its name. The channels that carry
 * something, then every pad (a dot for its reach: green in, red out, grey unloaded), then every
 * injector. Hovering a line tells the rest. A plain screen: nothing here is a slot.
 */
public class NetworkOverviewScreen extends Screen implements MenuAccess<NetworkOverviewMenu> {
    private static final int IN_REACH = 0xFF4CA86B;
    private static final int OUT_OF_REACH = 0xFFE04040;
    private static final int UNLOADED = 0xFF8A8A8A;
    private static final String SEPARATOR = " · ";

    /**
     * One line of the list: its words as the menu's side wrote them, the colour of the dot
     * before them (nought where the row has none), and what hovering it says.
     */
    private record Line(OverviewWindowText.Row row, int dot, List<Component> tooltip, @Nullable GlobalPos target) {
        static Line plain(OverviewWindowText.Row row) {
            return new Line(row, 0, List.of(), null);
        }
    }

    private final NetworkOverviewMenu menu;
    private final List<Line> lines = new ArrayList<>();
    private int scroll;
    private int left;
    private int top;

    public NetworkOverviewScreen(NetworkOverviewMenu menu, Inventory playerInventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public NetworkOverviewMenu getMenu() {
        return menu;
    }

    @Override
    protected void init() {
        left = (width - NetworkOverviewMenu.WIDTH) / 2;
        top = (height - NetworkOverviewMenu.HEIGHT) / 2;
        lines.clear();
        NetworkOverview overview = menu.overview();

        lines.add(Line.plain(OverviewWindowText.channelsHeader()));
        if (overview.channels().isEmpty()) {
            lines.add(Line.plain(OverviewWindowText.channelsNone()));
        }
        for (NetworkOverview.Channel channel : overview.channels()) {
            lines.add(channelLine(channel));
        }

        lines.add(Line.plain(OverviewWindowText.padsHeader(overview.pads().size())));
        for (NetworkOverview.Pad pad : overview.pads()) {
            lines.add(padLine(overview, pad));
        }

        lines.add(Line.plain(OverviewWindowText.injectorsHeader(overview.injectors().size())));
        if (overview.injectors().isEmpty()) {
            lines.add(Line.plain(OverviewWindowText.injectorsNone()));
        }
        for (NetworkOverview.Injector injector : overview.injectors()) {
            lines.add(injectorLine(overview, injector));
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, lines.size() - NetworkOverviewMenu.ROWS));
    }

    // ------------------------------------------------------------------ the lines

    private static Line channelLine(NetworkOverview.Channel channel) {
        // The row shortens what the channel carries to letters where the names do not fit;
        // the tooltip always has the names.
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(Chrome.channelName(channel.channel()));
        tooltip.add(OverviewWindowText.kindsOf(channel).copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("gui.actualgenerators.overview.channel.counts.tip",
                Numbers.grouped(channel.senders()), Numbers.grouped(channel.receivers())).withStyle(ChatFormatting.DARK_GRAY));
        return new Line(OverviewWindowText.channel(channel), Chrome.channelColour(channel.channel()) | 0xFF000000, tooltip, null);
    }

    private static Line padLine(NetworkOverview overview, NetworkOverview.Pad pad) {
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(position(overview, pad.at()).append(SEPARATOR)
                .append(Component.translatable("gui.actualgenerators.facing." + pad.face().getName())));
        if (!pad.label().isEmpty()) {
            tooltip.add(Component.literal(pad.label()).withStyle(ChatFormatting.AQUA));
        }
        int dot;
        if (!pad.loaded()) {
            dot = UNLOADED;
            tooltip.add(Component.translatable("gui.actualgenerators.overview.pad.unloaded").withStyle(ChatFormatting.GRAY));
        } else if (pad.inReach()) {
            dot = IN_REACH;
            tooltip.add(Component.translatable("gui.actualgenerators.overview.pad.reach", pad.reach().extent()).withStyle(ChatFormatting.GREEN));
        } else {
            dot = OUT_OF_REACH;
            tooltip.add(Component.translatable("gui.actualgenerators.overview.pad.out", pad.reach().extent()).withStyle(ChatFormatting.RED));
        }
        if (pad.loaded() && pad.links().isEmpty()) {
            tooltip.add(Component.translatable("gui.actualgenerators.overview.pad.idle").withStyle(ChatFormatting.GRAY));
        }
        for (NetworkOverview.Link link : pad.links()) {
            // The row has a kind letter and arrows in the channel's colour; here it is in words.
            List<Component> roles = new ArrayList<>();
            if (link.send()) {
                roles.add(Component.translatable("gui.actualgenerators.overview.link.sends"));
            }
            if (link.receive()) {
                roles.add(Component.translatable("gui.actualgenerators.overview.link.receives"));
            }
            if (link.push()) {
                roles.add(Component.translatable("gui.actualgenerators.overview.link.door"));
            }
            MutableComponent line = Chrome.channelName(link.channel()).copy().append(SEPARATOR).append(kindName(link.kind()));
            String joiner = SEPARATOR;
            for (Component role : roles) {
                line.append(joiner).append(role);
                joiner = ", ";
            }
            tooltip.add(line.withStyle(style -> style.withColor(Chrome.channelColour(link.channel()) & 0xFFFFFF)));
        }
        tooltip.add(Component.translatable("gui.actualgenerators.overview.row.hint").withStyle(ChatFormatting.DARK_GRAY));
        return new Line(OverviewWindowText.pad(overview, pad), dot, tooltip, pad.at());
    }

    private static Line injectorLine(NetworkOverview overview, NetworkOverview.Injector injector) {
        OverviewWindowText.Row row = OverviewWindowText.injector(overview, injector);
        if (!injector.loaded()) {
            return new Line(row, UNLOADED, List.of(
                    Component.translatable("gui.actualgenerators.overview.pad.unloaded").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.actualgenerators.overview.row.hint").withStyle(ChatFormatting.DARK_GRAY)), injector.at());
        }
        boolean flat = injector.stored() <= 0;
        return new Line(row, flat ? OUT_OF_REACH : IN_REACH, List.of(
                Component.translatable("gui.actualgenerators.overview.injector.tip", Numbers.grouped(injector.stored()), Numbers.grouped(injector.capacity())),
                Component.translatable("gui.actualgenerators.overview.row.hint").withStyle(ChatFormatting.DARK_GRAY)), injector.at());
    }

    private static MutableComponent position(NetworkOverview overview, GlobalPos at) {
        return OverviewWindowText.position(overview, at);
    }

    private static Component kindName(TransferKind kind) {
        return OverviewWindowText.kindName(kind);
    }

    private static final int FLASH_ON = 0xFFFF4040;
    private static final int FLASH_OFF = 0xFF802020;

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        NetworkOverview overview = menu.overview();
        Chrome.panel(graphics, left, top, NetworkOverviewMenu.WIDTH, NetworkOverviewMenu.HEIGHT);

        MachineLayout.Box titleBox = NetworkOverviewMenu.TITLE;
        int x = left + titleBox.x();
        int y = top + titleBox.y();
        graphics.fill(x, y, x + 8, y + 8, Chrome.networkColour(overview.colour()));
        Chrome.drawLine(graphics, font, left, top,
                OverviewWindowText.title(overview.name(), overview.pads().size(), overview.injectors().size()));
        LinkNetworkManager.Access access = overview.access();
        Chrome.drawLine(graphics, font, left, top, OverviewWindowText.owner(access.ownerName(), access.sharing()));
        Chrome.drawLine(graphics, font, left, top, OverviewWindowText.centre(
                Mth.floor(overview.center().x), Mth.floor(overview.center().y), Mth.floor(overview.center().z)));

        for (int index = 0; index < NetworkOverviewMenu.ROWS && scroll + index < lines.size(); index++) {
            Line line = lines.get(scroll + index);
            MachineLayout.Box row = NetworkOverviewMenu.row(index);
            int rowX = left + row.x();
            int rowY = top + row.y();
            boolean flashing = line.target() != null && LinkOverlayRenderer.isHighlighted(line.target());
            int red = LinkOverlayRenderer.flashOn() ? FLASH_ON : FLASH_OFF;
            if (line.target() != null && Chrome.isOver(mouseX, mouseY, left, top, row)) {
                graphics.fill(rowX, rowY, rowX + row.width(), rowY + row.height(), Chrome.HOVER);
            }
            if (flashing) {
                // The row blinks in step with the block it lit in the world, until the flash is over.
                graphics.renderOutline(rowX, rowY, row.width(), row.height(), red);
            }
            if (line.dot() != 0) {
                graphics.fill(rowX + 2, rowY + 3, rowX + 8, rowY + 9, flashing ? red : line.dot());
            }
            Chrome.drawLine(graphics, font, left, top, line.row().line(index));
        }
        if (lines.size() > NetworkOverviewMenu.ROWS) {
            MachineLayout.Box bar = NetworkOverviewMenu.SCROLLBAR;
            int barX = left + bar.x();
            int barY = top + bar.y();
            graphics.fill(barX, barY, barX + bar.width(), barY + bar.height(), Chrome.DARK);
            int thumb = Math.max(8, bar.height() * NetworkOverviewMenu.ROWS / lines.size());
            int travel = bar.height() - thumb;
            int at = barY + travel * scroll / (lines.size() - NetworkOverviewMenu.ROWS);
            graphics.fill(barX, at, barX + bar.width(), at + thumb, Chrome.ACCENT);
        }
        Chrome.box(graphics, left, top, NetworkOverviewMenu.BACK_BUTTON, Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
        Chrome.drawLine(graphics, font, left, top, OverviewWindowText.back());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int index = 0; index < NetworkOverviewMenu.ROWS && scroll + index < lines.size(); index++) {
            Line line = lines.get(scroll + index);
            if (!line.tooltip().isEmpty() && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.row(index))) {
                List<Component> tooltip = line.tooltip();
                if (line.target() != null && LinkOverlayRenderer.isHighlighted(line.target())) {
                    tooltip = new ArrayList<>(tooltip);
                    tooltip.add(Component.translatable("gui.actualgenerators.overview.row.flashing").withStyle(ChatFormatting.RED));
                }
                graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && minecraft != null && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.BACK_BUTTON)) {
            Chrome.press(minecraft, menu.containerId, NetworkOverviewMenu.BUTTON_BACK);
            return true;
        }
        // A pad or injector row: the block flashes red in the world for a while, through walls, so it can be found.
        if (button == 0) {
            for (int index = 0; index < NetworkOverviewMenu.ROWS && scroll + index < lines.size(); index++) {
                Line line = lines.get(scroll + index);
                if (line.target() != null && Chrome.isOver(mouseX, mouseY, left, top, NetworkOverviewMenu.row(index))) {
                    LinkOverlayRenderer.highlight(line.target());
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int most = Math.max(0, lines.size() - NetworkOverviewMenu.ROWS);
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, most);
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
