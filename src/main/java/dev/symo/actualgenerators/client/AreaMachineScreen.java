package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The window of the four machines that work in a box of the world: the chassis, faded pictures in
 * the empty slots, and the tab under the side panel with the box's numbers and the eye that draws
 * it in the world.
 */
public class AreaMachineScreen<M extends AreaMachineMenu<?>> extends MachineScreen<M> {
    /** Four corners round a machine. */
    private static final String[] AREA_GLYPH = {
            "##...##",
            "#.....#",
            ".......",
            "...#...",
            ".......",
            "#.....#",
            "##...##"};
    private static final String[] UP = {
            "..#..",
            ".###.",
            "#####"};
    private static final String[] DOWN = {
            "#####",
            ".###.",
            "..#.."};
    /** By the mode's place in the machine's list. */
    private static final int[] MODE_COLOURS = {0xFF8B8B8B, 0xFF6FA8DC, 0xFF50A050};
    private static final int FADE = 0x30FFFFFF;

    public AreaMachineScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private BlockPos machine() {
        return menu.machine().getBlockPos();
    }

    private boolean isAreaOpen() {
        return AreaPreview.isOpen(machine());
    }

    private boolean isOverArea(double mouseX, double mouseY) {
        return isAreaOpen() && Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.AREA_PANEL);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected int modeColour() {
        return MODE_COLOURS[menu.mode()];
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        if (AreaPreview.isShown(machine())) {
            // The box in the world follows the numbers while the window is open.
            AreaPreview.show(machine(), menu.area().around(machine()));
        }
        Chrome.bayTab(graphics, leftPos, topPos, MachineLayout.AREA_TAB, AREA_GLYPH, isAreaOpen() ? Chrome.ACCENT : 0,
                Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB));
        for (Slot slot : menu.slots) {
            AreaMachineMenu.Hint hint = slot.isActive() && !slot.hasItem() ? menu.hint(slot) : null;
            if (hint != null) {
                graphics.renderFakeItem(hint.picture(), leftPos + slot.x, topPos + slot.y);
                graphics.fill(RenderType.guiGhostRecipeOverlay(), leftPos + slot.x, topPos + slot.y,
                        leftPos + slot.x + 16, topPos + slot.y + 16, FADE);
            }
        }
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isAreaOpen()) {
            return;
        }
        MachineLayout.Box panel = AreaMachineMenu.AREA_PANEL;
        Chrome.panel(graphics, leftPos + panel.x(), topPos + panel.y(), panel.width(), panel.height());
        Chrome.iconButton(graphics, leftPos, topPos, AreaMachineMenu.AREA_EYE_BUTTON,
                AreaPreview.isShown(machine()) ? Chrome.ACCENT : 0xFF8B8B8B, menu.icon(AreaMachineMenu.AREA_EYE_BUTTON),
                mouseX, mouseY);
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            Chrome.box(graphics, leftPos, topPos, AreaMachineMenu.stepperBox(index), Chrome.BUTTON_EDGE, Chrome.DARK, -1, -1);
            renderArrow(graphics, index, true, mouseX, mouseY);
            renderArrow(graphics, index, false, mouseX, mouseY);
        }
        for (PadWindowText.Line line : menu.areaLines()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, line);
        }
    }

    /** Drawn only while a press would move the number. */
    private void renderArrow(GuiGraphics graphics, int index, boolean up, int mouseX, int mouseY) {
        if (menu.canStep(index, up)) {
            MachineLayout.Box box = AreaMachineMenu.arrowBox(index, up);
            Chrome.glyph(graphics, up ? UP : DOWN, leftPos + box.x() + 1, topPos + box.y() + (up ? 3 : 2),
                    Chrome.isOver(mouseX, mouseY, leftPos, topPos, box) ? Chrome.SELECTED_EDGE : Chrome.INK_LIGHT);
        }
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.area", AreaMachineMenu.lengths(menu.area())),
                    grey("gui.actualgenerators.area.hint")), mouseX, mouseY);
            return true;
        }
        if (isOverArea(mouseX, mouseY)) {
            // Whatever lies under the popover keeps quiet.
            renderAreaTooltip(graphics, mouseX, mouseY);
            return true;
        }
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem()
                && menu.hint(hoveredSlot) != null) {
            graphics.renderTooltip(font, font.split(menu.hint(hoveredSlot).text(), 180), mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    private void renderAreaTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.AREA_EYE_BUTTON)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.actualgenerators.area.show"),
                    grey(AreaPreview.isShown(machine()) ? "gui.actualgenerators.area.shown" : "gui.actualgenerators.area.hidden")),
                    mouseX, mouseY);
            return;
        }
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.stepperBox(index))) {
                graphics.renderComponentTooltip(font, List.of(
                        Component.translatable("gui.actualgenerators.multiblock.stepper.hint", 1, AreaMachineMenu.BIG_STEP)
                                .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                return;
            }
        }
    }

    private static Component grey(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    @Override
    protected List<Component> modeTooltipLines() {
        return Chrome.cycleTooltip(Component.translatable("gui.actualgenerators.area.mode"),
                IntStream.range(0, menu.modeChoices()).boxed().toList(), menu.mode(), menu::modeName);
    }

    @Override
    protected List<FormattedCharSequence> progressTooltip() {
        List<FormattedCharSequence> lines = new ArrayList<>(super.progressTooltip());
        if (menu instanceof BlockShifterMenu shifter) {
            if (shifter.isLearning()) {
                lines.add(Component.translatable("gui.actualgenerators.block_shifter.learning")
                        .withStyle(ChatFormatting.YELLOW).getVisualOrderText());
            }
            if (shifter.batch() > 0) {
                lines.add(Component.translatable(Counted.key("gui.actualgenerators.block_shifter.batch", shifter.batch()),
                        shifter.batch()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.block_shifter.kinds", shifter.kindsKnown()),
                    shifter.kindsKnown()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        return lines;
    }

    @Override
    protected List<FormattedCharSequence> tankTooltip() {
        List<FormattedCharSequence> lines = new ArrayList<>(super.tankTooltip());
        if (menu instanceof ArcPylonMenu pylon && pylon.points() > 0) {
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.arc_pylon.drink", pylon.points()),
                    formatNumber(pylon.points())).withStyle(ChatFormatting.GREEN).getVisualOrderText());
        }
        return lines;
    }

    // ------------------------------------------------------------------ input

    /** A slot under the open popover is neither lit nor clicked nor named. */
    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return !isOverArea(mouseX, mouseY) && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        return !Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB)
                && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB)) {
            AreaPreview.setOpen(machine(), !isAreaOpen());
            playClick();
            return true;
        }
        if (isOverArea(mouseX, mouseY)) {
            areaClicked(mouseX, mouseY, button == 1 || Screen.hasShiftDown());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void areaClicked(double mouseX, double mouseY, boolean big) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.AREA_EYE_BUTTON)) {
            if (AreaPreview.isShown(machine())) {
                AreaPreview.hide(machine());
            } else {
                AreaPreview.show(machine(), menu.area().around(machine()));
            }
            playClick();
            return;
        }
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            for (boolean up : new boolean[]{true, false}) {
                if (menu.canStep(index, up)
                        && Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.arrowBox(index, up))) {
                    pressButton(AreaMachineMenu.areaButton(index, up, big));
                    return;
                }
            }
        }
    }
}
