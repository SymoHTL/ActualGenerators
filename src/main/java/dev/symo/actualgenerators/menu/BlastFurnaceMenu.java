package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.BlastFurnace;
import dev.symo.actualgenerators.processing.BlastMode;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;

/** What the windows of both blast furnaces share: the button that turns them from alloys to smelting, once they stand. */
public abstract class BlastFurnaceMenu<T extends MultiblockControllerBlockEntity & BlastFurnace> extends MultiblockControllerMenu<T> {
    public static final int DATA_MODE = MULTIBLOCK_DATA_SIZE;
    /** Where the data of one of the two starts, after all of these. */
    public static final int BLAST_DATA_SIZE = MULTIBLOCK_DATA_SIZE + 1;

    protected BlastFurnaceMenu(MenuType<?> type, int containerId, Inventory playerInventory, T machine, ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    public BlastMode mode() {
        return BlastMode.values()[Math.floorMod(data.get(DATA_MODE), BlastMode.values().length)];
    }

    /** What a mode does, in a line. */
    public static Component modeName(BlastMode mode) {
        return Component.translatable("gui.actualgenerators.blast.mode." + mode.getSerializedName());
    }

    /** Not before it stands: until then the preview has that row. */
    @Override
    public boolean hasModeButton() {
        return formed();
    }

    @Override
    public MachineLayout.Box modeButton() {
        return MachineLayout.MODE_BUTTON_BY_THE_RAMP;
    }

    @Override
    protected Icons.Icon modeIcon() {
        return mode() == BlastMode.SMELTING ? Icons.SMELT : Icons.ALLOY;
    }

    @Override
    protected String haltWord(Halt why) {
        return why == Halt.NO_RECIPE ? mode().getSerializedName() : super.haltWord(why);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_MODE) {
            if (!hasModeButton()) {
                return false;
            }
            machine.setMode(machine.mode().other());
            machine.turnedByHand();
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
