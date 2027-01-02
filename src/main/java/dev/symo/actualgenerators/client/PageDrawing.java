package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.Layers;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Wheel;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.Calculator.Act;
import dev.symo.actualgenerators.recipe.CalculatorPage;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Draws a {@link RecipePage} and a {@link CalculatorPage} with the machine window's own pieces:
 * its slot, its gauge, its arrow, its buttons. It names no class of the recipe viewer, which
 * hands it a place to draw on and the mouse, and puts the items and fluids in itself.
 *
 * <p>Cost: a page is some twenty sprites and lines a frame, laid out only after a press; the
 * calculator's picture is one draw call ({@link BoxPicture}).
 */
public final class PageDrawing {
    private static final ResourceLocation BLACK_HOLE = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "textures/gui/black_hole.png");

    private PageDrawing() {
    }

    // ------------------------------------------------------------------ a recipe's page

    /** Everything on the page but the ingredients themselves. */
    public static void draw(GuiGraphics graphics, RecipePage page, double mouseX, double mouseY) {
        Paint.together(graphics, () -> drawChrome(graphics, page, mouseX, mouseY));
        // A texture is on the screen at once and what is painted together only when all of it is there, so the page's ground would lie over this.
        if (page.hole() != null) {
            graphics.blit(BLACK_HOLE, page.hole().x() + 1, page.hole().y() + 1, 0, 0, 16, 16, 16, 16);
        }
        if (page.tool() != null) {
            graphics.renderItem(new ItemStack(page.tool().block()), page.tool().icon().x(), page.tool().icon().y());
        }
    }

    private static void drawChrome(GuiGraphics graphics, RecipePage page, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        Paint.glass(graphics, 0, 0, page.width(), page.height(), WindowColours.EDGE_HOVERED);
        for (RecipePage.Cell cell : page.cells()) {
            if (cell.fluid()) {
                MachineLayout.Box frame = cell.frame();
                Paint.well(graphics, frame.x(), frame.y(), frame.width(), frame.height());
            } else {
                Chrome.slotFrame(graphics, cell.x(), cell.y());
            }
        }
        if (page.hole() != null) {
            Chrome.slotFrame(graphics, page.hole().x() + 1, page.hole().y() + 1);
        }
        long lasts = Math.max(1, page.arrowTicks()) * 50L;
        Chrome.progress(graphics, 0, 0, page.arrow(), (double) (Util.getMillis() % lasts) / lasts, true);
        if (page.energy() != null) {
            MachineLayout.Box bar = page.energy().grow(-1);
            Paint.energy(graphics, bar.x(), bar.y(), bar.width(), bar.height(), 1, true);
        }
        if (page.strip() != null) {
            RecipePage.Strip strip = page.strip();
            MachineLayout.Box line = strip.divider();
            graphics.fill(line.x(), line.y(), line.x() + line.width(), line.y() + line.height(), WindowColours.PANEL_LINE);
            for (RecipePage.Step step : strip.steps()) {
                button(graphics, step.box(), Chrome.STEPPER, mouseX, mouseY);
                Chrome.icon(graphics, 0, 0, step.box(), step.picture(), Chrome.STEPPER);
            }
        }
        for (PadWindowText.Line line : page.text()) {
            Chrome.drawLine(graphics, font, 0, 0, line);
        }
    }

    /** What the page says where the mouse is, or nothing. */
    public static List<Component> tooltip(RecipePage page, double mouseX, double mouseY) {
        if (page.energy() != null && page.total() != null && Chrome.isOver(mouseX, mouseY, 0, 0, page.energy())) {
            return List.of(page.total());
        }
        if (page.tool() != null && Chrome.isOver(mouseX, mouseY, 0, 0, page.tool().icon())) {
            return List.of(page.tool().block().getName(), page.tool().need().copy().withStyle(ChatFormatting.GRAY));
        }
        if (page.hole() != null && Chrome.isOver(mouseX, mouseY, 0, 0, page.hole())) {
            return List.of(ChemicalRecipe.blackHole(), ChemicalRecipe.blackHoleHint().withStyle(ChatFormatting.GRAY));
        }
        return stripStep(page, mouseX, mouseY) == 0 ? List.of() : List.of(CalculatorPage.stepHint());
    }

    /** Which way a click here steps the page's box: one up, one down, or nought for no button. */
    public static int stripStep(RecipePage page, double mouseX, double mouseY) {
        if (page.strip() != null) {
            for (RecipePage.Step step : page.strip().steps()) {
                if (Chrome.isOver(mouseX, mouseY, 0, 0, step.box())) {
                    return step.by();
                }
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ the calculator

    /** What stands under the ingredients: the picture, the buttons, the slots and the lines. */
    public static void draw(GuiGraphics graphics, Calculator calculator, double mouseX, double mouseY) {
        CalculatorPage page = calculator.page();
        Font font = Minecraft.getInstance().font;
        MachineLayout.Box picture = page.picture();
        graphics.fill(picture.x(), picture.y(), picture.x() + picture.width(), picture.y() + picture.height(), WindowColours.WELL);
        BoxPicture.draw(graphics, calculator, picture);
        for (CalculatorPage.Button button : page.buttons()) {
            int fill = button.act() == Act.TAB ? button.lit() ? Chrome.ACCENT : Chrome.OFF
                    : button.act() == Act.RATE ? Chrome.ON : Chrome.STEPPER;
            button(graphics, button.box(), fill, mouseX, mouseY);
            Chrome.icon(graphics, 0, 0, button.box(), button.picture(), fill);
            if (button.line() != null) {
                Chrome.drawLine(graphics, font, 0, 0, button.line());
            }
        }
        for (CalculatorPage.Icon icon : page.icons()) {
            graphics.renderItem(icon.stack(), icon.box().x(), icon.box().y());
        }
        for (CalculatorPage.Slot slot : page.slots()) {
            Chrome.slotFrame(graphics, slot.frame().x() + 1, slot.frame().y() + 1);
        }
        for (PadWindowText.Line line : page.lines()) {
            Chrome.drawLine(graphics, font, 0, 0, line);
        }
    }

    /** What stands over them: the numbers at the slots. */
    public static void drawCounts(GuiGraphics graphics, CalculatorPage page) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, Layers.ON_ITEM);
        for (CalculatorPage.Slot slot : page.slots()) {
            Chrome.drawLine(graphics, Minecraft.getInstance().font, 0, 0, slot.label());
        }
        graphics.pose().popPose();
    }

    public static List<Component> tooltip(Calculator calculator, double mouseX, double mouseY) {
        for (CalculatorPage.Icon icon : calculator.page().icons()) {
            if (Chrome.isOver(mouseX, mouseY, 0, 0, icon.box())) {
                return List.of(icon.stack().getHoverName());
            }
        }
        CalculatorPage.Button button = buttonAt(calculator, mouseX, mouseY);
        if (button == null) {
            return List.of();
        }
        return CalculatorPage.hints(calculator, button);
    }

    private static CalculatorPage.@Nullable Button buttonAt(Calculator calculator, double mouseX, double mouseY) {
        for (CalculatorPage.Button button : calculator.page().buttons()) {
            if (Chrome.isOver(mouseX, mouseY, 0, 0, button.box())) {
                return button;
            }
        }
        return null;
    }

    /**
     * A click on the calculator: whether there is a button under it, and what it does unless this
     * is only the asking. The Goal button opens a window of its own and comes back.
     */
    public static boolean click(Calculator calculator, double mouseX, double mouseY, boolean big, boolean asking) {
        CalculatorPage.Button button = buttonAt(calculator, mouseX, mouseY);
        if (button == null || button.act() == Act.TAB && button.lit()) {
            return false;
        }
        if (!asking) {
            clicked();
            if (button.act() == Act.RATE) {
                Minecraft minecraft = Minecraft.getInstance();
                minecraft.setScreen(new RateScreen(minecraft.screen, calculator));
            } else {
                calculator.press(button.act(), button.index(), button.by() * (big ? CalculatorPage.BIG_STEP : 1));
            }
        }
        return true;
    }

    /** Whether a click on a page's number is the bigger step, as in a window of ours. */
    public static boolean isBigStep(boolean right) {
        return TurnedButtons.isBigStep(right);
    }

    /** How far the wheel was turned over a page, as in a window of ours. */
    public static double notches(double sideways, double by) {
        return TurnedButtons.notches(sideways, by);
    }

    /** A click on a recipe page's strip, for the controller the page is reckoned with. */
    public static boolean click(RecipePage page, Calculator calculator, double mouseX, double mouseY, boolean big, boolean asking) {
        int step = stripStep(page, mouseX, mouseY);
        if (step == 0) {
            return false;
        }
        if (!asking) {
            clicked();
            calculator.stepFor(page.strip().choice(), step * (big ? CalculatorPage.BIG_STEP : 1));
        }
        return true;
    }

    /** The wheel over the calculator: whether it is over a number, which keeps it from turning JEI's page though there may be nothing left to step. */
    public static boolean scroll(Wheel wheel, Calculator calculator, double mouseX, double mouseY, double by) {
        for (CalculatorPage.Count count : calculator.page().counts()) {
            if (Turn.at(List.of(count.turn()), mouseX, mouseY) != null) {
                int step = wheel.scroll(count.turn().by(TurnedButtons.stepSize(false)), by, Util.getMillis());
                if (step != Turn.NOTHING) {
                    clicked();
                    calculator.press(count.act(), count.index(), step);
                }
                return true;
            }
        }
        return false;
    }

    /** The wheel over the size on a recipe page's strip. */
    public static boolean scroll(Wheel wheel, RecipePage page, Calculator calculator, double mouseX, double mouseY, double by) {
        if (page.strip() == null || Turn.at(List.of(page.strip().turn()), mouseX, mouseY) == null) {
            return false;
        }
        int step = wheel.scroll(page.strip().turn().by(TurnedButtons.stepSize(false)), by, Util.getMillis());
        if (step != Turn.NOTHING) {
            clicked();
            calculator.stepFor(page.strip().choice(), step);
        }
        return true;
    }

    // ------------------------------------------------------------------ shared

    private static void button(GuiGraphics graphics, MachineLayout.Box box, int fill, double mouseX, double mouseY) {
        Chrome.box(graphics, 0, 0, box, Chrome.BUTTON_EDGE, fill, (int) Math.floor(mouseX), (int) Math.floor(mouseY));
    }
    private static void clicked() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
