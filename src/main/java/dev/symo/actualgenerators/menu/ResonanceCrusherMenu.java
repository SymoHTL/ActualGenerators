package dev.symo.actualgenerators.menu;

import net.minecraft.network.chat.Component;
import java.util.List;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

public class ResonanceCrusherMenu extends InOutMachineMenu<ResonanceCrusherBlockEntity> {
    /** The frequency of whatever is loaded, or zero when it is nothing the crusher can crush. */
    public static final int DATA_FREQUENCY = IN_OUT_DATA_SIZE;
    /** 1 once the crusher knows that frequency, 0 while it is still working it out. */
    public static final int DATA_TUNED = IN_OUT_DATA_SIZE + 1;
    /** How many items the current operation is taking on. */
    public static final int DATA_BATCH = IN_OUT_DATA_SIZE + 2;
    public static final int DATA_SIZE = IN_OUT_DATA_SIZE + 3;

    /** Server side: reads live values straight off the machine. */
    public ResonanceCrusherMenu(int containerId,
                                Inventory playerInventory,
                                ResonanceCrusherBlockEntity machine) {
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
    public boolean arrowOpensRecipes() {
        return true;
    }

    public int frequency() {
        return data.get(DATA_FREQUENCY);
    }

    public boolean isTuned() {
        return data.get(DATA_TUNED) != 0;
    }

    public int currentBatch() {
        return data.get(DATA_BATCH);
    }

    /** FE/t the crusher is drawing, as a positive number — the readout says what it costs. */
    public int energyPerTick() {
        return Math.abs(energyRate());
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<ResonanceCrusherBlockEntity> {
        MachineData(ResonanceCrusherBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_FREQUENCY -> machine.frequency();
                case DATA_TUNED -> machine.isTuned() ? 1 : 0;
                case DATA_BATCH -> machine.currentBatch();
                default -> 0;
            };
        }
    }

    /** Amber while it is learning a material, green once it knows it. */
    private static final int CALIBRATING_COLOUR = WindowColours.rgb(WindowColours.WAITS);
    private static final int TUNED_COLOUR = WindowColours.rgb(WindowColours.GOOD);

    /**
     * The crusher's lines sit under the slots rather than beside them: its middle is full of
     * items, so the standard readout column would be drawn over the input.
     */
    @Override
    public MachineLayout.Box readoutBox(int line) {
        return MachineLayout.belowSlots(line);
    }

    @Override
    public int readoutLineCount() {
        return 2;
    }

    @Override
    public List<Component> readoutLines() {
        int frequency = frequency();
        Component first = frequency > 0
                ? Component.translatable("gui.actualgenerators.frequency", Numbers.grouped(frequency))
                : Component.translatable("gui.actualgenerators.frequency.none");
        Component second;
        if (frequency <= 0) {
            second = Component.translatable("gui.actualgenerators.draw", TextWidth.number(energyPerTick()));
        } else if (isTuned()) {
            second = Component.translatable("gui.actualgenerators.crusher.tuned")
                    .withStyle(style -> style.withColor(TUNED_COLOUR));
        } else {
            second = Component.translatable("gui.actualgenerators.crusher.calibrating")
                    .withStyle(style -> style.withColor(CALIBRATING_COLOUR));
        }
        return List.of(first, second);
    }
}
