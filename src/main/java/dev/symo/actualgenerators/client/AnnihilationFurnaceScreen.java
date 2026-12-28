package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.AnnihilationFurnaceMenu;
import dev.symo.actualgenerators.menu.Glide;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;


/**
 * Three short lines on the left: the box, the batch it buys, and what is coming out of it. Along
 * the bottom, before the box stands: the preview row every controller has. Once it stands: heat
 * and load on the left, and the efficiency bar they make.
 */
public class AnnihilationFurnaceScreen extends MultiblockScreen<AnnihilationFurnaceMenu> {
    private final Glide efficiency = Glide.ofLevel();

    public AnnihilationFurnaceScreen(AnnihilationFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** The efficiency bar only: the two lines beside it are the menu's, drawn with every other line. */
    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box bar = AnnihilationFurnaceMenu.EFFICIENCY_BAR;
        Paint.bar(graphics, leftPos + bar.x(), topPos + bar.y(), bar.width(), bar.height(), efficiency.at(menu.efficiencyPermille() / 1000.0, Util.getMillis()), WindowColours.WAY_OUT);
        Chrome.drawLine(graphics, font, leftPos, topPos, AnnihilationFurnaceMenu.efficiencyLine(menu.efficiencyPermille()));
    }

    private static int percentOf(int permille) {
        return (permille + 5) / 10;
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AnnihilationFurnaceMenu.EFFICIENCY_BAR)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.furnace.efficiency", Numbers.grouped(percentOf(menu.efficiencyPermille()))),
                    Component.translatable("gui.actualgenerators.furnace.efficiency.parts",
                            Numbers.grouped(percentOf(menu.heatPermille())), Numbers.grouped(percentOf(menu.loadPermille()))),
                    Component.translatable("gui.actualgenerators.furnace.efficiency.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        boolean heatLine = Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.readoutBox(AnnihilationFurnaceMenu.HEAT_LINE));
        if (heatLine || Chrome.isOver(mouseX, mouseY, leftPos, topPos, menu.readoutBox(AnnihilationFurnaceMenu.LOAD_LINE))) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable(heatLine
                            ? "gui.actualgenerators.furnace.heat.hint"
                            : "gui.actualgenerators.furnace.load.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return false;
    }
}
