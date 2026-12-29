package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Long Reach module: the game's own reach for blocks, a few farther; the server asks the same number. Paid for is a block
 * the player's own hand built or broke from beyond where it reaches without. What a drill takes along, or a machine that builds
 * in the player's name, was clicked by nobody and costs nothing here.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class LongReach {
    private LongReach() {
    }

    static void refresh(ServerPlayer player) {
        ItemStack chest = ArcSuit.chestOf(player);
        boolean reaches = ArcSuit.works(player, GearModule.LONG_REACH) && GearPower.canPay(player, chest, GearPower.cost(chest, GearCost.REACH));
        ArcSuit.set(player, Attributes.BLOCK_INTERACTION_RANGE, reaches ? GearStats.longReachBlocks() : 0, AttributeModifier.Operation.ADD_VALUE);
    }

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

    private static void pay(ServerPlayer player, Wearer wearer) {
        wearer.far = null;
        ItemStack chest = ArcSuit.chestOf(player);
        GearPower.pay(player, chest, GearPower.cost(chest, GearCost.REACH));
        refresh(player);
    }
}
