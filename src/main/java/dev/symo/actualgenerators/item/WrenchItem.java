package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;


/**
 * Crouch-click a hatch with it and the hatch moves things itself -- pulls in, an input hatch;
 * pushes out, an output one -- or stops again. The same flag as the IN or OUT toggle in the
 * hatch's side panel, reachable without opening a window (Symo, 2026-09-09: "when sneak right
 * clicked with a wrench ... it should enable autooutput/autoinput on this side / on/off toggle").
 * A plain click is a click: the hatch opens its window as it always does.
 *
 * <p>Before the block, not after it ({@code onItemUseFirst}): a hatch opens a window on a plain
 * click, so a click on one never reaches an item's {@code useOn}.
 */
public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) || hatch.transferKind() == null) {
            return InteractionResult.PASS;
        }
        if (!level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        boolean on = hatch.toggleAuto();
        Component way = Component.translatable("gui.actualgenerators.hatch." + hatch.direction().id());
        player.displayClientMessage(Component.translatable(
                on ? "message.actualgenerators.wrench.on" : "message.actualgenerators.wrench.off", way), true);
        return InteractionResult.CONSUME;
    }
}
