package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;


/**
 * Three lines, the arrow, and vanilla's furnace flame beside it: a burn pool is what a flame has
 * meant in every furnace window since there were furnaces, so it is drawn with the same sprite.
 * The preview row along the bottom, as every controller has.
 */
public class CrudeBlastFurnaceScreen extends MultiblockScreen<CrudeBlastFurnaceMenu> {
    private static final ResourceLocation LIT = ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    /** The game's furnace window: its unlit flame is part of that picture, at the same grey as ours. */
    private static final ResourceLocation FURNACE = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final int UNLIT_U = 56;
    private static final int UNLIT_V = 36;
    /** A piece of coal's worth: the flame is full at one coal in hand and never fuller. */
    private static final int FLAME_FULL = 1600;

    public CrudeBlastFurnaceScreen(CrudeBlastFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderFormed(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = CrudeBlastFurnaceMenu.FLAME;
        // The unlit flame first, so the fire has a place when there is none (Symo, 2026-12-17:
        // "crude blast furnance fire icon has no background").
        graphics.blit(FURNACE, leftPos + box.x(), topPos + box.y(), UNLIT_U, UNLIT_V, box.width(), box.height());
        int height = Math.ceilDiv(box.height() * Math.min(menu.fuelPool(), FLAME_FULL), FLAME_FULL);
        if (height <= 0) {
            return;
        }
        graphics.blitSprite(LIT, box.width(), box.height(), 0, box.height() - height,
                leftPos + box.x(), topPos + box.y() + box.height() - height, box.width(), height);
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, CrudeBlastFurnaceMenu.FLAME)) {
            graphics.renderTooltip(font, Chrome.lines(
                    Component.translatable(Counted.key("gui.actualgenerators.blast.fuel", menu.fuelItems()), Numbers.grouped(menu.fuelItems())),
                    Component.translatable("gui.actualgenerators.blast.draft", Numbers.grouped((menu.draftPermille() + 5) / 10)),
                    Component.translatable("gui.actualgenerators.blast.fuel.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return false;
    }
}
