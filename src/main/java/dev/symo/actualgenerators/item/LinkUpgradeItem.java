package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/**
 * What a network's reach is made of: the Link Range Upgrade and the Unbound Link Card, which go in
 * an Energy Injector and count for every pad on its network ({@code logistics/LinkReach}). The card
 * gives infinite range and every dimension.
 *
 * <p>Separate from {@link UpgradeItem} on purpose: the four machine upgrades change how a machine
 * works, these change how far a network reaches. It goes in the way a machine upgrade does, crouch
 * and use it on the injector: range upgrades fill their slot up to what an injector counts, the
 * card goes in once a network. Used on a pad it says where it goes instead.
 */
public class LinkUpgradeItem extends Item {

    public LinkUpgradeItem(Properties properties) {
        super(properties);
    }

    /**
     * Crouch and use on an injector to fit it. Never plain use: an injector opens its window on a
     * plain click, so the item is only ever asked on a crouch.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = MachineBlock.clicked(context);
        if (player == null || !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity) {
            // Reach is the network's now; a player who fitted pads before is told where it went.
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("item.actualgenerators.link_upgrade.on_pad")
                        .withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !LinkNetworkManager.admits(serverPlayer, injector)) {
            return InteractionResult.CONSUME;
        }

        ItemStack held = context.getItemInHand();
        int slot = held.is(ModItems.UNBOUND_LINK_CARD.get()) ? EnergyInjectorBlockEntity.SLOT_CARD
                : EnergyInjectorBlockEntity.SLOT_RANGE;
        ItemStackHandler upgrades = injector.linkUpgrades();
        if (!upgrades.isItemValid(slot, held)) {
            // Only the card is ever refused: another injector on the network already has one.
            player.displayClientMessage(Component.translatable("item.actualgenerators.unbound_link_card.taken")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        int moved = held.getCount() - upgrades.insertItem(slot, held.copy(), true).getCount();
        if (moved <= 0) {
            player.displayClientMessage(Component.translatable("item.actualgenerators.link_upgrade.full")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        // Out of the hand first, as with every upgrade ({@link UpgradeItem}).
        upgrades.insertItem(slot, held.split(moved), false);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.4F);
        player.displayClientMessage(Component.translatable("item.actualgenerators.upgrade.installed",
                Numbers.sent(moved), Numbers.sent(upgrades.getStackInSlot(slot).getCount()), Numbers.sent(upgrades.getSlotLimit(slot))), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Fits.line(Fits.ofReach()).copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.link_upgrade.install_hint").withStyle(ChatFormatting.GRAY));
    }
}
