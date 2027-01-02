package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
    /** Ticks from the question to the look: a Depot that was loaded with its Crates has looked at itself by then. */
    static final int LOOKS_AFTER = 40;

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

    /**
     * Whether a Depot stands round it. One copied out of a Depot (a structure, {@code /clone}) says so for good, and so can one that was
     * saved a moment before its Depot went; no controller is there to tell it otherwise. The click looks.
     */
    private static boolean isInADepot(BlockState state, Level level, BlockPos pos) {
        return state.getValue(FORMED) && (!(level instanceof ServerLevel server) || MultiblockControllerBlockEntity.standingAround(level, pos) != null
                || !opens(state, server, pos));
    }

    /** One that no Depot known stands round is open again, if all that could be a Depot round it is loaded; whether it is. */
    private static boolean opens(BlockState state, ServerLevel level, BlockPos pos) {
        int most = ServerConfig.valueOr(ServerConfig.DEPOT_MAX_SIZE, 9) + 2;
        return LiveChunks.isThereBetween(level, pos.offset(-most, 0, -most), pos.offset(most, 0, most))
                && level.setBlock(pos, state.setValue(FORMED, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** A pipe or a pad asked one for its door that says it is in a Depot ({@link CrateBlockEntity#drawer}), and asks no second time until it opens. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(FORMED) && MultiblockControllerBlockEntity.standingAround(level, pos) == null && !opens(state, level, pos)) {
            level.scheduleTick(pos, this, LOOKS_AFTER);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || isInADepot(state, level, pos) || hand != InteractionHand.MAIN_HAND
                || !(level.getBlockEntity(pos) instanceof CrateBlockEntity crate)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        int fits = crate.insert(stack, stack.getCount(), true);
        if (fits > 0) {
            // Out of the hand first: a neighbour that throws as it hears of the Crate would leave them in both.
            crate.insert(stack.split(fits), fits, false);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        player.displayClientMessage(fits > 0 ? crate.says() : crate.saysWhyNot(stack), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (isInADepot(state, level, pos) || !(level.getBlockEntity(pos) instanceof CrateBlockEntity crate)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!player.isSecondaryUseActive() && crate.takeAStack(player.getInventory()::placeItemBackInInventory)) {
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
        player.displayClientMessage(crate.says(), true);
        return InteractionResult.CONSUME;
    }
}
