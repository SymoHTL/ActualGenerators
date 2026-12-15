package dev.symo.actualgenerators.machine.multiblock;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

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
        // A swap is a break and a place by this player, and a claim mod hears both: the break
        // first, while nothing has changed yet, so a refusal leaves the wall as it was.
        if (CommonHooks.fireBlockBreak(level, taker.gameMode.getGameModeForPlayer(), taker, pos, there).isCanceled()) {
            return InteractionResult.FAIL;
        }
        BlockEntity was = level.getBlockEntity(pos);
        ItemStack old = MultiblockControllerBlockEntity.asItem(there, was);
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState placed = getBlock().defaultBlockState()
                .setValue(HatchBlock.FACING, player.getDirection().getOpposite());
        level.setBlock(pos, placed, Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(player, snapshot, context.getClickedFace())) {
            // The break was allowed and the place is not: the old block came off the way a
            // pickaxe takes it (its slots on the floor, its tank on its item), the held hatch
            // stays in hand and the spot stays empty. Never the snapshot back: its slots are
            // already on the floor, and restoring them would make them twice.
            level.removeBlock(pos, false);
            giveBack(player, old);
            return InteractionResult.FAIL;
        }
        SoundType sound = placed.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        giveBack(player, old);
        return InteractionResult.CONSUME;
    }

    private static void giveBack(Player player, ItemStack old) {
        if (player.getAbilities().instabuild) {
            return;
        }
        if (!player.getInventory().add(old)) {
            player.drop(old, false);
        }
    }
}
