package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.Experience;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Block Shifter's window: the book, what it is to place, and what it broke. */
public class BlockShifterMenu extends AreaMachineMenu<BlockShifterBlockEntity> {
    /** How many kinds of block it knows. */
    public static final int DATA_KINDS = AREA_DATA_SIZE;
    /** 1 while it works on the first block of a kind. */
    public static final int DATA_LEARNING = AREA_DATA_SIZE + 1;
    /** How many blocks the operation under way moves; nought where a place in it counts as more than one. */
    public static final int DATA_BATCH = AREA_DATA_SIZE + 2;
    /** Whether it takes the fluids of its area as well. */
    public static final int DATA_FLUIDS = AREA_DATA_SIZE + 3;
    /** 1 where the room it says it lacks is in its tank. */
    public static final int DATA_TANK_FULL = AREA_DATA_SIZE + 4;
    /** What is in the tank for experience, in millibuckets. That is as large as the other, and holds one fluid only. */
    public static final int DATA_EXPERIENCE_LO = AREA_DATA_SIZE + 5;
    public static final int DATA_EXPERIENCE_HI = AREA_DATA_SIZE + 6;
    public static final int DATA_SIZE = AREA_DATA_SIZE + 7;

    /** The tank for experience; the one for fluids is {@link #BUTTON_TANK}. */
    public static final int BUTTON_EXPERIENCE = 340;
    public static final int BUTTON_FLUIDS = 341;

    private static final MachineLayout.Box FLUID_FILL = new MachineLayout.Box("tank", 44, 23, 15, 52);
    private static final MachineLayout.Box EXPERIENCE_FILL = new MachineLayout.Box("experience tank", 62, 23, 15, 52);
    private static final MachineLayout.Box ARROW = new MachineLayout.Box("progress arrow", 30, 78, 44, 14);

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
            case NO_ROOM -> data.get(DATA_TANK_FULL) != 0 ? "tank" : super.haltWord(why);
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

    /** Under the two tanks, which have the three rows over it. */
    @Override
    public MachineLayout.Box progressBox() {
        return ARROW;
    }

    // ------------------------------------------------------------------ fluids and experience

    /** What it took out of the world, and the experience of what it broke. */
    @Override
    public List<Tank> tanks() {
        FluidStack fluid = tankFluid();
        int amount = wide(DATA_EXPERIENCE_LO);
        FluidStack experience = amount <= 0 ? FluidStack.EMPTY : new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), amount);
        return List.of(new Tank(FLUID_FILL, fluid, fluid.getAmount(), tankCapacity(), BUTTON_TANK),
                new Tank(EXPERIENCE_FILL, experience, experience.getAmount(), tankCapacity(), BUTTON_EXPERIENCE));
    }

    @Override
    public boolean emptyHandOn(Tank tank) {
        return tank.button() == BUTTON_EXPERIENCE && Experience.pointsIn(tank.fluid()) > 0;
    }

    @Override
    public Component tankWord(Tank tank) {
        return Component.translatable("gui.actualgenerators.block_shifter.tank." + (tank.button() == BUTTON_EXPERIENCE ? "experience" : "fluids"));
    }

    public boolean takesFluids() {
        return data.get(DATA_FLUIDS) != 0;
    }

    /** What the switch is set to and what it does, as the machine is set to work. */
    public List<Component> fluidsTooltip() {
        return List.of(Component.translatable("gui.actualgenerators.block_shifter.fluids",
                        Component.translatable("gui.actualgenerators.auto." + (takesFluids() ? "on" : "off")))
                        .withStyle(takesFluids() ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.block_shifter.fluids.hint").withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.block_shifter.fluids.place").withStyle(ChatFormatting.GRAY));
    }

    /** The switch for fluids, between the Filters and the mode. */
    public MachineLayout.Box fluidsButton() {
        MachineLayout.Box mode = modeButton();
        return new MachineLayout.Box("fluids button", mode.x() - MachineLayout.PITCH, mode.y(), mode.width(), mode.height());
    }

    @Override
    public @Nullable Icons.Icon icon(MachineLayout.Box button) {
        return button.equals(fluidsButton()) ? takesFluids() ? Icons.FLUID : Icons.NO_FLUID : super.icon(button);
    }

    @Override
    public List<Turn> turns() {
        List<Turn> turns = super.turns();
        turns.add(Turn.eitherWay(fluidsButton(), BUTTON_FLUIDS, takesFluids()));
        return turns;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_FLUIDS) {
            machine.setTakesFluids(!machine.takesFluids());
            machine.turnedByHand();
            return true;
        }
        if (id == BUTTON_EXPERIENCE) {
            return getCarried().isEmpty() ? machine.drink(player) : moveFluidThroughCursor(player, machine.experienceTank(), machine.experienceTank());
        }
        return id == BUTTON_TANK ? moveFluidThroughCursor(player, machine.tank(), machine.tank()) : super.clickMenuButton(player, id);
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

    /** Nought while a place counts as more than one block: there is no figure for that. */
    public int blocksAtOnce() {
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
                case DATA_BATCH -> machine.blocksAtOnce();
                case DATA_FLUIDS -> machine.takesFluids() ? 1 : 0;
                case DATA_TANK_FULL -> machine.standsForItsTank() ? 1 : 0;
                case DATA_EXPERIENCE_LO -> low(machine.experienceTank().getFluidAmount());
                case DATA_EXPERIENCE_HI -> high(machine.experienceTank().getFluidAmount());
                default -> 0;
            };
        }
    }
}
