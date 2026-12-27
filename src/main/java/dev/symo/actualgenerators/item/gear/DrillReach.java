package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.machine.LiveChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which blocks come along with the one a Tuning Drill hits. The server breaks by it and the client
 * draws its outline from it, so what is outlined is what goes.
 */
public final class DrillReach {
    private DrillReach() {
    }

    /**
     * The blocks beside the one hit, the nearest first, as many as the charge is good for.
     *
     * @param face the side of the block the player hit
     */
    public static List<BlockPos> alongWith(Level level, Player player, ItemStack drill, BlockPos hit, Direction face) {
        TuningDrillItem.Mode mode = TuningDrillItem.mode(drill);
        BlockState middle = level.getBlockState(hit);
        if (mode == TuningDrillItem.Mode.SINGLE || player.isSecondaryUseActive() || !comesOut(level, player, drill, hit, middle)) {
            return List.of();
        }
        List<BlockPos> found = mode == TuningDrillItem.Mode.FACE ? flat(level, player, drill, hit, middle, face)
                : middle.is(Tags.Blocks.ORES) ? vein(level, player, drill, hit, middle) : List.of();
        return player.hasInfiniteMaterials() ? found : paidFor(level, drill, hit, middle, found);
    }

    /** The drill digs it and something drops; in creative nothing has to. */
    private static boolean comesOut(Level level, Player player, ItemStack drill, BlockPos pos, BlockState state) {
        return GearPower.canPay(player, drill, cost(level, pos, state)) && TuningDrillItem.digs(state)
                && (player.hasInfiniteMaterials() || player.hasCorrectToolForDrops(state, level, pos)) && state.getDestroySpeed(level, pos) >= 0;
    }

    /** FE this block costs: nothing for one that breaks at a touch. */
    static int cost(Level level, BlockPos pos, BlockState state) {
        return state.getDestroySpeed(level, pos) == 0 ? 0 : GearStats.energyPerBlock();
    }

    private static List<BlockPos> flat(Level level, Player player, ItemStack drill, BlockPos hit, BlockState middle, Direction face) {
        float hardest = middle.getDestroySpeed(level, hit) * GearStats.neighbourHardness();
        List<BlockPos> found = new ArrayList<>(8);
        int x = face.getAxis() == Direction.Axis.X ? 0 : 1;
        int y = face.getAxis() == Direction.Axis.Y ? 0 : 1;
        int z = face.getAxis() == Direction.Axis.Z ? 0 : 1;
        for (BlockPos at : BlockPos.betweenClosed(hit.offset(-x, -y, -z), hit.offset(x, y, z))) {
            BlockState state = level.getBlockState(at);
            if (!at.equals(hit) && !state.isAir() && !state.hasBlockEntity() && comesOut(level, player, drill, at, state)
                    && state.getDestroySpeed(level, at) <= hardest) {
                found.add(at.immutable());
            }
        }
        found.sort(Comparator.comparingDouble(hit::distSqr));
        return found;
    }

    private static List<BlockPos> vein(Level level, Player player, ItemStack drill, BlockPos hit, BlockState middle) {
        Set<TagKey<Block>> metals = metals(middle);
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> edge = new ArrayDeque<>();
        seen.add(hit);
        edge.add(hit);
        int most = GearStats.veinBlocks() - 1;
        while (!edge.isEmpty() && found.size() < most) {
            BlockPos from = edge.poll();
            for (BlockPos at : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 1, 1))) {
                if (seen.contains(at) || !LiveChunks.isThere(level, at) || found.size() >= most) {
                    continue;
                }
                BlockState state = level.getBlockState(at);
                if ((state.is(middle.getBlock()) || metals.stream().anyMatch(state::is)) && comesOut(level, player, drill, at, state)) {
                    BlockPos kept = at.immutable();
                    seen.add(kept);
                    found.add(kept);
                    edge.add(kept);
                }
            }
        }
        return found;
    }

    /** The metals an ore is of, by {@code c:ores/<metal>}: deepslate iron goes with iron. */
    private static Set<TagKey<Block>> metals(BlockState ore) {
        Set<TagKey<Block>> metals = new HashSet<>();
        ore.getTags().filter(tag -> tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith("ores/"))
                .forEach(metals::add);
        return metals;
    }

    private static List<BlockPos> paidFor(Level level, ItemStack drill, BlockPos hit, BlockState middle, List<BlockPos> found) {
        long left = GearPower.energy(drill) - cost(level, hit, middle);
        for (int place = 0; place < found.size(); place++) {
            left -= cost(level, found.get(place), level.getBlockState(found.get(place)));
            if (left < 0) {
                return found.subList(0, place);
            }
        }
        return found;
    }

    /** The side of a block a player is looking at: along the look through its own shape, or through the whole block. */
    static Direction faceOf(Level level, Player player, BlockPos pos, BlockState state) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.blockInteractionRange() + 2));
        BlockHitResult hit = state.getShape(level, pos).clip(eye, end, pos);
        if (hit == null) {
            hit = Shapes.block().clip(eye, end, pos);
        }
        return hit != null ? hit.getDirection() : Direction.getNearest(player.getLookAngle()).getOpposite();
    }

    static boolean isDugWithAPickaxeOrAShovel(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
    }
}
