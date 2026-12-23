package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.TankFluidsPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Stratum Tank's window: its layers as one tall gauge, and beside it a line a fluid, the
 * lightest on top as in the tank. A container on the cursor takes the fluid of the line it is
 * clicked on; a full one clicked on the gauge pours in.
 */
public class StratumTankMenu extends StoreMenu<StratumTankBlockEntity> {
    public static final int HEIGHT = 214;
    /** How many fluids there are lines for: as many as the config lets a tank hold. */
    public static final int MOST_FLUIDS = 8;

    private static final int DATA_CAPACITY_LO = MULTIBLOCK_DATA_SIZE;
    private static final int DATA_CAPACITY_HI = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 2;

    /** A container on the cursor, on the gauge. */
    public static final int BUTTON_GAUGE = SUBCLASS_BUTTON_START;
    /** The same on a line, the first from here: that fluid. */
    public static final int BUTTON_FLUID = SUBCLASS_BUTTON_START + 1;

    public static final MachineLayout.Box GAUGE_FILL = new MachineLayout.Box("tank gauge", 9, 20, 40, 82);
    private static final int LIST_X = 54;
    private static final int LIST_Y = 20;
    private static final int ROW = 9;
    private static final MachineLayout.Box TOTAL = new MachineLayout.Box("tank total", LIST_X, 94, 114, 9);
    private static final int MB_PER_BUCKET = 1000;

    /** The heaviest first, as the tank has them: on the server what the player was last told. */
    private List<FluidStack> fluids = List.of();

    /** Server side: reads live values straight off the tank. */
    public StratumTankMenu(int containerId, Inventory playerInventory, StratumTankBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync, the fluids in a payload. */
    public StratumTankMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private StratumTankMenu(int containerId, Inventory playerInventory, StratumTankBlockEntity machine, ContainerData data) {
        super(ModMenus.STRATUM_TANK.get(), containerId, playerInventory, machine, data);
    }

    private static StratumTankBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof StratumTankBlockEntity tank) {
            return tank;
        }
        throw new IllegalStateException("no stratum tank at " + pos);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.STRATUM_TANK.get();
    }

    @Override
    public int windowHeight() {
        return HEIGHT;
    }

    // ------------------------------------------------------------------ what is in it

    /** Millibuckets the whole tank holds. */
    public int capacity() {
        return wide(DATA_CAPACITY_LO);
    }

    /** The heaviest first. */
    public List<FluidStack> fluids() {
        return fluids;
    }

    public long stored() {
        return fluids.stream().mapToLong(FluidStack::getAmount).sum();
    }

    public void setFluids(List<FluidStack> held) {
        fluids = List.copyOf(held);
    }

    @Override
    protected int changes() {
        return machine.tank().changes();
    }

    @Override
    protected void send(ServerPlayer player) {
        setFluids(machine.tank().fluids().stream().map(FluidStack::copy).toList());
        PacketDistributor.sendToPlayer(player, new TankFluidsPayload(containerId, fluids));
    }

    // ------------------------------------------------------------------ the window

    /** How many lines there are: a tank an old config filled with more kinds shows the heaviest. */
    public int rows() {
        return Math.min(fluids.size(), MOST_FLUIDS);
    }

    /** The fluid of a line: the lightest on top. */
    public FluidStack fluidAt(int row) {
        return row >= 0 && row < rows() ? fluids.get(rows() - 1 - row) : FluidStack.EMPTY;
    }

    /** A whole line of the list: what is clicked. */
    public static MachineLayout.Box rowBox(int row) {
        return new MachineLayout.Box("fluid row " + row, LIST_X, LIST_Y + row * ROW, 114, ROW);
    }

    /** The square of the fluid itself at the start of a line. */
    public static MachineLayout.Box swatchBox(int row) {
        return new MachineLayout.Box("fluid swatch " + row, LIST_X, LIST_Y + row * ROW, 8, 8);
    }

    @Override
    public List<MachineLayout.Box> storeChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>();
        chrome.add(GAUGE_FILL.grow(1));
        for (int row = 0; row < rows(); row++) {
            chrome.add(swatchBox(row));
        }
        return chrome;
    }

    @Override
    public List<Line> storeLines() {
        List<Line> lines = new ArrayList<>();
        for (int row = 0; row < rows(); row++) {
            FluidStack fluid = fluidAt(row);
            int y = LIST_Y + row * ROW;
            lines.add(PadWindowText.named(new MachineLayout.Box("fluid name " + row, 66, y, 62, ROW), Tone.TEXT,
                    fluid.getHoverName().getString(), name -> name));
            lines.add(PadWindowText.aligned(new MachineLayout.Box("fluid amount " + row, 129, y, 39, ROW), Align.RIGHT, 0, Tone.TEXT,
                    amount(fluid.getAmount()), Component.literal(PadWindowText.buckets(fluid.getAmount()))));
        }
        lines.add(PadWindowText.line(TOTAL, Tone.MUTED,
                Component.translatable("gui.actualgenerators.stratum_tank.total", Numbers.grouped(stored() / MB_PER_BUCKET),
                        Numbers.grouped(capacity() / MB_PER_BUCKET)),
                Component.literal(PadWindowText.buckets(stored()) + " / " + PadWindowText.buckets(capacity()))));
        return lines;
    }

    /** Whole buckets with their digits grouped, and what is less than a hundred of them to the decimal. */
    private static Component amount(int millibuckets) {
        return Component.literal(millibuckets < 100 * MB_PER_BUCKET ? PadWindowText.buckets(millibuckets)
                : Numbers.grouped(millibuckets / MB_PER_BUCKET) + "B");
    }

    @Override
    protected Component wouldHold(int size) {
        return Component.translatable("gui.actualgenerators.stratum_tank.would_hold",
                Numbers.grouped(StratumTankBlockEntity.capacityOf(inside(size)) / MB_PER_BUCKET));
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_GAUGE) {
            sendSoon();
            return formed() && moveFluidThroughCursor(player, machine.tank(), machine.tank());
        }
        if (id >= BUTTON_FLUID && id < BUTTON_FLUID + MOST_FLUIDS) {
            FluidStack fluid = fluidAt(id - BUTTON_FLUID);
            sendSoon();
            return formed() && !fluid.isEmpty() && moveFluidThroughCursor(player, machine.tank().only(fluid), machine.tank());
        }
        return super.clickMenuButton(player, id);
    }

    /** Live view of the tank, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<StratumTankBlockEntity> {
        MachineData(StratumTankBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            int preview = previewData(machine, index);
            if (preview >= 0) {
                return preview;
            }
            return switch (index) {
                case DATA_CAPACITY_LO -> low(machine.tankCapacity());
                case DATA_CAPACITY_HI -> high(machine.tankCapacity());
                default -> 0;
            };
        }
    }
}
