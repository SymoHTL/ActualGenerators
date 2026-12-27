package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;

import net.minecraft.network.chat.Component;
import java.util.List;

import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

/**
 * The furnace's window: no slots (the item input hatches hold them, each with a window of its
 * own), the structure on the left, and one row along the bottom that is the preview and its
 * three sizes while the box is not standing, and the efficiency — heat, load and the bar they
 * make — while it is.
 */
public class AnnihilationFurnaceMenu extends MultiblockControllerMenu<AnnihilationFurnaceBlockEntity> {
    /** How far through the running operation, in thousandths. */
    public static final int DATA_PROGRESS_PERMILLE = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_HEAT_PERMILLE = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_LOAD_PERMILLE = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_EFFICIENCY_PERMILLE = MULTIBLOCK_DATA_SIZE + 3;
    public static final int DATA_HELD_LO = MULTIBLOCK_DATA_SIZE + 4;
    public static final int DATA_HELD_HI = MULTIBLOCK_DATA_SIZE + 5;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 6;

    /** The efficiency bar sits where the ramp bar sits on every other machine, and how far the burn is left of it. */
    public static final MachineLayout.Box EFFICIENCY_BAR = MachineLayout.OVERCLOCK_FILL;
    private static final MachineLayout.Box PROGRESS = new MachineLayout.Box("progress arrow", 8, EFFICIENCY_BAR.y(),
            EFFICIENCY_BAR.x() - 3 - 8, EFFICIENCY_BAR.height());
    /** The lines whose tooltips say what they are. */
    public static final int LOAD_LINE = 1;
    public static final int HEAT_LINE = 2;



    /** Server side: reads live values straight off the machine. */
    public AnnihilationFurnaceMenu(int containerId, Inventory playerInventory, AnnihilationFurnaceBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public AnnihilationFurnaceMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, AnnihilationFurnaceBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private AnnihilationFurnaceMenu(int containerId,
                                    Inventory playerInventory,
                                    AnnihilationFurnaceBlockEntity machine,
                                    ContainerData data) {
        super(ModMenus.ANNIHILATION_FURNACE.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected String haltWord(Halt why) {
        return why == Halt.NO_HEAT ? "floor" : super.haltWord(why);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.ANNIHILATION_FURNACE.get();
    }

    @Override
    protected boolean showsProgress() {
        // Formed only: the arrow's row is the middle readout line's while nothing stands.
        return true;
    }

    @Override
    public boolean hasRamp() {
        // Nothing to ramp: no upgrades, no tier, and the box does not warm up. The efficiency bar
        // stands where the ramp would.
        return false;
    }

    @Override
    public double progress() {
        return share(DATA_PROGRESS_PERMILLE);
    }

    /** Items per operation, from the box. */
    public int batch() {
        return machine.maxBatch();
    }

    public int heatPermille() {
        return data.get(DATA_HEAT_PERMILLE);
    }

    public int loadPermille() {
        return data.get(DATA_LOAD_PERMILLE);
    }

    public int efficiencyPermille() {
        return data.get(DATA_EFFICIENCY_PERMILLE);
    }

    /** The figure written on the efficiency bar. */
    public static PadWindowText.Line efficiencyLine(int permille) {
        return WindowText.barPercent(EFFICIENCY_BAR, (permille + 5) / 10);
    }

    /** Items in the slots. Past the batch, every one costs efficiency. */
    public int held() {
        return wide(DATA_HELD_LO);
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MultiblockData<AnnihilationFurnaceBlockEntity> {
        MachineData(AnnihilationFurnaceBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_HEAT_PERMILLE -> machine.heatPermille();
                case DATA_LOAD_PERMILLE -> machine.loadPermille();
                case DATA_EFFICIENCY_PERMILLE -> machine.efficiencyPermille();
                case DATA_HELD_LO -> low(machine.held());
                case DATA_HELD_HI -> high(machine.held());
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
        Component load = Component.translatable("gui.actualgenerators.furnace.load", Numbers.grouped(held()), Numbers.grouped(batch()));
        return List.of(
                sizeLine(structure),
                // Red warns of a furnace that works and pays less; one that stands still says why on its status line.
                loadPermille() < 1000 && halt() == Halt.NONE
                        ? load.copy().withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WRONG)))
                        : load,
                // A figure, never a second reason: a cold furnace reads "Heat: 0%" and the status line says "No heat".
                Component.translatable("gui.actualgenerators.furnace.heat", Numbers.grouped((heatPermille() + 5) / 10)),
                outputLine());
    }

    @Override
    public MachineLayout.Box progressBox() {
        return PROGRESS;
    }

    /** Formed, the row under the lines holds how far the burn is and the efficiency; before that the preview row stands there. */
    @Override
    public List<MachineLayout.Box> extraChrome() {
        return formed() ? List.of(EFFICIENCY_BAR, MachineLayout.BUILD_TAB) : super.extraChrome();
    }

    /** Paid in FE: what running hot costs it is yield, not power. */
    @Override
    public boolean isGenerator() {
        return true;
    }
}
