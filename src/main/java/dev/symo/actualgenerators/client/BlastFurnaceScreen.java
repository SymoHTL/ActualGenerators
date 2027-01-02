package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.BlastFurnaceMenu;
import dev.symo.actualgenerators.processing.BlastMode;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** A controller's window with the button that turns a blast furnace from alloys to smelting. */
public class BlastFurnaceScreen<M extends BlastFurnaceMenu<?>> extends MultiblockScreen<M> {
    public BlastFurnaceScreen(M menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected List<Component> modeTooltipLines() {
        return Chrome.cycleTooltip(Component.translatable("gui.actualgenerators.blast.mode"),
                List.of(BlastMode.values()), menu.mode(), BlastFurnaceMenu::modeName);
    }
}
