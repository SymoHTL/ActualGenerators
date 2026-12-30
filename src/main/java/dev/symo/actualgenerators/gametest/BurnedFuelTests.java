package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A generator that uses something up pays the whole of it, however little of its power is drawn: with room in the
 * buffer for a part of a tick, a part of a tick is burned. The Annihilation Furnace owes what it could not pay
 * ({@code AnnihilationFurnaceTests}); the Geothermal Tap draws no more heat than there is room for.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BurnedFuelTests {
    private static final String TOWER = "tower";
    private static final BlockPos AT = new BlockPos(2, 1, 2);
    /** Longer than any of them takes for one load, and four times that for the slow consumer. */
    private static final int LONG_ENOUGH = 1_500;

    private BurnedFuelTests() {
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheCopper(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.CORROSION_CELL.get(), 1_200, () -> EnergyBalanceTests.at(helper, AT, CorrosionCellBlockEntity.class)
                .inputHandler().insertItem(0, new ItemStack(Items.COPPER_BLOCK), false));
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheEnchantment(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.ENCHANTMENT_COMBUSTOR.get(), 1_000, () -> EnergyBalanceTests.at(helper, AT, EnchantmentCombustorBlockEntity.class)
                .inputHandler().insertItem(0, EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 1), false));
    }

    @GameTest(template = TOWER)
    public static void aSlowConsumerGetsAllOfTheLight(GameTestHelper helper) {
        paysAllOfIt(helper, ModBlocks.PHOTOVORE.get(), 200, () -> helper.setBlock(AT.above(2), Blocks.GLOWSTONE));
    }

    /**
     * One load of fuel three times: once with every FE drawn at once, and twice behind a full buffer that somebody draws
     * from, a quarter of the machine's pace and nearly all of it.
     *
     * @param ticks what one load takes it
     */
    private static void paysAllOfIt(GameTestHelper helper, Block generator, int ticks, Runnable load) {
        long[] whole = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(AT, generator);
                    load.run();
                })
                .thenExecuteAfter(2, () -> {
                    whole[0] = drawn(helper, LONG_ENOUGH, Long.MAX_VALUE);
                    helper.assertTrue(whole[0] > ticks, "the rig: one load made " + whole[0] + " FE");
                    behindAFullBuffer(helper, generator, load);
                })
                .thenExecuteAfter(2, () -> {
                    paidSlowly(helper, whole[0], ticks, 25);
                    behindAFullBuffer(helper, generator, load);
                })
                // Its last tick is a small rest here, and was paid in full: 1.98 times the worth of an item a config burns in one tick.
                .thenExecuteAfter(2, () -> paidSlowly(helper, whole[0], ticks, 93))
                .thenSucceed();
    }

    private static void behindAFullBuffer(GameTestHelper helper, Block generator, Runnable load) {
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(AT, generator);
        MachineEnergyStorage buffer = buffer(helper);
        buffer.setEnergy(buffer.capacity());
        load.run();
    }

    private static void paidSlowly(GameTestHelper helper, long whole, int ticks, int percent) {
        long pace = whole / ticks;
        long full = buffer(helper).stored();
        long slowly = drawn(helper, 5 * LONG_ENOUGH, Math.max(1, pace * percent / 100)) - full;
        helper.assertTrue(slowly >= whole - pace / 8 && slowly <= whole + pace / 8,
                "a load worth " + whole + " FE paid " + slowly + " FE to somebody who drew " + percent + " percent of its pace, " + pace + " FE a tick");
    }

    /** What came out of it, with what still lies in its buffer at the end. */
    private static long drawn(GameTestHelper helper, int ticks, long aTick) {
        long[] drawn = new long[1];
        Hurried.tick(helper.getLevel(), helper.absolutePos(AT), ticks, () -> {
            MachineEnergyStorage buffer = buffer(helper);
            drawn[0] += buffer.consume(Math.min(aTick, buffer.stored()));
        });
        return drawn[0] + buffer(helper).stored();
    }

    private static MachineEnergyStorage buffer(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, AT, MachineBlockEntity.class).energyStorage();
    }
}
