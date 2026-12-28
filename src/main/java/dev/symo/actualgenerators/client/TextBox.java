package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.TextPick;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A line to type in: the game's own, which knows every key, with the mouse added. The game's box only sets its cursor
 * where it is clicked; here a held mouse chooses, and what that means is {@link TextPick}'s. It is dressed as it is made.
 */
final class TextBox extends EditBox implements HeldMouse.Text {
    /** The ground of a box to type in is this much wider than its text, on every side, and as good to click. */
    private static final int GROUND = 3;
    /** How long a mouse held past the box's end waits for the next letter. */
    private static final int STEP_MILLIS = 40;

    private final Font font;
    private final TextPick pick = new TextPick();
    private boolean held;
    private double pointer;
    private long steppedAt;

    /** @param hint what an empty box says; null for one that never stands empty for long */
    TextBox(Font font, int x, int y, int width, int height, Component message, @Nullable Component hint) {
        super(font, x, y, width, height, message);
        this.font = font;
        Chrome.dressTextBox(this, hint);
    }

    /** Where in the text the given place is, counted from its first letter in sight. */
    static TextPick.Spot spot(Font font, String text, double x) {
        int letter = font.plainSubstrByWidth(text, Math.max(0, (int) x)).length();
        if (letter >= text.length()) {
            return new TextPick.Spot(letter, letter);
        }
        int next = letter + Character.charCount(text.codePointAt(letter));
        double middle = (font.width(text.substring(0, letter)) + font.width(text.substring(0, next))) / 2.0;
        return new TextPick.Spot(x < middle ? letter : next, letter);
    }

    private TextPick.Spot spotAt(double mouseX) {
        String sight = font.plainSubstrByWidth(getValue().substring(displayPos), getInnerWidth());
        TextPick.Spot spot = spot(font, sight, mouseX - getX());
        return new TextPick.Spot(displayPos + spot.gap(), displayPos + spot.letter());
    }

    /** The text stands still while it is chosen from: the game would leaf back a whole box at its first letter in sight. */
    private void choose(TextPick.@Nullable Choice choice) {
        if (choice != null) {
            int sight = displayPos;
            setHighlightPos(choice.anchor());
            setCursorPosition(choice.cursor());
            displayPos = Math.min(sight, getValue().length());
        }
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return active && visible && isInside(mouseX, mouseY);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return active && visible && isInside(mouseX, mouseY);
    }

    private boolean isInside(double mouseX, double mouseY) {
        return mouseX >= getX() - GROUND && mouseX < getX() + width + GROUND && mouseY >= getY() - GROUND && mouseY < getY() + height + GROUND;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        held = true;
        pointer = mouseX;
        choose(pick.press(getValue(), spotAt(mouseX), Screen.hasShiftDown() ? highlightPos : -1, Util.getMillis()));
    }

    @Override
    public boolean isHeld() {
        return held;
    }

    @Override
    public void pull(double mouseX, double mouseY) {
        pointer = mouseX;
        choose(pick.pull(getValue(), spotAt(mouseX)));
    }

    @Override
    public void letGo() {
        held = false;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        held &= focused;
    }

    /** Held past an end, it runs on that way. */
    private void runOn() {
        long now = Util.getMillis();
        int step = pointer < getX() ? -1 : pointer >= getX() + getInnerWidth() ? 1 : 0;
        if (!held || step == 0 || now - steppedAt < STEP_MILLIS) {
            return;
        }
        steppedAt = now;
        if (step < 0 ? displayPos > 0 : font.width(getValue().substring(displayPos)) > getInnerWidth()) {
            displayPos += step;
            choose(pick.pull(getValue(), spotAt(pointer)));
        }
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        runOn();
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }
}
