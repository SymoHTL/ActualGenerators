package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.storage.KeepsContents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A wall block in the hand takes the place of the one that was clicked and hands that one back: what a hatch and a
 * Storage Ring do on a sneak-click. A plain click puts the block against the wall the way any block goes against any
 * other; taking the clicked one's place is the other way round, and that is what sneaking means everywhere else here.
 */
public final class WallSwap {
    private WallSwap() {
    }

    /** Who stands round the clicked block and does not take the held one there, as the line over the hotbar says it; null for nobody. */
    @FunctionalInterface
    public interface Refusal {
        @Nullable Component at(ServerLevel level, BlockPos pos);
    }

    /**
     * Swaps the held block for the clicked one, or passes where this is no such click.
     *
     * @param swappable whether the clicked block is one that may be exchanged
     * @param placed    the held block as it is to stand there
     */
    public static InteractionResult onSneakClick(ItemStack stack, UseOnContext context, boolean swappable, BlockState placed, Refusal refusal) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState there = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (!swappable || there.is(placed.getBlock()) || player == null || !player.isShiftKeyDown() || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer taker)) {
            return InteractionResult.PASS;
        }
        Component refused = refusal.at(taker.serverLevel(), pos);
        if (refused != null) {
            player.displayClientMessage(refused, true);
            return InteractionResult.FAIL;
        }
        // A swap is a break and a place by this player, and a claim mod hears both: the break
        // first, while nothing has changed yet, so a refusal leaves the wall as it was.
        ServerLevel server = taker.serverLevel();
        AsPlayer.Break asked = AsPlayer.breaking(server, taker, pos, there);
        asked.sayWhyNot(taker);
        if (asked != AsPlayer.Break.MINE) {
            return InteractionResult.FAIL;
        }
        BlockEntity was = level.getBlockEntity(pos);
        ItemStack old = MultiblockControllerBlockEntity.asItem(there, was);
        boolean stands;
        try {
            stands = AsPlayer.swap(server, taker, pos, placed);
        } catch (Throwable thrown) {
            // A neighbour of another mod threw as it heard of it: the old block is out of the world by then, and the new one may stand.
            if (level.getBlockState(pos).is(placed.getBlock())) {
                layDown(level, pos, player, stack);
            }
            giveBack(player, old);
            throw thrown;
        }
        if (!stands) {
            // The break was allowed and the place is not: the old block came off the way a
            // pickaxe takes it (its slots on the floor, its tank on its item), the held one
            // stays in hand and the spot stays empty. Never the old block back: its slots are
            // already on the floor, and restoring them would make them twice.
            giveBack(player, old);
            player.displayClientMessage(Component.translatable("message.actualgenerators.build.refused"), true);
            return InteractionResult.FAIL;
        }
        layDown(level, pos, player, stack);
        SoundType sound = placed.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        giveBack(player, old);
        return InteractionResult.CONSUME;
    }

    /** What the block carried comes with it, as when it is placed, and it is out of the hand. */
    private static void layDown(Level level, BlockPos pos, Player player, ItemStack stack) {
        BlockEntity now = level.getBlockEntity(pos);
        if (now != null) {
            now.applyComponentsFromItemStack(stack);
            now.setChanged();
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (player instanceof ServerPlayer there) {
            MachineRun.placed(there, pos, level.getBlockState(pos).getBlock());
        }
    }

    private static void giveBack(Player player, ItemStack old) {
        if (player.getAbilities().instabuild && !KeepsContents.holds(old)) {
            return;
        }
        // Not Inventory.add: in creative that takes what has no room and it is gone.
        player.getInventory().placeItemBackInInventory(old);
    }
}
