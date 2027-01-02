package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Layers;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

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

    /** What JEI is told lies under the mouse, though no slot is there: a recipe is a key press away, as on any slot. */
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        return null;
    }

    /** Where on the screen that item is. */
    public Rect2i areaAt(double mouseX, double mouseY) {
        return new Rect2i((int) mouseX, (int) mouseY, 1, 1);
    }

    /** The part of the screen inside a cell's frame, where its item is. */
    protected final Rect2i inFrame(MachineLayout.Box frame) {
        return new Rect2i(leftPos + frame.x() + 1, topPos + frame.y() + 1, 16, 16);
    }

    /** What the line about the size and the ring has no room for. @return whether the mouse is on it */
    protected final boolean renderTogetherTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.togetherBox())) {
            return false;
        }
        Chrome.tooltip(graphics, font, menu.togetherTooltip(), mouseX, mouseY);
        return true;
    }

    /** The light over a cell under the mouse, as over a slot. */
    protected static void lightUp(GuiGraphics graphics, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Layers.LIGHT);
        graphics.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
        graphics.pose().popPose();
    }

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        renderStore(graphics, mouseX, mouseY);
        for (PadWindowText.Line line : menu.storeLines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }
}
