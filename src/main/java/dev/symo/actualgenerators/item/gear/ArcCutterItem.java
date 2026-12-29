package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.world.TreeFeller;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Axe and shears in one. A log of a tree that has its foot on earth and leaves of its own brings the whole tree down
 * ({@link TreeFeller}, the way the Harvester finds one; {@link FallingTrees}, how it goes); any other log is one log,
 * and so is every one of them with the cutter set to it.
 */
public class ArcCutterItem extends ArcToolItem {
    /** What it takes with a log of a tree, set the way a {@link TuningDrillItem.Mode} is. */
    public enum Cut {
        ONE_LOG, WHOLE_TREE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component label() {
            return Component.translatable("gui.actualgenerators.gear.cut." + id());
        }
    }

    /** As the game's shears. */
    private static final float SHEARS_ON_LEAVES = 15.0F;
    private static final float SHEARS_ON_WOOL = 5.0F;
    /** What the game's axe does on a click. */
    private static final List<ItemAbility> WITH_AN_AXE = List.of(ItemAbilities.AXE_STRIP, ItemAbilities.AXE_SCRAPE, ItemAbilities.AXE_WAX_OFF);

    public ArcCutterItem(Properties properties) {
        super(properties);
    }

    @Override
    public GearModule.Host host() {
        return GearModule.Host.CUTTER;
    }

    public static Cut cut(ItemStack cutter) {
        return cutter.getOrDefault(ModDataComponents.FELLS_TREES.get(), true) ? Cut.WHOLE_TREE : Cut.ONE_LOG;
    }

    /** The whole tree is not written down, so a cutter that is set back is as it was made. */
    public static void setCut(ItemStack cutter, Cut cut) {
        if (cut == Cut.WHOLE_TREE) {
            cutter.remove(ModDataComponents.FELLS_TREES.get());
        } else {
            cutter.set(ModDataComponents.FELLS_TREES.get(), false);
        }
    }

    // ---- digging

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        int grade = GearPower.liveGrade(stack);
        if (grade < 0) {
            return 1.0F;
        }
        Set<GearModule> on = GearModules.on(stack);
        if (state.is(BlockTags.LEAVES) || state.is(Blocks.COBWEB)) {
            return SHEARS_ON_LEAVES * GearStats.boost(on);
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            return GearStats.digSpeed(grade, on);
        }
        return state.is(BlockTags.WOOL) ? SHEARS_ON_WOOL * GearStats.boost(on) : 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        int grade = GearPower.liveGrade(stack);
        return grade >= 0 && (state.is(Blocks.COBWEB) || state.is(BlockTags.MINEABLE_WITH_AXE) && !state.is(GearStats.tooHard(grade)));
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return GearPower.liveGrade(stack) >= 0
                && (ItemAbilities.DEFAULT_AXE_ACTIONS.contains(ability) || ItemAbilities.DEFAULT_SHEARS_ACTIONS.contains(ability));
    }

    /** The game calls this before the block is gone, and not at all in creative. */
    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!(miner instanceof ServerPlayer player) || !(level instanceof ServerLevel server) || GearPower.liveGrade(stack) < 0) {
            return true;
        }
        TreeFeller.Tree tree = Swing.isGathering() ? null : treeOf(server, player, stack, pos, state);
        if (state.getDestroySpeed(level, pos) != 0 && !state.is(BlockTags.LEAVES)) {
            GearPower.pay(player, stack, GearPower.cost(stack, GearCost.BLOCK));
        }
        if (tree != null) {
            FallingTrees.fell(server, player, tree, pos);
        } else if (!Swing.isGathering() && !(mayBeHalfATree(player, stack, state) && FallingTrees.goOnWith(server, player, pos))) {
            Swing.alone(server, player, stack, pos);
        }
        return true;
    }

    /** The rest of the tree goes before the log that is hit. Nothing drops, as from any block broken in creative. */
    @Override
    protected void hitInCreative(ServerPlayer player, ItemStack cutter, BlockPos pos, @Nullable Direction face) {
        ServerLevel level = player.serverLevel();
        TreeFeller.Tree tree = treeOf(level, player, cutter, pos, level.getBlockState(pos));
        if (tree != null) {
            FallingTrees.fell(level, player, tree, pos);
        } else if (mayBeHalfATree(player, cutter, level.getBlockState(pos))) {
            FallingTrees.goOnWith(level, player, pos);
        }
    }

    /** Whoever sneaks wants the one log, and so does whoever set the cutter to it. */
    private static boolean wantsTheTree(ServerPlayer player, ItemStack cutter) {
        return cut(cutter) == Cut.WHOLE_TREE && !player.isSecondaryUseActive();
    }

    private static boolean mayBeHalfATree(ServerPlayer player, ItemStack cutter, BlockState state) {
        return wantsTheTree(player, cutter) && (state.is(BlockTags.LOGS) || TreeFeller.isRoot(state));
    }

    /** The tree this log is of, or nothing: it is no tree's, or the player wants the one log. */
    private static TreeFeller.@Nullable Tree treeOf(ServerLevel level, ServerPlayer player, ItemStack cutter, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS) || !wantsTheTree(player, cutter)) {
            return null;
        }
        TreeFeller.Tree tree = TreeFeller.treeAt(level, pos, GearStats.cutterMostLogs());
        return tree.isGrown() && tree.logs().contains(pos) ? tree : null;
    }

    // ---- a click with it

    /** Strips, scrapes and unwaxes as an axe does, and trims a vine as shears do. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        UseOnContext asAxe = with(Items.DIAMOND_AXE, context);
        UseOnContext asShears = with(Items.SHEARS, context);
        if (player == null || !GearPower.works(player, stack)) {
            BlockState state = context.getLevel().getBlockState(context.getClickedPos());
            boolean wouldDo = WITH_AN_AXE.stream().anyMatch(ability -> state.getToolModifiedState(asAxe, ability, true) != null)
                    || state.getToolModifiedState(asShears, ItemAbilities.SHEARS_TRIM, true) != null;
            return refused(wouldDo, stack, player);
        }
        InteractionResult did = Items.DIAMOND_AXE.useOn(asAxe);
        if (!did.consumesAction()) {
            did = Items.SHEARS.useOn(asShears);
        }
        return paid(did, stack, player);
    }

    /** The same click with another tool: a block asks the one in the click what it can do. */
    private static UseOnContext with(Item tool, UseOnContext context) {
        return new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), new ItemStack(tool),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!GearPower.works(player, stack)) {
            return refused(target instanceof IShearable wool
                    && wool.isShearable(player, new ItemStack(Items.SHEARS), target.level(), target.blockPosition()), stack, player);
        }
        return paid(Items.SHEARS.interactLivingEntity(stack, player, target, hand), stack, player);
    }

    /** A click with an empty cutter does nothing, and says so where a charged one would have done something. */
    static InteractionResult refused(boolean wouldDo, ItemStack stack, @Nullable Player player) {
        if (wouldDo && player instanceof ServerPlayer server) {
            server.displayClientMessage(GearPower.saysWhyNot(stack), true);
        }
        return InteractionResult.PASS;
    }

    static InteractionResult paid(InteractionResult did, ItemStack stack, @Nullable Player player) {
        if (did.consumesAction() && player instanceof ServerPlayer server) {
            GearPower.pay(server, stack, GearPower.cost(stack, GearCost.BLOCK));
        }
        return did;
    }

    // ---- fighting with it

    @Override
    protected double hit(int grade) {
        return GearStats.cutterHit(grade);
    }

    @Override
    protected double hitSpeed() {
        return GearStats.cutterHitSpeed();
    }

    @Override
    public Component costs(ItemStack gear) {
        return Component.translatable("gui.actualgenerators.gear.costs.cutter", GearPower.saysPrice(gear, GearCost.BLOCK));
    }

    @Override
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return GearPower.liveGrade(stack) >= 0;
    }

    @Override
    protected void says(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("gui.actualgenerators.gear.cuts", cut(stack).label()).withStyle(ChatFormatting.GRAY));
    }
}
