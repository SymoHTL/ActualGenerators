package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The crusher's window: the Electric Blast Furnace's, with the frequency of what it is at in the place of the heat, and
 * whether it has worked that frequency out yet. No item slots: the hatches are the doors.
 */
public class ResonanceCrusherMenu extends MultiblockControllerMenu<ResonanceCrusherBlockEntity> {
    public static final int DATA_PROGRESS_PERMILLE = MULTIBLOCK_DATA_SIZE;
    /** The frequency of what is in work, or zero between lots. */
    public static final int DATA_FREQUENCY = MULTIBLOCK_DATA_SIZE + 1;
    /** 0 while the crusher is still working that frequency out, {@link #TUNED} once it knows it, {@link #TUNED_TO_ORE} where that is an ore's. */
    public static final int DATA_TUNED = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_LOT = MULTIBLOCK_DATA_SIZE + 3;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 4;

    private static final int TUNED = 1;
    private static final int TUNED_TO_ORE = 2;

    /** Amber while it is learning a material, green once it knows it. */
    private static final int CALIBRATING_COLOUR = WindowColours.rgb(WindowColours.WAITS);
    private static final int TUNED_COLOUR = WindowColours.rgb(WindowColours.GOOD);

    /** Server side: reads live values straight off the machine. */
    public ResonanceCrusherMenu(int containerId, Inventory playerInventory, ResonanceCrusherBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ResonanceCrusherMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, ResonanceCrusherBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private ResonanceCrusherMenu(int containerId,
                                 Inventory playerInventory,
                                 ResonanceCrusherBlockEntity machine,
                                 ContainerData data) {
        super(ModMenus.RESONANCE_CRUSHER.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.RESONANCE_CRUSHER.get();
    }

    @Override
    protected boolean showsProgress() {
        return true;
    }

    @Override
    public double progress() {
        return share(DATA_PROGRESS_PERMILLE);
    }

    public int frequency() {
        return data.get(DATA_FREQUENCY);
    }

    public boolean isTuned() {
        return data.get(DATA_TUNED) != 0;
    }

    /**
     * What knowing the material in work is good for, or why its first run is slow: nothing between batches, nor where the
     * config gives nothing for it.
     */
    public @Nullable Component whatTuningDoes() {
        if (frequency() <= 0) {
            return null;
        }
        boolean ore = data.get(DATA_TUNED) == TUNED_TO_ORE;
        int permille = ore ? ResonanceCrusherBlockEntity.oreSavingPermille() : (int) Math.round(ResonanceCrusherBlockEntity.bonusChance() * 1000);
        return !isTuned() ? Component.translatable("gui.actualgenerators.crusher.calibrating.hint")
                : permille <= 0 ? null : Component.translatable(ore ? "gui.actualgenerators.crusher.tuned.ore" : "gui.actualgenerators.crusher.tuned.other",
                Numbers.trimmed(permille / 10.0, 1));
    }

    /** Ores in the running lot. */
    public int lot() {
        return data.get(DATA_LOT);
    }

    /** Ores at a time: the box's, times the stack upgrades. */
    public int batch() {
        return machine.maxBatch();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MultiblockData<ResonanceCrusherBlockEntity> {
        MachineData(ResonanceCrusherBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_FREQUENCY -> machine.frequency();
                case DATA_TUNED -> !machine.isTuned() ? 0 : machine.isAtAnOre() ? TUNED_TO_ORE : TUNED;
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
        int frequency = frequency();
        if (frequency <= 0) {
            return List.of(sizeLine(structure), batchLine(batch()));
        }
        boolean knows = isTuned();
        return List.of(sizeLine(structure), batchLine(batch()),
                Component.translatable(knows ? "gui.actualgenerators.crusher.tuned" : "gui.actualgenerators.crusher.calibrating",
                                Numbers.grouped(frequency))
                        .withStyle(style -> style.withColor(knows ? TUNED_COLOUR : CALIBRATING_COLOUR)));
    }
}
