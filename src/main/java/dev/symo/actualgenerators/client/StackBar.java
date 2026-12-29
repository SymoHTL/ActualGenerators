package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.StackedBar;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/** The bar of a stack of {@link StackedBar} items, at the head of its picture: as the game draws one at the foot. */
final class StackBar implements IItemDecorator {
    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        if (!StackedBar.atTheFoot(stack)) {
            int left = x + 2;
            int top = y + StackedBar.TOP;
            graphics.fill(RenderType.guiOverlay(), left, top, left + 13, top + StackedBar.HEIGHT, 0xFF000000);
            graphics.fill(RenderType.guiOverlay(), left, top, left + stack.getBarWidth(), top + 1, 0xFF000000 | stack.getBarColor());
        }
        return false;
    }
}
