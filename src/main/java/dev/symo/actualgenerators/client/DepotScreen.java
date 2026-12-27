package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.DepotMenu.Cell;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.menu.MachineLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Everything in the Depot's Crates as one list of slots, a box to search it and a bar to scroll it. */
public class DepotScreen extends StoreScreen<DepotMenu> {
    private static final int INK = 0xFFE0E0E0;
    private static final int KNOB = 15;

    private @Nullable EditBox search;
    /** The first row of the list that is shown. */
    private int first;
    private boolean scrolling;

    public DepotScreen(DepotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        String typed = search == null ? "" : search.getValue();
        MachineLayout.Box box = DepotMenu.SEARCH;
        search = new EditBox(font, leftPos + box.x() + 3, topPos + box.y() + 2, box.width() - 6, 9,
                Component.translatable("gui.actualgenerators.depot.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setTextColor(INK);
        search.setHint(Component.translatable("gui.actualgenerators.depot.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(typed);
        search.setResponder(text -> first = 0);
        search.visible = menu.formed();
        addRenderableWidget(search);
    }

    /** The box is there only with the list: before the Depot stands its place is the readout's. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (search != null && search.visible != menu.formed()) {
            search.visible = menu.formed();
            search.setFocused(false);
        }
    }

    private List<Cell> cells() {
        return menu.cells(search == null ? "" : search.getValue());
    }

    private int lastFirst(List<Cell> cells) {
        return Math.max(0, (cells.size() + DepotMenu.COLUMNS - 1) / DepotMenu.COLUMNS - DepotMenu.ROWS);
    }

    @Override
    protected void renderStore(GuiGraphics graphics, int mouseX, int mouseY) {
        MachineLayout.Box box = DepotMenu.SEARCH;
        graphics.fill(leftPos + box.x(), topPos + box.y(), leftPos + box.x() + box.width(), topPos + box.y() + box.height(), Chrome.BUTTON_EDGE);
        graphics.fill(leftPos + box.x() + 1, topPos + box.y() + 1, leftPos + box.x() + box.width() - 1,
                topPos + box.y() + box.height() - 1, 0xFF202020);

        List<Cell> cells = cells();
        first = Math.clamp(first, 0, lastFirst(cells));
        for (int index = 0; index < DepotMenu.COLUMNS * DepotMenu.ROWS; index++) {
            MachineLayout.Box slot = DepotMenu.cellBox(index);
            int x = leftPos + slot.x() + 1;
            int y = topPos + slot.y() + 1;
            Chrome.slotFrame(graphics, x, y);
            int at = first * DepotMenu.COLUMNS + index;
            if (at < cells.size()) {
                Cell cell = cells.get(at);
                graphics.renderItem(cell.stack(), x, y);
                graphics.renderItemDecorations(font, cell.stack(), x, y, cell.count() == 1 ? null : Chrome.compactCount(cell.count()));
            }
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, slot)) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 250);
                graphics.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
                graphics.pose().popPose();
            }
        }

        MachineLayout.Box bar = DepotMenu.SCROLL;
        graphics.fill(leftPos + bar.x(), topPos + bar.y(), leftPos + bar.x() + bar.width(), topPos + bar.y() + bar.height(), Chrome.BUTTON_EDGE);
        graphics.fill(leftPos + bar.x() + 1, topPos + bar.y() + 1, leftPos + bar.x() + bar.width() - 1,
                topPos + bar.y() + bar.height() - 1, 0xFF8B8B8B);
        int last = lastFirst(cells);
        int knob = topPos + bar.y() + 2 + (last == 0 ? 0 : (bar.height() - 4 - KNOB) * first / last);
        graphics.fill(leftPos + bar.x() + 2, knob, leftPos + bar.x() + bar.width() - 2, knob + KNOB,
                last == 0 ? 0xFFA0A0A0 : Chrome.PANEL);
    }

    private @Nullable Cell cellAt(double mouseX, double mouseY) {
        int index = indexAt(mouseX, mouseY);
        List<Cell> cells = cells();
        int at = first * DepotMenu.COLUMNS + index;
        return index >= 0 && at < cells.size() ? cells.get(at) : null;
    }

    private int indexAt(double mouseX, double mouseY) {
        for (int index = 0; menu.formed() && index < DepotMenu.COLUMNS * DepotMenu.ROWS; index++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, DepotMenu.cellBox(index))) {
                return index;
            }
        }
        return -1;
    }

    /** What JEI is told lies under the mouse: a recipe is a key press away, as on any slot. */
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        Cell cell = cellAt(mouseX, mouseY);
        return cell == null ? null : cell.stack();
    }

    /** Where on the screen that item is. */
    public Rect2i areaAt(double mouseX, double mouseY) {
        MachineLayout.Box slot = DepotMenu.cellBox(Math.max(0, indexAt(mouseX, mouseY)));
        return new Rect2i(leftPos + slot.x() + 1, topPos + slot.y() + 1, 16, 16);
    }

    @Override
    protected boolean renderFormedTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty() && menu.refused() != DepotMenu.Refusal.NONE && indexAt(mouseX, mouseY) >= 0) {
            Chrome.tooltip(graphics, font, List.of(menu.refused().line().copy().withStyle(ChatFormatting.RED)), mouseX, mouseY);
            return true;
        }
        Cell cell = cellAt(mouseX, mouseY);
        if (cell == null || !menu.getCarried().isEmpty()) {
            return false;
        }
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, cell.stack()));
        lines.add(Component.translatable("gui.actualgenerators.depot.count", formatNumber(cell.count())).withStyle(ChatFormatting.GRAY));
        graphics.renderTooltip(font, lines, cell.stack().getTooltipImage(), cell.stack(), mouseX, mouseY);
        return true;
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean clickFormed(double mouseX, double mouseY, int button) {
        if (search != null) {
            boolean over = Chrome.isOver(mouseX, mouseY, leftPos, topPos, DepotMenu.SEARCH);
            if (over && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                search.setValue("");
            }
            search.setFocused(over);
            setFocused(over ? search : null);
            if (over) {
                return true;
            }
        }
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, DepotMenu.SCROLL)) {
            scrolling = true;
            scrollTo(mouseY);
            return true;
        }
        if (indexAt(mouseX, mouseY) < 0 || button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            return false;
        }
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (!menu.getCarried().isEmpty()) {
            pressButton(right ? DepotMenu.BUTTON_PUT_ONE : DepotMenu.BUTTON_PUT);
            return true;
        }
        Cell cell = cellAt(mouseX, mouseY);
        if (cell != null) {
            pressButton(DepotMenu.takeButton(cell, hasShiftDown() ? Take.INTO_INVENTORY : right ? Take.HALF : Take.STACK));
        }
        return true;
    }

    private void scrollTo(double mouseY) {
        MachineLayout.Box bar = DepotMenu.SCROLL;
        double way = (mouseY - topPos - bar.y() - 2 - KNOB / 2.0) / (bar.height() - 4 - KNOB);
        first = (int) Math.round(Math.clamp(way, 0.0, 1.0) * lastFirst(cells()));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrolling) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (scrolling) {
            scrolling = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu.formed() && (indexAt(mouseX, mouseY) >= 0 || Chrome.isOver(mouseX, mouseY, leftPos, topPos, DepotMenu.SCROLL))) {
            first = Math.clamp(first - (int) Math.signum(scrollY), 0, lastFirst(cells()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** While somebody types in the search every key is its own, the inventory key included; Escape still closes. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search != null && search.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            search.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
