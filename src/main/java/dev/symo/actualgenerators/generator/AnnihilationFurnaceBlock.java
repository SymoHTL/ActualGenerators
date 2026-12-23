package dev.symo.actualgenerators.generator;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import org.jetbrains.annotations.Nullable;

/**
 * The controller block. Besides opening the window, it is where the floor is poured: a bucket of
 * a heating fluid used on it goes on to the first empty floor block inside, and an empty bucket
 * takes one back, so a sealed box never has to be opened to heat it.
 */
public class AnnihilationFurnaceBlock extends MultiblockControllerBlock {
    public static final MapCodec<AnnihilationFurnaceBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(propertiesCodec()).apply(instance, AnnihilationFurnaceBlock::new));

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
        Bucketful bucketful = new Bucketful(pouring || spot == null ? FluidStack.EMPTY
                : new FluidStack(level.getFluidState(spot).getType(), FluidType.BUCKET_VOLUME));
        // Tried first: the world is asked and changed only for a bucket that then goes through.
        if (spot == null || !move(stack, bucketful, asker, pouring, false).isSuccess()) {
            player.displayClientMessage(Component.translatable(pouring
                    ? "block.actualgenerators.annihilation_furnace.floor_full"
                    : "block.actualgenerators.annihilation_furnace.floor_empty"), true);
        } else if (pouring ? pour(server, asker, spot, stack, held) : take(server, asker, spot)) {
            player.setItemInHand(hand, move(stack, bucketful, asker, pouring, true).getResult());
        } else {
            player.displayClientMessage(Component.translatable("message.actualgenerators.build.refused"), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** The first empty block of the floor, or the first with a source that heats, or null. */
    private static @Nullable BlockPos firstOnTheFloor(Level level, MultiblockControllerBlockEntity.Structure box, boolean empty) {
        for (BlockPos pos : box.floor()) {
            FluidState fluid = level.getFluidState(pos);
            if (empty ? level.getBlockState(pos).isAir()
                    : fluid.isSource() && AnnihilationFurnaceBlockEntity.heatOf(fluid) > 0) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static FluidActionResult move(ItemStack held, Bucketful floor, Player player, boolean pouring, boolean really) {
        return pouring ? FluidUtil.tryEmptyContainerAndStow(held, floor, null, FluidType.BUCKET_VOLUME, player, really)
                : FluidUtil.tryFillContainerAndStow(held, floor, null, FluidType.BUCKET_VOLUME, player, really);
    }

    /**
     * The floor is the world, and a claim that lets everyone use its blocks still says no to a
     * bucket: a pour is a block placed by this player and a take a block broken. Gate
     * {@code AnnihilationFurnaceTests.aClaimIsAskedForTheFluidOnAFurnacesFloor}.
     */
    private static boolean pour(ServerLevel level, ServerPlayer player, BlockPos spot, ItemStack bucket, FluidStack held) {
        return player.mayUseItemAt(spot, Direction.UP, bucket)
                && AsPlayer.place(level, player, spot, held.getFluid().defaultFluidState().createLegacyBlock());
    }

    private static boolean take(ServerLevel level, ServerPlayer player, BlockPos spot) {
        return AsPlayer.breaking(level, player, spot, level.getBlockState(spot)) == AsPlayer.Break.MINE
                && level.setBlock(spot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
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
