package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;


/**
 * Three lines, the arrow, and vanilla's furnace flame beside it: a burn pool is what a flame has
 * meant in every furnace window since there were furnaces, so it is drawn with the same sprite.
 * The preview row along the bottom, as every controller has.
 */
public class CrudeBlastFurnaceScreen extends BlastFurnaceScreen<CrudeBlastFurnaceMenu> {
    /** A piece of coal's worth: the flame is full at one coal in hand and never fuller. */
    private static final int FLAME_FULL = 1600;

    public CrudeBlastFurnaceScreen(CrudeBlastFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = CrudeBlastFurnaceMenu.FLAME;
        // The unlit flame first, so the fire has a place when there is none: without it the
        // fire icon has no background.
        String[] rows = Icons.FLAME.rows();
        Paint.icon(graphics, rows, leftPos + box.x(), topPos + box.y(), WindowColours.EDGE, WindowColours.UNLIT);
        int lit = Math.ceilDiv(rows.length * Math.min(menu.fuelPool(), FLAME_FULL), FLAME_FULL);
        Paint.icon(graphics, Arrays.copyOfRange(rows, rows.length - lit, rows.length), leftPos + box.x(), topPos + box.y() + rows.length - lit,
                WindowColours.WAY_OUT, WindowColours.TEXT_NAME);
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, CrudeBlastFurnaceMenu.FLAME)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable(Counted.key("gui.actualgenerators.blast.fuel", menu.fuelItems()), Numbers.grouped(menu.fuelItems())),
                    Component.translatable("gui.actualgenerators.blast.draft", Numbers.grouped((menu.draftPermille() + 5) / 10)),
                    Component.translatable("gui.actualgenerators.blast.fuel.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return false;
    }
}
