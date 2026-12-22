package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.Calculator.Act;
import dev.symo.actualgenerators.recipe.CalculatorPage;
import dev.symo.actualgenerators.recipe.RecipePage;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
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
    private static final int GAUGE_U = 208;
    private static final int ENERGY_U = 176;
    private static final int GAUGE_V = 16;
    private static final int GAUGE_WIDTH = 18;
    private static final int GAUGE_HEIGHT = 55;
    private static final int ARROW_U = 176;
    private static final int TRACK_U = 200;
    private static final int DIVIDER = 0xFF9A9A9A;
    private static final int PICTURE = 0xFF2B2F36;
    /** Over an item in a slot, where the game writes a count. */
    private static final float OVER_ITEMS = 200.0F;
    /** What a press with shift, or the right button, steps by. */
    private static final int BIG_STEP = 8;

    private PageDrawing() {
    }

    // ------------------------------------------------------------------ a recipe's page

    /** Everything on the page but the ingredients themselves. */
    public static void draw(GuiGraphics graphics, RecipePage page, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        for (RecipePage.Cell cell : page.cells()) {
            if (cell.fluid()) {
                graphics.blit(Chrome.SHEET, cell.frame().x(), cell.frame().y(), GAUGE_U, GAUGE_V, GAUGE_WIDTH, GAUGE_HEIGHT);
            } else {
                Chrome.slotFrame(graphics, cell.x(), cell.y());
            }
        }
        MachineLayout.Box arrow = page.arrow();
        graphics.blit(Chrome.SHEET, arrow.x(), arrow.y(), TRACK_U, 0, arrow.width(), arrow.height());
        long lasts = Math.max(1, page.arrowTicks()) * 50L;
        int filled = (int) (arrow.width() * (Util.getMillis() % lasts) / lasts);
        if (filled > 0) {
            graphics.blit(Chrome.SHEET, arrow.x(), arrow.y(), ARROW_U, 0, filled, arrow.height());
        }
        if (page.energy() != null) {
            energy(graphics, page.energy());
        }
        if (page.tool() != null) {
            graphics.renderFakeItem(new ItemStack(page.tool().block()), page.tool().icon().x(), page.tool().icon().y());
        }
        if (page.strip() != null) {
            RecipePage.Strip strip = page.strip();
            MachineLayout.Box line = strip.divider();
            graphics.fill(line.x(), line.y(), line.x() + line.width(), line.y() + line.height(), DIVIDER);
            if (strip.down()) {
                button(graphics, strip.minus(), Chrome.STEPPER, mouseX, mouseY);
            }
            if (strip.up()) {
                button(graphics, strip.plus(), Chrome.STEPPER, mouseX, mouseY);
            }
        }
        for (PadWindowText.Line line : page.text()) {
            Chrome.drawLine(graphics, font, 0, 0, line);
        }
    }

    /** The bar of the machine's window, full: a frame one pixel larger all round, cut to the page's width. */
    private static void energy(GuiGraphics graphics, MachineLayout.Box box) {
        graphics.fill(box.x(), box.y(), box.x() + box.width(), box.y() + box.height(), Chrome.BUTTON_EDGE);
        graphics.blit(Chrome.SHEET, box.x() + 1, box.y() + 1, ENERGY_U, GAUGE_V, box.width() - 2, box.height() - 2);
    }

    /** What the page says where the mouse is, or nothing. */
    public static List<Component> tooltip(RecipePage page, double mouseX, double mouseY) {
        if (page.energy() != null && page.total() != null && Chrome.isOver(mouseX, mouseY, 0, 0, page.energy())) {
            return List.of(page.total());
        }
        if (page.tool() != null && Chrome.isOver(mouseX, mouseY, 0, 0, page.tool().icon())) {
            return List.of(page.tool().block().getName());
        }
        return stripStep(page, mouseX, mouseY) == 0 ? List.of() : List.of(stepHint());
    }

    /** Which way a click here steps the page's box: one up, one down, or nought for no button. */
    public static int stripStep(RecipePage page, double mouseX, double mouseY) {
        RecipePage.Strip strip = page.strip();
        if (strip == null) {
            return 0;
        }
        return strip.down() && Chrome.isOver(mouseX, mouseY, 0, 0, strip.minus()) ? -1
                : strip.up() && Chrome.isOver(mouseX, mouseY, 0, 0, strip.plus()) ? 1 : 0;
    }

    // ------------------------------------------------------------------ the calculator

    /** What stands under the ingredients: the picture, the buttons, the slots and the lines. */
    public static void draw(GuiGraphics graphics, Calculator calculator, double mouseX, double mouseY) {
        CalculatorPage page = calculator.page();
        Font font = Minecraft.getInstance().font;
        MachineLayout.Box picture = page.picture();
        graphics.fill(picture.x(), picture.y(), picture.x() + picture.width(), picture.y() + picture.height(), PICTURE);
        BoxPicture.draw(graphics, calculator, picture);
        for (CalculatorPage.Button button : page.buttons()) {
            int fill = button.act() == Act.TAB ? button.lit() ? Chrome.ACCENT : Chrome.OFF
                    : button.act() == Act.RATE ? Chrome.ON : Chrome.STEPPER;
            button(graphics, button.box(), fill, mouseX, mouseY);
            Chrome.drawLine(graphics, font, 0, 0, button.line());
        }
        for (CalculatorPage.Icon icon : page.icons()) {
            graphics.renderFakeItem(icon.stack(), icon.box().x(), icon.box().y());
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
        graphics.pose().translate(0.0F, 0.0F, OVER_ITEMS);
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
        return switch (button.act()) {
            case SIZE, UPGRADE -> List.of(stepHint());
            case RATE -> calculator.boxesWanted() > 1
                    ? List.of(Component.translatable("jei.actualgenerators.calculator.boxes.hint"),
                            Component.translatable("jei.actualgenerators.calculator.set.hint").withStyle(ChatFormatting.DARK_GRAY))
                    : List.of(Component.translatable("jei.actualgenerators.calculator.set.hint"));
            case TAB, COIL, CHOICE -> List.of();
        };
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
                calculator.press(button.act(), button.index(), button.by() * (big ? BIG_STEP : 1));
            }
        }
        return true;
    }

    /** A click on a recipe page's strip, for the controller the page is reckoned with. */
    public static boolean click(RecipePage page, Calculator calculator, double mouseX, double mouseY, boolean big, boolean asking) {
        int step = stripStep(page, mouseX, mouseY);
        if (step == 0) {
            return false;
        }
        if (!asking) {
            clicked();
            calculator.stepFor(page.strip().choice(), step * (big ? BIG_STEP : 1));
        }
        return true;
    }

    // ------------------------------------------------------------------ shared

    private static void button(GuiGraphics graphics, MachineLayout.Box box, int fill, double mouseX, double mouseY) {
        Chrome.box(graphics, 0, 0, box, Chrome.BUTTON_EDGE, fill, (int) Math.floor(mouseX), (int) Math.floor(mouseY));
    }

    private static Component stepHint() {
        return Component.translatable("jei.actualgenerators.step.hint").withStyle(ChatFormatting.GRAY);
    }

    private static void clicked() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
