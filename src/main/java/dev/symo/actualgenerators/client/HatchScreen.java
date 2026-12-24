package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * A hatch's window: the machine window as the menu lays it out, plus one thing of its own -- the
 * controller's name on the first line is a link, and a click on it opens the controller's window.
 */
public class HatchScreen extends MachineScreen<HatchMenu> {
    public HatchScreen(HatchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics) {
        super.renderMachineExtras(graphics);
        for (Slot slot : menu.slots) {
            if (slot instanceof HatchMenu.FilterSlot && !slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.FILTER.toStack());
            }
        }
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (hoveredSlot instanceof HatchMenu.FilterSlot && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.hatch.filter.slot"),
                    Component.translatable("gui.actualgenerators.hatch.filter.slot.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        if (overControllerLine(mouseX, mouseY)) {
            graphics.renderTooltip(font, List.of(
                    menu.controllerName().getVisualOrderText(),
                    Component.translatable("gui.actualgenerators.hatch.controller.hint").getVisualOrderText()),
                    mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overControllerLine(mouseX, mouseY)) {
            pressButton(HatchMenu.BUTTON_CONTROLLER);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean overControllerLine(double mouseX, double mouseY) {
        return menu.formed() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.readoutBox(0));
    }
}
