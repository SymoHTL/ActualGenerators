package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.Locale;

/**
 * A pickaxe and shovel in one that tunes itself to what it digs: the more of a block it has cut,
 * the faster it cuts it ({@link Tuning}). It digs one block, the 3x3 round it or a whole vein.
 *
 * <p>Every block goes through the player's own hands ({@code gameMode.destroyBlock}), so a claim is
 * asked for each, the enchantments on the drill count for each, and each is paid for on its own.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public class TuningDrillItem extends ArcToolItem {
    public enum Mode {
        SINGLE, FACE, VEIN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component label() {
            return Component.translatable("gui.actualgenerators.gear.mode." + id());
        }
    }

    /** Set while a drill takes its other blocks: they bring none of their own. Server thread only. */
    private static boolean takingTheRest;

    public TuningDrillItem(Properties properties) {
        super(properties);
    }

    public static Mode mode(ItemStack drill) {
        int set = drill.getOrDefault(ModDataComponents.GEAR_SETTING.get(), 0);
        return set > 0 && set < Mode.values().length ? Mode.values()[set] : Mode.SINGLE;
    }

    public static void setMode(ItemStack drill, Mode mode) {
        if (mode == Mode.SINGLE) {
            drill.remove(ModDataComponents.GEAR_SETTING.get());
        } else {
            drill.set(ModDataComponents.GEAR_SETTING.get(), mode.ordinal());
        }
    }

    public static Tuning tuning(ItemStack drill) {
        return drill.getOrDefault(ModDataComponents.TUNING.get(), Tuning.NONE);
    }

    /** How much faster it is on a block it has cut this many of, in permille of its own speed. */
    public static int gainPermille(int cut) {
        int whole = GearStats.tuningBlocks();
        return (int) ((long) GearStats.tuningGain() * Math.min(cut, whole) / whole);
    }

    // ---- digging one block

    /** Whether a drill is the tool for it at all. */
    static boolean digs(BlockState state) {
        return DrillReach.isDugWithAPickaxeOrAShovel(state);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        int grade = GearPower.liveGrade(stack);
        if (grade < 0 || !digs(state)) {
            return 1.0F;
        }
        return GearStats.digSpeed(grade) * (1.0F + gainPermille(tuning(stack).cut(state)) / 1000.0F);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        int grade = GearPower.liveGrade(stack);
        return grade >= 0 && digs(state) && !state.is(GearStats.tooHard(grade));
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return GearPower.liveGrade(stack) >= 0 && (ability == ItemAbilities.PICKAXE_DIG || ability == ItemAbilities.SHOVEL_DIG);
    }

    /** The game calls this before the block is gone, and not at all in creative. */
    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!(miner instanceof ServerPlayer player) || GearPower.liveGrade(stack) < 0) {
            return true;
        }
        List<BlockPos> rest = takingTheRest ? List.of()
                : DrillReach.alongWith(level, player, stack, pos, DrillReach.faceOf(level, player, pos, state));
        int cost = DrillReach.cost(level, pos, state);
        if (cost > 0) {
            GearPower.pay(player, stack, cost);
        }
        tune(stack, state);
        take(player, stack, rest);
        return true;
    }

    private static void tune(ItemStack stack, BlockState state) {
        if (!digs(state)) {
            return;
        }
        Tuning before = tuning(stack);
        Tuning after = before.withOneMore(state, GearStats.tuningBlocks());
        if (after != before) {
            stack.set(ModDataComponents.TUNING.get(), after);
        }
    }

    /** The other blocks, each as if the player had broken it. */
    private static void take(ServerPlayer player, ItemStack drill, List<BlockPos> rest) {
        if (rest.isEmpty()) {
            return;
        }
        takingTheRest = true;
        try {
            for (BlockPos pos : rest) {
                // Something that heard of the block before may have taken the drill, or emptied it.
                if (player.getMainHandItem() != drill || !GearPower.canPay(player, drill, 0)) {
                    return;
                }
                if (player.level().mayInteract(player, pos)) {
                    player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            takingTheRest = false;
        }
    }

    /**
     * The moment a block is hit. In creative the block goes at once and {@link #mineBlock} is never
     * asked, so the others go here; in every other mode a drill that cannot dig says why.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        if (!(tool.getItem() instanceof ArcToolItem) || tool.getItem() instanceof ArcCasterItem) {
            return;
        }
        if (GearPower.grade(tool) < 0 || !player.hasInfiniteMaterials() && GearPower.energy(tool) <= 0) {
            player.displayClientMessage(GearPower.saysWhyNot(tool), true);
        } else if (player.isCreative() && tool.getItem() instanceof TuningDrillItem) {
            Direction face = event.getFace();
            BlockPos pos = event.getPos();
            take(player, tool, DrillReach.alongWith(player.level(), player, tool, pos,
                    face != null ? face : DrillReach.faceOf(player.level(), player, pos, player.level().getBlockState(pos))));
        }
    }

    // ---- fighting with it

    @Override
    protected double hit(int grade) {
        return GearStats.drillHit(grade);
    }

    /** As the game's pickaxes. */
    @Override
    protected double hitSpeed() {
        return -2.8;
    }

    @Override
    protected void says(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("gui.actualgenerators.gear.digs", mode(stack).label()).withStyle(ChatFormatting.GRAY));
    }
}
