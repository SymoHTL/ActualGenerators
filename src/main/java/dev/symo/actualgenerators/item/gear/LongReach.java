package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Long Reach module: the game's own reach for blocks and for mobs, a few blocks farther; the server asks the same two
 * numbers. Paid for is a block the player's own hand built or broke, and a mob it hit or used, from beyond where it reaches
 * without. What a drill takes along, or a machine that builds in the player's name, was clicked by nobody and costs nothing
 * here; opening something costs nothing either.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class LongReach {
    private LongReach() {
    }

    static void refresh(ServerPlayer player) {
        ItemStack chest = ArcSuit.chestOf(player);
        boolean reaches = ArcSuit.works(player, GearModule.LONG_REACH) && GearPower.canPay(player, chest, GearPower.cost(chest, GearCost.REACH));
        int more = reaches ? GearStats.longReachBlocks() : 0;
        ArcSuit.set(player, Attributes.BLOCK_INTERACTION_RANGE, more, AttributeModifier.Operation.ADD_VALUE);
        ArcSuit.set(player, Attributes.ENTITY_INTERACTION_RANGE, more, AttributeModifier.Operation.ADD_VALUE);
    }

    // ---- blocks

    private static void clicked(Player clicks, BlockPos pos) {
        if (!(clicks instanceof ServerPlayer player)) {
            return;
        }
        double more = ArcSuit.given(player, Attributes.BLOCK_INTERACTION_RANGE);
        Wearer wearer = more > 0 ? Wearer.of(player) : Wearer.known(player);
        if (wearer != null) {
            double own = player.blockInteractionRange() - more;
            wearer.far = more > 0 && new AABB(pos).distanceToSqr(player.getEyePosition()) > own * own ? pos.immutable() : null;
            wearer.farAt = CarriedClock.now(player);
        }
    }

    @SubscribeEvent
    static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        clicked(event.getEntity(), event.getPos());
    }

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        clicked(event.getEntity(), event.getPos());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        Wearer wearer = event.getPlayer() instanceof ServerPlayer player ? Wearer.known(player) : null;
        if (wearer != null && event.getPos().equals(wearer.far)) {
            pay((ServerPlayer) event.getPlayer(), wearer);
        }
    }

    /** What is built stands in the block that was clicked, or against it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Wearer.known(player) instanceof Wearer wearer
                && wearer.far != null && wearer.farAt == CarriedClock.now(player) && wearer.far.distManhattan(event.getPos()) <= 1) {
            pay(player, wearer);
        }
    }

    // ---- mobs

    /** The player's hand goes out to somebody: remembered where only the module reaches them. */
    private static void goesOutTo(Player clicks, Entity target) {
        if (!(clicks instanceof ServerPlayer player)) {
            return;
        }
        double more = ArcSuit.given(player, Attributes.ENTITY_INTERACTION_RANGE);
        Wearer wearer = more > 0 ? Wearer.of(player) : Wearer.known(player);
        if (wearer != null) {
            double own = player.entityInteractionRange() - more;
            boolean far = more > 0 && target.getBoundingBox().distanceToSqr(player.getEyePosition()) >= own * own;
            wearer.farMob = far ? (target instanceof PartEntity<?> part ? part.getParent() : target).getId() : Wearer.NOBODY;
            wearer.farMobAt = CarriedClock.now(player);
        }
    }

    /** What the player hits now is hit by something they threw or shot, however near it is. */
    static void notByHand(ServerPlayer player) {
        if (Wearer.known(player) instanceof Wearer wearer) {
            wearer.farMob = Wearer.NOBODY;
        }
    }

    private static boolean wentOutTo(Wearer wearer, ServerPlayer player, Entity mob) {
        return wearer.farMob == mob.getId() && wearer.farMobAt == CarriedClock.now(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onAttack(AttackEntityEvent event) {
        goesOutTo(event.getEntity(), event.getTarget());
    }

    /** A hit that something kept off, or that came too soon after another one, hurt nobody and costs nothing. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getSource().getDirectEntity() instanceof ServerPlayer player && Wearer.known(player) instanceof Wearer wearer
                && wentOutTo(wearer, player, event.getEntity())) {
            pay(player, wearer);
        }
    }

    /** The game says nothing when a lead is attached, so that is paid here: it will be, once nobody forbids the click. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onUse(PlayerInteractEvent.EntityInteract event) {
        goesOutTo(event.getEntity(), event.getTarget());
        if (event.getEntity() instanceof ServerPlayer player && Wearer.known(player) instanceof Wearer wearer && event.getItemStack().is(Items.LEAD)
                && event.getTarget() instanceof Mob mob && wentOutTo(wearer, player, mob) && mob.canHaveALeashAttachedToIt()) {
            pay(player, wearer);
        }
    }

    /** Fed, milked, mounted, traded with: the game says so once a click on a mob did something. */
    @SubscribeEvent
    static void onUsed(VanillaGameEvent event) {
        if (event.getVanillaEvent().is(GameEvent.ENTITY_INTERACT) && event.getCause() instanceof ServerPlayer player
                && Wearer.known(player) instanceof Wearer wearer && wearer.farMob != Wearer.NOBODY && wearer.farMobAt == CarriedClock.now(player)) {
            pay(player, wearer);
        }
    }

    private static void pay(ServerPlayer player, Wearer wearer) {
        wearer.far = null;
        wearer.farMob = Wearer.NOBODY;
        ItemStack chest = ArcSuit.chestOf(player);
        GearPower.pay(player, chest, GearPower.cost(chest, GearCost.REACH));
        refresh(player);
    }
}
