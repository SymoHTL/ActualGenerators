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

import java.util.List;

/**
 * What the three stores' windows share: the preview row until the store stands, and from then on
 * its own boxes, with the lines the menu writes ({@link StoreMenu#storeLines()}) over them.
 */
public abstract class StoreScreen<M extends StoreMenu<?>> extends MultiblockScreen<M> implements ShowsItems {
    protected StoreScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** What stands under the lines: a gauge, a bar, a list. */
    protected abstract void renderStore(GuiGraphics graphics, int mouseX, int mouseY);

    /** @return whether the store's own part of the window has something to say there, and said it */
    protected boolean renderStoreTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        return false;
    }

    /** @return whether the store's own part of the window took the click */
    protected boolean clickStore(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        return null;
    }

    @Override
    public Rect2i areaAt(double mouseX, double mouseY) {
        return new Rect2i((int) mouseX, (int) mouseY, 1, 1);
    }

    /** The part of the screen inside a cell's frame, where its item is. */
    protected final Rect2i inFrame(MachineLayout.Box frame) {
        return new Rect2i(leftPos + frame.x() + 1, topPos + frame.y() + 1, 16, 16);
    }

    @Override
    protected final boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Component> tab = AddOnEars.tooltip(leftPos, topPos, menu, mouseX, mouseY);
        if (!tab.isEmpty()) {
            Chrome.tooltip(graphics, font, tab, mouseX, mouseY);
            return true;
        }
        if (renderStoreTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (!Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.togetherBox())) {
            return false;
        }
        // What the line about the size and the ring has no room for.
        Chrome.tooltip(graphics, font, menu.togetherTooltip(), mouseX, mouseY);
        return true;
    }

    @Override
    protected final boolean clickFormed(double mouseX, double mouseY, int button) {
        return minecraft != null && AddOnEars.click(minecraft, menu.containerId, leftPos, topPos, menu, mouseX, mouseY) || clickStore(mouseX, mouseY, button);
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
        AddOnEars.draw(graphics, leftPos, topPos, menu, menu.accent(), mouseX, mouseY);
        renderStore(graphics, mouseX, mouseY);
        for (PadWindowText.Line line : menu.storeLines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }
}
