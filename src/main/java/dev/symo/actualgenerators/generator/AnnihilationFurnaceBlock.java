package dev.symo.actualgenerators.generator;

import com.mojang.serialization.MapCodec;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/**
 * The controller block. Besides opening the window, it is where the floor is poured: a bucket of
 * a heating fluid used on it goes on to the first floor block inside that has none of its own, and
 * an empty bucket takes one back, so a sealed box never has to be opened to heat it.
 */
public class AnnihilationFurnaceBlock extends MultiblockControllerBlock {
    public static final MapCodec<AnnihilationFurnaceBlock> CODEC = simpleCodec(AnnihilationFurnaceBlock::new);

    public AnnihilationFurnaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MachineBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnnihilationFurnaceBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack,
                                              BlockState state,
                                              Level level,
                                              BlockPos pos,
                                              Player player,
                                              InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) == null
                || !(level.getBlockEntity(pos) instanceof AnnihilationFurnaceBlockEntity furnace)
                || furnace.structure() == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        FluidStack held = FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
        boolean pouring = !held.isEmpty();
        if (pouring && AnnihilationFurnaceBlockEntity.heatOf(held.getFluid().defaultFluidState()) <= 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer asker)) {
            return ItemInteractionResult.SUCCESS;
        }
        BlockPos spot = firstOnTheFloor(level, furnace.structure(), pouring);
        if (spot == null) {
            say(player, pouring ? "floor_full" : "floor_empty");
            return ItemInteractionResult.CONSUME;
        }
        FluidStack there = pouring ? FluidStack.EMPTY
                : new FluidStack(level.getFluidState(spot).getType(), FluidType.BUCKET_VOLUME);
        // Asked first: the world is asked and changed only for a bucket that then goes through.
        int moves = movesAClick(stack, there);
        if (moves < FluidType.BUCKET_VOLUME) {
            say(player, moves > 0 ? "floor_whole_buckets" : "floor_not_this");
        } else {
            BlockState before = level.getBlockState(spot);
            boolean went = false;
            try {
                went = pouring ? pour(server, asker, spot, stack, held) : take(server, asker, spot);
            } catch (RuntimeException | Error thrown) {
                // A neighbour of another mod threw as it heard of it: the bucket is on the floor or off it all the same.
                went = level.getBlockState(spot) != before;
                throw thrown;
            } finally {
                if (went) {
                    FluidActionResult moved = move(stack, new Bucketful(there), asker, pouring);
                    // A container that promised a bucket and moved none has no result to hand over: it stays as it is.
                    if (moved.isSuccess()) {
                        player.setItemInHand(hand, moved.getResult());
                    }
                }
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    private static void say(Player player, String what) {
        player.displayClientMessage(Component.translatable("block.actualgenerators.annihilation_furnace." + what), true);
    }

    /**
     * How much of a bucket the container gives in one go, or takes of what is {@code there}.
     * {@link FluidUtil}'s own trial calls any amount a success, and the floor has whole buckets
     * only: a container that takes 250 mB a call emptied the floor and stayed empty. Gate
     * {@code AnnihilationFurnaceTests.aContainerThatMovesNoWholeBucketLeavesAFurnacesFloorAsItWas}.
     */
    private static int movesAClick(ItemStack container, FluidStack there) {
        IFluidHandlerItem one = container.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (one == null) {
            return 0;
        }
        return there.isEmpty() ? one.drain(FluidType.BUCKET_VOLUME, IFluidHandler.FluidAction.SIMULATE).getAmount()
                : one.fill(there, IFluidHandler.FluidAction.SIMULATE);
    }

    /**
     * The first block of the floor that lacks a bucket, or the first that holds one, or null. What
     * has only spread there heats nothing and is no bucket: a poured one runs over the whole floor
     * in seconds. Gate {@code AnnihilationFurnaceTests.aFloorTheCoriumSpreadOverTakesTheBucketsItLacks}.
     */
    private static @Nullable BlockPos firstOnTheFloor(Level level, MultiblockControllerBlockEntity.Structure box, boolean lacking) {
        for (BlockPos pos : box.floor()) {
            FluidState fluid = level.getFluidState(pos);
            boolean heats = AnnihilationFurnaceBlockEntity.heatOf(fluid) > 0;
            if (lacking ? level.getBlockState(pos).isAir() || heats && !fluid.isSource() : heats && fluid.isSource()) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static FluidActionResult move(ItemStack held, Bucketful floor, Player player, boolean pouring) {
        return pouring ? FluidUtil.tryEmptyContainerAndStow(held, floor, null, FluidType.BUCKET_VOLUME, player, true)
                : FluidUtil.tryFillContainerAndStow(held, floor, null, FluidType.BUCKET_VOLUME, player, true);
    }

    /**
     * The floor is the world, and a claim that lets everyone use its blocks still says no to a
     * bucket: a pour is a block placed by this player and a take a block broken. Either says why
     * not. Gate
     * {@code AnnihilationFurnaceTests.aClaimIsAskedForTheFluidOnAFurnacesFloor}.
     */
    private static boolean pour(ServerLevel level, ServerPlayer player, BlockPos spot, ItemStack bucket, FluidStack held) {
        if (player.mayUseItemAt(spot, Direction.UP, bucket)
                && AsPlayer.place(level, player, spot, held.getFluid().defaultFluidState().createLegacyBlock())) {
            return true;
        }
        player.displayClientMessage(Component.translatable("message.actualgenerators.build.refused"), true);
        return false;
    }

    private static boolean take(ServerLevel level, ServerPlayer player, BlockPos spot) {
        AsPlayer.Break asked = AsPlayer.breaking(level, player, spot, level.getBlockState(spot));
        asked.sayWhyNot(player);
        return asked == AsPlayer.Break.MINE && level.setBlock(spot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * One block of the floor as a tank, for the container in the hand to work against; the click
     * changes the world. Whole buckets only; the world has no half blocks of lava.
     */
    private record Bucketful(FluidStack there) implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return there.copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return FluidType.BUCKET_VOLUME;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return AnnihilationFurnaceBlockEntity.heatOf(stack.getFluid().defaultFluidState()) > 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return there.isEmpty() && resource.getAmount() >= FluidType.BUCKET_VOLUME && isFluidValid(0, resource)
                    ? FluidType.BUCKET_VOLUME : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluid(there, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return maxDrain < FluidType.BUCKET_VOLUME ? FluidStack.EMPTY : there.copy();
        }
    }
}
