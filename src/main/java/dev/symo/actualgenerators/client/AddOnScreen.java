package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.AddOnMenu;
import dev.symo.actualgenerators.menu.HatchWindow;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The window of an add-on with slots in it: its ground, its words and the tabs of the store and of its add-ons beside it. */
public abstract class AddOnScreen<M extends AddOnMenu> extends WindowScreen<M> {
    protected final int accent;
    private final ItemStack picture;

    protected AddOnScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = menu.width();
        imageHeight = menu.height();
        accent = Accents.of(menu.addOn().getBlockState().getBlock());
        picture = new ItemStack(menu.addOn().getBlockState().getBlock());
    }

    /** The grounds over the window's own: everything under the words and the pictures. */
    protected abstract void renderGrounds(GuiGraphics graphics, int mouseX, int mouseY);

    /** Whether a line stands there right now; one that is typed over does not. */
    protected boolean isShown(PadWindowText.Line line) {
        return true;
    }

    /** The pictures of things, over the grounds. */
    protected abstract void renderPictures(GuiGraphics graphics, int mouseX, int mouseY);

    /** @return whether there is something to say there beside the slots, and it was said */
    protected abstract boolean renderOwnTooltip(GuiGraphics graphics, int mouseX, int mouseY);

    protected final boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, box);
    }

    protected final void press(int button) {
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, button);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Paint.together(graphics, () -> {
            ControllerTab.drawGround(graphics, leftPos, topPos, menu, mouseX, mouseY);
            AddOnEars.draw(graphics, leftPos, topPos, menu, accent, mouseX, mouseY);
            Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.HEADER_HEIGHT, accent);
            Chrome.glass(graphics, leftPos, topPos, MachineLayout.content(imageHeight), accent);
            Chrome.glass(graphics, leftPos, topPos, MachineLayout.playerGlass(imageHeight), WindowColours.EDGE);
            Chrome.playerSlots(graphics, leftPos, topPos, menu.slots);
            renderGrounds(graphics, mouseX, mouseY);
            for (PadWindowText.Line line : menu.lines()) {
                if (isShown(line)) {
                    Chrome.drawLine(graphics, font, leftPos, topPos, line);
                }
            }
        });
        renderFirstPlace(graphics, picture, mouseX, mouseY);
        ControllerTab.drawPicture(graphics, leftPos, topPos, menu);
        renderPictures(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.drawTitle(graphics, font, 0, 0, menu.titleLine(title));
        Chrome.inventoryLabel(graphics, font, playerInventoryTitle, imageHeight, null);
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        List<Component> tab = ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY) ? ControllerTab.tooltip(menu)
                : AddOnEars.tooltip(leftPos, topPos, menu, mouseX, mouseY);
        if (!tab.isEmpty()) {
            Chrome.tooltip(graphics, font, tab, mouseX, mouseY);
        } else if (!renderOwnTooltip(graphics, mouseX, mouseY)) {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected boolean isOverOwn(double mouseX, double mouseY) {
        return ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY) || AddOnEars.at(leftPos, topPos, menu, mouseX, mouseY) != null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ControllerTab.isOver(menu, leftPos, topPos, mouseX, mouseY)) {
            press(HatchWindow.BUTTON_CONTROLLER);
            return true;
        }
        return minecraft != null && AddOnEars.click(minecraft, menu.containerId, leftPos, topPos, menu, mouseX, mouseY)
                || super.mouseClicked(mouseX, mouseY, button);
    }
}
