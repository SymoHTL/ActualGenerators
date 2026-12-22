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
import net.neoforged.neoforge.common.ItemAbility;

import java.util.Set;


/**
 * A wrench to every other mod: it is in {@code c:tools/wrench} and says what it can do
 * ({@link #ABILITIES}), which is all another mod's block asks before it turns or comes down.
 *
 *
 * <p>Before the block, not after it ({@code onItemUseFirst}): a hatch opens a window on a plain
 * click, so a click on one never reaches an item's {@code useOn}. Another mod's wrench does the
 * same to a hatch ({@code MultiblockEvents.onWrenchClick}).
 */
public class WrenchItem extends Item {
    /** By name, since the mods that ask made them up: a wrench, one that turns a block, one that takes it down. */
    private static final Set<ItemAbility> ABILITIES = Set.of(ItemAbility.get("wrench"),
            ItemAbility.get("wrench_rotate"), ItemAbility.get("wrench_dismantle"));

    public WrenchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ABILITIES.contains(ability) || super.canPerformAction(stack, ability);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return clickAHatch(context);
    }

    /** What a wrench does to a hatch, whichever mod made it: PASS for a plain click and for any other block. */
    public static InteractionResult clickAHatch(UseOnContext context) {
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
