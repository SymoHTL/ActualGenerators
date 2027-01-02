package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.logistics.LogicPadItem;
import dev.symo.actualgenerators.machine.AsPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A block laid the way a dispenser in the machine's place lays it, with the machine's stand-in as the player. A
 * dispenser's own context has none, and a block that asks the player where they look takes the server down with it
 * (Minecraft's Pointed Dripstone does).
 */
public final class LaidByAMachine extends DirectionalPlaceContext {
    private final FakePlayer placer;
    private final Direction facing;

    private LaidByAMachine(ServerLevel level, FakePlayer placer, BlockPos pos, Direction facing, ItemStack stack) {
        super(level, pos, facing, stack, Direction.UP);
        this.placer = placer;
        this.facing = facing;
    }

    /** Whether a machine lays this out of a slot. */
    public static boolean mayLay(ItemStack stack) {
        return stack.getItem() instanceof BlockItem;
    }

    /** What a hand has left of one of these once its block stands: the empty bucket of powder snow. The machine that lays it gives it out. */
    public static List<ItemStack> leavesBehind(ItemStack stack) {
        return stack.getItem() instanceof SolidBucketItem ? List.of(new ItemStack(Items.BUCKET)) : List.of();
    }

    /** The block of this item as it would stand there; null where it may not. {@code intoAFreeSpot}: only where a hand could lay it. */
    public static @Nullable BlockState state(ServerLevel level, FakePlayer placer, BlockPos pos, Direction facing, ItemStack stack,
                                             boolean intoAFreeSpot) {
        BlockState wanted = wanted(new LaidByAMachine(level, placer, pos, facing, stack), stack, intoAFreeSpot);
        return wanted != null && AsPlayer.hasRoom(level, pos, wanted) ? wanted : null;
    }

    /** The same, whoever stands there. */
    public static @Nullable BlockState stateWhoeverIsThere(ServerLevel level, FakePlayer placer, BlockPos pos, Direction facing,
                                                           ItemStack stack, boolean intoAFreeSpot) {
        return wanted(new LaidByAMachine(level, placer, pos, facing, stack), stack, intoAFreeSpot);
    }

    private static @Nullable BlockState wanted(LaidByAMachine context, ItemStack stack, boolean intoAFreeSpot) {
        if (intoAFreeSpot && !context.canPlace()) {
            return null;
        }
        BlockState wanted = ((BlockItem) stack.getItem()).getBlock().getStateForPlacement(context);
        if (wanted == null) {
            return null;
        }
        wanted = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(wanted);
        return wanted.canSurvive(context.getLevel(), context.getClickedPos()) ? wanted : null;
    }

    /** Where the second part of a door, a bed or a tall flower comes to stand with this one; null for what fills one place. */
    static @Nullable BlockPos secondPart(BlockPos pos, BlockState laid) {
        if (laid.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return pos.relative(laid.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF).getDirectionToOther());
        }
        return laid.hasProperty(BlockStateProperties.BED_PART) ? pos.relative(BedBlock.getConnectedDirection(laid)) : null;
    }

    /** What a hand's placing does after the block stands: what was in the item, and the block's own word on it (a door's upper half). */
    public static void rest(ServerLevel level, FakePlayer placer, BlockPos pos, ItemStack stack) {
        Block block = ((BlockItem) stack.getItem()).getBlock();
        BlockState standing = level.getBlockState(pos);
        if (!standing.is(block)) {
            return;
        }
        if (stack.getItem() instanceof LogicPadItem) {
            LogicPadItem.copyInto(level, pos, placer, stack, standing);
        } else {
            BlockItem.updateCustomBlockEntityTag(level, placer, pos, stack);
        }
        BlockEntity holder = level.getBlockEntity(pos);
        if (holder != null) {
            holder.applyComponentsFromItemStack(stack);
            holder.setChanged();
        }
        block.setPlacedBy(level, pos, standing, placer, stack);
    }

    @Override
    public Player getPlayer() {
        return placer;
    }

    @Override
    public Direction getNearestLookingVerticalDirection() {
        return facing == Direction.UP ? Direction.UP : Direction.DOWN;
    }
}
