package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.network.Costly;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Properties;

/** A Containment Cell in the hand. Used while looking at a loose black hole it closes around it, and it goes nowhere else. */
public class ContainmentCellItem extends BlockItem {
    /** From as far away as a hole pulls by default, in blocks. */
    public static final double WITHIN = 24;

    public ContainmentCellItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return context.getPlayer() == null ? InteractionResult.FAIL : close(context.getLevel(), context.getPlayer(), context.getItemInHand());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        return new InteractionResultHolder<>(close(level, player, held), held);
    }

    /** It is no block to be set somewhere: a machine that places what it is given places none. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        return InteractionResult.FAIL;
    }

    private static InteractionResult close(Level level, Player player, ItemStack held) {
        BlackHoleEntity hole = BlackHoles.lookedAt(player, WITHIN);
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer catcher)) {
            return hole == null ? InteractionResult.PASS : InteractionResult.SUCCESS;
        }
        if (!Costly.allows(catcher)) {
            return InteractionResult.FAIL;
        }
        Component whyNot = hole == null ? Component.translatable("message.actualgenerators.containment_cell.no_hole") : whyNot(server, catcher, hole);
        if (whyNot != null) {
            player.displayClientMessage(whyNot, true);
            return InteractionResult.FAIL;
        }
        hole.caughtBy(catcher.getUUID(), player.getDirection().getOpposite(), held);
        held.consume(1, player);
        return InteractionResult.CONSUME;
    }

    /** Why it does not close around this hole, or null. */
    private static @Nullable Component whyNot(ServerLevel level, ServerPlayer player, BlackHoleEntity hole) {
        if (hole.isBeingCaught()) {
            return Component.translatable("message.actualgenerators.containment_cell.already");
        }
        if (hole.mass().size() > ServerConfig.valueOr(ServerConfig.CELL_HOLDS_AT_MOST, 80.0)) {
            return Component.translatable("message.actualgenerators.containment_cell.too_large");
        }
        return Catching.whyBlocked(level, player, hole.blockPosition());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.actualgenerators.containment_cell.hint").withStyle(ChatFormatting.GRAY));
    }
}
