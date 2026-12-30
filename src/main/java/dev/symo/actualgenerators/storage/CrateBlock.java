package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * One kind of item, a great deal of it. On its own it is a drawer: a click with items puts them
 * in, an empty hand takes a stack out, a crouched one only asks what is in it, and pipes and pads
 * reach it from every side. In a Depot that stands it is one of the Depot's, whose doors are the
 * only way in.
 */
public class CrateBlock extends MultiblockCasingBlock implements EntityBlock, KeepsContents {
    public static final String SURFACE = "crate";
    /** How full its window shows it: nothing, some, more than a third, more than two thirds. */
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 3);

    public CrateBlock(Properties properties) {
        super(properties, SURFACE);
        registerDefaultState(defaultBlockState().setValue(FILL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILL);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrateBlockEntity(pos, state);
    }

    @Override
    public DataComponentType<?> contents() {
        return ModDataComponents.CRATE.get();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        KeepsContents.dropWhereNoLootIs(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || state.getValue(FORMED) || hand != InteractionHand.MAIN_HAND
                || !(level.getBlockEntity(pos) instanceof CrateBlockEntity crate)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        int taken = crate.insert(stack, stack.getCount(), false);
        if (taken > 0) {
            stack.shrink(taken);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        player.displayClientMessage(taken > 0 ? crate.says() : crate.saysWhyNot(stack), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(FORMED) || !(level.getBlockEntity(pos) instanceof CrateBlockEntity crate)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack out = player.isSecondaryUseActive() ? ItemStack.EMPTY : crate.takeAStack();
        if (!out.isEmpty()) {
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5F, 1.2F);
            player.getInventory().placeItemBackInInventory(out);
        }
        player.displayClientMessage(crate.says(), true);
        return InteractionResult.CONSUME;
    }
}
