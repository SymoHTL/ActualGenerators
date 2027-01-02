package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.storage.CraftingGrid;
import dev.symo.actualgenerators.storage.CraftingGrid.Look;
import dev.symo.actualgenerators.storage.CraftingGrid.State;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The Depot's list and, beside it, the crafting grid: a click with an item marks a cell and a drag marks several, a right
 * click clears. What a cell misses stands in it in red.
 */
public class CraftingAddOnScreen extends AddOnScreen<CraftingAddOnMenu> implements ShowsItems {
    private static final int MISSING_GROUND = WindowColours.at(WindowColours.WRONG, 0x60);
    private static final int ASIDE = WindowColours.at(WindowColours.PANEL, 0x90);

    private final DepotListView list = new DepotListView(this, menu, mouse, this::press, false);
    /** The button that is held since it went down on a cell, and the cell it was on last; -1 for none. */
    private int held = -1;
    private int heldOver = -1;

    public CraftingAddOnScreen(CraftingAddOnMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(list.searchBox(font));
        list.show(true);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderGrounds(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.glass(graphics, leftPos, topPos, CraftingAddOnMenu.GLASS, accent);
        for (int cell = 0; cell < CraftingGrid.CELLS; cell++) {
            frame(graphics, CraftingAddOnMenu.cell(cell));
        }
        frame(graphics, CraftingAddOnMenu.RESULT);
        for (int place = 0; place < menu.toPickFrom(); place++) {
            frame(graphics, CraftingAddOnMenu.resultBox(place));
        }
        MachineLayout.Box way = CraftingAddOnMenu.WAY;
        Icons.Icon arrow = Icons.DOWN;
        for (int row = 0; row < 2; row++) {
            Chrome.glyph(graphics, arrow, leftPos + way.x() + (way.width() - arrow.width()) / 2, topPos + way.y() + row * (arrow.height() + 2) + 1,
                    menu.look().state() == State.READY ? WindowColours.GOES : WindowColours.INK_UNLIT);
        }
        Chrome.box(graphics, leftPos, topPos, CraftingAddOnMenu.SOURCE, Chrome.BUTTON_EDGE, WindowColours.KEY, mouseX, mouseY);
        Chrome.box(graphics, leftPos, topPos, CraftingAddOnMenu.TARGET, Chrome.BUTTON_EDGE, WindowColours.KEY, mouseX, mouseY);
        if (menu.canClear()) {
            Chrome.box(graphics, leftPos, topPos, CraftingAddOnMenu.CLEAR, Chrome.BUTTON_EDGE, WindowColours.KEY, mouseX, mouseY);
        }
    }

    private void frame(GuiGraphics graphics, MachineLayout.Box box) {
        Chrome.slotFrame(graphics, leftPos + box.x() + 1, topPos + box.y() + 1);
    }

    @Override
    protected void renderPictures(GuiGraphics graphics, int mouseX, int mouseY) {
        list.draw(graphics, font, mouseX, mouseY);
        Look look = menu.look();
        for (int cell = 0; cell < CraftingGrid.CELLS; cell++) {
            MachineLayout.Box box = CraftingAddOnMenu.cell(cell);
            int missing = look.missing().get(cell);
            picture(graphics, box, look.shown().get(cell), missing > 0);
            if (missing > 1) {
                count(graphics, missing, box, WindowColours.TEXT_BAD);
            }
            light(graphics, box, mouseX, mouseY);
        }
        ItemStack result = look.result();
        picture(graphics, CraftingAddOnMenu.RESULT, result, false);
        if (!result.isEmpty() && look.state() != State.READY) {
            Chrome.fade(graphics, leftPos, topPos, inside(CraftingAddOnMenu.RESULT), ASIDE);
        }
        if (result.getCount() > 1) {
            count(graphics, result.getCount(), CraftingAddOnMenu.RESULT, WindowColours.INK_WHITE);
        }
        light(graphics, CraftingAddOnMenu.RESULT, mouseX, mouseY);
        for (int place = 0; place < menu.toPickFrom(); place++) {
            MachineLayout.Box box = CraftingAddOnMenu.resultBox(place);
            picture(graphics, box, look.results().get(place), false);
            if (place == look.picked()) {
                Paint.ring(graphics, leftPos + box.x(), topPos + box.y(), box.width(), box.height(), accent);
            }
            light(graphics, box, mouseX, mouseY);
        }
    }

    private static MachineLayout.Box inside(MachineLayout.Box box) {
        return new MachineLayout.Box(box.name(), box.x() + 1, box.y() + 1, 16, 16);
    }

    /** What a cell shows, on red where it is missing. */
    private void picture(GuiGraphics graphics, MachineLayout.Box box, ItemStack stack, boolean isMissing) {
        int x = leftPos + box.x() + 1;
        int y = topPos + box.y() + 1;
        if (isMissing) {
            Paint.fill(graphics, x, y, 16, 16, MISSING_GROUND);
        }
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(font, stack, x, y, "");
        }
        if (isMissing) {
            Chrome.fade(graphics, leftPos, topPos, inside(box), MISSING_GROUND);
            Paint.ring(graphics, x - 1, y - 1, 18, 18, WindowColours.WRONG);
        }
    }

    private void count(GuiGraphics graphics, int count, MachineLayout.Box box, int ink) {
        Chrome.drawCount(graphics, Numbers.compact(count), leftPos + box.x() + 1, topPos + box.y() + 1, ink);
    }

    private void light(GuiGraphics graphics, MachineLayout.Box box, int mouseX, int mouseY) {
        if (over(mouseX, mouseY, box)) {
            StoreScreen.lightUp(graphics, leftPos + box.x() + 1, topPos + box.y() + 1);
        }
    }

    // ------------------------------------------------------------------ what is under the mouse

    private int cellAt(double mouseX, double mouseY) {
        for (int cell = 0; cell < CraftingGrid.CELLS; cell++) {
            if (over(mouseX, mouseY, CraftingAddOnMenu.cell(cell))) {
                return cell;
            }
        }
        return -1;
    }

    private int resultAt(double mouseX, double mouseY) {
        for (int place = 0; place < menu.toPickFrom(); place++) {
            if (over(mouseX, mouseY, CraftingAddOnMenu.resultBox(place))) {
                return place;
            }
        }
        return -1;
    }

    /** What is shown there beside the list: in a cell, the result, or another one to pick. */
    private ItemStack shownAt(double mouseX, double mouseY) {
        int cell = cellAt(mouseX, mouseY);
        int place = resultAt(mouseX, mouseY);
        return cell >= 0 ? menu.look().shown().get(cell) : over(mouseX, mouseY, CraftingAddOnMenu.RESULT) ? menu.look().result()
                : place >= 0 ? menu.look().results().get(place) : ItemStack.EMPTY;
    }

    @Override
    public @Nullable ItemStack itemAt(double mouseX, double mouseY) {
        ItemStack shown = shownAt(mouseX, mouseY);
        return shown.isEmpty() ? list.itemAt(mouseX, mouseY) : shown;
    }

    @Override
    public Rect2i areaAt(double mouseX, double mouseY) {
        int cell = cellAt(mouseX, mouseY);
        int place = resultAt(mouseX, mouseY);
        MachineLayout.Box box = cell >= 0 ? CraftingAddOnMenu.cell(cell) : place >= 0 ? CraftingAddOnMenu.resultBox(place) : CraftingAddOnMenu.RESULT;
        return shownAt(mouseX, mouseY).isEmpty() ? list.areaAt(mouseX, mouseY) : new Rect2i(leftPos + box.x() + 1, topPos + box.y() + 1, 16, 16);
    }

    private static Component says(String key, ChatFormatting colour, Object... with) {
        return Component.translatable("gui.actualgenerators.crafting_add_on." + key, with).withStyle(colour);
    }

    @Override
    protected boolean renderOwnTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (list.tooltip(graphics, font, mouseX, mouseY)) {
            return true;
        }
        Look look = menu.look();
        List<Component> lines = new ArrayList<>();
        ItemStack shown = menu.getCarried().isEmpty() ? shownAt(mouseX, mouseY) : ItemStack.EMPTY;
        int cell = cellAt(mouseX, mouseY);
        if (!shown.isEmpty()) {
            lines.addAll(getTooltipFromItem(minecraft, shown));
            if (cell >= 0) {
                if (look.missing().get(cell) > 0) {
                    lines.add(says("missing", ChatFormatting.RED, Numbers.grouped(look.missing().get(cell))));
                }
                if (menu.takesOthers(cell)) {
                    lines.add(says("others", ChatFormatting.GRAY));
                }
                lines.add(says("cell.clear", ChatFormatting.GRAY));
            } else if (resultAt(mouseX, mouseY) >= 0) {
                lines.add(says("pick", ChatFormatting.GRAY));
            } else if (look.state() == State.READY) {
                lines.add(says("craft", ChatFormatting.GRAY));
                lines.add(says("craft.stack", ChatFormatting.GRAY));
            } else {
                lines.add(menu.statusLine().forms().getFirst().apply(Component.empty()).copy().withStyle(ChatFormatting.RED));
                lines.add(menu.statusHint().copy().withStyle(ChatFormatting.GRAY));
            }
            graphics.renderTooltip(font, lines, shown.getTooltipImage(), shown, mouseX, mouseY);
            return true;
        }
        if (cell >= 0 && menu.getCarried().isEmpty()) {
            lines.add(says("cell", ChatFormatting.WHITE));
            lines.add(says("cell.hint", ChatFormatting.GRAY));
        } else if (over(mouseX, mouseY, CraftingAddOnMenu.SOURCE)) {
            lines.addAll(Chrome.cycleTooltip(says("source", ChatFormatting.WHITE), List.of(true, false), look.depotFirst(), CraftingAddOnMenu::source));
        } else if (over(mouseX, mouseY, CraftingAddOnMenu.TARGET)) {
            lines.addAll(Chrome.cycleTooltip(says("target", ChatFormatting.WHITE), List.of(true, false), look.intoInventory(), CraftingAddOnMenu::target));
        } else if (menu.canClear() && over(mouseX, mouseY, CraftingAddOnMenu.CLEAR)) {
            lines.add(says("clear", ChatFormatting.WHITE));
            lines.add(says("clear.hint", ChatFormatting.GRAY));
        } else if (over(mouseX, mouseY, CraftingAddOnMenu.STATUS)) {
            lines.add(menu.statusLine().forms().getFirst().apply(Component.empty()));
            lines.add(menu.statusHint().copy().withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) {
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
        }
        return !lines.isEmpty();
    }

    // ------------------------------------------------------------------ input

    /** What the held button does to the cell the mouse is over now: marks it with what the cursor holds, or clears it. */
    private void work(int cell) {
        if (cell < 0 || cell == heldOver) {
            return;
        }
        heldOver = cell;
        if (held == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? menu.isMarked(cell) : !menu.getCarried().isEmpty()) {
            press((held == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? CraftingAddOnMenu.BUTTON_CLEAR_CELL : CraftingAddOnMenu.BUTTON_MARK) + cell);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (list.click(mouseX, mouseY, button)) {
            return true;
        }
        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0 && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            held = button;
            heldOver = -1;
            work(cell);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int place = resultAt(mouseX, mouseY);
            int pressed = place >= 0 ? CraftingAddOnMenu.BUTTON_RESULT + place
                    : menu.canClear() && over(mouseX, mouseY, CraftingAddOnMenu.CLEAR) ? CraftingAddOnMenu.BUTTON_CLEAR
                    : over(mouseX, mouseY, CraftingAddOnMenu.RESULT) && menu.look().state() == State.READY
                    ? hasShiftDown() ? CraftingAddOnMenu.BUTTON_CRAFT_A_STACK : CraftingAddOnMenu.BUTTON_CRAFT : -1;
            if (pressed >= 0) {
                press(pressed);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (held >= 0) {
            work(cellAt(mouseX, mouseY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (held >= 0 && button == held) {
            held = -1;
            heldOver = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        return list.scroll(mouseX, mouseY, by);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        return list.key(key, scanCode, modifiers) || super.keyPressed(key, scanCode, modifiers);
    }
}
