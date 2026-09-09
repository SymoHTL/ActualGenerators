package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A graded hatch lends the controller behind it a bigger buffer, slot or tank, and takes it back
 * when it goes -- but never what the buffer holds. Symo's ask, 2026-09-09: hatch tiers like
 * Mekanism's and Modular Machinery's, for item and fluid hatches too, so an array that makes
 * tens of millions a tick has somewhere to put it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class HatchTierTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** The middle of the east wall of a 3x7x3 box. */
    private static final BlockPos WALL = CORNER.offset(2, 3, 1);

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedEnergyHatchLendsTheBufferAndTheBufferKeepsItsChargeWhenItGoes(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        long lent = ServerConfig.hatchEnergyCapacity(MachineTier.NETHERITE);
        long[] plain = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> !pos.equals(WALL));
                    helper.setBlock(WALL, ModBlocks.ENERGY_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands with a plain energy hatch in its wall");
                    plain[0] = furnace.energyStorage().capacity();
                    helper.assertTrue(lent > 0, "a netherite energy hatch lends something");
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ENERGY, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a graded hatch is a hatch: the box still stands");
                    helper.assertValueEqual(furnace.energyStorage().capacity(), plain[0] + lent,
                            "and the buffer grew by what the netherite hatch lends");
                    helper.assertValueEqual(furnace.hatchEnergyBonus(), lent, "which the controller reports");
                    furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
                    helper.setBlock(WALL, ModBlocks.ENERGY_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.energyStorage().capacity(), plain[0], "the plain hatch back: the plain buffer");
                    helper.assertValueEqual(furnace.energyStorage().stored(), plain[0] + lent,
                            "and every FE that was in it is still in it");
                    helper.assertTrue(furnace.energyStorage().isFull(), "over-full counts as full");
                    helper.assertValueEqual(furnace.energyStorage().generate(1), 0L, "so nothing more goes in");
                    helper.assertValueEqual(furnace.energyStorage().consume(lent), lent, "but all of it comes out");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedItemHatchLendsEveryInputSlotRoom(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        int lent = ServerConfig.hatchItemCapacity(MachineTier.NETHERITE);
        int[] plain = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> !pos.equals(WALL));
                    helper.setBlock(WALL, ModBlocks.ITEM_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands");
                    plain[0] = furnace.inputSlotLimit();
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ITEM, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.inputSlotLimit(), plain[0] + lent, "a slot holds what the netherite hatch lends on top");
                    helper.assertValueEqual(furnace.inputHandler().getSlotLimit(0), plain[0] + lent, "and the handler agrees");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedFluidHatchLendsTheTankMillibuckets(GameTestHelper helper) {
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        int lent = ServerConfig.hatchFluidCapacity(MachineTier.NETHERITE);
        int[] plain = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.FLUID_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "the plate stands");
                    plain[0] = entity.tankCapacity();
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertValueEqual(entity.tankCapacity(), plain[0] + lent, "the tank grew by what the netherite hatch lends");
                })
                .thenSucceed();
    }

    private static AnnihilationFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static GeothermalTapBlockEntity tap(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }
}
