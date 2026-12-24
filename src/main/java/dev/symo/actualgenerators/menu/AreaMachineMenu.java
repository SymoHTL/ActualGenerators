package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * The window of a machine that works in a box of the world: the chassis every machine has, a
 * button for what the machine does where it can do more than one thing, and a tab that opens the
 * box, its three lengths and how far it stands from the machine (Symo, 2026-12-22: "they all have
 * configurable ranges (x,y,z)").
 *
 * <p>A step is a menu button; the server keeps the number inside what the tier allows and the
 * window draws what came back. Only the eye is the client's: the outline in the world is a
 * picture for whoever looks at it.
 */
public abstract class AreaMachineMenu<T extends AreaMachineBlockEntity> extends MachineMenu<T> {
    /** The area's six numbers, in {@link WorkArea#number}'s order; an offset may be negative. */
    public static final int DATA_AREA = BASE_DATA_SIZE;
    /** The longest edge the tier allows. */
    public static final int DATA_EDGE = DATA_AREA + WorkArea.NUMBERS;
    public static final int DATA_MODE = DATA_EDGE + 1;
    public static final int DATA_PROGRESS_PERMILLE = DATA_MODE + 1;
    public static final int DATA_TANK_AMOUNT_LO = DATA_PROGRESS_PERMILLE + 1;
    public static final int DATA_TANK_AMOUNT_HI = DATA_TANK_AMOUNT_LO + 1;
    public static final int DATA_TANK_CAPACITY_LO = DATA_TANK_AMOUNT_HI + 1;
    public static final int DATA_TANK_CAPACITY_HI = DATA_TANK_CAPACITY_LO + 1;
    /** The registry id of the fluid in the tank, so the client draws the right one. */
    public static final int DATA_TANK_FLUID_LO = DATA_TANK_CAPACITY_HI + 1;
    public static final int DATA_TANK_FLUID_HI = DATA_TANK_FLUID_LO + 1;
    public static final int AREA_DATA_SIZE = DATA_TANK_FLUID_HI + 1;

    /** Steps are {@code BUTTON_AREA_START + number * 4 + (up ? 0 : 1) + (big ? 2 : 0)}; see {@link #areaButton}. */
    public static final int BUTTON_AREA_START = 300;
    private static final int STEPS_PER_NUMBER = 4;
    /** The mode one back: a right click on the button {@link #BUTTON_TOGGLE_MODE} is a left click on. */
    public static final int BUTTON_MODE_BACK = 330;
    /** What a step with Shift or the right button moves a number by. */
    public static final int BIG_STEP = 4;

    // --- the popover the tab opens ---
    /** Over the slots and the bottom row, clear of the window's name and of the status line. */
    public static final MachineLayout.Box AREA_PANEL = new MachineLayout.Box("area panel", 4, 16, 168, 83);
    public static final MachineLayout.Box AREA_EYE_BUTTON = new MachineLayout.Box("area eye button", 9, 19, 18, 18);
    private static final MachineLayout.Box AREA_TITLE = new MachineLayout.Box("area title", 31, 21, 136, 9);
    private static final int ROW_TOP = 41;
    private static final int ROW_PITCH = 18;
    private static final int SIZE_X = 82;
    private static final int SIZE_WIDTH = 40;
    private static final int OFFSET_X = 124;
    private static final int OFFSET_WIDTH = 44;
    private static final int HEADER_Y = 32;
    /** What the arrows take off a stepper's right end. */
    private static final int ARROWS = 10;
    private static final String[] AXES = {"x", "y", "z"};

    protected AreaMachineMenu(MenuType<?> type, int containerId, Inventory playerInventory, T machine, ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
    }

    /** The machine a client's window is about. */
    protected static <M extends AreaMachineBlockEntity> M read(Class<M> type, Inventory playerInventory,
                                                              RegistryFriendlyByteBuf extraData) {
        BlockPos pos = extraData.readBlockPos();
        if (type.isInstance(playerInventory.player.level().getBlockEntity(pos))) {
            return type.cast(playerInventory.player.level().getBlockEntity(pos));
        }
        throw new IllegalStateException("no " + type.getSimpleName() + " at " + pos);
    }

    // ------------------------------------------------------------------ the area

    public int areaNumber(int index) {
        return data.get(DATA_AREA + index);
    }

    public WorkArea area() {
        int[] numbers = new int[WorkArea.NUMBERS];
        for (int index = 0; index < numbers.length; index++) {
            numbers[index] = areaNumber(index);
        }
        return WorkArea.of(numbers);
    }

    public int edge() {
        return data.get(DATA_EDGE);
    }

    /** Whether a step that way moves the number: an arrow is drawn only while it does. */
    public boolean canStep(int index, boolean up) {
        int least = index < 3 ? 1 : -edge();
        return up ? areaNumber(index) < edge() : areaNumber(index) > least;
    }

    public static int areaButton(int index, boolean up, boolean big) {
        return BUTTON_AREA_START + index * STEPS_PER_NUMBER + (up ? 0 : 1) + (big ? 2 : 0);
    }

    /** "33×33×33": the three lengths as one word, x, y and z in that order. */
    public static String lengths(WorkArea area) {
        return Numbers.sides(area.sizeX(), area.sizeY(), area.sizeZ());
    }

    /** The readout's line about the area. */
    protected Component areaLine() {
        return Component.translatable("gui.actualgenerators.area", lengths(area()));
    }

    // ------------------------------------------------------------------ what the machine does

    public int mode() {
        return Math.floorMod(data.get(DATA_MODE), modeChoices());
    }

    @Override
    public boolean hasModeButton() {
        return modeChoices() > 1;
    }

    @Override
    public MachineLayout.Box modeButton() {
        return MachineLayout.MODE_BUTTON_BY_THE_RAMP;
    }

    @Override
    public int modeChoices() {
        return machine.modes().size();
    }

    @Override
    public int modePress(boolean back) {
        return back ? BUTTON_MODE_BACK : BUTTON_TOGGLE_MODE;
    }

    /** The pictures of the machine's modes, in {@link AreaMachineBlockEntity#modes()}'s order. */
    protected List<Icons.Icon> modeIcons() {
        return List.of();
    }

    @Override
    @Nullable
    protected Icons.Icon modeIcon() {
        return modeIcons().get(mode());
    }

    /** What a mode does, in a line. */
    public Component modeName(int mode) {
        return Component.translatable("gui.actualgenerators.area.mode." + machine.modes().get(mode));
    }

    @Override
    @Nullable
    public Icons.Icon icon(MachineLayout.Box button) {
        return button.equals(AREA_EYE_BUTTON) ? Icons.EYE : super.icon(button);
    }

    // ------------------------------------------------------------------ progress and the tank

    @Override
    public double progress() {
        return data.get(DATA_PROGRESS_PERMILLE) / (double) PERMILLE;
    }

    @Override
    public boolean hasTank() {
        return machine.tank() != null;
    }

    @Override
    public int tankCapacity() {
        return wide(DATA_TANK_CAPACITY_LO);
    }

    @Override
    public FluidStack tankFluid() {
        int amount = wide(DATA_TANK_AMOUNT_LO);
        Fluid fluid = BuiltInRegistries.FLUID.byId(wide(DATA_TANK_FLUID_LO));
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    // ------------------------------------------------------------------ the tier

    /** A tier buys these machines a larger area and nothing else. */
    @Override
    public List<Component> tierLines(MachineTier tier) {
        Component area = Component.translatable("gui.actualgenerators.upgrades.buys.area", Numbers.grouped(AreaMachineBlockEntity.edge(tier)))
                .withStyle(style -> style.withColor(tier == MachineTier.NONE ? MUTED_COLOUR : BUYS_COLOUR));
        return tier == MachineTier.NONE
                ? List.of(Component.translatable("gui.actualgenerators.upgrades.tier"), nothingFitted(), area)
                : List.of(Component.translatable("gui.actualgenerators.tier.slot", tier.displayName()), area);
    }

    @Override
    public List<Component> tierEffects(MachineTier tier) {
        return List.of(Component.translatable("gui.actualgenerators.tier.area", Numbers.grouped(AreaMachineBlockEntity.edge(tier))));
    }

    // ------------------------------------------------------------------ slots

    /** A faded picture in an empty slot, and what the slot is for. */
    public record Hint(ItemStack picture, Component text) {
    }

    /** What an empty slot of the machine's own says it is for; null for one that needs no word. */
    @Nullable
    public Hint hint(Slot slot) {
        return null;
    }

    /** Three by three of what the machine took, from its top left slot. */
    protected void addOutputGrid(int left, int top) {
        for (int index = 0; index < machine.outputHandler().getSlots(); index++) {
            addSlot(new ResultSlot(machine.outputHandler(), index, left + index % 3 * 18, top + index / 3 * 18));
        }
    }

    /** Taken out of, never put into. */
    private static class ResultSlot extends MachineSlot {
        ResultSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /**
     * A slot only one of the machine's modes uses: there while that mode is on, and while
     * something still lies in it, so nothing is ever behind a slot nobody sees.
     */
    protected static class WorkSlot extends MachineSlot {
        private final BooleanSupplier used;

        WorkSlot(IItemHandler handler, int index, int x, int y, BooleanSupplier used) {
            super(handler, index, x, y);
            this.used = used;
        }

        @Override
        public boolean isActive() {
            return used.getAsBoolean() || hasItem();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return used.getAsBoolean() && super.mayPlace(stack);
        }
    }

    // ------------------------------------------------------------------ the popover

    @Override
    public List<MachineLayout.Box> extraChrome() {
        return List.of(MachineLayout.AREA_TAB);
    }

    /** Where one of the six numbers stands in the popover: a row for each axis, the length and then the offset. */
    public static MachineLayout.Box stepperBox(int index) {
        boolean size = index < 3;
        return new MachineLayout.Box("area " + AXES[index % 3] + (size ? " length" : " offset"), size ? SIZE_X : OFFSET_X,
                ROW_TOP + index % 3 * ROW_PITCH, size ? SIZE_WIDTH : OFFSET_WIDTH, ROW_PITCH);
    }

    /** The arrow of a stepper that a click hits: up on top, down under it. */
    public static MachineLayout.Box arrowBox(int index, boolean up) {
        MachineLayout.Box stepper = stepperBox(index);
        return new MachineLayout.Box(stepper.name() + (up ? " up" : " down"), stepper.x() + stepper.width() - ARROWS + 1,
                stepper.y() + (up ? 1 : 9), 8, 8);
    }

    /** Every word of the popover in its box, with the numbers as they are now. */
    public List<PadWindowText.Line> areaLines() {
        return areaLines(area(), edge());
    }

    public static List<PadWindowText.Line> areaLines(WorkArea area, int edge) {
        List<PadWindowText.Line> lines = new ArrayList<>();
        lines.add(PadWindowText.line(AREA_TITLE, PadWindowText.Tone.TEXT,
                Component.translatable("gui.actualgenerators.area.title", Numbers.grouped(edge))));
        lines.add(PadWindowText.line(new MachineLayout.Box("area length header", SIZE_X, HEADER_Y, SIZE_WIDTH, 8),
                PadWindowText.Tone.MUTED, Component.translatable("gui.actualgenerators.area.length")));
        lines.add(PadWindowText.line(new MachineLayout.Box("area offset header", OFFSET_X, HEADER_Y, OFFSET_WIDTH, 8),
                PadWindowText.Tone.MUTED, Component.translatable("gui.actualgenerators.area.offset")));
        for (int axis = 0; axis < AXES.length; axis++) {
            lines.add(PadWindowText.line(new MachineLayout.Box("area " + AXES[axis] + " name", 9,
                            ROW_TOP + axis * ROW_PITCH + 5, SIZE_X - 10, 8), PadWindowText.Tone.TEXT,
                    Component.translatable("gui.actualgenerators.area.axis." + AXES[axis])));
        }
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            MachineLayout.Box stepper = stepperBox(index);
            int number = area.number(index);
            lines.add(PadWindowText.line(PadWindowText.part(stepper, "number", 5, 5, stepper.width() - 5 - ARROWS, 8),
                    PadWindowText.Tone.INK,
                    Component.literal(index < 3 ? Numbers.grouped(number) : String.format(Locale.ROOT, "%+d", number))));
        }
        return lines;
    }

    // ------------------------------------------------------------------ buttons

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_MODE || id == BUTTON_MODE_BACK) {
            if (!hasModeButton()) {
                return false;
            }
            machine.setMode(machine.mode() + (id == BUTTON_MODE_BACK ? -1 : 1));
            return true;
        }
        int step = id - BUTTON_AREA_START;
        if (step >= 0 && step < WorkArea.NUMBERS * STEPS_PER_NUMBER) {
            int index = step / STEPS_PER_NUMBER;
            boolean up = (step & 1) == 0;
            if (!canStep(index, up)) {
                return false;
            }
            int by = (step & 2) == 0 ? 1 : BIG_STEP;
            machine.setAreaNumber(index, machine.area().number(index) + (up ? by : -by));
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    protected static class AreaData<M extends AreaMachineBlockEntity> extends MachineData<M> {
        protected AreaData(M machine) {
            this(machine, AREA_DATA_SIZE);
        }

        protected AreaData(M machine, int size) {
            super(machine, size);
        }

        /** Values one of the machines has to itself, at indices from {@link #AREA_DATA_SIZE} up. */
        protected int own(int index) {
            return 0;
        }

        @Override
        protected final int extra(int index) {
            if (index < DATA_EDGE) {
                return machine.area().number(index - DATA_AREA);
            }
            return switch (index) {
                case DATA_EDGE -> machine.edge();
                case DATA_MODE -> machine.mode();
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_TANK_AMOUNT_LO -> low(held().getAmount());
                case DATA_TANK_AMOUNT_HI -> high(held().getAmount());
                case DATA_TANK_CAPACITY_LO -> low(machine.tank() == null ? 0 : machine.tank().getCapacity());
                case DATA_TANK_CAPACITY_HI -> high(machine.tank() == null ? 0 : machine.tank().getCapacity());
                case DATA_TANK_FLUID_LO -> low(BuiltInRegistries.FLUID.getId(held().getFluid()));
                case DATA_TANK_FLUID_HI -> high(BuiltInRegistries.FLUID.getId(held().getFluid()));
                default -> own(index);
            };
        }

        private FluidStack held() {
            return machine.tank() == null ? FluidStack.EMPTY : machine.tank().getFluid();
        }
    }
}
