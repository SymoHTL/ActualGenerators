package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.StackedBar;
import dev.symo.actualgenerators.menu.Layers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/**
 * The bar of a stack of {@link StackedBar} items, over its number and before its picture. An item's picture lies 150
 * before the window and the game looks at depths again before it asks a decorator, so a bar that is not moved forward is
 * behind the picture, as the energy bar of a Flux Crystal once was in the hotbar. The game writes the number 200 before
 * it.
 */
final class StackBar implements IItemDecorator {
    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        if (!StackedBar.atTheFoot(stack)) {
            int left = x + 2;
            int top = y + StackedBar.TOP;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, Layers.ON_ITEM);
            graphics.fill(RenderType.guiOverlay(), left, top, left + 13, top + StackedBar.HEIGHT, 0xFF000000);
            graphics.fill(RenderType.guiOverlay(), left, top, left + stack.getBarWidth(), top + 1, 0xFF000000 | stack.getBarColor());
            graphics.pose().popPose();
        }
        return false;
    }
}
