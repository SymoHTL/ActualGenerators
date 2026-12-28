package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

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
        for (Slot slot : menu.slots) {
            if (slot instanceof HatchMenu.FilterSlot && !slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, ModItems.FILTER.toStack());
            }
        }
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (hoveredSlot instanceof HatchMenu.FilterSlot && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.hatch.filter.slot"),
                    Component.translatable("gui.actualgenerators.hatch.filter.slot.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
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

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        return !ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY) && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }
}
