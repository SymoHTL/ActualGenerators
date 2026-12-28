package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.ChartPlace;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.InjectorWindowText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The injector's window: the network it pays for, what comes and goes a tick with the last two minutes of both, and the
 * network's reach beside the two slots that make it.
 */
public class EnergyInjectorScreen extends MachineScreen<EnergyInjectorMenu> {
    private static final boolean[] WAYS = {true, false};

    /** Leaving the network asks before it does it. */
    private final SecondPress asked = new SecondPress();
    /** How far down the two lines are in each column, worked out once a second. */
    private final int[][] heights = new int[WAYS.length][EnergyInjectorMenu.FLOW_SECONDS];
    private int seenVersion = -1;

    public EnergyInjectorScreen(EnergyInjectorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private void catchUp() {
        if (seenVersion == menu.flowVersion()) {
            return;
        }
        seenVersion = menu.flowVersion();
        double top = menu.flowTop();
        for (int way = 0; way < WAYS.length; way++) {
            for (int column = 0; column < EnergyInjectorMenu.FLOW_SECONDS; column++) {
                heights[way][column] = !menu.isCounted(column) ? StepChart.NOTHING
                        : InjectorWindowText.CHART.height(menu.flowPerTick(WAYS[way], column) / top);
            }
        }
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        catchUp();
        ChartPlace chart = InjectorWindowText.CHART;
        int column = Chrome.isOver(mouseX, mouseY, leftPos, topPos, chart.box()) ? chart.columnAt(mouseX - leftPos) : -1;
        int hovered = column >= 0 && menu.isCounted(column) ? column : -1;
        Chrome.box(graphics, leftPos, topPos, InjectorWindowText.NETWORK,
                isLeaving() ? WindowColours.Look.ARMED : menu.networkLook(), mouseX, mouseY);
        StepChart.ground(graphics, leftPos, topPos, chart);
        // What comes in on top.
        for (int way = WAYS.length - 1; way >= 0; way--) {
            MachineLayout.Box square = InjectorWindowText.square(WAYS[way]);
            Paint.fill(graphics, leftPos + square.x(), topPos + square.y(), square.width(), square.height(), WindowColours.line(way));
            StepChart.line(graphics, leftPos, topPos, chart, heights[way], WindowColours.line(way));
        }
        if (hovered >= 0) {
            StepChart.pointer(graphics, leftPos, topPos, chart, hovered);
            for (int way = WAYS.length - 1; way >= 0; way--) {
                StepChart.dot(graphics, leftPos, topPos, chart, hovered, heights[way][hovered], WindowColours.line(way));
            }
        }
        renderWords(graphics, hovered);
    }

    /** The rows say what the last second had, or the one the mouse is on. */
    private void renderWords(GuiGraphics graphics, int hovered) {
        if (isLeaving()) {
            draw(graphics, InjectorWindowText.leaving());
        } else {
            draw(graphics, InjectorWindowText.network(menu.isLinked(), menu.machine().networkName()));
            if (menu.isLinked()) {
                draw(graphics, InjectorWindowText.pads(menu.servedPads()));
            }
        }
        for (boolean in : WAYS) {
            draw(graphics, InjectorWindowText.way(in));
            draw(graphics, InjectorWindowText.rate(in, menu.flowPerTick(in, hovered >= 0 ? hovered : EnergyInjectorMenu.FLOW_SECONDS - 1)));
        }
        if (hovered >= 0) {
            draw(graphics, InjectorWindowText.moment(hovered));
        } else {
            draw(graphics, InjectorWindowText.from());
            draw(graphics, InjectorWindowText.now());
        }
        if (menu.flowSeconds() == 0) {
            draw(graphics, InjectorWindowText.nothingYet());
        }
        draw(graphics, InjectorWindowText.reachWord());
        draw(graphics, InjectorWindowText.reach(menu.reach()));
    }

    private void draw(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, leftPos, topPos, line);
    }

    /** An empty reach slot shows what goes in it, as the pad's slots do. */
    @Override
    protected void renderSlotHints(GuiGraphics graphics) {
        super.renderSlotHints(graphics);
        for (Slot slot : menu.slots) {
            if (slot instanceof EnergyInjectorMenu.LinkUpgradeSlot reachSlot && !slot.hasItem()) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, reachSlot.hint());
            }
        }
    }

    /** Whether a right click on the network button asked a moment ago, and the next one takes the injector off. */
    private boolean isLeaving() {
        return menu.isLinked() && Chrome.isArmed(asked, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
    }

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, InjectorWindowText.NETWORK)) {
            Chrome.tooltip(graphics, font, isLeaving() ? Chrome.askedAgain(menu, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE)
                    : menu.networkTooltip(), mouseX, mouseY);
            return true;
        }
        if (hoveredSlot instanceof EnergyInjectorMenu.LinkUpgradeSlot reachSlot && !reachSlot.hasItem()) {
            Chrome.tooltip(graphics, font, List.of(reachSlot.hint().getHoverName(),
                    Component.translatable(reachSlot.hint().getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button == 0 || button == 1) && minecraft != null
                && Chrome.isOver(mouseX, mouseY, leftPos, topPos, InjectorWindowText.NETWORK)) {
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
