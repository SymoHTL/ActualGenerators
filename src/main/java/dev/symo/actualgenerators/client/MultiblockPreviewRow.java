package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The bottom row of a controller's window while no structure stands: the preview switch and the
 * three sizes it shows, stepped with the arrows. One row for every controller, so a screen owns
 * one of these and hands it the frame, the hover and the click.
 *
 * <p>The sizes are the controller's ({@link MultiblockControllerMenu#previewSize}): a step is a
 * menu button, the server clamps and keeps it, and the synced value is what is drawn, so a size
 * sticks through the window closing, the preview being switched off and the structure coming
 * and going. Only the switch is the client's: the hologram is drawn from {@link
 * MultiblockPreview}, which follows the synced size while the window is open.
 *
 * <p>A press that starts a build, and the resize popover coming up, switch the hologram ON: what
 * is in the way is marked red on it, and a player told "3 blocks in the way" with the hologram
 * off had nothing to dig by (Symo, 2026-12-15: "why do i not see the blocks i need to excavate
 * for the autobuild when i press the button?"). Cancel switches it off again only while nothing
 * is in the way: with something there the player leaves the window to dig, and digs by the marks.
 */
final class MultiblockPreviewRow {
    /** The arrows' column inside a stepper: where a click steps rather than reads. */
    private static final int ARROW_COLUMN = 25;

    private static final String[] EYE = {
            ".....####.....",
            "...##....##...",
            "..#...##...#..",
            ".#...####...#.",
            "..#...##...#..",
            "...##....##...",
            ".....####.....",
    };
    private static final String[] UP = {"..#..", ".###.", "#####"};
    private static final String[] DOWN = {"#####", ".###.", "..#.."};

    /** A hammer: what the Build tab does, in eight by eight. */
    private static final String[] HAMMER = {
            "..#####.",
            ".#######",
            "..#####.",
            "...##...",
            "...##...",
            "...##...",
            "...##...",
            "...##...",
    };

    private final MachineScreen<?> screen;
    private final MultiblockControllerMenu<?> menu;
    /** Whether the resize popover is up over a standing structure's window. */
    private boolean resizing;

    MultiblockPreviewRow(MachineScreen<?> screen, MultiblockControllerMenu<?> menu) {
        this.screen = screen;
        this.menu = menu;
    }

    private BlockPos controller() {
        return menu.machine().getBlockPos();
    }

    /**
     * Where a stepper is drawn, hovered and clicked.
     *
     * <p>Three sliders sit where their extent says. One sits in the MIDDLE of the row instead, or
     * two thirds of it would be an empty gap: the Tesla Array's whole shape is one number, and
     * that number is not a width.
     */
    private MachineLayout.Box stepperBox(Extent extent) {
        return MachineLayout.stepper(menu.sliders().length == 1 ? Extent.HEIGHT : extent);
    }

    /** What a stepper is called: its extent's initial, or S for the one number that is the shape. */
    private String stepperLetter(Extent extent) {
        return menu.sliders().length == 1 ? "S" : extent.name().substring(0, 1);
    }

    private MultiblockPreview.Size size() {
        return new MultiblockPreview.Size(menu.previewSize(Extent.WIDTH), menu.previewSize(Extent.HEIGHT),
                menu.previewSize(Extent.DEPTH));
    }

    /**
     * The tab off the right edge: Build while nothing stands, Resize while something does.
     *
     * <p>Drawn whether the preview is on or not: a player who knows the shape should not have to
     * switch the hologram on to press it. It lights while a build or a rebuild is running, and
     * while the resize popover is up.
     */
    void renderBuildTab(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        MachineLayout.Box tab = MachineLayout.BUILD_TAB;
        boolean lit = menu.buildLeft() > 0 || resizing;
        Chrome.box(graphics, left, top, tab, Chrome.BUTTON_EDGE, lit ? Chrome.ACCENT : Chrome.DARK,
                mouseX, mouseY);
        Chrome.glyph(graphics, HAMMER, left + tab.x() + 8, top + tab.y() + 8,
                lit ? Chrome.INK_DARK : Chrome.INK_LIGHT);
    }

    /** @return true if the click was the tab's */
    boolean clickBuildTab(double mouseX, double mouseY, int button) {
        if (button != 0 || !Chrome.isOver(mouseX, mouseY, screen.getGuiLeft(), screen.getGuiTop(), MachineLayout.BUILD_TAB)) {
            return false;
        }
        screen.playClick();
        if (!menu.formed()) {
            if (menu.buildLeft() == 0) {
                // A press that starts a build shows what it lays and, in red, what is in its way.
                MultiblockPreview.show(controller(), size());
            }
            screen.pressButton(MultiblockControllerMenu.BUTTON_BUILD);
        } else if (menu.buildLeft() > 0) {
            // A rebuild on its way: the tab stops it, as Build stops a build.
            screen.pressButton(MultiblockControllerMenu.BUTTON_REBUILD);
        } else {
            resizing = !resizing;
            if (resizing) {
                MultiblockPreview.show(controller(), size());
                screen.pressButton(MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
            } else if (menu.planBlocked() == 0) {
                MultiblockPreview.hide(controller());
            }
        }
        return true;
    }

    /** @return true if the tooltip was drawn */
    boolean renderBuildTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!Chrome.isOver(mouseX, mouseY, screen.getGuiLeft(), screen.getGuiTop(), MachineLayout.BUILD_TAB)) {
            return false;
        }
        List<Component> lines = new java.util.ArrayList<>();
        boolean formed = menu.formed();
        lines.add(Component.translatable(formed ? "gui.actualgenerators.multiblock.resize" : "gui.actualgenerators.multiblock.build"));
        int left = menu.buildLeft();
        lines.add(left > 0
                ? Component.translatable("gui.actualgenerators.multiblock.build.left", left)
                        .withStyle(ChatFormatting.GRAY)
                : Component.translatable(formed ? "gui.actualgenerators.multiblock.resize.hint" : "gui.actualgenerators.multiblock.build.hint")
                        .withStyle(ChatFormatting.GRAY));
        if (menu.buildBlocked() > 0) {
            lines.add(Component.translatable("gui.actualgenerators.multiblock.build.blocked", menu.buildBlocked())
                    .withStyle(ChatFormatting.DARK_RED));
        }
        if (menu.buildRefused() > 0) {
            lines.add(Component.translatable("gui.actualgenerators.multiblock.build.refused", menu.buildRefused())
                    .withStyle(ChatFormatting.DARK_RED));
        }
        graphics.renderTooltip(Minecraft.getInstance().font, lines(lines.toArray(new Component[0])),
                mouseX, mouseY);
        return true;
    }

    /**
     * Drawn with the background: the tab while nothing stands (the overlay draws it once
     * something does), and the eye and the steppers only where the MENU lists their row. A
     * screen may call this in either state; what is drawn is the menu's to say, so the layout
     * check sees every box that is.
     */
    void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.formed()) {
            renderBuildTab(graphics, mouseX, mouseY);
        }
        if (menu.showsPreviewRow()) {
            renderRow(graphics, mouseX, mouseY);
        }
    }

    /** Whether the popover's Rebuild button does anything: a size to change to, and nothing in the way. */
    private boolean canRebuild() {
        return menu.rebuildWanted() && menu.planBlocked() == 0 && menu.planDown() + menu.planUp() > 0;
    }

    /**
     * Over everything else in the window, once something stands: the Resize tab, and while it
     * is open the popover -- the question, what the rebuild would do (or what is in the way, in
     * red, with Rebuild greyed until it is cleared), Rebuild and Cancel, and the row's eye and
     * steppers on their usual spots, so the hologram shows the size being chosen over the
     * structure that stands. Symo's ask, 2026-09-09: "leave the slider in but add a little
     * confirmation dialog".
     */
    void renderOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.formed()) {
            resizing = false;
            return;
        }
        renderBuildTab(graphics, mouseX, mouseY);
        if (!resizing) {
            return;
        }
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        Font font = Minecraft.getInstance().font;
        MachineLayout.Box panel = MultiblockControllerMenu.REBUILD_PANEL;
        Chrome.panel(graphics, left + panel.x(), top + panel.y(), panel.width(), panel.height());
        MachineLayout.Box line = MultiblockControllerMenu.REBUILD_LINE;
        graphics.drawString(font, Component.translatable("gui.actualgenerators.multiblock.rebuild.ask",
                menu.standingLabel(), menu.targetLabel()), left + line.x(), top + line.y() + 1, Chrome.LABEL, true);
        MachineLayout.Box plan = MultiblockControllerMenu.REBUILD_PLAN;
        if (menu.planBlocked() > 0) {
            graphics.drawString(font, Component.translatable("gui.actualgenerators.multiblock.rebuild.blocked", menu.planBlocked()),
                    left + plan.x(), top + plan.y() + 1, 0xFF5555, false);
        } else if (menu.rebuildWanted()) {
            graphics.drawString(font, Component.translatable("gui.actualgenerators.multiblock.rebuild.plan",
                    menu.planDown(), menu.planUp()), left + plan.x(), top + plan.y() + 1, Chrome.INK_LIGHT & 0xFFFFFF, false);
        } else {
            graphics.drawString(font, Component.translatable("gui.actualgenerators.multiblock.rebuild.same"),
                    left + plan.x(), top + plan.y() + 1, Chrome.INK_LIGHT & 0xFFFFFF, false);
        }
        // The plan above says what a rebuild would do or what stops it; the button is there
        // only when a press rebuilds.
        if (canRebuild()) {
            popoverButton(graphics, MultiblockControllerMenu.REBUILD_BUTTON, Chrome.ACCENT,
                    "gui.actualgenerators.multiblock.rebuild", mouseX, mouseY);
        }
        popoverButton(graphics, MultiblockControllerMenu.CANCEL_BUTTON, Chrome.STEPPER,
                "gui.actualgenerators.multiblock.rebuild.cancel", mouseX, mouseY);
        renderRow(graphics, mouseX, mouseY);
    }

    private void popoverButton(GuiGraphics graphics, MachineLayout.Box box, int fill, String key, int mouseX, int mouseY) {
        boolean hovered = Chrome.isOver(mouseX, mouseY, screen.getGuiLeft(), screen.getGuiTop(), box);
        Chrome.box(graphics, screen.getGuiLeft(), screen.getGuiTop(), box,
                hovered ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
        Chrome.centred(graphics, Minecraft.getInstance().font, screen.getGuiLeft(), screen.getGuiTop(), box,
                Component.translatable(key), Chrome.LABEL, true);
    }

    /** The eye and the steppers. */
    private void renderRow(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        Font font = Minecraft.getInstance().font;
        boolean shown = MultiblockPreview.isShown(controller());
        if (shown) {
            // A step comes back from the server a tick later; the hologram follows it from here.
            MultiblockPreview.show(controller(), size());
        }
        MachineLayout.Box button = MachineLayout.PREVIEW_BUTTON;
        Chrome.box(graphics, left, top, button, Chrome.BUTTON_EDGE, shown ? Chrome.ACCENT : Chrome.DARK, mouseX, mouseY);
        Chrome.glyph(graphics, EYE, left + button.x() + 2, top + button.y() + 5, shown ? Chrome.INK_DARK : Chrome.INK_LIGHT);

        for (Extent extent : menu.sliders()) {
            MachineLayout.Box box = stepperBox(extent);
            int x = left + box.x();
            int y = top + box.y();
            Chrome.box(graphics, left, top, box, Chrome.BUTTON_EDGE, Chrome.DARK, -1, -1);
            graphics.drawString(font, stepperLetter(extent), x + 4, y + 5, Chrome.INK_LIGHT & 0xFFFFFF, false);
            graphics.drawString(font, String.valueOf(menu.previewSize(extent)), x + 12, y + 5, Chrome.LABEL, true);
            boolean overUp = MachineScreen.isOver(mouseX, mouseY, x + ARROW_COLUMN - 1, y + 1, 8, 8);
            boolean overDown = MachineScreen.isOver(mouseX, mouseY, x + ARROW_COLUMN - 1, y + 9, 8, 8);
            // An arrow is there only while a step that way changes the size.
            if (menu.canStep(extent, true)) {
                Chrome.glyph(graphics, UP, x + ARROW_COLUMN, y + 4, overUp ? Chrome.SELECTED_EDGE : Chrome.INK_LIGHT);
            }
            if (menu.canStep(extent, false)) {
                Chrome.glyph(graphics, DOWN, x + ARROW_COLUMN, y + 11, overDown ? Chrome.SELECTED_EDGE : Chrome.INK_LIGHT);
            }
        }
    }

    /** @return true if something was drawn, or if the popover has the window and nothing under it may explain itself */
    boolean renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (renderBuildTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        if (menu.formed() && !resizing) {
            return false;
        }
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        Font font = Minecraft.getInstance().font;
        if (Chrome.isOver(mouseX, mouseY, left, top, MachineLayout.PREVIEW_BUTTON)) {
            graphics.renderTooltip(font, lines(
                    Component.translatable("gui.actualgenerators.multiblock.preview"),
                    Component.translatable("gui.actualgenerators.multiblock.preview.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        for (Extent extent : menu.sliders()) {
            if (Chrome.isOver(mouseX, mouseY, left, top, stepperBox(extent))) {
                graphics.renderTooltip(font, lines(
                        Component.translatable("gui.actualgenerators.multiblock." + extent.name().toLowerCase(Locale.ROOT),
                                menu.previewSize(extent), menu.sliderMin(extent), menu.sliderMax(extent)),
                        Component.translatable("gui.actualgenerators.multiblock.stepper.hint",
                                menu.sizeStep(extent), 4 * menu.sizeStep(extent)).withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return true;
            }
        }
        if (resizing && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.REBUILD_BUTTON)) {
            graphics.renderTooltip(font, lines(
                    Component.translatable("gui.actualgenerators.multiblock.rebuild.hint").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return true;
        }
        return resizing;
    }

    /** @return true if the click was the row's, or the popover's, which takes every click while it is up */
    boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        if (resizing) {
            if (button == 0 && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.REBUILD_BUTTON)) {
                if (canRebuild()) {
                    screen.playClick();
                    screen.pressButton(MultiblockControllerMenu.BUTTON_REBUILD);
                    resizing = false;
                }
                return true;
            }
            if (button == 0 && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.CANCEL_BUTTON)) {
                screen.playClick();
                resizing = false;
                if (menu.planBlocked() == 0) {
                    MultiblockPreview.hide(controller());
                }
                return true;
            }
            if (clickRow(mouseX, mouseY, button) || clickBuildTab(mouseX, mouseY, button)) {
                return true;
            }
            // The popover has the window: a click anywhere else reaches nothing under it.
            return true;
        }
        if (clickBuildTab(mouseX, mouseY, button)) {
            return true;
        }
        return !menu.formed() && clickRow(mouseX, mouseY, button);
    }

    /** The eye and the steppers' arrows. A step while the popover is up asks for the plan again. */
    private boolean clickRow(double mouseX, double mouseY, int button) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        if (button == 0 && Chrome.isOver(mouseX, mouseY, left, top, MachineLayout.PREVIEW_BUTTON)) {
            if (MultiblockPreview.isShown(controller())) {
                MultiblockPreview.hide(controller());
            } else {
                MultiblockPreview.show(controller(), size());
            }
            screen.playClick();
            return true;
        }
        for (Extent extent : menu.sliders()) {
            MachineLayout.Box box = stepperBox(extent);
            int x = left + box.x() + ARROW_COLUMN - 1;
            int y = top + box.y();
            boolean up = MachineScreen.isOver(mouseX, mouseY, x, y + 1, 8, 8);
            boolean down = MachineScreen.isOver(mouseX, mouseY, x, y + 9, 8, 8);
            if (up || down) {
                if (!menu.canStep(extent, up)) {
                    return true;
                }
                int step = (button == 1 || Screen.hasShiftDown() ? 4 : 1) * menu.sizeStep(extent);
                screen.pressButton(MultiblockControllerMenu.previewButton(extent, up ? step : -step));
                if (resizing) {
                    screen.pressButton(MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                }
                return true;
            }
        }
        return false;
    }

    private static List<FormattedCharSequence> lines(Component... lines) {
        return Arrays.stream(lines).map(Component::getVisualOrderText).toList();
    }
}
