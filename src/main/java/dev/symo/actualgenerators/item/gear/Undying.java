package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The Undying Module: whatever would kill its wearer leaves them with a few hearts, for a quarter of the crystal and
 * once a minute.
 *
 * <p>It goes the way of the game's own Totem of Undying, which causes the least trouble with other mods: the same
 * effects go and come, whoever forbids a Totem forbids it too, and what goes past a Totem goes past it, which is the
 * void, /kill and a death that no blow brought. Only it is asked first, before the blow is off the health, so one in
 * a hand, or in a slot another mod gives, is never asked.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class Undying {
    /** What tells everybody who sees the player to show and play a Totem that is used up. */
    private static final byte LIKE_A_TOTEM = 35;

    private Undying() {
    }

    /** Whether it saves this player from a death by this, now. Whoever hears of a Totem that is used is asked about this one as well. */
    private static boolean savesFrom(ServerPlayer player, DamageSource source) {
        ItemStack chest = ArcSuit.chestOf(player);
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && ArcSuit.works(player, GearModule.SHIELD) && restTicks(player) == 0
                && GearPower.canPay(player, chest, GearPower.cost(chest, GearCost.UNDYING))
                && CommonHooks.onLivingUseTotem(player, source, new ItemStack(Items.TOTEM_OF_UNDYING), InteractionHand.MAIN_HAND);
    }

    /** How much longer it rests for this player, whichever chestplate they have on. */
    static long restTicks(Player player) {
        UndyingRest rest = player.getExistingDataOrNull(ModAttachments.UNDYING_REST);
        return rest == null ? 0 : rest.ticksLeft();
    }

    /** The same in whole seconds, for a window. */
    public static int restSeconds(Player player) {
        return (int) Math.ceilDiv(restTicks(player), 20L);
    }

    /**
     * Takes a blow that would kill for all the wearer has on, whole and for its own price: a suit that first pays for its share of
     * a blow that kills all the same would stand there empty. So there is no death for anybody to hear, to count or to dig a
     * grave for: the game plays its sound first and asks whether one dies afterwards.
     */
    static boolean takes(ServerPlayer player, LivingDamageEvent.Pre event) {
        if (!savesFrom(player, event.getSource())) {
            return false;
        }
        event.setNewDamage(0);
        player.setAbsorptionAmount(0);
        save(player);
        return true;
    }

    /** A blow that somebody made a deadly one after the suit was asked: before the ones who count deaths, after those who forbid them. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && struckNow(player) && savesFrom(player, event.getSource())) {
            event.setCanceled(true);
            save(player);
        }
    }

    private static boolean struckNow(ServerPlayer player) {
        Wearer wearer = Wearer.known(player);
        return wearer != null && wearer.struckAt == CarriedClock.now(player);
    }

    /** More hearts than a Totem leaves and no flames, and for the rest what it does ({@code LivingEntity.checkTotemDeathProtection}). */
    private static void save(ServerPlayer player) {
        player.setHealth(GearStats.undyingHealth());
        player.clearFire();
        player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.setData(ModAttachments.UNDYING_REST, UndyingRest.of(player, GearStats.undyingRestTicks()));
        ItemStack chest = ArcSuit.chestOf(player);
        GearPower.pay(player, chest, GearPower.cost(chest, GearCost.UNDYING));
        player.level().broadcastEntityEvent(player, LIKE_A_TOTEM);
        player.displayClientMessage(Component.translatable("message.actualgenerators.gear.undying", Numbers.sent(restSeconds(player))), true);
    }

    /**
     * Until 2026-12-29 the module gave yellow hearts, with room of its own for them. Whoever left the world with some has them
     * back and the room not: what there is no room for goes. Somebody else's always have theirs.
     */
    static void dropOldHearts(ServerPlayer player) {
        if (player.getAbsorptionAmount() > player.getMaxAbsorption()) {
            player.setAbsorptionAmount(player.getMaxAbsorption());
        }
    }
}
