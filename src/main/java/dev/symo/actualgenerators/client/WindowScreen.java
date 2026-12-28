package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Every window of ours with slots in it: Escape closes the innermost thing first and goes one window back where it was
 * opened out of another, and the header's first place is the way back or the window's picture. One without slots is a
 * {@link SlotlessScreen}, which does the same.
 */
abstract class WindowScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    private final Arrival arrival = new Arrival();

    protected WindowScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** The first place of the header; null for a window that has none. */
    protected MachineLayout.@Nullable Box firstPlace() {
        return MachineLayout.HEADER_PICTURE;
    }

    /** Closes what is open inside the window: a popover, a page. The first press of Escape does. */
    protected boolean closeInner() {
        return false;
    }

    // ------------------------------------------------------------------ keys and clicks

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (WayBack.isWaiting(menu)) {
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!closeInner() && !WayBack.go(menu)) {
                onClose();
            }
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (WayBack.isOver(menu, leftPos, topPos, firstPlace(), mouseX, mouseY)) {
            WayBack.press(menu);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void added() {
        super.added();
        arrival.comes();
    }

    @Override
    public void removed() {
        super.removed();
        Arrival.leaves();
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        arrival.draw(graphics, () -> renderWindow(graphics, mouseX, mouseY, partialTick));
    }

    /** What vanilla calls render. */
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderTransparentBackground(GuiGraphics graphics) {
        arrival.still(graphics, () -> super.renderTransparentBackground(graphics));
    }

    protected final void renderFirstPlace(GuiGraphics graphics, ItemStack picture, int mouseX, int mouseY) {
        MachineLayout.Box place = firstPlace();
        if (place != null && WayBack.leads(menu)) {
            WayBack.draw(graphics, leftPos, topPos, place, mouseX, mouseY);
        } else if (place != null) {
            graphics.renderFakeItem(picture, leftPos + place.x(), topPos + place.y());
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (WayBack.isOver(menu, leftPos, topPos, firstPlace(), mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, WayBack.tooltip(), mouseX, mouseY);
        } else {
            super.renderTooltip(graphics, mouseX, mouseY);
        }
    }
}
