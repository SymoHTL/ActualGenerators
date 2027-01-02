package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.machine.multiblock.CoilPiece;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModSounds;
import com.google.common.math.LongMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Taps the heat pockets under its plate of Geothermal Casing, laid on the ground.
 *
 * <p>Real geothermal: the heat is down there, it is finite, and it is not everywhere. A tap makes
 * its rating only while the {@link HeatPockets pockets} of the chunks its plate lies in have
 * heat in them, and only near the world floor — full within a configured depth of it, fading to
 * nothing a configured distance up, measured at the plate, so a plate laid on bedrock is what
 * earns the whole rating. A plate across a chunk corner drinks from all four pockets, an even
 * share from each; every tap in a chunk shares its pocket, a drained one regrows at a trickle,
 * and a chunk that rolled no pocket gives nothing at all: relocate.
 *
 * <p>It is a flat multiblock, not a box: a square plate of {@link ModBlocks#GEOTHERMAL_CASING
 * Geothermal Casing}, five to a configured size on a side and always odd, with a 3×3 cap of
 * Machine Casing centred on top of it and this controller in the middle of one of the cap's
 * sides, facing out. The plate is the bore: the rating grows with the square of its
 * blocks ({@link #ratingAtFullDepth}), and the buffer and the hatch rate grow with it. A bigger
 * plate drains the pocket that much faster, which is the trade. No upgrades, no tier; a warm-up
 * ramp, like every generator paid by the world. Hatches go in the cap: energy leaves through
 * energy hatches, brine through fluid hatches, and a bucket on the controller takes a bucket's
 * worth.
 *
 * <p>As it works it brings up <b>Thermal Brine</b> into the tanks of its fluid output hatches: by
 * the area of its plate where the FE go by the square of it, so a small tap makes little power and
 * brine that can be used ({@link #brineWorth}). Nothing puts anything in, and full hatches simply
 * stop collecting. Corium is the Chemical Reactor's, out of the sludge the Refinery leaves of the
 * brine; a hatch of an older tap that still holds Corium keeps it.
 */
public class GeothermalTapBlockEntity extends MultiblockControllerBlockEntity implements MenuProvider {
    private static final String KEY_FEE = "Fee";

    /** The plate is one block thick and the cap one more. */
    private static final int HEIGHT = 2;
    /** The smallest plate: one ring round the cap. */
    private static final int MIN_PLATE = 5;

    /** Energy hatches hand this out: the buffer, one way. */
    private final IEnergyStorage hatchEnergy = SidedEnergyWrapper.unthrottled(energy, IoMode.OUTPUT);

    /** Towards the next millibucket of brine, in FE of a 15x15 plate ({@link #brineWorth}). */
    private long fee;
    /** The pockets under the plate, summed, as of the last tick, for the readouts. */
    @NotSaved("read off the heat pockets by every tick of work")
    private long pocketRemaining;
    @NotSaved("read off the heat pockets by every tick of work")
    private long pocketCapacity;
    /** The chunks the plate lies in, for the plate it was worked out for. */
    private List<ChunkPos> chunks = List.of();
    private @Nullable Structure chunksFor;

    public GeothermalTapBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GEOTHERMAL_TAP.get(),
                pos,
                state,
                () -> ServerConfig.valueOr(ServerConfig.GEOTHERMAL_CAPACITY, 40_000L));
    }

    // ------------------------------------------------------------------ the shape

    @Override
    public int minSize(Extent extent) {
        return extent == Extent.HEIGHT ? HEIGHT : MIN_PLATE;
    }

    /** Odd on a side, so the cap sits centred; an even config value rounds down. */
    @Override
    protected int longestSize(Extent extent) {
        if (extent == Extent.HEIGHT) {
            return HEIGHT;
        }
        int size = Math.max(MIN_PLATE, ServerConfig.valueOr(ServerConfig.GEOTHERMAL_MAX_SIZE, 15));
        return size % 2 == 0 ? size - 1 : size;
    }

    @Override
    public int sizeStep(Extent extent) {
        return extent == Extent.HEIGHT ? 1 : 2;
    }

    @Override
    public @Nullable Block specialCasing() {
        return ModBlocks.GEOTHERMAL_CASING.get();
    }

    /** The bottom layer is the plate; on top of it only the 3×3 cap round the middle is anything. */
    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (pos.getY() == min.getY()) {
            return Requirement.SPECIAL;
        }
        int centreX = (min.getX() + max.getX()) / 2;
        int centreZ = (min.getZ() + max.getZ()) / 2;
        return Math.abs(pos.getX() - centreX) <= 1 && Math.abs(pos.getZ() - centreZ) <= 1
                ? Requirement.SHELL
                : Requirement.FREE;
    }

    /** The plate wears the coil: each block the piece of the ring it lies on round the centre. */
    @Override
    protected BlockState shellState(Structure box, BlockPos pos, BlockState state, boolean formed) {
        if (!state.hasProperty(CoilPiece.COIL)) {
            return state;
        }
        int dx = pos.getX() - (box.min().getX() + box.max().getX()) / 2;
        int dz = pos.getZ() - (box.min().getZ() + box.max().getZ()) / 2;
        return state.setValue(CoilPiece.COIL, formed ? CoilPiece.at(dx, dz, box.sizeX() / 2, box.sizeZ() / 2) : CoilPiece.NONE);
    }

    /** The plate centred under the cap, the cap centred behind the controller. */
    @Override
    public BlockPos[] bounds(int width, int height, int depth) {
        Direction facing = facing(getBlockState());
        Direction right = facing.getClockWise();
        BlockPos plateCentre = worldPosition.relative(facing.getOpposite()).below();
        BlockPos near = plateCentre.relative(right.getOpposite(), width / 2).relative(facing, depth / 2);
        BlockPos far = plateCentre.relative(right, width / 2).relative(facing.getOpposite(), depth / 2).above();
        return corners(near, far);
    }

    /**
     * Walks the plate from the block under the cap's centre out to its edges. The cap has to be
     * centred on it, so the runs both ways have to match; an oversized plate is a plate with a
     * ring nobody counts. The plate of another tap that stands is where this one's ends: a plate
     * is the bore of one tap, and two taps can lie edge to edge. Where neither stands yet, each
     * leaves the other the smallest plate round its cap; and if none can stand that way, the
     * first to be looked at has the plate.
     */
    @Override
    protected Stream<BlockPos[]> locate(ServerLevel level) {
        Direction facing = facing(getBlockState());
        Direction right = facing.getClockWise();
        Predicate<BlockState> plate = state -> state.is(ModBlocks.GEOTHERMAL_CASING.get());
        BlockPos plateCentre = worldPosition.relative(facing.getOpposite()).below();
        if (run(level, plateCentre.above(), Direction.DOWN, plate, 1) == 0) {
            return Stream.empty();
        }
        int halfWidth = maxSize(Extent.WIDTH) / 2;
        int halfDepth = maxSize(Extent.DEPTH) / 2;
        Structure widest = between(bounds(2 * halfWidth + 1, HEIGHT, 2 * halfDepth + 1));
        List<Structure> standing = new ArrayList<>();
        List<Structure> all = new ArrayList<>();
        for (MultiblockControllerBlockEntity beside : loadedControllers(level)) {
            if (beside != this && beside instanceof GeothermalTapBlockEntity tap) {
                Structure theirs = tap.structure() != null ? tap.structure() : tap.waitsFor(level);
                if (theirs != null && theirs.touches(widest)) {
                    all.add(theirs);
                    if (tap.structure() != null) {
                        standing.add(theirs);
                    }
                }
            }
        }
        int[] across = {run(level, plateCentre, right, plate, halfWidth), run(level, plateCentre, right.getOpposite(), plate, halfWidth)};
        int[] along = {run(level, plateCentre, facing, plate, halfDepth), run(level, plateCentre, facing.getOpposite(), plate, halfDepth)};
        return (all.size() == standing.size() ? Stream.of(standing) : Stream.of(all, standing))
                .map(others -> largest(half(plateCentre, right, across, others), half(plateCentre, facing, along, others), others))
                .filter(Objects::nonNull);
    }

    /** The smallest plate, round a cap that is there: what a tap that does not stand is left by one beside it. Null without a whole cap. */
    private @Nullable Structure waitsFor(ServerLevel level) {
        Structure least = between(bounds(MIN_PLATE, HEIGHT, MIN_PLATE));
        if (!LiveChunks.isThereBetween(level, least.min(), least.max())) {
            return null;
        }
        BlockPos middle = worldPosition.relative(facing(getBlockState()).getOpposite());
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
            if (!pos.equals(worldPosition) && !isWall(level.getBlockState(pos))) {
                return null;
            }
        }
        return least;
    }

    private static Structure between(BlockPos[] corners) {
        return new Structure(corners[0], corners[1], List.of(), List.of());
    }

    /**
     * How far the plate goes on both ways from under the cap. Nought where it goes further one way than the other, but for a plate
     * with another tap's beside it: what is over is that one's.
     */
    private static int half(BlockPos centre, Direction way, int[] runs, List<Structure> others) {
        int there = free(centre, way, runs[0], others);
        int back = free(centre, way.getOpposite(), runs[1], others);
        return there == back || !others.isEmpty() ? Math.min(there, back) : 0;
    }

    /** The largest plate no wider and no deeper than this that no other tap's reaches into, or null where the smallest is too large. */
    private BlockPos @Nullable [] largest(int halfWidth, int halfDepth, List<Structure> others) {
        BlockPos[] largest = null;
        int most = 0;
        for (int width = minSize(Extent.WIDTH); width <= 2 * halfWidth + 1; width += 2) {
            for (int depth = minSize(Extent.DEPTH); depth <= 2 * halfDepth + 1; depth += 2) {
                BlockPos[] box = bounds(width, HEIGHT, depth);
                if (width * depth > most && others.stream().noneMatch(between(box)::touches)) {
                    largest = box;
                    most = width * depth;
                }
            }
        }
        return largest;
    }

    /** A plate is the bore of one tap: what lies in that of another that stands is not laid, not counted and not taken. */
    @Override
    protected boolean isAnothers(BlockPos pos, List<MultiblockControllerBlockEntity> around) {
        return around.stream().anyMatch(other -> other instanceof GeothermalTapBlockEntity && other.structure() != null
                && other.structure().contains(pos) && pos.getY() == other.structure().min().getY());
    }

    /** How many of the {@code run} blocks from {@code from} on lie in no plate of another tap. */
    private static int free(BlockPos from, Direction direction, int run, List<Structure> others) {
        for (int step = 1; step <= run; step++) {
            BlockPos pos = from.relative(direction, step);
            if (others.stream().anyMatch(other -> other.contains(pos))) {
                return step - 1;
            }
        }
        return run;
    }

    @Override
    public Component previewLabel(int width, int height, int depth) {
        return Component.translatable("gui.actualgenerators.tap.preview.label",
                Numbers.sides(width, height, depth), Numbers.sent(width * depth));
    }

    /** Blocks in the plate: the bore. Zero while nothing is formed. */
    public int plates() {
        Structure plate = structure();
        return plate == null ? 0 : plate.sizeX() * plate.sizeZ();
    }

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return hatchEnergy;
    }

    /** FE and brine out, nothing in. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return switch (kind) {
            case ENERGY, FLUID -> direction == HatchDirection.OUTPUT;
            case REDSTONE -> true;
            case ITEM -> false;
        };
    }

    /** Every plate block is one more share, and the buffer and hatch rate follow it. */
    @Override
    public int maxBatch() {
        return Math.max(1, plates());
    }

    @Override
    public boolean acceptsUpgrade(UpgradeType type) {
        // The plate is the upgrade.
        return false;
    }

    @Override
    protected void onStructureChanged() {
        wake();
        setChanged();
    }

    // ------------------------------------------------------------------ work

    @Override
    public boolean usesWarmupRamp() {
        return true;
    }

    @Override
    protected int baseEnergyPerTick() {
        return ratedEnergyPerTick();
    }

    /**
     * FE/t the tap is worth at full warmth: {@link #ratingAtFullDepth} of its plate, scaled by how
     * deep the plate lies; nothing without a plate or a pocket.
     */
    public int ratedEnergyPerTick() {
        if (!isFormed() || pocketRemaining <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.round(ratingAtFullDepth(plates()) * depthFactor()));
    }

    /**
     * FE/t of a plate of this many blocks at full depth: the 15x15's figure times (blocks / 225)
     * squared, so a 5x5 makes an 81st of it and is not too strong for the early game.
     */
    public static double ratingAtFullDepth(int plates) {
        double share = plates / (double) REFERENCE_PLATES;
        return ServerConfig.valueOr(ServerConfig.GEOTHERMAL_FE_PER_TICK_AT_15, 67_500) * share * share;
    }

    /** The plate {@code energyPerTickAt15x15} is the rating of. */
    private static final int REFERENCE_PLATES = 15 * 15;

    /** FE/t it is actually making: the rating, scaled by however warm it has got. */
    public int generatedEnergyPerTick() {
        return warmed(ratedEnergyPerTick());
    }

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.TAP_STEAM, 0.5F);
    }

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isFormed()) {
            return stop(Halt.NOT_FORMED);
        }
        HeatPockets pockets = HeatPockets.get(level);
        List<ChunkPos> chunks = tappedChunks();
        long now = level.getGameTime();
        readPockets(level, pockets, chunks);
        long remaining = pocketRemaining;
        long capacity = pocketCapacity;
        if (energy.isFull()) {
            return stop(whyFull());
        }
        int want = generatedEnergyPerTick();
        if (want <= 0) {
            return stop(capacity <= 0 ? Halt.NO_POCKET : remaining <= 0 ? Halt.POCKET_SPENT : Halt.NO_HEAT);
        }
        long drawn = drawFor(pockets, level, chunks, want, energy.room(), now);
        if (drawn <= 0) {
            return stop(capacity <= 0 ? Halt.NO_POCKET : Halt.POCKET_SPENT);
        }
        pocketRemaining -= drawn;
        long made = make(drawn);
        collectBrine(made);
        return made > 0 || stop(whyFull());
    }

    /**
     * One tick's draw: the rating out of the pockets under the plate, but never more than the
     * buffer has room for, so heat that could not be stored stays in the ground.
     */
    public static long drawFor(HeatPockets pockets, ServerLevel level, List<ChunkPos> chunks, long rate, long room, long now) {
        return drawShared(pockets, level, chunks, Math.min(rate, room), now);
    }

    /**
     * Up to {@code want} FE out of the pockets under the plate: an even share from every one, so
     * they drain level, then whatever is still wanted from whichever of them has it, so a dry
     * chunk costs the tap nothing but its share.
     */
    public static long drawShared(HeatPockets pockets, ServerLevel level, List<ChunkPos> chunks, long want, long now) {
        long drawn = 0;
        for (ChunkPos chunk : chunks) {
            drawn += pockets.draw(level, chunk, want / chunks.size(), now);
        }
        for (ChunkPos chunk : chunks) {
            if (drawn >= want) {
                break;
            }
            drawn += pockets.draw(level, chunk, want - drawn, now);
        }
        return drawn;
    }

    /** The chunks the plate lies in, up to four; every one's pocket is tapped. Nothing while nothing stands. */
    public List<ChunkPos> tappedChunks() {
        Structure plate = structure();
        if (plate == null) {
            return List.of();
        }
        if (plate != chunksFor) {
            chunks = chunksOf(plate.min(), plate.max());
            chunksFor = plate;
        }
        return chunks;
    }

    /** Every chunk a structure spanning these corners lies in. */
    public static List<ChunkPos> chunksOf(BlockPos min, BlockPos max) {
        List<ChunkPos> found = new ArrayList<>(4);
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= SectionPos.blockToSectionCoord(max.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= SectionPos.blockToSectionCoord(max.getZ()); z++) {
                found.add(new ChunkPos(x, z));
            }
        }
        return List.copyOf(found);
    }

    /** FE a 15x15 plate makes for every millibucket of brine it brings up. */
    public static long energyPerBrineMillibucket() {
        return Math.max(1, ServerConfig.valueOr(ServerConfig.GEOTHERMAL_FE_PER_BRINE_MB, 100_000));
    }

    /**
     * What FE made by a plate of this many blocks count for in brine: as many FE of a 15x15. The FE
     * grow with the square of the plate and the brine with a configured power of it, so what lies
     * between the two is put on here, and heat, depth and a pocket running dry are in both alike.
     */
    public static long brineWorth(long made, int plates) {
        double power = ServerConfig.valueOr(ServerConfig.GEOTHERMAL_BRINE_AREA_POWER, 1.0);
        return Math.round(made * Math.pow(Math.max(1, plates) / (double) REFERENCE_PLATES, power - 2));
    }

    /** A millibucket of brine for every configured FE's worth, past its fluid output hatches or into them; what neither takes is lost. */
    private void collectBrine(long made) {
        fee += brineWorth(made, plates());
        long perMillibucket = energyPerBrineMillibucket();
        if (fee < perMillibucket) {
            return;
        }
        int millibuckets = (int) Math.min(Integer.MAX_VALUE, fee / perMillibucket);
        fee %= perMillibucket;
        bringOut(new FluidStack(ModFluids.THERMAL_BRINE.source().get(), millibuckets));
    }

    // ------------------------------------------------------------------ depth and pocket

    /** How much of the rating the plate's depth is worth, nought to one; nothing without a plate. */
    public double depthFactor() {
        Structure plate = structure();
        return plate == null || level == null ? 0 : depthFactor(plate.min().getY(), level.getMinBuildHeight());
    }

    /**
     * Full within {@code fullDepth} of the world floor, nothing {@code reach} or more above it,
     * a straight line between.
     */
    public static double depthFactor(int y, int minBuildHeight) {
        int depth = y - minBuildHeight;
        int full = ServerConfig.valueOr(ServerConfig.GEOTHERMAL_FULL_DEPTH, 8);
        int reach = Math.max(full + 1, ServerConfig.valueOr(ServerConfig.GEOTHERMAL_REACH, 48));
        if (depth <= full) {
            return 1.0;
        }
        if (depth >= reach) {
            return 0.0;
        }
        return (reach - depth) / (double) (reach - full);
    }

    private void readPockets(ServerLevel level, HeatPockets pockets, List<ChunkPos> chunks) {
        long remaining = 0;
        long capacity = 0;
        for (ChunkPos chunk : chunks) {
            remaining = LongMath.saturatedAdd(remaining, pockets.remaining(level, chunk, level.getGameTime()));
            capacity = LongMath.saturatedAdd(capacity, pockets.capacity(level, chunk));
        }
        pocketRemaining = remaining;
        pocketCapacity = capacity;
    }

    /** For whoever looks: a tap that redstone holds reads no pocket of its own accord, and after a load it said there was none. */
    private void readPocketsIfHeld() {
        if (level instanceof ServerLevel server && isFormed() && !mayRun()) {
            readPockets(server, HeatPockets.get(server), tappedChunks());
        }
    }

    /** Whether there is a pocket under it at all, a spent one included. */
    public boolean hasPocket() {
        readPocketsIfHeld();
        return pocketCapacity > 0;
    }

    /** How full its pockets are, in thousandths; 0 as well where there is none under it. */
    public int pocketPermille() {
        readPocketsIfHeld();
        return pocketCapacity <= 0 ? 0 : (int) Math.round(1000.0 * pocketRemaining / pocketCapacity);
    }

    public long pocketRemaining() {
        return pocketRemaining;
    }

    public long pocketCapacity() {
        return pocketCapacity;
    }

    // ------------------------------------------------------------------ menu

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new GeothermalTapMenu(containerId, playerInventory, this);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong(KEY_FEE, fee);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fee = SavedCount.ofLong(tag, KEY_FEE);
    }
}
