package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.ChartPlace;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.client.gui.GuiGraphics;

/** Draws a chart of steps: a column is a stretch of time and not a moment. */
final class StepChart {
    /** In a line's heights, a column nothing is known of. */
    static final int NOTHING = -1;

    private StepChart() {
    }

    /** The ground and a line for each mark. */
    static void ground(GuiGraphics graphics, int left, int top, ChartPlace chart) {
        MachineLayout.Box box = chart.box();
        Paint.fill(graphics, left + box.x(), top + box.y(), box.width(), box.height(), WindowColours.CHART);
        for (int line = 0; line <= chart.grid(); line++) {
            Paint.fill(graphics, left + box.x(), top + chart.height(line / (double) chart.grid()), box.width(), 1, WindowColours.CHART_GRID);
        }
    }

    /** One line, by how far down the window each of its columns is. */
    static void line(GuiGraphics graphics, int left, int top, ChartPlace chart, int[] heights, int colour) {
        int before = NOTHING;
        for (int column = 0; column < heights.length; column++) {
            int at = heights[column];
            if (at == NOTHING) {
                before = NOTHING;
                continue;
            }
            int from = left + chart.columnX(column);
            graphics.fill(from, top + at, left + chart.columnX(column + 1), top + at + 1, colour);
            if (before != NOTHING && before != at) {
                graphics.fill(from, top + Math.min(before, at), from + 1, top + Math.max(before, at) + 1, colour);
            }
            before = at;
        }
    }

    /** Through the column the mouse is on. */
    static void pointer(GuiGraphics graphics, int left, int top, ChartPlace chart, int column) {
        Paint.fill(graphics, left + chart.middle(column), top + chart.box().y(), 1, chart.box().height(), WindowColours.CHART_POINTER);
    }

    /** Where a line is in that column. */
    static void dot(GuiGraphics graphics, int left, int top, ChartPlace chart, int column, int height, int colour) {
        int middle = left + chart.middle(column);
        Paint.fill(graphics, middle - 2, top + height - 2, 5, 5, WindowColours.CHART);
        Paint.fill(graphics, middle - 1, top + height - 1, 3, 3, colour);
    }

    /** The ground of the words that say which moment that is. */
    static void moment(GuiGraphics graphics, int left, int top, MachineLayout.Box moment) {
        Paint.round(graphics, left + moment.x(), top + moment.y(), moment.width(), moment.height(), WindowColours.HULL);
        Paint.ring(graphics, left + moment.x(), top + moment.y(), moment.width(), moment.height(), WindowColours.EDGE_HOVERED);
    }
}
