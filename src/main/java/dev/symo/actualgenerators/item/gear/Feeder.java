package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.menu.InventoryNews;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Feeder module: eats out of the wearer's inventory, the way a hand does. Of what fits whole it takes the largest, and
 * never anything one eats for another reason than hunger, or that harms.
 */
final class Feeder {
    private Feeder() {
    }

    /** Once a second, and nothing is looked at while the wearer is full. */
    static void pass(ServerPlayer player, ItemStack chest) {
        if (!player.getFoodData().needsFood() || player.isUsingItem() || player.hasInfiniteMaterials() || player.isSpectator()
                || !ArcSuit.works(player, GearModule.FEEDER)) {
            return;
        }
        long fe = GearPower.cost(chest, GearCost.FEED);
        int slot = GearPower.canPay(player, chest, fe) ? best(player) : -1;
        if (slot >= 0) {
            GearPower.pay(player, chest, fe);
            eat(player, slot);
        }
    }

    private static int best(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int best = -1;
        FoodProperties most = null;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            FoodProperties food = fits(player, inventory.getItem(slot));
            if (food != null && (most == null || food.nutrition() > most.nutrition()
                    || food.nutrition() == most.nutrition() && food.saturation() > most.saturation())) {
                best = slot;
                most = food;
            }
        }
        return best;
    }

    private static @Nullable FoodProperties fits(ServerPlayer player, ItemStack stack) {
        FoodProperties food = stack.isEmpty() ? null : stack.getFoodProperties(player);
        return food != null && food.nutrition() > 0 && food.nutrition() <= FoodConstants.MAX_FOOD - player.getFoodData().getFoodLevel()
                && !food.canAlwaysEat() && !player.getCooldowns().isOnCooldown(stack.getItem())
                && food.effects().stream().noneMatch(may -> may.effect().getEffect().value().getCategory() == MobEffectCategory.HARMFUL) ? food : null;
    }

    /** One of it, with the sound, the event and whatever is left of it, a bowl or a bottle, where it lay. */
    private static void eat(ServerPlayer player, int slot) {
        ItemStack there = player.getInventory().getItem(slot);
        InventoryNews news = InventoryNews.ofThePress(player);
        ItemStack one = news.take(stack -> stack == there, 1);
        ItemStack before = one.copy();
        news.giveBack(EventHooks.onItemUseFinish(player, before, 0, one.finishUsingItem(player.level(), player)), slot);
    }
}
