package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A graded hatch is a bigger door: an energy hatch lends the controller behind it a bigger
 * buffer and takes it back when it goes -- but never what the buffer holds; an item hatch has
 * more slots that hold more each; a fluid hatch has a bigger tank. Symo's ask, 2026-09-09: hatch
 * tiers like Mekanism's and Modular Machinery's, for item and fluid hatches too, so an array
 * that makes tens of millions a tick has somewhere to put it.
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
                    helper.setBlock(WALL, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands with a plain energy hatch in its wall");
                    plain[0] = furnace.energyStorage().capacity();
                    helper.assertTrue(lent > 0, "a netherite energy hatch lends something");
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a graded hatch is a hatch: the box still stands");
                    helper.assertValueEqual(furnace.energyStorage().capacity(), plain[0] + lent,
                            "and the buffer grew by what the netherite hatch lends");
                    helper.assertValueEqual(furnace.hatchEnergyBonus(), lent, "which the controller reports");
                    helper.assertTrue(hatch(helper, WALL).energyStorage() == furnace.energyStorage(),
                            "and the hatch's own window shows that buffer");
                    furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
                    helper.setBlock(WALL, ModBlocks.ENERGY_OUTPUT_HATCH.get());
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
    public static void aGradedItemHatchHasMoreSlotsThatHoldMore(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        int plainSlots = ServerConfig.hatchItemSlots(MachineTier.NONE);
        int slots = ServerConfig.hatchItemSlots(MachineTier.NETHERITE);
        int each = ServerConfig.hatchItemsPerSlot(MachineTier.NETHERITE);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> !pos.equals(WALL));
                    helper.setBlock(WALL, ModBlocks.ITEM_INPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands");
                    helper.assertValueEqual(hatch(helper, WALL).items().getSlots(), plainSlots, "a plain hatch has the plain slots");
                    helper.assertValueEqual(furnace.inputItems().getSlots(), plainSlots, "which are what the furnace works from");
                    helper.assertValueEqual(furnace.inputItems().getSlotLimit(0), ServerConfig.hatchItemsPerSlot(MachineTier.NONE),
                            "a stack each");
                    helper.setBlock(WALL, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a graded hatch is a hatch");
                    HatchBlockEntity hatch = hatch(helper, WALL);
                    helper.assertValueEqual(hatch.items().getSlots(), slots, "a netherite hatch has the netherite slots");
                    helper.assertValueEqual(hatch.items().getSlotLimit(0), each, "holding the netherite count each");
                    helper.assertValueEqual(furnace.inputItems().getSlots(), slots, "and the furnace works from all of them");
                    helper.assertValueEqual(furnace.inputItems().capacity(), (long) slots * each, "at that capacity");
                    helper.assertTrue(hatch.items().insertItem(0, new ItemStack(Items.COBBLESTONE, each), false).isEmpty(),
                            "a slot takes the whole count");
                    helper.assertValueEqual(furnace.held(), each, "which the furnace counts as held");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aGradedFluidHatchHasABiggerTank(GameTestHelper helper) {
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos hatch = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        int plain = ServerConfig.hatchFluidCapacity(MachineTier.NONE);
        int graded = ServerConfig.hatchFluidCapacity(MachineTier.NETHERITE);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.FLUID_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "the plate stands");
                    helper.assertValueEqual(hatch(helper, hatch).tank().getCapacity(), plain, "a plain hatch's tank is the plain size");
                    helper.assertValueEqual(entity.outputTanks().getTankCapacity(0), plain, "which is where the tap's corium goes");
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    GeothermalTapBlockEntity entity = tap(helper, tap);
                    helper.assertTrue(entity.isFormed(), "a graded hatch is a hatch");
                    helper.assertValueEqual(hatch(helper, hatch).tank().getCapacity(), graded, "a netherite hatch's tank is the netherite size");
                    helper.assertValueEqual(entity.outputTanks().getTankCapacity(0), graded, "and the tap sees it");
                })
                .thenSucceed();
    }

    private static AnnihilationFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static GeothermalTapBlockEntity tap(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }
}
