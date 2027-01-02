package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.HatchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;


/** A hatch's window: the machine window as the menu lays it out, with the {@link ControllerTab} beside it. */
public class HatchScreen extends MachineScreen<HatchMenu> {
    public HatchScreen(HatchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        ControllerTab.drawGround(graphics, leftPos, topPos, menu, mouseX, mouseY);
    }

    @Override
    protected void renderSlotHints(GuiGraphics graphics) {
        super.renderSlotHints(graphics);
        ControllerTab.drawPicture(graphics, leftPos, topPos, menu);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, ControllerTab.tooltip(menu), mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY)) {
            pressButton(HatchMenu.BUTTON_CONTROLLER);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
