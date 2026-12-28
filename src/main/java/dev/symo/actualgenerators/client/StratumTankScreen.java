package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.menu.WindowColours;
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
    /** The light on top of a layer, and the marks on the glass: seen over a dark fluid and over a bright one. */
    private static final int SURFACE = WindowColours.at(WindowColours.INK_WHITE, 0x50);
    private static final int MARK = WindowColours.at(WindowColours.INK_ASIDE, 0xC0);

    public StratumTankScreen(StratumTankMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderStore(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box gauge = StratumTankMenu.GAUGE_FILL;
        int foot = topPos + gauge.y() + gauge.height();
        int layers = menu.rows();
        Chrome.well(graphics, leftPos, topPos, gauge);
        for (int row = 0; row < layers; row++) {
            MachineLayout.Box line = StratumTankMenu.rowBox(row);
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, line)) {
                Paint.round(graphics, leftPos + line.x(), topPos + line.y(), line.width(), line.height(), WindowColours.HOVER);
            }
            MachineLayout.Box swatch = StratumTankMenu.swatchBox(row);
            Paint.well(graphics, leftPos + swatch.x(), topPos + swatch.y(), swatch.width(), swatch.height());
        }
        // The fluids' sprites are pictures of their own: what lies under them has to be on the screen first.
        graphics.flush();
        List<FluidStack> lowestFirst = IntStream.range(0, layers).mapToObj(layer -> menu.fluidAt(layers - 1 - layer)).toList();
        float[] heights = TankLayers.heights(lowestFirst, (int) Math.min(Integer.MAX_VALUE, menu.capacity()), gauge.height(), THINNEST);
        float below = 0;
        for (int layer = 0; layer < layers && menu.capacity() > 0; layer++) {
            int from = Math.round(below);
            below += heights[layer];
            int height = Math.round(below) - from;
            int bottom = foot - from - height;
            Chrome.drawFluidColumn(graphics, lowestFirst.get(layer), leftPos + gauge.x(), bottom, gauge.width(), height);
            Paint.fill(graphics, leftPos + gauge.x(), bottom, gauge.width(), 1, SURFACE);
        }
        for (int row = 0; row < layers; row++) {
            MachineLayout.Box swatch = StratumTankMenu.swatchBox(row);
            Chrome.drawFluidColumn(graphics, menu.fluidAt(row), leftPos + swatch.x() + 1, topPos + swatch.y() + 1,
                    swatch.width() - 2, swatch.height() - 2);
        }
        Paint.pane(graphics, leftPos + gauge.x(), topPos + gauge.y(), gauge.width(), gauge.height());
        // An eighth of the tank from one mark to the next, the quarters longer.
        for (int eighth = 1; eighth < 8; eighth++) {
            Paint.fill(graphics, leftPos + gauge.x(), topPos + gauge.y() + eighth * gauge.height() / 8, eighth % 2 == 0 ? 9 : 5, 1, MARK);
        }
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int row = 0; row < menu.rows(); row++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.rowBox(row))) {
                FluidStack fluid = menu.fluidAt(row);
                Chrome.tooltip(graphics, font, List.of(
                        Component.translatable("gui.actualgenerators.stratum_tank.fluid", fluid.getHoverName(),
                                formatNumber(fluid.getAmount())),
                        Component.translatable("gui.actualgenerators.stratum_tank.fluid.hint").withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return true;
            }
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, StratumTankMenu.GAUGE_FILL)) {
            Chrome.tooltip(graphics, font, List.of(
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
