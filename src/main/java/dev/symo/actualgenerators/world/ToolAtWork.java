package dev.symo.actualgenerators.world;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.AsPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One block a Block Shifter breaks with the tool in its slot: the tool lies in the hand of its placer's stand-in for that one block, and
 * everything that hangs on a tool in a hand works as it does there, whichever mod it is from.
 *
 * <p>Whatever joins the world as an item meanwhile is the machine's: what the block drops once every mod has had its say, and what a
 * tool throws down itself. So is what ends up with the stand-in, which nobody would ever get back, and the experience: a block says
 * how much it gives before the orbs are made, and what else of it joins the world is taken as an orb.
 *
 * <p>A tool that takes more than the one block asks for each of the others, and is told no for what the machine would not take itself
 * ({@link BlockShifterBlockEntity#takesAlong}); that comes before any claim is asked. Server thread only.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class ToolAtWork {
    /** Before the block, as far as an arm is long: a tool that looks where it was hit finds the side the machine looks at. */
    private static final double BEFORE_THE_BLOCK = 1.5;

    /** The one whose block goes right now. */
    private static @Nullable ToolAtWork now;

    private final BlockShifterBlockEntity machine;
    private final ServerLevel level;
    private final BlockPos hit;
    private final List<ItemStack> drops = new ArrayList<>();
    /** The other blocks it was allowed, as they stood then. */
    private final Map<BlockPos, BlockState> others = new LinkedHashMap<>();
    private boolean took;
    private int points;
    private ItemStack tool;

    private ToolAtWork(BlockShifterBlockEntity machine, ServerLevel level, BlockPos hit, ItemStack tool) {
        this.machine = machine;
        this.level = level;
        this.hit = hit;
        this.tool = tool;
    }

    /**
     * Breaks a block with this tool, which is back out of the hand afterwards.
     *
     * @param stays as for {@link AsPlayer#breakingWithATool}
     * @return what came of it; null where the tool is not the right one for this block, and then nothing has happened
     */
    static @Nullable ToolAtWork on(BlockShifterBlockEntity machine, ServerLevel level, FakePlayer hand, BlockPos pos, BlockState state,
            ItemStack tool, boolean stays) {
        ToolAtWork work = new ToolAtWork(machine, level, pos, tool);
        Inventory held = hand.getInventory();
        boolean carriesNothing = held.isEmpty();
        ItemStack inHand = held.getItem(held.selected);
        boolean wears = tool.isDamageableItem();
        stand(hand, pos, machine.facing());
        held.setItem(held.selected, tool);
        ToolAtWork outer = now;
        now = work;
        try {
            if (!hand.hasCorrectToolForDrops(state, level, pos)) {
                return null;
            }
            machine.worked();
            work.took = AsPlayer.breakingWithATool(level, hand, pos, state, stays);
        } finally {
            now = outer;
            work.tool = held.getItem(held.selected);
            held.setItem(held.selected, inHand);
            if (wears && tool.isEmpty() && work.tool.isEmpty()) {
                // One that wears more than it says: it is worn out now, and not gone.
                tool.setCount(1);
                tool.setDamageValue(tool.getMaxDamage() - 1);
                work.tool = tool;
            }
            if (carriesNothing && !held.isEmpty()) {
                work.takeFrom(held);
            }
        }
        work.others.entrySet().removeIf(other -> level.getBlockState(other.getKey()) == other.getValue());
        return work;
    }

    private static void stand(FakePlayer hand, BlockPos pos, Direction front) {
        Vec3 eye = Vec3.atCenterOf(pos).subtract(Vec3.atLowerCornerOf(front.getNormal()).scale(BEFORE_THE_BLOCK));
        hand.setPos(eye.x, eye.y - hand.getEyeHeight(), eye.z);
        hand.setYRot(front.toYRot());
        hand.setYHeadRot(front.toYRot());
        hand.setXRot(0);
    }

    private void takeFrom(Inventory held) {
        for (int slot = 0; slot < held.getContainerSize(); slot++) {
            ItemStack stack = held.getItem(slot);
            if (!stack.isEmpty()) {
                drops.add(stack);
                held.setItem(slot, ItemStack.EMPTY);
            }
        }
    }

    /** Whether the block is gone, or is the machine's to put another in its place. */
    boolean took() {
        return took;
    }

    /** What it gave. */
    List<ItemStack> drops() {
        return drops;
    }

    /** The points of experience it gave. */
    int points() {
        return points;
    }

    /** Where other blocks went with it. */
    Set<BlockPos> others() {
        return others.keySet();
    }

    /** What was in the hand afterwards: most tools are the same stack still, and some turn into another. */
    ItemStack tool() {
        return tool;
    }

    /** First of all: what the machine does not take is asked of no claim. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        ToolAtWork work = now;
        if (work == null || event.getLevel() != work.level || event.getPos().equals(work.hit)) {
            return;
        }
        BlockPos pos = event.getPos().immutable();
        if (work.others.containsKey(pos)) {
            return;
        }
        if (work.machine.takesAlong(work.level, pos, event.getState(), work.tool, work.others.size())) {
            work.others.put(pos, event.getState());
        } else {
            event.setCanceled(true);
        }
    }

    /** Before there is an orb of it: one that lies there already would take it in, and lie there still. Last of all, as the drops. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockDrops(BlockDropsEvent event) {
        ToolAtWork work = now;
        if (work != null && event.getLevel() == work.level && work.level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            work.points += event.getDroppedExperience();
            event.setDroppedExperience(0);
        }
    }

    /** Last of all: what another mod takes for itself never gets here. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onJoin(EntityJoinLevelEvent event) {
        ToolAtWork work = now;
        // The client of a game of one's own joins its items on a thread of its own.
        if (work == null || event.getLevel() != work.level) {
            return;
        }
        if (event.getEntity() instanceof ItemEntity item) {
            work.drops.add(item.getItem().copy());
            event.setCanceled(true);
        } else if (event.getEntity() instanceof ExperienceOrb orb) {
            work.points += orb.getValue();
            event.setCanceled(true);
        }
    }
}
