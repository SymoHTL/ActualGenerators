package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

public class CorrosionCellMenu extends InOutMachineMenu<CorrosionCellBlockEntity> {
    public static final int DATA_SIZE = IN_OUT_DATA_SIZE;

    /** Server side: reads live values straight off the machine. */
    public CorrosionCellMenu(int containerId, Inventory playerInventory, CorrosionCellBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public CorrosionCellMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, CorrosionCellBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private CorrosionCellMenu(int containerId,
                              Inventory playerInventory,
                              CorrosionCellBlockEntity machine,
                              ContainerData data) {
        super(ModMenus.CORROSION_CELL.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.CORROSION_CELL.get();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<CorrosionCellBlockEntity> {
        MachineData(CorrosionCellBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            return index == DATA_PROGRESS_PERMILLE
                    ? permille(machine.progressFraction())
                    : 0;
        }
    }

    /** Paid in FE: what running hot costs it is yield, not power. */
    @Override
    public boolean isGenerator() {
        return true;
    }
}
