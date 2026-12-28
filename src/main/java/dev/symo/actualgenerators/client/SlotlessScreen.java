package dev.symo.actualgenerators.client;

import org.lwjgl.glfw.GLFW;
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.gui.components.EditBox;
import com.mojang.blaze3d.platform.InputConstants;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.List;

/**
 * A window with a menu behind it and no slots in it: where it stands, its tooltip over everything else, the menu closed
 * with it, and Escape as in a {@link WindowScreen}. What it shows is its menu's boxes, drawn in {@link #renderBackground}.
 */
abstract class SlotlessScreen<M extends AbstractContainerMenu> extends Screen implements MenuAccess<M> {
    protected final M menu;
    /** This window's scrollbars, and what a held mouse goes on with. */
    protected final HeldMouse mouse = new HeldMouse();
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

    /** The first place of the header, where the way back is; null for a window that has none. */
    protected MachineLayout.@Nullable Box firstPlace() {
        return null;
    }

    /** Closes what is open inside the window. The first press of Escape does. */
    protected boolean closeInner() {
        return false;
    }

    /** The lines for what is under the mouse, or none. */
    protected abstract List<Component> tooltip(int mouseX, int mouseY);

    /** The tooltip goes over the widgets, so it comes last. */
    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mouse.frame();
        super.render(graphics, mouseX, mouseY, partialTick);
        List<Component> tooltip = WayBack.isOver(menu, left, top, firstPlace(), mouseX, mouseY) ? WayBack.tooltip() : tooltip(mouseX, mouseY);
        if (!tooltip.isEmpty()) {
            Chrome.tooltip(graphics, font, tooltip, mouseX, mouseY);
        }
    }

    /** The world behind it is dimmed as behind a window with slots, and not blurred. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
    }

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
        boolean typing = getFocused() instanceof EditBox box && box.canConsumeInput();
        if (!typing && minecraft != null && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scanCode))) {
            // As in every window with slots.
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (WayBack.isOver(menu, left, top, firstPlace(), mouseX, mouseY)) {
            WayBack.press(menu);
            return true;
        }
        return mouse.press(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return mouse.drag(getFocused(), mouseX, mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener next) {
        if (HeldMouse.isNew(this, next)) {
            super.setFocused(next);
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (mouse.release(getFocused(), button)) {
            setDragging(false);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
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
