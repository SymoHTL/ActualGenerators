package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.SurgeBankMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class SurgeBankScreen extends MachineScreen<SurgeBankMenu> {

    public SurgeBankScreen(SurgeBankMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /**
     * The leak, spelled out. It is the whole trade the bank asks a player to make, so it belongs
     * on the window rather than in a tooltip nobody hovers.
     */
}
