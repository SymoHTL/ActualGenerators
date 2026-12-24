package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.recipe.Calculator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.OptionalLong;

/**
 * The calculator's Goal: a rate is typed the way every number of ours is ({@link AmountExpression}),
 * Enter or the button sets the smallest box that reaches it, Esc leaves; either way the recipe
 * page it was opened from comes back.
 */
public class RateScreen extends Screen {
    private static final int INK = 0xFFFFFF;
    private static final int WRONG = 0xFF5050;

    private final @Nullable Screen back;
    private final Calculator calculator;
    private final String unit;
    private @Nullable EditBox field;

    public RateScreen(@Nullable Screen back, Calculator calculator) {
        super(DialogText.rateTitle(unit(calculator)).fit(text -> 0));
        this.back = back;
        this.calculator = calculator;
        this.unit = unit(calculator);
    }

    private static String unit(Calculator calculator) {
        return calculator.rateKind() == TransferKind.ENERGY ? "energy" : calculator.rateKind() == TransferKind.FLUID ? "fluid" : "items";
    }

    @Override
    protected void init() {
        // Where the pieces stand and what they say is DialogText's, where a test measures it.
        MachineLayout.Box box = DialogText.RATE_FIELD;
        EditBox made = new EditBox(font, left() + box.x(), top() + box.y(), box.width(), box.height(), getTitle());
        made.setMaxLength(32);
        made.setValue(field == null ? Numbers.unmarked(Math.round(calculator.rate())) : field.getValue());
        made.setCursorPosition(made.getValue().length());
        made.setHighlightPos(0);
        made.setResponder(text -> made.setTextColor(INK));
        field = addRenderableWidget(made);
        addRenderableWidget(at(Button.builder(DialogText.rateFind().fit(font::width), button -> find()), DialogText.RATE_FIND));
        addRenderableWidget(at(Button.builder(DialogText.rateCancel().fit(font::width), button -> onClose()), DialogText.RATE_CANCEL));
        setInitialFocus(made);
    }

    private Button at(Button.Builder button, MachineLayout.Box box) {
        return button.bounds(left() + box.x(), top() + box.y(), box.width(), box.height()).build();
    }

    private int left() {
        return (width - DialogText.RATE_WIDTH) / 2;
    }

    private int top() {
        return (height - DialogText.RATE_HEIGHT) / 2;
    }

    private void find() {
        OptionalLong rate = AmountExpression.parse(field.getValue(), calculator.rateKind());
        if (rate.isEmpty() || rate.getAsLong() <= 0) {
            field.setTextColor(WRONG);
            return;
        }
        calculator.reach(rate.getAsLong());
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            find();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Chrome.drawLine(graphics, font, left(), top(), DialogText.rateTitle(unit));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
