package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.StackedBar;
import dev.symo.actualgenerators.menu.DepotList;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.DepotMenu.Cell;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.storage.ShownForms;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** A Depot's list in a window: a field of cells, a box to search it and a bar to scroll it, where {@link DepotMenu} says. */
final class DepotListView {
    private final AbstractContainerScreen<?> screen;
    private final DepotList.Window window;
    private final HeldMouse mouse;
    private final IntConsumer press;
    /** Whether the window has the key that turns the list to what pipes see. */
    private final boolean hasKey;
    /** Whether it is turned to that now. */
    private boolean choosing;
    private @Nullable TextBox search;
    /** The first row of the list that is shown. */
    private int first;

    /**
     * @param press  sends a menu button
     * @param hasKey whether the forms pipes see can be chosen in this window
     */
    DepotListView(AbstractContainerScreen<?> screen, DepotList.Window window, HeldMouse mouse, IntConsumer press, boolean hasKey) {
        this.hasKey = hasKey;
        this.screen = screen;
        this.window = window;
        this.mouse = mouse;
        this.press = press;
    }

    /** The box to search it, made anew with every size of the screen; what was typed stays. */
    TextBox searchBox(Font font) {
        String typed = search == null ? "" : search.getValue();
        MachineLayout.Box box = typedIn();
        Component name = Component.translatable("gui.actualgenerators.depot.search");
        search = new TextBox(font, left() + box.x() + 3, top() + box.y() + 2, box.width() - 6, 9, name, name);
        search.setMaxLength(64);
        search.setValue(typed);
        search.setResponder(text -> first = 0);
        return search;
    }

    /** Whether the list is there right now. */
    void show(boolean there) {
        if (search != null && search.visible != there) {
            search.visible = there;
            search.setFocused(false);
        }
    }

    private boolean isThere() {
        return search != null && search.visible;
    }

    /** The key is there only where a kind has several forms. */
    private boolean showsKey() {
        return hasKey && window.list().hasForms();
    }

    private MachineLayout.Box typedIn() {
        return showsKey() ? DepotMenu.SEARCH_BESIDE_KEY : DepotMenu.SEARCH;
    }

    private boolean isOverKey(double mouseX, double mouseY) {
        return isThere() && showsKey() && Chrome.isOver(mouseX, mouseY, left(), top(), DepotMenu.SHOW_AS);
    }

    /** What a click or the wheel turns: the cells, while they say what pipes see. */
    List<Turn> turns() {
        if (!choosing || !isThere() || !carried().isEmpty()) {
            return List.of();
        }
        List<Cell> cells = cells();
        int from = Math.min(cells.size(), first * DepotMenu.COLUMNS);
        return DepotList.turns(cells.subList(from, Math.min(cells.size(), from + DepotMenu.COLUMNS * DepotMenu.ROWS)));
    }

    private int left() {
        return screen.getGuiLeft();
    }

    private int top() {
        return screen.getGuiTop();
    }

    private ItemStack carried() {
        return screen.getMenu().getCarried();
    }

    private List<Cell> cells() {
        String wanted = search == null ? "" : search.getValue();
        return choosing ? window.list().choices(wanted) : window.list().cells(wanted);
    }

    private static int lines(List<Cell> cells) {
        return Math.ceilDiv(cells.size(), DepotMenu.COLUMNS);
    }

    private static int lastFirst(List<Cell> cells) {
        return Math.max(0, lines(cells) - DepotMenu.ROWS);
    }

    void draw(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        choosing &= showsKey();
        if (search != null) {
            search.setWidth(typedIn().width() - 6);
        }
        Chrome.typingGround(graphics, left(), top(), typedIn());
        if (showsKey()) {
            WindowColours.Look look = WindowColours.Look.switched(choosing, WindowColours.KEY);
            Chrome.box(graphics, left(), top(), DepotMenu.SHOW_AS, look, mouseX, mouseY);
            Chrome.icon(graphics, left(), top(), DepotMenu.SHOW_AS, Icons.SMALL_EYE, look.fill());
        }
        List<Cell> cells = cells();
        first = Math.clamp(first, 0, lastFirst(cells));
        mouse.scrollbar(graphics, left(), top(), DepotMenu.SCROLL, first, lines(cells), DepotMenu.ROWS, to -> first = to);
        for (int index = 0; index < DepotMenu.COLUMNS * DepotMenu.ROWS; index++) {
            MachineLayout.Box slot = DepotMenu.cellBox(index);
            int x = left() + slot.x() + 1;
            int y = top() + slot.y() + 1;
            Chrome.slotFrame(graphics, x, y);
            int at = first * DepotMenu.COLUMNS + index;
            if (at < cells.size()) {
                Cell cell = cells.get(at);
                // As a pile where there is one: a charge's bar then stands over the number.
                ItemStack shown = StackedBar.pile(cell.stack(), cell.count());
                graphics.renderItem(shown, x, y);
                graphics.renderItemDecorations(font, shown, x, y, "");
                if (cell.form() == ShownForms.ALL) {
                    Chrome.drawCount(graphics, Component.translatable("gui.actualgenerators.depot.show_as.all.short").getString(), x, y);
                } else if (cell.count() > 1 || choosing) {
                    Chrome.drawCount(graphics, Numbers.compact(cell.count()), x, y);
                }
                if (choosing && window.list().isChosen(cell)) {
                    Paint.ring(graphics, x - 1, y - 1, 18, 18, WindowColours.ON);
                }
            }
            if (Chrome.isOver(mouseX, mouseY, left(), top(), slot)) {
                StoreScreen.lightUp(graphics, x, y);
            }
        }
    }

    private @Nullable Cell cellAt(double mouseX, double mouseY) {
        int index = indexAt(mouseX, mouseY);
        if (index < 0) {
            return null;
        }
        List<Cell> cells = cells();
        int at = first * DepotMenu.COLUMNS + index;
        return at < cells.size() ? cells.get(at) : null;
    }

    private int indexAt(double mouseX, double mouseY) {
        for (int index = 0; isThere() && index < DepotMenu.COLUMNS * DepotMenu.ROWS; index++) {
            if (Chrome.isOver(mouseX, mouseY, left(), top(), DepotMenu.cellBox(index))) {
                return index;
            }
        }
        return -1;
    }

    @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        Cell cell = cellAt(mouseX, mouseY);
        return cell == null ? null : cell.stack();
    }

    Rect2i areaAt(double mouseX, double mouseY) {
        MachineLayout.Box frame = DepotMenu.cellBox(Math.max(0, indexAt(mouseX, mouseY)));
        return new Rect2i(left() + frame.x() + 1, top() + frame.y() + 1, 16, 16);
    }

    /** @return whether there is something to say here, and it was said */
    boolean tooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!carried().isEmpty() && window.refused() != DepotMenu.Refusal.NONE && indexAt(mouseX, mouseY) >= 0) {
            Chrome.tooltip(graphics, font, List.of(window.refused().line().copy().withStyle(ChatFormatting.RED)), mouseX, mouseY);
            return true;
        }
        if (isOverKey(mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, List.of(Component.translatable("gui.actualgenerators.depot.show_as"),
                    Component.translatable("gui.actualgenerators.depot.show_as.hint").withStyle(ChatFormatting.GRAY),
                    Component.translatable(choosing ? "gui.actualgenerators.depot.show_as.close" : "gui.actualgenerators.depot.show_as.open")
                            .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        }
        Cell cell = cellAt(mouseX, mouseY);
        if (cell == null || !carried().isEmpty()) {
            return false;
        }
        if (choosing) {
            List<Component> lines = new ArrayList<>(Chrome.cycleTooltip(Component.translatable("gui.actualgenerators.depot.show_as"),
                    window.list().waysToShow(cell), cell.form(), form -> window.list().wayToShow(cell, form)));
            for (DepotList.Left left : window.list().notShown(cell)) {
                lines.add(Component.translatable("gui.actualgenerators.depot.show_as.left", Numbers.grouped(left.count()), left.of().getHoverName())
                        .withStyle(ChatFormatting.GOLD));
            }
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
            return true;
        }
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), cell.stack()));
        lines.add(Component.translatable("gui.actualgenerators.depot.count", Numbers.grouped(cell.count())).withStyle(ChatFormatting.GRAY));
        ItemStack odd = window.list().oddBeside(cell);
        if (!odd.isEmpty()) {
            lines.add(Component.translatable("gui.actualgenerators.depot.odd", Numbers.grouped(odd.getCount()), odd.getHoverName()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("gui.actualgenerators.depot.odd.hint").withStyle(ChatFormatting.GRAY));
        }
        graphics.renderTooltip(font, lines, cell.stack().getTooltipImage(), cell.stack(), mouseX, mouseY);
        return true;
    }

    // ------------------------------------------------------------------ input

    /** @return whether the click was for the list or its box */
    boolean click(double mouseX, double mouseY, int button) {
        if (!isThere()) {
            return false;
        }
        if (isOverKey(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                choosing = !choosing;
                first = 0;
                Chrome.click(Minecraft.getInstance());
            }
            return true;
        }
        boolean over = Chrome.isOver(mouseX, mouseY, left(), top(), typedIn());
        if (over && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            search.setValue("");
        }
        search.setFocused(over);
        screen.setFocused(over ? search : null);
        if (over) {
            search.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        if (indexAt(mouseX, mouseY) < 0 || button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            return false;
        }
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (!carried().isEmpty()) {
            press.accept(right ? DepotMenu.BUTTON_PUT_ONE : DepotMenu.BUTTON_PUT);
            return true;
        }
        if (choosing) {
            // A cell is a button that is turned, and the window has those.
            return false;
        }
        Cell cell = cellAt(mouseX, mouseY);
        if (cell != null) {
            press.accept(DepotList.takeButton(cell, Screen.hasShiftDown() ? Take.INTO_INVENTORY : right ? Take.HALF : Take.STACK));
        }
        return true;
    }

    boolean scroll(double mouseX, double mouseY, double by) {
        if (isThere() && (indexAt(mouseX, mouseY) >= 0 || Chrome.isOver(mouseX, mouseY, left(), top(), DepotMenu.SCROLL))) {
            first = Math.clamp(first - (int) Math.signum(by), 0, lastFirst(cells()));
            return true;
        }
        return false;
    }

    /** While somebody types in the search every key is its own, the inventory key included; Escape still closes. */
    boolean key(int key, int scanCode, int modifiers) {
        if (!isThere() || !search.isFocused() || key == GLFW.GLFW_KEY_ESCAPE) {
            return false;
        }
        search.keyPressed(key, scanCode, modifiers);
        return true;
    }
}
