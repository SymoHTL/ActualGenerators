package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.AsPlayer;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Axe and shears in one. A log of a tree that has its foot on earth and leaves of its own brings the
 * whole tree down ({@link TreeFeller}, the way the Harvester finds one); any other log is one log.
 *
 * <p>The logs go through the player's hands and are paid for one by one, from the top down, so a
 * crystal that runs dry leaves the trunk standing. The leaves go with the last log and drop what
 * they drop when they decay.
 */
public class ArcCutterItem extends ArcToolItem {
    /** Set while a cutter takes the rest of a tree: those logs fell no trees of their own. Server thread only. */
    private static boolean felling;

    /** As the game's shears. */
    private static final float SHEARS_ON_LEAVES = 15.0F;
    private static final float SHEARS_ON_WOOL = 5.0F;
    /** What the game's axe does on a click. */
    private static final List<ItemAbility> WITH_AN_AXE = List.of(ItemAbilities.AXE_STRIP, ItemAbilities.AXE_SCRAPE, ItemAbilities.AXE_WAX_OFF);

    public ArcCutterItem(Properties properties) {
        super(properties);
    }

    // ---- digging

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        int grade = GearPower.liveGrade(stack);
        if (grade < 0) {
            return 1.0F;
        }
        if (state.is(BlockTags.LEAVES) || state.is(Blocks.COBWEB)) {
            return SHEARS_ON_LEAVES;
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            return GearStats.digSpeed(grade);
        }
        return state.is(BlockTags.WOOL) ? SHEARS_ON_WOOL : 1.0F;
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
        TreeFeller.Tree tree = felling ? null : treeOf(server, player, pos, state);
        if (state.getDestroySpeed(level, pos) != 0 && !state.is(BlockTags.LEAVES)) {
            GearPower.pay(player, stack, GearStats.energyPerBlock());
        }
        if (tree != null) {
            fell(server, player, stack, tree, pos);
        }
        return true;
    }

    /** The rest of the tree goes before the log that is hit. Nothing drops, as from any block broken in creative. */
    @Override
    protected void hitInCreative(ServerPlayer player, ItemStack cutter, BlockPos pos, @Nullable Direction face) {
        ServerLevel level = player.serverLevel();
        TreeFeller.Tree tree = treeOf(level, player, pos, level.getBlockState(pos));
        if (tree != null) {
            fell(level, player, cutter, tree, pos);
        }
    }

    /** The tree this log is of, or nothing: it is no tree's, or the player wants the one log. */
    private static TreeFeller.@Nullable Tree treeOf(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS) || player.isSecondaryUseActive()) {
            return null;
        }
        TreeFeller.Tree tree = TreeFeller.treeAt(level, pos, GearStats.cutterMostLogs());
        return tree.isGrown() && tree.logs().contains(pos) ? tree : null;
    }

    private static void fell(ServerLevel level, ServerPlayer player, ItemStack cutter, TreeFeller.Tree tree, BlockPos cut) {
        List<BlockPos> wood = new ArrayList<>(tree.logsFromTheTop());
        wood.addAll(TreeFeller.rootsOf(level, tree, GearStats.cutterMostLogs()));
        felling = true;
        try {
            for (BlockPos pos : wood) {
                if (pos.equals(cut)) {
                    continue;
                }
                if (player.getMainHandItem() != cutter || !GearPower.canPay(player, cutter, GearStats.energyPerBlock())) {
                    return;
                }
                BlockState state = level.getBlockState(pos);
                if ((state.is(BlockTags.LOGS) || TreeFeller.isRoot(state)) && level.mayInteract(player, pos)) {
                    player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            felling = false;
        }
        for (BlockPos pos : tree.leaves()) {
            BlockState leaf = level.getBlockState(pos);
            if (leaf.is(BlockTags.LEAVES) && AsPlayer.breaking(level, player, pos, leaf) == AsPlayer.Break.MINE) {
                if (!player.hasInfiniteMaterials()) {
                    Block.dropResources(leaf, level, pos);
                }
                level.removeBlock(pos, false);
            }
        }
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
            GearPower.pay(server, stack, GearStats.energyPerBlock());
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
    public Component costs() {
        return Component.translatable("gui.actualgenerators.gear.costs.cutter", Numbers.grouped(GearStats.energyPerBlock()));
    }

    @Override
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return GearPower.liveGrade(stack) >= 0;
    }

    @Override
    protected void says(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("gui.actualgenerators.gear.cuts").withStyle(ChatFormatting.GRAY));
    }
}
