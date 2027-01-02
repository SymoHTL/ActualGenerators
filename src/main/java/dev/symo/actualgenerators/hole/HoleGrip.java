package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleUnaryOperator;

/** What a black hole does to whatever is near it, the same for a loose one and for one in a cell: it pulls, and what touches it is gone. */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class HoleGrip {
    private static final int HURTS_EVERY = 10;
    /** A thing that got further than this in one tick was put there and did not fly, in blocks. */
    private static final double FLIES_AT_MOST = 8;

    /** What is being eaten just now, or taken out of the way: what falls out of it is eaten with it, or goes to {@link #outside}. Server thread only. */
    private static @Nullable AABB eating;
    private static @Nullable Vec3 outside;

    private HoleGrip() {
    }

    /** Whether something is being eaten in this very moment: what changes then is the hole's own doing. */
    static boolean isEating() {
        return eating != null;
    }

    /** One block is gone with everything in it. What another cell holds is no thing that lies in it: that gets out. */
    static void eat(ServerLevel level, BlockPos pos, int flags) {
        AABB before = eating;
        Vec3 to = outside;
        eating = new AABB(pos);
        outside = null;
        try {
            BlockEntity there = level.getBlockEntity(pos);
            if (!(there instanceof Hole)) {
                Clearable.tryClear(there);
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
        } finally {
            eating = before;
            outside = to;
        }
    }

    /** Does that, and what falls down anywhere in the box meanwhile lies at the other place instead. */
    static void outside(AABB box, Vec3 to, Runnable takesDown) {
        AABB before = eating;
        Vec3 then = outside;
        eating = box;
        outside = to;
        try {
            takesDown.run();
        } finally {
            eating = before;
            outside = then;
        }
    }

    @SubscribeEvent
    public static void onEntityJoins(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (eating == null || event.getLevel().isClientSide() || !(entity instanceof ItemEntity || entity instanceof ExperienceOrb)
                || !eating.contains(entity.getBoundingBox().getCenter())) {
            return;
        }
        if (outside == null) {
            event.setCanceled(!HoleFare.isSpared(entity));
        } else {
            entity.setPos(outside);
            entity.setDeltaMovement(Vec3.ZERO);
        }
    }

    /**
     * What is so near that it falls in: a thing is gone and counts for as many as it is, whoever lives is hurt and dies of it.
     *
     * @param within how near to the middle something has to get, in blocks
     */
    static Meal eatWhatTouches(ServerLevel level, @Nullable Entity self, Vec3 middle, double within) {
        int fell = 0;
        int thrown = 0;
        for (Entity entity : level.getEntities(self, AABB.ofSize(middle, FLIES_AT_MOST, FLIES_AT_MOST, FLIES_AT_MOST), HoleFare::isFood)) {
            if (entity.getBoundingBox().distanceToSqr(middle) > within * within && !flewThrough(entity, middle, within)) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                if (level.getGameTime() % HURTS_EVERY == 0) {
                    // Whoever hit it last did not kill it.
                    living.lastHurtByPlayer = null;
                    living.lastHurtByPlayerTime = 0;
                    living.setLastHurtByMob(null);
                    living.hurt(level.damageSources().source(ModDamageTypes.BLACK_HOLE), ServerConfig.valueOr(ServerConfig.HOLE_DAMAGE, 1_000));
                }
                continue;
            }
            if (entity instanceof FallingBlockEntity) {
                fell++;
            } else {
                thrown += entity instanceof ItemEntity item ? item.getItem().getCount() : 1;
            }
            AABB before = eating;
            eating = entity.getBoundingBox().inflate(1);
            try {
                entity.ejectPassengers();
                entity.discard();
            } finally {
                eating = before;
            }
        }
        return new Meal(fell, thrown);
    }

    /**
     * What came to a hole in one tick.
     *
     * @param fell   sand, gravel and the like, which come down by themselves once the hole has eaten what held them
     * @param thrown everything else
     */
    record Meal(int fell, int thrown) {
        int all() {
            return fell + thrown;
        }
    }

    /** An arrow is on one side of it in one tick and on the other in the next. */
    private static boolean flewThrough(Entity entity, Vec3 middle, double within) {
        Vec3 now = entity.getBoundingBox().getCenter();
        Vec3 way = entity.position().subtract(entity.xOld, entity.yOld, entity.zOld);
        double length = way.lengthSqr();
        if (entity instanceof LivingEntity || length < 1.0e-6 || length > FLIES_AT_MOST * FLIES_AT_MOST) {
            return false;
        }
        double back = Math.clamp(now.subtract(middle).dot(way) / length, 0, 1);
        return now.subtract(way.scale(back)).distanceToSqr(middle) <= within * within;
    }

    /**
     * Pulls at everything in the box, each as the game moves it: on the server what the server moves, on a client the player who sits at
     * it and what both sides move by themselves, or that would jerk.
     *
     * @param faster how much faster something that far from the middle gets each tick, both in blocks
     */
    static void pull(Level level, @Nullable Entity self, Vec3 middle, AABB box, DoubleUnaryOperator faster) {
        for (Entity entity : level.getEntities(self, box, HoleFare::isPulled)) {
            if (entity.isPassenger() || !isMovedHere(level, entity)) {
                continue;
            }
            Vec3 way = middle.subtract(entity.getBoundingBox().getCenter());
            double far = way.length();
            double more = far > 1.0e-3 ? faster.applyAsDouble(far) : 0;
            if (more > 0) {
                entity.setDeltaMovement(entity.getDeltaMovement().add(way.scale(more / far)));
            }
        }
    }

    private static boolean isMovedHere(Level level, Entity entity) {
        Entity driver = entity.getControllingPassenger();
        Entity whose = driver instanceof Player ? driver : entity;
        if (!level.isClientSide) {
            return !(whose instanceof Player);
        }
        return whose instanceof Player player ? player.isLocalPlayer()
                : entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof Projectile
                || entity instanceof FallingBlockEntity || entity instanceof PrimedTnt;
    }
}
