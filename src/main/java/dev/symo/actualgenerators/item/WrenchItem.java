package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;
import java.util.Set;

/**
 * A wrench to every other mod: it is in {@code c:tools/wrench} and says what it can do
 * ({@link #ABILITIES}), which is all another mod's block asks before it turns or comes down
 * (Symo, 2026-12-22: "our wrench isnt really compatible with any other mod").
 *
 * <p>A click turns a machine of ours one step round, a crouched click takes it down into the
 * player's inventory with everything it held (Symo's pick, 2026-12-22: "Turn + pick up";
 * {@link MachineBlock#turn}, {@link MachineBlock#takeDown}).
 *
 * <p>A hatch is no machine to it. Crouch-click a hatch with it and the hatch moves things itself -- pulls in, an input hatch;
 * pushes out, an output one -- or stops again. The same flag as the IN or OUT toggle in the
 * hatch's side panel, reachable without opening a window (Symo, 2026-09-09: "when sneak right
 * clicked with a wrench ... it should enable autooutput/autoinput on this side / on/off toggle").
 * A plain click is a click: the hatch opens its window as it always does.
 *
 * <p>Before the block, not after it ({@code onItemUseFirst}): a machine and a hatch open a window
 * on a plain click, so a click on one never reaches an item's {@code useOn}. Another mod's wrench
 * does the same to both ({@code MultiblockEvents.onWrenchClick}).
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.actualgenerators.wrench.hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.wrench.hint.hatch").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return click(context);
    }

    /**
     * What a wrench does to a block of ours, whichever mod made the wrench: PASS for every other
     * block, for a plain click on a hatch and for a player who may not build (adventure mode).
     */
    public static InteractionResult click(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = MachineBlock.clicked(context);
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachineBlock machine) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
                if (player.isShiftKeyDown()) {
                    machine.takeDown(server, pos, state, serverPlayer);
                } else {
                    machine.turn(server, pos, state, serverPlayer);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch
                && hatch.transferKind() != null ? toggle(level, hatch, player) : InteractionResult.PASS;
    }

    /**
     * The IN or OUT switch of the hatch's own window, so whoever may open that window may flip it:
     * a use of the block, not a change of it, and a claim open to use is open to this.
     */
    private static InteractionResult toggle(Level level, HatchBlockEntity hatch, Player player) {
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
