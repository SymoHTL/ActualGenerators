package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * A pickaxe and shovel in one that tunes itself to what it digs: the more of a block it has cut,
 * the faster it cuts it ({@link Tuning}). It digs one block, the 3x3 round it or a whole vein.
 *
 * <p>Every block goes through the player's own hands ({@code gameMode.destroyBlock}), so a claim is
 * asked for each, the enchantments on the drill count for each, and each is paid for on its own.
 */
public class TuningDrillItem extends ArcToolItem {
    public enum Mode {
        SINGLE, FACE, VEIN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** What it digs, in a word: a Wide Field makes the face it digs a wider one. */
        public Component label(ItemStack drill) {
            int wide = GearStats.faceReach(GearModules.on(drill)) * 2 + 1;
            return this == FACE ? Component.translatable("gui.actualgenerators.gear.mode.face", Numbers.grouped(wide))
                    : Component.translatable("gui.actualgenerators.gear.mode." + id());
        }

        /** The same in a sentence; how far a vein goes is a number of the server's, and more with an Area Module. */
        public Component tip(ItemStack drill) {
            String key = "gui.actualgenerators.gear.mode." + id() + ".tip";
            int most = GearStats.veinBlocks(GearModules.on(drill));
            return this == VEIN ? Component.translatable(Counted.key(key, most), Numbers.grouped(most)) : Component.translatable(key);
        }
    }

    /** The mode has these bits of the tool's setting, its modules' switches the ones above ({@link GearModules}). */
    private static final int MODE_BITS = 0xFF;

    public TuningDrillItem(Properties properties) {
        super(properties);
    }

    @Override
    public GearModule.Host host() {
        return GearModule.Host.DRILL;
    }

    public static Mode mode(ItemStack drill) {
        int set = GearModules.setting(drill) & MODE_BITS;
        return set < Mode.values().length ? Mode.values()[set] : Mode.SINGLE;
    }

    public static void setMode(ItemStack drill, Mode mode) {
        GearModules.set(drill, GearModules.setting(drill) & ~MODE_BITS | mode.ordinal());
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
        return GearStats.digSpeed(grade, GearModules.on(stack)) * (1.0F + gainPermille(tuning(stack).cut(state)) / 1000.0F);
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
        List<BlockPos> rest = Swing.isGathering() ? List.of()
                : DrillReach.alongWith(level, player, stack, pos, DrillReach.faceOf(level, player, pos, state));
        long cost = DrillReach.cost(level, stack, pos, state);
        if (cost > 0) {
            GearPower.pay(player, stack, cost);
        }
        tune(stack, state);
        if (!rest.isEmpty()) {
            take(player, stack, pos, rest);
        } else if (!Swing.isGathering()) {
            Swing.alone(player.serverLevel(), player, stack, pos);
        }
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
    private static void take(ServerPlayer player, ItemStack drill, BlockPos hit, List<BlockPos> rest) {
        Swing.with(player.serverLevel(), player, hit, () -> {
            for (BlockPos pos : rest) {
                // Something that heard of the block before may have taken the drill, or emptied it.
                if (player.getMainHandItem() != drill || !GearPower.works(player, drill)) {
                    return;
                }
                if (player.level().mayInteract(player, pos)) {
                    player.gameMode.destroyBlock(pos);
                }
            }
        });
    }

    /** The others go before the block that is hit; the drill is not tuned by it. */
    @Override
    protected void hitInCreative(ServerPlayer player, ItemStack drill, BlockPos pos, @Nullable Direction face) {
        take(player, drill, pos, DrillReach.alongWith(player.level(), player, drill, pos,
                face != null ? face : DrillReach.faceOf(player.level(), player, pos, player.level().getBlockState(pos))));
    }

    // ---- fighting with it

    @Override
    protected double hit(int grade) {
        return GearStats.drillHit(grade);
    }

    @Override
    protected double hitSpeed() {
        return GearStats.drillHitSpeed();
    }

    @Override
    public Component costs(ItemStack gear) {
        return Component.translatable("gui.actualgenerators.gear.costs.drill", GearPower.saysPrice(gear, GearCost.BLOCK));
    }

    @Override
    protected void says(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("gui.actualgenerators.gear.digs", mode(stack).label(stack)).withStyle(ChatFormatting.GRAY));
    }
}
