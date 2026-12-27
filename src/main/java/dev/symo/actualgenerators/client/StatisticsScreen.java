package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.menu.StatisticsWindowText;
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
    // Every colour of this window.
    /** The lines, by their picks: told apart by colour-blind eyes too, on this ground and in this order. */
    private static final int[] LINES = {0xFF338CED, 0xFFE76624, 0xFF00A888, 0xFFD28E05};
    private static final int GROUND = 0xFF2B2B2B;
    private static final int EDGE = Chrome.BUTTON_EDGE;
    private static final int GRID = 0xFF454545;
    private static final int ROW = 0xFF3A3A3A;
    private static final int BAR = 0xFF707070;
    private static final int POINTER = 0x80FFFFFF;

    /** The tab that opens this window, beside a pad's, an injector's and a store's. */
    static final String[] TAB_GLYPH = {
            ".....##",
            ".....##",
            "..#..##",
            ".##..##",
            ".##.###",
            "###.###",
            "#######"};
    /** A pad on the wall, seen from the side. */
    private static final String[] PADS_GLYPH = {
            "##.....",
            "##.....",
            "#####..",
            "######.",
            "#####..",
            "##.....",
            "##....."};
    /** A crate, half full. */
    private static final String[] STORED_GLYPH = {
            "#.....#",
            "#.....#",
            "#.....#",
            "#######",
            "#######",
            "#######",
            "#######"};
    private static final String[] BACK_GLYPH = {
            "..#....",
            ".##....",
            "#######",
            ".##....",
            "..#...."};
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

    /** The panel goes under the widgets, so it is part of the background. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Chrome.panel(graphics, left, top, StatisticsMenu.WIDTH, StatisticsMenu.HEIGHT);
        drawHead(graphics, mouseX, mouseY);
        int hovered = columnUnder(mouseX, mouseY);
        // One batch: some five hundred rectangles, each a draw call of its own otherwise.
        graphics.drawManaged(() -> {
            drawChart(graphics, hovered);
            drawGrounds(graphics, hovered);
        });
        drawWords(graphics, hovered);
        drawRows(graphics, mouseX, mouseY, hovered);
        MachineLayout.Box bar = StatisticsMenu.SCROLL_BAR;
        Chrome.scrollbar(graphics, left, top, bar, menu.scroll(), menu.scrolls() + 1, 1);
    }

    private void draw(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, left, top, line);
    }

    private void button(GuiGraphics graphics, MachineLayout.Box box, boolean on, int mouseX, int mouseY) {
        Chrome.box(graphics, left, top, box, on ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, on ? Chrome.ACCENT : Chrome.DARK,
                on ? -1 : mouseX, on ? -1 : mouseY);
    }

    private void drawHead(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.hasBack()) {
            MachineLayout.Box back = StatisticsMenu.BACK_BUTTON;
            button(graphics, back, false, mouseX, mouseY);
            Chrome.glyph(graphics, BACK_GLYPH, left + back.x() + (back.width() - 7) / 2, top + back.y() + (back.height() - BACK_GLYPH.length) / 2,
                    Chrome.INK_LIGHT);
        }
        draw(graphics, StatisticsWindowText.title(title.getString(), menu.hasBack()));
        for (Range range : Range.values()) {
            button(graphics, StatisticsMenu.range(range), range == menu.range(), mouseX, mouseY);
            draw(graphics, StatisticsWindowText.range(range));
        }
        for (Page page : menu.pages()) {
            MachineLayout.Box tab = StatisticsMenu.tab(menu.pages(), page);
            button(graphics, tab, page == menu.page(), mouseX, mouseY);
            int x = Chrome.drawLine(graphics, font, left, top, StatisticsWindowText.tab(menu.pages(), page));
            Chrome.glyph(graphics, glyph(page), x, top + tab.y() + 5, page.kind() == null ? Chrome.INK_LIGHT
                    : LogicPadScreen.kindInk(page.kind(), Chrome.INK_LIGHT));
        }
    }

    private static String[] glyph(Page page) {
        return page.kind() != null ? LogicPadScreen.GLYPHS[page.kind().ordinal()] : page == Page.PADS ? PADS_GLYPH : STORED_GLYPH;
    }

    /** The ground, a line for each mark, and the picked lines as steps: a column is a stretch of time and not a moment. */
    private void drawChart(GuiGraphics graphics, int hovered) {
        MachineLayout.Box chart = StatisticsMenu.CHART;
        int x = left + chart.x();
        int y = top + chart.y();
        graphics.fill(x - 1, y - 1, x + chart.width() + 1, y + chart.height() + 1, EDGE);
        graphics.fill(x, y, x + chart.width(), y + chart.height(), GROUND);
        for (int line = 1; line <= StatisticsMenu.GRID; line++) {
            int across = top + StatisticsMenu.height(line / (double) StatisticsMenu.GRID);
            graphics.fill(x, across, x + chart.width(), across + 1, GRID);
        }
        // The first pick on top.
        for (int line = heights.length - 1; line >= 0; line--) {
            int colour = LINES[picked.get(line).pick()];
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
            graphics.fill(middle, y, middle + 1, y + chart.height(), POINTER);
            for (int line = heights.length - 1; line >= 0; line--) {
                int at = top + heights[line][hovered];
                graphics.fill(middle - 1, at - 1, middle + 2, at + 2, LINES[picked.get(line).pick()]);
            }
        }
    }

    /** Behind every row, with the bar that says how it compares with the most there is. */
    private void drawGrounds(GuiGraphics graphics, int hovered) {
        MachineLayout.Box list = StatisticsMenu.LIST;
        graphics.fill(left + list.x(), top + list.y(), left + list.x() + list.width(), top + list.y() + list.height(), GROUND);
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
            graphics.fill(x, y, x + box.width(), y + box.height(), ROW);
            if (row.isPicked()) {
                graphics.fill(x, y, x + 2, y + box.height(), LINES[row.pick()]);
            }
            double value = shown(row, hovered);
            if (longest > 0 && value > 0) {
                int from = x + (menu.name(row) == null ? 5 : StatisticsWindowText.ROW_LEAD);
                int room = x + box.width() - 3 - from;
                graphics.fill(from, y + 15, from + Math.max(1, (int) Math.round(room * Math.min(1, value / longest))), y + 17,
                        row.isPicked() ? LINES[row.pick()] : BAR);
            }
        }
    }

    private void drawWords(GuiGraphics graphics, int hovered) {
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
            MachineLayout.Box moment = StatisticsMenu.moment(hovered);
            graphics.fill(left + moment.x(), top + moment.y(), left + moment.x() + moment.width(), top + moment.y() + moment.height(), EDGE);
            draw(graphics, StatisticsWindowText.moment(hovered, menu.secondsAgo(hovered)));
        }
    }

    private void drawRows(GuiGraphics graphics, int mouseX, int mouseY, int hovered) {
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            Row row = menu.rowAt(place);
            if (row == null) {
                continue;
            }
            MachineLayout.Box box = StatisticsMenu.row(place);
            Name name = menu.name(row);
            if (name != null) {
                graphics.pose().pushPose();
                graphics.pose().translate(left + box.x() + 3, top + box.y() + 2, 0);
                graphics.pose().scale(PICTURE, PICTURE, 1);
                Chrome.drawEntry(graphics, name.picture(), 0, 0);
                graphics.pose().popPose();
            }
            draw(graphics, StatisticsWindowText.rowName(row, name, menu.standing()));
            if (row.hasLine()) {
                draw(graphics, StatisticsWindowText.rowRate(row, shown(row, hovered), menu.isLevel()));
            }
            if (row.why() >= 0) {
                draw(graphics, StatisticsWindowText.rowReason(row));
            }
            if (row.hasLine() && over(mouseX, mouseY, box)) {
                graphics.fill(left + box.x(), top + box.y(), left + box.x() + box.width(), top + box.y() + box.height(), Chrome.HOVER);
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
        return menu.hasBack() && over(mouseX, mouseY, StatisticsMenu.BACK_BUTTON)
                ? List.of(Component.translatable("gui.actualgenerators.overview.back")) : List.of();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button) || button == 0 && clicked(mouseX, mouseY);
    }

    private boolean clicked(double mouseX, double mouseY) {
        if (menu.hasBack() && over(mouseX, mouseY, StatisticsMenu.BACK_BUTTON)) {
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
