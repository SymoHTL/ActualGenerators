package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.IoMode;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.item.ItemStack;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * An item, energy or fluid hatch's own window: the machine window with the hatch's slots, its
 * tank or the controller's energy bar in it, the controller's name on the first line (a click
 * opens the controller's window), and the side panel out at once with the one auto toggle a
 * directional hatch can use. Symo's ask, 2026-09-09: the hatches item and fluid need their own
 * UI, and the controller's window loses its slots and its tank.
 *
 * <p>The side panel is the hatch's faces: the same buttons every machine has, routed to the
 * hatch's own face and auto switches, a face that looks into the structure refused.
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
    public static final int DATA_SIZE = BASE_DATA_SIZE + 14;

    /** Opens the controller's window, while a formed controller stands behind the hatch. */
    public static final int BUTTON_CONTROLLER = 700;

    /** The slots of an item hatch: a grid under the controller line, centred on the window's middle. */
    public static final int SLOT_Y = 36;
    private static final int SLOT_CENTRE_X = 80;

    /** Server side: reads live values straight off the hatch. */
    public HatchMenu(int containerId, Inventory playerInventory, HatchBlockEntity hatch) {
        this(containerId, playerInventory, hatch, new Data(hatch));
    }

    /** Client side: values arrive through the container data sync. */
    public HatchMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readHatch(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private HatchMenu(int containerId, Inventory playerInventory, HatchBlockEntity hatch, ContainerData data) {
        super(ModMenus.HATCH.get(), containerId, playerInventory, hatch, data);
    }

    private static HatchBlockEntity readHatch(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new IllegalStateException("no hatch at " + pos);
    }

    @Override
    protected void addMachineSlots() {
        int slots = machine.items().getSlots();
        if (slots == 0) {
            return;
        }
        int columns = (int) Math.ceil(Math.sqrt(slots));
        int left = SLOT_CENTRE_X - columns * 9;
        for (int slot = 0; slot < slots; slot++) {
            int x = left + (slot % columns) * 18;
            int y = SLOT_Y + (slot / columns) * 18;
            addSlot(machine.direction() == HatchDirection.OUTPUT
                    ? new OutputSlot(machine.items(), slot, x, y)
                    : new MachineSlot(machine.items(), slot, x, y));
        }
    }

    @Override
    protected int machineSlotCount() {
        return machine.items().getSlots();
    }

    /** A hatch has no redstone mode: its auto toggle is the whole switch. */
    @Override
    public boolean hasRedstoneButton() {
        return false;
    }

    /** Nothing goes into an output hatch by hand, a shift-click from the inventory included. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (machine.direction() == HatchDirection.OUTPUT && index >= slots.size() - Inventory.INVENTORY_SIZE) {
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, index);
    }

    /**
     * An output hatch's slot: what the structure made can be taken, nothing can be put in
     * (Symo, 2026-09-11, on a hand putting things into an output hatch: "the user does it over
     * the GUI? wtf"). The structure itself writes through the handler, never through a slot.
     */
    public static final class OutputSlot extends MachineSlot {
        public OutputSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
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

    /** The controller's name, for the first line; empty while nothing stands. */
    public Component controllerName() {
        return formed() ? BuiltInRegistries.BLOCK.byId(wide(DATA_CONTROLLER_LO)).getName() : Component.empty();
    }

    /** FE an energy hatch lends the buffer; nothing on the plain grade or another kind. */
    public long lent() {
        return huge(DATA_LENT);
    }

    // ------------------------------------------------------------------ what the window shows

    /** Nothing to ramp: a hatch does no work of its own. */
    @Override
    public boolean hasRamp() {
        return false;
    }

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
        int amount = wide(DATA_TANK_AMOUNT_LO);
        Fluid fluid = BuiltInRegistries.FLUID.byId(wide(DATA_TANK_FLUID_LO));
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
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
                ? controllerName().copy().withStyle(ChatFormatting.DARK_BLUE, ChatFormatting.UNDERLINE)
                : Component.translatable("gui.actualgenerators.hatch.no_structure").withStyle(ChatFormatting.DARK_RED));
        switch (kind()) {
            case FLUID -> lines.add(Component.translatable("gui.actualgenerators.hatch.tank",
                    TextWidth.number(tankFluid().getAmount()), TextWidth.number(tankCapacity())));
            case ENERGY -> {
                int rate = energyRate();
                lines.add(rate > 0
                        ? Component.translatable("gui.actualgenerators.rate.generating", TextWidth.number(rate))
                        : Component.translatable("gui.actualgenerators.rate.idle"));
                if (lent() > 0) {
                    lines.add(Component.translatable("gui.actualgenerators.hatch.lends", TextWidth.number(lent())));
                }
            }
            case ITEM, REDSTONE -> {
            }
        }
        return lines;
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
                BlockPos at = controller.getBlockPos();
                server.openMenu(provider, buffer -> buffer.writeBlockPos(at));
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
            MultiblockControllerBlockEntity controller = machine.controller();
            int controllerId = controller == null ? 0 : BuiltInRegistries.BLOCK.getId(controller.getBlockState().getBlock());
            return switch (index) {
                case DATA_TANK_AMOUNT_LO -> low(machine.tank().getFluidAmount());
                case DATA_TANK_AMOUNT_HI -> high(machine.tank().getFluidAmount());
                case DATA_TANK_CAPACITY_LO -> low(machine.tank().getCapacity());
                case DATA_TANK_CAPACITY_HI -> high(machine.tank().getCapacity());
                case DATA_TANK_FLUID_LO -> low(BuiltInRegistries.FLUID.getId(machine.tank().getFluid().getFluid()));
                case DATA_TANK_FLUID_HI -> high(BuiltInRegistries.FLUID.getId(machine.tank().getFluid().getFluid()));
                case DATA_BLOCKED -> machine.blockedMask();
                case DATA_FORMED -> controller != null ? 1 : 0;
                case DATA_CONTROLLER_LO -> low(controllerId);
                case DATA_CONTROLLER_HI -> high(controllerId);
                default -> 0;
            };
        }
    }
}
