package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * A tier of the block itself: iron, gold, diamond, netherite, ultimate. One goes into a machine or
 * a pad and the block is a better block, Mekanism's installer by another name.
 *
 * <p>In a machine it multiplies speed and batch at the same FE per operation, which is exactly
 * what a speed upgrade does not do. In a pad it is the rate per kind (items a second in the config,
 * shown a tick like mB and FE). The numbers are config, read through {@link MachineTier}.
 *
 * <p>Crouch and use it on the block, the way the other upgrades go in: a higher tier swaps in and
 * hands the fitted one back, a lower or equal one is refused. Every pad wearing the same label gets
 * the same, out of the player's inventory ({@link LinkNetworkManager#publishTier}). Generators refuse
 * every tier, since they have no fuel to trade for the speed and a free multiplier on FE is not a tier,
 * it is a bug.
 */
public class TierUpgradeItem extends Item {
    private final MachineTier tier;

    public TierUpgradeItem(MachineTier tier, Properties properties) {
        super(properties.stacksTo(16));
        this.tier = tier;
    }

    public MachineTier tier() {
        return tier;
    }

    /** The tier of whatever sits in a tier slot: none for an empty slot or anything else. */
    public static MachineTier tierOf(ItemStack stack) {
        return stack.getItem() instanceof TierUpgradeItem item ? item.tier : MachineTier.NONE;
    }

    /** "2" rather than "2.0", "1.5" as it is. */
    public static String multiplier(double value) {
        return dev.symo.actualgenerators.Numbers.multiplier(value);
    }

    /** Where a tier goes in a block: the handler and the slot in it, and the pad when it is one. */
    private record TierSlot(ItemStackHandler handler, int slot, @Nullable PadFace pad) {
    }

    private static @Nullable TierSlot tierSlotAt(Level level, BlockPos pos, Direction clickedFace) {
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine.acceptsTier() ? new TierSlot(machine.tierSlot(), 0, null) : null;
        }
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            PadFace face = padBlock.faceFor(clickedFace);
            return face == null ? null : new TierSlot(face.upgradeHandler(), PadFace.SLOT_TIER, face);
        }
        return null;
    }

    /**
     * Crouch and use on a machine or a pad to install it. Never plain use: every block of ours
     * opens a window on a plain click, so the item is only ever asked on a crouch.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = MachineBlock.clicked(context);
        if (player == null || !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        TierSlot target = tierSlotAt(level, pos, context.getClickedFace());
        MachineBlockEntity machine = level.getBlockEntity(pos) instanceof MachineBlockEntity found ? found : null;
        if (target == null && machine == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (machine != null && !machine.letsIn(player)) {
            return InteractionResult.CONSUME;
        }
        if (target == null) {
            player.displayClientMessage(Component.translatable("item.actualgenerators.tier_upgrade.refused").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        // A pad on a network is its players' alone, as its window is.
        ServerPlayer serverPlayer = player instanceof ServerPlayer server ? server : null;
        if (target.pad() != null && (serverPlayer == null || !LinkNetworkManager.admits(serverPlayer, target.pad()))) {
            return InteractionResult.CONSUME;
        }

        ItemStack held = context.getItemInHand();
        ItemStack fitted = target.handler().getStackInSlot(target.slot());
        if (!tier.isAbove(tierOf(fitted))) {
            player.displayClientMessage(Component.translatable("item.actualgenerators.tier_upgrade.lower",
                    tierOf(fitted).displayName()).withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        if (!target.handler().isItemValid(target.slot(), held)) {
            player.displayClientMessage(Component.translatable("item.actualgenerators.tier_upgrade.refused")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        ItemStack old = fitted.copy();
        try {
            // Out of the hand first and the old one back whatever happens: a neighbour of another mod may throw as it hears of the block.
            target.handler().setStackInSlot(target.slot(), held.split(1));
        } finally {
            // No slot packet of its own: the player's inventory window sends what changed on its next
            // broadcast, as it does for what a pasted card gives back.
            PadSnapshot.giveBack(player, old);
        }
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.6F);
        int without = 0;
        if (target.pad() != null) {
            // The other pads wearing its label get the same, now that this one has it and the hand is a tier short.
            LinkNetworkManager manager = LinkNetworkManager.get(serverPlayer.serverLevel().getServer());
            manager.publishTier(target.pad(), player);
            without = manager.padsOfAnotherTier(target.pad());
        }
        player.displayClientMessage(without == 0
                ? Component.translatable("item.actualgenerators.tier_upgrade.installed", tier.displayName())
                : Component.translatable(Counted.key("item.actualgenerators.tier_upgrade.installed.label", without), tier.displayName(), Numbers.sent(without)), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (flag.hasShiftDown()) {
            return;
        }
        tooltip.add(Component.translatable("item.actualgenerators.tier_upgrade.tooltip",
                multiplier(tier.speedMultiplier()), Numbers.sent(tier.batchMultiplier()),
                // Per tick, as the pad window says it and as is usual in the game.
                PadWindowText.rate(tier.linkRate(TransferKind.ITEM) / 20.0),
                PadWindowText.compact(tier.linkRate(TransferKind.FLUID)),
                PadWindowText.compact(tier.linkRate(TransferKind.ENERGY))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.tier_upgrade.tooltip.area", Numbers.sent(AreaMachineBlockEntity.edge(tier)),
                Numbers.sent(AreaMachineBlockEntity.atOnce(tier)))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Fits.line(Fits.ofTiers()).copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.tier_upgrade.hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Fits.hint().copy().withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(PictureRows.machines(Fits.ofTiers()));
    }
}
