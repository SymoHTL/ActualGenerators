package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The window of the four machines that work in a box of the world: the chassis, faded pictures in
 * the empty slots, and the tab under the side panel with the box's numbers and the eye that draws
 * it in the world.
 */
public class AreaMachineScreen<M extends AreaMachineMenu<?>> extends MachineScreen<M> {
    /** By the mode's place in the machine's list. */
    private static final int[] MODE_COLOURS = {WindowColours.KEY, WindowColours.WAY_IN, WindowColours.ON, WindowColours.WAY_OUT};

    /** The eye that shows the box in the world: the client's own. */
    private static final int PRESS_EYE = -11;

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
        return MODE_COLOURS[menu.mode() % MODE_COLOURS.length];
    }

    @Override
    protected void renderMachineExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        if (AreaPreview.isShown(machine())) {
            // The box in the world follows the numbers while the window is open.
            AreaPreview.show(machine(), menu.area().around(machine()));
        }
        Chrome.bayTab(graphics, leftPos, topPos, MachineLayout.AREA_TAB, Icons.AREA, isAreaOpen(), menu.accent(),
                Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB));
    }

    @Override
    protected void renderSlotHints(GuiGraphics graphics) {
        super.renderSlotHints(graphics);
        for (Slot slot : menu.slots) {
            AreaMachineMenu.Hint hint = slot.isActive() && !slot.hasItem() ? menu.hint(slot) : null;
            if (hint != null) {
                Chrome.slotHint(graphics, leftPos + slot.x, topPos + slot.y, hint.picture());
            }
        }
    }

    @Override
    protected void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isAreaOpen()) {
            return;
        }
        MachineLayout.Box panel = AreaMachineMenu.AREA_PANEL;
        Paint.together(graphics, () -> {
            Chrome.panel(graphics, leftPos + panel.x(), topPos + panel.y(), panel.width(), panel.height());
            Chrome.iconButton(graphics, leftPos, topPos, AreaMachineMenu.AREA_EYE_BUTTON,
                    AreaPreview.isShown(machine()) ? menu.accent() : WindowColours.KEY, menu.icon(AreaMachineMenu.AREA_EYE_BUTTON),
                    mouseX, mouseY);
            for (int index = 0; index < WorkArea.NUMBERS; index++) {
                Chrome.stepper(graphics, leftPos, topPos, AreaMachineMenu.stepperBox(index), menu.canStep(index, false), menu.canStep(index, true),
                        mouseX, mouseY);
            }
            for (PadWindowText.Line line : menu.areaLines()) {
                Chrome.drawLine(graphics, font, leftPos, topPos, line);
            }
        });
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected boolean renderCustomTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB)) {
            Chrome.tooltip(graphics, font, List.of(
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
            Chrome.tooltip(graphics, font, List.of(menu.hint(hoveredSlot).text()), mouseX, mouseY);
            return true;
        }
        return super.renderCustomTooltips(graphics, mouseX, mouseY);
    }

    private void renderAreaTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.AREA_EYE_BUTTON)) {
            Chrome.tooltip(graphics, font, List.of(
                    Component.translatable("gui.actualgenerators.area.show"),
                    grey(AreaPreview.isShown(machine()) ? "gui.actualgenerators.area.shown" : "gui.actualgenerators.area.hidden")),
                    mouseX, mouseY);
            return;
        }
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, AreaMachineMenu.stepperBox(index))) {
                Chrome.tooltip(graphics, font, List.of(
                        Component.translatable("gui.actualgenerators.multiblock.stepper.hint", Numbers.grouped(1), Numbers.grouped(AreaMachineMenu.BIG_STEP))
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
    protected List<Component> progressTooltip() {
        List<Component> lines = new ArrayList<>(super.progressTooltip());
        if (menu instanceof BlockShifterMenu shifter) {
            if (shifter.isLearning()) {
                lines.add(Component.translatable("gui.actualgenerators.block_shifter.learning")
                        .withStyle(ChatFormatting.YELLOW));
            } else if (shifter.batch() > 0) {
                lines.add(Component.translatable(Counted.key("gui.actualgenerators.block_shifter.batch", shifter.batch()),
                        Numbers.grouped(shifter.batch())).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.block_shifter.kinds", shifter.kindsKnown()),
                    Numbers.grouped(shifter.kindsKnown())).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @Override
    protected List<Component> tankTooltip() {
        List<Component> lines = new ArrayList<>(super.tankTooltip());
        if (menu instanceof ArcPylonMenu pylon && pylon.points() > 0) {
            lines.add(Component.translatable(Counted.key("gui.actualgenerators.arc_pylon.drink", pylon.points()),
                    formatNumber(pylon.points())).withStyle(ChatFormatting.GREEN));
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
    protected boolean closeInner() {
        boolean open = isAreaOpen();
        AreaPreview.setOpen(machine(), false);
        return open || super.closeInner();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.AREA_TAB)) {
            AreaPreview.setOpen(machine(), !isAreaOpen());
            playClick();
            return true;
        }
        if (isOverArea(mouseX, mouseY)) {
            if (!clickTurn(mouseX, mouseY, button)) {
                areaClicked(mouseX, mouseY, button == 1 || Screen.hasShiftDown());
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Of what the open popover covers, its own eye and its numbers alone. */
    @Override
    public @Nullable Turn turnAt(double mouseX, double mouseY) {
        if (!isOverArea(mouseX, mouseY)) {
            return super.turnAt(mouseX, mouseY);
        }
        List<Turn> turns = menu.areaTurns();
        turns.add(Turn.eitherWay(AreaMachineMenu.AREA_EYE_BUTTON, PRESS_EYE, AreaPreview.isShown(machine())));
        return Turn.at(turns, mouseX - leftPos, mouseY - topPos);
    }

    @Override
    public void pressTurn(int id) {
        if (id != PRESS_EYE) {
            super.pressTurn(id);
            return;
        }
        if (AreaPreview.isShown(machine())) {
            AreaPreview.hide(machine());
        } else {
            AreaPreview.show(machine(), menu.area().around(machine()));
        }
        playClick();
    }

    private void areaClicked(double mouseX, double mouseY, boolean big) {
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            for (boolean up : new boolean[]{true, false}) {
                if (menu.canStep(index, up)
                        && Chrome.isOver(mouseX, mouseY, leftPos, topPos, MachineLayout.stepHalf(AreaMachineMenu.stepperBox(index), up))) {
                    pressButton(AreaMachineMenu.areaButton(index, up, big));
                    return;
                }
            }
        }
    }
}
