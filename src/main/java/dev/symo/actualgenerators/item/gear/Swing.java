package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What one swing of a drill or a cutter brings. All of it lies at one place, the block that was hit, each kind in
 * whole stacks and the experience in one orb, and not block by block along the vein. A thousand items on the ground
 * that each look at all the others beside them cost more than the cut, too.
 *
 * <p>The game breaks the block that was hit itself, after the tool took the others: so a swing begins before the first of the others
 * goes, and is laid down with what that last block drops. Where nobody says that block dropped anything, the end of the tick lays
 * it down. On the way the Induction module smelts and the Magnet takes it to the player. Server thread only.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class Swing {
    private static final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> SMELTED = RecipeManager.createCheck(RecipeType.SMELTING);

    /** The one whose other blocks go right now. */
    private static @Nullable Swing gathering;
    /** The one that waits for what the block drops that was hit. */
    private static @Nullable Swing waiting;

    private final ServerLevel level;
    private final ServerPlayer player;
    private final BlockPos hit;
    private final Magnet.Pull pull;
    private final List<ItemStack> drops = new ArrayList<>();
    private int experience;
    /** Takes out of every stack that drops what it needs itself, and has its say before anything is laid down. */
    private @Nullable Replanting replanting;

    private Swing(ServerLevel level, ServerPlayer player, BlockPos hit, Magnet.Pull pull) {
        this.level = level;
        this.player = player;
        this.hit = hit;
        this.pull = pull;
    }

    /** Whether blocks go right now that come along with another: they bring none of their own. */
    static boolean isGathering() {
        return gathering != null;
    }

    /**
     * Takes the blocks that come along with one the game is about to break. What they drop waits for that one.
     *
     * @param others breaks them
     */
    static void with(ServerLevel level, ServerPlayer player, BlockPos hit, Runnable others) {
        with(level, player, hit, new Magnet.Pull(), null, others);
    }

    static void with(ServerLevel level, ServerPlayer player, BlockPos hit, Magnet.Pull pull, @Nullable Replanting replanting, Runnable others) {
        if (waiting != null) {
            layWhatWaits();
        }
        Swing swing = new Swing(level, player, hit, pull);
        swing.replanting = replanting;
        waiting = swing;
        swing.gather(others);
    }

    /** The same for a block that goes by itself: only where a module has something to do with what it drops. */
    static void alone(ServerLevel level, ServerPlayer player, ItemStack tool, BlockPos hit) {
        Set<GearModule> on = GearModules.on(tool);
        if (on.contains(GearModule.INDUCTION) || on.contains(GearModule.MAGNET)) {
            with(level, player, hit, () -> {
            });
        }
    }

    /** Takes more blocks of a swing whose first block is long gone, and lays down what they drop at once. */
    static void after(ServerLevel level, ServerPlayer player, BlockPos hit, Magnet.Pull pull, @Nullable Replanting replanting, Runnable others) {
        Swing swing = new Swing(level, player, hit, pull);
        swing.replanting = replanting;
        try {
            swing.gather(others);
        } finally {
            swing.lay();
        }
    }

    private void gather(Runnable others) {
        Swing outer = gathering;
        gathering = this;
        try {
            others.run();
        } finally {
            gathering = outer;
        }
    }

    /** After every other mod had its say about the drops. An item entity of another kind goes its own way. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(BlockDropsEvent event) {
        Swing swing = gathering != null ? gathering : waitingAt(event);
        if (swing == null && event.getState().getBlock() instanceof DoublePlantBlock && event.getBreaker() instanceof ServerPlayer player
                && event.getTool() == player.getMainHandItem() && GearPower.liveGrade(event.getTool()) >= 0) {
            // A plant of two halves drops before the game tells the tool that it goes.
            alone(event.getLevel(), player, event.getTool(), event.getPos());
            swing = waitingAt(event);
        }
        if (swing == null) {
            return;
        }
        for (var drops = event.getDrops().iterator(); drops.hasNext(); ) {
            ItemEntity item = drops.next();
            if (item.getClass() == ItemEntity.class) {
                swing.keep(item.getItem().copy());
                drops.remove();
            }
        }
        // The game gives none for a block that by its rules drops nothing, but only says so when it lays it down.
        if (swing.level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS) && !swing.level.restoringBlockSnapshots) {
            swing.experience += event.getDroppedExperience();
        }
        event.setDroppedExperience(0);
        // The other half of a door falls first and has nothing: what the block drops that was hit is still to come.
        if (gathering == null && swing.hit.equals(event.getPos())) {
            layWhatWaits();
        }
    }

    private void keep(ItemStack stack) {
        if (replanting != null) {
            replanting.take(stack);
        }
        if (stack.isEmpty()) {
            return;
        }
        for (ItemStack there : drops) {
            if (ItemStack.isSameItemSameComponents(there, stack)) {
                there.grow(stack.getCount());
                return;
            }
        }
        drops.add(stack);
    }

    /** What the hit block drops, and what its other half does: of a flower, a door and a bed one half alone has the drop, and falls after the other. */
    private static @Nullable Swing waitingAt(BlockDropsEvent event) {
        return waiting != null && waiting.level == event.getLevel()
                && (waiting.hit.equals(event.getPos()) || waiting.hit.equals(otherHalf(event.getState(), event.getPos()))) ? waiting : null;
    }

    private static @Nullable BlockPos otherHalf(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof BedBlock) {
            return pos.relative(BedBlock.getConnectedDirection(state));
        }
        return state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).map(half -> pos.relative(half.getDirectionToOther())).orElse(null);
    }

    private static void layWhatWaits() {
        Swing swing = waiting;
        waiting = null;
        if (swing != null) {
            swing.lay();
        }
    }

    private void lay() {
        ItemStack tool = player.getMainHandItem();
        try {
            if (replanting != null) {
                try {
                    replanting.plant(level, player, tool);
                } finally {
                    keep(replanting.leftOver());
                }
            }
            if (drops.isEmpty() && experience <= 0) {
                return;
            }
            if (GearModules.isOn(tool, GearModule.INDUCTION)) {
                smelt(tool);
            }
            if (Magnet.reachesFor(player, tool)) {
                if (pull.bring(player, tool, experience)) {
                    experience = 0;
                }
                pull.bring(player, tool, drops);
            }
        } finally {
            // Other mods' claims, recipes and backpacks are asked above, and the blocks are gone: whatever one of them throws, this lies there.
            // The tree falls on when the block that was hit is in a chunk that went: its last pieces go to whoever cuts it.
            BlockPos at = LiveChunks.isThere(level, hit) || player.serverLevel() != level ? hit : player.blockPosition();
            drops.forEach(stack -> MachineBlockEntity.spill(level, at, stack));
            Magnet.spill(level, at.getCenter(), experience);
            drops.clear();
            experience = 0;
        }
    }

    /** As a furnace does it, as many items as there is charge for. One look at the recipes for each kind. */
    private void smelt(ItemStack tool) {
        List<ItemStack> raw = List.copyOf(drops);
        List<ItemStack> smelted = raw.stream().map(SingleRecipeInput::new).map(input -> SMELTED.getRecipeFor(input, level).map(RecipeHolder::value)
                .map(recipe -> recipe.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY)).toList();
        drops.clear();
        for (int kind = 0; kind < raw.size(); kind++) {
            ItemStack stack = raw.get(kind);
            ItemStack made = smelted.get(kind);
            if (!made.isEmpty()) {
                long each = GearPower.cost(tool, GearCost.SMELT);
                int count = player.hasInfiniteMaterials() || each <= 0 ? stack.getCount() : (int) Math.min(stack.getCount(), GearPower.energy(tool) / each);
                if (count > 0) {
                    GearPower.pay(player, tool, count * each);
                    keep(made.copyWithCount(made.getCount() * count));
                    stack.shrink(count);
                }
            }
            keep(stack);
        }
    }

    /** Whatever nobody said a word about lies there before the tick is over. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (waiting != null) {
            layWhatWaits();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        waiting = null;
    }
}
