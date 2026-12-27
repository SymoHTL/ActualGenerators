package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Six rows, one lit. The lit one says what it is giving off. */
public class RedstoneHatchScreen extends SlotlessScreen<RedstoneHatchMenu> {

    public RedstoneHatchScreen(RedstoneHatchMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
        super(menu, title, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.HEIGHT);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Chrome.panel(graphics, left, top, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.HEIGHT);
        Chrome.drawTitle(graphics, font, left, top, RedstoneHatchMenu.titleLine(title));

        HatchSignal chosen = menu.mode();
        for (HatchSignal mode : HatchSignal.values()) {
            MachineLayout.Box row = RedstoneHatchMenu.row(mode.ordinal());
            boolean on = mode == chosen;
            Chrome.box(graphics, left, top, row, on ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    on ? Chrome.ACCENT : Chrome.DARK, mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.modeName(mode));
            if (on && mode != HatchSignal.CONTROL) {
                Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.levelLine(mode, menu.level()));
            }
        }
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        for (HatchSignal mode : HatchSignal.values()) {
            if (over(mouseX, mouseY, RedstoneHatchMenu.row(mode.ordinal()))) {
                return List.of(Component.translatable(mode.key()),
                        Component.translatable(mode.key() + ".hint").withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }
        return List.of();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && minecraft != null) {
            for (HatchSignal mode : HatchSignal.values()) {
                if (over(mouseX, mouseY, RedstoneHatchMenu.row(mode.ordinal()))) {
                    Chrome.press(minecraft, menu.containerId, mode.ordinal());
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
