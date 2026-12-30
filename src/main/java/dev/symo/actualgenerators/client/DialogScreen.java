package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.Turn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * A small window with nothing behind it on the server, in the look of the others: its name in a header, its keys under
 * it. The keys are widgets of the game, so Tab and Enter reach them and the narrator reads them. What they say and
 * where they stand is {@link DialogText}'s.
 */
abstract class DialogScreen extends Screen implements TurnedButtons.Window {
    private final DialogText.Dialog dialog;
    private final ItemStack picture;
    private final HeldMouse mouse = new HeldMouse();
    protected int left;
    protected int top;

    /** @param picture what the window belongs to, drawn at the header's start; empty for one that leads back to another */
    protected DialogScreen(DialogText.Dialog dialog, ItemStack picture) {
        super(dialog.title());
        this.dialog = dialog;
        this.picture = picture;
    }

    @Override
    protected void init() {
        left = (width - dialog.width()) / 2;
        top = (height - dialog.height()) / 2;
    }

    /** @param key asked again every frame, so that a switch shows what it is now */
    protected final void addKey(Supplier<DialogText.Key> key, Runnable press) {
        addRenderableWidget(new KeyWidget(key, press));
    }

    /** What is drawn on the window under its widgets. */
    protected void renderInside(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /** What is drawn over them. */
    protected void renderOver(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    private boolean isOverBack(double mouseX, double mouseY) {
        return picture.isEmpty() && Chrome.isOver(mouseX, mouseY, left, top, dialog.firstPlace());
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderOver(graphics, mouseX, mouseY);
        if (isOverBack(mouseX, mouseY)) {
            Chrome.tooltip(graphics, font, WayBack.tooltip(), mouseX, mouseY);
        }
        for (var child : children()) {
            if (child instanceof KeyWidget key && key.isHovered() && key.key.get().hint() != null) {
                Chrome.tooltip(graphics, font, List.of(key.key.get().hint()), mouseX, mouseY);
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        Chrome.window(graphics, left, top, dialog.width(), dialog.height(), MachineLayout.HEADER_HEIGHT, Accents.PADS);
        Chrome.drawTitle(graphics, font, left, top, dialog.titleLine());
        MachineLayout.Box place = dialog.firstPlace();
        if (picture.isEmpty()) {
            WayBack.draw(graphics, left, top, place, mouseX, mouseY);
        } else {
            graphics.renderItem(picture, left + place.x(), top + place.y());
        }
        renderInside(graphics, mouseX, mouseY);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        TypedText.keep(this, () -> super.resize(minecraft, width, height));
    }

    /** The key that opens the inventory shuts it, as in every window. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        boolean typing = getFocused() instanceof EditBox box && box.canConsumeInput();
        if (!typing && minecraft != null && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scanCode))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isOverBack(mouseX, mouseY)) {
            Chrome.click(minecraft);
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return mouse.drag(getFocused(), mouseX, mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener next) {
        if (HeldMouse.isNew(this, next)) {
            super.setFocused(next);
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (mouse.release(getFocused(), button)) {
            setDragging(false);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** The switches among the keys. A click on one is the game's own, as on every key. */
    private final TurnedButtons turned = new TurnedButtons(this);

    @Override
    public @Nullable Turn turnAt(double mouseX, double mouseY) {
        for (int at = 0; at < children().size(); at++) {
            if (children().get(at) instanceof KeyWidget widget && widget.isMouseOver(mouseX, mouseY)) {
                DialogText.Key key = widget.key.get();
                return key.lit() == null ? null : Turn.toggle(key.box(), at, key.lit());
            }
        }
        return null;
    }

    @Override
    public void pressTurn(int id) {
        if (children().get(id) instanceof KeyWidget widget) {
            Chrome.click(minecraft);
            widget.onPress();
        }
    }

    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return turned.scroll(mouseX, mouseY, TurnedButtons.notches(scrollX, scrollY)) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class KeyWidget extends AbstractButton {
        private final Supplier<DialogText.Key> key;
        private final @Nullable Runnable press;

        private KeyWidget(Supplier<DialogText.Key> key, Runnable press) {
            super(left + key.get().box().x(), top + key.get().box().y(), key.get().box().width(), key.get().box().height(), Component.empty());
            this.key = key;
            this.press = press;
        }

        @Override
        public void onPress() {
            press.run();
        }

        /** What the narrator reads: the words on it as they are now. */
        @Override
        public Component getMessage() {
            MutableComponent words = Component.empty();
            for (PadWindowText.Line line : key.get().words()) {
                words.append(line.fit(font::width)).append(" ");
            }
            return words;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            DialogText.Key now = key.get();
            Chrome.box(graphics, left, top, now.box(), now.look(), mouseX, mouseY);
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                Paint.ring(graphics, getX(), getY(), getWidth(), getHeight(), Chrome.SELECTED_EDGE);
            }
            for (PadWindowText.Line line : now.words()) {
                Chrome.drawLine(graphics, DialogScreen.this.font, left, top, line);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}
