package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.PortFace;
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
 * An upgrade that goes in a Logic Port rather than in a machine: the Link Range Upgrade and the
 * Unbound Link Card.
 *
 * <p>Separate from {@link UpgradeItem} on purpose: a port has no speed, no batch and no buffer, so
 * the four machine upgrades mean nothing in one, and a slot that accepted them and did nothing
 * would be a lie. It goes in the way a machine upgrade does, crouch and use it on the pad (Symo's
 * pick 9, {@code design/pad-window.md}): range upgrades fill their slot up to what a pad counts,
 * the card goes in once a network, and a labelled pad hands the change on to every pad wearing
 * the label, as a drop into the window's slot does.
 */
public class LinkUpgradeItem extends Item {

    public LinkUpgradeItem(Properties properties) {
        super(properties);
    }

    /**
     * Crouch and use on a pad to fit it. Never plain use: a pad opens its window on a plain click,
     * so the item is only ever asked on a crouch.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !player.isSecondaryUseActive()
                || !(level.getBlockEntity(pos) instanceof LinkPortBlockEntity port)) {
            return InteractionResult.PASS;
        }
        PortFace face = port.faceFor(context.getClickedFace());
        if (face == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !LinkNetworkManager.admits(serverPlayer, face.networkId())) {
            return InteractionResult.CONSUME;
        }

        ItemStack held = context.getItemInHand();
        int slot = held.is(ModItems.UNBOUND_LINK_CARD.get()) ? PortFace.SLOT_CARD : PortFace.SLOT_RANGE;
        ItemStackHandler upgrades = face.upgradeHandler();
        if (!upgrades.isItemValid(slot, held)) {
            // Only the card is ever refused: its network already has one.
            player.displayClientMessage(Component.translatable("item.actualgenerators.unbound_link_card.taken")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        int moved = held.getCount() - upgrades.insertItem(slot, held.copy(), false).getCount();
        if (moved <= 0) {
            player.displayClientMessage(Component.translatable("item.actualgenerators.link_upgrade.full")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        // Out of the hand before the label is published, so the other pads take theirs from what is left.
        held.shrink(moved);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.4F);
        Component installed = Component.translatable("item.actualgenerators.upgrade.installed",
                moved, upgrades.getStackInSlot(slot).getCount(), upgrades.getSlotLimit(slot));
        player.displayClientMessage(LinkNetworkManager.changedByHand(face, serverPlayer, installed), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.link_upgrade.install_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
