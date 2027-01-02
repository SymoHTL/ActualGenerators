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

import java.util.Collection;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * An {@link AreaMachineBlockEntity} that looks for blocks to work on.
 *
 * <p><b>It looks a slice a tick and then sleeps.</b> A pass goes through the box layer by layer
 * and chunk by chunk, at most {@code positionsPerTick} positions a tick, skips a section whose
 * palette holds nothing it wants without looking at one block of it, and stops as soon as it has
 * found a batch. What the Filter in it turns down is no find. After a pass that found nothing it does not look again until the game says that
 * something in the box changed ({@link AreaWatch}), or {@code lookAgainTicks} later for what the
 * game tells nobody. Where such a pass does find work, more of it is on its way: the next one comes
 * after {@value #SOON} ticks, or at once where looking is the small part of it ({@link #isRich}), and each that
 * finds none doubles the wait again.
 *
 * <p>Cost: a tick of looking reads at most 1,024 positions, so the largest box (33 a side, 35,937
 * positions) takes 36 ticks when every section of it might hold something and one or two when none
 * does. A machine asleep costs one comparison every {@code idleRecheckTicks}. Between two passes nobody
 * asked for it rests three times as long as the looking of the pass takes, or {@code lookAgainTicks} where those are fewer;
 * only one that got a place to work for every {@value #POSITIONS_A_PLACE} positions does not rest, and those after it rest a
 * little longer each ({@link #shortRest}).
 *
 * <p>An operation is a batch of positions. They are picked when it starts, worked all at once when its time is
 * up and paid for, and what turned out to be gone by then is left out. One that finds no room for
 * what it yields hands over what it has and goes on, and once nobody takes that either it waits asleep for the
 * next free slot.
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
    /** To read so many positions costs next to nothing beside taking one block and setting another in its place. */
    private static final int POSITIONS_A_PLACE = 64;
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
        MORE,
        /** Not in this operation: it is the first of the next one. */
        LATER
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
    @NotSaved("counted anew for every position")
    private int stillToCome;
    /** How many the operation started with, or what {@link #leaveOfBatch} left of them: what a tick of it costs. */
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
    /** What the pass cost, in positions, with no tick counted for more than it may read: a layer of a chunk is read whole, and may be more than that. */
    @NotSaved("a pass starts over after a load")
    private int passTook;
    /** Ticks the pass went on with looking once it was through with the blocks of the area: {@link #lookFurther}. */
    @NotSaved("a pass starts over after a load")
    private int passFurther;
    /**
     * How many times as long as it took a pass is rested from where that is less than usual: once behind a rich one, and each pass
     * that is not rich doubles it. The next crop of a small field may be a tick late, and a rest of {@value #SOON} ticks for that left
     * it ripe for half of the time. Nought until the first rich pass.
     */
    @NotSaved("a pass starts over after a load")
    private int shortRest;
    /** What the pass cost, in positions. */
    @NotSaved("a pass starts over after a load")
    private int passRead;
    /** Whether the pass came by time alone: what it finds, nobody told of. */
    @NotSaved("a pass starts over after a load")
    private boolean unasked;
    /** Found by the last pass and not worked yet. */
    @NotSaved("found again by the first pass after a load")
    private final LongOpenHashSet passFound = new LongOpenHashSet();
    /** How many of those it has worked. */
    @NotSaved("found again by the first pass after a load")
    private int passGave;
    /** Ticks until the last look that found nothing goes on, or the next one begins. */
    @NotSaved("the first pass after a load starts at once")
    private int looksIn;
    /**
     * Until when its last work counts as going on while it finds no more: the next crop is a tick or two away, or under a layer that
     * holds none. As long as a reason is held and as the pass had looked by then, and through the next pass behind a rich one.
     */
    @NotSaved("nothing has been worked yet after a load")
    private long workedUntil;
    /** Whether it stands still right behind work, and says neither why nor "Idle". */
    @NotSaved("nothing has been worked yet after a load")
    private boolean goesOn;
    @NotSaved("a claim is asked again after a load")
    private final RefusedPlaces refused = new RefusedPlaces();
    /** Whether the last pass, or the one under way, found something that its Filter turns down: the reason where it finds nothing else. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean turnedDown;
    /** The same of the pass under way alone. */
    @NotSaved("for the reason a pass gives when it is through")
    private boolean turnedDownNow;
    @NotSaved("told to AreaWatch again as it loads")
    private final AreaWatch.Watch watch = new AreaWatch.Watch(this);

    protected SearchingMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, LongSupplier capacity,
                                          IntSupplier transferRate, SideConfig sides, int outputSlots, boolean hasTank) {
        super(type, pos, state, capacity, transferRate, sides, outputSlots, hasTank);
    }

    // ------------------------------------------------------------------ what each machine says

    /** Ticks the operation under way takes at base speed. */
    public abstract int baseTicks();

    /** Whether a block might be of use, by its state alone: asked of a section's whole palette at once. */
    protected abstract boolean wanted(BlockState state);

    /**
     * Whether its Filter lets it have a block that is {@link #wanted}, where the block alone says so: each kind is asked about once
     * ({@link WorldFilter}). What it turns down is never picked, so nothing is paid for it and no claim is asked.
     */
    protected boolean lets(BlockState state) {
        return true;
    }

    /** Something in the area would be work, and its Filter says no. */
    protected final void turnDown() {
        turnedDown = true;
        turnedDownNow = true;
    }

    /** Whether there is work in its area but for the Filter in it. */
    protected final boolean hasTurnedDown() {
        return turnedDown;
    }

    /** Whether a pass has to see this block to know whether there is any, though it does nothing with it. */
    protected boolean tells(BlockState state) {
        return false;
    }

    /** A pass came by a block of which {@link #tells} said yes. */
    protected void seen(ServerLevel level, BlockState state) {
    }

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

    /**
     * What an operation left over comes first, and the next one begins in the same tick: with five machines at work a tick has no room
     * for a whole batch, and the few places that were left took a tick by themselves. Paid for is one operation a tick at most.
     */
    @Override
    protected boolean tickWork(ServerLevel level, BlockPos pos, BlockState state) {
        looksIn = Integer.MAX_VALUE;
        goesOn = false;
        watch(level);
        boolean did = false;
        if (!job.isEmpty() && progress >= WHOLE_OPERATION) {
            did = finish(level);
            if (!job.isEmpty() || isRemoved()) {
                return did || stop(Halt.NO_ROOM);
            }
        }
        if (job.isEmpty()) {
            progress = 0;
            Halt whyNot = whyNotStart();
            if (whyNot != Halt.NONE) {
                return did || stop(whyNot);
            }
            look(level);
            if (!start(level)) {
                return did || stop(whyIdle(level.getGameTime()));
            }
        }
        if (!pay(currentEnergyPerTick(batch))) {
            return did;
        }
        progress += tickOf(baseTicks());
        changedWithin();
        if (progress >= WHOLE_OPERATION) {
            // The whole batch in this one tick: a batch operation does all of its places at a time.
            finish(level);
        }
        return true;
    }

    /** In the middle of a pass it goes on with it the next tick, and it does not sleep past the beginning of the next one. */
    @Override
    protected int idleTicks() {
        return Math.min(looksIn, super.idleTicks());
    }

    /** Why it finds no work, and when it looks up again: in the middle of a pass at once, else for the next one or when its last work is over. */
    private Halt whyIdle(long now) {
        boolean midPass = passing || passAgain;
        goesOn = now < workedUntil || passing && passGave > 0;
        looksIn = midPass ? 0 : (int) Math.clamp((goesOn ? Math.min(nextLook, workedUntil) : nextLook) - now - 1, 0, Integer.MAX_VALUE);
        if (!lookedOnce && !goesOn) {
            return Halt.LOOKING;
        }
        return !refused.isEmpty() ? Halt.CLAIMED : goesOn ? Halt.NONE : nothingToDo();
    }

    /** Also where a claim keeps it from a part of its area: the reason says that, and what it may work it does. */
    @Override
    public boolean seemsAtWork() {
        return super.seemsAtWork() || goesOn && halt() != Halt.REDSTONE;
    }

    /**
     * The operation's work, and what it gave handed over at its end. Where the slots had no room for all of it and
     * somebody took what was in them, the rest goes on in this same tick: a field of more kinds than slots cost it a
     * tick without work every time, and it showed as idle for that moment. Each round leaves less of the job or
     * of its batch, and {@link #hasWorkLeft} ends them all where the world changes. False when nothing was done and
     * what is left waits for room.
     */
    private boolean finish(ServerLevel level) {
        boolean did = false;
        boolean again;
        do {
            int before = job.size();
            Outcome end = workThrough(level);
            boolean gave = !made.isEmpty() || !madeFluid.isEmpty();
            handOver();
            did |= gave || end != Outcome.NO_ROOM || job.size() < before;
            again = gave && end == Outcome.NO_ROOM && !job.isEmpty() && !isRemoved();
        } while (again);
        return did;
    }

    /** {@code DONE} when the operation is through, {@code MORE} when the tick is, {@code NO_ROOM} when what is left waits for room. */
    private Outcome workThrough(ServerLevel level) {
        int done = 0;
        boolean waits = false;
        while (done < job.size()) {
            if (!hasWorkLeft(level)) {
                job.removeElements(0, done);
                setChanged();
                return Outcome.MORE;
            }
            BlockPos at = BlockPos.of(job.getLong(done));
            BlockState state = level.getBlockState(at);
            stillToCome = job.size() - done - 1;
            Outcome outcome = LiveChunks.isThereAround(level, at) && (!wanted(state) || lets(state)) ? work(level, at, state)
                    : Outcome.GONE;
            if (outcome == Outcome.NO_ROOM) {
                waits = true;
                break;
            }
            if (outcome == Outcome.MORE) {
                job.removeElements(0, done);
                setChanged();
                return Outcome.MORE;
            }
            if (outcome == Outcome.LATER) {
                again(at);
                done++;
                continue;
            }
            if (outcome == Outcome.REFUSED) {
                refused.add(level.getGameTime(), at);
            }
            if (outcome == Outcome.DONE) {
                workedUntil = level.getGameTime() + HALT_HOLD_TICKS + ticksOfAPass();
            }
            if (passFound.remove(at.asLong()) && outcome == Outcome.DONE) {
                passGave++;
                if (!passing && (unasked || isRich())) {
                    lookAgainIn(level, soon());
                }
            }
            done++;
        }
        job.removeElements(0, done);
        setChanged();
        if (waits) {
            return Outcome.NO_ROOM;
        }
        progress = 0;
        batch = 0;
        operationOver(level);
        return Outcome.DONE;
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
            if (!wanted(state)) {
                continue;
            }
            if (!lets(state)) {
                turnDown();
                continue;
            }
            BlockPos target = target(level, at, state);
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

    /** How many positions of the operation come after the one at work: they are paid for as it is. */
    protected final int stillToCome() {
        return stillToCome;
    }

    /**
     * These went along with the position at work, so as many of those still to come are done with: they themselves where they are
     * among them, and the last ones of the operation for the others, which the next one begins with.
     *
     * @param others no more than {@link #stillToCome}
     */
    protected final void tookAlong(Collection<BlockPos> others) {
        int next = job.size() - stillToCome;
        int instead = 0;
        for (BlockPos other : others) {
            int at = job.lastIndexOf(other.asLong());
            if (at >= next) {
                job.removeLong(at);
            } else {
                instead++;
            }
            if (passFound.remove(other.asLong())) {
                passGave++;
            }
        }
        for (; instead > 0 && job.size() > next; instead--) {
            again(BlockPos.of(job.removeLong(job.size() - 1)));
        }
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
            shortRest = isRich() ? 1 : Math.min(2 * shortRest, SOON);
            passing = true;
            passAgain = false;
            passFurther = 0;
            passRead = 0;
            passTook = 0;
            passBegan = level.getGameTime();
            tile = 0;
            passFound.clear();
            passGave = 0;
            refused.forgetOld(level.getGameTime());
            leaning.clear();
            stoodIn.clear();
            turnedDownNow = false;
            passBegins(level);
        }
        BoundingBox box = box();
        int chunksX = SectionPos.blockToSectionCoord(box.maxX()) - SectionPos.blockToSectionCoord(box.minX()) + 1;
        int chunksZ = SectionPos.blockToSectionCoord(box.maxZ()) - SectionPos.blockToSectionCoord(box.minZ()) + 1;
        int tiles = chunksX * chunksZ * box.getYSpan();
        int most = positionsATick();
        int budget = most;
        while (tile < tiles && budget > 0 && found.size() < mostAtOnce()) {
            int layer = tile / (chunksX * chunksZ);
            int chunk = tile % (chunksX * chunksZ);
            int y = topDown() ? box.maxY() - layer : box.minY() + layer;
            budget -= lookThrough(level, box, SectionPos.blockToSectionCoord(box.minX()) + chunk % chunksX,
                    SectionPos.blockToSectionCoord(box.minZ()) + chunk / chunksX, y);
            tile++;
        }
        passRead += most - budget;
        passTook += Math.min(most, most - budget);
        if (tile < tiles) {
            return;
        }
        if (budget > 0 && found.isEmpty() && lookFurther(level, budget)) {
            passFurther++;
            return;
        }
        if (tile >= tiles && budget > 0) {
            passing = false;
            lookedOnce = true;
            turnedDown = turnedDownNow;
            if (isRich()) {
                workedUntil = Math.max(workedUntil, level.getGameTime() + ticksOfAPass() + 1);
            }
            lookAgainIn(level, isRich() || unasked && passGave > 0 ? soon() : unasked ? Math.max(soon(), 2 * betweenPasses()) : betweenPasses());
        }
    }

    /**
     * The next pass nobody asks for comes this many ticks after the last one began, and no later than the config says: what a
     * long one has gone past meanwhile need not wait as long again. A rest it has as well, but after a rich one.
     */
    private void lookAgainIn(ServerLevel level, int ticks) {
        int most = mostBetweenPasses();
        lookAgainAfter = ticks >= most ? 0 : ticks;
        nextLook = Math.max(passBegan + betweenPasses(), level.getGameTime() + Math.min(soon(), most));
    }

    /** As soon as it may look again: a large area takes more ticks to go through, and then it rests for more of them. */
    private int soon() {
        int ticks = ticksOfAPass();
        int usual = Math.max(SOON, 3 * ticks);
        return isRich() ? 1 : shortRest > 0 ? Math.min(usual, shortRest * ticks) : usual;
    }

    /**
     * Whether the last pass gave so much work that the looking hardly counts beside it: in a field that grows this fast more is ripe
     * by the next tick.
     */
    private boolean isRich() {
        return passGave > 0 && (long) passGave * POSITIONS_A_PLACE >= passRead;
    }

    /** Whether a pass reads a section for this block: of what its Filter turns down the first one says all there is to say. */
    private boolean isWorthReading(BlockState state) {
        return wanted(state) ? !turnedDownNow || lets(state) : tells(state);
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
        if (!section.maybeHas(this::isWorthReading)) {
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
                if (!isWorthReading(state) || at.set(x, y, z).equals(worldPosition) || refused.has(level.getGameTime(), at.asLong())
                        || !LiveChunks.isThereAround(level, at)) {
                    continue;
                }
                if (!wanted(state)) {
                    seen(level, state);
                    continue;
                }
                if (!lets(state)) {
                    turnDown();
                    continue;
                }
                BlockPos target = target(level, at.immutable(), state);
                if (target != null && found.add(target.asLong())) {
                    passFound.add(target.asLong());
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
            if (state != null && !lets(state)) {
                turnDown();
            } else {
                note(pos.asLong());
            }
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
        passFound.clear();
        lookedOnce = false;
        goesOn = false;
        workedUntil = 0;
        refused.clear();
        turnedDown = false;
        turnedDownNow = false;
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

    /**
     * How many ticks the looking of the last pass takes by itself, whatever work held it up: a lake drained in one pass of 600 ticks is
     * looked through in 18, and the Pump at the dry lake said "Working" for as long as the draining had taken (2027-01-01).
     */
    public int ticksOfAPass() {
        return Math.ceilDiv(passTook, positionsATick()) + passFurther;
    }

    private static int positionsATick() {
        return Math.max(1, ServerConfig.valueOr(ServerConfig.AREA_POSITIONS_PER_TICK, 1024));
    }

    /** An operation that is paid for got only a part of it done: the rest waits, and is not paid for again. */
    protected final void leaveOfBatch(int rest) {
        batch = rest;
    }

    /** How many positions the operation under way started with, or what {@link #leaveOfBatch} left of them; nought between two of them. */
    public int batch() {
        return job.isEmpty() ? 0 : batch;
    }

    @Override
    public double progressFraction() {
        return shareShown(progress);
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
