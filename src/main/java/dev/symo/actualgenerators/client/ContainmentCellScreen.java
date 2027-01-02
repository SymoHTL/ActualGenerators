package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.menu.ContainmentCellMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** The size of the black hole in the gauge. There is nothing to press: what it does is thrown at it, piped into it or shot through it. */
public class ContainmentCellScreen extends MultiblockScreen<ContainmentCellMenu> {
    public ContainmentCellScreen(ContainmentCellMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        renderGauge(graphics, menu.holeTenths() / 1000.0, WindowColours.HOLE_LOW, WindowColours.HOLE_HIGH);
    }

    @Override
    protected List<Component> gaugeTooltip() {
        if (menu.holeTenths() <= 0) {
            return List.of(Component.translatable("gui.actualgenerators.halt.no_hole"));
        }
        return List.of(ContainmentCellMenu.sizeLine(menu.holeTenths()),
                Component.translatable("gui.actualgenerators.black_hole.size.hint",
                                Numbers.trimmed(ServerConfig.valueOr(ServerConfig.CELL_BREAKS_ABOVE, 90.0), 1))
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.containment_cell.feeding.hint").withStyle(ChatFormatting.GRAY));
    }
}
