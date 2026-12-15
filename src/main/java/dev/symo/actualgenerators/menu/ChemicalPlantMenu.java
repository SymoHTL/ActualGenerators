package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Refinery's and the Chemical Reactor's window (design section 6): the Electric Blast
 * Furnace's without the heat line. The lot, the box, and what the running lot makes; the arrow,
 * the energy bar, and once the box stands the upgrade row and the ramp. No slots and no tank: the
 * hatches are the doors and each has its own window.
 */
public class ChemicalPlantMenu extends MultiblockControllerMenu<ChemicalPlantBlockEntity> {
    public static final int DATA_PROGRESS_PERMILLE = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_LOT = MULTIBLOCK_DATA_SIZE + 1;
    /** The running lot's product as its registry's number plus one, nought for none, in two slices. */
    public static final int DATA_MAKING = MULTIBLOCK_DATA_SIZE + 2;
    /** One when {@link #DATA_MAKING} counts in the fluid registry. */
    public static final int DATA_MAKING_FLUID = MULTIBLOCK_DATA_SIZE + 4;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 5;

    /** Server side: reads live values straight off the machine. */
    public ChemicalPlantMenu(MenuType<?> type, int containerId, Inventory playerInventory, ChemicalPlantBlockEntity machine) {
        this(type, containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ChemicalPlantMenu(MenuType<?> type, int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(type, containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private ChemicalPlantMenu(MenuType<?> type,
                              int containerId,
                              Inventory playerInventory,
                              ChemicalPlantBlockEntity machine,
                              ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    private static ChemicalPlantBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof ChemicalPlantBlockEntity plant) {
            return plant;
        }
        throw new IllegalStateException("no refinery or chemical reactor at " + pos);
    }

    @Override
    protected void addMachineSlots() {
        // None: the hatches hold the charge and the products.
    }

    @Override
    protected int machineSlotCount() {
        return 0;
    }

    @Override
    protected Block machineBlock() {
        return machine.getBlockState().getBlock();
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

    /** Operations in the running lot. */
    public int lot() {
        return data.get(DATA_LOT);
    }

    /** Operations at a time: the interior, times the stack upgrades. */
    public int batch() {
        return machine.maxBatch();
    }

    /** What the running lot makes, by name; null between lots. */
    public @Nullable Component making() {
        int number = wide(DATA_MAKING) - 1;
        if (number < 0) {
            return null;
        }
        if (data.get(DATA_MAKING_FLUID) != 0) {
            var fluid = BuiltInRegistries.FLUID.byId(number);
            return fluid == null ? null : fluid.getFluidType().getDescription();
        }
        return BuiltInRegistries.ITEM.byId(number).getDescription();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<ChemicalPlantBlockEntity> {
        MachineData(ChemicalPlantBlockEntity machine) {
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
                case DATA_LOT -> machine.lot();
                case DATA_MAKING -> low(makingNumber());
                case DATA_MAKING + 1 -> high(makingNumber());
                case DATA_MAKING_FLUID -> machine.makingFluid() ? 1 : 0;
                default -> 0;
            };
        }

        private int makingNumber() {
            ResourceLocation making = machine.making();
            if (making == null) {
                return 0;
            }
            int number = machine.makingFluid()
                    ? BuiltInRegistries.FLUID.getId(BuiltInRegistries.FLUID.get(making))
                    : BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.get(making));
            return number + 1;
        }
    }

    @Override
    public List<Component> readoutLines() {
        MultiblockControllerBlockEntity.Structure structure = structure();
        if (structure == null) {
            return unformedLines();
        }
        // The second line stops at the progress arrow, so the short one goes there; the batch at
        // its widest ("Batch 8,888,888") did not fit it (theWindowsBuildButtonLaysEveryBlock).
        List<Component> lines = new ArrayList<>(3);
        lines.add(Component.translatable("gui.actualgenerators.multiblock.batch", batch()));
        lines.add(Component.literal(structure.describe()));
        Component making = making();
        if (making != null) {
            lines.add(Component.translatable("gui.actualgenerators.chemical.making", making));
        }
        return lines;
    }

    /** Standing, the bottom row is the upgrades' and the ramp's; the Resize tab stays. */
    @Override
    public List<MachineLayout.Box> extraChrome() {
        return formed() ? List.of(MachineLayout.BUILD_TAB) : super.extraChrome();
    }
}
