package dev.symo.actualgenerators.menu;

/**
 * Where a chart stands in its window and how it is divided: into columns, each a stretch of time and the newest at the
 * right edge, and by lines across it over the one for nought.
 */
public record ChartPlace(MachineLayout.Box box, int columns, int grid) {
    private static final int MOMENT_WIDTH = 92;

    /** How far down a part of the chart's height is. */
    public int height(double part) {
        return box.y() + box.height() - 1 - (int) Math.round(part * (box.height() - 2));
    }

    /** Where a column begins; the one after the last is the right edge. */
    public int columnX(int column) {
        return box.x() + column * box.width() / columns;
    }

    public int middle(int column) {
        return (columnX(column) + columnX(column + 1)) / 2;
    }

    /** The column at a place across the window, which is one of the chart's. */
    public int columnAt(double x) {
        int column = Math.clamp((int) ((x - box.x()) * columns / box.width()), 0, columns - 1);
        // Columns are not all as wide as each other, so the sum above can name a neighbour.
        while (column > 0 && x < columnX(column)) {
            column--;
        }
        while (column < columns - 1 && x >= columnX(column + 1)) {
            column++;
        }
        return column;
    }

    /** At the chart's upper edge while the mouse is on it: which moment that is. */
    public MachineLayout.Box moment(int column) {
        return near(column, box.y() + 1, 11);
    }

    /** The same under a chart that is too low to have words over its lines. */
    public MachineLayout.Box momentBelow(int column, int gap) {
        return near(column, box.y() + box.height() + gap, 8);
    }

    private MachineLayout.Box near(int column, int y, int height) {
        return new MachineLayout.Box("moment", Math.clamp(middle(column) - MOMENT_WIDTH / 2, box.x(), box.x() + box.width() - MOMENT_WIDTH),
                y, MOMENT_WIDTH, height);
    }
}
