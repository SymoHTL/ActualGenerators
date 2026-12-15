package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Refinery's and the Chemical Reactor's: the furnace's window without the heat line. Standing,
 * the upgrade row and the ramp a chassis window has; not standing, the preview row along the
 * bottom, as every controller has.
 */
public class ChemicalPlantScreen extends MachineScreen<ChemicalPlantMenu> {
    private final MultiblockPreviewRow preview;

    public ChemicalPlantScreen(ChemicalPlantMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        preview = new MultiblockPreviewRow(this, menu);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        preview.render(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        preview.renderOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (preview.renderTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (preview.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
