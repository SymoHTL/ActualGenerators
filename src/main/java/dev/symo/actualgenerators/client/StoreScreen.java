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
public abstract class StoreScreen<M extends StoreMenu<?>> extends MultiblockScreen<M> {
    protected StoreScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** What stands under the lines: a gauge, a bar, a list. */
    protected abstract void renderStore(GuiGraphics graphics, int mouseX, int mouseY);

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        renderStore(graphics, mouseX, mouseY);
        for (PadWindowText.Line line : menu.storeLines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }
}
