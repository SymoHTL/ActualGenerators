package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * The Shield module: the game's own yellow hearts, built up for charge while nothing hurts the wearer.
 *
 * <p>Somebody else's yellow hearts add up with them and are never filled up for charge, so how many are the Shield's is kept
 * apart ({@link Wearer#shield}). A hit takes those first, since they come back.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class Shield {
    /** Half hearts it builds up in a second. */
    static final float A_SECOND = 2;

    private Shield() {
    }

    /** Makes room for its hearts, or takes them and the room away again, and nobody else's with them. */
    static void refresh(ServerPlayer player) {
        int points = ArcSuit.works(player, GearModule.SHIELD) ? GearStats.shieldPoints() : 0;
        double there = ArcSuit.given(player, Attributes.MAX_ABSORPTION);
        if (points == 0 && there == 0) {
            return;
        }
        Wearer wearer = Wearer.of(player);
        float all = player.getAbsorptionAmount();
        float room = (float) Math.max(0, player.getMaxAbsorption() - there);
        if (there == 0) {
            // Just put on, or back in the world: what is more than anybody else has room for are ours from before.
            wearer.shield = Math.clamp(all - room, 0, points);
            wearer.aside = 0;
            wearer.hurtAt = CarriedClock.now(player);
        }
        // An apple whose time is over takes its room along, and what is left of its hearts goes too.
        float others = Math.clamp(all - wearer.shield, 0, room);
        wearer.shield = Math.min(wearer.shield, points);
        wearer.aside = points == 0 ? 0 : wearer.aside;
        ArcSuit.set(player, Attributes.MAX_ABSORPTION, points, AttributeModifier.Operation.ADD_VALUE);
        if (all != wearer.shield + others) {
            player.setAbsorptionAmount(wearer.shield + others);
        }
    }

    /** Once a second: builds up again after a while without a hit, for as much as is paid. */
    static void pass(ServerPlayer player, ItemStack chest) {
        if (player.isSpectator() || !ArcSuit.works(player, GearModule.SHIELD)) {
            return;
        }
        Wearer wearer = Wearer.of(player);
        float more = Math.min(A_SECOND, GearStats.shieldPoints() - wearer.shield - wearer.aside);
        if (more <= 0 || CarriedClock.now(player) - wearer.hurtAt < GearStats.shieldTicks()) {
            return;
        }
        long fe = (long) Math.ceil(GearPower.cost(chest, GearCost.SHIELD) * (double) more);
        if (GearPower.canPay(player, chest, fe)) {
            GearPower.pay(player, chest, fe);
            add(player, wearer, more);
        }
    }

    private static void add(ServerPlayer player, Wearer wearer, float more) {
        wearer.shield += more;
        player.setAbsorptionAmount(player.getAbsorptionAmount() + more);
    }

    /** Whatever hurts: the hit took its hearts first, and it waits again. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Wearer.known(player) instanceof Wearer wearer) {
            wearer.shield -= Math.min(wearer.shield, event.getReduction(DamageContainer.Reduction.ABSORPTION));
            wearer.hurtAt = CarriedClock.now(player);
        }
    }

    /**
     * A golden apple gives as many yellow hearts as it has where there are fewer, and none on top of more. So the Shield's step
     * aside for it, and come back on top with the next tick.
     */
    @SubscribeEvent
    static void onEffect(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getEffectInstance().is(MobEffects.ABSORPTION)) {
            Wearer wearer = Wearer.known(player);
            if (wearer != null && wearer.shield > 0) {
                player.setAbsorptionAmount(player.getAbsorptionAmount() - wearer.shield);
                wearer.aside += wearer.shield;
                wearer.shield = 0;
            }
        }
    }

    /** Every tick of a wearer: puts back what stepped aside. */
    static void putBack(ServerPlayer player) {
        Wearer wearer = Wearer.known(player);
        if (wearer != null && wearer.aside > 0) {
            float back = wearer.aside;
            wearer.aside = 0;
            add(player, wearer, back);
        }
    }
}
