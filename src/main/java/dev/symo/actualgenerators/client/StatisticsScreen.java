package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.menu.StatisticsWindowText;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * What went by over time, of whatever the window was opened for. The menu decides and this draws:
 * every word is one of {@link StatisticsWindowText}'s, every place one of {@link StatisticsMenu}'s.
 *
 * <p>The lines are worked out when the server told something new, once a second, and not per frame;
 * all of a frame's chart is one batch (an unmanaged {@code fill} is a draw call of its own).
 */
public class StatisticsScreen extends SlotlessScreen<StatisticsMenu> {
    /** A picture of 16 pixels in a row 19 high. */
    private static final float PICTURE = 14 / 16F;

    // Worked out once for each thing the server told.
    private int seenVersion = -1;
    private List<Row> picked = List.of();
    /** How far down each line is at each column. */
    private int[][] heights = {};
    private double step;
    private final double[] values = new double[StatisticsMenu.ROWS];
    /** Of all rows, the longest bar's value. */
    private double most;

    public StatisticsScreen(StatisticsMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, StatisticsMenu.WIDTH, StatisticsMenu.HEIGHT);
    }

    /** What the tab that opens this window says. */
    static List<Component> tabTooltip() {
        return List.of(Component.translatable("gui.actualgenerators.statistics.title"),
                Component.translatable("gui.actualgenerators.statistics.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    private void catchUp() {
        if (seenVersion == menu.version()) {
            return;
        }
        seenVersion = menu.version();
        picked = menu.picked();
        step = StatisticsMenu.step(menu.peak(), menu.isLevel());
        heights = new int[picked.size()][Series.COLUMNS];
        for (int line = 0; line < heights.length; line++) {
            for (int column = 0; column < Series.COLUMNS; column++) {
                heights[line][column] = StatisticsMenu.height(menu.value(picked.get(line), column) / (step * StatisticsMenu.GRID));
            }
        }
        most = 0;
        for (int place = 0; place < values.length; place++) {
            Row row = menu.rowAt(place);
            values[place] = row == null ? 0 : menu.value(row);
            most = Math.max(most, values[place]);
        }
        for (Row line : picked) {
            most = Math.max(most, menu.value(line));
        }
    }

    /** What a row says: the whole time shown, or the moment the mouse is on. */
    private double shown(Row row, int hovered) {
        return hovered < 0 ? values[row.place()] : menu.value(row, hovered);
    }

    /** The counted column of the chart under the mouse, or -1. */
    private int columnUnder(int mouseX, int mouseY) {
        if (!over(mouseX, mouseY, StatisticsMenu.CHART)) {
            return -1;
        }
        int column = (mouseX - left - StatisticsMenu.CHART.x()) * Series.COLUMNS / StatisticsMenu.CHART.width();
        return menu.isCounted(column) ? column : -1;
    }

    // ------------------------------------------------------------------ drawing

    /** The window goes under the widgets, so it is part of the background: all that is under the pictures in one draw, then those, then the words. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int hovered = columnUnder(mouseX, mouseY);
        Paint.together(graphics, () -> {
            Chrome.window(graphics, left, top, StatisticsMenu.WIDTH, StatisticsMenu.HEIGHT, MachineLayout.WIDE_HEADER_HEIGHT, menu.accent());
            drawHead(graphics, mouseX, mouseY);
            Chrome.glass(graphics, left, top, StatisticsMenu.CHART_GLASS, menu.accent());
            Chrome.glass(graphics, left, top, StatisticsMenu.LIST, WindowColours.EDGE);
            drawChart(graphics, hovered);
            drawGrounds(graphics, hovered, mouseX, mouseY);
            Chrome.scrollbar(graphics, left, top, StatisticsMenu.SCROLL_BAR, menu.scroll(), menu.scrolls() + 1, 1);
        });
        drawPictures(graphics);
        Paint.together(graphics, () -> {
            drawWords(graphics, hovered);
            drawRows(graphics, hovered);
        });
    }

    private void draw(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, left, top, line);
    }

    private void drawHead(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box first = MachineLayout.WIDE_HEADER_PICTURE;
        if (menu.hasBack()) {
            Chrome.iconButton(graphics, left, top, first, WindowColours.KEY, Icons.BACK, mouseX, mouseY);
        } else {
            Chrome.icon(graphics, left, top, first, Icons.STATISTICS, menu.accent());
        }
        for (Range range : Range.values()) {
            Chrome.choice(graphics, left, top, StatisticsMenu.range(range), range == menu.range(), mouseX, mouseY);
        }
        for (Page page : menu.pages()) {
            MachineLayout.Box tab = StatisticsMenu.tab(menu.pages(), page);
            Chrome.tab(graphics, left, top, tab, page == menu.page(), mouseX, mouseY);
            MachineLayout.Box at = picture(page).in(StatisticsMenu.tabPicture(tab));
            if (page.kind() == null) {
                Paint.icon(graphics, picture(page), left + at.x(), top + at.y(), WindowColours.KEY);
            } else {
                Chrome.kindPicture(graphics, page.kind(), left + at.x(), top + at.y());
            }
        }
    }

    /** What stands before a tab's word. */
    private static Icons.Icon picture(Page page) {
        return page.kind() != null ? Icons.kind(page.kind()) : page == Page.PADS ? Icons.SIDES : Icons.STORED;
    }

    /** The ground, a line for each mark, and the picked lines as steps: a column is a stretch of time and not a moment. */
    private void drawChart(GuiGraphics graphics, int hovered) {
        MachineLayout.Box chart = StatisticsMenu.CHART;
        int x = left + chart.x();
        int y = top + chart.y();
        Paint.fill(graphics, x, y, chart.width(), chart.height(), WindowColours.CHART);
        for (int line = 0; line <= StatisticsMenu.GRID; line++) {
            Paint.fill(graphics, x, top + StatisticsMenu.height(line / (double) StatisticsMenu.GRID), chart.width(), 1, WindowColours.CHART_GRID);
        }
        // The first pick on top.
        for (int line = heights.length - 1; line >= 0; line--) {
            int colour = WindowColours.line(picked.get(line).pick());
            int before = -1;
            for (int column = 0; column < Series.COLUMNS; column++) {
                if (!menu.isCounted(column)) {
                    continue;
                }
                int at = heights[line][column];
                int from = left + StatisticsMenu.columnX(column);
                graphics.fill(from, top + at, left + StatisticsMenu.columnX(column + 1), top + at + 1, colour);
                if (before >= 0 && before != at) {
                    graphics.fill(from, top + Math.min(before, at), from + 1, top + Math.max(before, at) + 1, colour);
                }
                before = at;
            }
        }
        if (hovered >= 0) {
            int middle = left + (StatisticsMenu.columnX(hovered) + StatisticsMenu.columnX(hovered + 1)) / 2;
            Paint.fill(graphics, middle, y, 1, chart.height(), WindowColours.CHART_POINTER);
            for (int line = heights.length - 1; line >= 0; line--) {
                int at = top + heights[line][hovered];
                Paint.fill(graphics, middle - 2, at - 2, 5, 5, WindowColours.CHART);
                Paint.fill(graphics, middle - 1, at - 1, 3, 3, WindowColours.line(picked.get(line).pick()));
            }
            MachineLayout.Box moment = StatisticsMenu.moment(hovered);
            Paint.round(graphics, left + moment.x(), top + moment.y(), moment.width(), moment.height(), WindowColours.HULL);
            Paint.ring(graphics, left + moment.x(), top + moment.y(), moment.width(), moment.height(), WindowColours.EDGE_HOVERED);
        }
    }

    /** Behind every row, with the bar at its foot that says how it compares with the most there is. */
    private void drawGrounds(GuiGraphics graphics, int hovered, int mouseX, int mouseY) {
        double longest = hovered < 0 ? most : 0;
        for (int place = 0; place < StatisticsMenu.ROWS && hovered >= 0; place++) {
            Row row = menu.rowAt(place);
            longest = row == null ? longest : Math.max(longest, menu.value(row, hovered));
        }
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            if (row == null) {
                continue;
            }
            MachineLayout.Box box = StatisticsMenu.row(place);
            int x = left + box.x();
            int y = top + box.y();
            boolean under = row.hasLine() && over(mouseX, mouseY, box);
            Paint.round(graphics, x, y, box.width(), box.height(), WindowColours.CHART_ROW);
            Paint.ring(graphics, x, y, box.width(), box.height(), row.isPicked() ? WindowColours.line(row.pick())
                    : under ? WindowColours.EDGE_HOVERED : WindowColours.PANEL_LINE);
            if (under) {
                Paint.fill(graphics, x + 1, y + 1, box.width() - 2, box.height() - 2, WindowColours.HOVER);
            }
            double value = shown(row, hovered);
            if (longest > 0 && value > 0) {
                int room = box.width() - 2;
                Paint.fill(graphics, x + 1, y + box.height() - 3, Math.max(1, (int) Math.round(room * Math.min(1, value / longest))), 2,
                        row.isPicked() ? WindowColours.line(row.pick()) : WindowColours.HULL_LIGHT);
            }
        }
    }

    private void drawPictures(GuiGraphics graphics) {
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            Name name = row == null ? null : menu.name(row);
            if (name != null) {
                MachineLayout.Box box = StatisticsMenu.row(place);
                graphics.pose().pushPose();
                graphics.pose().translate(left + box.x() + 3, top + box.y() + 2, 0);
                graphics.pose().scale(PICTURE, PICTURE, 1);
                Chrome.drawEntry(graphics, name.picture(), 0, 0);
                graphics.pose().popPose();
            }
        }
    }

    private void drawWords(GuiGraphics graphics, int hovered) {
        draw(graphics, StatisticsWindowText.title(title.getString()));
        for (Range range : Range.values()) {
            draw(graphics, StatisticsWindowText.range(range));
        }
        for (Page page : menu.pages()) {
            draw(graphics, StatisticsWindowText.tab(menu.pages(), page));
        }
        for (int line = 0; line <= StatisticsMenu.GRID; line++) {
            draw(graphics, StatisticsWindowText.mark(line, step));
        }
        draw(graphics, StatisticsWindowText.unit(menu));
        draw(graphics, StatisticsWindowText.from(menu.range()));
        draw(graphics, StatisticsWindowText.now());
        if (picked.isEmpty() || !menu.hasCounted()) {
            draw(graphics, StatisticsWindowText.chartEmpty(menu.hasCounted(), most > 0));
        }
        if (hovered >= 0) {
            draw(graphics, StatisticsWindowText.moment(hovered, menu.secondsAgo(hovered)));
        }
    }

    private void drawRows(GuiGraphics graphics, int hovered) {
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            if (row == null) {
                continue;
            }
            draw(graphics, StatisticsWindowText.rowName(row, menu.name(row), menu.standing()));
            if (row.hasLine()) {
                draw(graphics, StatisticsWindowText.rowRate(row, shown(row, hovered), menu.isLevel()));
            }
            if (row.why() >= 0) {
                draw(graphics, StatisticsWindowText.rowReason(row));
            }
        }
    }

    // ------------------------------------------------------------------ tooltips and input

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            if (row != null && over(mouseX, mouseY, StatisticsMenu.row(place))) {
                return StatisticsWindowText.tooltip(menu, row, values[place]);
            }
        }
        return menu.hasBack() && over(mouseX, mouseY, MachineLayout.WIDE_HEADER_PICTURE)
                ? List.of(Component.translatable("gui.actualgenerators.overview.back")) : List.of();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button) || button == 0 && clicked(mouseX, mouseY);
    }

    private boolean clicked(double mouseX, double mouseY) {
        if (menu.hasBack() && over(mouseX, mouseY, MachineLayout.WIDE_HEADER_PICTURE)) {
            return press(StatisticsMenu.BUTTON_BACK);
        }
        for (Range range : Range.values()) {
            if (over(mouseX, mouseY, StatisticsMenu.range(range))) {
                return press(StatisticsMenu.BUTTON_RANGE_BASE + range.ordinal());
            }
        }
        for (Page page : menu.pages()) {
            if (over(mouseX, mouseY, StatisticsMenu.tab(menu.pages(), page))) {
                return press(StatisticsMenu.BUTTON_PAGE_BASE + page.ordinal());
            }
        }
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            if (row != null && row.hasLine() && over(mouseX, mouseY, StatisticsMenu.row(place))) {
                return press(StatisticsMenu.BUTTON_LINE_BASE + row.id());
            }
        }
        return false;
    }

    private boolean press(int button) {
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, button);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !over(mouseX, mouseY, StatisticsMenu.LIST) || minecraft == null || minecraft.gameMode == null) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (scrollY > 0 ? menu.scroll() > 0 : menu.scroll() < menu.scrolls()) {
            // Without the click a button makes: a wheel has none.
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    scrollY > 0 ? StatisticsMenu.BUTTON_SCROLL_UP : StatisticsMenu.BUTTON_SCROLL_DOWN);
        }
        return true;
    }
}
