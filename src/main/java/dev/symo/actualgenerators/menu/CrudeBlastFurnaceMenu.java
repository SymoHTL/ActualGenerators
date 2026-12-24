package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * The furnace's window: no slots (the hatches are the doors), three lines on the left -- the
 * fire, the box, the batch -- the progress arrow, a flame beside it for the fuel in hand, and
 * the preview row along the bottom. No energy bar: there is no energy.
 */
public class CrudeBlastFurnaceMenu extends MultiblockControllerMenu<CrudeBlastFurnaceBlockEntity> {
    public static final int DATA_PROGRESS_PERMILLE = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_FUEL_LO = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_FUEL_HI = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_LIT = MULTIBLOCK_DATA_SIZE + 3;
    public static final int DATA_DRAFT_PERMILLE = MULTIBLOCK_DATA_SIZE + 4;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 5;

    /** The flame, right of the arrow in its row; drawn only while the box stands. */
    public static final MachineLayout.Box FLAME = new MachineLayout.Box("flame", 104, 36, 14, 14);

    /** Server side: reads live values straight off the machine. */
    public CrudeBlastFurnaceMenu(int containerId, Inventory playerInventory, CrudeBlastFurnaceBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public CrudeBlastFurnaceMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private CrudeBlastFurnaceMenu(int containerId,
                                  Inventory playerInventory,
                                  CrudeBlastFurnaceBlockEntity machine,
                                  ContainerData data) {
        super(ModMenus.CRUDE_BLAST_FURNACE.get(), containerId, playerInventory, machine, data);
    }

    private static CrudeBlastFurnaceBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof CrudeBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new IllegalStateException("no crude blast furnace at " + pos);
    }

    @Override
    protected void addMachineSlots() {
        // None: Symo, 2026-09-09, "the blast furnance controller should have no slots by itself".
    }

    @Override
    protected int machineSlotCount() {
        return 0;
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.CRUDE_BLAST_FURNACE.get();
    }

    @Override
    protected boolean showsProgress() {
        return true;
    }

    @Override
    public boolean hasRamp() {
        return false;
    }

    @Override
    public boolean hasEnergyBar() {
        return false;
    }

    @Override
    public double progress() {
        return data.get(DATA_PROGRESS_PERMILLE) / (double) PERMILLE;
    }

    /** Burn ticks in hand. */
    public int fuelPool() {
        return wide(DATA_FUEL_LO);
    }

    /** Items the fuel in hand still covers. */
    public int fuelItems() {
        return fuelPool() / Math.max(1, CrudeBlastFurnaceBlockEntity.fuelTicksPerItem());
    }

    public boolean lit() {
        return data.get(DATA_LIT) != 0;
    }

    public int draftPermille() {
        return data.get(DATA_DRAFT_PERMILLE);
    }

    /** Operations at a time, from the box. */
    public int batch() {
        return machine.maxBatch();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<CrudeBlastFurnaceBlockEntity> {
        MachineData(CrudeBlastFurnaceBlockEntity machine) {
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
                case DATA_FUEL_LO -> low(machine.fuelPool());
                case DATA_FUEL_HI -> high(machine.fuelPool());
                case DATA_LIT -> machine.lit() ? 1 : 0;
                case DATA_DRAFT_PERMILLE -> machine.draftPermille();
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
        // An unlit furnace says nothing here: the flame is dark and the status line says what it
        // waits for. "No fire" in red beside "Nothing to work on" was the same thing said twice.
        List<Component> lines = new java.util.ArrayList<>();
        if (lit()) {
            lines.add(Component.translatable("gui.actualgenerators.blast.fire.lit"));
        }
        lines.add(Component.literal(structure.describe()));
        lines.add(Component.translatable("gui.actualgenerators.multiblock.batch", Numbers.grouped(batch())));
        return lines;
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(super.extraChrome());
        if (formed()) {
            boxes.add(FLAME);
        }
        return boxes;
    }
}
