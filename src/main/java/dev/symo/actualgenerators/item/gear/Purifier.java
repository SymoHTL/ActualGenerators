package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import java.util.List;
import java.util.Map;

/**
 * The Purifier module: keeps the effects in the tag {@code actualgenerators:purified} off its wearer, each for its
 * price. Taken off once they are there they would have hurt already: Poison does with its first tick.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class Purifier {
    private Purifier() {
    }

    /** Last of all, so that nobody pays for what something else keeps off. A Wither Rose tries again every tick, and is paid for as often as the pass comes. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onEffect(MobEffectEvent.Applicable event) {
        Holder<MobEffect> effect = event.getEffectInstance().getEffect();
        if (!(event.getEntity() instanceof ServerPlayer player) || !effect.is(ModTags.Effects.PURIFIED)
                || !ArcSuit.works(player, GearModule.PURIFIER) || !event.getApplicationResult()) {
            return;
        }
        Map<Holder<MobEffect>, Long> keptOffAt = Wearer.of(player).keptOffAt;
        long now = CarriedClock.now(player);
        Long before = keptOffAt.get(effect);
        if (before == null || now - before >= ArcSuit.PASS_TICKS) {
            ItemStack chest = ArcSuit.chestOf(player);
            long fe = GearPower.cost(chest, GearCost.CURE);
            if (!GearPower.canPay(player, chest, fe)) {
                return;
            }
            GearPower.pay(player, chest, fe);
            keptOffAt.put(effect, now);
        }
        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Once a second: what was there before the module was. */
    static void pass(ServerPlayer player, ItemStack chest) {
        if (player.getActiveEffects().isEmpty() || !ArcSuit.works(player, GearModule.PURIFIER)) {
            return;
        }
        long fe = GearPower.cost(chest, GearCost.CURE);
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
            if (effect.getEffect().is(ModTags.Effects.PURIFIED) && GearPower.canPay(player, chest, fe) && player.removeEffect(effect.getEffect())) {
                GearPower.pay(player, chest, fe);
            }
        }
    }
}
