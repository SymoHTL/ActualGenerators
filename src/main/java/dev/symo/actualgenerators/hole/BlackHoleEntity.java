package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AreaWatch;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.network.EatenBlocksPayload;
import dev.symo.actualgenerators.network.HoleEventPayload;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModSounds;
import dev.symo.actualgenerators.world.RefusedPlaces;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongLists;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A black hole that nothing holds. It eats the blocks around it one shell after the other out to its reach, in the name of whoever made it,
 * and then it stays: it swallows what gets near it and pulls at what is not. It is gone when it ate faster than it can swallow
 * ({@link HoleMass}), or when it has become too small. What it eats is gone with everything in it, which nothing else in this mod may do.
 *
 * <p>It stays where it began: nothing pushes, hurts, rides or teleports it.
 *
 * <p>Cost. While it grows: each place of the ball once, 5,575 of them over 360 ticks and some 40 in the busiest tick. Then no place at all:
 * {@link AreaWatch} tells it of a block that gets into its reach, and after a load it looks at every shell once more, one in 40 ticks.
 * Every tick, as long as it is there: one look for what there is within {@code pullRange} blocks, and a few numbers for each of them.
 */
public class BlackHoleEntity extends Entity implements Hole, AreaWatch.Watcher {
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(BlackHoleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> REACH = SynchedEntityData.defineId(BlackHoleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CAUGHT = SynchedEntityData.defineId(BlackHoleEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String KEY_MASS = "Mass";
    private static final String KEY_REACH = "Reach";
    private static final String KEY_TICKS = "Ticks";
    private static final String KEY_OWNER = "Owner";
    private static final String KEY_BEGUN = "Begun";
    private static final String KEY_BROKE_OUT = "BrokeOut";
    private static final String KEY_CATCHING = "Catching";

    /** How far from its middle the box goes that is gone at once when it is born, in blocks. */
    public static final int BORN_BOX = 2;
    /** How near to its middle something has to get to be eaten, in blocks. */
    private static final double TOUCHES = 1.2;
    /** Places a tick it eats again that something got into after it had eaten them. */
    private static final int AGAIN_AT_ONCE = 32;
    /** So often the players near it are told its size while it changes, in ticks. */
    private static final int TOLD_EVERY = 5;
    private static final int FORGETS_EVERY = 20;
    /** Blocks a tick that are seen flying into it. */
    private static final int SEEN_EATEN = 3;
    /** Nothing in the way of what is set: no neighbor hears of it, and no water flows in again. */
    static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private HoleMass mass = HoleMass.born();
    private @Nullable UUID owner;
    private BlockPos middle = BlockPos.ZERO;
    /** It has eaten the box it begins with. */
    private boolean begun;
    /** It comes out of a cell, and begins with that. */
    private boolean brokeOut;
    /** The cell that is closing around it just now: it holds still meanwhile. */
    private @Nullable Catching catching;
    /** The outermost shell it has eaten all of. */
    private int reach = BORN_BOX;
    /** Ticks spent in the shell after that one. */
    private int ticks;

    /** The shell it is at, and its places; none until its turn comes. */
    @NotSaved("listed again from the shell and the ticks in it")
    private int listed;
    @NotSaved("listed again from the shell and the ticks in it")
    private LongList places = LongLists.EMPTY_LIST;
    /** The next shell to be looked at once more after a load. */
    @NotSaved("every load looks at every shell again")
    private int again = 1;
    @NotSaved("every load looks at every shell again")
    private int ticksAgain;
    @NotSaved("found again by the look over every shell after a load")
    private final LongLinkedOpenHashSet changed = new LongLinkedOpenHashSet();
    @NotSaved("every load asks about everything once more")
    private final RefusedPlaces refused = new RefusedPlaces();
    @NotSaved("told what to watch by the first tick")
    private final AreaWatch.Watch watch = new AreaWatch.Watch(this);
    @NotSaved("a picture: what this tick ate")
    private final List<EatenBlocksPayload.Eaten> seen = new ArrayList<>();
    /** The ball as it is seen: it grows and shrinks towards what its size makes it. */
    @NotSaved("glides there again")
    private double radius;
    @NotSaved("glides there again")
    private double radiusBefore;

    public BlackHoleEntity(EntityType<? extends BlackHoleEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public BlackHoleEntity(ServerLevel level, BlockPos middle, HoleMass mass, @Nullable UUID owner) {
        this(ModEntities.BLACK_HOLE.get(), level);
        this.mass = mass;
        this.owner = owner;
        this.middle = middle.immutable();
        moveTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0, 0);
        tell();
    }

    // ------------------------------------------------------------------ what it is

    @Override
    public Vec3 middle() {
        return position().add(0, 0.5, 0);
    }

    @Override
    public HoleMass mass() {
        return mass;
    }

    @Override
    public boolean isLoose() {
        return true;
    }

    @Override
    public double radius(float partialTick) {
        return Mth.lerp(partialTick, radiusBefore, radius);
    }

    /** How many blocks from its middle it eats by now. */
    public int reach() {
        return level().isClientSide ? entityData.get(REACH) : reach;
    }

    public @Nullable UUID owner() {
        return owner;
    }

    private static int furthest() {
        return ServerConfig.valueOr(ServerConfig.HOLE_REACH, 11);
    }

    @Override
    public void sizeChanged() {
        tell();
    }

    private void tell() {
        // In steps of a fiftieth: what it loses by itself is no packet.
        entityData.set(SIZE, Math.round(mass.size() * 50) / 50.0F);
        entityData.set(REACH, reach);
        entityData.set(CAUGHT, catching != null);
    }

    // ------------------------------------------------------------------ a cell around it

    public boolean isBeingCaught() {
        return entityData.get(CAUGHT);
    }

    /** A Containment Cell closes around it, in this one's name and with its front that way. Whoever calls has asked whether it may. */
    public void caughtBy(UUID by, Direction front, ItemStack cell) {
        catching = new Catching(by, front, cell);
        tell();
        level().playSound(null, blockPosition(), ModSounds.CELL_BUILDS.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** It comes out of a cell: the next tick begins with what held it. */
    void breaksOut() {
        brokeOut = true;
    }

    private void closeIn(ServerLevel level, Catching closing) {
        if (!LiveChunks.isThereBetween(level, CellShape.min(middle), middle.offset(CellShape.HALF, CellShape.HALF, CellShape.HALF))) {
            return;
        }
        switch (closing.goOn(level, middle)) {
            case GOES_ON -> {
            }
            case REFUSED -> {
                catching = null;
                tell();
                closing.giveBack(level, middle);
            }
            case DONE -> {
                if (level.getBlockEntity(CellShape.controller(middle, closing.front())) instanceof ContainmentCellBlockEntity cell) {
                    cell.takeIn(mass, closing.by(), closing.cell());
                    discard();
                }
            }
        }
    }

    /**
     * The blocks and whoever is about are saved at moments of their own: after a server was killed a hole that had been caught can be back
     * as well. The cell has it.
     */
    private boolean isInACell(ServerLevel level) {
        for (Hole other : BlackHoles.in(level)) {
            if (!other.isLoose() && other.middle().distanceToSqr(middle()) < 1) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SIZE, 30.0F);
        builder.define(REACH, BORN_BOX);
        builder.define(CAUGHT, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> which) {
        super.onSyncedDataUpdated(which);
        if (level().isClientSide) {
            mass.resize(entityData.get(SIZE));
        }
    }

    // ------------------------------------------------------------------ one tick

    @Override
    public void tick() {
        radiusBefore = radius;
        radius += (mass.radius() - radius) * 0.1;
        pull();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (!BlackHoles.in(level).contains(this)) {
            // Its chunk was away and stayed in memory: nobody says that it is back, and nobody told it of what changed meanwhile.
            BlackHoles.isThere(level, this);
            again = 1;
            ticksAgain = 0;
        }
        if (isInACell(level)) {
            discard();
            return;
        }
        if (!begun) {
            burst(brokeOut ? HoleEventPayload.Kind.BROKE_OUT : HoleEventPayload.Kind.BORN, 0);
        }
        stayPut();
        mass.fade(1);
        if (catching != null) {
            closeIn(level, catching);
            return;
        }
        long now = level.getGameTime();
        if ((now + getId()) % WorkSound.BEAT_TICKS == 0) {
            Vec3 from = middle();
            level.playSound(null, from.x, from.y, from.z, ModSounds.HOLE_HUM.get(), SoundSource.BLOCKS, 1.0F,
                    ContainmentCellBlockEntity.humPitch(mass.size()));
        }
        HoleGrip.Meal meal = HoleGrip.eatWhatTouches(level, this, middle(), TOUCHES);
        mass.eat(eatShell(level) + meal.fell());
        mass.throwIn(eatAgain(level, now) + meal.thrown());
        mass.swallow();
        showEaten();
        if ((now + getId()) % FORGETS_EVERY == 0) {
            refused.forgetOld(now);
        }
        if ((now + getId()) % TOLD_EVERY == 0) {
            tell();
        }
        if (mass.ateTooFast()) {
            end(HoleEventPayload.Kind.FELL_IN);
        } else if (mass.isTooSmall()) {
            end(HoleEventPayload.Kind.FADED);
        }
    }

    /** A mod that carries things about sets the place of one without asking it. */
    private void stayPut() {
        if (!middle.equals(BlockPos.containing(middle()))) {
            moveTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0, 0);
        }
    }

    private void end(HoleEventPayload.Kind how) {
        BlackHoles.ended((ServerLevel) level(), middle(), how);
        discard();
    }

    // ------------------------------------------------------------------ blocks

    /**
     * It breaks loose: everything in its first box and its first shells is gone at once. None of that counts as eaten: it is what the
     * hole was made of, or what held it.
     */
    public void burst(HoleEventPayload.Kind how, double near) {
        ServerLevel level = (ServerLevel) level();
        begun = true;
        if (how == HoleEventPayload.Kind.BROKE_OUT) {
            reach = Math.min(furthest(), ServerConfig.valueOr(ServerConfig.HOLE_REACH_BROKEN_OUT, 3));
        }
        HoleEventPayload.tell(level, middle(), how, near);
        if (how == HoleEventPayload.Kind.BROKE_OUT) {
            CellShape.takeDown(level, middle);
        }
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-BORN_BOX, -BORN_BOX, -BORN_BOX), middle.offset(BORN_BOX, BORN_BOX, BORN_BOX))) {
            eat(level, pos.immutable(), true);
        }
        for (int shell = BORN_BOX + 1; shell <= reach; shell++) {
            for (long place : Shell.list(middle, shell)) {
                eat(level, BlockPos.of(place), true);
            }
        }
        seen.clear();
        tell();
    }

    /** This tick's share of the shell it is at: the next one out, or after a load each one once more. */
    private int eatShell(ServerLevel level) {
        boolean grows = reach < furthest();
        int shell = grows ? reach + 1 : again;
        if (shell > furthest()) {
            return 0;
        }
        watch.over(level, BoundingBox.fromCorners(middle, middle).inflatedBy(Math.max(shell, reach)));
        // One further: a block that goes tells those around it.
        if (!LiveChunks.isThereBetween(level, middle.offset(-shell - 1, 0, -shell - 1), middle.offset(shell + 1, 0, shell + 1))) {
            return 0;
        }
        if (listed != shell) {
            places = Shell.list(middle, shell);
            listed = shell;
        }
        int all = ServerConfig.valueOr(ServerConfig.HOLE_TICKS_PER_BLOCK, 40);
        int done = Math.min(grows ? ticks : ticksAgain, all - 1);
        int eaten = 0;
        for (int at = share(done, all); at < share(done + 1, all); at++) {
            eaten += eat(level, BlockPos.of(places.getLong(at)), true) ? 1 : 0;
        }
        boolean through = done + 1 >= all;
        if (grows) {
            ticks = through ? 0 : done + 1;
            reach += through ? 1 : 0;
        } else {
            ticksAgain = through ? 0 : done + 1;
            again += through ? 1 : 0;
        }
        if (through) {
            listed = 0;
            places = LongLists.EMPTY_LIST;
            entityData.set(REACH, reach);
        }
        return eaten;
    }

    /** Where in the list the share of a tick begins. */
    private int share(int tick, int all) {
        return (int) ((long) places.size() * tick / all);
    }

    /** What got into its reach after it had been eaten empty. */
    private int eatAgain(ServerLevel level, long now) {
        int eaten = 0;
        LongList later = new LongArrayList();
        for (int looked = 0; looked < AGAIN_AT_ONCE && !changed.isEmpty(); looked++) {
            long place = changed.removeFirstLong();
            BlockPos pos = BlockPos.of(place);
            if (!LiveChunks.isThereAround(level, pos)) {
                later.add(place);
            } else if (!refused.has(now, place)) {
                eaten += eat(level, pos, false) ? 1 : 0;
            }
        }
        changed.addAll(later);
        return eaten;
    }

    @Override
    public void noticed(BlockPos pos, @Nullable BlockState state) {
        // One further than it got: what runs into the shell it is just eating is there for good otherwise.
        if (state != null && !state.isAir() && !HoleGrip.isEating() && Shell.of(middle, pos) <= Math.min(reach + 1, furthest())) {
            changed.add(pos.asLong());
        }
    }

    /**
     * One block, with everything in it. What a hole leaves alone stays ({@link HoleFare}), and so does what the one it eats for may not break.
     *
     * @param first it gets there for the first time. A liquid that ran in later is taken away without a word: told of it, what it came
     *              from would run in again, forever.
     * @return whether that counts as something eaten; a liquid that only runs there is not
     */
    private boolean eat(ServerLevel level, BlockPos pos, boolean first) {
        BlockState state = level.getBlockState(pos);
        // One that changed before its turn came was asked about then.
        if (state.isAir() || HoleFare.isSpared(level, pos, state) || refused.hasPlace(level.getGameTime(), pos.asLong())) {
            return false;
        }
        FakePlayer standIn = BlackHoles.standIn(level, owner);
        AsPlayer.Break asked = AsPlayer.breaking(level, standIn, GameType.SURVIVAL, pos, state);
        if (asked != AsPlayer.Break.MINE) {
            if (asked == AsPlayer.Break.REFUSED) {
                refused.add(level.getGameTime(), pos);
            }
            return false;
        }
        boolean liquid = state.getBlock() instanceof LiquidBlock;
        HoleGrip.eat(level, pos, liquid && !first ? QUIETLY : Block.UPDATE_ALL);
        if (seen.size() < SEEN_EATEN && !liquid && random.nextInt(4) == 0) {
            seen.add(new EatenBlocksPayload.Eaten(pos, state));
        }
        return !liquid || first && state.getFluidState().isSource();
    }

    private void showEaten() {
        if (!seen.isEmpty()) {
            PacketDistributor.sendToPlayersTrackingEntity(this, new EatenBlocksPayload(getId(), List.copyOf(seen)));
            seen.clear();
        }
    }

    // ------------------------------------------------------------------ things, mobs and players

    /** Everything within its range, the harder the nearer it is: half as far as it pulls, it is a quarter of what it is right beside it. */
    private void pull() {
        double range = ServerConfig.valueOr(ServerConfig.HOLE_PULL_RANGE, 24);
        double pull = ServerConfig.valueOr(ServerConfig.HOLE_PULL, 0.15);
        if (range > 0 && pull > 0 && !isBeingCaught()) {
            HoleGrip.pull(level(), this, middle(), AABB.ofSize(middle(), 2 * range, 2 * range, 2 * range), far -> {
                double share = Math.max(0, 1 - far / range);
                return pull * share * share;
            });
        }
    }

    // ------------------------------------------------------------------ in the world

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        middle = BlockPos.containing(middle());
        radius = mass.radius();
        radiusBefore = radius;
        BlackHoles.isThere(level(), this);
    }

    @Override
    public void onRemovedFromLevel() {
        letGo();
        super.onRemovedFromLevel();
    }

    /** One that is taken away while its chunk is not there leaves no level. */
    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        letGo();
    }

    private void letGo() {
        watch.stop();
        BlackHoles.isGone(level(), this);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put(KEY_MASS, mass.save(random));
        tag.putInt(KEY_REACH, reach);
        tag.putInt(KEY_TICKS, ticks);
        tag.putBoolean(KEY_BEGUN, begun);
        tag.putBoolean(KEY_BROKE_OUT, brokeOut);
        if (catching != null) {
            tag.put(KEY_CATCHING, catching.save(registryAccess()));
        }
        if (owner != null) {
            tag.putUUID(KEY_OWNER, owner);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        mass = HoleMass.load(tag.getCompound(KEY_MASS));
        begun = tag.getBoolean(KEY_BEGUN);
        brokeOut = tag.getBoolean(KEY_BROKE_OUT);
        catching = Catching.load(tag.getCompound(KEY_CATCHING), registryAccess());
        reach = tag.contains(KEY_REACH) ? Math.clamp(tag.getInt(KEY_REACH), BORN_BOX, Math.max(BORN_BOX, furthest())) : BORN_BOX;
        ticks = Math.max(0, tag.getInt(KEY_TICKS));
        owner = tag.hasUUID(KEY_OWNER) ? tag.getUUID(KEY_OWNER) : null;
        tell();
    }

    // ------------------------------------------------------------------ nothing moves it and nothing hurts it

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    /** So that a look at it finds it, for Jade and for a hand with a cell. */
    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    public @Nullable Entity changeDimension(DimensionTransition transition) {
        return null;
    }

    @Override
    public void teleportTo(double x, double y, double z) {
    }

    @Override
    public boolean teleportTo(ServerLevel level, double x, double y, double z, Set<RelativeMovement> relative, float yRot, float xRot) {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    /** Its light is seen from far away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }
}
