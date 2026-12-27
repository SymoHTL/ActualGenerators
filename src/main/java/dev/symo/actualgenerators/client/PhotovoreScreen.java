package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PhotovoreMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class PhotovoreScreen extends MachineScreen<PhotovoreMenu> {
    public PhotovoreScreen(PhotovoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        renderGauge(graphics, menu.progress(), WindowColours.LIGHT_LOW, WindowColours.LIGHT_HIGH);
    }

    @Override
    protected List<Component> gaugeTooltip() {
        return List.of(
                Component.translatable("gui.actualgenerators.food", Numbers.grouped(menu.foodInRange())),
                Component.translatable("gui.actualgenerators.food.hint")
                        .withStyle(ChatFormatting.GRAY));
    }
}
