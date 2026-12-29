package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** The Heat Guard module: what is fire to the game costs charge and no hearts, and its wearer stops burning. */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class HeatGuard {
    /** So long the game itself lets nothing hurt after a hit but what is worse than it. Lava asks every tick. */
    private static final int BETWEEN_HITS = 10;

    private HeatGuard() {
    }

    /** Last of all, so that nobody pays for a fire something else keeps off. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onFire(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypeTags.IS_FIRE)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !ArcSuit.works(player, GearModule.HEAT_GUARD)) {
            return;
        }
        Wearer wearer = Wearer.of(player);
        long now = CarriedClock.now(player);
        boolean still = now - wearer.burnedAt < BETWEEN_HITS;
        float more = Math.max(0, event.getAmount() - (still ? wearer.burned : 0));
        ItemStack chest = ArcSuit.chestOf(player);
        long fe = (long) Math.ceil(GearPower.cost(chest, GearCost.HEAT) * (double) more);
        if (!GearPower.canPay(player, chest, fe)) {
            return;
        }
        event.setCanceled(true);
        player.clearFire();
        if (more > 0) {
            GearPower.pay(player, chest, fe);
            wearer.burned = event.getAmount();
            wearer.burnedAt = still ? wearer.burnedAt : now;
        }
    }
}
