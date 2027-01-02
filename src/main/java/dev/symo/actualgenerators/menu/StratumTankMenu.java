package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.TankFluidsPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The Stratum Tank's window: its layers as one tall gauge, and beside it a line a fluid, the
 * lightest on top as in the tank. A container on the cursor takes the fluid of the line it is
 * clicked on; a full one clicked on the gauge pours in.
 */
public class StratumTankMenu extends StoreMenu<StratumTankBlockEntity> {
    /** As tall as the smallest screen. */
    public static final int HEIGHT = 240;
    /** How many fluids there are lines for: as many as the config lets a tank hold. */
    public static final int MOST_FLUIDS = 8;

    /** A long, four slots. */
    public static final int DATA_CAPACITY = STORE_DATA_SIZE;
    /** Blocks inside. */
    public static final int DATA_INSIDE = STORE_DATA_SIZE + 4;
    public static final int DATA_SIZE = STORE_DATA_SIZE + 5;

    /** A container on the cursor, on the gauge. */
    public static final int BUTTON_GAUGE = SUBCLASS_BUTTON_START;
    /** The same on a line, the first from here: that fluid. */
    public static final int BUTTON_FLUID = SUBCLASS_BUTTON_START + 1;

    public static final MachineLayout.Box GAUGE_FILL = new MachineLayout.Box("tank gauge", 10, 25, 30, 102);
    private static final int LIST_X = 45;
    private static final int LIST_Y = 24;
    /** The height of a line: what is clicked is no lower than twelve. */
    private static final int ROW = 12;
    private static final int LIST_WIDTH = 123;
    private static final MachineLayout.Box TOTAL = new MachineLayout.Box("tank total", LIST_X, 120, LIST_WIDTH, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box TOGETHER = new MachineLayout.Box("tank together", MachineLayout.TEXT_X, 130, 158, MachineLayout.LINE_HEIGHT);
    private static final int MB_PER_BUCKET = 1000;

    /** The heaviest first, as the tank has them: on the server what the player was last told. */
    private List<FluidLayer> fluids = List.of();

    /** Server side: reads live values straight off the tank. */
    public StratumTankMenu(int containerId, Inventory playerInventory, StratumTankBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync, the fluids in a payload. */
    public StratumTankMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, StratumTankBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private StratumTankMenu(int containerId, Inventory playerInventory, StratumTankBlockEntity machine, ContainerData data) {
        super(ModMenus.STRATUM_TANK.get(), containerId, playerInventory, machine, data);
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
    @Override
    public long tankCapacity() {
        return huge(DATA_CAPACITY);
    }

    /** The heaviest first. */
    public List<FluidLayer> fluids() {
        return fluids;
    }

    public long stored() {
        return FluidLayer.sum(fluids);
    }

    public void setFluids(List<FluidLayer> held) {
        fluids = List.copyOf(held);
    }

    @Override
    protected int changes() {
        return machine.tank().changes();
    }

    @Override
    protected void send(ServerPlayer player) {
        setFluids(machine.tank().layers());
        PacketDistributor.sendToPlayer(player, new TankFluidsPayload(containerId, fluids));
    }

    // ------------------------------------------------------------------ the window

    /** How many lines there are: a tank an old config filled with more kinds shows the heaviest. */
    public int rows() {
        return Math.min(fluids.size(), MOST_FLUIDS);
    }

    /** The fluid of a line: the lightest on top. */
    public FluidLayer fluidAt(int row) {
        return row >= 0 && row < rows() ? fluids.get(rows() - 1 - row) : FluidLayer.EMPTY;
    }

    /** A whole line of the list: what is clicked. */
    public static MachineLayout.Box rowBox(int row) {
        return new MachineLayout.Box("fluid row " + row, LIST_X, LIST_Y + row * ROW, LIST_WIDTH, ROW);
    }

    /** The square of the fluid itself at the start of a line. */
    public static MachineLayout.Box swatchBox(int row) {
        return new MachineLayout.Box("fluid swatch " + row, LIST_X + 1, LIST_Y + row * ROW + 1, 10, 10);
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
            FluidLayer fluid = fluidAt(row);
            int y = LIST_Y + row * ROW + 2;
            lines.add(PadWindowText.named(new MachineLayout.Box("fluid name " + row, LIST_X + 14, y, 69, MachineLayout.LINE_HEIGHT), Tone.TEXT,
                    fluid.name().getString(), name -> name));
            lines.add(PadWindowText.aligned(new MachineLayout.Box("fluid amount " + row, LIST_X + 84, y, 38, MachineLayout.LINE_HEIGHT), Align.RIGHT, 0, Tone.TEXT,
                    amount(fluid.amount()), Component.literal(PadWindowText.buckets(fluid.amount()))));
        }
        long stored = stored() / MB_PER_BUCKET;
        long capacity = tankCapacity() / MB_PER_BUCKET;
        boolean beyond = StratumTankBlockEntity.isBeyondCounting(tankCapacity());
        lines.add(PadWindowText.line(TOTAL, Tone.MUTED,
                outOf("gui.actualgenerators.stratum_tank.total", Numbers.grouped(stored), Numbers.grouped(capacity), beyond),
                outOf("gui.actualgenerators.stratum_tank.total", Numbers.scaled(stored), Numbers.scaled(capacity), beyond)));
        lines.add(togetherLine(sizeFactor() > 1 ? Tone.TEXT : Tone.MUTED));
        return lines;
    }

    @Override
    protected double sizeFactor() {
        return StoreBlockEntity.together(data.get(DATA_INSIDE));
    }

    @Override
    protected List<Component> sizeForms() {
        int inside = data.get(DATA_INSIDE);
        return List.of(sizeFactor() > 1 ? Component.translatable(
                Counted.key("gui.actualgenerators.stratum_tank.together", inside), Numbers.grouped(inside), factor(sizeFactor()))
                : hasRings() ? sizeWord() : Component.translatable("gui.actualgenerators.store.ring.none"));
    }

    @Override
    protected Component sizeWord() {
        int inside = data.get(DATA_INSIDE);
        return Component.translatable(Counted.key("gui.actualgenerators.stratum_tank.blocks", inside), Numbers.grouped(inside));
    }

    @Override
    public MachineLayout.Box togetherBox() {
        return TOGETHER;
    }

    /** The gauge in numbers. */
    public Component gaugeLine() {
        return outOf("gui.actualgenerators.stratum_tank.gauge", Numbers.grouped(stored()), Numbers.grouped(tankCapacity()),
                StratumTankBlockEntity.isBeyondCounting(tankCapacity()));
    }

    /** Whole buckets with their digits grouped, and what is less than a hundred of them to the decimal. */
    private static Component amount(long millibuckets) {
        return Component.literal(millibuckets < 100 * MB_PER_BUCKET ? PadWindowText.buckets(millibuckets)
                : Numbers.grouped(millibuckets / MB_PER_BUCKET) + "B");
    }

    @Override
    protected Component wouldHold(int size, @Nullable StorageRing ring) {
        return machine.roomFor(inside(size), ring).getFirst().wholly();
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_GAUGE) {
            sendSoon();
            return formed() && pour(player, machine.tank());
        }
        if (id >= BUTTON_FLUID && id < BUTTON_FLUID + MOST_FLUIDS) {
            FluidLayer fluid = fluidAt(id - BUTTON_FLUID);
            sendSoon();
            return formed() && !fluid.isEmpty() && pour(player, machine.tank().only(fluid.fluid()));
        }
        return super.clickMenuButton(player, id);
    }

    /** What a hand pours in and has no room stays in its container, whatever add-on there is. */
    private boolean pour(Player player, IFluidHandler from) {
        boolean[] moved = new boolean[1];
        machine.byHand(() -> moved[0] = moveFluidThroughCursor(player, from, machine.tank()));
        return moved[0];
    }

    /** Live view of the tank, read by the server and mirrored to the client each tick. */
    private static class MachineData extends StoreData<StratumTankBlockEntity> {
        MachineData(StratumTankBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int store(int index) {
            return index < DATA_INSIDE ? pieceOf(machine.tankCapacity(), DATA_CAPACITY, index)
                    : machine.isFormed() ? machine.interiorVolume() : 0;
        }
    }
}
