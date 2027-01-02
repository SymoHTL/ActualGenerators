package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Block Shifter's window: the book, what it is to place, and what it broke. */
public class BlockShifterMenu extends AreaMachineMenu<BlockShifterBlockEntity> {
    /** How many kinds of block it knows. */
    public static final int DATA_KINDS = AREA_DATA_SIZE;
    /** 1 while it works on the first block of a kind. */
    public static final int DATA_LEARNING = AREA_DATA_SIZE + 1;
    /** How many blocks the operation under way moves. */
    public static final int DATA_BATCH = AREA_DATA_SIZE + 2;
    public static final int DATA_SIZE = AREA_DATA_SIZE + 3;

    private static final int BOOK_SLOT = 0;
    private static final int TOOL_SLOT = 1;
    private static final int FIRST_INPUT = 2;

    public BlockShifterMenu(int containerId, Inventory playerInventory, BlockShifterBlockEntity machine) {
        this(containerId, playerInventory, machine, new ShifterData(machine));
    }

    public BlockShifterMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, read(BlockShifterBlockEntity.class, playerInventory, extraData),
                new SimpleContainerData(DATA_SIZE));
    }

    private BlockShifterMenu(int containerId, Inventory playerInventory, BlockShifterBlockEntity machine, ContainerData data) {
        super(ModMenus.BLOCK_SHIFTER.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected void addMachineSlots() {
        addSlot(new WorkSlot(machine.bookHandler(), 0, 8, 23, () -> mode() != BlockShifterBlockEntity.PLACE));
        addSlot(new WorkSlot(machine.toolHandler(), 0, 26, 23, () -> mode() != BlockShifterBlockEntity.PLACE));
        for (int index = 0; index < BlockShifterBlockEntity.INPUTS; index++) {
            addSlot(new WorkSlot(machine.inputHandler(), index, 8, 41 + index * 18,
                    () -> mode() != BlockShifterBlockEntity.BREAK));
        }
        addOutputGrid(80, 23);
    }

    @Override
    protected int machineSlotCount() {
        return FIRST_INPUT + BlockShifterBlockEntity.INPUTS + machine.outputHandler().getSlots();
    }

    @Override
    protected String haltWord(Halt why) {
        return switch (why) {
            case NO_INPUT -> "blocks";
            case FILTER_LEAVES_NOTHING -> "both_ways";
            default -> super.haltWord(why);
        };
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.BLOCK_SHIFTER.get();
    }

    @Override
    public boolean hasProgressArrow() {
        return true;
    }

    @Override
    public MachineLayout.Box progressBox() {
        return MachineLayout.progressBesideFourRows(30, 74);
    }

    @Override
    protected List<Icons.Icon> modeIcons() {
        return List.of(Icons.BREAK, Icons.PLACE, Icons.SWAP);
    }

    @Override
    @Nullable
    public Hint hint(Slot slot) {
        if (slot.index == BOOK_SLOT) {
            return new Hint(Items.ENCHANTED_BOOK.getDefaultInstance(),
                    Component.translatable("gui.actualgenerators.block_shifter.book"));
        }
        if (slot.index == TOOL_SLOT) {
            return new Hint(Items.IRON_PICKAXE.getDefaultInstance(),
                    Component.translatable("gui.actualgenerators.block_shifter.tool"));
        }
        return slot.index < FIRST_INPUT + BlockShifterBlockEntity.INPUTS
                ? new Hint(Items.STONE.getDefaultInstance(), Component.translatable("gui.actualgenerators.block_shifter.blocks"))
                : null;
    }

    public int kindsKnown() {
        return data.get(DATA_KINDS);
    }

    public boolean isLearning() {
        return data.get(DATA_LEARNING) != 0;
    }

    public int batch() {
        return data.get(DATA_BATCH);
    }

    private static class ShifterData extends AreaData<BlockShifterBlockEntity> {
        ShifterData(BlockShifterBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_KINDS -> machine.kindsKnown();
                case DATA_LEARNING -> machine.isLearning() ? 1 : 0;
                case DATA_BATCH -> machine.batch();
                default -> 0;
            };
        }
    }
}
