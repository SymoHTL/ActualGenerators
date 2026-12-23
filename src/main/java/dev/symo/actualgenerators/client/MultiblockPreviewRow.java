package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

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
    private static final int ARROW_COLUMN = MultiblockControllerMenu.STEPPER_ARROWS;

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

    /** Ticks a shopping list is good for. */
    private static final int NEEDS_KEPT = 20;

    private final MachineScreen<?> screen;
    private final MultiblockControllerMenu<?> menu;
    /**
     * Whether this window has asked for the plan since it opened: a popover that was up when
     * the window was last closed comes up again, over a plan worked out now.
     */
    private boolean planAsked;
    /**
     * What the size still takes, kept while the list is shown: the walk is as long as the box
     * (about fifty thousand positions for the largest array), so it is made anew when the size
     * changes and once a second, never per frame.
     */
    private List<MultiblockControllerBlockEntity.Need> needs = List.of();
    private MultiblockControllerBlockEntity.@Nullable Filling filling;
    private @Nullable MultiblockPreview.Size needsFor;
    private long needsUntil;

    MultiblockPreviewRow(MachineScreen<?> screen, MultiblockControllerMenu<?> menu) {
        this.screen = screen;
        this.menu = menu;
    }

    private BlockPos controller() {
        return menu.machine().getBlockPos();
    }

    /** Whether the resize popover is up over a standing structure's window: {@link MultiblockPreview} keeps it. */
    private boolean resizing() {
        return MultiblockPreview.isResizing(controller());
    }

    private void resizing(boolean up) {
        MultiblockPreview.setResizing(controller(), up);
    }

    /** Where a stepper is drawn, hovered and clicked: the menu's box for it. */
    private MachineLayout.Box stepperBox(Extent extent) {
        return menu.stepperBox(extent);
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
        boolean lit = menu.buildLeft() > 0 || resizing();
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
            resizing(!resizing());
            if (resizing()) {
                planAsked = true;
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
                ? Component.translatable("gui.actualgenerators.multiblock.build.left", Numbers.grouped(left))
                        .withStyle(ChatFormatting.GRAY)
                : Component.translatable(formed ? "gui.actualgenerators.multiblock.resize.hint" : "gui.actualgenerators.multiblock.build.hint")
                        .withStyle(ChatFormatting.GRAY));
        if (menu.buildBlocked() > 0) {
            lines.add(Component.translatable("gui.actualgenerators.multiblock.build.blocked", Numbers.grouped(menu.buildBlocked()))
                    .withStyle(ChatFormatting.DARK_RED));
        }
        if (menu.buildRefused() > 0) {
            lines.add(Component.translatable("gui.actualgenerators.multiblock.build.refused", Numbers.grouped(menu.buildRefused()))
                    .withStyle(ChatFormatting.DARK_RED));
        }
        if (!formed || menu.rebuildWanted()) {
            lines.addAll(needLines());
        }
        graphics.renderTooltip(Minecraft.getInstance().font, lines(lines.toArray(new Component[0])),
                mouseX, mouseY);
        return true;
    }

    /** The shopping list for the size on the steppers, over a walk no older than a second. */
    private List<Component> needLines() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return List.of();
        }
        long now = minecraft.level.getGameTime();
        MultiblockPreview.Size size = size();
        if (!size.equals(needsFor) || now >= needsUntil || now < needsUntil - NEEDS_KEPT) {
            needs = menu.machine().needs(size.width(), size.height(), size.depth());
            filling = menu.machine().filling(size.width(), size.height(), size.depth());
            needsFor = size;
            needsUntil = now + NEEDS_KEPT;
        }
        List<Component> lines = new java.util.ArrayList<>(MultiblockControllerMenu.needLines(needs, minecraft.player));
        lines.addAll(MultiblockControllerMenu.fillingLines(filling, minecraft.player));
        return lines;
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

    /** Whether the popover's Rebuild button does anything: the menu says. */
    private boolean canRebuild() {
        return menu.canRebuild();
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
            resizing(false);
            return;
        }
        renderBuildTab(graphics, mouseX, mouseY);
        if (!resizing()) {
            return;
        }
        if (!planAsked) {
            // Up since the window was last open: the plan the popover shows is asked for again,
            // without the click a press makes.
            planAsked = true;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
            }
        }
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        Font font = Minecraft.getInstance().font;
        MachineLayout.Box panel = MultiblockControllerMenu.REBUILD_PANEL;
        Chrome.panel(graphics, left + panel.x(), top + panel.y(), panel.width(), panel.height());
        // The plan says what a rebuild would do or what stops it; the Rebuild button is there
        // only when a press rebuilds. The boxes first, then every word of the popover, which
        // the menu wrote, its buttons' included.
        if (canRebuild()) {
            popoverButton(graphics, MultiblockControllerMenu.REBUILD_BUTTON, Chrome.ACCENT, mouseX, mouseY);
        }
        popoverButton(graphics, MultiblockControllerMenu.CANCEL_BUTTON, Chrome.STEPPER, mouseX, mouseY);
        for (PadWindowText.Line line : menu.popoverLines()) {
            Chrome.drawLine(graphics, font, left, top, line);
        }
        renderRow(graphics, mouseX, mouseY);
    }

    private void popoverButton(GuiGraphics graphics, MachineLayout.Box box, int fill, int mouseX, int mouseY) {
        boolean hovered = Chrome.isOver(mouseX, mouseY, screen.getGuiLeft(), screen.getGuiTop(), box);
        Chrome.box(graphics, screen.getGuiLeft(), screen.getGuiTop(), box,
                hovered ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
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
        Chrome.iconButton(graphics, left, top, button, shown ? Chrome.ACCENT : Chrome.DARK, menu.icon(button), mouseX, mouseY);

        for (Extent extent : menu.sliders()) {
            MachineLayout.Box box = stepperBox(extent);
            int x = left + box.x();
            int y = top + box.y();
            Chrome.box(graphics, left, top, box, Chrome.BUTTON_EDGE, Chrome.DARK, -1, -1);
            for (PadWindowText.Line line : menu.stepperLines(extent)) {
                Chrome.drawLine(graphics, font, left, top, line);
            }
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
        if (menu.formed() && !resizing()) {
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
                                Numbers.grouped(menu.previewSize(extent)), Numbers.grouped(menu.sliderMin(extent)), Numbers.grouped(menu.sliderMax(extent))),
                        Component.translatable("gui.actualgenerators.multiblock.stepper.hint",
                                Numbers.grouped(menu.sizeStep(extent)), Numbers.grouped(4 * menu.sizeStep(extent))).withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return true;
            }
        }
        if (resizing() && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.REBUILD_BUTTON)) {
            List<Component> said = new java.util.ArrayList<>();
            said.add(Component.translatable("gui.actualgenerators.multiblock.rebuild.hint").withStyle(ChatFormatting.GRAY));
            if (canRebuild()) {
                said.addAll(needLines());
            }
            graphics.renderTooltip(font, lines(said.toArray(new Component[0])), mouseX, mouseY);
            return true;
        }
        return resizing();
    }

    /** @return true if the click was the row's, or the popover's, which takes every click while it is up */
    boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        if (resizing()) {
            if (button == 0 && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.REBUILD_BUTTON)) {
                if (canRebuild()) {
                    screen.playClick();
                    screen.pressButton(MultiblockControllerMenu.BUTTON_REBUILD);
                    resizing(false);
                }
                return true;
            }
            if (button == 0 && Chrome.isOver(mouseX, mouseY, left, top, MultiblockControllerMenu.CANCEL_BUTTON)) {
                screen.playClick();
                resizing(false);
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
                if (resizing()) {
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
