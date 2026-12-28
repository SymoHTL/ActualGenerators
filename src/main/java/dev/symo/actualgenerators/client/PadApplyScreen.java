package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.network.ApplyPadConfigPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The config card's one question, asked when it is used on a pad: this pad, or this pad and every
 * neighbour with a pad on the same face, neighbour to neighbour, never diagonally.
 */
public class PadApplyScreen extends DialogScreen {
    private final BlockPos pos;
    private final Direction face;

    public PadApplyScreen(BlockPos pos, Direction face) {
        super(DialogText.APPLY, ModItems.CONFIG_CARD.toStack());
        this.pos = pos;
        this.face = face;
    }

    @Override
    protected void init() {
        super.init();
        for (int index = 0; index < DialogText.applyKeys().size(); index++) {
            DialogText.Key key = DialogText.applyKeys().get(index);
            int pressed = index;
            addKey(() -> key, () -> press(pressed));
        }
    }

    private void press(int key) {
        if (key == DialogText.APPLY_THIS || key == DialogText.APPLY_FLOOD) {
            PacketDistributor.sendToServer(new ApplyPadConfigPayload(pos, face, key == DialogText.APPLY_FLOOD));
        }
        onClose();
    }
}
