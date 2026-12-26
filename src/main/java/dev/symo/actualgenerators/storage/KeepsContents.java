package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * A block that is there to keep things, and takes them along on its item: a Crate, a Flux Rack, a
 * Flux Vault, a Stratum Tank. One that holds something is never lost for the reason that the player
 * who took it down is in creative and gets no blocks: the item comes out as it does in survival, the
 * way the game's own shulker boxes do it.
 */
public interface KeepsContents {
    /** What on its item says that it holds something. */
    DataComponentType<?> contents();

    /** Whether an item is one of these blocks with something in it. */
    static boolean holds(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof KeepsContents keeper
                && stack.has(keeper.contents());
    }

    /** For {@code playerWillDestroy}: a creative player breaks it and its loot table is not asked. */
    static void dropInCreative(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            inCreative(state, level.getBlockEntity(pos)).ifPresent(item -> Block.popResource(level, pos, item));
        }
    }

    /** What a creative player who takes a block down gets for it: nothing, or the one that holds something. */
    static Optional<ItemStack> inCreative(BlockState state, @Nullable BlockEntity machine) {
        return Optional.of(MultiblockControllerBlockEntity.asItem(state, machine)).filter(KeepsContents::holds);
    }
}
