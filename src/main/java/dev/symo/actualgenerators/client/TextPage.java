package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.TextPick;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Many lines to type in: the game's own box on the window's ground, with the mouse of a {@link TextBox}. Its scrollbar is
 * the window's, drawn like every other: {@link #scrolled}, {@link #last} and {@link #scrollTo} are in pixels.
 */
final class TextPage extends MultiLineEditBox implements HeldMouse.Text {
    private static final int LINE = 9;
    /** How long a mouse held over or under the page waits for the next line. */
    private static final int STEP_MILLIS = 60;

    private final Font font;
    private final TextPick pick = new TextPick();
    private boolean held;
    private double pointerX;
    private double pointerY;
    private long steppedAt;

    TextPage(Font font, int x, int y, int width, int height, Component placeholder, Component message) {
        super(font, x, y, width, height, placeholder, message);
        this.font = font;
    }

    int scrolled() {
        return (int) scrollAmount();
    }

    int last() {
        return getMaxScrollAmount();
    }

    void scrollTo(int amount) {
        setScrollAmount(amount);
    }

    /** Where in the text the given place is. The game finds the line; the cursor goes there and is set again by {@link #choose}. */
    private TextPick.Spot spotAt(double mouseX, double mouseY) {
        double x = mouseX - getX() - innerPadding();
        double y = Math.clamp(mouseY - getY(), 0, getHeight() - 1.0) - innerPadding() + scrollAmount();
        textField.setSelecting(true);
        textField.seekCursorToPoint(x, y);
        int letter = textField.cursor();
        String text = textField.value();
        if (letter < text.length() && text.charAt(letter) != '\n') {
            textField.seekCursorToPoint(x + font.width(text.substring(letter, letter + 1)) / 2.0, y);
        }
        return new TextPick.Spot(textField.cursor(), letter);
    }

    private void choose(int anchor, int cursor) {
        textField.setSelecting(false);
        textField.seekCursor(Whence.ABSOLUTE, anchor);
        textField.setSelecting(true);
        textField.seekCursor(Whence.ABSOLUTE, cursor);
        textField.setSelecting(Screen.hasShiftDown());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !withinContentAreaPoint(mouseX, mouseY)) {
            return false;
        }
        if (button == 0) {
            double sight = scrollAmount();
            int anchor = textField.selectCursor;
            TextPick.Choice choice = pick.press(textField.value(), spotAt(mouseX, mouseY), Screen.hasShiftDown() ? anchor : -1, Util.getMillis());
            choose(choice.anchor(), choice.cursor());
            setScrollAmount(sight);
            held = true;
            pointerX = mouseX;
            pointerY = mouseY;
        }
        return true;
    }

    @Override
    public boolean isHeld() {
        return held;
    }

    @Override
    public void pull(double mouseX, double mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
        double sight = scrollAmount();
        int anchor = textField.selectCursor;
        int cursor = textField.cursor();
        TextPick.Choice choice = pick.pull(textField.value(), spotAt(mouseX, mouseY));
        choose(choice == null ? anchor : choice.anchor(), choice == null ? cursor : choice.cursor());
        setScrollAmount(sight);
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

    /** Held over or under the page, it runs on that way. */
    private void runOn() {
        long now = Util.getMillis();
        int step = pointerY < getY() ? -LINE : pointerY >= getY() + getHeight() ? LINE : 0;
        if (held && step != 0 && now - steppedAt >= STEP_MILLIS) {
            steppedAt = now;
            setScrollAmount(scrollAmount() + step);
            pull(pointerX, pointerY);
        }
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        runOn();
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }

    /** The window draws the ground. */
    @Override
    protected void renderBackground(GuiGraphics graphics) {
    }

    @Override
    protected void renderDecorations(GuiGraphics graphics) {
    }

    /** The game's own bar would take clicks beside the page. */
    @Override
    protected boolean scrollbarVisible() {
        return false;
    }
}
