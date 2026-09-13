package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The first machine of the progression. What matters: a 3x3 box of refractory bricks three or
 * four tall is a furnace and nothing else is; the hatches are its only doors, hold the goods and
 * know which way they open; steel comes out of dust and blend; the fire burns only while
 * something is being made; and a taller box is a faster one.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CrudeBlastFurnaceTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final BlockPos CONTROLLER = MultiblockRigs.controllerPos(CORNER, 3);
    /** The middle of each side wall, one up: where the rigs set their item hatches. */
    private static final BlockPos WEST_HATCH = CORNER.offset(0, 1, 1);
    private static final BlockPos EAST_HATCH = CORNER.offset(2, 1, 1);

    private CrudeBlastFurnaceTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void formsAtThreeOrFourTallAndAnEnergyHatchIsAForeignBlock(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 3))
                .thenExecuteAfter(2, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.isFormed(), "a 3x3x3 of refractory bricks is a furnace");
                    helper.assertValueEqual(furnace.maxBatch(), 1, "one block inside, one at a time");
                    helper.assertValueEqual(furnace.draftPermille(), 1000, "the shortest box is the base draft");
                    helper.assertValueEqual(furnace.structure().hatches().size(), 2, "both item hatches are in its wall");
                    build(helper, 4);
                })
                .thenExecuteAfter(2, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.isFormed(), "and so is a 3x4x3");
                    helper.assertValueEqual(furnace.maxBatch(), 2, "two blocks inside, two at a time");
                    helper.assertValueEqual(furnace.draftPermille(), 1333, "a course taller is a third more draft");
                    helper.setBlock(WEST_HATCH, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper).isFormed(),
                            "there is no FE in a brick furnace, so an energy hatch in its wall is a foreign block");
                    helper.setBlock(WEST_HATCH, ModBlocks.REDSTONE_HATCH.get());
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(furnace(helper).isFormed(), "a redstone hatch is welcome"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void steelComesOutOfDustAndBlendThroughTheHatchesAndTheFireBurnsOnlyWhileWorking(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> build(helper, 4))
                .thenExecuteAfter(2, () -> {
                    IItemHandler door = door(helper, WEST_HATCH);
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(Items.COAL), false).isEmpty(),
                            "coal goes in through the input hatch");
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.IRON_DUST.get(), 4), false).isEmpty(),
                            "so does the charge");
                    helper.assertTrue(ItemHandlerHelper.insertItem(door, new ItemStack(ModItems.CALCITE_BLEND.get(), 2), false).isEmpty(),
                            "and the flux");
                    IItemHandler slots = hatch(helper, WEST_HATCH).items();
                    helper.assertTrue(slots.getStackInSlot(0).is(Items.COAL), "coal lands in the hatch's own first slot");
                    helper.assertTrue(slots.getStackInSlot(1).is(ModItems.IRON_DUST.get()), "dust in the next");
                    helper.assertValueEqual(furnace(helper).inputItems().count(), 7, "and the furnace reads all of it as its charge");
                    helper.assertTrue(door.extractItem(1, 1, true).isEmpty(),
                            "and nothing takes the charge back out through an input hatch's face");
                    helper.assertTrue(door(helper, EAST_HATCH).extractItem(0, 1, true).isEmpty(),
                            "nor is there anything in the output hatch yet");
                })
                .thenExecuteAfter(3, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    helper.assertTrue(furnace.lit(), "the fire is lit");
                    helper.assertValueEqual(furnace.fuelPool(), 1600 - 2 * 200,
                            "a coal is 1600 burn ticks and a lot of two cost 200 each");
                    helper.assertValueEqual(furnace.inputItems().count(), 0,
                            "the charge and the coal are gone from the hatch the moment the operation starts");
                    helper.assertValueEqual(furnace.duration(), 300, "400 ticks at a 3-tall is 300 at a 4-tall");
                })
                .thenExecuteAfter(310, () -> {
                    CrudeBlastFurnaceBlockEntity furnace = furnace(helper);
                    ItemStack out = hatch(helper, EAST_HATCH).items().getStackInSlot(0);
                    helper.assertTrue(out.is(ModItems.STEEL_INGOT.get()) && out.getCount() == 2,
                            "two steel, one per block of interior, in the output hatch's slot; got " + out);
                    helper.assertValueEqual(furnace.fuelPool(), 1200, "and nothing burnt while it waited for more");
                    helper.assertValueEqual(door(helper, EAST_HATCH).extractItem(0, 64, false).getCount(), 2,
                            "the output hatch's face hands the steel out");
                })
                .thenSucceed();
    }

    /** A box of the given height, an item input hatch in the west wall and an item output hatch in the east. */
    private static void build(GameTestHelper helper, int height) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.REFRACTORY_BRICKS.get(),
                3, height, 3, pos -> true);
        helper.setBlock(WEST_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(EAST_HATCH, ModBlocks.ITEM_OUTPUT_HATCH.get());
    }

    private static CrudeBlastFurnaceBlockEntity furnace(GameTestHelper helper) {
        if (helper.getBlockEntity(CONTROLLER) instanceof CrudeBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new IllegalStateException("no crude blast furnace at " + CONTROLLER);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new IllegalStateException("no hatch at " + pos);
    }

    /** What a hatch hands out on its outer face: its own slots, through the face's rules. */
    private static IItemHandler door(GameTestHelper helper, BlockPos hatch) {
        Direction outside = hatch.getX() == CORNER.getX() ? Direction.WEST : Direction.EAST;
        IItemHandler door = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(hatch), outside);
        if (door == null) {
            throw new IllegalStateException("no item handler on the hatch at " + hatch);
        }
        return door;
    }
}
