package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * What a Slingshot shot, a Compound Pebble or a Flint. Near a black hole its way is bent ({@link PebbleFlight}), and how near it came is what
 * becomes of it: too near and it falls in, which makes the hole larger. At one distance, which every hole keeps to itself and changes after
 * each hit, a pebble splits: one half falls in and takes something of the hole with it, and the other one flies off as Exotic Matter. Anything
 * else flies on and lies where it hit something, to be picked up.
 *
 * <p>Nothing but its way tells how near it was, and no client is told more.
 *
 * <p>Cost: a tick of it is one look for a hole in a list that is nearly always empty, one for what it hits, and 16 short lines through the
 * blocks within eight blocks of a hole, which is about ten ticks a shot.
 */
public class ShotPebble extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(ShotPebble.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> FALLS = SynchedEntityData.defineId(ShotPebble.class, EntityDataSerializers.BOOLEAN);

    private static final String KEY_STACK = "Shot";
    private static final String KEY_FREE = "Free";
    private static final String KEY_FALLS = "Falls";
    private static final String KEY_NEAREST = "Nearest";

    private static final double GRAVITY = 0.05;
    private static final double AIR = 0.99;
    /** What is past a hole has done what it is for, and is to lie behind it and not at the horizon. */
    private static final double AIR_BEHIND_A_HOLE = 0.95;
    private static final double WATER = 0.8;
    /** One that never hits anything comes down where it is after that, in ticks. */
    private static final int FLIES_AT_MOST = 1_200;
    private static final int FALLS_AT_MOST = 40;
    /** How fast Exotic Matter leaves a hole, in blocks a tick: out of a cell and some blocks further. */
    private static final double LEAVES = 0.6;

    private final PebbleFlight flight = new PebbleFlight();
    /** Shot by somebody who uses nothing up: there is no item to come back. */
    private boolean free;

    @Nullable
    private HoleLook.Falling falling;
    private int fell;

    public ShotPebble(EntityType<? extends ShotPebble> type, Level level) {
        super(type, level);
    }

    /** One that leaves the eye of whoever shoots it, in the direction they look. */
    public ShotPebble(Level level, LivingEntity shooter, ItemStack shot, double speed, boolean free) {
        this(ModEntities.SHOT_PEBBLE.get(), level);
        entityData.set(ITEM, shot.copyWithCount(1));
        this.free = free;
        setOwner(shooter);
        Vec3 look = shooter.getLookAngle();
        shootFrom(shooter.getEyePosition(), look.scale(speed));
    }

    public void shootFrom(Vec3 middle, Vec3 way) {
        putAt(middle);
        setDeltaMovement(way);
        hasImpulse = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
        builder.define(FALLS, false);
    }

    @Override
    public ItemStack getItem() {
        ItemStack shot = entityData.get(ITEM);
        return shot.isEmpty() ? new ItemStack(ModItems.COMPOUND_PEBBLE.get()) : shot;
    }

    public Vec3 middle() {
        return position().add(0, getBbHeight() / 2, 0);
    }

    private void putAt(Vec3 middle) {
        setPos(middle.x, middle.y - getBbHeight() / 2, middle.z);
    }

    /** How large it is drawn, of its own size: smaller and smaller on its way into a hole. */
    public float shown(float partialTick) {
        return falling == null ? 1 : Mth.clamp(falling.at(partialTick).length() / 0.8F, 0.25F, 1);
    }

    // ------------------------------------------------------------------ one tick

    @Override
    public void tick() {
        super.tick();
        if (entityData.get(FALLS) || falling != null) {
            fall();
            return;
        }
        Level level = level();
        Vec3 from = middle();
        Hole hole = BlackHoles.nearest(level, from, flight.isOver() ? PebbleFlight.DONE_WITHIN : PebbleFlight.WEIGHTLESS_WITHIN);
        Vec3 at = from;
        Vec3 way = getDeltaMovement();
        HitResult hit = null;
        int parts = hole == null ? 1 : PebbleFlight.parts(from.distanceTo(hole.middle()));
        for (int part = 0; part < parts && hit == null; part++) {
            PebbleFlight.Goes goes = PebbleFlight.Goes.ON;
            Vec3 to;
            if (hole == null) {
                to = at.add(way);
            } else {
                PebbleFlight.Step step = flight.step(at.subtract(hole.middle()), way, hole.mass().radius(hole.isLoose()), 1.0 / parts);
                to = step.at().add(hole.middle());
                way = step.way();
                goes = step.goes();
            }
            HitResult wall = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            at = wall.getLocation();
            if (wall.getType() != HitResult.Type.MISS) {
                hit = wall;
            } else if (goes != PebbleFlight.Goes.ON) {
                boolean split = goes != PebbleFlight.Goes.IN && splits(hole);
                if (split || goes != PebbleFlight.Goes.PAST) {
                    putAt(at);
                    setDeltaMovement(way);
                    fallsInto(hole, split);
                    return;
                }
            }
        }
        EntityHitResult somebody = ProjectileUtil.getEntityHitResult(level, this, from, at, getBoundingBox().expandTowards(at.subtract(from)).inflate(1), this::canHitEntity);
        if (somebody != null) {
            hit = somebody;
        }
        if (hole == null) {
            way = way.scale(isInWater() ? WATER : flight.isOver() ? AIR_BEHIND_A_HOLE : AIR).subtract(0, GRAVITY, 0);
        }
        putAt(at);
        setDeltaMovement(way);
        checkInsideBlocks();
        if (hit != null && !EventHooks.onProjectileImpact(this, hit) && hitTargetOrDeflectSelf(hit) == ProjectileDeflection.NONE || tickCount > FLIES_AT_MOST) {
            land(hit == null ? at : hit.getLocation(), way);
        }
    }

    /** Whether it splits where it was as near as it gets. A client never knows, and is told when it did. */
    private boolean splits(Hole hole) {
        return !level().isClientSide && getItem().is(ModItems.COMPOUND_PEBBLE.get()) && hole.mass().splitsAt(flight.nearest() / hole.mass().radius(hole.isLoose()), random);
    }

    /** A pebble, or one half of it. */
    private void fallsInto(Hole hole, boolean split) {
        falling = new HoleLook.Falling(middle().subtract(hole.middle()).toVector3f());
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        entityData.set(FALLS, true);
        HoleMass mass = hole.mass();
        if (split) {
            double least = ServerConfig.valueOr(ServerConfig.PEBBLE_SHRINKS_LEAST, 3.0);
            double most = Math.max(least, ServerConfig.valueOr(ServerConfig.PEBBLE_SHRINKS_MOST, 6.0));
            mass.grow(-(least + random.nextDouble() * (most - least)));
            mass.moveSplit(random);
            level.addFreshEntity(otherHalf(level));
            sound(level, ModSounds.PEBBLE_SPLITS.get(), 1);
        } else {
            if (getItem().is(ModItems.COMPOUND_PEBBLE.get())) {
                mass.grow(ServerConfig.valueOr(ServerConfig.PEBBLE_GROWS, 2.0));
            } else if (hole.isLoose()) {
                mass.eat(1);
            } else {
                mass.feed(1);
            }
            sound(level, ModSounds.HOLE_EATS.get(), 1);
        }
        hole.sizeChanged();
    }

    /**
     * The half that gets away, where the pebble was going: level, or as steep as a stair at most. Straight down it would lie on the floor of a
     * cell, and straight up come back to it, where nobody gets at it.
     */
    private ItemEntity otherHalf(ServerLevel level) {
        Vec3 way = getDeltaMovement();
        double flat = way.horizontalDistance();
        float anywhere = random.nextFloat() * Mth.TWO_PI;
        Vec3 ahead = flat > 0.01 ? new Vec3(way.x / flat, 0, way.z / flat) : new Vec3(Mth.cos(anywhere), 0, Mth.sin(anywhere));
        Vec3 leaves = ahead.add(0, flat > 0.01 ? Math.clamp(way.y / flat, 0, 1) : 0, 0).normalize().scale(LEAVES);
        Vec3 at = middle();
        return new ItemEntity(level, at.x, at.y - EntityType.ITEM.getHeight() / 2, at.z, new ItemStack(ModItems.EXOTIC_MATTER.get()), leaves.x, leaves.y, leaves.z);
    }

    /** Round the hole and into it, as a block does that it ate. On both sides, each from where it has it. */
    private void fall() {
        Hole hole = BlackHoles.nearest(level(), middle(), PebbleFlight.FINE_WITHIN);
        boolean goesOn = false;
        if (hole != null) {
            if (falling == null) {
                falling = new HoleLook.Falling(middle().subtract(hole.middle()).toVector3f());
            }
            goesOn = falling.tick(hole.mass().radius(hole.isLoose())) && ++fell < FALLS_AT_MOST;
            putAt(hole.middle().add(new Vec3(falling.at(1))));
            setDeltaMovement(Vec3.ZERO);
        }
        if (!goesOn) {
            if (level().isClientSide) {
                setInvisible(true);
            } else {
                discard();
            }
        }
    }

    /** It hit something: there it lies. */
    private void land(Vec3 where, Vec3 way) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 before = where.subtract(way.lengthSqr() > 0 ? way.normalize().scale(0.15) : Vec3.ZERO);
        if (!free) {
            level.addFreshEntity(new ItemEntity(level, before.x, before.y, before.z, getItem().copy(), 0, 0, 0));
        }
        sound(level, SoundEvents.STONE_HIT, 0.7F);
        discard();
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume) {
        Vec3 at = middle();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, 0.95F + 0.1F * random.nextFloat());
    }

    /** No more than a snowball does. */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        result.getEntity().hurt(damageSources().thrown(this, getOwner()), 0);
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(KEY_STACK, OversizedStacks.write(getItem(), registryAccess()));
        tag.putBoolean(KEY_FREE, free);
        tag.putBoolean(KEY_FALLS, entityData.get(FALLS));
        tag.putDouble(KEY_NEAREST, flight.save());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ITEM, OversizedStacks.read(tag.getCompound(KEY_STACK), registryAccess()).copyWithCount(1));
        free = tag.getBoolean(KEY_FREE);
        entityData.set(FALLS, tag.getBoolean(KEY_FALLS));
        flight.load(tag.getDouble(KEY_NEAREST));
    }
}
