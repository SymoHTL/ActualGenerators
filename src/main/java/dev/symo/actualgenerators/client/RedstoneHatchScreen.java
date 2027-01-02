package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A row for everything the controller has to say, one lit. The lit one says what it is giving off. The {@link ControllerTab} beside them as at every hatch. */
public class RedstoneHatchScreen extends SlotlessScreen<RedstoneHatchMenu> {

    public RedstoneHatchScreen(RedstoneHatchMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
        super(menu, title, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.height(USUAL_ROWS));
    }

    /** Most hatches have as many: the window stands where one of these does, whatever its own height is. */
    private static final int USUAL_ROWS = 6;

    /** What the mouse is over, or null. */
    private @Nullable HatchSignal modeAt(double mouseX, double mouseY) {
        List<HatchSignal> modes = menu.modes();
        for (int row = 0; row < modes.size(); row++) {
            if (over(mouseX, mouseY, RedstoneHatchMenu.row(row))) {
                return modes.get(row);
            }
        }
        return null;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Paint.together(graphics, () -> {
            int accent = Accents.of(ModBlocks.REDSTONE_HATCH.get());
            List<HatchSignal> modes = menu.modes();
            Chrome.window(graphics, left, top, RedstoneHatchMenu.WIDTH, RedstoneHatchMenu.height(modes.size()), MachineLayout.HEADER_HEIGHT, accent);
            Chrome.glass(graphics, left, top, RedstoneHatchMenu.glass(modes.size()), accent);
            ControllerTab.drawGround(graphics, left, top, menu, mouseX, mouseY);
            Chrome.drawTitle(graphics, font, left, top, RedstoneHatchMenu.titleLine(title));
            for (int place = 0; place < modes.size(); place++) {
                HatchSignal mode = modes.get(place);
                MachineLayout.Box row = RedstoneHatchMenu.row(place);
                boolean on = mode == menu.mode();
                Chrome.choice(graphics, left, top, row, on, mouseX, mouseY);
                Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.modeName(row, mode));
                if (on && mode != HatchSignal.CONTROL) {
                    Chrome.drawLine(graphics, font, left, top, RedstoneHatchMenu.levelLine(row, menu.level()));
                }
            }
        });
        MachineLayout.Box picture = MachineLayout.HEADER_PICTURE;
        graphics.renderItem(ModBlocks.REDSTONE_HATCH.toStack(), left + picture.x(), top + picture.y());
        ControllerTab.drawPicture(graphics, left, top, menu);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        if (ControllerTab.isOver(menu, left, top, mouseX, mouseY)) {
            return ControllerTab.tooltip(menu);
        }
        HatchSignal mode = modeAt(mouseX, mouseY);
        return mode == null ? List.of() : List.of(Component.translatable(mode.key()),
                Component.translatable(mode.key() + ".hint").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (minecraft != null && ControllerTab.isOver(menu, left, top, mouseX, mouseY)) {
            Chrome.press(minecraft, menu.containerId, RedstoneHatchMenu.BUTTON_CONTROLLER);
            return true;
        }
        HatchSignal mode = button == 0 ? modeAt(mouseX, mouseY) : null;
        if (mode != null && minecraft != null) {
            Chrome.press(minecraft, menu.containerId, mode.ordinal());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
