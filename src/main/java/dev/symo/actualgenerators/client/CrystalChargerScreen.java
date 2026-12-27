package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.menu.CrystalChargerMenu;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class CrystalChargerScreen extends MachineScreen<CrystalChargerMenu> {
    public CrystalChargerScreen(CrystalChargerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    /** The colour of energy leaving the buffer, or of energy coming back into it. */
    @Override
    protected int modeColour() {
        return menu.isDischarging() ? WindowColours.WAY_IN : WindowColours.WAY_OUT;
    }

    @Override
    protected Component modeTooltip() {
        return Component.translatable(menu.isDischarging()
                ? "gui.actualgenerators.mode.discharging"
                : "gui.actualgenerators.mode.charging");
    }
}
