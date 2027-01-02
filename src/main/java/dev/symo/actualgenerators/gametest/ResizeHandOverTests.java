package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a Resize puts what it takes down, and what it leaves alone. The rigs of {@link MultiblockRigs} all face north,
 * and a controller that faces south or east has its box on the other side of it: here a box is built each way round.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ResizeHandOverTests {
    private static final String FIELD = "field";
    private static final String ARENA = "arena";
    private static final int ORE = 40;

    private ResizeHandOverTests() {
    }

    /** An Electric Blast Furnace of the smallest size, its front this way, and somebody with a full bag in front of it. */
    private record Furnace(Direction front, BlockPos controller, ServerPlayer player) {
        /** In the side of the top course, where the next size has its inside. */
        BlockPos hatch() {
            return controller.above(4).relative(front.getOpposite()).relative(front.getClockWise());
        }

        ItemStack bag(int slot, Item item) {
            player.getInventory().setItem(slot, new ItemStack(item, 64));
            return player.getInventory().getItem(slot);
        }

        /** What lies within a few blocks of it. */
        List<ItemEntity> lying(GameTestHelper helper) {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(controller)).inflate(4.5));
        }
    }

    private static MultiblockControllerBlockEntity at(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof MultiblockControllerBlockEntity controller) {
            return controller;
        }
        throw new GameTestAssertException("the rig: no controller at " + pos);
    }

    private static void bothStand(GameTestHelper helper, BlockPos first, BlockPos second) {
        helper.assertTrue(at(helper, first).isFormed() && at(helper, second).isFormed(), "the rig: with one wall between them the box of five stands: "
                + at(helper, first).isFormed() + ", the one of three: " + at(helper, second).isFormed());
    }

    private static void ore(GameTestHelper helper, BlockPos hatch) {
        helper.setBlock(hatch, ModBlocks.ITEM_INPUT_HATCH.get());
        if (!(helper.getBlockEntity(hatch) instanceof HatchBlockEntity entity)) {
            throw new GameTestAssertException("the rig: no hatch at " + hatch);
        }
        IItemHandler slots = entity.items();
        helper.assertTrue(slots.insertItem(0, new ItemStack(ModItems.IRON_DUST.get(), ORE), false).isEmpty(), "the rig: the hatch takes " + ORE + " Iron Dust");
    }

    /**
     * A furnace of three grows to five, for a player with no room for more: the casings of the old walls and what lay in
     * the hatch between them end up in the bag or in front of the controller, whichever way it faces, and never in the new
     * box, where nobody gets at them. Mutations: {@code removeBlock} for {@code takeOut} in {@code takeDownFor}, and the
     * ground at the controller itself in {@code handOver}.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void whatComesDownIsNeverLeftInTheNewBox(GameTestHelper helper) {
        List<Furnace> furnaces = new ArrayList<>();
        for (Direction front : Direction.Plane.HORIZONTAL) {
            BlockPos middle = new BlockPos(6 + furnaces.size() % 2 * 11, 2, 6 + furnaces.size() / 2 * 11);
            furnaces.add(new Furnace(front, middle.relative(front, 2), LogicPadTests.testPlayer(helper, "resize_" + front.getName())));
        }
        helper.startSequence()
                .thenExecute(() -> furnaces.forEach(furnace -> {
                    helper.setBlock(furnace.controller(), ModBlocks.ELECTRIC_BLAST_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, furnace.front()));
                    furnace.player().setPos(helper.absoluteVec(Vec3.atBottomCenterOf(furnace.controller().relative(furnace.front()))));
                    furnace.player().setGameMode(GameType.CREATIVE);
                    at(helper, furnace.controller()).setPreviewSize(Extent.WIDTH, 1);
                    at(helper, furnace.controller()).startBuild(furnace.player());
                }))
                .thenWaitUntil(() -> furnaces.forEach(furnace -> helper.assertTrue(at(helper, furnace.controller()).isFormed(),
                        "the rig: the furnace that faces " + furnace.front() + " does not stand")))
                .thenExecute(() -> furnaces.forEach(furnace -> ore(helper, furnace.hatch())))
                .thenExecuteAfter(5, () -> furnaces.forEach(furnace -> {
                    MultiblockControllerBlockEntity machine = at(helper, furnace.controller());
                    helper.assertTrue(machine.isFormed(), "the rig: it stands with a hatch in it, facing " + furnace.front());
                    furnace.player().setGameMode(GameType.SURVIVAL);
                    for (int slot = 0; slot < furnace.player().getInventory().items.size(); slot++) {
                        furnace.bag(slot, slot == 0 ? ModItems.MACHINE_CASING.get() : slot == 1 ? ModItems.REFRACTORY_BRICKS.get()
                                : slot == 2 ? ModItems.COPPER_HEATING_COIL.get() : Items.STICK);
                    }
                    machine.setPreviewSize(Extent.WIDTH, 2);
                    machine.startRebuild(furnace.player());
                    helper.assertTrue(machine.isBuilding(), "the rig: the Resize runs, facing " + furnace.front());
                }))
                .thenExecuteAfter(40, () -> {
                    List<String> wrong = new ArrayList<>();
                    for (Furnace furnace : furnaces) {
                        MultiblockControllerBlockEntity machine = at(helper, furnace.controller());
                        if (!machine.isFormed() || machine.structure().sizeX() != 5) {
                            wrong.add("the rig: no furnace of five faces " + furnace.front());
                            continue;
                        }
                        AABB box = AABB.encapsulatingFullBlocks(machine.structure().min(), machine.structure().max());
                        int ore = furnace.player().getInventory().countItem(ModItems.IRON_DUST.get());
                        for (ItemEntity lies : furnace.lying(helper)) {
                            if (box.contains(lies.position())) {
                                wrong.add(lies.getItem() + " in the box that faces " + furnace.front());
                            } else if (lies.getItem().is(ModItems.IRON_DUST.get())) {
                                ore += lies.getItem().getCount();
                            }
                        }
                        if (ore != ORE) {
                            wrong.add(ore + " of the hatch's " + ORE + " Iron Dust outside the box that faces " + furnace.front());
                        }
                    }
                    helper.assertTrue(wrong.isEmpty(), "after a Resize with a full bag: " + String.join("; ", wrong));
                })
                .thenSucceed();
    }

    /**
     * Two tanks share a wall. The one of five that shrinks leaves it standing, and the one of three that wants to grow
     * through it is told that something is in the way. Mutation: {@code partOf} for {@code aloneIn} in {@code eachComingDown}.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aResizeLeavesTheWallOfAnotherBoxAlone(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos large = new BlockPos(1, 1, 2);
        BlockPos small = large.offset(4, 0, 0);
        BlockPos first = MultiblockRigs.controllerPos(large, 5);
        BlockPos second = MultiblockRigs.controllerPos(small, 3);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, large, ModBlocks.STRATUM_TANK.get(), 5, 5, 5, pos -> true);
                    MultiblockRigs.buildBox(helper, small, ModBlocks.STRATUM_TANK.get(), 3, 3, 3, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(first.north())));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                })
                .thenWaitUntil(() -> bothStand(helper, first, second))
                .thenExecute(() -> {
                    MultiblockControllerBlockEntity grows = at(helper, second);
                    MultiblockBoxTests.resizeTo(grows, 5);
                    grows.planRebuild(player);
                    helper.assertTrue(grows.planBlocked() > 0, "nothing is in the way of a box that grows through the wall of another");
                    MultiblockControllerBlockEntity shrinks = at(helper, first);
                    MultiblockBoxTests.resizeTo(shrinks, 3);
                    shrinks.startRebuild(player);
                    helper.assertTrue(shrinks.isBuilding(), "the rig: the Resize runs");
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(at(helper, first).isFormed() && at(helper, first).structure().sizeX() == 3, "the box of five is not one of three now");
                    helper.assertTrue(at(helper, second).isFormed(), "the box beside it fell apart: its wall went with the other's");
                    List<BlockPos> left = new ArrayList<>();
                    for (BlockPos pos : onlyTheLargeOnes(small)) {
                        if (!helper.getBlockState(pos).isAir()) {
                            left.add(pos);
                        }
                    }
                    helper.assertTrue(left.isEmpty(), left.size() + " blocks of the old wall that no other box uses still stand");
                })
                .thenSucceed();
    }

    /** What of the wall between a tank of five and the one of three in its corner belongs to the large one alone. */
    private static List<BlockPos> onlyTheLargeOnes(BlockPos small) {
        List<BlockPos> wall = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(small, small.offset(0, 4, 4))) {
            if (pos.getY() > small.getY() + 2 || pos.getZ() > small.getZ() + 2) {
                wall.add(pos.immutable());
            }
        }
        return wall;
    }

    /** One shrinks and is stopped, the walls it shares are all that is left of the old box: that one is no reason not to turn it. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aControllerIsTurnedWhereOnlyAnothersWallIsLeft(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos large = new BlockPos(1, 1, 2);
        BlockPos small = large.offset(4, 0, 0);
        BlockPos first = MultiblockRigs.controllerPos(large, 5);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, large, ModBlocks.STRATUM_TANK.get(), 5, 5, 5, pos -> true);
                    MultiblockRigs.buildBox(helper, small, ModBlocks.STRATUM_TANK.get(), 3, 3, 3, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(first.north())));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                })
                .thenWaitUntil(() -> bothStand(helper, first, MultiblockRigs.controllerPos(small, 3)))
                .thenExecute(() -> {
                    MultiblockControllerBlockEntity shrinks = at(helper, first);
                    MultiblockBoxTests.resizeTo(shrinks, 3);
                    shrinks.startRebuild(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(!at(helper, first).isFormed(), "the rig: its first blocks are down"))
                .thenExecute(() -> {
                    at(helper, first).startBuild(player);
                    helper.assertTrue(!at(helper, first).isBuilding() && "message.actualgenerators.wrench.half_down".equals(at(helper, first).whyNoTurn()),
                            "the rig: stopped with half of the walls up");
                    for (BlockPos pos : BlockPos.betweenClosed(large, large.offset(3, 4, 4))) {
                        if (!pos.equals(first)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                    for (BlockPos pos : onlyTheLargeOnes(small)) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(at(helper, MultiblockRigs.controllerPos(small, 3)).isFormed(), "the rig: the other box stands");
                    helper.assertTrue(at(helper, first).whyNoTurn() == null, "a controller is not turned for a wall that is another box's: " + at(helper, first).whyNoTurn());
                })
                .thenSucceed();
    }
}
