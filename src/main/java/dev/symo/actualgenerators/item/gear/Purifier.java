package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The Purifier module: takes the effects in the tag {@code actualgenerators:purified} off its wearer, each for its price. */
final class Purifier {
    private Purifier() {
    }

    /** Once a second. */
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
