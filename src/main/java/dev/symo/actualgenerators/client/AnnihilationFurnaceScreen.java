package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.AnnihilationFurnaceMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;


/**
 * Three short lines on the left: the box, the batch it buys, and what is coming out of it. Along
 * the bottom, before the box stands: the preview row every controller has. Once it stands: heat
 * and load on the left, and the efficiency bar they make.
 */
public class AnnihilationFurnaceScreen extends MultiblockScreen<AnnihilationFurnaceMenu> {
    private static final int EFFICIENCY_SPRITE_U = 176;
    private static final int EFFICIENCY_SPRITE_V = 180;
    private static final int EFFICIENCY_FRAME_U = 176;
    private static final int EFFICIENCY_FRAME_V = 198;

    public AnnihilationFurnaceScreen(AnnihilationFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** The efficiency bar only: the two lines beside it are the menu's, drawn with every other line. */
    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box bar = AnnihilationFurnaceMenu.EFFICIENCY_BAR;
        graphics.blit(texture(), leftPos + bar.x() - 1, topPos + bar.y() - 1,
                EFFICIENCY_FRAME_U, EFFICIENCY_FRAME_V, bar.width() + 2, bar.height() + 2);
        int filled = bar.width() * Math.clamp(menu.efficiencyPermille(), 0, 1000) / 1000;
        if (filled > 0) {
            graphics.blit(texture(), leftPos + bar.x(), topPos + bar.y(),
                    EFFICIENCY_SPRITE_U, EFFICIENCY_SPRITE_V, filled, bar.height());
        }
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
        } else if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.MULTIBLOCK_ROW)) {
            boolean heatLine = mouseY < topPos + MachineLayout.MULTIBLOCK_ROW.y() + 9;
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
