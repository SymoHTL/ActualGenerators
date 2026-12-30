package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.Turn;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * The window of a multiblock's controller: the chassis, and the preview row, the Build tab and the resize popover
 * every one has, which come before anything else under the cursor. What a machine shows only once its structure
 * stands goes into the three {@code Formed} methods. Used as it is by a machine that shows nothing more.
 */
public class MultiblockScreen<M extends MultiblockControllerMenu<?>> extends MachineScreen<M> {
    private final MultiblockPreviewRow preview;

    public MultiblockScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        preview = new MultiblockPreviewRow(this, menu);
    }

    /** Draws what is there only while the structure stands. */
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /** @return whether something that is there only while the structure stands has shown its tooltip */
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        return false;
    }

    /** @return whether something that is there only while the structure stands took the click */
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    protected void renderChrome(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderChrome(graphics, mouseX, mouseY);
        preview.render(graphics, mouseX, mouseY);
        if (menu.formed()) {
            renderFormed(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        preview.renderOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        return preview.renderTooltip(graphics, mouseX, mouseY)
                || menu.formed() && renderFormedTooltip(graphics, mouseX, mouseY)
                || super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean isCovered() {
        return preview.resizing();
    }

    /** A slot under the resize popover is neither lit nor named, and no key moves what lies in it. */
    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return !isCovered() && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    @Override
    protected boolean closeInner() {
        return preview.closePopover() || super.closeInner();
    }

    /** With the hologram's eye, and nothing but that and the size while the resize popover has the window. */
    @Override
    protected List<Turn> turns() {
        Turn eye = preview.eye();
        List<Turn> turns = new ArrayList<>(preview.resizing() ? menu.sizeTurns() : super.turns());
        if (eye != null) {
            turns.add(eye);
        }
        return turns;
    }

    @Override
    public void pressTurn(int id) {
        if (id == MultiblockPreviewRow.PRESS_EYE) {
            preview.pressEye();
        } else {
            super.pressTurn(id);
            preview.stepped();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return preview.mouseClicked(mouseX, mouseY, button)
                || menu.formed() && clickFormed(mouseX, mouseY, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }
}
