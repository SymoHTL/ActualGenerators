package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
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
 * The Refinery's and the Chemical Reactor's window (design section 6), and the Growth Chamber's; the
 * Particle Collider's is this one with a gauge ({@link ParticleColliderMenu}), the Drilling Rig's
 * this one with its Ore Maps ({@link DrillingRigMenu}).
 * It is the Electric Blast Furnace's without the heat
 * line. The lot, the box, and what the running lot makes or what the machine has to say in its
 * place ({@link ChemicalPlantBlockEntity.Note}); the arrow,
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
    /** The number in the reason the machine stands still for ({@code Halt.line}), in four slices: TeV go to the end of a long. */
    public static final int DATA_HALT_NUMBER = MULTIBLOCK_DATA_SIZE + 5;
    /** What the third line says instead of what the lot makes, and the two numbers in it. */
    public static final int DATA_NOTE = DATA_HALT_NUMBER + 4;
    public static final int DATA_NOTE_FIRST = DATA_NOTE + 1;
    public static final int DATA_NOTE_SECOND = DATA_NOTE + 2;
    public static final int DATA_SIZE = DATA_NOTE + 3;

    /** Server side: reads live values straight off the machine. */
    public ChemicalPlantMenu(MenuType<?> type, int containerId, Inventory playerInventory, ChemicalPlantBlockEntity machine) {
        this(type, containerId, playerInventory, machine, new PlantData<>(machine, DATA_SIZE));
    }

    /** Client side: values arrive through the container data sync. */
    public ChemicalPlantMenu(MenuType<?> type, int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(type, containerId, playerInventory, WindowBlock.read(playerInventory, extraData, ChemicalPlantBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    protected ChemicalPlantMenu(MenuType<?> type,
                                int containerId,
                                Inventory playerInventory,
                                ChemicalPlantBlockEntity machine,
                                ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    @Override
    protected Block machineBlock() {
        return machine.getBlockState().getBlock();
    }

    @Override
    protected boolean showsProgress() {
        return true;
    }

    @Override
    public double progress() {
        return share(DATA_PROGRESS_PERMILLE);
    }

    /** Operations in the running lot. */
    public int lot() {
        return data.get(DATA_LOT);
    }

    /** Operations at a time: the box's, times the stack upgrades. */
    public int batch() {
        return machine.maxBatch();
    }

    @Override
    protected long haltNumber() {
        return huge(DATA_HALT_NUMBER);
    }

    /** What the machine has to say beside its status, if anything. */
    public ChemicalPlantBlockEntity.Note note() {
        return ChemicalPlantBlockEntity.Note.byOrdinal(data.get(DATA_NOTE));
    }

    /** {@link #note} in words. */
    protected final Component noteLine() {
        return note().line(data.get(DATA_NOTE_FIRST), data.get(DATA_NOTE_SECOND));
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
    protected static class PlantData<P extends ChemicalPlantBlockEntity> extends MultiblockData<P> {
        protected PlantData(P machine, int size) {
            super(machine, size);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_LOT -> machine.lot();
                case DATA_MAKING -> low(makingNumber());
                case DATA_MAKING + 1 -> high(makingNumber());
                case DATA_MAKING_FLUID -> machine.makingFluid() ? 1 : 0;
                case DATA_HALT_NUMBER, DATA_HALT_NUMBER + 1, DATA_HALT_NUMBER + 2, DATA_HALT_NUMBER + 3 ->
                        pieceOf(machine.haltNumber(), DATA_HALT_NUMBER, index);
                case DATA_NOTE -> machine.note().ordinal();
                case DATA_NOTE_FIRST -> machine.noteFirst();
                case DATA_NOTE_SECOND -> machine.noteSecond();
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
        List<Component> lines = new ArrayList<>(3);
        lines.add(sizeLine(structure));
        lines.add(batchLine(batch()));
        Component making = making();
        ChemicalPlantBlockEntity.Note note = note();
        if (note != ChemicalPlantBlockEntity.Note.NONE) {
            lines.add(noteLine());
        } else if (making != null) {
            lines.add(Component.translatable("gui.actualgenerators.chemical.making", making));
        }
        return lines;
    }

}
