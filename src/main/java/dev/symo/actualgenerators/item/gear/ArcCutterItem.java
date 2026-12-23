package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.world.TreeFeller;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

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

    /** The game calls this before the block is gone, and not at all in creative: there it cuts one block. */
    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!(miner instanceof ServerPlayer player) || !(level instanceof ServerLevel server) || GearPower.liveGrade(stack) < 0) {
            return true;
        }
        TreeFeller.Tree tree = null;
        if (!felling && state.is(BlockTags.LOGS) && !player.isSecondaryUseActive()) {
            tree = TreeFeller.treeAt(server, pos, GearStats.cutterMostLogs());
            if (!tree.isGrown() || !tree.logs().contains(pos)) {
                tree = null;
            }
        }
        if (state.getDestroySpeed(level, pos) != 0 && !state.is(BlockTags.LEAVES)) {
            GearPower.pay(player, stack, GearStats.energyPerBlock());
        }
        if (tree != null) {
            fell(server, player, stack, tree, pos);
        }
        return true;
    }

    private static void fell(ServerLevel level, ServerPlayer player, ItemStack cutter, TreeFeller.Tree tree, BlockPos cut) {
        felling = true;
        try {
            for (BlockPos pos : tree.logsFromTheTop()) {
                if (pos.equals(cut)) {
                    continue;
                }
                if (player.getMainHandItem() != cutter || !GearPower.canPay(player, cutter, GearStats.energyPerBlock())) {
                    return;
                }
                if (level.getBlockState(pos).is(BlockTags.LOGS) && level.mayInteract(player, pos)) {
                    player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            felling = false;
        }
        for (BlockPos pos : tree.leaves()) {
            BlockState leaf = level.getBlockState(pos);
            if (leaf.is(BlockTags.LEAVES) && AsPlayer.breaking(level, player, pos, leaf) == AsPlayer.Break.MINE) {
                Block.dropResources(leaf, level, pos);
                level.removeBlock(pos, false);
            }
        }
    }

    // ---- a click with it

    /** Strips, scrapes and unwaxes as an axe does, and trims a vine as shears do. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        if (GearPower.liveGrade(stack) < 0) {
            return InteractionResult.PASS;
        }
        InteractionResult did = Items.DIAMOND_AXE.useOn(context);
        if (!did.consumesAction()) {
            did = Items.SHEARS.useOn(context);
        }
        return paid(did, stack, context.getPlayer());
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (GearPower.liveGrade(stack) < 0) {
            return InteractionResult.PASS;
        }
        return paid(Items.SHEARS.interactLivingEntity(stack, player, target, hand), stack, player);
    }

    private static InteractionResult paid(InteractionResult did, ItemStack stack, @Nullable Player player) {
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

    /** As the game's better axes. */
    @Override
    protected double hitSpeed() {
        return -3.0;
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
