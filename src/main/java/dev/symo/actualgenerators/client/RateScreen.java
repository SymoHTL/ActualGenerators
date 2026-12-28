package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.recipe.Calculator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.OptionalLong;

/**
 * The calculator's Goal: a rate is typed the way every number of ours is ({@link AmountExpression}),
 * Enter or the button sets the smallest box that reaches it, Esc or the header's key leaves; either way the
 * recipe page it was opened from comes back. A text it cannot take stays, red, with what fits under it.
 */
public class RateScreen extends DialogScreen {
    private final @Nullable Screen back;
    private final Calculator calculator;
    private @Nullable EditBox field;
    private boolean refused;

    public RateScreen(@Nullable Screen back, Calculator calculator) {
        super(DialogText.rate(DialogText.rateUnit(calculator.rateKind())), ItemStack.EMPTY);
        this.back = back;
        this.calculator = calculator;
    }

    @Override
    protected void init() {
        super.init();
        MachineLayout.Box box = DialogText.RATE_FIELD;
        field = new EditBox(font, left + box.x() + 4, top + box.y() + 5, box.width() - 8, box.height() - 8, getTitle());
        Chrome.dressTextBox(field);
        field.setMaxLength(32);
        field.setValue(Numbers.unmarked(Math.round(calculator.rate())));
        field.setCursorPosition(field.getValue().length());
        field.setHighlightPos(0);
        field.setResponder(text -> refuse(false));
        addRenderableWidget(field);
        addKey(() -> DialogText.rateKeys().getFirst(), this::find);
        setInitialFocus(field);
    }

    private void refuse(boolean refuses) {
        refused = refuses;
        field.setTextColor(refuses ? Chrome.TYPED_BAD : Chrome.TYPED);
    }

    private void find() {
        OptionalLong rate = DialogText.goal(field.getValue(), calculator.rateKind());
        if (rate.isEmpty()) {
            refuse(true);
            return;
        }
        calculator.reach(rate.getAsLong());
        onClose();
    }

    @Override
    protected void renderInside(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.typingGround(graphics, left, top, DialogText.RATE_FIELD);
    }

    @Override
    protected void renderOver(GuiGraphics graphics, int mouseX, int mouseY) {
        if (refused) {
            Chrome.sayWhatFits(graphics, font, field, DialogText.RATE_FITS);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && getFocused() == field) {
            find();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }
}
