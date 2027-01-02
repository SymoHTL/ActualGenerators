package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.WorldThing;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A Filter used on a mob by a sneaking player lists it, for an Arc Pylon. Asked before the mob is, which would sit down or
 * open its trades; a click that misses the mob stays what it was, the Filter's window.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class FilterClicks {
    private FilterClicks() {
    }

    /** On both sides: the player's own game would open the Filter next if it did not know that the click is spent. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onMob(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (!(held.getItem() instanceof FilterItem) || !player.isSecondaryUseActive() || player.isSpectator()
                || !(event.getTarget() instanceof LivingEntity mob) || mob instanceof ArmorStand) {
            return;
        }
        event.setCancellationResult(FilterItem.learns(player, held, mob.blockPosition(), WorldThing.entryOf(mob.getType()), mob.getType().getDescription()));
        event.setCanceled(true);
    }
}
