package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.world.ArcDamage;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
    /** Slowness of ten: at 15 per cent each nothing is left of a walk. */
    private static final int STANDS_STILL = 9;
    /** Slowness of two, for bosses and players. */
    private static final int SLOWED = 1;

    public ArcCasterItem(Properties properties) {
        super(properties);
    }

    @Override
    public GearModule.Host host() {
        return GearModule.Host.CASTER;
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
        if (grade < 0 || !storm && !GearPower.canPay(player, stack, GearPower.cost(stack, GearCost.SHOT))) {
            player.displayClientMessage(GearPower.saysWhyNot(stack), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!storm) {
            GearPower.pay(player, stack, GearPower.cost(stack, GearCost.SHOT));
        }
        Set<GearModule> on = GearModules.on(stack);
        player.getCooldowns().addCooldown(this, GearStats.casterTicks(on));
        player.awardStat(Stats.ITEM_USED.get(this));
        Magnet.whileShooting(shooter, stack, () -> shoot(server, shooter, stack, hand, grade, on));
        return InteractionResultHolder.consume(stack);
    }

    private static void shoot(ServerLevel level, ServerPlayer player, ItemStack caster, InteractionHand hand, int grade, Set<GearModule> on) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(loadedReach(level, eye, look, GearStats.casterReach(grade))));
        end = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0), target -> canBeHit(player, target));

        List<Vector3f> points = new ArrayList<>();
        points.add(nearTheHand(player, inTheLeftArm(player, hand), eye, look).toVector3f());
        points.add((hit == null ? end : middle(hit.getEntity())).toVector3f());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS,
                0.4F, 1.6F + level.random.nextFloat() * 0.3F);
        if (hit != null) {
            jump(level, player, caster, hit.getEntity(), grade, on, points);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, thrown(player, hand, points));
    }

    /** Hits the first one, and goes on to the nearest monster in sight from there, weaker every time. */
    private static void jump(ServerLevel level, ServerPlayer player, ItemStack caster, Entity first, int grade, Set<GearModule> on, List<Vector3f> points) {
        DamageSource arc = arc(level, player);
        float damage = GearStats.casterDamage(grade, on);
        List<Entity> struck = new ArrayList<>();
        Vec3 from = middle(first);
        shock(player, caster, first, arc, damage, on);
        struck.add(first instanceof PartEntity<?> part ? part.getParent() : first);
        for (int jumps = GearStats.casterJumps(grade, on); jumps > 0; jumps--) {
            Mob next = next(level, from, GearStats.casterJumpBlocks(on), arc, struck);
            if (next == null) {
                return;
            }
            damage *= GearStats.casterJumpKeeps();
            from = middle(next);
            points.add(from.toVector3f());
            struck.add(next);
            shock(player, caster, next, arc, damage, on);
        }
    }

    /** What an arc of this player's hurts as. */
    private static DamageSource arc(ServerLevel level, ServerPlayer player) {
        return new ArcDamage(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.LIGHTNING_BOLT), player, player);
    }

    /** The nearest monster in sight from here that was not struck yet, or null: where an arc goes on to by itself. */
    private static @Nullable Mob next(ServerLevel level, Vec3 from, double reach, DamageSource arc, List<Entity> struck) {
        return level.getEntitiesOfClass(Mob.class, new AABB(from, from).inflate(reach),
                        mob -> !struck.contains(mob) && isMonster(mob) && !mob.isInvulnerableTo(arc)
                                && middle(mob).distanceToSqr(from) <= reach * reach)
                // Each look is a ray through the world: none for whoever stands behind the one that is seen.
                .stream().sorted(Comparator.comparingDouble(mob -> middle(mob).distanceToSqr(from)))
                .filter(mob -> inSight(level, from, middle(mob), mob)).findFirst().orElse(null);
    }

    /** Hurts it, and holds it where the Stun module is at work and the arc hurt it at all. One that nothing slows (the Wither) costs nothing. */
    private static void shock(ServerPlayer player, ItemStack caster, Entity target, DamageSource arc, float damage, Set<GearModule> on) {
        if (strike(player, target, arc, damage) && on.contains(GearModule.STUN) && target instanceof LivingEntity held && held.isAlive()
                && GearPower.canPay(player, caster, GearPower.cost(caster, GearCost.STUN))) {
            boolean stands = !(held instanceof Player) && !held.getType().is(Tags.EntityTypes.BOSSES);
            if (held.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GearStats.stunTicks(), stands ? STANDS_STILL : SLOWED), player)) {
                GearPower.pay(player, caster, GearPower.cost(caster, GearCost.STUN));
            }
        }
    }

    /** A claim or a peaceful server says no here as it does to a sword. Whether it was hurt. */
    private static boolean strike(ServerPlayer player, Entity target, DamageSource arc, float damage) {
        if (!CommonHooks.onPlayerAttackTarget(player, target)) {
            return false;
        }
        LongReach.notByHand(player);
        return target.hurt(arc, damage);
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

    /** What everybody who sees the shooter is told of a shot: where the arc went, and whose barrel it left. */
    public static ArcPayload thrown(Player player, InteractionHand hand, List<Vector3f> points) {
        return new ArcPayload(List.of(points), Optional.of(new ArcPayload.Barrel(player.getId(), inTheLeftArm(player, hand))));
    }

    private static boolean inTheLeftArm(Player player, InteractionHand hand) {
        return (player.getMainArm() == HumanoidArm.LEFT) == (hand == InteractionHand.MAIN_HAND);
    }

    /**
     * About where the hand is that holds it, for whoever does not see it drawn (the hidden hand of F1, a shooter out of sight). Everybody else
     * sees the arc leave the barrel itself, and only their own client knows where that is ({@link CasterMuzzle}).
     */
    private static Vec3 nearTheHand(ServerPlayer player, boolean left, Vec3 eye, Vec3 look) {
        Vec3 aside = Vec3.directionFromRotation(0, player.getYRot() + (left ? -90 : 90));
        return eye.add(look.scale(0.6)).add(aside.scale(0.3)).add(0, -0.25, 0);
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
    public long least(ItemStack gear) {
        return Math.max(1, GearPower.cost(gear, GearCost.SHOT));
    }

    @Override
    public Component costs(ItemStack gear) {
        return Component.translatable("gui.actualgenerators.gear.costs.caster", GearPower.saysPrice(gear, GearCost.SHOT));
    }
}
