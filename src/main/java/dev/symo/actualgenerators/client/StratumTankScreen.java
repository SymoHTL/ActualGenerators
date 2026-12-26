package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.storage.TankLayers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.stream.IntStream;

/** The layers as they lie in the tank, and a line for each beside them. */
public class StratumTankScreen extends StoreScreen<StratumTankMenu> {
    /** A layer is drawn at least this tall, in pixels. */
    private static final int THINNEST = 2;

    public StratumTankScreen(StratumTankMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderStore(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box gauge = StratumTankMenu.GAUGE_FILL;
        Chrome.well(graphics, leftPos, topPos, gauge);
        int foot = topPos + gauge.y() + gauge.height();
        int layers = menu.rows();
        List<FluidStack> lowestFirst = IntStream.range(0, layers).mapToObj(layer -> menu.fluidAt(layers - 1 - layer)).toList();
        float[] heights = TankLayers.heights(lowestFirst, (int) Math.min(Integer.MAX_VALUE, menu.capacity()), gauge.height(), THINNEST);
        float below = 0;
        for (int layer = 0; layer < layers && menu.capacity() > 0; layer++) {
            int from = Math.round(below);
            below += heights[layer];
            int height = Math.round(below) - from;
            int bottom = foot - from - height;
            Chrome.drawFluidColumn(graphics, lowestFirst.get(layer), leftPos + gauge.x(), bottom, gauge.width(), height);
            graphics.fill(leftPos + gauge.x(), bottom, leftPos + gauge.x() + gauge.width(), bottom + 1, Chrome.HOVER);
        }
        for (int mark = 8; mark < gauge.height(); mark += 8) {
            int y = topPos + gauge.y() + mark;
            graphics.fill(leftPos + gauge.x(), y, leftPos + gauge.x() + (mark % 16 == 0 ? 9 : 5), y + 1, Chrome.BUTTON_EDGE);
        }
        for (int row = 0; row < layers; row++) {
            MachineLayout.Box line = StratumTankMenu.rowBox(row);
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, line)) {
                graphics.fill(leftPos + line.x(), topPos + line.y() - 1, leftPos + line.x() + line.width(),
                        topPos + line.y() + line.height() - 1, Chrome.HOVER);
            }
            MachineLayout.Box swatch = StratumTankMenu.swatchBox(row);
            graphics.fill(leftPos + swatch.x(), topPos + swatch.y(), leftPos + swatch.x() + swatch.width(),
                    topPos + swatch.y() + swatch.height(), Chrome.BUTTON_EDGE);
            Chrome.drawFluidColumn(graphics, menu.fluidAt(row), leftPos + swatch.x() + 1, topPos + swatch.y() + 1,
                    swatch.width() - 2, swatch.height() - 2);
        }
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int row = 0; row < menu.rows(); row++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.rowBox(row))) {
                FluidStack fluid = menu.fluidAt(row);
                graphics.renderComponentTooltip(font, List.of(
                        Component.translatable("gui.actualgenerators.stratum_tank.fluid", fluid.getHoverName(),
                                formatNumber(fluid.getAmount())),
                        Component.translatable("gui.actualgenerators.stratum_tank.fluid.hint").withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return true;
            }
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.GAUGE_FILL)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.stratum_tank.gauge", formatNumber(menu.stored()),
                            formatNumber(menu.capacity())),
                    Component.translatable("gui.actualgenerators.tank.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        if (menu.getCarried().isEmpty()) {
            return false;
        }
        for (int row = 0; row < menu.rows(); row++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.rowBox(row))) {
                pressButton(StratumTankMenu.BUTTON_FLUID + row);
                return true;
            }
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.GAUGE_FILL)) {
            pressButton(StratumTankMenu.BUTTON_GAUGE);
            return true;
        }
        return false;
    }
}
