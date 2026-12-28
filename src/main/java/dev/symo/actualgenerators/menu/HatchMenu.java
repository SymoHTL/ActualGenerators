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
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 *
 * <p>The side panel is the hatch's faces: the same buttons every machine has, routed to the
 * hatch's own face and auto switches, a face that looks into the structure refused.
 *
 * <p>An item or fluid hatch has the Filter slot at the left, and beside or under it a line that says
 * what the Filter lets through. A hatch of a store holds nothing, so its window shows no slots; the
 * gauge of a fluid one shows what of the store it opens onto.
 */
public class HatchMenu extends MachineMenu<HatchBlockEntity> {
    public static final int DATA_TANK_AMOUNT_LO = BASE_DATA_SIZE;
    public static final int DATA_TANK_AMOUNT_HI = BASE_DATA_SIZE + 1;
    public static final int DATA_TANK_CAPACITY_LO = BASE_DATA_SIZE + 2;
    public static final int DATA_TANK_CAPACITY_HI = BASE_DATA_SIZE + 3;
    /** The registry id of the fluid in the tank, so the client draws the right one. */
    public static final int DATA_TANK_FLUID_LO = BASE_DATA_SIZE + 4;
    public static final int DATA_TANK_FLUID_HI = BASE_DATA_SIZE + 5;
    /** The faces that look into the structure, one bit per relative side. */
    public static final int DATA_BLOCKED = BASE_DATA_SIZE + 6;
    /** Whether a formed controller stands behind the hatch. */
    public static final int DATA_FORMED = BASE_DATA_SIZE + 7;
    /** The registry id of the controller's block, for its name on the first line. */
    public static final int DATA_CONTROLLER_LO = BASE_DATA_SIZE + 8;
    public static final int DATA_CONTROLLER_HI = BASE_DATA_SIZE + 9;
    /** FE an energy hatch lends the buffer: a long, four slots. */
    public static final int DATA_LENT = BASE_DATA_SIZE + 10;
    /** Whether the hatch opens onto a store and has nothing of its own to show. */
    public static final int DATA_DOOR = BASE_DATA_SIZE + 14;
    public static final int DATA_SIZE = BASE_DATA_SIZE + 15;

    /** Opens the controller's window, while a formed controller stands behind the hatch. */
    public static final int BUTTON_CONTROLLER = 700;

    /** The slots of an item hatch: a grid under the controller line, centred on the window's middle. */
    public static final int SLOT_Y = 41;
    private static final int SLOT_CENTRE_X = MachineLayout.MIDDLE_X + 1;
    private static final int ROWS = 3;
    /** The Filter slot, left of them, and the line beside it where no slots of the hatch's stand. */
    public static final int FILTER_SLOT_X = 8;
    /** From here on a rate is written short, "12.5M": all its digits are wider than the line. */
    private static final int IN_FULL = 10_000_000;
    /** From this size on a tank's line counts buckets. */
    private static final int IN_BUCKETS = 100_000;
    private static final MachineLayout.Box FILTER_LINE = new MachineLayout.Box("filter line", 30, SLOT_Y + 4,
            MachineLayout.ENERGY_FILL.x() - 1 - 30, MachineLayout.LINE_HEIGHT);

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
        // As near to a square as three rows allow: a fourth would stand in the player's inventory.
        int columns = Math.max(1, Math.max((int) Math.ceil(Math.sqrt(slots)), Math.ceilDiv(slots, ROWS)));
        int left = SLOT_CENTRE_X - columns * 9;
        for (int slot = 0; slot < slots; slot++) {
            int x = left + (slot % columns) * 18;
            int y = SLOT_Y + (slot / columns) * 18;
            addSlot(machine.direction() == HatchDirection.OUTPUT
                    ? new OutputSlot(machine.items(), slot, x, y, () -> !isDoor())
                    : new HatchSlot(machine.items(), slot, x, y, () -> !isDoor()));
        }
        if (hasFilter()) {
            addSlot(new FilterSlot(machine.filter(), FILTER_SLOT_X, SLOT_Y));
        }
    }

    /** Whether this hatch has a slot for a Filter: one that passes items or fluids. */
    public boolean hasFilter() {
        return kind() == HatchKind.ITEM || kind() == HatchKind.FLUID;
    }

    @Override
    protected int machineSlotCount() {
        return machine.items().getSlots() + (hasFilter() ? 1 : 0);
    }

    /** A hatch has no redstone mode: its auto toggle is the whole switch. */
    @Override
    public boolean hasRedstoneButton() {
        return false;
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

    /** Whether a formed controller stands behind the hatch, as the server sees it. */
    public boolean formed() {
        return data.get(DATA_FORMED) != 0;
    }

    /** Whether the hatch opens onto a store and holds nothing itself. */
    public boolean isDoor() {
        return data.get(DATA_DOOR) != 0;
    }

    /** The controller's name, for the first line; empty while nothing stands. */
    public Component controllerName() {
        return formed() ? controllerBlock().getName() : Component.empty();
    }

    private Component shownName() {
        return controllerBlock() == ModBlocks.GEOTHERMAL_TAP.get()
                ? Component.translatable("gui.actualgenerators.hatch.geothermal_tap") : controllerName();
    }

    /** The controller it works for, while it stands in a shell. */
    private Block controllerBlock() {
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
    public int tankCapacity() {
        return wide(DATA_TANK_CAPACITY_LO);
    }

    /** The tank's contents from the synced amount and fluid, never the client's stale copy of the block. */
    @Override
    public FluidStack tankFluid() {
        return fluid(DATA_TANK_FLUID_LO, DATA_TANK_AMOUNT_LO);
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
                ? shownName().copy().withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WAY_IN)).withUnderlined(true))
                : Component.translatable("gui.actualgenerators.hatch.no_structure").withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WRONG))));
        switch (kind()) {
            case FLUID -> {
                lines.add(filterLine());
                lines.add(isDoor()
                        ? Component.translatable("gui.actualgenerators.hatch.door.fluid", PadWindowText.buckets(tankFluid().getAmount()))
                        : tankLine(tankFluid().getAmount(), tankCapacity()));
            }
            case ENERGY -> {
                int passes = Math.max(0, energyRate());
                lines.add(Component.translatable("gui.actualgenerators.hatch.flow", passes < IN_FULL ? TextWidth.number(passes) : Numbers.scaled(passes)));
                if (lent() > 0) {
                    lines.add(Component.translatable("gui.actualgenerators.hatch.lends", TextWidth.number(lent())));
                }
            }
            case ITEM -> {
                // With slots down the middle there is no room for it: the slot's tooltip says the same.
                if (isDoor()) {
                    lines.add(filterLine());
                    lines.add(Component.translatable("gui.actualgenerators.hatch.door."
                            + BuiltInRegistries.BLOCK.getKey(controllerBlock()).getPath() + "." + machine.direction().id()));
                }
            }
            case REDSTONE -> {
            }
        }
        return lines;
    }

    /** What is in its tank: in millibuckets, in a large grade's in buckets, never more of them than are in it. */
    private static Component tankLine(int amount, int capacity) {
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

    /** The second line stands beside the Filter slot, whose row it is. */
    @Override
    public MachineLayout.Box readoutBox(int line) {
        if (line != 1 || !hasFilter()) {
            return super.readoutBox(line);
        }
        int right = hasTank() ? MachineLayout.TANK_FILL.x() - 1 : FILTER_LINE.x() + FILTER_LINE.width();
        return new MachineLayout.Box(FILTER_LINE.name(), FILTER_LINE.x(), FILTER_LINE.y(), right - FILTER_LINE.x(), FILTER_LINE.height());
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
            MultiblockControllerBlockEntity controller = machine.controller();
            if (controller instanceof MenuProvider provider && player instanceof ServerPlayer server) {
                server.openMenu(provider);
            }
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
            if (index >= DATA_TANK_AMOUNT_LO && index <= DATA_TANK_FLUID_HI) {
                return tank(index);
            }
            MultiblockControllerBlockEntity controller = machine.controller();
            int controllerId = controller == null ? 0 : BuiltInRegistries.BLOCK.getId(controller.getBlockState().getBlock());
            return switch (index) {
                case DATA_BLOCKED -> machine.blockedMask();
                case DATA_FORMED -> controller != null ? 1 : 0;
                case DATA_CONTROLLER_LO -> low(controllerId);
                case DATA_CONTROLLER_HI -> high(controllerId);
                case DATA_DOOR -> machine.isBareDoor() ? 1 : 0;
                default -> 0;
            };
        }

        /** The hatch's own tank, or of the store behind it the first fluid the Filter lets through. */
        private int tank(int index) {
            IFluidHandler store = machine.isBareDoor() ? machine.storeFluids() : null;
            FluidStack fluid = store == null ? machine.tank().getFluid() : machine.firstLet(store);
            int capacity = store == null ? machine.tank().getCapacity() : machine.storeCapacity(store);
            int id = fluid.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluid.getFluid());
            return switch (index) {
                case DATA_TANK_AMOUNT_LO -> low(fluid.getAmount());
                case DATA_TANK_AMOUNT_HI -> high(fluid.getAmount());
                case DATA_TANK_CAPACITY_LO -> low(capacity);
                case DATA_TANK_CAPACITY_HI -> high(capacity);
                case DATA_TANK_FLUID_LO -> low(id);
                default -> high(id);
            };
        }
    }
}
