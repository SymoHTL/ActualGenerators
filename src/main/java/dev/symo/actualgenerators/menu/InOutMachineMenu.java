package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;

/**
 * The window of a machine with one slot in and one slot out: the two stand left and right of the arrow,
 * at the same place in every such window, and the arrow shows how far the work is.
 */
public abstract class InOutMachineMenu<T extends InOutMachineBlockEntity> extends MachineMenu<T> {
    /** How far through the current work, in thousandths. */
    public static final int DATA_PROGRESS_PERMILLE = BASE_DATA_SIZE;
    /** Where a machine's own numbers start. */
    public static final int IN_OUT_DATA_SIZE = BASE_DATA_SIZE + 1;

    /** The input is the first slot of the window: a machine's own are added before any other. */
    public static final int INPUT_SLOT = 0;

    public static final int INPUT_SLOT_X = MachineLayout.IN_SLOT_X;
    public static final int INPUT_SLOT_Y = MachineLayout.IN_OUT_SLOT_Y;
    public static final int OUTPUT_SLOT_X = MachineLayout.OUT_SLOT_X;
    public static final int OUTPUT_SLOT_Y = MachineLayout.IN_OUT_SLOT_Y;

    protected InOutMachineMenu(MenuType<?> type, int containerId, Inventory playerInventory, T machine, ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    @Override
    protected final void addMachineSlots() {
        addSlot(new MachineSlot(machine.inputHandler(), 0, INPUT_SLOT_X, INPUT_SLOT_Y));
        addSlot(new ResultSlot(machine.outputHandler(), 0, OUTPUT_SLOT_X, OUTPUT_SLOT_Y));
    }

    @Override
    protected final int machineSlotCount() {
        return 2;
    }

    @Override
    public final boolean hasProgressArrow() {
        return true;
    }

    @Override
    public final double progress() {
        return share(DATA_PROGRESS_PERMILLE);
    }
}
