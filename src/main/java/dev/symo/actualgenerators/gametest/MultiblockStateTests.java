package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchItemView;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/**
 * What leads a controller out of each state it can be in ({@code knowledge/state-machines.md}):
 * a box that is not whole, one that stands, a lot half worked. Each here stood still for good, or
 * went on with what was no longer so, because the one thing that ends the state was not heard.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MultiblockStateTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String EMPTY = "empty";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final BlockPos CENTRE = new BlockPos(12, 1, 12);

    private MultiblockStateTests() {
    }

    // ------------------------------------------------------------------ a box that is not whole

    /** Copper is no block of ours and tells no controller that it was laid: with the core last, the array never stood. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void anArrayWhoseCoreIsLaidLastStands(GameTestHelper helper) {
        BlockPos core = CENTRE.above(1);
        BlockPos controller = MultiblockRigs.arrayPos(CENTRE, TeslaShape.MIN_SIZE);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildArray(helper, CENTRE, TeslaShape.MIN_SIZE, pos -> !pos.equals(core)))
                .thenIdle(5)
                // An array that does not stand looks again for every casing the tests next to this one lay.
                .thenWaitUntil(() -> helper.assertTrue(!controller(helper, controller).looksNext(), "the rig: nothing else makes it look"))
                .thenExecute(() -> {
                    helper.assertTrue(!controller(helper, controller).isFormed(), "the rig: a rod without its core is no array");
                    helper.setBlock(core, Blocks.COPPER_BLOCK);
                    helper.assertTrue(controller(helper, controller).looksNext(), "an array looks again when copper is laid for its core");
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(controller(helper, controller).isFormed(),
                        "the array stands once its last block is copper"))
                .thenSucceed();
    }

    /** What stood in the middle touches no wall, so no block of ours heard that it was dug out. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBoxStandsOnceItsMiddleIsDugOut(GameTestHelper helper) {
        BlockPos middle = CORNER.offset(2, 3, 2);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        helper.startSequence()
                .thenExecute(() -> {
                    furnaceBox(helper, 5);
                    helper.setBlock(middle, Blocks.STONE);
                })
                .thenExecuteAfter(1, () -> controller(helper, controller).requestRevalidation())
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(!controller(helper, controller).isFormed(), "the rig: stone in the middle, and nothing stands");
                    helper.setBlock(middle, Blocks.AIR);
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(controller(helper, controller).isFormed(),
                        "the box stands once the stone in its middle is gone"))
                .thenSucceed();
    }

    /** A block set without a word to anybody is heard by nobody: the press of Build that finds nothing to lay looks again. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBuildWithNothingLeftToLayLooksAgain(GameTestHelper helper) {
        BlockPos middle = CORNER.offset(2, 3, 2);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        var player = LogicPadTests.testPlayer(helper, "builder");
        helper.startSequence()
                .thenExecute(() -> {
                    furnaceBox(helper, 5);
                    helper.setBlock(middle, Blocks.STONE);
                })
                .thenExecuteAfter(1, () -> controller(helper, controller).requestRevalidation())
                .thenExecuteAfter(3, () -> {
                    helper.getLevel().setBlock(helper.absolutePos(middle), Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    MultiblockControllerBlockEntity box = controller(helper, controller);
                    box.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 5);
                    box.setPreviewSize(MultiblockControllerBlockEntity.Extent.HEIGHT, 7);
                    box.setPreviewSize(MultiblockControllerBlockEntity.Extent.DEPTH, 5);
                    helper.assertTrue(!box.isFormed(), "the rig: nobody has told the controller");
                    player.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(controller)));
                    box.startBuild(player);
                    helper.assertTrue(!box.isBuilding(), "the rig: there is nothing to lay");
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(controller(helper, controller).isFormed(),
                        "a press that finds every block laid makes the controller look"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ one that stands

    /** A control hatch in a chunk that came in after the controller's: its signal was read once, before it was there. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aControlHatchThatLoadsLaterIsRead(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos hatch = CORNER.offset(0, 3, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    furnaceBox(helper, 3);
                    helper.setBlock(hatch, ModBlocks.REDSTONE_HATCH.get());
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(controller(helper, controller).isFormed(), "the rig: it stands");
                    // As a load leaves it: the signal is there, and no block has said so.
                    helper.getLevel().setBlock(helper.absolutePos(hatch.west()), Blocks.REDSTONE_BLOCK.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(!controller(helper, controller).isPowered(), "the rig: nobody has told the controller");
                    MultiblockControllerBlockEntity.chunkLoaded(helper.getLevel(), new ChunkPos(helper.absolutePos(hatch)));
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(controller(helper, controller).isPowered(),
                        "the signal at a hatch counts once its chunk is there"))
                .thenSucceed();
    }

    /** One that another mod carries off with all that is in it stood, at its new place, for the box it had left. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aControllerCarriedElsewhereStandsForNothing(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos elsewhere = new BlockPos(8, 2, 8);
        helper.startSequence()
                .thenExecute(() -> furnaceBox(helper, 3))
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    MultiblockControllerBlockEntity box = controller(helper, controller);
                    helper.assertTrue(box.isFormed(), "the rig: it stands");
                    var saved = box.saveWithFullMetadata(level.registryAccess());
                    BlockState state = helper.getBlockState(controller);
                    level.removeBlockEntity(helper.absolutePos(controller));
                    helper.setBlock(controller, Blocks.AIR);
                    helper.setBlock(elsewhere, state);
                    level.setBlockEntity(BlockEntity.loadStatic(helper.absolutePos(elsewhere), state, saved, level.registryAccess()));
                    helper.assertTrue(!controller(helper, elsewhere).isFormed(), "nothing stands round it at its new place");
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(!controller(helper, elsewhere).isFormed(), "nothing stands round it at its new place, three ticks on");
                    helper.assertTrue(!helper.getBlockState(elsewhere).getValue(MultiblockControllerBlock.FORMED),
                            "and it does not look as if it did");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a lot half worked

    /** Taken in the largest furnace, worked on in the smallest: a tick of it cost more than that buffer held, for good. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aLotOfALargerBoxIsWorkedToItsEndInASmallerOne(GameTestHelper helper) {
        int large = ElectricBlastFurnaceBlockEntity.MAX_STOP;
        int small = ElectricBlastFurnaceBlockEntity.MIN_STOP;
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, ElectricBlastFurnaceBlockEntity.side(large));
        BlockPos corner = controller.west(ElectricBlastFurnaceBlockEntity.side(small) / 2);
        BlockPos inlet = MultiblockRigs.furnaceInlet(CORNER, large);
        Block hatch = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get();
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, large, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(inlet, hatch);
                    helper.setBlock(MultiblockRigs.furnaceOutlet(CORNER, large),
                            ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(3, () -> {
                    EnergyBalanceTests.fit(furnace(helper, controller), true);
                    furnace(helper, controller).energyStorage().setEnergy(0);
                    var slots = EnergyBalanceTests.at(helper, inlet, HatchBlockEntity.class).items();
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        slots.insertItem(slot, new ItemStack(slot % 3 == 0 ? ModItems.CALCITE_BLEND.get() : ModItems.IRON_DUST.get(),
                                slots.getSlotLimit(slot)), false);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(furnace(helper, controller).lot() > 0, "the rig: a lot is taken"))
                .thenExecute(() -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    furnace.upgradeInventory().setStackInSlot(UpgradeType.STACK.ordinal(), ItemStack.EMPTY);
                    furnace.upgradeInventory().setStackInSlot(UpgradeType.ENERGY.ordinal(), ItemStack.EMPTY);
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(6, 8, 6))) {
                        if (!pos.equals(controller)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                    MultiblockRigs.buildElectricFurnace(helper, corner, small, ModBlocks.COPPER_HEATING_COIL.get(),
                            pos -> !pos.equals(controller));
                    helper.setBlock(MultiblockRigs.furnaceOutlet(corner, small),
                            ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(3, () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed() && furnace.stop() == small && furnace.lot() > 0,
                            "the rig: the smallest stands round the same lot");
                })
                .thenWaitUntil(() -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    furnace.energyStorage().setEnergy(furnace.energyStorage().capacity());
                    helper.assertTrue(furnace.lot() == 0, "a lot of " + furnace.lot() + " stands still at "
                            + furnace.currentEnergyPerTick(furnace.lot()) + " FE a tick, on a full buffer of "
                            + furnace.energyStorage().capacity());
                })
                .thenExecuteAfter(ServerConfig.idleRecheckTicks(), () -> {
                    ElectricBlastFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.energyStorage().capacity(),
                            Math.round(ServerConfig.EBF_CAPACITY.get() * furnace.workFactor()), "the buffer, the small box's own again");
                    helper.assertValueEqual(furnace.workFactor(), (double) furnace.maxBatch(), "what a tick of the small box draws");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what goes through the hatches

    /** Two results that share the one free slot: each alone had room, both never had. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void roomForSeveralResultsIsRoomForAllOfThem(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, 1);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, CORNER, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(3, () -> {
                    var hatches = furnace(helper, controller).outputItems();
                    var slots = EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class).items();
                    int last = slots.getSlots() - 1;
                    for (int slot = 0; slot < last; slot++) {
                        slots.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slots.getSlotLimit(slot)));
                    }
                    int whole = slots.getSlotLimit(last);
                    ItemStack iron = new ItemStack(Items.IRON_INGOT);
                    ItemStack gold = new ItemStack(Items.GOLD_INGOT);
                    helper.assertValueEqual(hatches.roomFor(List.of(iron), 1_000_000), whole, "lots of one iron in one free slot");
                    helper.assertValueEqual(hatches.roomFor(List.of(iron, gold), 1_000_000), 0, "lots of iron and gold in one free slot");
                    helper.assertValueEqual(hatches.roomFor(List.of(iron, iron), 1_000_000), whole / 2, "lots of iron twice over in one free slot");
                    slots.setStackInSlot(last - 1, new ItemStack(Items.IRON_INGOT, whole - 5));
                    helper.assertValueEqual(hatches.roomFor(List.of(iron, gold), 1_000_000), 5,
                            "lots of iron and gold with five iron missing and one free slot");
                    slots.setStackInSlot(last - 1, ItemStack.EMPTY);
                    helper.assertValueEqual(hatches.roomFor(List.of(iron, gold), 1_000_000), whole, "lots of iron and gold in two free slots");
                    helper.assertValueEqual(hatches.roomFor(List.of(iron, gold), 7), 7, "and never more than were asked for");
                })
                .thenSucceed();
    }

    /** A store that hands over whole stacks whatever it is asked for: the ones the hatch had no room for were gone. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void whatAStoreGivesTooMuchOfGoesBackIntoIt(GameTestHelper helper) {
        BlockPos hatch = CORNER;
        helper.setBlock(hatch, ModBlocks.ITEM_INPUT_HATCH.get());
        var slots = EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).items();
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            slots.setStackInSlot(slot, new ItemStack(slot == 0 ? Items.IRON_INGOT : Items.COBBLESTONE, slots.getSlotLimit(slot)));
        }
        slots.extractItem(0, 10, false);
        int before = slots.getStackInSlot(0).getCount();
        ItemStackHandler store = new ItemStackHandler(2) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return super.extractItem(slot, simulate ? amount : 64, simulate);
            }
        };
        store.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        HatchIntake.anyOf(stack -> true).pull(slots, store, rest -> {
        });
        helper.assertValueEqual(slots.getStackInSlot(0).getCount(), before + 10, "the iron in the hatch, which had room for ten");
        int left = store.getStackInSlot(0).getCount() + store.getStackInSlot(1).getCount();
        helper.assertValueEqual(left, 54, "the iron in the store that gave 64 for the ten it was asked for");
        helper.succeed();
    }

    // ------------------------------------------------------------------ at the edge of what is loaded

    /**
     * What is put into a hatch, or taken out of one, whose chunk only stays in memory is not saved with it:
     * the products were gone after the next start, or the charge was there twice.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aHatchThatOnlyStaysInMemoryGivesAndTakesNothing(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_000);
        BlockPos corner = chunk.of(14, 100, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(corner, 1);
        ElectricBlastFurnaceBlockEntity[] furnace = new ElectricBlastFurnaceBlockEntity[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, corner, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenWaitUntil(() -> helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: it stands over both chunks"))
                .thenExecute(() -> {
                    furnace[0] = furnace(helper, controller);
                    EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class).items()
                            .setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 10));
                    helper.assertValueEqual(furnace[0].outputItems().count(), 10, "the rig: the iron in the hatch");
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the hatch's chunk is only in memory"))
                .thenExecute(() -> {
                    HatchItemView hatches = furnace[0].outputItems();
                    ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
                    int room = hatches.roomFor(iron);
                    int back = ItemHandlerHelper.insertItem(hatches, iron, false).getCount();
                    int taken = hatches.take(Ingredient.of(Items.IRON_INGOT), 10);
                    boolean loaded = chunk.isNextThere();
                    chunk.hold(HeldChunks.TICKED);
                    helper.assertValueEqual(room, 0, "room in a hatch whose chunk is only in memory");
                    helper.assertValueEqual(back, 5, "what it gives back of five iron");
                    helper.assertValueEqual(taken, 0, "what comes out of it");
                    helper.assertTrue(!loaded, "and asking it loads nothing");
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isNextThere(), "the hatch's chunk is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace[0].outputItems().count(), 10, "the iron in the hatch once its chunk is back");
                    helper.assertTrue(furnace[0].isFormed(), "and the box still stands");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** The same of the chest a hatch pushes into: the hatch's chunk is there and the chest's only stays in memory. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aHatchPushesNothingIntoWhatOnlyStaysInMemory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_100);
        BlockPos corner = chunk.of(13, 100, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(corner, 1);
        MultiblockControllerBlockEntity[] box = new MultiblockControllerBlockEntity[1];
        HatchBlockEntity[] hatch = new HatchBlockEntity[1];
        BarrelBlockEntity[] barrel = new BarrelBlockEntity[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    MultiblockRigs.buildElectricFurnace(helper, corner, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                    helper.setBlock(outlet.east(), Blocks.BARREL);
                    box[0] = controller(helper, controller);
                    hatch[0] = EnergyBalanceTests.at(helper, outlet, HatchBlockEntity.class);
                    barrel[0] = EnergyBalanceTests.at(helper, outlet.east(), BarrelBlockEntity.class);
                    hatch[0].items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 10));
                    hatch[0].setAuto(true);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(barrel[0].countItem(Items.IRON_INGOT), 10, "the rig: iron pushed into the barrel"))
                .thenExecute(() -> chunk.hold(HeldChunks.ALONE))
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the barrel's chunk is only in memory"))
                .thenExecute(() -> {
                    hatch[0].items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 7));
                    for (int tick = 0; tick < 60; tick++) {
                        box[0].serverTick(level, box[0].getBlockPos(), box[0].getBlockState());
                    }
                    boolean loaded = chunk.isNextThere();
                    chunk.hold(HeldChunks.TICKED);
                    helper.assertValueEqual(barrel[0].countItem(Items.IRON_INGOT), 10, "iron in a barrel whose chunk is only in memory");
                    helper.assertTrue(!loaded, "and pushing loads nothing");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(barrel[0].countItem(Items.IRON_INGOT), 17, "iron in the barrel once its chunk is back"))
                .thenExecute(chunk::letGo)
                .thenSucceed();
    }

    /** A chunk that was in memory all along comes back without a word: a look put off for it was never made up for. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aLookPutOffForAChunkIsMadeUpForOnceItIsBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_200);
        BlockPos corner = chunk.of(14, 100, 4);
        BlockPos controller = MultiblockRigs.controllerPos(corner, 3);
        MultiblockControllerBlockEntity[] box = new MultiblockControllerBlockEntity[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> MultiblockRigs.buildElectricFurnace(helper, corner, 1, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true))
                .thenWaitUntil(() -> helper.assertTrue(controller(helper, controller).isFormed(), "the rig: it stands over both chunks"))
                .thenExecute(() -> {
                    box[0] = controller(helper, controller);
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "half of the box is only in memory"))
                .thenExecute(() -> {
                    level.setBlock(helper.absolutePos(corner), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    box[0].requestRevalidation();
                    for (int tick = 0; tick < 5; tick++) {
                        box[0].serverTick(level, box[0].getBlockPos(), box[0].getBlockState());
                    }
                    boolean loaded = chunk.isNextThere();
                    chunk.hold(HeldChunks.TICKED);
                    helper.assertTrue(!loaded, "looking loads nothing");
                    helper.assertTrue(box[0].isFormed(), "the rig: what cannot be looked at goes on standing");
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isNextThere(), "the other half is back"))
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(!box[0].isFormed(), "a box that lost a casing while half of it was away falls once that is back");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** A Crate is worked like any other inventory: what a Depot put into one that only stays in memory was gone after a start. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aCrateThatOnlyStaysInMemoryGivesAndTakesNothing(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_300);
        StoreRigs.Store rig = StoreRigs.depot(helper, chunk.of(13, 100, 4), 5);
        DepotBlockEntity[] depot = new DepotBlockEntity[1];
        CrateBlockEntity[] crates = new CrateBlockEntity[2];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    crates[0] = StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 20);
                    crates[1] = StoreRigs.crate(helper, rig.inside(2, 0, 0), new ItemStack(Items.GOLD_INGOT), 30);
                    rig.lay(HatchKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertTrue(controller(helper, rig.controllerPos()).isFormed(), "the rig: it stands over both chunks"))
                .thenExecute(() -> {
                    depot[0] = rig.depot();
                    helper.assertValueEqual(depot[0].stock().crateCount(), 2, "the rig: the Crates of the Depot");
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the gold's chunk is only in memory"))
                .thenExecute(() -> {
                    DepotStock stock = depot[0].stock();
                    int gold = stock.insert(new ItemStack(Items.GOLD_INGOT), 5, false);
                    int iron = stock.insert(new ItemStack(Items.IRON_INGOT), 5, false);
                    int out = 0;
                    for (int slot = 0; slot < stock.getSlots(); slot++) {
                        ItemStack got = stock.extractItem(slot, 7, false);
                        out += got.is(Items.GOLD_INGOT) ? got.getCount() : 0;
                    }
                    boolean loaded = chunk.isNextThere();
                    int standing = stock.standing();
                    chunk.hold(HeldChunks.TICKED);
                    helper.assertValueEqual(standing, 2, "Crates that make it as dense as it is while the gold's is away");
                    helper.assertValueEqual(gold, 0, "gold that goes into a Crate whose chunk is only in memory");
                    helper.assertValueEqual(out, 0, "gold that comes out of it");
                    helper.assertValueEqual(iron, 5, "iron that goes into the Crate whose chunk is there");
                    helper.assertTrue(!loaded, "and asking loads nothing");
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isNextThere(), "the gold's chunk is back"))
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(depot[0].stock().crateCount(), 2, "the Crates once the chunk is back");
                    helper.assertValueEqual(depot[0].stock().insert(new ItemStack(Items.GOLD_INGOT), 5, false), 5, "gold that goes in now");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    private static void furnaceBox(GameTestHelper helper, int side) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), side, 7, side, pos -> true);
    }

    private static MultiblockControllerBlockEntity controller(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, MultiblockControllerBlockEntity.class);
    }

    private static ElectricBlastFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, ElectricBlastFurnaceBlockEntity.class);
    }
}
