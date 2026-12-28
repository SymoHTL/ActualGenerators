package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.network.ArcPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Live Edge module: a blow with the cutter jumps on, to the monsters an arc of the caster would jump to
 * ({@link ArcCasterItem#next}). Each takes a share of what the blow was worth before any armour, and each is paid for.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class LiveEdge {
    private LiveEdge() {
    }

    /** The jumps hurt as an arc and not as a blow, so none of them jumps on itself. */
    @SubscribeEvent
    static void onBlow(LivingDamageEvent.Post event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack cutter = player.getMainHandItem();
        if (cutter.getItem() instanceof ArcCutterItem && GearModules.isOn(cutter, GearModule.LIVE_EDGE)) {
            jump(player.serverLevel(), player, cutter, event.getEntity(), event.getOriginalDamage() * GearStats.liveEdgeKeeps());
        }
    }

    private static void jump(ServerLevel level, ServerPlayer player, ItemStack cutter, LivingEntity first, float damage) {
        DamageSource arc = ArcCasterItem.arc(level, player);
        List<Entity> struck = new ArrayList<>(List.of(first));
        List<Vector3f> points = new ArrayList<>();
        Vec3 from = ArcCasterItem.middle(first);
        points.add(from.toVector3f());
        for (int jumps = GearStats.liveEdgeJumps(); jumps > 0; jumps--) {
            long fe = GearPower.cost(cutter, GearCost.JUMP);
            Mob next = GearPower.canPay(player, cutter, fe) ? ArcCasterItem.next(level, from, GearStats.liveEdgeBlocks(), arc, struck) : null;
            if (next == null) {
                break;
            }
            from = ArcCasterItem.middle(next);
            points.add(from.toVector3f());
            struck.add(next);
            if (ArcCasterItem.strike(player, next, arc, damage)) {
                GearPower.pay(player, cutter, fe);
            }
        }
        if (points.size() > 1) {
            level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.2F,
                    1.8F + level.random.nextFloat() * 0.2F);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ArcPayload(List.of(points)));
        }
    }
}
