package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Counting;
import dev.symo.actualgenerators.stats.Ledger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What the three stores share: the Stratum Tank, the Flux Vault and the Depot.
 *
 * <p>A cube of three, five, seven or nine. The floor and the crown are casing, and that is where
 * the hatches go; the four walls between them are Flux Glass or the same casing, mixed as the
 * player likes. The controller stands where every controller does, in
 * the middle of the front of the lowest course, which is the floor's front edge.
 *
 * <p>A store makes nothing and pays for nothing, so it takes no upgrade and never works. Its
 * doors are its hatches and the front of the controller itself, both ways: the one controller
 * that has a door of its own (every other one's faces move nothing).
 */
public abstract class StoreBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider, CountedBlock {
    public static final int SMALLEST = 3;
    private static final int STEP = 2;
    /** A factor below this is none: it is where a window writes 1.02. */
    private static final double LEAST_FACTOR = 1.015;

    private final IntSupplier longest;
    @NotSaved("statistics are never saved")
    private final Counting<Ledger> counting = Counting.ofBlock();

    protected StoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity, IntSupplier longest) {
        super(type, pos, state, capacity);
        this.longest = longest;
    }

    // ------------------------------------------------------------------ the shape

    @Override
    public final Extent[] sliders() {
        return new Extent[]{Extent.WIDTH};
    }

    @Override
    public final int sizeStep(Extent extent) {
        return STEP;
    }

    @Override
    public final int minSize(Extent extent) {
        return SMALLEST;
    }

    /** Odd, whatever the config says: the controller stands in the middle of its wall. */
    @Override
    protected final int longestSize(Extent extent) {
        int most = longest.getAsInt();
        return most % STEP == 0 ? most - 1 : most;
    }

    @Override
    public Component sizeName(int width, int height, int depth) {
        return super.sizeName(width, width, width);
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        return super.previewLabel(width, width, width);
    }

    /** A cube, whatever height and depth it is asked with: its one slider is the width. */
    @Override
    public final BlockPos[] bounds(int width, int height, int depth) {
        return super.bounds(width, width, width);
    }

    /** Every size there is stands in one place: tried the largest first. */
    @Override
    protected final Stream<BlockPos[]> locate(ServerLevel level) {
        return IntStream.iterate(maxSize(Extent.WIDTH), size -> size >= SMALLEST, size -> size - STEP)
                .mapToObj(size -> bounds(size, size, size));
    }

    @Override
    public final Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (pos.getY() == min.getY() || pos.getY() == max.getY()) {
            return Requirement.SHELL;
        }
        return Structure.onSurface(min, max, pos) ? Requirement.SPECIAL : Requirement.INTERIOR;
    }

    /** The walls: what the hologram shows and what Build takes first. */
    @Override
    public final @Nullable Block specialCasing() {
        return ModBlocks.FLUX_GLASS.get();
    }

    @Override
    public final boolean specialAccepts(BlockPos min, BlockPos max, BlockPos pos, BlockState state) {
        return state.is(ModBlocks.FLUX_GLASS.get()) || state.is(shellCasing());
    }

    /** Flux Glass first, and the casing once the glass has run out. */
    @Override
    public final List<Block> layable(BlockPos min, BlockPos max, BlockPos pos) {
        return requirementAt(min, max, pos) == Requirement.SPECIAL
                ? List.of(ModBlocks.FLUX_GLASS.get(), shellCasing()) : super.layable(min, max, pos);
    }

    /** Air, or what this store keeps inside. */
    @Override
    public final boolean interiorAccepts(BlockPos pos, BlockState state, boolean floor) {
        return state.isAir() || interiorPart(state);
    }

    // ------------------------------------------------------------------ bigger is denser

    /**
     * How often what each block or Crate inside holds on its own it holds because they stand together: twice with
     * every {@code perDoubling} of them, as a Flux Vault's crystals do, so a bigger store is a denser one. What would
     * read as {@code 1.01} in a window is nothing yet, so the smallest store holds what it always did. More than
     * there is a number for when a config asks for it: {@link #dense} stops at the most.
     */
    public static double together(int inside, int perDoubling) {
        double factor = Math.pow(2, inside / (double) perDoubling);
        return factor < LEAST_FACTOR ? 1 : factor;
    }

    /** What something that holds this much on its own holds with that factor, in whole ones, and never more than {@code most}. */
    public static long dense(double alone, double factor, long most) {
        double whole = alone * factor;
        return whole >= most ? most : Math.round(whole);
    }

    // ------------------------------------------------------------------ doors

    /** The one kind of thing it keeps. */
    protected abstract HatchKind keeps();

    @Override
    public final boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return kind == keeps() || kind == HatchKind.REDSTONE;
    }

    /** Whether something outside reaches the store through this side of the controller: its front, while it stands. */
    protected final boolean isDoor(@Nullable Direction side) {
        return isFormed() && (side == null || side == facing(getBlockState()));
    }

    /** The front is a door only while the store stands: whoever found it shut, or holds it open, asks again. */
    @Override
    protected void onStructureChanged() {
        super.onStructureChanged();
        if (level == null) {
            return;
        }
        level.invalidateCapabilities(worldPosition);
        Structure box = structure();
        if (box != null) {
            // They were let go of as hatches with slots of their own; from here on they are the store's doors.
            box.hatches().forEach(level::invalidateCapabilities);
        }
    }

    /** What still lies in a hatch goes in with the rest. */
    @Override
    protected void onStructureValidated(ServerLevel level) {
        super.onStructureValidated(level);
        Structure box = structure();
        for (BlockPos pos : box == null ? List.<BlockPos>of() : box.hatches()) {
            HatchBlockEntity hatch = LiveChunks.entityAt(level, pos, HatchBlockEntity.class);
            if (hatch != null) {
                hatch.handOver();
            }
        }
    }

    // ------------------------------------------------------------------ statistics

    /** What went through its doors and its window, and nothing else: a Crate that is broken did not move. */
    @Override
    public final Counting<Ledger> counting() {
        return counting;
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        counting.unloaded(this);
    }

    // ------------------------------------------------------------------ no work

    @Override
    public final boolean worksThingsOff() {
        return false;
    }

    @Override
    public final boolean acceptsUpgrade(UpgradeType type) {
        return false;
    }

    @Override
    protected final int baseEnergyPerTick() {
        return 0;
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        return stop(isFormed() ? Halt.NONE : Halt.NOT_FORMED);
    }

    /** Nothing of its own to do: it only holds what passes. */
    @Override
    public final boolean hasWork() {
        return false;
    }

    /** With its box whole; without one there is no block of it to shine ({@link #shines}). */
    @Override
    public final boolean isAlwaysLit() {
        return true;
    }

    @Override
    protected final boolean stopsOnAFullBuffer() {
        return false;
    }

    /** Every spot inside the walls of what stands; none while nothing does. */
    protected final Iterable<BlockPos> inside() {
        return inside(structure());
    }

    /** The same of any box. */
    protected static Iterable<BlockPos> inside(@Nullable Structure box) {
        return box == null ? List.of() : BlockPos.betweenClosed(box.min().offset(1, 1, 1), box.max().offset(-1, -1, -1));
    }
}
