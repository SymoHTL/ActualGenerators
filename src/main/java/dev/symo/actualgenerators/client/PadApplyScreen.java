package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.network.ApplyPadConfigPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The config card's one question, asked when it is used on a pad: this pad, or this pad and every
 * neighbour with a pad on the same face, neighbour to neighbour, never diagonally. Vanilla widgets:
 * it is a question, not a machine.
 */
public class PadApplyScreen extends Screen {
    private final BlockPos pos;
    private final Direction face;

    public PadApplyScreen(BlockPos pos, Direction face) {
        super(DialogText.applyTitle().fit(text -> 0));
        this.pos = pos;
        this.face = face;
    }

    @Override
    protected void init() {
        // Where the buttons stand and what they say is DialogText's, where a test measures it.
        addRenderableWidget(at(Button.builder(DialogText.applyThis().fit(font::width), button -> send(false)),
                DialogText.APPLY_THIS));
        addRenderableWidget(at(Button.builder(DialogText.applyFlood().fit(font::width), button -> send(true)),
                DialogText.APPLY_FLOOD));
        addRenderableWidget(at(Button.builder(DialogText.applyCancel().fit(font::width), button -> onClose()),
                DialogText.APPLY_CANCEL));
    }

    private Button at(Button.Builder button, MachineLayout.Box box) {
        return button.bounds(left() + box.x(), top() + box.y(), box.width(), box.height()).build();
    }

    private int left() {
        return (width - DialogText.APPLY_WIDTH) / 2;
    }

    private int top() {
        return height / 2 - 50;
    }

    private void send(boolean flood) {
        PacketDistributor.sendToServer(new ApplyPadConfigPayload(pos, face, flood));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Chrome.drawLine(graphics, font, left(), top(), DialogText.applyTitle());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
