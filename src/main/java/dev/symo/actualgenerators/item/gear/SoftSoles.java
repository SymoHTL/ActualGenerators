package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

/**
 * The Soft Soles module: how its wearer goes, lands and swims makes no vibration, so no sculk sensor and no Warden hears it.
 * Whatever else they do is heard. A sensor or a shrieker they step ON is told by the block itself, past every event.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class SoftSoles {
    private SoftSoles() {
    }

    @SubscribeEvent
    static void onVibration(VanillaGameEvent event) {
        // Whoever sneaks is not heard anyway, so nothing is taken for it: but for a splash, which the game lets be heard.
        if (!(event.getCause() instanceof ServerPlayer player) || !isAStep(event.getVanillaEvent())
                || player.isSteppingCarefully() && event.getVanillaEvent().is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING)
                || !ArcSuit.works(player, GearModule.SOFT_SOLES)) {
            return;
        }
        ItemStack chest = ArcSuit.chestOf(player);
        long fe = GearPower.cost(chest, GearCost.HUSH);
        if (GearPower.canPay(player, chest, fe)) {
            GearPower.pay(player, chest, fe);
            event.setCanceled(true);
        }
    }

    private static boolean isAStep(Holder<GameEvent> what) {
        return what.is(GameEvent.STEP) || what.is(GameEvent.HIT_GROUND) || what.is(GameEvent.SWIM) || what.is(GameEvent.SPLASH);
    }
}
