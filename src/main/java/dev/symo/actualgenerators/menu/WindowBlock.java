package dev.symo.actualgenerators.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block a window is about, on its way to the client that builds the window again: where it stands
 * and what it is. The client's world may not have it, when it was broken in the same moment or stands
 * where that client has no chunk; the window is then built on a block of the same kind that stands
 * nowhere, and the server closes it in the next tick.
 */
public final class WindowBlock {
    private WindowBlock() {
    }

    /** The server's half, called for every opening of a machine's or a hatch's window. */
    public static void write(RegistryFriendlyByteBuf buffer, BlockEntity block) {
        buffer.writeBlockPos(block.getBlockPos());
        buffer.writeVarInt(Block.getId(block.getBlockState()));
    }

    /** The client's half. */
    public static <T extends BlockEntity> T read(Inventory playerInventory, RegistryFriendlyByteBuf buffer, Class<T> kind) {
        BlockPos pos = buffer.readBlockPos();
        BlockState state = Block.stateById(buffer.readVarInt());
        Level level = playerInventory.player.level();
        BlockEntity there = level.getBlockEntity(pos);
        if (kind.isInstance(there) && there.getBlockState().is(state.getBlock())) {
            return kind.cast(there);
        }
        BlockEntity standIn = state.getBlock() instanceof EntityBlock block ? block.newBlockEntity(pos, state) : null;
        if (!kind.isInstance(standIn)) {
            throw new IllegalStateException("a window of " + kind.getSimpleName() + " about " + state);
        }
        standIn.setLevel(level);
        return kind.cast(standIn);
    }
}
