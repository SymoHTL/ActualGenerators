package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * A block that is there to keep things, and takes them along on its item: a Crate, a Flux Rack, a
 * Stratum Tank. One that holds something is never lost for the reason that nobody gets a block for it:
 * not to a player in creative, not to one who dug it with the wrong tool, the way the game's own shulker boxes
 * do it, and the Ender Dragon flies through none.
 */
public interface KeepsContents extends IBlockExtension {
    /** What on its item says that it holds something. */
    DataComponentType<?> contents();

    /** Whether one of its items holds something, one an older version made included. */
    default boolean isHolding(ItemStack stack) {
        return stack.has(contents());
    }

    /** Whether an item is one of these blocks with something in it. */
    static boolean holds(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof KeepsContents keeper
                && keeper.isHolding(stack);
    }

    /** For {@code playerWillDestroy}: in creative, without a pickaxe, and with the rule that blocks drop nothing, its loot table gives nothing. */
    static void dropWhereNoLootIs(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && (player.isCreative() || !state.canHarvestBlock(level, pos, player)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))) {
            inCreative(state, level.getBlockEntity(pos)).ifPresent(item -> MachineBlockEntity.spill(level, pos, item));
        }
    }

    /** She takes a block out of the world without a word to it, and nothing drops. */
    @Override
    default boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return !(entity instanceof EnderDragon && inCreative(state, level.getBlockEntity(pos)).isPresent())
                && IBlockExtension.super.canEntityDestroy(state, level, pos, entity);
    }

    /** What a creative player who takes a block down gets for it: nothing, or the one that holds something. */
    static Optional<ItemStack> inCreative(BlockState state, @Nullable BlockEntity machine) {
        return Optional.of(MultiblockControllerBlockEntity.asItem(state, machine)).filter(KeepsContents::holds);
    }
}
