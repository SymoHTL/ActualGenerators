package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A multiblock that works in lots on FE and comes in three sizes: the Electric Blast Furnace, the
 * Resonance Crusher and the chemical plants.
 *
 * <p><b>The shape</b> is one slider with three stops: stop N is {@link #sideAt} across,
 * {@link #deepAt} deep and {@link #tallAt} tall, with the controller in the middle of the bottom
 * course of the front wall. What stands where in it is the machine's.
 *
 * <p><b>The work</b>, consume first: when a lot starts, what it takes leaves the input hatches and
 * the room its products need is there; when its work is done the products go in. FE is drawn every
 * working tick; without it the lot waits and loses nothing. Which recipe a lot is, and what it
 * costs, is the machine's ({@link #commit}).
 *
 * <p><b>Upgrades</b>: the four, in the window's bottom row once the box stands. No tier.
 */
public abstract class LotMachineBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    /** The slider's stops. */
    public static final int MIN_STOP = 1;
    public static final int MAX_STOP = 3;

    /** The items of the running lot. Every field of it is saved by the machine, under its own keys. */
    protected final ItemLot items = new ItemLot();
    /** The running lot's work done, in shares of {@link #WHOLE_OPERATION}. */
    protected int progress;
    /** Operations in the running lot; zero between lots. */
    protected int lot;
    /** The running lot's ticks before upgrades. */
    protected int lotTicks;

    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.INPUT);

    protected LotMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacityPerBlock) {
        super(type, pos, state, capacityPerBlock);
    }

    // ------------------------------------------------------------------ the shape

    /** Blocks across at a stop. */
    public abstract int sideAt(int stop);

    /** Blocks tall at a stop. */
    public abstract int tallAt(int stop);

    /** Blocks from the controller's wall to the back at a stop: as many as across, but for the ring. */
    public int deepAt(int stop) {
        return sideAt(stop);
    }

    /** Operations at a time at this stop, before stack upgrades: the blocks inside, unless the machine says otherwise. */
    public int operationsAt(int stop) {
        int inside = sideAt(stop) - 2;
        return inside * inside * (tallAt(stop) - 2);
    }

    /** {@link #operationsAt} for a box, standing or on paper. */
    public final int operationsIn(Structure box) {
        return operationsAt(Math.max(MIN_STOP, stopOf(box)));
    }

    @Override
    public Extent[] sliders() {
        return new Extent[]{Extent.WIDTH};
    }

    @Override
    public int sliderMin(Extent extent) {
        return MIN_STOP;
    }

    @Override
    public int sliderMax(Extent extent) {
        return MAX_STOP;
    }

    @Override
    public int sizeStep(Extent extent) {
        return 1;
    }

    /** In blocks: {@link #reach()} is measured in them and the slider is not. */
    @Override
    public int minSize(Extent extent) {
        return extentAt(extent, MIN_STOP);
    }

    @Override
    protected int longestSize(Extent extent) {
        return extentAt(extent, MAX_STOP);
    }

    private int extentAt(Extent extent, int stop) {
        return switch (extent) {
            case WIDTH -> sideAt(stop);
            case HEIGHT -> tallAt(stop);
            case DEPTH -> deepAt(stop);
        };
    }

    /** The stop a box this many blocks across is, or 0 when it is none. */
    public int stopAcross(int across) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            if (sideAt(stop) == across) {
                return stop;
            }
        }
        return 0;
    }

    /** The stop of a box, or 0 for none: its front is never the longer of its two ways, whichever way it faces. */
    public int stopOf(Structure box) {
        return stopAcross(Math.min(box.sizeX(), box.sizeZ()));
    }

    /** The stop that stands, or the one the slider is set to while nothing does. */
    public int stop() {
        Structure box = structure();
        int found = box == null ? 0 : stopOf(box);
        return found == 0 ? previewSize(Extent.WIDTH) : found;
    }

    @Override
    public int standingSize(Extent extent) {
        return extent == Extent.WIDTH ? stop() : previewSize(extent);
    }

    @Override
    public Component sizeName(int width, int height, int depth) {
        return Component.translatable("gui.actualgenerators.ebf.size", Numbers.sent(width));
    }

    @Override
    protected void rememberSize(Structure found) {
        int stop = stopOf(found);
        if (stop > 0) {
            setPreviewSize(Extent.WIDTH, stop);
        }
    }

    /** {@code width} is a stop: the box at that stop, the controller in the middle of its front wall. */
    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return super.bounds(sideAt(stop), tallAt(stop), deepAt(stop));
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        int stop = Math.clamp(width, MIN_STOP, MAX_STOP);
        return Component.translatable("gui.actualgenerators.ebf.preview.label", Numbers.sent(stop),
                Numbers.sides(sideAt(stop), tallAt(stop), deepAt(stop)), Numbers.sent(operationsAt(stop)));
    }

    /**
     * Which stops could stand here, biggest first: each one's {@link #landmarks} are casing,
     * hatches or a controller; {@code find} checks everything else.
     */
    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(MAX_STOP, stop -> stop >= MIN_STOP, stop -> stop - 1).mapToObj(stop -> bounds(stop, 0, 0))
                .filter(box -> isThere(level, box[0], box[1])
                        && landmarks(box[0], box[1]).stream().allMatch(spot -> isShell(level.getBlockState(spot))));
    }

    /** A few spots that are wall in a box of this size: its eight corners, where it has them. */
    protected List<BlockPos> landmarks(BlockPos min, BlockPos max) {
        List<BlockPos> corners = new ArrayList<>(8);
        for (int x : new int[]{min.getX(), max.getX()}) {
            for (int y : new int[]{min.getY(), max.getY()}) {
                for (int z : new int[]{min.getZ(), max.getZ()}) {
                    corners.add(new BlockPos(x, y, z));
                }
            }
        }
        return corners;
    }

    /** The places between two corners that pass, the farthest from the controller in front. */
    protected final List<BlockPos> farthestFirst(BlockPos min, BlockPos max, Predicate<BlockPos> wanted) {
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (wanted.test(pos)) {
                spots.add(pos.immutable());
            }
        }
        spots.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(worldPosition)).reversed());
        return spots;
    }

    // ------------------------------------------------------------------ the lot

    @Override
    public IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        return true;
    }

    /** The box is the lot, and stack upgrades multiply it as they multiply a chassis' batch. */
    @Override
    public int maxBatch() {
        Structure box = structure();
        return batchFor(box == null ? 0 : operationsIn(box));
    }

    /** A lot begun in a larger box, or with more upgrades in, keeps the buffer a tick of it takes until it ends. */
    @Override
    public double workFactor() {
        return super.workFactor() * Math.max(1.0, lot / (double) maxBatch());
    }

    /** The lot of a box of this many operations, with the upgrades in now. */
    public int batchFor(int operations) {
        return Math.max(1, operations) * tuning().maxBatch(stackUpgrades());
    }

    /** Ticks the running lot takes with the upgrades in now; zero between lots. */
    public int duration() {
        return lot > 0 ? ticksForOperation(lotTicks) : 0;
    }

    /** Operations in the lot that is running; zero between lots. */
    public int lot() {
        return lot;
    }

    @Override
    public int ticksLeft() {
        return lot > 0 && lotTicks > 0 ? Math.ceilDiv(Math.max(0, WHOLE_OPERATION - progress), tickOf(lotTicks)) : 0;
    }

    @Override
    public double progressFraction() {
        return lot > 0 ? shareDone(progress) : 0;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        if (lot > 0 && !workIsDone() && isForNothing()) {
            callOff(level, pos);
            endLot(level);
            // It may not have worked before either: unsaved, the next start of the world would hand it all back again.
            setChanged();
        }
        if (lot == 0) {
            if (!commit(level)) {
                return false;
            }
            // Before it is known whether the work can be paid: the hatches are saved without it from here on, and may lie in another chunk.
            setChanged();
        }
        // A share of the lot at the speed it runs now (MachineBlockEntity.WHOLE_OPERATION).
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(lot))) {
                return stop(whyUnpaid());
            }
            workOn(level);
        }
        if (progress >= WHOLE_OPERATION) {
            Halt notYet = whyNotYet(level);
            if (notYet != null) {
                setChanged();
                return stop(notYet);
            }
            // The work is paid for: from here what the lot owes is its products.
            workDone();
            if (!deliver()) {
                // Done, and the products wait for room someone took meanwhile: that costs nothing.
                setChanged();
                return stop(whyStillOwed());
            }
            endLot(level);
        }
        changedWithin();
        return true;
    }

    private void endLot(ServerLevel level) {
        boolean larger = lot > maxBatch();
        progress = 0;
        lot = 0;
        lotTicks = 0;
        if (larger) {
            applyUpgrades();
        }
        delivered(level);
    }

    /** Whether the running lot will bring out nothing at all, its products having gone with the mod they came from. */
    protected boolean isForNothing() {
        return items.isForNothing();
    }

    /** What a lot took that will bring out nothing goes back to the player. */
    protected void callOff(ServerLevel level, BlockPos pos) {
        items.takeLeavings(false, stack -> spill(level, pos, stack));
    }

    /**
     * Finds a recipe the input hatches cover, takes the biggest lot the box, the charge and the
     * room in the output hatches allow, and sets the lot, its ticks and {@link #progress}. False
     * after {@link #stop} with the reason when none starts.
     */
    protected abstract boolean commit(ServerLevel level);

    /** A tick of the running lot was paid: that much of it is done. */
    protected void workOn(ServerLevel level) {
        progress += tickOf(lotTicks);
    }

    /** What keeps a lot whose work is paid for from coming out, its products aside, or null for nothing. What it took is its charge still. */
    protected @Nullable Halt whyNotYet(ServerLevel level) {
        return null;
    }

    /** The work is paid for: what the lot took is used up. */
    protected void workDone() {
        items.workDone();
    }

    /** Brings out what the finished lot owes; false while some of it still waits for room. */
    protected boolean deliver() {
        items.deliver(this::bringOut);
        return items.owed().isEmpty();
    }

    /** Why the finished lot is still here. */
    protected Halt whyStillOwed() {
        return whyNoRoom(items.owed(), List.of());
    }

    /**
     * Whether the lot in hand has become its products: by its clock and not by its charge, which is empty too once the mod it came
     * from is gone, and a lot a tick old was as good as finished.
     */
    protected boolean workIsDone() {
        return progress >= WHOLE_OPERATION;
    }

    /**
     * A lot taken and not yet delivered goes on the floor, the hatches spill their own: its charge while the
     * work is not done, its products once it is ({@link ItemLot}). Spilling the products of a lot one tick in
     * would sell 1,575 steel for a tick of FE. Fuel burnt for it stays burnt.
     */
    @Override
    protected void takeContents(Consumer<ItemStack> to) {
        boolean done = workIsDone();
        super.takeContents(to);
        items.takeLeavings(done, to);
    }

    /** The lot is out of the machine and in the hatches. */
    protected void delivered(ServerLevel level) {
    }
}
