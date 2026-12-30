package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * The pocket in the gauge, the corium in the tank beside it (drawn and clicked by the machine
 * window, like every tank), and three lines: the pocket, the box and its depth, the output.
 * Before the box stands, the preview row every controller has.
 */
public class GeothermalTapScreen extends MultiblockScreen<GeothermalTapMenu> {
    public GeothermalTapScreen(GeothermalTapMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        renderGauge(graphics, menu.pocketPermille() / 1000.0, WindowColours.HEAT_LOW, WindowColours.HEAT_HIGH);
    }

    @Override
    protected List<Component> gaugeTooltip() {
        int pocket = menu.pocketPermille();
        return List.of(
                (menu.hasPocket()
                        ? Component.translatable("gui.actualgenerators.pocket", Numbers.grouped((pocket + 5) / 10))
                        : Component.translatable("gui.actualgenerators.pocket.none")),
                Component.translatable("gui.actualgenerators.pocket.hint").withStyle(ChatFormatting.GRAY));
    }
}
