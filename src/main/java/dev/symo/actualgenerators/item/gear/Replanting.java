package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.world.TreeFeller;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The next tree, out of what this one drops: the Seeder keeps as many of its saplings as it takes and sets them once the whole
 * tree is gone, one after the other, each asked about as the player and paid for. What it does not set drops after all.
 */
final class Replanting {
    private enum Tree { FALLING, FELLED, STOPPED }

    /** Null as long as nobody knows: a mangrove's leaves do not say what it grew from, and the first sapling it drops does. */
    private @Nullable Block grows;
    private final List<BlockPos> places;
    private ItemStack kept = ItemStack.EMPTY;
    private Tree tree = Tree.FALLING;

    private Replanting(@Nullable Block grows, List<BlockPos> places) {
        this.grows = grows;
        this.places = places;
    }

    /** For this tree, seen while it still stands. */
    static Replanting of(ServerLevel level, TreeFeller.Tree tree, List<BlockPos> roots) {
        return new Replanting(TreeFeller.saplingOf(tree.leaf()), TreeFeller.sownUnder(level, tree, roots));
    }

    /** The same for the rest of a tree that stopped halfway. */
    Replanting again() {
        return new Replanting(grows, places);
    }

    void felled() {
        tree = Tree.FELLED;
    }

    void stopped() {
        tree = Tree.STOPPED;
    }

    /** Takes out of what drops what it still needs. */
    void take(ItemStack dropped) {
        if (grows == null && dropped.is(ItemTags.SAPLINGS) && dropped.getItem() instanceof BlockItem item) {
            grows = item.getBlock();
        }
        int more = places.size() - kept.getCount();
        if (tree != Tree.FALLING || more <= 0 || grows == null || !dropped.is(grows.asItem())) {
            return;
        }
        ItemStack taken = dropped.split(more);
        if (kept.isEmpty()) {
            kept = taken;
        } else {
            kept.grow(taken.getCount());
        }
    }

    /** Sets what it has where the tree stood, once it is gone. */
    void plant(ServerLevel level, ServerPlayer player, ItemStack cutter) {
        // Switched off, taken out or out of its crystal's reach since the first log fell: then it lets go of what it had kept.
        if (tree == Tree.FELLED && grows != null && GearModules.isOn(cutter, GearModule.SEEDER)) {
            for (BlockPos at : places) {
                if (kept.isEmpty() || !GearPower.canPay(player, cutter, GearPower.cost(cutter, GearCost.SAPLING))) {
                    break;
                }
                if (LiveChunks.isThereAround(level, at) && stands(level, player, at, grows)) {
                    kept.shrink(1);
                    GearPower.pay(player, cutter, GearPower.cost(cutter, GearCost.SAPLING));
                }
            }
        }
    }

    private boolean stands(ServerLevel level, ServerPlayer player, BlockPos at, Block sapling) {
        try {
            return TreeFeller.plant(level, player, at, sapling);
        } catch (Throwable thrown) {
            // By a neighbour of another mod that heard of it: the sapling is in the ground then and not to lie beside it too.
            if (level.getBlockState(at).is(sapling)) {
                kept.shrink(1);
            }
            throw thrown;
        }
    }

    /** What it kept and did not set: nothing while the tree still falls. */
    ItemStack leftOver() {
        if (tree == Tree.FALLING) {
            return ItemStack.EMPTY;
        }
        ItemStack left = kept;
        kept = ItemStack.EMPTY;
        return left;
    }
}
