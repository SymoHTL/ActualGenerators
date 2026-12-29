package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Keeps the Servo's speed out of the field of view while the leggings say so ({@link ArcSuit#steadiesTheView}). Asked once a tick. */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
final class ServoView {
    private ServoView() {
    }

    @SubscribeEvent
    static void onFieldOfView(ComputeFovModifierEvent event) {
        float steadies = ArcSuit.steadiesTheView(event.getPlayer());
        if (steadies != 1) {
            // What there is by now has the game's "FOV Effects" slider in it, and maybe what another mod made of it.
            float effects = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
            float whole = event.getFovModifier();
            event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(effects, 1, whole * steadies) / Mth.lerp(effects, 1, whole));
        }
    }
}
