package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.UUID;

/**
 * The linking tool: use it on a pad or an injector that is on no network yet and pick one.
 *
 * <p>One job. On a block with no network the click opens the picker, which lists every network
 * there is and lets a player make a new one with a name. On a block that already has one it opens
 * the block's own window, where the network line does the rest. Holding it draws every pad and
 * injector in view with its network's name, the network's centre, a line from the centre to
 * each pad and the reach, so a base can be read without opening anything; crouching and using
 * it opens the switches for what it draws (client side only, nothing reaches the server). Used
 * on nothing at all it opens the statistics of the network it remembers, from anywhere.
 *
 * <p>The tool remembers the network it last put a block on ({@link ModDataComponents#LAST_NETWORK});
 * its picker offers that one first, framed, and Enter joins it.
 */
public class LinkingToolItem extends Item {

    public LinkingToolItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /**
     * Runs <em>before</em> the block's own right-click, and that is not a detail.
     *
     * <p>Vanilla asks the block first and only falls through to the item when the block passes or
     * the player is crouching. A pad answers "open my window", so a tool that hooked
     * {@code useOn} would only ever be reached by a crouch.
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            if (level.isClientSide) {
                ClientHooks.openOverlayOptions();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        BlockPos pos = MachineBlock.clicked(context);
        BlockEntity target = level.getBlockEntity(pos);
        if (target instanceof LogicPadBlockEntity padBlock) {
            PadFace face = padBlock.faceFor(context.getClickedFace());
            if (face == null) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel serverLevel && context.getPlayer() instanceof ServerPlayer player && Costly.allows(player)) {
                open(player, serverLevel, new LinkedPlace(pos, face.direction()));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (target instanceof EnergyInjectorBlockEntity) {
            if (level instanceof ServerLevel serverLevel && context.getPlayer() instanceof ServerPlayer player && Costly.allows(player)) {
                open(player, serverLevel, new LinkedPlace(pos, null));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /** The picker for a block on no network, the block's own window for one that is on one. */
    private static void open(ServerPlayer player, ServerLevel level, LinkedPlace place) {
        // Asked before the network is: a block whose network was lost is on none from this click of its placer's on.
        if (!place.admits(player)) {
            return;
        }
        if (place.network(level) != null) {
            Windows.openAt(player, place);
        } else {
            NetworkPickerMenu.open(player, level, place);
        }
    }

    /** Crouching and using the tool on nothing in particular: the overlay switches. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) {
                ClientHooks.openOverlayOptions();
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
        if (hand == InteractionHand.OFF_HAND) {
            // The other hand's tool comes along on every click into the air that the first hand has no use for.
            return super.use(level, player, hand);
        }
        if (getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS) {
            // A click on a block that does nothing with it: nobody asked for a window.
            return super.use(level, player, hand);
        }
        UUID network = player.getItemInHand(hand).get(ModDataComponents.LAST_NETWORK.get());
        if (network == null) {
            return super.use(level, player, hand);
        }
        if (player instanceof ServerPlayer serverPlayer && Costly.allows(serverPlayer)) {
            StatisticsMenu.openNetwork(serverPlayer, network, null);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** The network the Linking Tool in the player's hands last put a block on, main hand first; null without one. */
    public static @org.jetbrains.annotations.Nullable UUID remembered(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof LinkingToolItem) {
                return held.get(ModDataComponents.LAST_NETWORK.get());
            }
        }
        return null;
    }

    /** A block went onto {@code network} through the picker: the Linking Tool in the player's hands remembers it. */
    public static void remember(Player player, UUID network) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof LinkingToolItem) {
                held.set(ModDataComponents.LAST_NETWORK.get(), network);
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.actualgenerators.linking_tool.hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.linking_tool.hint.air").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.linking_tool.hint.held").withStyle(ChatFormatting.GRAY));
    }
}
