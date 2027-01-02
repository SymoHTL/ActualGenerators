package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * What a black hole leaves alone though it lies right beside it: the one answer for blocks, things and whoever is about, for a loose hole,
 * for a cell that closes around one and for one in a cell. What its owner may not break is no matter of this: that is asked block by block.
 */
public final class HoleFare {
    /** What the game gives bedrock: no blast gets through it, so nothing that is as hard to blow up is meant to go. Obsidian has 1,200. */
    public static final float AS_BLAST_PROOF_AS_BEDROCK = 3_600_000.0F;

    private HoleFare() {
    }

    /** What nobody can break, what a pack or another mod lists ({@code actualgenerators:black_hole_immune}), and what no blast gets through. */
    public static boolean isSpared(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getDestroySpeed(level, pos) < 0 || state.is(ModTags.Blocks.BLACK_HOLE_IMMUNE)
                || state.getBlock().getExplosionResistance() >= AS_BLAST_PROOF_AS_BEDROCK;
    }

    /**
     * Exotic Matter is pushed off by what pulls everything else, so a hole neither pulls at it nor eats it. Nor at the cell that is to hold it:
     * one that could not close lies beside a hole that is still loose.
     */
    public static boolean isSpared(ItemStack stack) {
        return stack.is(ModItems.EXOTIC_MATTER.get()) || stack.is(ModItems.CONTAINMENT_CELL.get());
    }

    public static boolean isSpared(Entity entity) {
        return entity.getType().is(ModTags.Entities.BLACK_HOLE_IMMUNE) || entity instanceof ItemEntity item && isSpared(item.getItem());
    }

    /** Whether a hole eats it: not another hole, not what only shows something, not what is spared, and nobody who plays in creative. */
    public static boolean isFood(Entity entity) {
        return isPulled(entity) && !(entity instanceof Player player && player.isCreative());
    }

    /**
     * The same, and whoever plays in creative and walks. A part of a dragon goes where the dragon goes, and what a Slingshot shot falls by
     * rules of its own ({@link PebbleFlight}).
     */
    public static boolean isPulled(Entity entity) {
        return entity.isAlive() && EntitySelector.NO_SPECTATORS.test(entity)
                && !(entity instanceof Player player && player.isCreative() && player.getAbilities().flying)
                && !(entity instanceof BlackHoleEntity || entity instanceof Display || entity instanceof Marker || entity instanceof Interaction
                || entity instanceof LightningBolt || entity instanceof PartEntity<?> || entity instanceof ShotPebble) && !isSpared(entity);
    }
}
