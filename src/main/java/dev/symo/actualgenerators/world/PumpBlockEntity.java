package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.WorldFilter;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModTags;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * The Pump, with two settings.
 *
 * <p><b>Pump</b> draws from a pool that does not run dry and leaves it as it is: a source that
 * comes back when its bucket is taken (water in a 2 by 2, or the middle of three in a row), or a
 * pool of so many sources that nobody would see the end of it. Nothing in the world changes, so
 * no block flickers, nothing flows and no claim is asked.
 *
 * <p><b>Drain</b> takes the pool away, source by source from the top layer down, and sets a block
 * out of its slot in the place of each if there is one. The sources go without a word to their
 * neighbours, so the pool does not run into its own hole; when nothing is left the edges are told.
 * What a block leaves behind, the empty bucket of powder snow, goes into a slot of its own.
 */
public class PumpBlockEntity extends SearchingMachineBlockEntity {
    public static final int PUMP = 0;
    public static final int DRAIN = 1;
    private static final List<String> MODES = List.of("pump", "drain");

    private static final String KEY_FILL = "Fill";
    private static final Direction[] CORNER = {Direction.UP, Direction.NORTH, Direction.WEST};

    /** The block set where a source was. */
    private final MachineItemHandler fill = new MachineItemHandler(1, this::inputSlotLimit, this::contentsChanged) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return LaidByAMachine.mayLay(stack) && stack.getItem() instanceof BlockItem item && isPlain(item.getBlock().defaultBlockState())
                    && fitsOneHole(item.getBlock().defaultBlockState());
        }
    };

    // The count of the pools that do not come back, a slice a tick once a pass is through (Pump only).
    @NotSaved("counted again after a load")
    private final LongArrayFIFOQueue uncounted = new LongArrayFIFOQueue();
    @NotSaved("counted again after a load")
    private final LongOpenHashSet counted = new LongOpenHashSet();
    /** The sources of the pool being counted whose neighbours are still to be asked. */
    @NotSaved("counted again after a load")
    private final LongArrayFIFOQueue edge = new LongArrayFIFOQueue();
    @NotSaved("counted again after a load")
    private int poolSize;
    /** The largest pool this pass has counted to its end. */
    @NotSaved("counted again after a load")
    private int largestPool;
    /** The sources of the largest pool of the last count, for the window; 0 where none was counted. */
    @NotSaved("counted again after a load")
    private int sourcesFound;
    /** The source inside the area the pool being counted was noted by: the rest of it may lie anywhere. */
    @NotSaved("counted again after a load")
    private long poolCorner;
    @NotSaved("counted again after a load")
    private @Nullable BlockPos endlessPool;
    /** What the endless pool is of. A bucket of something else poured over its place is one bucket and no pool. */
    @NotSaved("counted again after a load")
    private @Nullable Fluid endlessFluid;
    /** When the endless pool is counted once more, beside the pumping: somebody may have taken most of it. */
    @NotSaved("counted again after a load")
    private long countAgainAt;
    @NotSaved("counted again after a load")
    private boolean countingAgain;

    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawSource;
    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawAnotherFluid;
    /** Whether it saw a fluid of which a large pool has no end; of any other the size of the pool says nothing. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean sawOneThatMayBeEndless;
    @NotSaved("asked again every pass")
    private @Nullable Fluid neverBack;
    @NotSaved("picked with the operation; one under way after a load takes each source for what it is")
    private @Nullable Fluid taking;
    @NotSaved("how far it is with telling the edges")
    private int told;
    @NotSaved("whether the edges of a drained pool are still to be told; a load tells them nothing new")
    private boolean drained;
    /** What was in its slot when the last hole stayed open over it. */
    @NotSaved("said again at the next hole")
    private @Nullable Item doesNotStand;

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PUMP.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.PUMP_CAPACITY, 100_000),
                () -> ServerConfig.valueOr(ServerConfig.PUMP_TRANSFER, 1_000),
                defaultSides(), 1, true);
    }

    /** Fluid out of every face and power in, blocks to fill the hole with in from the top. */
    private static SideConfig defaultSides() {
        SideConfig config = SideConfig.of(IoMode.DISABLED, IoMode.OUTPUT, IoMode.INPUT);
        config.set(TransferKind.ITEM, RelativeSide.TOP, IoMode.INPUT);
        return config;
    }

    // ------------------------------------------------------------------ balance

    @Override
    protected int baseEnergyPerTick() {
        return EnergyTier.perTick(ServerConfig.PUMP_ENERGY_TIER, 1);
    }

    @Override
    public int baseTicks() {
        return ServerConfig.valueOr(ServerConfig.PUMP_BASE_TICKS, 18);
    }

    @Override
    protected int tankSize() {
        return (int) Math.min(Integer.MAX_VALUE, (long) ServerConfig.valueOr(ServerConfig.PUMP_TANK, 16_000) * maxBatch());
    }

    // ------------------------------------------------------------------ the area and the mode

    /** Five each way, the top layer right under the machine: the hole it stands over. */
    @Override
    protected WorkArea firstArea(Direction front) {
        return new WorkArea(5, 5, 5, 0, -3, 0);
    }

    @Override
    public List<String> modes() {
        return MODES;
    }

    @Override
    protected String standInName() {
        return "[Pump]";
    }

    // ------------------------------------------------------------------ what it works on

    /** A block whose place a source may take turns with: nothing that holds something of its own. */
    private static boolean isPlain(BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && !(state.getBlock() instanceof LiquidBlock);
    }

    /** A door, a bed and a sunflower want two. */
    private static boolean fitsOneHole(BlockState state) {
        return !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !state.hasProperty(BlockStateProperties.BED_PART);
    }

    /** A source, in Drain only one that can be taken out of its block. */
    @Override
    protected boolean wanted(BlockState state) {
        return state.getFluidState().isSource() && (mode() == PUMP || state.getBlock() instanceof LiquidBlock
                || state.getBlock() instanceof BucketPickup || state.getBlock() instanceof LiquidBlockContainer);
    }

    /** By the fluid, and not by the block it stands in: a Filter that lets water out lets it out of kelp as well. */
    @Override
    protected boolean lets(BlockState state) {
        Fluid fluid = state.getFluidState().getType();
        WorldFilter filter = worldFilter();
        Boolean known = filter.about(fluid, PadAction.IN);
        return known != null ? known : filter.ask(fluid, PadAction.IN, WorldThing.ofFluid(fluid));
    }

    private static FluidStack bucketOf(FluidState source) {
        return new FluidStack(source.getType(), FluidType.BUCKET_VOLUME);
    }

    @Override
    protected @Nullable BlockPos target(ServerLevel level, BlockPos pos, BlockState state) {
        sawSource = true;
        if (tank.roomFor(bucketOf(state.getFluidState())) < FluidType.BUCKET_VOLUME) {
            sawAnotherFluid |= tank.room() >= FluidType.BUCKET_VOLUME;
            return null;
        }
        if (pos.equals(endlessPool) && !state.getFluidState().getType().isSame(endlessFluid)) {
            endlessPool = null;
        }
        if (mode() == DRAIN || pos.equals(endlessPool) || comesBack(level, pos, state.getFluidState())) {
            return pos;
        }
        if (sourcesNeeded() > 0 && state.getFluidState().is(ModTags.Fluids.ENDLESS_IN_LARGE_POOLS)) {
            sawOneThatMayBeEndless = true;
            if (isACorner(level, pos, state.getFluidState())) {
                uncounted.enqueue(pos.asLong());
            }
        }
        return null;
    }

    /**
     * Whether no source of the same pool lies above it, north of it or west of it in the area: every
     * pool has at least one like that, and a lake that fills the area has few, so a pass notes the
     * pools it saw and not each of their sources.
     */
    private boolean isACorner(ServerLevel level, BlockPos pos, FluidState source) {
        BoundingBox box = box();
        for (Direction side : CORNER) {
            BlockPos at = pos.relative(side);
            if (box.isInside(at) && LiveChunks.isThere(level, at) && isSameSource(level.getFluidState(at), source)) {
                return false;
            }
        }
        return true;
    }

    /** How many connected sources a pool has to have that does not refill itself; 0 where only one that does is pumped from. */
    private static int sourcesNeeded() {
        return ServerConfig.valueOr(ServerConfig.PUMP_ENDLESS_SOURCES, 10_000);
    }

    /**
     * Whether the game would make the source again if it were taken: two sources beside it that
     * may, and under it something solid or another source. The game's own rule, asked before
     * instead of after ({@code FlowingFluid.getNewLiquid}).
     */
    private boolean comesBack(ServerLevel level, BlockPos pos, FluidState source) {
        if (source.getType() == neverBack) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        if (!below.isSolid() && !isSameSource(below.getFluidState(), source)) {
            return false;
        }
        int beside = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(side);
            BlockState there = LiveChunks.isThere(level, at) ? level.getBlockState(at) : Blocks.AIR.defaultBlockState();
            if (isSameSource(there.getFluidState(), source)) {
                if (!EventHooks.canCreateFluidSource(level, at, there)) {
                    // Lava, mostly: asked once a pass and not once a source.
                    neverBack = source.getType();
                    return false;
                }
                if (++beside == 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isSameSource(FluidState there, FluidState source) {
        return there.isSource() && there.getType().isSame(source.getType());
    }

    @Override
    protected Halt whyNotStart() {
        return tank.room() < FluidType.BUCKET_VOLUME ? Halt.NO_ROOM : Halt.NONE;
    }

    @Override
    protected Halt nothingToDo() {
        if (sawAnotherFluid) {
            return Halt.NO_ROOM;
        }
        return mode() == PUMP && sawSource ? Halt.NOT_ENDLESS : hasTurnedDown() ? Halt.FILTER_LEAVES_NOTHING : Halt.NO_SOURCE;
    }

    /** The sources of the pool that is too small to pump from. */
    @Override
    public long haltNumber() {
        return halt() == Halt.NOT_ENDLESS ? sourcesFound : 0;
    }

    /** How many sources that pool would have to have; 0 for a fluid no pool of which is endless. */
    public int sourcesWanted() {
        return sawOneThatMayBeEndless ? sourcesNeeded() : 0;
    }

    /** It goes on draining over a block that can not stand in the holes, and says so for as long as that block lies in its slot. */
    @Override
    public Halt halt() {
        Halt why = super.halt();
        return (why == Halt.NONE || why == Halt.NO_SOURCE || why == Halt.FILTER_LEAVES_NOTHING) && mode() == DRAIN && doesNotStand != null
                && fill.getStackInSlot(0).is(doesNotStand) ? Halt.CANNOT_STAND : why;
    }

    private int bucketsAtOnce() {
        return Math.min(maxBatch(), tank.room() / FluidType.BUCKET_VOLUME);
    }

    /** One well is enough for any number of buckets; a pool being drained gives one a source. */
    @Override
    protected int mostAtOnce() {
        return mode() == PUMP ? 1 : bucketsAtOnce();
    }

    @Override
    protected int sizeOf(int positions) {
        return mode() == PUMP ? Math.max(1, bucketsAtOnce()) : positions;
    }

    /** One operation takes one fluid: its tank holds no two. */
    @Override
    protected boolean joins(ServerLevel level, BlockPos pos, BlockState state, boolean first) {
        Fluid fluid = state.getFluidState().getType();
        if (first) {
            taking = fluid;
        }
        return fluid == taking;
    }

    // ------------------------------------------------------------------ the work

    @Override
    protected Outcome work(ServerLevel level, BlockPos pos, BlockState state) {
        if (!wanted(state)) {
            return Outcome.GONE;
        }
        FluidStack bucket = bucketOf(state.getFluidState());
        if (!madeFluid.isEmpty() && !FluidStack.isSameFluidSameComponents(madeFluid, bucket)) {
            // Another fluid by now than when it was picked. What the tick took so far goes on as one.
            return Outcome.GONE;
        }
        if (tank.roomFor(bucket) - madeFluid.getAmount() < FluidType.BUCKET_VOLUME) {
            return FluidStack.isSameFluidSameComponents(tank.getFluid(), bucket) ? Outcome.NO_ROOM : Outcome.GONE;
        }
        if (mode() == PUMP) {
            countAgain(level, pos);
            if (target(level, pos, state) == null) {
                lookAgain();
                return Outcome.GONE;
            }
            // Its tank may be smaller than when it was picked: a tier taken out meanwhile.
            int buckets = Math.min(batch(), (tank.roomFor(bucket) - madeFluid.getAmount()) / FluidType.BUCKET_VOLUME);
            collect(bucket.copyWithAmount(FluidType.BUCKET_VOLUME * buckets));
            if (buckets < batch()) {
                leaveOfBatch(batch() - buckets);
                return Outcome.NO_ROOM;
            }
            again(pos);
            return Outcome.DONE;
        }
        if (!hasRoomFor(LaidByAMachine.leavesBehind(fill.getStackInSlot(0)))) {
            return Outcome.NO_ROOM;
        }
        FakePlayer placer = standIn(level);
        Outcome whyNot = whyNotTake(level, placer, pos, state);
        if (whyNot != null) {
            return whyNot;
        }
        if (!take(level, placer, pos, state)) {
            return Outcome.GONE;
        }
        collect(bucket);
        drained = true;
        // Once nothing is left of the pool, one more look and the edges are told: not half a minute later.
        lookAgain();
        return Outcome.DONE;
    }

    /** The source gone from its block, the way a bucket or a sponge takes it out of that kind of block. */
    private boolean take(ServerLevel level, FakePlayer placer, BlockPos pos, BlockState state) {
        // A bubble column is water that somebody's soul sand stirs: what it leaves tells no neighbour either.
        if (!(state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof BubbleColumnBlock)) {
            if (state.getBlock() instanceof BucketPickup holder) {
                return !holder.pickupBlock(placer, level, pos, state).isEmpty();
            }
            Block.dropResources(state, level, pos);
        }
        // No neighbour hears of it, or the rest of the pool would run into the hole.
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        fillTheHole(level, placer, pos);
        return true;
    }

    /**
     * The next block out of its slot, laid as a hand lays it: a torch over nothing stays in the slot. Asked with the hole
     * empty already, or a slab would stand there with the water in it that is in the tank. Whoever swims there is not asked: the
     * hole would stay open for good.
     */
    private void fillTheHole(ServerLevel level, FakePlayer placer, BlockPos pos) {
        ItemStack filling = fill.getStackInSlot(0).copyWithCount(1);
        if (!LaidByAMachine.mayLay(filling)) {
            return;
        }
        BlockState wanted = LaidByAMachine.stateWhoeverIsThere(level, placer, pos, facing(getBlockState()), filling, true);
        doesNotStand = wanted == null ? filling.getItem() : null;
        if (wanted != null && AsPlayer.place(level, placer, pos, wanted, () -> LaidByAMachine.rest(level, placer, pos, filling))) {
            fill.extractItem(0, 1, false);
            collect(LaidByAMachine.leavesBehind(filling));
        }
    }

    /** An empty tank takes any fluid: sources passed over for the one that was in it are wanted now. */
    @Override
    protected void contentsChanged() {
        if (sawAnotherFluid && tank.isEmpty()) {
            lookAgain();
        }
        super.contentsChanged();
    }

    // ------------------------------------------------------------------ after a pass

    @Override
    protected void passBegins(ServerLevel level) {
        sawSource = false;
        sawAnotherFluid = false;
        sawOneThatMayBeEndless = false;
        neverBack = null;
        forgetTheCount();
        told = 0;
    }

    private void forgetTheCount() {
        uncounted.clear();
        counted.clear();
        edge.clear();
        poolSize = 0;
        largestPool = 0;
        countingAgain = false;
    }

    /** A slice of the endless pool with every bucket out of it, once it is time: when it has too few left it is none any more. */
    private void countAgain(ServerLevel level, BlockPos pos) {
        if (!pos.equals(endlessPool) || level.getGameTime() < countAgainAt) {
            return;
        }
        if (!countingAgain) {
            forgetTheCount();
            countingAgain = true;
            uncounted.enqueue(pos.asLong());
        }
        if (!countThePools(level, ServerConfig.valueOr(ServerConfig.AREA_POSITIONS_PER_TICK, 1024))) {
            forgetTheCount();
            endlessPool = null;
            lookAgain();
        }
    }

    @Override
    protected void startOver() {
        super.startOver();
        endlessPool = null;
        drained = false;
    }

    @Override
    protected boolean lookFurther(ServerLevel level, int budget) {
        return mode() == PUMP ? countThePools(level, budget) : drained && tellTheEdges(level, budget);
    }

    /**
     * Counts the pools the pass came across, one after the other and any number of them a tick, until
     * one is large enough or none is left. True while there is more to count, or when one was found.
     */
    private boolean countThePools(ServerLevel level, int budget) {
        BlockPos.MutableBlockPos beside = new BlockPos.MutableBlockPos();
        for (int looked = 0; looked < budget; looked++) {
            if (edge.isEmpty()) {
                largestPool = Math.max(largestPool, poolSize);
                poolSize = 0;
                if (uncounted.isEmpty()) {
                    sourcesFound = largestPool;
                    return false;
                }
                long next = uncounted.dequeueLong();
                if (counted.add(next)) {
                    edge.enqueue(next);
                    poolCorner = next;
                }
                continue;
            }
            BlockPos at = BlockPos.of(edge.dequeueLong());
            FluidState source = LiveChunks.isThere(level, at) ? level.getFluidState(at) : Fluids.EMPTY.defaultFluidState();
            if (!source.isSource()) {
                continue;
            }
            if (++poolSize >= sourcesNeeded()) {
                endlessPool = BlockPos.of(poolCorner);
                endlessFluid = source.getType();
                countAgainAt = level.getGameTime() + ServerConfig.valueOr(ServerConfig.AREA_LOOK_AGAIN_TICKS, 600);
                again(endlessPool);
                forgetTheCount();
                return true;
            }
            for (Direction side : Direction.values()) {
                beside.setWithOffset(at, side);
                if (!counted.contains(beside.asLong()) && LiveChunks.isThere(level, beside)
                        && isSameSource(level.getFluidState(beside), source)) {
                    counted.add(beside.asLong());
                    edge.enqueue(beside.asLong());
                }
            }
        }
        return true;
    }

    /** What still flows in a drained pool and around it looks at itself again, and runs dry. */
    private boolean tellTheEdges(ServerLevel level, int budget) {
        BoundingBox around = box().inflatedBy(1);
        int all = around.getXSpan() * around.getYSpan() * around.getZSpan();
        for (int looked = 0; looked < budget && told < all; looked++, told++) {
            BlockPos at = new BlockPos(around.minX() + told % around.getXSpan(),
                    around.minY() + told / (around.getXSpan() * around.getZSpan()),
                    around.minZ() + told / around.getXSpan() % around.getZSpan());
            FluidState there = LiveChunks.isThere(level, at) ? level.getFluidState(at) : Fluids.EMPTY.defaultFluidState();
            if (!there.isEmpty() && !there.isSource()) {
                level.scheduleTick(at, there.getType(), 1);
            }
        }
        drained = told < all;
        return drained;
    }

    // ------------------------------------------------------------------ inventory access

    public IItemHandler fillHandler() {
        return fill;
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        card.stays("blocks", fill);
    }

    @Override
    protected @Nullable IItemHandler autoInputHandler() {
        return fill;
    }

    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        super.takeContents(to);
        takeAll(fill, to);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new PumpMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(KEY_FILL, fill.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        OversizedStacks.load(tag, KEY_FILL, fill, registries);
    }
}
