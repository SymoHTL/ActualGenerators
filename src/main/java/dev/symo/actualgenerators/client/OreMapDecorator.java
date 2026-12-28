package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.OreMapItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/** The ore an Ore Map is for, small in the middle of its picture in every slot: whatever item a pack makes one of, it has its own. */
final class OreMapDecorator implements IItemDecorator {
    /** Over the map and under a stack's number. */
    private static final int ABOVE = 50;

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        Item ore = OreMapItem.ore(stack);
        if (ore == null) {
            return false;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE);
        Chrome.small(graphics, new ItemStack(ore), x + 4, y + 4);
        graphics.pose().popPose();
        return true;
    }
}
