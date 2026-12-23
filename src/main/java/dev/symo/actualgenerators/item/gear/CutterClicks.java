package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The clicks of an Arc Cutter that a block or a mob answers by itself. A pumpkin, a full hive and a
 * wolf in armour ask the tool in the hand whether it shears and do the rest, and no method of the
 * item's hears of it. So such a click is answered here, after every claim was heard, and paid for.
 * A block of another mod's that asks the same way is served for nothing.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class CutterClicks {
    private CutterClicks() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockThatShears(PlayerInteractEvent.RightClickBlock event) {
        ItemStack cutter = event.getItemStack();
        if (!(event.getEntity() instanceof ServerPlayer player) || !(cutter.getItem() instanceof ArcCutterItem) || player.isSpectator()
                || event.getUseBlock().isFalse() || event.getUseBlock().isDefault() && player.isSecondaryUseActive()) {
            return;
        }
        BlockState state = player.level().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof PumpkinBlock || state.getBlock() instanceof BeehiveBlock
                && state.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS)) {
            return;
        }
        if (!GearPower.works(player, cutter)) {
            ArcCutterItem.refused(true, cutter, player);
            return;
        }
        InteractionResult did = state.useItemOn(new ItemStack(Items.SHEARS), player.level(), player, event.getHand(), event.getHitVec()).result();
        if (ArcCutterItem.paid(did, cutter, player).consumesAction()) {
            CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(player, event.getPos(), cutter);
            event.setCancellationResult(did);
            event.setCanceled(true);
        }
    }

    /** A wolf gives its armour to the shears in its owner's hand. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onWolfInArmour(PlayerInteractEvent.EntityInteract event) {
        ItemStack cutter = event.getItemStack();
        if (!(event.getEntity() instanceof ServerPlayer player) || !(cutter.getItem() instanceof ArcCutterItem) || player.isSpectator()
                || !(event.getTarget() instanceof Wolf wolf) || !wolf.isOwnedBy(player) || !wolf.hasArmor()) {
            return;
        }
        if (!GearPower.works(player, cutter)) {
            ArcCutterItem.refused(true, cutter, player);
            return;
        }
        // The wolf asks the hand, and in creative the cutter in it may have nothing left to shear with.
        player.setItemInHand(event.getHand(), new ItemStack(Items.SHEARS));
        InteractionResult did;
        try {
            did = wolf.interact(player, event.getHand());
        } finally {
            player.setItemInHand(event.getHand(), cutter);
        }
        if (did.consumesAction()) {
            if (!wolf.hasArmor()) {
                ArcCutterItem.paid(did, cutter, player);
            }
            event.setCancellationResult(did);
            event.setCanceled(true);
        }
    }
}
