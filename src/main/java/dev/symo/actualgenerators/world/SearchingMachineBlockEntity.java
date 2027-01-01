package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AreaWatch;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.SavedCount;
import dev.symo.actualgenerators.machine.SideConfig;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * An {@link AreaMachineBlockEntity} that looks for blocks to work on.
 *
 * <p><b>It looks a slice a tick and then sleeps.</b> A pass goes through the box layer by layer
 * and chunk by chunk, at most {@code positionsPerTick} positions a tick, skips a section whose
 * palette holds nothing it wants without looking at one block of it, and stops as soon as it has
 * found a batch. After a pass that found nothing it does not look again until the game says that
 * something in the box changed ({@link AreaWatch}), or {@code lookAgainTicks} later for what the
 * game tells nobody. Where such a pass does find work, more of it is on its way: the next one comes
 * after {@value #SOON} ticks, and each that finds none doubles the wait again.
 *
 *
 * <p>An operation is a batch of positions. They are picked when it starts, worked all at once when its time is
 * up and paid for, and what turned out to be gone by then is left out. One that finds no room for
 * what it yields waits asleep and goes on with the next free slot.
 */
public abstract class SearchingMachineBlockEntity extends AreaMachineBlockEntity implements AreaWatch.Watcher {
    private static final String KEY_JOB = "Job";
    private static final String KEY_BATCH = "Batch";
    private static final String KEY_PROGRESS = "Progress";
    /** Where the machine stood when its job was saved: the job's positions are the world's, not its own. */
    private static final String KEY_JOB_AT = "JobAt";

    /** More than this waiting and the next pass finds the rest: a wall of fire must not fill the memory. */
    private static final int MOST_NOTED = 1024;
    /** Ticks from one unasked pass to the next while they find what nobody told of. */
    private static final int SOON = 20;
    /** What asking a section whether it holds anything of use costs, in positions. */
    private static final int A_SECTION = 16;

    /** What working on one position came to. */
    protected enum Outcome {
        DONE,
        /** What it was picked for is not there any more. */
        GONE,
        /** Its placer may not. */
        REFUSED,
        /** What it yields does not fit; it is tried again when something was taken out. */
        NO_ROOM,
        /** One position, more blocks than a tick may take: it goes on next tick and costs nothing more. */
        MORE
    }

    /** More than this stood in and the next pass finds the rest: these are asked every time an idle machine looks up. */
    private static final int MOST_STOOD_IN = 64;

    @NotSaved("found again by the first pass after a load")
    private final LongLinkedOpenHashSet found = new LongLinkedOpenHashSet();
    /** Of use but for what is around them: a torch over no floor. A change next to one makes it worth another look. */
    @NotSaved("found again by the first pass after a load")
    private final LongOpenHashSet leaning = new LongOpenHashSet();
    /** Of use but for who stands there, and nothing tells when they leave. */
    @NotSaved("found again by the first pass after a load")
    private final LongLinkedOpenHashSet stoodIn = new LongLinkedOpenHashSet();
    /** The positions of the operation under way, the ones not worked yet. */
    private final LongArrayList job = new LongArrayList();
    /** How many the operation started with: its size, and what a tick of it costs. */
    private int batch;
    private int progress;

    @NotSaved("a pass starts over after a load")
    private boolean passing;
    @NotSaved("a pass starts over after a load")
    private int tile;
    @NotSaved("a pass starts over after a load")
    private boolean passAgain;
    @NotSaved("says LOOKING until the first pass after a load is through")
    private boolean lookedOnce;
    @NotSaved("the first pass after a load starts at once")
    private long nextLook;
    @NotSaved("a pass starts over after a load")
    private long passBegan;
    /** Ticks from one pass to the next while they find what nobody told of; none where it is as many as the config says. */
    @NotSaved("the first pass after a load asks the config")
    private int lookAgainAfter;
    @NotSaved("a pass starts over after a load")
    private int passTicks;
    /** Whether the pass came by time alone: what it finds, nobody told of. */
    @NotSaved("a pass starts over after a load")
    private boolean unasked;
    /** Found by such a pass and not worked yet. */
    @NotSaved("found again by the first pass after a load")
    private final LongOpenHashSet unheardOf = new LongOpenHashSet();
    @NotSaved("found again by the first pass after a load")
    private boolean workedUnheardOf;
    @NotSaved("whether the last tick ended in the middle of a pass")
    private boolean lookOn;
    @NotSaved("a claim is asked again after a load")
    private final RefusedPlaces refused = new RefusedPlaces();
    @NotSaved("told to AreaWatch again as it loads")
    private final AreaWatch.Watch watch = new AreaWatch.Watch(this);

    protected SearchingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity,
                                          IntSupplier transferRate, SideConfig sides, int outputSlots, boolean hasTank) {
        super(type, pos, state, capacity, transferRate, sides, outputSlots, hasTank);
    }

    // ------------------------------------------------------------------ what each machine says

    /** Ticks the operation under way takes at base speed. */
    protected abstract int baseTicks();

    /** Whether a block might be of use, by its state alone: asked of a section's whole palette at once. */
    protected abstract boolean wanted(BlockState state);

    /**
     * The position to work on for a block that is {@link #wanted}, or null when there is nothing to
     * do about it: a ripe plant is its own, any block of a sugar cane stands for the second one.
     */
    protected abstract @Nullable BlockPos target(ServerLevel level, BlockPos pos, BlockState state);

    protected abstract Outcome work(ServerLevel level, BlockPos pos, BlockState state);

    /** Why it cannot start whatever it finds, or {@link Halt#NONE}: asked before it looks. */
    protected Halt whyNotStart() {
        return Halt.NONE;
    }

    /** What it says when a whole pass found nothing. */
    protected abstract Halt nothingToDo();

    /** The most positions the next operation may have. */
    protected int mostAtOnce() {
        return maxBatch();
    }

    /** What a tick of an operation over this many positions is charged as. */
    protected int sizeOf(int positions) {
        return positions;
    }

    /** Whether a position joins an operation that already has some; the first is always taken. */
    protected boolean joins(ServerLevel level, BlockPos pos, BlockState state, boolean first) {
        return true;
    }

    /** How far around its area a changed block matters to it. */
    protected int hearsAround() {
        return 0;
    }

    /**
     * A block of its area is another one now. Said while redstone holds the machine too, and in the middle of setting that block:
     * noted, and nothing more.
     */
    protected void changed(BlockPos pos, BlockState state) {
    }

    /** From the top layer down, or from the bottom one up. */
    protected boolean topDown() {
        return true;
    }

    /** A pass begins. */
    protected void passBegins(ServerLevel level) {
    }

    /** A pass is through and found nothing; true while the machine has something of its own left to look at. */
    protected boolean lookFurther(ServerLevel level, int budget) {
        return false;
    }

    /** An operation is over, whatever became of its positions. */
    protected void operationOver(ServerLevel level) {
    }

    // ------------------------------------------------------------------ a tick

    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        lookOn = false;
        watch(level);
        if (job.isEmpty()) {
            progress = 0;
            Halt whyNot = whyNotStart();
            if (whyNot != Halt.NONE) {
                return stop(whyNot);
            }
            look(level);
            if (!start(level)) {
                lookOn = passing || passAgain;
                return stop(whyIdle());
            }
        }
        boolean paid = false;
        if (progress < WHOLE_OPERATION) {
            if (!pay(currentEnergyPerTick(batch))) {
                return false;
            }
            paid = true;
            progress += tickOf(baseTicks());
            changedWithin();
            if (progress < WHOLE_OPERATION) {
                return true;
            }
        }
        return finish(level) || paid || stop(Halt.NO_ROOM);
    }

    /** In the middle of a pass it goes on with it the next tick. */
    @Override
    protected int idleTicks() {
        return lookOn ? 0 : super.idleTicks();
    }

    private Halt whyIdle() {
        if (!lookedOnce) {
            return Halt.LOOKING;
        }
        return refused.isEmpty() ? nothingToDo() : Halt.CLAIMED;
    }

    /** The operation's work, and what it gave handed over at its end. */
    private boolean finish(ServerLevel level) {
        boolean did = workThrough(level);
        handOver();
        return did;
    }

    /** True when it did something or is through, false when what is left waits for room. */
    private boolean workThrough(ServerLevel level) {
        int done = 0;
        boolean waits = false;
        while (done < job.size()) {
            if (!hasWorkLeft(level)) {
                job.removeElements(0, done);
                setChanged();
                return true;
            }
            BlockPos at = BlockPos.of(job.getLong(done));
            Outcome outcome = LiveChunks.isThereAround(level, at) ? work(level, at, level.getBlockState(at)) : Outcome.GONE;
            if (outcome == Outcome.NO_ROOM) {
                waits = true;
                break;
            }
            if (outcome == Outcome.MORE) {
                job.removeElements(0, done);
                setChanged();
                return true;
            }
            if (outcome == Outcome.REFUSED) {
                refused.add(level.getGameTime(), at);
            }
            if (unheardOf.remove(at.asLong()) && outcome == Outcome.DONE) {
                workedUnheardOf = true;
                if (!passing) {
                    lookAgainIn(level, soon());
                }
            }
            done++;
        }
        job.removeElements(0, done);
        setChanged();
        if (waits) {
            return done > 0;
        }
        progress = 0;
        batch = 0;
        operationOver(level);
        return true;
    }

    /** Picks the next operation out of what was found. */
    private boolean start(ServerLevel level) {
        int most = mostAtOnce();
        while (job.size() < most && !found.isEmpty()) {
            long next = found.removeFirstLong();
            BlockPos at = BlockPos.of(next);
            if (!LiveChunks.isThereAround(level, at) || refused.has(level.getGameTime(), next)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            BlockPos target = wanted(state) ? target(level, at, state) : null;
            if (target == null || job.contains(target.asLong())) {
                continue;
            }
            if (!target.equals(at)) {
                state = level.getBlockState(target);
            }
            if (!joins(level, target, state, job.isEmpty())) {
                found.addAndMoveToFirst(next);
                break;
            }
            job.add(target.asLong());
        }
        if (job.isEmpty()) {
            return false;
        }
        batch = sizeOf(job.size());
        progress = 0;
        setChanged();
        return true;
    }

    /** Asked for as its placer, right before a block goes: null where it is the machine's to take, or what the position came to. */
    protected final @Nullable Outcome whyNotTake(ServerLevel level, FakePlayer placer, BlockPos pos, BlockState state) {
        worked();
        return switch (AsPlayer.breaking(level, placer, GameType.SURVIVAL, pos, state)) {
            case REFUSED -> Outcome.REFUSED;
            case GONE -> Outcome.GONE;
            case MINE -> null;
        };
    }

    /** This pass left something out that a tick had no room for: the next one begins as soon as it is through. */
    protected final void lookAgainSoon() {
        passAgain = true;
    }

    /** A position worth coming back to first, as soon as this operation is over. */
    protected final void again(BlockPos pos) {
        found.addAndMoveToFirst(pos.asLong());
    }

    /** Said by {@link #target}: a place that would be one if a block beside it were another. */
    protected final void cannotStandYet(BlockPos pos) {
        if (leaning.size() < MOST_NOTED) {
            leaning.add(pos.asLong());
        }
    }

    /** Said by {@link #target}: a place that is one as soon as whoever stands there has left. */
    protected final void isStoodIn(BlockPos pos) {
        if (stoodIn.size() < MOST_STOOD_IN) {
            stoodIn.add(pos.asLong());
        }
    }

    // ------------------------------------------------------------------ looking

    private void look(ServerLevel level) {
        if (found.size() >= mostAtOnce()) {
            return;
        }
        if (!passing) {
            if (!passAgain && level.getGameTime() < nextLook) {
                found.addAll(stoodIn);
                stoodIn.clear();
                return;
            }
            unasked = lookedOnce && !passAgain;
            passing = true;
            passAgain = false;
            passTicks = 0;
            passBegan = level.getGameTime();
            tile = 0;
            unheardOf.clear();
            workedUnheardOf = false;
            refused.forgetOld(level.getGameTime());
            leaning.clear();
            stoodIn.clear();
            passBegins(level);
        }
        passTicks++;
        BoundingBox box = box();
        int chunksX = SectionPos.blockToSectionCoord(box.maxX()) - SectionPos.blockToSectionCoord(box.minX()) + 1;
        int chunksZ = SectionPos.blockToSectionCoord(box.maxZ()) - SectionPos.blockToSectionCoord(box.minZ()) + 1;
        int tiles = chunksX * chunksZ * box.getYSpan();
        int budget = ServerConfig.valueOr(ServerConfig.AREA_POSITIONS_PER_TICK, 1024);
        while (tile < tiles && budget > 0 && found.size() < mostAtOnce()) {
            int layer = tile / (chunksX * chunksZ);
            int chunk = tile % (chunksX * chunksZ);
            int y = topDown() ? box.maxY() - layer : box.minY() + layer;
            budget -= lookThrough(level, box, SectionPos.blockToSectionCoord(box.minX()) + chunk % chunksX,
                    SectionPos.blockToSectionCoord(box.minZ()) + chunk / chunksX, y);
            tile++;
        }
        if (tile < tiles) {
            return;
        }
        if (budget > 0 && found.isEmpty() && lookFurther(level, budget)) {
            return;
        }
        if (tile >= tiles && budget > 0) {
            passing = false;
            lookedOnce = true;
            lookAgainIn(level, workedUnheardOf ? soon() : unasked ? 2 * betweenPasses() : betweenPasses());
        }
    }

    /**
     * The next pass nobody asks for comes this many ticks after the last one began, and no later than the config says: what a
     * long one has gone past meanwhile need not wait as long again. A rest it has in any case.
     */
    private void lookAgainIn(ServerLevel level, int ticks) {
        int most = mostBetweenPasses();
        lookAgainAfter = ticks >= most ? 0 : ticks;
        nextLook = Math.max(passBegan + betweenPasses(), level.getGameTime() + Math.min(soon(), most));
    }

    /** As soon as it may look again: a large area takes more ticks to go through, and then it rests for more of them. */
    private int soon() {
        return Math.max(SOON, 3 * passTicks);
    }

    /** One layer of the box inside one chunk; what it cost, in positions. */
    private int lookThrough(ServerLevel level, BoundingBox box, int chunkX, int chunkZ, int y) {
        if (level.isOutsideBuildHeight(y)) {
            return 1;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null || refused.isWhole(ChunkPos.asLong(chunkX, chunkZ))) {
            return 1;
        }
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        if (!section.maybeHas(this::wanted)) {
            return A_SECTION;
        }
        int fromX = Math.max(box.minX(), SectionPos.sectionToBlockCoord(chunkX));
        int toX = Math.min(box.maxX(), SectionPos.sectionToBlockCoord(chunkX, 15));
        int fromZ = Math.max(box.minZ(), SectionPos.sectionToBlockCoord(chunkZ));
        int toZ = Math.min(box.maxZ(), SectionPos.sectionToBlockCoord(chunkZ, 15));
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int z = fromZ; z <= toZ; z++) {
            for (int x = fromX; x <= toX; x++) {
                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                if (!wanted(state) || at.set(x, y, z).equals(worldPosition) || refused.has(level.getGameTime(), at.asLong())
                        || !LiveChunks.isThereAround(level, at)) {
                    continue;
                }
                BlockPos target = target(level, at.immutable(), state);
                if (target != null && found.add(target.asLong()) && unasked) {
                    unheardOf.add(target.asLong());
                }
            }
        }
        return A_SECTION + (toX - fromX + 1) * (toZ - fromZ + 1);
    }

    /** Whether there is work at the place is asked on the machine's own tick. */
    @Override
    public final void noticed(BlockPos pos, @Nullable BlockState state) {
        if (!leaning.isEmpty()) {
            for (Direction side : Direction.values()) {
                long beside = BlockPos.offset(pos.asLong(), side);
                // With so many of them some were not written down.
                if (leaning.size() >= MOST_NOTED ? watch.covers(pos.relative(side)) : leaning.remove(beside)) {
                    note(beside);
                }
            }
        }
        if (state != null && watch.covers(pos)) {
            changed(pos, state);
        }
        if (watch.covers(pos) && !pos.equals(worldPosition) && (state == null || wanted(state))) {
            note(pos.asLong());
        }
    }

    private void note(long pos) {
        if (found.size() >= MOST_NOTED) {
            passAgain = true;
        } else {
            found.add(pos);
        }
        if (job.isEmpty()) {
            wake();
        }
    }

    private void watch(ServerLevel level) {
        boolean first = !watch.isOn();
        if (watch.over(level, box(), hearsAround()) && !first) {
            startOver();
        }
    }

    /** Not on its first tick only: one that redstone holds comes to none, and what changes meanwhile would go past it. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            watch.over(server, box(), hearsAround());
        }
    }

    /** Fires for a chunk that unloads as well, and it watches again as that one loads. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        watch.stop();
    }

    @Override
    protected void startOver() {
        found.clear();
        leaning.clear();
        stoodIn.clear();
        job.clear();
        batch = 0;
        progress = 0;
        passing = false;
        passAgain = true;
        unheardOf.clear();
        lookedOnce = false;
        refused.clear();
    }

    /** What it turned down may be of use now, for another reason than the world: another block to set, an empty tank. */
    protected final void lookAgain() {
        passAgain = true;
    }

    // ------------------------------------------------------------------ for its window and the tests

    /** Ticks it waits from one pass to the next while nothing it is told of calls for one. */
    public int betweenPasses() {
        int most = mostBetweenPasses();
        return lookAgainAfter == 0 ? most : Math.min(lookAgainAfter, most);
    }

    private static int mostBetweenPasses() {
        return ServerConfig.valueOr(ServerConfig.AREA_LOOK_AGAIN_TICKS, 600);
    }

    /** In how many ticks the last pass looked at blocks. */
    public int ticksOfAPass() {
        return passTicks;
    }

    /** How many positions the operation under way started with; nought between two of them. */
    public int batch() {
        return job.isEmpty() ? 0 : batch;
    }

    @Override
    public double progressFraction() {
        return shareDone(progress);
    }

    // ------------------------------------------------------------------ persistence

    /** Whether a save is of a machine that stood somewhere else: another mod carried it here with all that is in it. */
    protected final boolean wasElsewhere(CompoundTag tag) {
        return tag.contains(KEY_JOB_AT) && tag.getLong(KEY_JOB_AT) != worldPosition.asLong();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLongArray(KEY_JOB, job.toLongArray());
        tag.putLong(KEY_JOB_AT, worldPosition.asLong());
        tag.putInt(KEY_BATCH, batch);
        tag.putInt(KEY_PROGRESS, progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        job.clear();
        job.addElements(0, tag.getLongArray(KEY_JOB));
        batch = SavedCount.of(tag, KEY_BATCH);
        progress = SavedCount.of(tag, KEY_PROGRESS);
        if (wasElsewhere(tag)) {
            job.clear();
            batch = 0;
            progress = 0;
        }
    }
}
