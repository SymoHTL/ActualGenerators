package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** One machine by itself, and how evenly it works. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ShifterPaceTests {
    private static final String FIELD = "field";
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(12, 2, 11);
    private static final BlockPos ROCK = new BlockPos(4, 5, 3);
    private static final int WIDE = 16;
    /** The stretch an eye sees as one: a second. */
    private static final int SECOND = 20;
    /** What a machine takes at once with four Stack Upgrades, with three, and with four and the Ultimate Tier Upgrade. */
    private static final int FOUR_STACKS = 9;
    private static final int THREE_STACKS = 7;
    private static final int ULTIMATE = 14 * FOUR_STACKS;

    private ShifterPaceTests() {
    }

    /** What a hill is made of: a new kind every few blocks, and another rock altogether from halfway down. */
    private static Block rock(int x, int y, int z, int tall) {
        int kind = (int) Math.floorMod(Mth.getSeed(x, y, z) >> 16, 100L);
        return kind < 2 ? Blocks.COAL_ORE : kind < 4 ? Blocks.IRON_ORE : kind < 5 ? Blocks.REDSTONE_ORE : kind < 7 ? Blocks.DIRT
                : kind < 13 ? Blocks.ANDESITE : kind < 16 ? Blocks.TUFF : kind < 20 ? Blocks.GRANITE : kind < 24 ? Blocks.DIORITE
                : y < tall / 2 ? Blocks.DEEPSLATE : Blocks.STONE;
    }

    /** With every upgrade: 126 blocks at a time, and hardly a tick between two batches. */
    @GameTest(template = FIELD, timeoutTicks = 1200, batch = "pace")
    public static void aFittedShifterDigsEvenlyFromItsFirstBlock(GameTestHelper helper) {
        digs(helper, Map.of(UpgradeType.SPEED, 4, UpgradeType.OVERCLOCK, 4, UpgradeType.STACK, 4, UpgradeType.ENERGY, 16), 6);
    }

    @GameTest(template = FIELD, timeoutTicks = 1200, batch = "pace")
    public static void aShifterThatNeverWarmsUpDigsEvenlyToo(GameTestHelper helper) {
        digs(helper, Map.of(UpgradeType.SPEED, 4, UpgradeType.STACK, 4, UpgradeType.ENERGY, 16), 6);
    }

    /** The work is a batch operation: 126 blocks in one go, and then the next. */
    @GameTest(template = FIELD, timeoutTicks = 1200, batch = "pace")
    public static void aBatchGoesAllAtOnce(GameTestHelper helper) {
        digs(helper, Map.of(UpgradeType.STACK, 4), 3);
    }

    private static void digs(GameTestHelper helper, Map<UpgradeType, Integer> upgrades, int tall) {
        List<BlockPos> hill = new ArrayList<>();
        BlockPos.betweenClosed(ROCK, ROCK.offset(WIDE - 1, tall - 1, WIDE - 1)).forEach(pos -> hill.add(pos.immutable()));
        hill.forEach(pos -> helper.setBlock(pos, rock(pos.getX(), pos.getY() - ROCK.getY(), pos.getZ(), tall)));
        BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
        shifter.tierSlot().setStackInSlot(0, new ItemStack(ModItems.ULTIMATE_TIER_UPGRADE.get()));
        shifter.setArea(new WorkArea(WIDE, tall, WIDE, ROCK.getX() - MACHINE.getX() + (WIDE - 1) / 2,
                ROCK.getY() - MACHINE.getY() + (tall - 1) / 2, ROCK.getZ() - MACHINE.getZ() + (WIDE - 1) / 2));
        WorldMachineRigs.setMode(shifter, "break");
        watch(helper, shifter, MACHINE, upgrades, hill, state -> !state.isAir(), ULTIMATE, machine -> EnergyBalanceTests.empty(machine.outputHandler()));
    }

    /** Its siblings share the way they work: a Harvester cuts its batch and a Pump drains its own in one go as well. */
    @GameTest(template = ARENA, timeoutTicks = 600, batch = "pace")
    public static void aHarvesterCutsItsBatchAtOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 4);
        List<BlockPos> plants = WorldMachineRigs.around(at).stream().map(BlockPos::above).toList();
        BlockState ripe = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        plants.forEach(pos -> helper.setBlock(pos.below(), Blocks.FARMLAND));
        plants.forEach(pos -> helper.setBlock(pos, ripe));
        HarvesterBlockEntity harvester = WorldMachineRigs.stand(helper, at, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
        watch(helper, harvester, at, Map.of(UpgradeType.STACK, 3), plants, ripe::equals, THREE_STACKS,
                machine -> EnergyBalanceTests.empty(machine.outputHandler()));
    }

    @GameTest(template = ARENA, timeoutTicks = 600, batch = "pace")
    public static void aPumpDrainsItsBatchAtOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 3, 4);
        List<BlockPos> lava = new ArrayList<>(WorldMachineRigs.around(at.below()));
        lava.add(at.below());
        WorldMachineRigs.pool(helper, at, lava, Blocks.LAVA);
        PumpBlockEntity pump = WorldMachineRigs.stand(helper, at, ModBlocks.PUMP.get(), PumpBlockEntity.class);
        pump.setArea(WorldMachineRigs.sheet(-1));
        WorldMachineRigs.setMode(pump, "drain");
        watch(helper, pump, at, Map.of(UpgradeType.STACK, 4), lava, state -> state.getFluidState().isSource(), FOUR_STACKS,
                machine -> machine.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE));
    }

    /**
     * Watches a machine from the first place it works to the last. A batch goes in one tick, and no second in between takes less
     * than a fifth of what a second usually takes: a block of a new kind counts as four in its batch, which slows a machine and
     * does not bring it to a crawl. It was 1 of 45 while a new kind was worked alone.
     */
    private static <M extends AreaMachineBlockEntity> void watch(GameTestHelper helper, M machine, BlockPos at, Map<UpgradeType, Integer> upgrades,
                                                                 List<BlockPos> places, Predicate<BlockState> isToDo, int atOnce,
                                                                 Consumer<M> empties) {
        upgrades.forEach((type, count) -> ShowroomStations.upgrade(helper, at, type, count));
        List<Integer> done = new ArrayList<>();
        int[] left = {places.size()};
        helper.onEachTick(() -> {
            WorldMachineRigs.power(machine);
            empties.accept(machine);
            int now = (int) places.stream().filter(pos -> isToDo.test(helper.getBlockState(pos))).count();
            if (left[0] > 0 && (now < left[0] || !done.isEmpty())) {
                done.add(left[0] - now);
            }
            left[0] = now;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(left[0] == 0, left[0] + " of " + places.size() + " are still to do");
            int most = done.stream().mapToInt(Integer::intValue).max().orElseThrow();
            helper.assertTrue(most == atOnce, "it takes " + most + " at once, not the " + atOnce + " of its batch: "
                    + done.subList(0, Math.min(60, done.size())));
            if (places.size() <= atOnce) {
                return;
            }
            List<Integer> seconds = new ArrayList<>();
            for (int from = 0; from + SECOND <= done.size(); from++) {
                seconds.add(done.subList(from, from + SECOND).stream().mapToInt(Integer::intValue).sum());
            }
            helper.assertTrue(!seconds.isEmpty(), "the rig: it was done after " + done.size() + " ticks");
            int usual = seconds.stream().sorted().toList().get(seconds.size() / 2);
            int slowest = seconds.stream().mapToInt(Integer::intValue).min().orElseThrow();
            helper.assertTrue(slowest * 5 >= usual, "it takes " + slowest + " in the second that begins " + seconds.indexOf(slowest)
                    + " ticks after its first one, and " + usual + " in a usual one");
        });
    }
}
