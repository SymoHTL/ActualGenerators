package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * An item, energy or fluid hatch's own window: the machine window with the hatch's slots, its
 * tank or the controller's energy bar in it, the controller's name on the first line and its
 * picture on the tab that opens its window ({@link HatchWindow}), and the side panel out at once
 * with the one auto toggle a directional hatch can use. Item and fluid hatches have a window of their
 * own, so the controller's has no slots and no tank.
 *
 * <p>The side panel is the hatch's faces: the same buttons every machine has, routed to the
 * hatch's own face and auto switches, a face that looks into the structure refused.
 *
 * <p>An item or fluid hatch has a slot for a Filter in the lower right corner, beside the button for
 * its sides: what passes it, and where. A line says what the Filter lets through, where the hatch's
 * own slots leave room for one. A hatch of a store holds nothing, so its window shows no slots; the
 * gauge of a fluid one shows what of the store it opens onto.
 */
public class HatchMenu extends MachineMenu<HatchBlockEntity> implements HatchWindow {
    /** What is in the tank and what it holds, two longs of four slots each: the hatch of a Stratum Tank shows the store's. */
    public static final int DATA_TANK_AMOUNT = BASE_DATA_SIZE;
    public static final int DATA_TANK_CAPACITY = BASE_DATA_SIZE + 4;
    /** The registry id of the fluid in the tank, so the client draws the right one. */
    public static final int DATA_TANK_FLUID_LO = BASE_DATA_SIZE + 8;
    public static final int DATA_TANK_FLUID_HI = BASE_DATA_SIZE + 9;
    /** The faces that look into the structure, one bit per relative side. */
    public static final int DATA_BLOCKED = BASE_DATA_SIZE + 10;
    /** The registry id of the controller's block, or air's. */
    public static final int DATA_CONTROLLER_LO = BASE_DATA_SIZE + 11;
    public static final int DATA_CONTROLLER_HI = BASE_DATA_SIZE + 12;
    /** FE an energy hatch lends the buffer: a long, four slots. */
    public static final int DATA_LENT = BASE_DATA_SIZE + 13;
    /** Whether the hatch opens onto a store and has nothing of its own to show. */
    public static final int DATA_DOOR = BASE_DATA_SIZE + 17;
    public static final int DATA_SIZE = BASE_DATA_SIZE + 18;

    /** The slots of an item hatch: a grid under the controller line, centred on the window's middle. */
    public static final int SLOT_Y = 41;
    private static final int SLOT_CENTRE_X = MachineLayout.MIDDLE_X + 1;
    private static final int ROWS = 3;
    /** The Filter's slot, at the end of the bottom row, where a machine has its redstone button. */
    public static final MachineLayout.Box FILTER_SLOT = new MachineLayout.Box("filter slot", MachineLayout.REDSTONE_BUTTON.x(),
            MachineLayout.row(ROWS), MachineLayout.PITCH, MachineLayout.PITCH);
    /** From here on a rate is written short, "12.5M": all its digits are wider than the line. */
    private static final int IN_FULL = 10_000_000;
    /** From this size on a tank's line counts buckets. */
    private static final int IN_BUCKETS = 100_000;

    /** Server side: reads live values straight off the hatch. */
    public HatchMenu(int containerId, Inventory playerInventory, HatchBlockEntity hatch) {
        this(containerId, playerInventory, hatch, new Data(hatch));
    }

    /** Client side: values arrive through the container data sync. */
    public HatchMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, HatchBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private HatchMenu(int containerId, Inventory playerInventory, HatchBlockEntity hatch, ContainerData data) {
        super(ModMenus.HATCH.get(), containerId, playerInventory, hatch, data);
    }

    @Override
    protected void addMachineSlots() {
        int slots = machine.items().getSlots();
        for (int slot = 0; slot < slots; slot++) {
            MachineLayout.Box frame = slotFrame(slots, slot);
            int x = frame.x() + 1;
            int y = frame.y() + 1;
            addSlot(machine.direction() == HatchDirection.OUTPUT
                    ? new OutputSlot(machine.items(), slot, x, y, () -> !isDoor())
                    : new HatchSlot(machine.items(), slot, x, y, () -> !isDoor()));
        }
        if (hasFilter()) {
            addSlot(new FilterSlot(machine.filter(), FILTER_SLOT.x() + 1, FILTER_SLOT.y() + 1));
        }
    }

    /** The frame of one of an item hatch's slots: as near to a square as three rows allow, a fourth would stand in the player's. */
    public static MachineLayout.Box slotFrame(int slots, int slot) {
        int columns = Math.max((int) Math.ceil(Math.sqrt(slots)), Math.ceilDiv(slots, ROWS));
        // Round the middle, but never over the buttons of the bottom row.
        int left = Math.min(SLOT_CENTRE_X - 1 - columns * MachineLayout.PITCH / 2, MachineLayout.CONFIG_BUTTON.x() - columns * MachineLayout.PITCH);
        return new MachineLayout.Box("slot " + slot, left + slot % columns * MachineLayout.PITCH, SLOT_Y - 1 + slot / columns * MachineLayout.PITCH,
                MachineLayout.PITCH, MachineLayout.PITCH);
    }

    /** Whether this hatch has a slot for a Filter: one that passes items or fluids. */
    public boolean hasFilter() {
        return kind() == HatchKind.ITEM || kind() == HatchKind.FLUID;
    }

    @Override
    protected int machineSlotCount() {
        return machine.items().getSlots() + (hasFilter() ? 1 : 0);
    }

    /**
     * Nothing goes into an output hatch by hand, a shift-click from the inventory included; but a
     * Filter goes into its slot in either, and among the cargo only when that is taken.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        int filter = machineSlotCount() - 1;
        if (hasFilter() && index > filter && slots.get(index).getItem().getItem() instanceof FilterItem
                && !slots.get(filter).hasItem()) {
            moveItemStackTo(slots.get(index).getItem(), filter, filter + 1, false);
            slots.get(index).setChanged();
            return ItemStack.EMPTY;
        }
        if (machine.direction() == HatchDirection.OUTPUT && index >= slots.size() - Inventory.INVENTORY_SIZE) {
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, index);
    }

    /**
     * An output hatch's slot: what the structure made can be taken, nothing can be put in, by hand
     * in the window either. The structure itself writes through the handler, never through a slot.
     */
    public static final class OutputSlot extends HatchSlot {
        OutputSlot(IItemHandler handler, int index, int x, int y, BooleanSupplier there) {
            super(handler, index, x, y, there);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /** One of the hatch's own slots; not there in the hatch of a store, which has none to use. */
    public static class HatchSlot extends MachineSlot {
        private final BooleanSupplier there;

        HatchSlot(IItemHandler handler, int index, int x, int y, BooleanSupplier there) {
            super(handler, index, x, y);
            this.there = there;
        }

        @Override
        public boolean isActive() {
            return there.getAsBoolean();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isActive() && super.mayPlace(stack);
        }
    }

    /** The slot for the pads' Filter. */
    public static final class FilterSlot extends MachineSlot {
        FilterSlot(IItemHandler handler, int x, int y) {
            super(handler, 0, x, y);
        }
    }

    @Override
    protected Block machineBlock() {
        return machine.getBlockState().getBlock();
    }

    public HatchKind kind() {
        return machine.kind();
    }

    /** Whether the hatch opens onto a store and holds nothing itself. */
    public boolean isDoor() {
        return data.get(DATA_DOOR) != 0;
    }

    /** Its name on the line. "Geothermal Fissure Tap" is too long for it, in German too, and is said in short; the tab's tooltip has the whole. */
    private Component shownName() {
        return controllerBlock() == ModBlocks.GEOTHERMAL_TAP.get()
                ? Component.translatable("gui.actualgenerators.hatch.geothermal_tap") : controllerName();
    }

    @Override
    public Block controllerBlock() {
        return BuiltInRegistries.BLOCK.byId(wide(DATA_CONTROLLER_LO));
    }

    /** FE an energy hatch lends the buffer; nothing on the plain grade or another kind. */
    public long lent() {
        return huge(DATA_LENT);
    }

    // ------------------------------------------------------------------ what the window shows

    /** An energy hatch shows the controller's buffer; the others have no energy in them. */
    @Override
    public boolean hasEnergyBar() {
        return kind() == HatchKind.ENERGY;
    }

    @Override
    public boolean hasTank() {
        return kind() == HatchKind.FLUID;
    }

    @Override
    public long tankCapacity() {
        return huge(DATA_TANK_CAPACITY);
    }

    /** From the synced amount and fluid, never the client's stale copy of the block. */
    @Override
    public FluidStack tankFluid() {
        Fluid fluid = BuiltInRegistries.FLUID.byId(wide(DATA_TANK_FLUID_LO));
        int amount = (int) Math.min(Integer.MAX_VALUE, tankAmount());
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    @Override
    public long tankAmount() {
        return huge(DATA_TANK_AMOUNT);
    }

    /** The panel is what the window is for: out at once. */
    @Override
    public boolean sidePanelOpenAtStart() {
        return true;
    }

    /** The hatch's kind and no other. */
    @Override
    public boolean supportsKind(TransferKind kind) {
        return kind == machine.transferKind();
    }

    /** One toggle: IN on an input hatch, OUT on an output one. The other could never do anything. */
    @Override
    public boolean showsAutoToggle(boolean push) {
        return push == (machine.direction() == HatchDirection.OUTPUT);
    }

    @Override
    public boolean sideBlocked(RelativeSide side) {
        return (data.get(DATA_BLOCKED) & (1 << side.ordinal())) != 0;
    }

    @Override
    public List<Component> readoutLines() {
        List<Component> lines = new ArrayList<>(3);
        lines.add(formed()
                ? shownName()
                : Component.translatable("gui.actualgenerators.hatch.no_structure").withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WRONG))));
        switch (kind()) {
            case FLUID -> {
                lines.add(passesLine());
                lines.add(isDoor()
                        ? Component.translatable("gui.actualgenerators.hatch.door.fluid", PadWindowText.buckets(tankAmount()))
                        : tankLine(tankAmount(), tankCapacity()));
            }
            case ENERGY -> {
                int passes = Math.max(0, energyRate());
                lines.add(Component.translatable("gui.actualgenerators.hatch.flow", passes < IN_FULL ? TextWidth.number(passes) : Numbers.scaled(passes)));
                if (lent() > 0) {
                    lines.add(Component.translatable("gui.actualgenerators.hatch.lends", TextWidth.number(lent())));
                }
            }
            case ITEM -> {
                // With slots down the middle there is no room for it: the Filter's tooltip says the same.
                if (isDoor()) {
                    lines.add(passesLine());
                    lines.add(Component.translatable("gui.actualgenerators.hatch.door."
                            + BuiltInRegistries.BLOCK.getKey(controllerBlock()).getPath() + "." + machine.direction().id()));
                }
            }
            case REDSTONE -> {
            }
        }
        return lines;
    }

    private Component passesLine() {
        return Component.translatable("gui.actualgenerators.hatch.passes." + machine.direction().id(), filterLine());
    }

    /** What is in its tank: in millibuckets, in a large grade's in buckets, never more of them than are in it. */
    private static Component tankLine(long amount, long capacity) {
        return capacity < IN_BUCKETS
                ? Component.translatable("gui.actualgenerators.hatch.tank", TextWidth.number(amount), TextWidth.number(capacity))
                : Component.translatable("gui.actualgenerators.hatch.tank.buckets", Numbers.trimmed(amount / 100 / 10.0, 1), Numbers.trimmed(capacity / 100 / 10.0, 1));
    }

    /** What passes this hatch: everything, the one thing its Filter names, or what is on the list. */
    public Component filterLine() {
        PadAction action = machine.filterCounts();
        List<FilterContents.Entry> named = FilterItem.contents(slots.get(machineSlotCount() - 1).getItem()).entries().stream()
                .filter(entry -> entry.on(action) && entry.isAbout(kind() == HatchKind.FLUID ? TransferKind.FLUID : TransferKind.ITEM))
                .toList();
        if (named.isEmpty()) {
            return Component.translatable("gui.actualgenerators.hatch.filter.all");
        }
        FilterContents.Entry first = named.getFirst();
        return named.size() == 1 && !first.blacklist() && !first.isGroup()
                ? Component.translatable("gui.actualgenerators.hatch.filter.only", first.pictureName())
                : Component.translatable("gui.actualgenerators.hatch.filter.listed");
    }

    @Override
    protected int[] lineTops() {
        return MachineLayout.BESIDE_SLOTS_Y;
    }

    /** The panel for the sides hangs under the controller's tab, there or not: it never moves while the window is open. */
    @Override
    public MachineLayout.Box sidePanel() {
        return MachineLayout.SIDE_PANEL_UNDER_TAB;
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        return List.of(CONTROLLER_TAB);
    }

    // ------------------------------------------------------------------ buttons

    /** A hatch's face is off or open its one way. */
    @Override
    public List<IoMode> sideChoices() {
        return List.of(IoMode.DISABLED, machine.direction().mode());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CONTROLLER) {
            HatchWindow.openController(player, machine);
            return true;
        }
        // A hatch's face has two states, so a right click does what a left one does.
        int sideButton = sideIndex(id);
        if (sideButton >= 0 && sideButton < TransferKind.material().length * RelativeSide.all().length) {
            TransferKind kind = TransferKind.byOrdinal(sideButton / RelativeSide.all().length);
            RelativeSide side = RelativeSide.byOrdinal(sideButton % RelativeSide.all().length);
            if (kind != machine.transferKind() || machine.blocked(side)) {
                return false;
            }
            machine.toggleSide(side);
            return true;
        }
        int autoButton = id - BUTTON_AUTO_START;
        if (autoButton >= 0 && autoButton < TransferKind.material().length * 2) {
            boolean push = autoButton % 2 == 1;
            if (TransferKind.byOrdinal(autoButton / 2) != machine.transferKind() || !showsAutoToggle(push)) {
                return false;
            }
            machine.toggleAuto();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /** Live view of the hatch, read by the server and mirrored to the client each tick. */
    private static final class Data extends MachineData<HatchBlockEntity> {
        Data(HatchBlockEntity hatch) {
            super(hatch, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            if (index >= DATA_LENT && index < DATA_LENT + 4) {
                return pieceOf(machine.energyBonus(), DATA_LENT, index);
            }
            if (index >= DATA_TANK_AMOUNT && index <= DATA_TANK_FLUID_HI) {
                return tank(index);
            }
            return switch (index) {
                case DATA_BLOCKED -> machine.blockedMask();
                case DATA_CONTROLLER_LO -> low(HatchWindow.idOf(machine));
                case DATA_CONTROLLER_HI -> high(HatchWindow.idOf(machine));
                case DATA_DOOR -> machine.isBareDoor() ? 1 : 0;
                default -> 0;
            };
        }

        /** The hatch's own tank, or of the store behind it the first fluid the Filter lets through. */
        private int tank(int index) {
            IFluidHandler store = machine.isBareDoor() ? machine.storeFluids() : null;
            FluidStack fluid = store == null ? machine.tank().getFluid() : machine.firstLet(store);
            if (index < DATA_TANK_CAPACITY) {
                return pieceOf(store == null ? fluid.getAmount() : machine.storeAmount(store, fluid), DATA_TANK_AMOUNT, index);
            }
            if (index < DATA_TANK_FLUID_LO) {
                return pieceOf(store == null ? machine.tank().getCapacity() : machine.storeCapacity(store), DATA_TANK_CAPACITY, index);
            }
            int id = fluid.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluid.getFluid());
            return index == DATA_TANK_FLUID_LO ? low(id) : high(id);
        }
    }
}
