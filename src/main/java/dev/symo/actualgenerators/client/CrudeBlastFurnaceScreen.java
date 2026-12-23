package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.CrudeBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import java.util.Arrays;
import java.util.List;

/**
 * Three lines, the arrow, and vanilla's furnace flame beside it: a burn pool is what a flame has
 * meant in every furnace window since there were furnaces, so it is drawn with the same sprite.
 * The preview row along the bottom, as every controller has.
 */
public class CrudeBlastFurnaceScreen extends MachineScreen<CrudeBlastFurnaceMenu> {
    private static final ResourceLocation LIT = ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    /** The game's furnace window: its unlit flame is part of that picture, at the same grey as ours. */
    private static final ResourceLocation FURNACE = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final int UNLIT_U = 56;
    private static final int UNLIT_V = 36;
    /** A piece of coal's worth: the flame is full at one coal in hand and never fuller. */
    private static final int FLAME_FULL = 1600;

    private final MultiblockPreviewRow preview;

    public CrudeBlastFurnaceScreen(CrudeBlastFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        preview = new MultiblockPreviewRow(this, menu);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        preview.render(graphics, mouseX, mouseY);
        if (menu.structure() != null) {
            renderFlame(graphics);
        }
    }

    private void renderFlame(GuiGraphics graphics) {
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
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        preview.renderOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (preview.renderTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (menu.structure() != null && Chrome.isOver(mouseX, mouseY, leftPos, topPos, CrudeBlastFurnaceMenu.FLAME)) {
            graphics.renderTooltip(font, lines(
                    Component.translatable(Counted.key("gui.actualgenerators.blast.fuel", menu.fuelItems()), Numbers.grouped(menu.fuelItems())),
                    Component.translatable("gui.actualgenerators.blast.draft", Numbers.grouped((menu.draftPermille() + 5) / 10)),
                    Component.translatable("gui.actualgenerators.blast.fuel.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    private static List<FormattedCharSequence> lines(Component... lines) {
        return Arrays.stream(lines).map(Component::getVisualOrderText).toList();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (preview.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
