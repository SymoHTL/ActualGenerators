package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * The furnace's window: the crude furnace's three lines and arrow, the energy bar, and once the
 * box stands, a chassis' bottom row: the four upgrade slots and the ramp. While nothing stands
 * that row is the preview's, as on every controller. No item slots: the hatches are the doors.
 */
public class ElectricBlastFurnaceMenu extends MultiblockControllerMenu<ElectricBlastFurnaceBlockEntity> {
    public static final int DATA_PROGRESS_PERMILLE = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_HEAT = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_LOT = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 3;

    /** Server side: reads live values straight off the machine. */
    public ElectricBlastFurnaceMenu(int containerId, Inventory playerInventory, ElectricBlastFurnaceBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ElectricBlastFurnaceMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private ElectricBlastFurnaceMenu(int containerId,
                                     Inventory playerInventory,
                                     ElectricBlastFurnaceBlockEntity machine,
                                     ContainerData data) {
        super(ModMenus.ELECTRIC_BLAST_FURNACE.get(), containerId, playerInventory, machine, data);
    }

    private static ElectricBlastFurnaceBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof ElectricBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new IllegalStateException("no electric blast furnace at " + pos);
    }

    @Override
    protected void addMachineSlots() {
        // None: the hatches hold the charge and the products, as on the crude furnace.
    }

    @Override
    protected int machineSlotCount() {
        return 0;
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.ELECTRIC_BLAST_FURNACE.get();
    }

    @Override
    protected boolean showsProgress() {
        return true;
    }

    /** The overclock ramp beside the upgrades, once they are there. */
    @Override
    public boolean hasRamp() {
        return formed();
    }

    @Override
    public double progress() {
        return data.get(DATA_PROGRESS_PERMILLE) / (double) PERMILLE;
    }

    public int heat() {
        return data.get(DATA_HEAT);
    }

    /** Operations in the running lot. */
    public int lot() {
        return data.get(DATA_LOT);
    }

    /** Operations at a time: the interior, times the stack upgrades. */
    public int batch() {
        return machine.maxBatch();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<ElectricBlastFurnaceBlockEntity> {
        MachineData(ElectricBlastFurnaceBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            int preview = previewData(machine, index);
            if (preview >= 0) {
                return preview;
            }
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_HEAT -> machine.heat();
                case DATA_LOT -> machine.lot();
                default -> 0;
            };
        }
    }

    @Override
    public List<Component> readoutLines() {
        MultiblockControllerBlockEntity.Structure structure = structure();
        if (structure == null) {
            return unformedLines();
        }
        return List.of(
                Component.translatable("gui.actualgenerators.ebf.heat", heat()),
                Component.literal(structure.describe()),
                Component.translatable("gui.actualgenerators.multiblock.batch", batch()));
    }

    /** Standing, the bottom row is the upgrades' and the ramp's; the Resize tab stays. */
    @Override
    public List<MachineLayout.Box> extraChrome() {
        return formed() ? List.of(MachineLayout.BUILD_TAB) : super.extraChrome();
    }
}
