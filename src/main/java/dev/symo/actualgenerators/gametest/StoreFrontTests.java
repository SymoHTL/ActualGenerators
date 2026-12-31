package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What a store's box is to those outside and inside it: a pipe at its front, a hand on a Crate in it, a block set into its middle. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StoreFrontTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** Ticks after which a box has heard of a change in its walls. */
    private static final int HEARD = 3;

    private StoreFrontTests() {
    }

    /** One of the three, what is asked of its front, and what a pipe that asked once was told. */
    private record Front(String name, StoreRigs.Store rig, BlockCapabilityCache<?, Direction> pipe) {
        private boolean offers() {
            return pipe.getCapability() != null;
        }
    }

    private static <T> Front front(GameTestHelper helper, StoreRigs.Store rig, BlockCapability<T, Direction> what) {
        return new Front(BuiltInRegistries.BLOCK.getKey(rig.controller()).getPath(), rig,
                BlockCapabilityCache.create(what, helper.getLevel(), helper.absolutePos(rig.controllerPos()), Direction.NORTH));
    }

    /** A pipe asks a block once and again only when it is told to: one laid before the store stands finds its front, and lets go of it with the walls. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aPipeLaidBeforeAStoreStandsFindsItsFront(GameTestHelper helper) {
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER, 3);
        StoreRigs.Store vault = StoreRigs.vault(helper, CORNER.east(6), 3);
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER.east(12), 3);
        StoreRigs.rack(helper, vault.inside(0, 0, 0), 0);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 64);
        List<Front> fronts = List.of(
                front(helper, tank.lay(HatchKind.FLUID), Capabilities.FluidHandler.BLOCK),
                front(helper, vault.lay(HatchKind.ENERGY), Capabilities.EnergyStorage.BLOCK),
                front(helper, depot.lay(HatchKind.ITEM), Capabilities.ItemHandler.BLOCK));
        BlockState[] walls = fronts.stream().map(front -> helper.getBlockState(front.rig().corner())).toArray(BlockState[]::new);
        for (Front front : fronts) {
            helper.setBlock(front.rig().corner(), Blocks.AIR);
        }
        helper.startSequence()
                .thenExecuteAfter(HEARD, () -> {
                    for (Front front : fronts) {
                        helper.assertTrue(!front.offers(), "a " + front.name() + " with a hole in its wall offers a pipe nothing");
                    }
                    for (int store = 0; store < walls.length; store++) {
                        helper.setBlock(fronts.get(store).rig().corner(), walls[store]);
                    }
                })
                .thenExecuteAfter(HEARD, () -> {
                    for (Front front : fronts) {
                        front.rig().at(StoreBlockEntity.class);
                        helper.assertTrue(front.offers(), "the pipe that waited before a " + front.name() + " finds its front once the walls are closed");
                        helper.setBlock(front.rig().corner(), Blocks.AIR);
                    }
                })
                .thenExecuteAfter(HEARD, () -> {
                    for (Front front : fronts) {
                        helper.assertTrue(!front.offers(), "and lets go of a " + front.name() + " whose wall is broken again");
                    }
                })
                .thenSucceed();
    }

    /** Nobody is told of a tank's fluids while no wall has glass in it: with the first pane they are told what stands behind it. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void theFirstPaneOfGlassShowsWhatIsInATank(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        // Build lays glass wherever it may stand.
        for (BlockPos at : BlockPos.betweenClosed(CORNER, CORNER.offset(2, 2, 2))) {
            if (helper.getBlockState(at).is(ModBlocks.FLUX_GLASS.get())) {
                helper.setBlock(at, ModBlocks.MACHINE_CASING.get());
            }
        }
        BlockPos controller = helper.absolutePos(rig.controllerPos());
        boolean[] told = new boolean[1];
        helper.startSequence()
                .thenExecuteAfter(HEARD, () -> helper.assertValueEqual(rig.tank().tank().fill(new FluidStack(Fluids.LAVA, 5_000), IFluidHandler.FluidAction.EXECUTE),
                        5_000, "the rig: lava that went in"))
                .thenExecuteFor(45, () -> told[0] |= Told.queued(helper, controller))
                .thenExecute(() -> {
                    helper.assertTrue(!told[0], "the rig: nobody is told of the lava behind casings");
                    helper.setBlock(CORNER.offset(0, 1, 1), ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteFor(45, () -> told[0] |= Told.queued(helper, controller))
                .thenExecute(() -> {
                    helper.assertTrue(rig.tank().tank().stored() == 5_000, "the rig: the tank stands and has its lava");
                    helper.assertTrue(told[0], "whoever looks through the new pane is told of the lava behind it");
                })
                .thenSucceed();
    }

    /** What a Crate in a standing Depot holds is the Depot's: a click on it takes nothing out past the hatches and their Filters. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void aClickOnACrateInADepotTakesNothing(GameTestHelper helper) {
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER, 5);
        BlockPos inside = depot.inside(0, 0, 0);
        CrateBlockEntity crate = StoreRigs.crate(helper, inside, new ItemStack(Items.IRON_INGOT), 100);
        depot.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(HEARD, () -> {
                    depot.depot();
                    LogicPadTests.rightClick(helper, player, inside, false);
                    helper.assertValueEqual(player.getInventory().countItem(Items.IRON_INGOT), 0, "ingots a click on a Crate in a standing Depot gives");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 5));
                    LogicPadTests.rightClick(helper, player, inside, false);
                    helper.assertValueEqual(player.getInventory().countItem(Items.IRON_INGOT), 5, "ingots still in the hand after a click with them");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    helper.setBlock(depot.corner(), Blocks.AIR);
                })
                .thenExecuteAfter(HEARD, () -> {
                    LogicPadTests.rightClick(helper, player, inside, false);
                    helper.assertValueEqual(player.getInventory().countItem(Items.IRON_INGOT), 64, "ingots the same click gives once the Depot is open");
                    helper.assertValueEqual(crate.count(), 36L * 9, "nuggets' worth left in the Crate");
                })
                .thenSucceed();
    }

    /** A controller says itself that it was set: in the middle of a box it is in the way like any block, whichever machine's it is. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aControllerSetIntoTheMiddleOfABoxBringsItDown(GameTestHelper helper) {
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        BlockPos middle = tank.inside(1, 1, 1);
        List<Block> controllers = BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof MultiblockControllerBlock && BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID))
                .toList();
        helper.assertTrue(controllers.size() > 3, "the rig: the controllers there are, " + controllers);
        GameTestSequence sequence = helper.startSequence().thenExecuteAfter(HEARD, tank::tank);
        for (Block controller : controllers) {
            sequence.thenExecute(() -> helper.setBlock(middle, controller))
                    .thenExecuteAfter(HEARD, () -> {
                        helper.assertTrue(!EnergyBalanceTests.at(helper, tank.controllerPos(), StoreBlockEntity.class).isFormed(),
                                "a tank with " + BuiltInRegistries.BLOCK.getKey(controller) + " in its middle stands no more");
                        helper.setBlock(middle, Blocks.AIR);
                    })
                    .thenExecuteAfter(HEARD, tank::tank);
        }
        sequence.thenSucceed();
    }
}
