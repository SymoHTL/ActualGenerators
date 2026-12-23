package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * What the three stores' windows share: the preview row until the store stands, and from then on
 * its own boxes, with the lines the menu writes ({@link StoreMenu#storeLines()}) over them.
 */
public abstract class StoreScreen<M extends StoreMenu<?>> extends MachineScreen<M> {
    private final MultiblockPreviewRow preview;

    protected StoreScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        preview = new MultiblockPreviewRow(this, menu);
    }

    /** What stands under the lines: a gauge, a bar, a list. */
    protected abstract void renderStore(GuiGraphics graphics, int mouseX, int mouseY);

    /** Hover text of a standing store; true if some was drawn. */
    protected abstract boolean renderStoreTooltip(GuiGraphics graphics, int mouseX, int mouseY);

    /** A click on a standing store's own boxes; true if it was one. */
    protected boolean storeClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        if (!menu.formed()) {
            preview.render(graphics, mouseX, mouseY);
            return;
        }
        renderStore(graphics, mouseX, mouseY);
        for (PadWindowText.Line line : menu.storeLines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        preview.renderOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        return preview.renderTooltip(graphics, mouseX, mouseY)
                || menu.formed() && renderStoreTooltip(graphics, mouseX, mouseY)
                || super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return preview.mouseClicked(mouseX, mouseY, button)
                || menu.formed() && storeClicked(mouseX, mouseY, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }
}
