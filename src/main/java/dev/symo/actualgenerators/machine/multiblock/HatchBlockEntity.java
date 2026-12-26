package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.PerTickDoors;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.storage.LayeredTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The block entity behind a hatch: a machine chassis with the structure's door in it.
 *
 * <p>An item hatch holds its own slots and a fluid hatch its own tank, GregTech's way (Symo,
 * 2026-09-09: "the hatches item and fluid NEED to have their own UI because i cant even input
 * coal without automations and i dont want to be able to do it over the main UI since the player
 * could add basically 50 hatches to every multiblock"): the controller gathers its charge out of
 * every input hatch's slots and drops its products into any output hatch's, and the controller's
 * window has no slots and no tank of its own. An energy hatch holds nothing; it hands out the
 * controller's buffer, looked up on every call, and lends the buffer what its grade says. The
 * grade of an item or fluid hatch is how many slots it has and how much they hold, or how big
 * its tank is ({@code ServerConfig}'s per-tier lists). A hatch of a store holds nothing either: the
 * store itself is what lies behind it ({@link HatchDoors}).
 *
 * <p>An item or fluid hatch has a slot for the pads' Filter ("hatches should be able to specify which
 * fluids they output/insert", Symo, 2026-12-22): nothing the Filter refuses gets into the hatch, from
 * outside or out of the structure, and nothing it refuses goes through a store's.
 *
 * <p>Being a machine, a hatch has the machine's faces: a {@link SideConfig} relative to the way
 * it was placed, every face open the hatch's own way or off, set up in the same side panel every
 * machine has, and one auto toggle, IN on an input hatch or OUT on an output one, for whether
 * it pulls or pushes through its open faces itself. Faces that look into the structure are
 * blocked. The hatch's redstone mode gates that, the way a machine's gates its work. It never
 * ticks: the controller's transfer pass works every hatch ({@link #autoTransfer}).
 *
 * <p>The faces travel to the client (the update tag), where the hatch's model reads them for the
 * markers on its sides. The level a reporting redstone hatch gives off is set by its controller
 * ({@link MultiblockControllerBlockEntity#refreshSignals}), never computed here.
 */
public class HatchBlockEntity extends MachineBlockEntity implements MenuProvider {
    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_MODE = "Mode";
    private static final String KEY_EMITTED = "Emitted";
    private static final String KEY_ITEMS = "Items";
    private static final String KEY_TANK = "Tank";
    private static final String KEY_FILTER = "Filter";
    /** The proxy for a query with no side. */
    private static final int NO_SIDE = Direction.values().length;

    private @Nullable BlockPos controllerPos;
    private HatchSignal mode = HatchSignal.CONTROL;
    private int emitted;
    /** The slots of an item hatch, as many as its grade says; none on any other kind. */
    private final MachineItemHandler items;
    /** The tank of a fluid hatch, as big as its grade says; nothing fits in any other kind's. */
    private final FluidTank tank;
    private final IEnergyStorage[] energyProxies = new IEnergyStorage[NO_SIDE + 1];
    /** The one Filter: what this hatch passes; everything while there is none. */
    private final ItemStackHandler filter = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof FilterItem;
        }

        @Override
        protected void onContentsChanged(int slot) {
            contentsChanged();
        }
    };

    /** The neighbour past each side, for a hatch that pulls or pushes; made when first needed. */
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IItemHandler, @Nullable Direction>[] itemsBeside =
            new BlockCapabilityCache[Direction.values().length];
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IEnergyStorage, @Nullable Direction>[] energyBeside =
            new BlockCapabilityCache[Direction.values().length];
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IFluidHandler, @Nullable Direction>[] fluidsBeside =
            new BlockCapabilityCache[Direction.values().length];
    /** The faces whose other side takes or gives power a tick's worth a tick; not saved. */
    @NotSaved("true only inside handOver, which its own moves would call again")
    private boolean handingOver;
    @NotSaved("found again by the first pass that moves something; never saved (PerTickDoors)")
    private final PerTickDoors perTick = new PerTickDoors();

    public HatchBlockEntity(BlockPos pos, BlockState state) {
        // No buffer and no face rate of its own: an energy hatch hands out its controller's.
        super(ModBlockEntities.HATCH.get(), pos, state, () -> 0L, () -> 0, defaultSides(state));
        HatchBlock block = state.getBlock() instanceof HatchBlock hatch ? hatch : null;
        int slots = block != null && block.kind() == HatchKind.ITEM ? ServerConfig.hatchItemSlots(block.tier()) : 0;
        items = new MachineItemHandler(slots, () -> ServerConfig.hatchItemsPerSlot(tier()), this::contentsChanged) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return lets(stack);
            }
        };
        // The capacity is read fresh on every fill: FluidTank.fill reads the field, never getCapacity().
        tank = new FluidTank(1) {
            @Override
            public int getCapacity() {
                return tankCapacity();
            }

            @Override
            public boolean isFluidValid(FluidStack stack) {
                return lets(stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                setCapacity(tankCapacity());
                return super.fill(resource, action);
            }

            @Override
            protected void onContentsChanged() {
                contentsChanged();
            }
        };
    }

    /** Every face open the hatch's own way when placed, nothing moving on its own: a door and no more. */
    private static SideConfig defaultSides(BlockState state) {
        IoMode open = state.getBlock() instanceof HatchBlock hatch ? hatch.direction().mode() : IoMode.INPUT;
        return SideConfig.of(open, open, open);
    }

    private int tankCapacity() {
        return kind() == HatchKind.FLUID ? ServerConfig.hatchFluidCapacity(tier()) : 0;
    }

    /** Which way this hatch goes. */
    public HatchDirection direction() {
        return getBlockState().getBlock() instanceof HatchBlock hatch ? hatch.direction() : HatchDirection.INPUT;
    }

    public HatchKind kind() {
        return getBlockState().getBlock() instanceof HatchBlock hatch ? hatch.kind() : HatchKind.ITEM;
    }

    /** The kind of thing this hatch moves, in the chassis' terms; null for a redstone hatch. */
    public @Nullable TransferKind transferKind() {
        return switch (kind()) {
            case ITEM -> TransferKind.ITEM;
            case ENERGY -> TransferKind.ENERGY;
            case FLUID -> TransferKind.FLUID;
            case REDSTONE -> null;
        };
    }

    /** The grade of the hatch block itself. */
    @Override
    public MachineTier tier() {
        return getBlockState().getBlock() instanceof HatchBlock hatch ? hatch.tier() : MachineTier.NONE;
    }

    /** FE this hatch lends the controller's buffer; nothing on a hatch of another kind. */
    public long energyBonus() {
        return kind() == HatchKind.ENERGY ? ServerConfig.hatchEnergyCapacity(tier()) : 0;
    }

    /** The slots of an item hatch; a handler with none on any other. */
    public MachineItemHandler items() {
        return items;
    }

    /** The tank of a fluid hatch; one that holds nothing on any other. */
    public FluidTank tank() {
        return tank;
    }

    /** The slot for the Filter, of an item or fluid hatch. */
    public ItemStackHandler filter() {
        return filter;
    }

    /** Which entries of its Filter count for this hatch: those for In where it takes in, those for Out where it hands out, Push for neither. */
    public PadAction filterCounts() {
        return direction() == HatchDirection.INPUT ? PadAction.IN : PadAction.OUT;
    }

    /** Whether the Filter in this hatch lets an item through, the way the hatch goes. */
    boolean lets(ItemStack stack) {
        return FilterItem.allowsItem(filter.getStackInSlot(0), stack, filterCounts());
    }

    /** The same for a fluid. */
    boolean lets(FluidStack fluid) {
        return FilterItem.allowsFluid(filter.getStackInSlot(0), fluid, filterCounts());
    }

    /** The first fluid of a store that the Filter lets through; empty for none. */
    public FluidStack firstLet(IFluidHandler store) {
        for (int tank = 0; tank < store.getTanks(); tank++) {
            FluidStack held = store.getFluidInTank(tank);
            if (!held.isEmpty() && lets(held)) {
                return held;
            }
        }
        return FluidStack.EMPTY;
    }

    /** What a store holds when it is full of one thing: what is in it now, and the room of its next kind. */
    public int storeCapacity(IFluidHandler store) {
        return store instanceof LayeredTank tank ? tank.capacity() : store.getTankCapacity(0);
    }

    /** Whether things pass a side of this hatch as it is set; no side at all is its own user. */
    boolean opensTo(@Nullable Direction side) {
        return side == null || !blocked(side) && mode(side).isActive();
    }

    /** The side the player who placed the hatch was facing; the side panel is relative to it. */
    @Override
    public Direction facing() {
        return super.facing();
    }

    void attach(BlockPos controller) {
        if (!controller.equals(controllerPos)) {
            controllerPos = controller.immutable();
            setChanged();
        }
        // The faces looking into the box are blocked now, and open again when it comes apart.
        invalidateCapabilities();
    }

    void detach(BlockPos controller) {
        if (controller.equals(controllerPos)) {
            controllerPos = null;
            setChanged();
            emit(0);
        }
        invalidateCapabilities();
    }

    /** The formed controller this hatch is part of, or null while there is none to be found. */
    public @Nullable MultiblockControllerBlockEntity controller() {
        if (controllerPos == null || level == null || !level.isLoaded(controllerPos)) {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof MultiblockControllerBlockEntity controller
                && controller.isFormed() ? controller : null;
    }

    // ------------------------------------------------------------------ the chassis

    @Override
    public @Nullable WorkSound workSound() {
        return null;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    protected int baseEnergyPerTick() {
        return 0;
    }

    /** The grade is the block; there is nothing to fit. */
    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return false;
    }

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return kind() == HatchKind.ITEM && direction() == HatchDirection.INPUT ? items : null;
    }

    @Override
    protected @Nullable IItemHandler autoOutputHandler() {
        return kind() == HatchKind.ITEM && direction() == HatchDirection.OUTPUT ? items : null;
    }

    @Override
    protected @Nullable IFluidHandler fluidTank() {
        return kind() == HatchKind.FLUID ? tank : null;
    }

    /** An energy hatch's buffer is its controller's, for the window's bar and Jade alike. */
    @Override
    public MachineEnergyStorage energyStorage() {
        MultiblockControllerBlockEntity controller = kind() == HatchKind.ENERGY ? controller() : null;
        return controller == null ? super.energyStorage() : controller.energyStorage();
    }

    @Override
    public int displayedEnergyRate() {
        MultiblockControllerBlockEntity controller = kind() == HatchKind.ENERGY ? controller() : null;
        return controller == null ? 0 : controller.displayedEnergyRate();
    }

    /** The slots through a face, gated by that face's mode; nothing through a face into the structure. */
    @Override
    public @Nullable IItemHandler itemsForSide(@Nullable Direction side) {
        if (side != null && blocked(side)) {
            return null;
        }
        if (kind() == HatchKind.ITEM && storeItems() != null) {
            return opensTo(side) ? new HatchDoors.Items(this, side) : null;
        }
        return super.itemsForSide(side);
    }

    @Override
    public @Nullable IFluidHandler fluidsForSide(@Nullable Direction side) {
        if (side != null && blocked(side)) {
            return null;
        }
        if (kind() == HatchKind.FLUID && storeFluids() != null) {
            return opensTo(side) ? new HatchDoors.Fluids(this, side) : null;
        }
        return super.fluidsForSide(side);
    }

    // ------------------------------------------------------------------ a store behind it

    private @Nullable IItemHandler storeItems() {
        MultiblockControllerBlockEntity controller = controller();
        return controller == null ? null : controller.doorItems();
    }

    /** The store's own tank behind a fluid hatch of one; null on every other hatch. */
    public @Nullable IFluidHandler storeFluids() {
        MultiblockControllerBlockEntity controller = kind() == HatchKind.FLUID ? controller() : null;
        return controller == null ? null : controller.doorFluids();
    }

    /** Whether the hatch opens onto a store and holds nothing itself: its window has no slots and no tank to show. */
    public boolean isBareDoor() {
        return switch (kind()) {
            case ITEM -> storeItems() != null && Movers.isEmpty(items);
            case FLUID -> storeFluids() != null && tank.isEmpty();
            default -> false;
        };
    }

    /**
     * What lies in a hatch that became a store's goes into the store, as far as it has room: from
     * before the store stood, or from a hand that still had the hatch's window open.
     */
    public void handOver() {
        if (handingOver || level == null || level.isClientSide) {
            return;
        }
        handingOver = true;
        try {
            IItemHandler items = kind() == HatchKind.ITEM && !Movers.isEmpty(this.items) ? storeItems() : null;
            if (items != null) {
                Movers.pushItems(this.items, items);
            }
            IFluidHandler fluids = tank.isEmpty() ? null : storeFluids();
            if (fluids != null) {
                Movers.moveFluid(tank, fluids);
            }
        } finally {
            handingOver = false;
        }
    }

    /**
     * The controller's buffer through a face of an energy hatch, gated by that face's mode. A
     * proxy that looks the controller up on every call: a cable that cached it before the box
     * stood is still right, and one that cached it before the box came apart reads empty.
     */
    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        if (kind() != HatchKind.ENERGY || (side != null && (blocked(side) || !mode(side).isActive()))) {
            return null;
        }
        int index = side == null ? NO_SIDE : side.ordinal();
        if (energyProxies[index] == null) {
            energyProxies[index] = new EnergyProxy(side);
        }
        return energyProxies[index];
    }

    // ------------------------------------------------------------------ the faces

    /** What may pass through this face of the block. */
    public IoMode mode(Direction side) {
        TransferKind kind = transferKind();
        return kind == null ? IoMode.DISABLED : sideConfig.get(kind, facing(), side);
    }

    public IoMode mode(RelativeSide side) {
        TransferKind kind = transferKind();
        return kind == null ? IoMode.DISABLED : sideConfig.get(kind, side);
    }

    private boolean goesOut() {
        return direction() == HatchDirection.OUTPUT;
    }

    /** Whether the hatch moves things itself through its open faces: pulls in, an input hatch; pushes out, an output one. */
    public boolean auto() {
        TransferKind kind = transferKind();
        return kind != null && sideConfig.auto(kind, goesOut());
    }

    /** The side panel's face button: off, open, off again. Nothing on a face that looks into the structure. */
    public void toggleSide(RelativeSide side) {
        TransferKind kind = transferKind();
        if (kind == null || blocked(side)) {
            return;
        }
        sideConfig.set(kind, side, sideConfig.get(kind, side).isActive() ? IoMode.DISABLED : direction().mode());
        changed(true);
    }

    /** The panel's IN toggle on an input hatch, OUT on an output one; the wrench flips the same flag. */
    public void setAuto(boolean on) {
        TransferKind kind = transferKind();
        if (kind == null || auto() == on) {
            return;
        }
        sideConfig.setAuto(kind, goesOut(), on);
        changed(false);
    }

    /** Flips auto; true when it is on afterwards. */
    public boolean toggleAuto() {
        setAuto(!auto());
        return auto();
    }

    /**
     * The faces that look into the structure, one bit per {@link RelativeSide} ordinal: the
     * interior, or another block of the shell. Nothing moves through them and the panel greys
     * them out. Nothing while the hatch is not part of a standing structure.
     */
    public int blockedMask() {
        MultiblockControllerBlockEntity controller = controller();
        MultiblockControllerBlockEntity.Structure box = controller == null ? null : controller.structure();
        if (box == null) {
            return 0;
        }
        int mask = 0;
        Direction facing = facing();
        for (RelativeSide side : RelativeSide.all()) {
            if (inStructure(controller, box, worldPosition.relative(side.toDirection(facing)))) {
                mask |= 1 << side.ordinal();
            }
        }
        return mask;
    }

    public boolean blocked(RelativeSide side) {
        return (blockedMask() & (1 << side.ordinal())) != 0;
    }

    /** Whether a world direction looks into the structure. */
    public boolean blocked(Direction side) {
        MultiblockControllerBlockEntity controller = controller();
        MultiblockControllerBlockEntity.Structure box = controller == null ? null : controller.structure();
        return box != null && inStructure(controller, box, worldPosition.relative(side));
    }

    private static boolean inStructure(MultiblockControllerBlockEntity controller,
                                       MultiblockControllerBlockEntity.Structure box,
                                       BlockPos pos) {
        return box.contains(pos)
                && controller.requirementAt(box.min(), box.max(), pos) != MultiblockControllerBlockEntity.Requirement.FREE;
    }

    /** A face changed: save, tell the client (the markers), and let a controller behind us run a pass at once. */
    private void changed(boolean capabilities) {
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        if (capabilities) {
            invalidateCapabilities();
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        MultiblockControllerBlockEntity controller = controller();
        if (controller != null) {
            controller.requestAutoIo();
        }
    }

    /** The slots or the tank changed: the controller behind us may have work now. */
    private void contentsChanged() {
        setChanged();
        handOver();
        MultiblockControllerBlockEntity controller = controller();
        if (controller != null) {
            controller.wake();
        }
    }

    /**
     * Moves things through this hatch of its own accord, for the controller's transfer pass: the
     * hatch's own slots or tank, or for an energy hatch the controller's buffer, against whatever
     * stands past every face that is open that way and does not look into the structure. Never
     * into the structure itself: a hatch pushing into the next hatch along the wall would be a
     * loop. No redstone mode: the auto toggle is the whole switch (Symo, 2026-09-11: "no no
     * redstone mode, they have the same autoinput/autooutput config like the machines").
     */
    void autoTransfer(ServerLevel level, MultiblockControllerBlockEntity controller, int ticks) {
        TransferKind kind = transferKind();
        handOver();
        if (kind == null || !auto()) {
            return;
        }
        MultiblockControllerBlockEntity.Structure box = controller.structure();
        if (box == null) {
            return;
        }
        Direction facing = facing();
        boolean inward = direction() == HatchDirection.INPUT;
        for (Direction side : Direction.values()) {
            if (inStructure(controller, box, worldPosition.relative(side))) {
                continue;
            }
            IoMode mode = sideConfig.get(kind, facing, side);
            boolean pullHere = inward && mode.canInput();
            boolean pushHere = !inward && mode.canOutput();
            if (!pullHere && !pushHere) {
                perTick.drop(side, !inward);
                continue;
            }
            through(level, controller, kind, side, inward, ticks);
        }
    }

    /**
     * Whatever this hatch carries through one face, against what stands past it; a controller
     * that got some is woken. A face whose other side takes or gives a tick's worth a tick is
     * served every tick from then on ({@link PerTickDoors}).
     */
    private void through(ServerLevel level, MultiblockControllerBlockEntity controller, TransferKind kind,
                         Direction side, boolean inward, int ticks) {
        switch (kind) {
            case ITEM -> itemsThrough(level, controller, side, inward);
            case ENERGY -> energyThrough(level, controller, side, inward, ticks);
            case FLUID -> fluidThrough(level, controller, side, inward);
            case REDSTONE -> {
            }
        }
    }

    /**
     * Items: the intake's pull, or everything the other side takes. The other side stopped
     * while ours could go on when it took some and ours still holds some, or gave some and ours
     * still has room.
     */
    private void itemsThrough(ServerLevel level, MultiblockControllerBlockEntity controller, Direction side,
                              boolean inward) {
        IItemHandler theirs = beside(Capabilities.ItemHandler.BLOCK, itemsBeside, level, side);
        if (theirs == null) {
            perTick.drop(side, !inward);
            return;
        }
        boolean moved;
        boolean stopped;
        if (controller.doorItems() != null) {
            HatchDoors.Items store = new HatchDoors.Items(this, side);
            moved = inward ? store.pull(theirs) : Movers.hasRoom(theirs) && Movers.pushItems(store, theirs);
            // A store has room or something left more often than not, and asking all of it costs a walk.
            stopped = moved;
        } else if (inward) {
            moved = controller.hatchIntake(level).pull(items, theirs);
            if (moved) {
                controller.wake();
            }
            stopped = moved && Movers.hasRoom(items);
        } else {
            moved = Movers.pushItems(items, theirs);
            stopped = moved && !Movers.isEmpty(items);
        }
        perTick.after(side, !inward, moved ? 1 : 0, stopped);
    }

    /** Fluid: as much as the other side takes or gives in one go, judged as items are. */
    private void fluidThrough(ServerLevel level, MultiblockControllerBlockEntity controller, Direction side,
                              boolean inward) {
        IFluidHandler theirs = beside(Capabilities.FluidHandler.BLOCK, fluidsBeside, level, side);
        if (theirs == null) {
            perTick.drop(side, !inward);
            return;
        }
        boolean store = controller.doorFluids() != null;
        IFluidHandler mine = store ? new HatchDoors.Fluids(this, side) : tank;
        boolean moved = inward ? Movers.moveFluid(theirs, mine) : Movers.moveFluid(mine, theirs);
        if (moved && inward) {
            controller.wake();
        }
        boolean stopped = moved && (store || (inward ? tank.getFluidAmount() < tank.getCapacity() : !tank.isEmpty()));
        perTick.after(side, !inward, moved ? 1 : 0, stopped);
    }

    /** Power through one face of an energy hatch, the controller's buffer against what stands past it. */
    private void energyThrough(ServerLevel level, MultiblockControllerBlockEntity controller, Direction side,
                               boolean inward, int ticks) {
        IEnergyStorage mine = controller.hatchEnergy();
        IEnergyStorage theirs = beside(Capabilities.EnergyStorage.BLOCK, energyBeside, level, side);
        if (mine == null || theirs == null) {
            perTick.drop(side, !inward);
            return;
        }
        if (inward) {
            if (Movers.moveEnergy(theirs, mine, controller.hatchEnergyRate(false), ticks, perTick, side, false) > 0) {
                controller.wake();
            }
        } else {
            Movers.moveEnergy(mine, theirs, controller.hatchEnergyRate(true), ticks, perTick, side, true);
        }
    }

    /** Whether a face of this hatch is served every tick ({@link PerTickDoors}). */
    boolean servedEveryTick() {
        return perTick.any();
    }

    /**
     * Those faces' tick, on a tick with no pass: the same checks as the pass, through those
     * faces alone. A face that is shut, looks into the structure or moved nothing leaves the set.
     */
    void everyTick(ServerLevel level, MultiblockControllerBlockEntity controller) {
        TransferKind kind = transferKind();
        MultiblockControllerBlockEntity.Structure box = controller.structure();
        if (kind == null || kind == TransferKind.REDSTONE || !auto() || box == null) {
            perTick.clear();
            return;
        }
        Direction facing = facing();
        boolean inward = direction() == HatchDirection.INPUT;
        for (Direction side : Direction.values()) {
            if (!perTick.has(side, !inward)) {
                continue;
            }
            IoMode mode = sideConfig.get(kind, facing, side);
            if (inStructure(controller, box, worldPosition.relative(side)) || !(inward ? mode.canInput() : mode.canOutput())) {
                perTick.drop(side, !inward);
                continue;
            }
            through(level, controller, kind, side, inward, 1);
        }
    }

    private <T> @Nullable T beside(BlockCapability<T, @Nullable Direction> capability,
                                   BlockCapabilityCache<T, @Nullable Direction>[] caches,
                                   ServerLevel level,
                                   Direction side) {
        BlockCapabilityCache<T, @Nullable Direction> cache = caches[side.ordinal()];
        if (cache == null) {
            cache = BlockCapabilityCache.create(capability, level, worldPosition.relative(side), side.getOpposite());
            caches[side.ordinal()] = cache;
        }
        return cache.getCapability();
    }

    // ------------------------------------------------------------------ redstone

    public HatchSignal mode() {
        return mode;
    }

    /** Switches what the hatch reports; a controller in reach re-reads its power and its reports at once. */
    public void setMode(HatchSignal mode) {
        if (this.mode == mode) {
            return;
        }
        this.mode = mode;
        setChanged();
        MultiblockControllerBlockEntity controller = controller();
        if (controller != null) {
            controller.onNeighbourChanged(controller.readPower());
            controller.refreshSignals();
        } else {
            emit(0);
        }
    }

    /** The level this hatch gives off on every side. */
    public int emitted() {
        return emitted;
    }

    /** Sets the level, and tells the neighbours only when it actually changed. */
    void emit(int level) {
        if (emitted == level) {
            return;
        }
        emitted = level;
        setChanged();
        Level world = this.level;
        if (world != null && !world.isClientSide) {
            world.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** A redstone hatch's own window; every other kind the machine window with its slots, tank or bar. */
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return kind() == HatchKind.REDSTONE
                ? new RedstoneHatchMenu(containerId, playerInventory, this)
                : new HatchMenu(containerId, playerInventory, this);
    }

    /** What is in the slots, on the floor; the tank's contents go with the block (below). */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            spill(level, pos, items.getStackInSlot(slot));
        }
        spill(level, pos, filter.getStackInSlot(0));
    }

    /**
     * The tank rides on the hatch's item: the loot table copies this off the block entity
     * ({@code copy_components}), and a swap or a Resize hands back the same through
     * {@link MultiblockControllerBlockEntity#asItem}. Gate
     * {@code MachineFrameworkTests.everyBlockOfOursThatHoldsAFluidGivesItBack}.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) {
            components.set(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(tank.getFluid())));
        }
    }

    /** A hatch placed from an item that carries a tank holds it again, past its capacity if the config shrank. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<SimpleFluidContent> held = input.getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
        if (!held.isEmpty() && kind() == HatchKind.FLUID) {
            tank.setFluid(held.get(0).copy());
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(KEY_TANK);
    }

    // ------------------------------------------------------------------ persistence and sync

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controllerPos != null) {
            tag.putLong(KEY_CONTROLLER, controllerPos.asLong());
        }
        tag.putInt(KEY_MODE, mode.ordinal());
        tag.putInt(KEY_EMITTED, emitted);
        tag.put(KEY_ITEMS, items.serializeNBT(registries));
        tag.put(KEY_FILTER, filter.serializeNBT(registries));
        tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controllerPos = tag.contains(KEY_CONTROLLER, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(KEY_CONTROLLER)) : null;
        mode = HatchSignal.byOrdinal(tag.getInt(KEY_MODE));
        emitted = tag.getInt(KEY_EMITTED);
        // A face is the hatch's own way or off, whatever a save says, and the one auto flag is
        // the one its kind and direction can use: a hatch is one block per direction.
        IoMode open = direction().mode();
        for (TransferKind kind : TransferKind.material()) {
            for (RelativeSide side : RelativeSide.all()) {
                sideConfig.set(kind, side, sideConfig.get(kind, side).isActive() ? open : IoMode.DISABLED);
            }
        }
        boolean auto = auto();
        sideConfig.setAutoMask(0);
        TransferKind kind = transferKind();
        if (kind != null && auto) {
            sideConfig.setAuto(kind, goesOut(), true);
        }
        if (tag.contains(KEY_ITEMS, Tag.TAG_COMPOUND)) {
            // ponytail: the saved slot count wins over a changed config until the hatch is re-placed.
            items.deserializeNBT(registries, tag.getCompound(KEY_ITEMS));
        }
        if (tag.contains(KEY_FILTER, Tag.TAG_COMPOUND)) {
            filter.deserializeNBT(registries, tag.getCompound(KEY_FILTER));
        }
        if (tag.contains(KEY_TANK, Tag.TAG_COMPOUND)) {
            tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        }
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        refreshModel();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        refreshModel();
    }

    /** The markers on the sides are model data: the chunk has to be drawn again to show a change. */
    private void refreshModel() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** What a face lets through right now; a query with no side is answered as if both ways were open. */
    private IoMode allowed(@Nullable Direction side) {
        return side == null ? IoMode.BOTH : mode(side);
    }

    private @Nullable IEnergyStorage controllerEnergy() {
        MultiblockControllerBlockEntity controller = controller();
        return controller == null ? null : controller.hatchEnergy();
    }

    /** Holds nothing and moves nothing until a formed controller stands behind it. */
    private final class EnergyProxy implements IEnergyStorage {
        private final @Nullable Direction side;

        EnergyProxy(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            IEnergyStorage target = controllerEnergy();
            return target == null || !allowed(side).canInput() ? 0 : target.receiveEnergy(toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            IEnergyStorage target = controllerEnergy();
            return target == null || !allowed(side).canOutput() ? 0 : target.extractEnergy(toExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            IEnergyStorage target = controllerEnergy();
            return target == null ? 0 : target.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            IEnergyStorage target = controllerEnergy();
            return target == null ? 0 : target.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            IEnergyStorage target = controllerEnergy();
            return target != null && allowed(side).canOutput() && target.canExtract();
        }

        @Override
        public boolean canReceive() {
            IEnergyStorage target = controllerEnergy();
            return target != null && allowed(side).canInput() && target.canReceive();
        }
    }
}
