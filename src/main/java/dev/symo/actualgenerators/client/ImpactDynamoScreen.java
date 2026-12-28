package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.ImpactDynamoMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class ImpactDynamoScreen extends MachineScreen<ImpactDynamoMenu> {
    public ImpactDynamoScreen(ImpactDynamoMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        int max = menu.maxFallDistance();
        renderGauge(graphics, max <= 0 ? 0.0 : menu.lastFallDistance() / (double) max,
                WindowColours.FALL_LOW, WindowColours.FALL_HIGH);
    }

    @Override
    protected List<Component> gaugeTooltip() {
        return List.of(
                Component.translatable("gui.actualgenerators.fell",
                        Numbers.grouped(menu.lastFallDistance()), Numbers.grouped(menu.maxFallDistance())),
                Component.translatable("gui.actualgenerators.fell.hint"));
    }
}
