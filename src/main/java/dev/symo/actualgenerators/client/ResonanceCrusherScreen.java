package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/** The crusher's window: a controller's, and a bar that says why a first run is slow and what it was good for. */
public class ResonanceCrusherScreen extends MultiblockScreen<ResonanceCrusherMenu> {

    public ResonanceCrusherScreen(ResonanceCrusherMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** A first run that takes four times as long for a single ore looks broken otherwise. */
    @Override
    protected List<Component> progressTooltip() {
        List<Component> lines = new ArrayList<>(super.progressTooltip());
        Component tuning = menu.whatTuningDoes();
        if (tuning != null) {
            lines.add(tuning.copy().withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
