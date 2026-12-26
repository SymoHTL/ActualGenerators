package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Throws an arc at the first thing in line, and from there it jumps on, monster to monster.
 *
 * <p>What it is aimed at is the player's own doing, as with a bow. Where it jumps is not, so it
 * jumps to what an {@link ArcPylonBlockEntity Arc Pylon} would take for a monster and to nobody
 * else. Under a storm of a Tesla Array the sky pays for the shot.
 */
public class ArcCasterItem extends ArcToolItem {
    /** How far apart the points are at which the line of fire is asked for a loaded chunk. */
    private static final int LOOK_FOR_CHUNKS = 8;

    public ArcCasterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (opensWindow(level, player, hand)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer shooter)) {
            return InteractionResultHolder.success(stack);
        }
        int grade = GearPower.grade(stack);
        boolean storm = grade >= 0 && TeslaArrayBlockEntity.stormAt(server, player.position());
        if (grade < 0 || !storm && !GearPower.canPay(player, stack, GearStats.casterEnergy())) {
            player.displayClientMessage(GearPower.saysWhyNot(stack), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!storm) {
            GearPower.pay(player, stack, GearStats.casterEnergy());
        }
        player.getCooldowns().addCooldown(this, GearStats.casterTicks());
        player.awardStat(Stats.ITEM_USED.get(this));
        shoot(server, shooter, hand, grade);
        return InteractionResultHolder.consume(stack);
    }

    private static void shoot(ServerLevel level, ServerPlayer player, InteractionHand hand, int grade) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(loadedReach(level, eye, look, GearStats.casterReach(grade))));
        end = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0), target -> canBeHit(player, target));

        List<Vector3f> points = new ArrayList<>();
        points.add(muzzle(player, hand, eye, look).toVector3f());
        points.add((hit == null ? end : middle(hit.getEntity())).toVector3f());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS,
                0.4F, 1.6F + level.random.nextFloat() * 0.3F);
        if (hit != null) {
            jump(level, player, hit.getEntity(), grade, points);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ArcPayload(List.of(points)));
    }

    /** Hits the first one, and goes on to the nearest monster in sight from there, weaker every time. */
    private static void jump(ServerLevel level, ServerPlayer player, Entity first, int grade, List<Vector3f> points) {
        DamageSource arc = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(DamageTypes.LIGHTNING_BOLT), player);
        float damage = GearStats.casterDamage(grade);
        List<Entity> struck = new ArrayList<>();
        Vec3 from = middle(first);
        strike(player, first, arc, damage);
        struck.add(first instanceof PartEntity<?> part ? part.getParent() : first);
        double reach = GearStats.casterJumpBlocks();
        for (int jumps = GearStats.casterJumps(grade); jumps > 0; jumps--) {
            Vec3 at = from;
            Mob next = level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(reach),
                            mob -> !struck.contains(mob) && isMonster(mob) && !mob.isInvulnerableTo(arc)
                                    && middle(mob).distanceToSqr(at) <= reach * reach && inSight(level, at, middle(mob), mob))
                    .stream().min(Comparator.comparingDouble(mob -> middle(mob).distanceToSqr(at))).orElse(null);
            if (next == null) {
                return;
            }
            damage *= GearStats.casterJumpKeeps();
            from = middle(next);
            points.add(from.toVector3f());
            struck.add(next);
            strike(player, next, arc, damage);
        }
    }

    /** A claim or a peaceful server says no here as it does to a sword. */
    private static void strike(ServerPlayer player, Entity target, DamageSource arc, float damage) {
        if (CommonHooks.onPlayerAttackTarget(player, target)) {
            target.hurt(arc, damage);
        }
    }

    /** Whom an arc goes on to by itself: monsters, but none with a name or an owner. */
    private static boolean isMonster(Mob mob) {
        return ArcPylonBlockEntity.isMonster(mob);
    }

    private static boolean canBeHit(ServerPlayer player, Entity target) {
        if (target == player || target.isSpectator() || !target.isAlive() || !target.isPickable()
                || target.getRootVehicle() == player.getRootVehicle()) {
            return false;
        }
        if (target instanceof Player other) {
            return player.canHarmPlayer(other);
        }
        return target instanceof LivingEntity || target instanceof PartEntity<?> || target instanceof EndCrystal;
    }

    private static boolean inSight(ServerLevel level, Vec3 from, Vec3 to, Entity target) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType()
                == HitResult.Type.MISS;
    }

    private static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    /** The reach, or less where the chunks end: a shot loads none. */
    private static double loadedReach(ServerLevel level, Vec3 eye, Vec3 look, int reach) {
        for (int step = LOOK_FOR_CHUNKS; step < reach + LOOK_FOR_CHUNKS; step += LOOK_FOR_CHUNKS) {
            if (!LiveChunks.isThere(level, BlockPos.containing(eye.add(look.scale(Math.min(step, reach)))))) {
                return Math.min(step, reach) - LOOK_FOR_CHUNKS;
            }
        }
        return reach;
    }

    /** Where the arc is seen to leave the barrel: before the hand that holds it. */
    private static Vec3 muzzle(ServerPlayer player, InteractionHand hand, Vec3 eye, Vec3 look) {
        boolean right = (player.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        Vec3 aside = Vec3.directionFromRotation(0, player.getYRot() + (right ? 90 : -90));
        return eye.add(look.scale(1.1)).add(aside.scale(0.35)).add(0, -0.25, 0);
    }

    /** It shoots; a blow with it is a blow with the hand. */
    @Override
    protected double hit(int grade) {
        return 0;
    }

    @Override
    protected double hitSpeed() {
        return 0;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return false;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public long least() {
        return Math.max(1, GearStats.casterEnergy());
    }

    @Override
    public Component costs() {
        return Component.translatable("gui.actualgenerators.gear.costs.caster", Numbers.grouped(GearStats.casterEnergy()));
    }

    @Override
    protected void says(ItemStack stack, List<Component> tooltip) {
        int grade = GearPower.grade(stack);
        if (grade >= 0) {
            tooltip.add(shot(grade).copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /** What a shot is, in one line. */
    public static Component shot(int grade) {
        return Component.translatable("gui.actualgenerators.gear.shot", Numbers.sent(Math.round(GearStats.casterDamage(grade))),
                Numbers.sent(GearStats.casterJumps(grade)), Numbers.sent(GearStats.casterReach(grade)));
    }
}
