package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The injector's window: what it holds, the network line that says who it is paying for, and the
 * network's reach over the two slots that make it.
 */
public class EnergyInjectorScreen extends MachineScreen<EnergyInjectorMenu> {
    /** Leaving the network asks before it does it. */
    private final SecondPress asked = new SecondPress();

    public EnergyInjectorScreen(EnergyInjectorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        Chrome.box(graphics, leftPos, topPos, EnergyInjectorMenu.NETWORK_BUTTON,
                isLeaving() ? WindowColours.Look.ARMED : menu.networkLook(), mouseX, mouseY);
        Chrome.drawLine(graphics, font, leftPos, topPos, isLeaving() ? EnergyInjectorMenu.leaveLine() : menu.networkLine());
        // An empty reach slot shows a faded copy of what goes in it, as the pad's slots do.
        for (Slot slot : menu.slots) {
            if (slot instanceof EnergyInjectorMenu.LinkUpgradeSlot reachSlot && !slot.hasItem()) {
                graphics.setColor(1.0F, 1.0F, 1.0F, 0.3F);
                graphics.renderFakeItem(reachSlot.hint(), leftPos + slot.x, topPos + slot.y);
                graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    /** Whether a right click on the network button asked a moment ago, and the next one takes the injector off. */
    private boolean isLeaving() {
        return menu.isLinked() && Chrome.isArmed(asked, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
    }

    private Component networkText() {
        if (!menu.isLinked()) {
            return Component.translatable("gui.actualgenerators.link.unlinked");
        }
        return Component.literal(menu.machine().networkName());
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, EnergyInjectorMenu.NETWORK_BUTTON)) {
            graphics.renderComponentTooltip(font, isLeaving() ? Chrome.askedAgain(menu, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE)
                    : List.of(networkText(), Component.translatable(menu.isLinked() ? "gui.actualgenerators.link.network.hint"
                            : "gui.actualgenerators.injector.network.pick.hint").withStyle(ChatFormatting.DARK_GRAY)),
                    mouseX, mouseY);
            return true;
        }
        if (hoveredSlot instanceof EnergyInjectorMenu.LinkUpgradeSlot reachSlot && !reachSlot.hasItem()) {
            graphics.renderComponentTooltip(font, List.of(reachSlot.hint().getHoverName(),
                    Component.translatable(reachSlot.hint().getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 0 || button == 1) && minecraft != null
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, EnergyInjectorMenu.NETWORK_BUTTON)) {
            if (button == 0) {
                Chrome.press(minecraft, menu.containerId, EnergyInjectorMenu.BUTTON_NETWORK_PICK);
            } else if (menu.isLinked() && !Chrome.onlyAsks(minecraft, asked, menu, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE)) {
                Chrome.press(minecraft, menu.containerId, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
