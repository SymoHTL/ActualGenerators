package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.List;

/**
 * A window with a menu behind it and no slots in it: where it stands, its tooltip over everything else, and
 * the menu closed with it. What it shows is its menu's boxes, drawn in {@link #renderBackground}.
 */
abstract class SlotlessScreen<M extends AbstractContainerMenu> extends Screen implements MenuAccess<M> {
    protected final M menu;
    private final int windowWidth;
    private final int windowHeight;
    protected int left;
    protected int top;

    protected SlotlessScreen(M menu, Component title, int windowWidth, int windowHeight) {
        super(title);
        this.menu = menu;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
    }

    @Override
    public M getMenu() {
        return menu;
    }

    /** A window with a box to type in adds it after this. */
    @Override
    protected void init() {
        left = (width - windowWidth) / 2;
        top = (height - windowHeight) / 2;
    }

    /** The lines for what is under the mouse, or none. */
    protected abstract List<Component> tooltip(int mouseX, int mouseY);

    /** The tooltip goes over the widgets, so it comes last. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = tooltip(mouseX, mouseY);
        if (!tooltip.isEmpty()) {
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        }
    }

    protected final boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, left, top, box);
    }

    @Override
    public void onClose() {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.closeContainer();
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
