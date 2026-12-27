package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

/** Crystals in, crystals out, and a button saying which way the energy is going. */
public class CrystalChargerMenu extends InOutMachineMenu<CrystalChargerBlockEntity> {
    /** Which way round the machine is running. */
    public static final int DATA_DISCHARGING = IN_OUT_DATA_SIZE;
    public static final int DATA_SIZE = IN_OUT_DATA_SIZE + 1;

    /** Server side: reads live values straight off the machine. */
    public CrystalChargerMenu(int containerId, Inventory playerInventory, CrystalChargerBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public CrystalChargerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, CrystalChargerBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private CrystalChargerMenu(int containerId,
                                 Inventory playerInventory,
                                 CrystalChargerBlockEntity machine,
                                 ContainerData data) {
        super(ModMenus.CRYSTAL_CHARGER.get(), containerId, playerInventory, machine, data);
    }

    @Override
    public boolean hasRamp() {
        // It transfers rather than converts, so there is no speed to ramp.
        return false;
    }

    @Override
    public boolean hasModeButton() {
        return true;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_MODE) {
            machine.toggleMode();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    protected String haltWord(Halt why) {
        return why == Halt.NO_INPUT ? isDischarging() ? "empty" : "full" : super.haltWord(why);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.CRYSTAL_CHARGER.get();
    }

    /** True when it is emptying crystals rather than filling them. */
    public boolean isDischarging() {
        return data.get(DATA_DISCHARGING) != 0;
    }

    @Override
    protected Icons.Icon modeIcon() {
        return isDischarging() ? Icons.DISCHARGING : Icons.CHARGING;
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<CrystalChargerBlockEntity> {
        MachineData(CrystalChargerBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progress());
                case DATA_DISCHARGING -> machine.isDischarging() ? 1 : 0;
                default -> 0;
            };
        }
    }

    /** Paid in FE while it drains a crystal, paying it while it fills one. */
    @Override
    public boolean isGenerator() {
        return isDischarging();
    }
}
