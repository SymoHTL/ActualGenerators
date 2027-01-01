package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Turns;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Every window of ours with slots in it: Escape closes the innermost thing first and goes one window back where it was
 * opened out of another, and the header's first place is the way back or the window's picture. One without slots is a
 * {@link SlotlessScreen}, which does the same.
 */
abstract class WindowScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> implements TurnedButtons.Window {
    protected WindowScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /**
     * Shift and a double click move every slot of a window that holds the same, hidden ones too, and only this side knows which
     * are hidden: the upgrades behind a shut panel stay in their machine.
     */
    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, ClickType type) {
        if (type != ClickType.QUICK_MOVE || slot == null || slot.isActive()) {
            super.slotClicked(slot, slotId, mouseButton, type);
        }
    }

    /** The first place of the header; null for a window that has none. */
    protected MachineLayout.@Nullable Box firstPlace() {
        return MachineLayout.HEADER_PICTURE;
    }

    /** Closes what is open inside the window: a popover, a page. The first press of Escape does. */
    protected boolean closeInner() {
        return false;
    }

    // ------------------------------------------------------------------ where it stands

    /** How far what is drawn beside the window reaches past its left edge: a panel that is out. */
    protected int besideLeft() {
        return 0;
    }

    /** And past its right one, where every window has its tabs. */
    protected int besideRight() {
        return MachineLayout.BAY_WIDTH;
    }

    @Override
    protected void init() {
        super.init();
        standWhereAllIsSeen();
    }

    /** With the first frame and with whatever opens beside it: on a narrow screen the window moves aside for it. */
    private void standWhereAllIsSeen() {
        int moved = MachineLayout.windowX(width, imageWidth, besideLeft(), besideRight()) - leftPos;
        if (moved == 0) {
            return;
        }
        leftPos += moved;
        for (GuiEventListener inside : children()) {
            if (inside instanceof AbstractWidget box) {
                box.setX(box.getX() + moved);
            }
        }
    }

    // ------------------------------------------------------------------ keys and clicks

    /** This window's scrollbars, and what a held mouse goes on with. */
    protected final HeldMouse mouse = new HeldMouse();

    /** The buttons that went down on nothing of ours, a bit each: the game throws what the cursor holds when one of them comes up beside the window. */
    private int pressed;

    /** Whether something of this window is drawn here past its own edge: a tab, a panel. A click there is none beside the window. */
    protected boolean isOverOwn(double mouseX, double mouseY) {
        return false;
    }

    /** Asked for as a button goes down and once more as it comes up, whoever took the press. */
    @Override
    protected final boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return (pressed & 1 << button) != 0 && !isOverOwn(mouseX, mouseY) && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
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
            pressed &= ~(1 << button);
            return true;
        }
        boolean taken = super.mouseReleased(mouseX, mouseY, button);
        pressed &= ~(1 << button);
        return taken;
    }

    /** The game's own hands a drag to its slots and to no box. */
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return mouse.drag(getFocused(), mouseX, mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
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
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (WayBack.isOver(menu, leftPos, topPos, firstPlace(), mouseX, mouseY)) {
            WayBack.press(menu);
            return true;
        }
        if (mouse.press(mouseX, mouseY, button) || clickTurn(mouseX, mouseY, button)) {
            return true;
        }
        pressed |= 1 << button;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ------------------------------------------------------------------ buttons that are turned

    /** What a click and the mouse wheel turn. */
    private final TurnedButtons turned = new TurnedButtons(this);

    /** The buttons that are turned, as the window stands: the menu's. */
    protected List<Turn> turns() {
        return menu instanceof Turns own ? own.turns() : List.of();
    }

    @Override
    public @Nullable Turn turnAt(double mouseX, double mouseY) {
        return Turn.at(turns(), mouseX - leftPos, mouseY - topPos);
    }

    @Override
    public void pressTurn(int id) {
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, id);
        }
    }

    /** A click on one of them. Every window's clicks end here; one that takes them all for a while asks this first. */
    protected final boolean clickTurn(double mouseX, double mouseY, int button) {
        return turned.click(mouseX, mouseY, button);
    }

    /** What the wheel does anywhere else: a list, a slider. */
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        return false;
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double by = TurnedButtons.notches(scrollX, scrollY);
        return turned.scroll(mouseX, mouseY, by) || scrolled(mouseX, mouseY, by)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        standWhereAllIsSeen();
        mouse.frame();
        renderWindow(graphics, mouseX, mouseY, partialTick);
    }

    /** What vanilla calls render. */
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    protected final void renderFirstPlace(GuiGraphics graphics, ItemStack picture, int mouseX, int mouseY) {
        MachineLayout.Box place = firstPlace();
        if (place != null && WayBack.leads(menu)) {
            WayBack.draw(graphics, leftPos, topPos, place, mouseX, mouseY);
        } else if (place != null) {
            graphics.renderItem(picture, leftPos + place.x(), topPos + place.y());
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
