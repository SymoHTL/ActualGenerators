package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LazySlots;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.PerTickDoors;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.world.MachineTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * The block entity behind a hatch: a machine chassis with the structure's door in it.
 *
 * <p>An item hatch holds its own slots and a fluid hatch its own tank, GregTech's way, each with a
 * window of its own, so that coal can be put in by hand without automation. The controller's window
 * is no place for them, since a player could add some 50 hatches to a multiblock. The controller
 * gathers its charge out of every input hatch's slots and drops its products into any output
 * hatch's, and the controller's window has no slots and no tank of its own. An energy hatch holds nothing;
 * it hands out the controller's buffer, looked up on every call, and lends the buffer what its grade says. The
 * grade of an item or fluid hatch is how many slots it has and how much they hold, or how big
 * its tank is ({@code ServerConfig}'s per-tier lists). A hatch of a store holds nothing either: the
 * store itself is what lies behind it ({@link HatchDoors}).
 *
 * <p>An item or fluid hatch has a slot for the pads' Filter, which says what the hatch lets through:
 * nothing the Filter refuses gets into the hatch, from
 * outside or out of the structure, and nothing it refuses goes through a store's.
 *
 * <p>Being a machine, a hatch has the machine's faces: a {@link SideConfig} relative to the way
 * it was placed, every face open the hatch's own way, left to others ({@link IoMode#NONE}, that way
 * too) or off, set up in the same side panel every machine has, and one auto toggle, IN on an input
 * hatch or OUT on an output one, for whether it pulls or pushes through its open faces itself. Faces that look into the structure are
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
    private static final String KEY_BUILT_IN = "BuiltIn";
    /** How many markers a face can wear, none among them, and the bits of one. */
    public static final int MARKERS = IoMode.values().length + 1;
    private static final int MARKER_BITS = 3;
    /** The proxy for a query with no side. */
    private static final int NO_SIDE = Direction.values().length;

    private @Nullable BlockPos controllerPos;
    private HatchSignal mode = HatchSignal.CONTROL;
    private int emitted;
    /** It came with a structure that is one item, and goes back into that one. */
    private boolean builtIn;
    /** The slots of an item hatch, as many as its grade says; none on any other kind. */
    private final MachineItemHandler items;
    /** The tank of a fluid hatch, as big as its grade says; nothing fits in any other kind's. */
    private final MachineTank tank;
    private final IEnergyStorage[] energyProxies = new IEnergyStorage[NO_SIDE + 1];
    /** The one Filter: what this hatch passes; everything while there is none. */
    private final ItemStackHandler filter = new LazySlots(1) {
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
        tank = new MachineTank(this::tankCapacity, this::contentsChanged) {
            @Override
            public boolean isFluidValid(FluidStack stack) {
                return lets(stack);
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
    public MachineTank tank() {
        return tank;
    }

    /** The slot for the Filter, of an item or fluid hatch. */
    public ItemStackHandler filter() {
        return filter;
    }

    @Override
    public @Nullable ItemStackHandler filterSlot() {
        return kind() == HatchKind.ITEM || kind() == HatchKind.FLUID ? filter : null;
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

    /** How much of a fluid a store has. */
    public long storeAmount(IFluidHandler store, FluidStack fluid) {
        return store instanceof LayeredTank tank ? tank.amountOf(fluid) : fluid.getAmount();
    }

    /** What a store holds when it is full of one thing: what is in it now, and the room of its next kind. */
    public long storeCapacity(IFluidHandler store) {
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

    /** Where the controller stands that it was last part of, whether or not that chunk is there; null for none. */
    @Nullable BlockPos lastController() {
        return controllerPos;
    }

    boolean worksFor(BlockPos controller) {
        return controller.equals(controllerPos);
    }

    void detach(BlockPos controller) {
        if (controller.equals(controllerPos)) {
            controllerPos = null;
            setChanged();
            emit(0);
        }
        invalidateCapabilities();
    }

    /**
     * The formed controller this hatch is part of, or null while there is none to be found. The controller
     * has the last word: a hatch copied with all it knows, in creative or by a command, names one it was
     * never a part of, and worked for it from anywhere.
     */
    public @Nullable MultiblockControllerBlockEntity controller() {
        // One that is gone leads nowhere: a pipe may hold on to its door while the store behind it stands on.
        MultiblockControllerBlockEntity controller = controllerPos == null || level == null || isRemoved() ? null
                : LiveChunks.entityAt(level, controllerPos, MultiblockControllerBlockEntity.class);
        return controller != null && controller.isFormed() && controller.structure() != null
                && controller.structure().hatches().contains(worldPosition) ? controller : null;
    }

    /**
     * Whether anything may be put into it or taken out of it: it stands, and its chunk is there. What changes
     * in a chunk that only stays in memory is not saved with it.
     */
    boolean isThere() {
        return !isRemoved() && level != null && LiveChunks.isThere(level, worldPosition);
    }

    // ------------------------------------------------------------------ the chassis

    /** Nothing of its own to do: its auto toggle is its whole switch. */
    @Override
    public boolean hasWork() {
        return false;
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

    /** A bucket poured into a store's hatch goes into the store. */
    @Override
    public void byHand(Runnable moves) {
        MultiblockControllerBlockEntity controller = controller();
        if (controller == null) {
            super.byHand(moves);
        } else {
            controller.byHand(moves);
        }
    }

    /**
     * What lies in a hatch that became a store's goes into the store, as far as it has room: from
     * before the store stood, or from a hand that still had the hatch's window open.
     */
    public void handOver() {
        if (handingOver || level == null || level.isClientSide) {
            return;
        }
        MultiblockControllerBlockEntity controller = controller();
        if (controller == null) {
            return;
        }
        handingOver = true;
        try {
            controller.byHand(() -> {
                IItemHandler items = kind() == HatchKind.ITEM && !Movers.isEmpty(this.items) ? storeItems() : null;
                if (items != null) {
                    Movers.pushItems(this.items, items);
                }
                IFluidHandler fluids = tank.isEmpty() ? null : storeFluids();
                if (fluids != null) {
                    Movers.moveFluid(tank, fluids, true);
                }
            });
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
        if (kind() != HatchKind.ENERGY || !opensTo(side)) {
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

    /** What a face can be set to, in the order its button goes through: shut, left to others, open the hatch's own way. */
    public List<IoMode> sideChoices() {
        return List.of(IoMode.DISABLED, IoMode.NONE, direction().mode());
    }

    /** The side panel's face button, a click on or a click back. Nothing on a face that looks into the structure. */
    public void cycleSide(RelativeSide side, boolean back) {
        TransferKind kind = transferKind();
        if (kind == null || blocked(side)) {
            return;
        }
        sideConfig.set(kind, side, sideConfig.get(kind, side).step(sideChoices(), back));
        changed(true);
    }

    /** A hatch is a door one way, for others too: through a face that is left to them an input hatch is filled and an output hatch emptied. */
    @Override
    protected IoMode opens(TransferKind kind, Direction side) {
        IoMode mode = super.opens(kind, side);
        return mode == IoMode.NONE ? direction().mode() : mode;
    }

    @Override
    public void takeSides(List<Integer> ordinals) {
        super.takeSides(ordinals);
        keepToOwnWay();
    }

    /**
     * Every face is one of the hatch's own choices, whatever a save or a card says, and the one auto flag is the one its kind and
     * direction can use: a hatch is one block per direction.
     */
    private void keepToOwnWay() {
        IoMode open = direction().mode();
        for (TransferKind kind : TransferKind.material()) {
            for (RelativeSide side : RelativeSide.all()) {
                IoMode mode = sideConfig.get(kind, side);
                sideConfig.set(kind, side, mode.isWorked() ? open : mode);
            }
        }
        boolean auto = auto();
        sideConfig.setAutoMask(0);
        TransferKind kind = transferKind();
        if (kind != null && auto) {
            sideConfig.setAuto(kind, goesOut(), true);
        }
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

    /** The marker every face of the block wears in the world, three bits a world direction ({@link #marker}). */
    public int markers() {
        int markers = 0;
        for (Direction side : Direction.values()) {
            IoMode mode = mode(side);
            int marker = mode == IoMode.NONE && goesOut() ? MARKERS - 1 : mode.ordinal();
            markers |= marker << side.ordinal() * MARKER_BITS;
        }
        return markers;
    }

    /** One face's out of them: 0 for none, then by {@link IoMode}, the last two being {@code NONE} on an input and on an output hatch. */
    public static int marker(int markers, Direction side) {
        return markers >> side.ordinal() * MARKER_BITS & (1 << MARKER_BITS) - 1;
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
    @Override
    protected void contentsChanged() {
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
     * stands past every face that is open that way, not left to others, and does not look into the structure. Never
     * into the structure itself: a hatch pushing into the next hatch along the wall would be a
     * loop. No redstone mode: the auto toggle is the whole switch, the same auto input and auto
     * output setting the machines have.
     */
    void autoTransfer(ServerLevel level, MultiblockControllerBlockEntity controller, int ticks) {
        handOver();
        throughOpenFaces(level, controller, ticks, false);
    }

    /** Every face that is open the way the hatch goes, or of those only the ones served every tick; any other leaves that set. */
    private void throughOpenFaces(ServerLevel level, MultiblockControllerBlockEntity controller, int ticks, boolean onlyServed) {
        TransferKind kind = transferKind();
        MultiblockControllerBlockEntity.Structure box = controller.structure();
        if (kind == null || !auto() || box == null) {
            perTick.clear();
            return;
        }
        Direction facing = facing();
        boolean inward = direction() == HatchDirection.INPUT;
        for (Direction side : Direction.values()) {
            if (onlyServed && !perTick.has(side, !inward)) {
                continue;
            }
            IoMode mode = sideConfig.get(kind, facing, side);
            if (inStructure(controller, box, worldPosition.relative(side)) || !(inward ? mode.pulls() : mode.pushes())) {
                perTick.drop(side, !inward);
            } else {
                through(level, controller, kind, side, inward, ticks);
            }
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
        IItemHandler theirs = beside(TransferKind.ITEM, Capabilities.ItemHandler.BLOCK, level, side);
        if (theirs == null) {
            perTick.drop(side, !inward);
            return;
        }
        boolean moved;
        boolean stopped;
        if (controller.doorItems() != null) {
            HatchDoors.Items store = new HatchDoors.Items(this, side).opened();
            moved = inward ? store.pull(theirs, this::drop) : Movers.hasRoom(theirs) && Movers.pushItems(store, theirs);
            // A store has room or something left more often than not, and asking all of it costs a walk.
            stopped = moved;
        } else if (inward) {
            moved = controller.hatchIntake(level).pull(items, theirs, this::drop);
            if (moved) {
                controller.wake();
            }
            stopped = moved && Movers.hasRoom(items);
        } else {
            moved = Movers.pushItems(items, theirs) || perTick.hasGoneOut(side, level.getGameTime());
            stopped = moved && !Movers.isEmpty(items);
        }
        perTick.after(side, !inward, moved ? 1 : 0, stopped);
    }

    /** Where what another block gave too much of lies when neither side holds it. */
    private void drop(ItemStack stack) {
        MachineBlockEntity.spill(level, worldPosition, stack);
    }

    /** Fluid: as much as the other side takes or gives in one go, judged as items are. */
    private void fluidThrough(ServerLevel level, MultiblockControllerBlockEntity controller, Direction side,
                              boolean inward) {
        IFluidHandler theirs = beside(TransferKind.FLUID, Capabilities.FluidHandler.BLOCK, level, side);
        if (theirs == null) {
            perTick.drop(side, !inward);
            return;
        }
        boolean store = controller.doorFluids() != null;
        IFluidHandler mine = store ? new HatchDoors.Fluids(this, side) : tank;
        boolean moved = inward ? Movers.moveFluid(theirs, mine, false)
                : Movers.moveFluid(mine, theirs, true) || perTick.hasGoneOut(side, level.getGameTime());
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
        IEnergyStorage theirs = beside(TransferKind.ENERGY, Capabilities.EnergyStorage.BLOCK, level, side);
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
        throughOpenFaces(level, controller, 1, true);
    }

    /**
     * Shows {@code way} what stands past every open face of this output hatch, while it brings things out itself and its Filter
     * lets this item through: where a product of the structure goes before any slot of a hatch sees it.
     *
     * @return whether the next hatch is asked too
     */
    boolean waysOut(ServerLevel level, MultiblockControllerBlockEntity controller, ItemStack made, WayOut<IItemHandler> way) {
        return !auto() || !lets(made) || waysOut(level, controller, TransferKind.ITEM, Capabilities.ItemHandler.BLOCK, way);
    }

    /** The same for a fluid. */
    boolean waysOut(ServerLevel level, MultiblockControllerBlockEntity controller, FluidStack made, WayOut<IFluidHandler> way) {
        return !auto() || !lets(made) || waysOut(level, controller, TransferKind.FLUID, Capabilities.FluidHandler.BLOCK, way);
    }

    private <T> boolean waysOut(ServerLevel level, MultiblockControllerBlockEntity controller, TransferKind made,
                                BlockCapability<T, @Nullable Direction> capability, WayOut<T> way) {
        MultiblockControllerBlockEntity.Structure box = controller.structure();
        TransferKind kind = transferKind();
        if (box == null || kind == null) {
            return true;
        }
        Direction facing = facing();
        for (Direction side : Direction.values()) {
            if (!sideConfig.get(kind, facing, side).pushes() || inStructure(controller, box, worldPosition.relative(side))) {
                continue;
            }
            T theirs = beside(made, capability, level, side);
            if (theirs != null && !way.through(theirs, perTick, side)) {
                return false;
            }
        }
        return true;
    }

    /** {@link #neighbour}, which goes on answering for a block whose chunk only stays in memory: that one is not there. */
    private <T> @Nullable T beside(TransferKind kind, BlockCapability<T, @Nullable Direction> door, ServerLevel level, Direction side) {
        return LiveChunks.isThere(level, worldPosition.relative(side)) ? neighbour(kind, door, level, side) : null;
    }

    // ------------------------------------------------------------------ redstone

    public HatchSignal mode() {
        return mode;
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        if (kind() == HatchKind.REDSTONE) {
            card.setting(CardPart.REDSTONE, "signal", () -> mode.name(), name -> {
                MultiblockControllerBlockEntity controller = controller();
                // What the machine whose wall this is never says would leave the hatch dead: it stays at what it is.
                for (HatchSignal signal : controller == null ? List.of(HatchSignal.values()) : RedstoneHatchMenu.modes(controller.getBlockState().getBlock(), mode)) {
                    if (signal.name().equals(name)) {
                        setMode(signal);
                    }
                }
            });
        } else if (kind() != HatchKind.ENERGY) {
            card.filter("filter", filter, 0);
        }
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

    /**
     * It came with a structure that is one item: nobody takes it out or puts another in its place ({@link ComesWhole}), and it drops nothing.
     *
     * @param says what a redstone hatch gives off
     */
    public void buildIn(HatchSignal says) {
        builtIn = true;
        if (kind() == HatchKind.REDSTONE) {
            setMode(says);
        }
        setChanged();
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    /** The level this hatch gives off on every side. */
    public int emitted() {
        return emitted;
    }

    /** Sets the level, and tells the neighbours only when it actually changed. At the edge of what is loaded the block's tick tells them. */
    void emit(int level) {
        if (emitted == level) {
            return;
        }
        emitted = level;
        setChanged();
        if (getLevel() instanceof ServerLevel world) {
            tellOfSignal(world);
        }
    }

    void tellOfSignal(ServerLevel world) {
        LiveChunks.tellAroundNowOrLater(world, worldPosition, getBlockState().getBlock());
    }

    // ------------------------------------------------------------------ menu

    /** A redstone hatch's own window; every other kind the machine window with its slots, tank or bar. */
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return kind() == HatchKind.REDSTONE
                ? new RedstoneHatchMenu(containerId, playerInventory, this)
                : new HatchMenu(containerId, playerInventory, this);
    }

    /** What is in the slots, on the floor; the tank's contents go with the block (below). */
    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(items, to);
        takeAll(filter, to);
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
        tank.putOnItem(components);
    }

    /** A hatch placed from an item that carries a tank holds it again, past its capacity if the config shrank. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        if (kind() == HatchKind.FLUID) {
            tank.takeOffItem(input.getOrDefault(ModDataComponents.FLUIDS.get(), List.of()));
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
        if (builtIn) {
            tag.putBoolean(KEY_BUILT_IN, true);
        }
        tag.put(KEY_ITEMS, items.serializeNBT(registries));
        tag.put(KEY_FILTER, filter.serializeNBT(registries));
        tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controllerPos = tag.contains(KEY_CONTROLLER, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(KEY_CONTROLLER)) : null;
        mode = HatchSignal.byOrdinal(tag.getInt(KEY_MODE));
        emitted = Math.clamp(tag.getInt(KEY_EMITTED), 0, 15);
        builtIn = tag.getBoolean(KEY_BUILT_IN);
        keepToOwnWay();
        OversizedStacks.load(tag, KEY_ITEMS, items, registries);
        OversizedStacks.load(tag, KEY_FILTER, filter, registries);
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
        return side == null ? IoMode.BOTH : opens(TransferKind.ENERGY, side);
    }

    private @Nullable IEnergyStorage controllerEnergy() {
        MultiblockControllerBlockEntity controller = controller();
        return controller == null ? null : controller.hatchEnergy();
    }

    /** Holds nothing and moves nothing until a formed controller stands behind it. */
    private final class EnergyProxy implements IEnergyStorage, StoreDoor {
        private final @Nullable Direction side;

        EnergyProxy(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public @Nullable Object storeBehind() {
            return controllerEnergy() instanceof StoreDoor door ? door.storeBehind() : null;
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
