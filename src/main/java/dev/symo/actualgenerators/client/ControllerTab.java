package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.HatchWindow;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The tab of a hatch's window that opens its controller's: the controller itself on an ear in its own colour. */
final class ControllerTab {
    private ControllerTab() {
    }

    /** The ear, among the window's grounds. */
    static void drawGround(GuiGraphics graphics, int left, int top, HatchWindow menu, int mouseX, int mouseY) {
        if (menu.formed()) {
            Chrome.bayEar(graphics, left, top, menu.controllerTab(), false, Accents.of(menu.controllerBlock()), isOver(menu, left, top, mouseX, mouseY));
        }
    }

    /** The block on it: a picture, so after the grounds. */
    static void drawPicture(GuiGraphics graphics, int left, int top, HatchWindow menu) {
        if (menu.formed()) {
            MachineLayout.Box tab = menu.controllerTab();
            graphics.renderItem(new ItemStack(menu.controllerBlock()), left + tab.x() + (tab.width() - 16) / 2 - 1,
                    top + tab.y() + (tab.height() - 16) / 2);
        }
    }

    static boolean isOver(HatchWindow menu, int left, int top, double mouseX, double mouseY) {
        return menu.formed() && Chrome.isOver(mouseX, mouseY, left, top, menu.controllerTab());
    }

    static List<Component> tooltip(HatchWindow menu) {
        return List.of(menu.controllerName(), Component.translatable("gui.actualgenerators.hatch.controller.hint").withStyle(ChatFormatting.GRAY));
    }
}
