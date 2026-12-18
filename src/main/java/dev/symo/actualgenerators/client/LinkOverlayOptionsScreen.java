package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * What the held tool draws: four switches, saved to the client config as they are flipped.
 * Opened by crouching and using the tool. Vanilla widgets: it is a settings page, not a machine.
 */
public class LinkOverlayOptionsScreen extends Screen {
    /** The switches' values, in {@link DialogText#OVERLAY_SWITCHES}' order. */
    private static final List<ModConfigSpec.BooleanValue> VALUES = List.of(ClientConfig.OVERLAY_PADS,
            ClientConfig.OVERLAY_LINES, ClientConfig.OVERLAY_REACH, ClientConfig.OVERLAY_THROUGH_WALLS);

    public LinkOverlayOptionsScreen() {
        super(DialogText.overlayTitle().fit(text -> 0));
    }

    @Override
    protected void init() {
        // Where the switches stand and what they are called is DialogText's, where a test measures it.
        for (int index = 0; index < VALUES.size(); index++) {
            ModConfigSpec.BooleanValue value = VALUES.get(index);
            MachineLayout.Box box = DialogText.overlaySwitch(index);
            addRenderableWidget(CycleButton.onOffBuilder(ClientConfig.get(value))
                    .create(left() + box.x(), top() + box.y(), box.width(), box.height(), DialogText.overlayCaption(index),
                            (button, on) -> ClientConfig.set(value, on)));
        }
        MachineLayout.Box done = DialogText.OVERLAY_DONE;
        addRenderableWidget(Button.builder(DialogText.overlayDone().fit(font::width), button -> onClose())
                .bounds(left() + done.x(), top() + done.y(), done.width(), done.height())
                .build());
    }

    private int left() {
        return (width - DialogText.OVERLAY_WIDTH) / 2;
    }

    private int top() {
        return height / 2 - 78;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Chrome.drawLine(graphics, font, left(), top(), DialogText.overlayTitle());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
