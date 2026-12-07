package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.SpawnerSiphonMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class SpawnerSiphonScreen extends GeneratorScreen<SpawnerSiphonMenu> {
    public SpawnerSiphonScreen(SpawnerSiphonMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected List<FormattedCharSequence> gaugeTooltip() {
        return List.of();
    }
}
