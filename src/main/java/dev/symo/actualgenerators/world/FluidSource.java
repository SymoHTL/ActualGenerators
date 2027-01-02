package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.machine.WorldFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * A source of a fluid as a machine takes it out of the world: whether it can be taken, what a bucket of it is, and how it goes so that no
 * neighbour hears of it. The Pump's Drain and the Block Shifter take theirs through here and nowhere else.
 */
final class FluidSource {
    /** What taking one left behind. */
    enum Taken {
        /** Its block gave nothing, and stands as it was. */
        NOTHING,
        /** Its block stands dry. */
        DRIED,
        /** The place is empty, and no neighbour knows. */
        HOLE
    }

    private FluidSource() {
    }

    /** Whether a block is a source, or holds one that comes out of it. What flows is none. */
    static boolean canBeTaken(BlockState state) {
        return state.getFluidState().isSource() && (state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof BucketPickup
                || state.getBlock() instanceof LiquidBlockContainer);
    }

    /** A plant that lives in its source, as kelp does: it goes with it. */
    static boolean isAPlant(BlockState state) {
        return !(state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof BucketPickup);
    }

    /** Whether nothing is left standing once the source is out. A bubble column is water that somebody's soul sand stirs. */
    static boolean leavesAHole(BlockState state) {
        return state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof BubbleColumnBlock || isAPlant(state);
    }

    static FluidStack bucketOf(FluidState source) {
        return new FluidStack(source.getType(), FluidType.BUCKET_VOLUME);
    }

    /**
     * By the fluid, and not by the block it stands in: a Filter that lets water out lets it out of kelp as well.
     *
     * @param besideBlocks whether the machine takes fluids beside its blocks: then a Filter that names no fluid lets every one in
     */
    static boolean isLet(WorldFilter filter, BlockState state, boolean besideBlocks) {
        Fluid fluid = state.getFluidState().getType();
        Boolean known = filter.about(fluid, PadAction.IN);
        return known != null ? known : besideBlocks ? filter.askBesideBlocks(fluid, PadAction.IN) : filter.ask(fluid, PadAction.IN, WorldThing.ofFluid(fluid));
    }

    /**
     * The source gone from its block, the way a bucket or a sponge takes it out of that kind of block. Whoever asks for it has asked the
     * claim, and has what a plant drops.
     */
    static Taken take(ServerLevel level, FakePlayer placer, BlockPos pos, BlockState state) {
        if (!leavesAHole(state) && state.getBlock() instanceof BucketPickup holder) {
            return holder.pickupBlock(placer, level, pos, state).isEmpty() ? Taken.NOTHING : Taken.DRIED;
        }
        // No neighbour hears of it, or the rest of the pool would run into the hole.
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return Taken.HOLE;
    }
}
