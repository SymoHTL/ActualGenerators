package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.CompressionAddOnMenu;
import dev.symo.actualgenerators.menu.HatchWindow;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What a Compression Add-on does, in a few lines, with the tabs of its store beside them. */
public class CompressionAddOnScreen extends SlotlessScreen<CompressionAddOnMenu> {
    private final int accent;
    private final ItemStack picture;

    public CompressionAddOnScreen(CompressionAddOnMenu menu, Inventory inventory, Component title) {
        super(menu, title, CompressionAddOnMenu.WIDTH, CompressionAddOnMenu.HEIGHT);
        accent = Accents.of(menu.addOn().getBlockState().getBlock());
        picture = new ItemStack(menu.addOn().getBlockState().getBlock());
    }

    @Override
    protected MachineLayout.@Nullable Box firstPlace() {
        return MachineLayout.HEADER_PICTURE;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Paint.together(graphics, () -> {
            ControllerTab.drawGround(graphics, left, top, menu, mouseX, mouseY);
            AddOnEars.draw(graphics, left, top, menu, accent, mouseX, mouseY);
            Chrome.window(graphics, left, top, CompressionAddOnMenu.WIDTH, CompressionAddOnMenu.HEIGHT, MachineLayout.HEADER_HEIGHT, accent);
            Chrome.glass(graphics, left, top, CompressionAddOnMenu.GLASS, accent);
            Chrome.drawTitle(graphics, font, left, top, menu.titleLine(title));
            for (PadWindowText.Line line : menu.lines()) {
                Chrome.drawLine(graphics, font, left, top, line);
            }
        });
        if (WayBack.leads(menu)) {
            WayBack.draw(graphics, left, top, MachineLayout.HEADER_PICTURE, mouseX, mouseY);
        } else {
            graphics.renderItem(picture, left + MachineLayout.HEADER_PICTURE.x(), top + MachineLayout.HEADER_PICTURE.y());
        }
        ControllerTab.drawPicture(graphics, left, top, menu);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        return ControllerTab.isOver(menu, left, top, mouseX, mouseY) ? ControllerTab.tooltip(menu) : AddOnEars.tooltip(left, top, menu, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (minecraft != null && ControllerTab.isOver(menu, left, top, mouseX, mouseY)) {
            Chrome.press(minecraft, menu.containerId, HatchWindow.BUTTON_CONTROLLER);
            return true;
        }
        return minecraft != null && AddOnEars.click(minecraft, menu.containerId, left, top, menu, mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
    }
}
