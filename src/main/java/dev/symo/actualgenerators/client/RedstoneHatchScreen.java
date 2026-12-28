package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Six rows, one lit. The lit one says what it is giving off. The {@link ControllerTab} beside them as at every hatch. */
public class RedstoneHatchScreen extends SlotlessScreen<RedstoneHatchMenu> {

    public RedstoneHatchScreen(RedstoneHatchMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
        super(menu, title, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.HEIGHT);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Paint.together(graphics, () -> {
            int accent = Accents.of(ModBlocks.REDSTONE_HATCH.get());
            Chrome.window(graphics, left, top, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.HEIGHT, MachineLayout.HEADER_HEIGHT, accent);
            Chrome.glass(graphics, left, top, RedstoneHatchMenu.GLASS, accent);
            ControllerTab.drawGround(graphics, left, top, menu, mouseX, mouseY);
            Chrome.drawTitle(graphics, font, left, top, RedstoneHatchMenu.titleLine(title));
            for (HatchSignal mode : HatchSignal.values()) {
                boolean on = mode == menu.mode();
                Chrome.choice(graphics, left, top, RedstoneHatchMenu.row(mode.ordinal()), on, mouseX, mouseY);
                Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.modeName(mode));
                if (on && mode != HatchSignal.CONTROL) {
                    Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.levelLine(mode, menu.level()));
                }
            }
        });
        MachineLayout.Box picture = MachineLayout.HEADER_PICTURE;
        graphics.renderFakeItem(ModBlocks.REDSTONE_HATCH.toStack(), left + picture.x(), top + picture.y());
        ControllerTab.drawPicture(graphics, left, top, menu);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        if (ControllerTab.isOver(menu, left, top, mouseX, mouseY)) {
            return ControllerTab.tooltip(menu);
        }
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
        if (minecraft != null && ControllerTab.isOver(menu, left, top, mouseX, mouseY)) {
            Chrome.press(minecraft, menu.containerId, RedstoneHatchMenu.BUTTON_CONTROLLER);
            return true;
        }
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
