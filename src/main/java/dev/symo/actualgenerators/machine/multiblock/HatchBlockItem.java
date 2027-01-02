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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A hatch in the hand: used on a casing or on a hatch of another kind, it takes that block's
 * place and hands the old block back, so a wall is built plain and given its doors afterwards
 * without breaking anything. Anywhere else it is a block like any other.
 *
 * <p>The swap is a CROUCH-click. A plain click puts the hatch against the casing the way any
 * block goes against any other; taking the clicked block's place instead is the other way round,
 * and that is what a crouch means everywhere else here.
 *
 * <p>Before the block, not after it: a hatch opens the controller's window on a plain click, so
 * a click on one would never reach an item's {@code useOn}.
 */
public class HatchBlockItem extends BlockItem {
    public HatchBlockItem(HatchBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState there = level.getBlockState(pos);
        boolean swappable = there.getBlock() instanceof MultiblockCasingBlock || there.getBlock() instanceof HatchBlock;
        if (!swappable || there.is(getBlock())) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        // Crouch, not a plain click: a plain click with a hatch in hand places it against the
        // casing like any other block, which is what a player building a wall means by it.
        // Swapping the block they clicked is the other way round, so it wears the other gesture.
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer taker)) {
            return InteractionResult.PASS;
        }
        HatchBlock held = (HatchBlock) getBlock();
        MultiblockControllerBlockEntity noDoor = MultiblockControllerBlockEntity.whoTakesNoHatchAt(taker.serverLevel(), pos, held);
        if (noDoor != null) {
            // The heating coil, the glass wall, a fluid hatch in a vault: the swap would bring down what stands.
            player.displayClientMessage(noDoor.acceptsHatch(held.kind(), held.direction())
                    ? Component.translatable("message.actualgenerators.hatch.not_here", noDoor.getBlockState().getBlock().getName())
                    : Component.translatable("message.actualgenerators.hatch.not_this_kind", held.getName()), true);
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
        BlockState placed = getBlock().defaultBlockState()
                .setValue(HatchBlock.FACING, player.getDirection().getOpposite());
        boolean stands;
        try {
            stands = AsPlayer.swap(server, taker, pos, placed);
        } catch (Throwable thrown) {
            // A neighbour of another mod threw as it heard of it: the old hatch is out of the world by then, and the new one may stand.
            if (level.getBlockState(pos).is(getBlock())) {
                layDown(level, pos, player, stack);
            }
            giveBack(player, old);
            throw thrown;
        }
        if (!stands) {
            // The break was allowed and the place is not: the old block came off the way a
            // pickaxe takes it (its slots on the floor, its tank on its item), the held hatch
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

    /** What the hatch carried comes with it, as when it is placed, and it is out of the hand. */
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
