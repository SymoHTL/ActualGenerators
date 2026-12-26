package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * The pocket in the gauge, the corium in the tank beside it (drawn and clicked by the machine
 * window, like every tank), and three lines: the pocket, the box and its depth, the output.
 * Before the box stands, the preview row every controller has.
 */
public class GeothermalTapScreen extends MultiblockScreen<GeothermalTapMenu> {
    private static final int HEAT_SPRITE_U = 192;
    private static final int HEAT_SPRITE_V = 80;

    public GeothermalTapScreen(GeothermalTapMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics) {
        renderGauge(graphics, menu.pocketPermille() / 1000.0, HEAT_SPRITE_U, HEAT_SPRITE_V);
    }

    @Override
    protected List<FormattedCharSequence> gaugeTooltip() {
        int pocket = menu.pocketPermille();
        return List.of(
                (pocket > 0
                        ? Component.translatable("gui.actualgenerators.pocket", Numbers.grouped((pocket + 5) / 10))
                        : Component.translatable("gui.actualgenerators.pocket.none")).getVisualOrderText(),
                Component.translatable("gui.actualgenerators.pocket.hint").withStyle(ChatFormatting.GRAY).getVisualOrderText());
    }
}
