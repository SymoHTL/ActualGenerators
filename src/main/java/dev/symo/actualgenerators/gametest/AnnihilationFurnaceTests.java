package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flask;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.AnnihilationFurnaceMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.KeepsContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The multiblock framework, through the one machine built on it.
 *
 * <p>What matters: a box a player builds becomes a machine the moment the last casing goes in
 * and stops being one the moment a casing comes out; the box is the grade, a bigger interior
 * eats more per operation; the heat on the floor and the load in the slots make the efficiency
 * every item is paid at; the hatches are the only doors and the redstone hatch says what it is
 * told to.
 *
 * <p>Rigs are built the way the preview shows them: the controller in the bottom row of the
 * front wall, the wall centred on it, corium sources on the floor, and an item input hatch in
 * the west wall, since the slots are the hatches' own and a furnace with none eats nothing.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AnnihilationFurnaceTests {
    static final String ARENA = "arena";

    /** The box's near corner; the arena's floor is y=1 and the shell's bottom layer replaces it. */
    static final BlockPos CORNER = new BlockPos(1, 1, 1);

    /** The smallest furnace: one column of five over one floor block. */
    static final int WIDTH = 3;
    static final int HEIGHT = 7;
    static final int DEPTH = 3;
    private static final int TALL_BATCH = 5;
    /** The one floor block of a 3x7x3. */
    private static final BlockPos FLOOR = CORNER.offset(1, 1, 1);
    /** The rig's item input hatch: west wall, four up, the middle of a 3-deep box. */
    private static final BlockPos INPUT_HATCH = CORNER.offset(0, 4, 1);

    /** Matches the config defaults. */
    private static final long FE_PER_HARDNESS = 12_500;
    private static final long COBBLE = FE_PER_HARDNESS * 2;
    private static final int TICKS_PER_OPERATION = 10;
    private static final int LAVA_HEAT = 400;
    private static final int LOAD_FLOOR = 250;

    private AnnihilationFurnaceTests() {
    }

    // ------------------------------------------------------------------ forming

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void formsWhenAPlayerPlacesTheLastCasingAndComesApartWhenOneBreaks(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos missing = new BlockPos(2, 4, 3);
        BlockPos beside = missing.west();
        BlockPos side = new BlockPos(3, 3, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> !pos.equals(missing));
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, controller).isFormed(), "a box with a hole in it is not a box");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, false);
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, false);

                    // The last casing goes in as a player would put it: clicked on to the casing beside the gap.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.EXTREME_TEMPERATURE_CASING.toStack());
                    BlockPos worldBeside = helper.absolutePos(beside);
                    BlockHitResult hit = new BlockHitResult(
                            worldBeside.getCenter().relative(Direction.EAST, 0.5), Direction.EAST, worldBeside, false);
                    player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                    helper.assertBlock(missing, block -> block == ModBlocks.EXTREME_TEMPERATURE_CASING.get(), "the click placed the casing");
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box formed on the tick after the last casing went in");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, true);
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, true);
                    helper.assertBlockProperty(missing, MultiblockCasingBlock.FORMED, true);
                    MultiblockControllerBlockEntity.Structure structure = furnace.structure();
                    helper.assertTrue(structure != null && structure.describe().equals("3×7×3"),
                            "a 3x7x3 box is a 3x7x3 box");
                    helper.assertValueEqual(furnace.interiorVolume(), TALL_BATCH, "with five blocks inside, the floor included");
                    helper.assertValueEqual(furnace.maxBatch(), TALL_BATCH, "so five items an operation");
                    helper.assertValueEqual(furnace.heatPermille(), 1000, "and a bucket of corium on its one floor block is full heat");

                    helper.destroyBlock(side);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, controller).isFormed(), "a broken casing takes the box apart");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, false);
                    helper.assertBlockProperty(missing, MultiblockCasingBlock.FORMED, false);
                    helper.setBlock(side, ModBlocks.EXTREME_TEMPERATURE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "and the casing going back in forms it again");
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, true);
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nothingFormsRoundAFilledInteriorASecondControllerOrTooShortABox(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos inside = new BlockPos(2, 4, 2);
        BlockPos second = new BlockPos(3, 3, 2);

        helper.startSequence()
                .thenExecute(() -> {
                    // The old minimum: a cube. Too short for a furnace.
                    buildBox(helper, WIDTH, 3, DEPTH, pos -> true);
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, controller).isFormed(), "a 3x3x3 is not a furnace");
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true);
                    helper.setBlock(inside, Blocks.STONE);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, controller).isFormed(), "a box with something in it is not hollow");
                    helper.setBlock(inside, Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "emptied, it forms");
                    helper.setBlock(second, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.EAST));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!furnace(helper, controller).isFormed(), "two controllers in one shell form nothing");
                    helper.assertTrue(!furnace(helper, second).isFormed(), "for either of them");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the box is the grade

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aBiggerBoxEatsMorePerOperationAndPaysByHardness(GameTestHelper helper) {
        int size = 5;
        int batch = 3 * 5 * 3;
        BlockPos controller = controllerPos(size);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, size, HEIGHT, size, pos -> true);
                    heatFloor(helper, size, size, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a 5x7x5 box forms like a 3x7x3");
                    helper.assertValueEqual(furnace.interiorVolume(), batch, "forty-five blocks inside");
                    helper.assertValueEqual(furnace.maxBatch(), batch, "so forty-five items an operation");
                    helper.assertValueEqual(furnace.energyStorage().capacity(), batch * 1_000_000L, "the buffer follows the interior");
                    helper.assertValueEqual(furnace.energyStorage().getMaxExtract(), Integer.MAX_VALUE,
                            "and the buffer has no rate of its own: its doors are hatches, never throttled");
                    helper.assertValueEqual(furnace.heatPermille(), 1000, "nine buckets on nine floor blocks is full heat");

                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE, batch), false);
                })
                .thenExecuteAfter(3, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(count(furnace.inputItems()), 0, "the whole batch left the slots when the operation began");
                    helper.assertTrue(furnace.pending() > 0, "and is owed");
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.energyStorage().stored() >= batch * COBBLE,
                            "forty-five cobblestone at hardness two are worth " + batch * COBBLE + " FE, got "
                                    + furnace.energyStorage().stored());
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA)
    public static void onlyBlocksBurnAndTheirHardnessIsTheirMass(GameTestHelper helper) {
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.COBBLESTONE)),
                COBBLE, "cobblestone is hardness two");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.DEEPSLATE)),
                FE_PER_HARDNESS * 3, "deepslate is hardness three");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.OBSIDIAN)),
                500_000L, "obsidian at hardness fifty is capped at the ceiling");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.TORCH)),
                6_250L, "a torch at hardness zero is worth the floor");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.IRON_INGOT)), 0L,
                "an ingot is not a block");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.BEDROCK)), 0L,
                "bedrock cannot be broken, so it has no mass to give");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.SHULKER_BOX)), 0L,
                "a shulker box is refused by tag, contents and all");
        helper.assertValueEqual(AnnihilationFurnaceBlockEntity.energyFor(ItemStack.EMPTY), 0L, "nothing is worth nothing");

        BlockPos controller = controllerPos(WIDTH);
        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true);
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    // A hatch's slots take anything, a chest's way; the furnace leaves what it cannot burn.
                    IItemHandler inputs = furnace(helper, controller).inputItems();
                    helper.assertTrue(inputs.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "an ingot goes in a hatch");
                    helper.assertTrue(inputs.insertItem(1, new ItemStack(Items.COBBLESTONE), false).isEmpty(), "and so does cobblestone");
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    IItemHandler inputs = furnace(helper, controller).inputItems();
                    helper.assertTrue(inputs.getStackInSlot(0).is(Items.IRON_INGOT), "the ingot is left where it was");
                    helper.assertTrue(inputs.getStackInSlot(1).isEmpty(), "and the cobblestone was eaten");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ heat and load

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aColdFurnaceEatsNothingAndABucketOfLavaThroughTheControllerIsPoorHeat(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "an empty floor is still a box");
                    helper.assertValueEqual(furnace.heatPermille(), 0, "but a cold one");
                    helper.assertValueEqual(furnace.efficiencyPermille(), 0, "with no efficiency at all");
                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE, TALL_BATCH), false);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(count(furnace.inputItems()), TALL_BATCH, "cold, it eats nothing");
                    helper.assertValueEqual(furnace.energyStorage().stored(), 0L, "and makes nothing");

                    // A bucket of lava on the controller goes on to the floor without opening the box.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
                    clickFront(helper, player, controller);
                    helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket came back empty");
                    helper.assertBlock(FLOOR, block -> block == Blocks.LAVA, "and the lava is on the floor");
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(furnace(helper, controller).heatPermille(), LAVA_HEAT,
                        "lava is poor heat"))
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(count(furnace.inputItems()), 0, "warm, it eats");
                    long paid = furnace.energyStorage().stored() + furnace.pending();
                    helper.assertValueEqual(paid, TALL_BATCH * COBBLE * LAVA_HEAT / 1000,
                            "and every item pays lava's share of its worth");

                    // The empty bucket on the controller takes the lava back off the floor.
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    clickFront(helper, player, controller);
                    helper.assertTrue(player.getMainHandItem().is(Items.LAVA_BUCKET), "the lava is back in the bucket");
                    helper.assertBlock(FLOOR, block -> block == Blocks.AIR, "and off the floor");
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(furnace(helper, controller).heatPermille(), 0,
                        "so the furnace is cold again"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void heatIsTheAverageOverTheFloor(GameTestHelper helper) {
        int size = 5;
        BlockPos controller = controllerPos(size);
        BlockPos middle = CORNER.offset(2, 1, 2);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, size, HEIGHT, size, pos -> true);
                    helper.setBlock(middle, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "one bucket on a nine-block floor is a box");
                    helper.assertValueEqual(furnace.heatPermille(), 1000 / 9, "worth a ninth of the heat");
                })
                .thenExecuteAfter(40, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(middle.east())).is(
                            net.minecraft.tags.FluidTags.LAVA), "the bucket has spread over the floor by now");
                    helper.assertTrue(furnace.isFormed(), "spread corium is still a box");
                    helper.assertValueEqual(furnace.heatPermille(), 1000 / 9, "but only sources count");
                    heatFloor(helper, size, size, Blocks.LAVA);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(furnace(helper, controller).heatPermille(), LAVA_HEAT, "nine buckets of lava is lava's heat");
                    heatFloor(helper, size, size, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(furnace(helper, controller).heatPermille(), 1000,
                        "nine of corium is full heat"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void stuffingTheSlotsPastTheBatchIsPaidLess(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        int capacity = ServerConfig.hatchItemSlots(MachineTier.NONE) * ServerConfig.hatchItemsPerSlot(MachineTier.NONE);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true);
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.inputItems().capacity(), (long) capacity, "a plain hatch's slots are a stack each");
                    helper.assertValueEqual(furnace.loadPermille(0), 1000, "empty slots are no load");
                    helper.assertValueEqual(furnace.loadPermille(TALL_BATCH), 1000, "a batch held is no load either");
                    helper.assertValueEqual(furnace.loadPermille(capacity), LOAD_FLOOR, "stuffed full is the floor");
                    int half = furnace.loadPermille((capacity + TALL_BATCH) / 2);
                    helper.assertTrue(half > LOAD_FLOOR && half < 1000, "and half stuffed is between, " + half);
                    helper.assertValueEqual(furnace.efficiencyPermille(), 1000, "full heat and no load is full efficiency");

                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE, capacity), false);
                    helper.assertValueEqual(furnace.held(), capacity, "the slots took a stack each");
                    helper.assertValueEqual(furnace.efficiencyPermille(), LOAD_FLOOR, "and the furnace is at its worst");
                })
                .thenExecuteAfter(3, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.held(), capacity - TALL_BATCH, "one batch left the slots");
                    helper.assertValueEqual(furnace.energyStorage().stored() + furnace.pending(),
                            TALL_BATCH * COBBLE * LOAD_FLOOR / 1000, "paid at the efficiency the furnace had when it took them");
                })
                .thenSucceed();
    }

    /** With room for a part of what a tick pays the furnace waits with the rest, and pays it once there is room: nothing of a block is lost. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void whatDoesNotFitIsPaidLater(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        long room = 1_000;
        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true);
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    furnace.energyStorage().setEnergy(furnace.energyStorage().capacity() - room);
                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE), false);
                })
                .thenExecuteAfter(30, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(furnace.held(), 0, "the rig: cobblestone still in the hatch");
                    helper.assertValueEqual(furnace.energyStorage().stored(), furnace.energyStorage().capacity(), "the rig: FE in the full buffer");
                    furnace.energyStorage().setEnergy(0);
                })
                .thenExecuteAfter(60, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(room + furnace.energyStorage().stored(), COBBLE, "FE a cobblestone paid, the first 1,000 of it into the last of the room");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ hatches

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void theHatchesAreTheOnlyDoorsAndAHatchClickOpensTheController(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos itemHatch = new BlockPos(3, 2, 2);
        BlockPos energyHatch = new BlockPos(2, 7, 2);
        BlockPos casing = new BlockPos(1, 2, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> !pos.equals(itemHatch) && !pos.equals(energyHatch));
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                    helper.setBlock(itemHatch, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(energyHatch, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "hatches are shell");
                    helper.assertBlockProperty(itemHatch, MultiblockCasingBlock.FORMED, true);

                    IItemHandler items = items(helper, itemHatch, Direction.EAST);
                    helper.assertTrue(items != null, "an item hatch offers items on its outer face");
                    helper.assertTrue(items(helper, energyHatch, Direction.UP) == null, "an energy hatch offers none");
                    helper.assertTrue(items(helper, controller, Direction.NORTH) == null, "nor does the controller");
                    helper.assertTrue(items(helper, casing, Direction.WEST) == null, "nor a casing");

                    IEnergyStorage energy = energy(helper, energyHatch, Direction.UP);
                    helper.assertTrue(energy != null, "an energy hatch offers energy");
                    helper.assertTrue(energy.canExtract() && !energy.canReceive(), "out only: the furnace makes it");
                    helper.assertTrue(energy(helper, itemHatch, Direction.EAST) == null, "an item hatch offers none");
                    helper.assertTrue(energy(helper, controller, Direction.NORTH) == null, "nor does the controller");

                    helper.assertTrue(items.insertItem(0, new ItemStack(Items.COBBLESTONE), false).isEmpty(),
                            "through the hatch and into its slots");
                    helper.assertValueEqual(count(furnace.inputItems()), 1, "where the controller reads it");
                    helper.assertValueEqual(hatch(helper, itemHatch).items().getStackInSlot(0).getCount(), 1, "in the hatch itself");

                    // A click on the item hatch is the hatch's own window, which names the controller.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, itemHatch, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu window && window.formed(),
                            "the item hatch opens its own window on a standing box, but " + player.containerMenu.getClass().getSimpleName());
                    player.closeContainer();
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    IEnergyStorage energy = energy(helper, energyHatch, Direction.UP);
                    helper.assertTrue(energy != null && energy.getEnergyStored() >= COBBLE,
                            "the cobblestone's energy is on offer at the hatch");
                    int drawn = energy.extractEnergy(1_000, false);
                    helper.assertValueEqual(drawn, 1_000, "and can be drawn from it");
                    helper.assertValueEqual(furnace(helper, controller).energyStorage().stored(),
                            COBBLE - 1_000, "out of the controller's buffer");

                    // Take the box apart: the hatch is still there, its door is not.
                    helper.destroyBlock(new BlockPos(1, 3, 3));
                })
                .thenExecuteAfter(2, () -> {
                    IEnergyStorage energy = energy(helper, energyHatch, Direction.UP);
                    helper.assertTrue(energy != null, "the capability stays, so a cached cable is not stale");
                    helper.assertValueEqual(energy.getEnergyStored(), 0, "but it holds nothing without a box");
                    IItemHandler items = items(helper, itemHatch, Direction.EAST);
                    helper.assertTrue(items != null && items.getSlots() > 0, "and the item hatch keeps its own slots");
                    helper.assertBlockProperty(itemHatch, MultiblockCasingBlock.FORMED, false);

                    LogicPadTests.rightClick(helper, player, itemHatch, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu window && !window.formed(),
                            "and a click on it opens its window, which says there is no structure");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRedstoneHatchGatesTheController(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos redstoneHatch = new BlockPos(3, 2, 2);
        BlockPos lever = redstoneHatch.east();

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> !pos.equals(redstoneHatch));
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                    helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE, AttachFace.WALL)
                            .setValue(LeverBlock.FACING, Direction.EAST));
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "a redstone hatch is shell too");
                    helper.assertValueEqual(hatch(helper, redstoneHatch).mode(), HatchSignal.CONTROL, "and starts as a control");
                    furnace.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE, 4), false);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertValueEqual(count(furnace.inputItems()), 4, "without a signal nothing is eaten");
                    helper.assertValueEqual(furnace.energyStorage().stored(), 0L, "and nothing is made");
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 25, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(count(furnace.inputItems()) < 4, "a lever on the hatch, away from the controller, starts it");
                    helper.assertTrue(furnace.energyStorage().stored() > 0, "and it pays");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRedstoneHatchReportsWhatItsWindowTellsItTo(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos redstoneHatch = new BlockPos(3, 2, 2);
        BlockPos lamp = redstoneHatch.east();
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> !pos.equals(redstoneHatch));
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                    helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the box stands");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> !lit, "a control hatch gives nothing off");

                    // The hatch's own window: a click, then a row.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, redstoneHatch, false);
                    helper.assertTrue(player.containerMenu instanceof RedstoneHatchMenu,
                            "the redstone hatch opens its own window, but " + player.containerMenu.getClass().getSimpleName());
                    player.containerMenu.clickMenuButton(player, HatchSignal.FORMED.ordinal());
                    helper.assertValueEqual(hatch(helper, redstoneHatch).mode(), HatchSignal.FORMED, "the row sets the mode");
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 15, "and a formed box is a full signal");

                    // The tab beside it is the controller, as at every hatch, and the way back leads here.
                    helper.assertValueEqual(((RedstoneHatchMenu) player.containerMenu).controllerBlock(), ModBlocks.ANNIHILATION_FURNACE.get(),
                            "the block on the tab");
                    player.containerMenu.clickMenuButton(player, RedstoneHatchMenu.BUTTON_CONTROLLER);
                    helper.assertTrue(player.containerMenu instanceof AnnihilationFurnaceMenu, "the tab opens the controller's window, but "
                            + player.containerMenu.getClass().getSimpleName());
                    Windows.back(player);
                    helper.assertTrue(player.containerMenu instanceof RedstoneHatchMenu, "and back is the redstone hatch, but "
                            + player.containerMenu.getClass().getSimpleName());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> lit, "which lights the lamp beside it");
                    player.containerMenu.clickMenuButton(player, HatchSignal.ENERGY.ordinal());
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 0, "an empty buffer is no signal");
                })
                .thenExecuteAfter(8, () -> {
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> !lit, "so the lamp goes out");
                    ItemHandlerHelper.insertItem(furnace(helper, controller).inputItems(), new ItemStack(Items.COBBLESTONE), false);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    helper.assertTrue(hatch(helper, redstoneHatch).emitted() > 0, "a buffer with something in it is a signal");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> lit, "and the lamp is on again");
                    helper.destroyBlock(new BlockPos(1, 3, 3));
                })
                .thenExecuteAfter(8, () -> {
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 0, "a hatch with no box behind it reports nothing");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> !lit, "and the lamp is out");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aReportingHatchBesideTheControllerDoesNotPowerItButALeverDoes(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        BlockPos redstoneHatch = controller.east();
        BlockPos lever = controller.north();

        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> !pos.equals(redstoneHatch));
                    heatFloor(helper, WIDTH, DEPTH, ModBlocks.CORIUM.get());
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.isFormed(), "the box stands");
                    hatch(helper, redstoneHatch).setMode(HatchSignal.FORMED);
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 15, "the hatch beside the controller is a full signal");
                    furnace.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                    ItemHandlerHelper.insertItem(furnace.inputItems(), new ItemStack(Items.COBBLESTONE, 4), false);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 5, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(!furnace.readPower(), "which the controller does not read: a hatch never feeds its own box");
                    helper.assertValueEqual(count(furnace.inputItems()), 4, "so nothing is eaten");
                    helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE, AttachFace.WALL)
                            .setValue(LeverBlock.FACING, Direction.NORTH));
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(TICKS_PER_OPERATION + 25, () -> {
                    AnnihilationFurnaceBlockEntity furnace = furnace(helper, controller);
                    helper.assertTrue(furnace.readPower(), "a lever on the controller is read");
                    helper.assertTrue(count(furnace.inputItems()) < 4, "and starts it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ rig

    /** The controller: bottom row of the front wall (north, z = 1), the wall centred on it, facing north. */
    private static BlockPos controllerPos(int width) {
        return MultiblockRigs.controllerPos(CORNER, width);
    }

    /** A hollow box of casing from {@link #CORNER} with the furnace in its front wall and an item input hatch in the west one. */
    private static void buildBox(GameTestHelper helper, int width, int height, int depth, Predicate<BlockPos> place) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), width, height, depth, place);
        if (INPUT_HATCH.getY() < CORNER.getY() + height - 1 && place.test(INPUT_HATCH)) {
            helper.setBlock(INPUT_HATCH, ModBlocks.ITEM_INPUT_HATCH.get());
        }
    }

    /** A source of the fluid on every floor block of a box from {@link #CORNER}. */
    private static void heatFloor(GameTestHelper helper, int width, int depth, Block fluid) {
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < depth - 1; z++) {
                helper.setBlock(CORNER.offset(x, 1, z), fluid);
            }
        }
    }

    /** Right-clicks the north face of the controller with what is in hand, as a player standing in front of it would. */
    static void clickFront(GameTestHelper helper, ServerPlayer player, BlockPos controller) {
        BlockPos worldPos = helper.absolutePos(controller);
        BlockHitResult hit = new BlockHitResult(
                worldPos.getCenter().relative(Direction.NORTH, 0.5), Direction.NORTH, worldPos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    static AnnihilationFurnaceBlockEntity furnace(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof AnnihilationFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new GameTestAssertException("no annihilation furnace at " + pos);
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new GameTestAssertException("no hatch at " + pos);
    }

    private static IItemHandler items(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), side);
    }

    private static IEnergyStorage energy(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side);
    }

    private static int count(IItemHandler handler) {
        int total = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            total += handler.getStackInSlot(slot).getCount();
        }
        return total;
    }

    /**
     * The Build button: the controller lays the box the preview shows out of the player's own
     * inventory, a few blocks a tick, and forms on the last one.
     *
     * <p>Eight thousand blocks is what the biggest Tesla Array asks for; nobody is placing those
     * by hand, and a building gadget is not something a mod should require.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aControllerBuildsTheBoxOutOfThePlayersInventory(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        // The shell of a 3x7x3 less the controller's own spot.
        int shell = WIDTH * HEIGHT * DEPTH - 1 * (HEIGHT - 2) * 1 - 1;
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(!machine.isFormed(), "nothing stands yet");
                    machine.startBuild(player);
                    helper.assertTrue(machine.isBuilding(), "and it has something to lay");
                    helper.assertValueEqual(machine.buildLeft(), shell, "every block of the shell but its own");
                })
                .thenExecuteAfter(1, () -> assertLaidFromTheGround(helper, controller))
                .thenExecuteAfter(20, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "and it built itself");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "annihilation_furnace formed");
                    helper.assertTrue(!machine.isBuilding(), "and stopped when there was nothing left");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()),
                            64 - shell, "out of the player's own casings");
                    helper.assertValueEqual(machine.buildBlocked(), 0, "with nothing in the way");
                })
                .thenSucceed();
    }

    /**
     * A build a tick or two in stands as a builder would have left it: whole courses from the
     * ground up, never a block floating over a gap.
     */
    private static void assertLaidFromTheGround(GameTestHelper helper, BlockPos controller) {
        BlockPos far = CORNER.offset(WIDTH - 1, HEIGHT - 1, DEPTH - 1);
        int top = Integer.MIN_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
            if (helper.getBlockState(pos).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get())) {
                top = Math.max(top, pos.getY());
            }
        }
        helper.assertTrue(top > CORNER.getY(), "something was laid above the first course");
        helper.assertTrue(top < far.getY(), "and the box is not finished yet, or this proves nothing");
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
            boolean shell = pos.getX() == CORNER.getX() || pos.getX() == far.getX()
                    || pos.getY() == CORNER.getY() || pos.getY() == far.getY()
                    || pos.getZ() == CORNER.getZ() || pos.getZ() == far.getZ();
            if (shell && pos.getY() < top && !pos.equals(controller)) {
                helper.assertBlockPresent(ModBlocks.EXTREME_TEMPERATURE_CASING.get(), pos.immutable());
            }
        }
    }

    /**
     * What is standing where the box wants a wall is skipped and counted, never broken: a
     * controller put down in the wrong place must not eat somebody's base. And a build stops when
     * the player runs out rather than half-forming something.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildSkipsWhatIsInTheWayAndStopsWhenTheCasingsRunOut(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        BlockPos inTheWay = CORNER.above(3);
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    helper.setBlock(inTheWay, Blocks.OBSIDIAN);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 8));
                    furnace(helper, controller).startBuild(player);
                })
                .thenExecuteAfter(20, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertValueEqual(machine.buildBlocked(), 1, "the obsidian is counted, not broken");
                    helper.assertBlockPresent(Blocks.OBSIDIAN, inTheWay);
                    helper.assertTrue(!machine.isBuilding(), "and it gave up when the casings ran out");
                    helper.assertTrue(!machine.isFormed(), "half a box is not a box");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), 0,
                            "every casing it had went into the wall");
                })
                .thenSucceed();
    }

    /**
     * The footprint dug out, which is what a player does before pressing Build: the arena's floor
     * stands in the box's bottom layer, and a build skips what is in the way rather than breaking
     * it.
     */
    static void clearBox(GameTestHelper helper) {
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                for (int z = 0; z < DEPTH; z++) {
                    helper.setBlock(CORNER.offset(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    /**
     * A build asks permission for every block, so a claim mod can stop it.
     *
     * <p>FTB Chunks and every other protection mod cancel {@link BlockEvent.EntityPlaceEvent} for
     * a player who may not build there; the listener here is standing in for one. What matters is
     * that the block does not appear, the casing stays in the player's inventory, and the window
     * says how many spots were refused — a build that placed blocks in somebody else's claim
     * because it called {@code setBlock} straight would be a griefing tool.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildAsksPermissionForEveryBlock(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        BlockPos refused = helper.absolutePos(CORNER.above(3));
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(refused)) {
                event.setCanceled(true);
            }
        };
        // A refused block is told to no neighbour; the one laid beside it is, once.
        BlockPos laid = helper.absolutePos(CORNER.above(2));
        int[] told = new int[2];
        Consumer<BlockEvent.NeighborNotifyEvent> neighbours = event -> {
            told[0] += event.getPos().equals(refused) ? 1 : 0;
            told[1] += event.getPos().equals(laid) ? 1 : 0;
        };
        helper.startSequence()
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.addListener(claim);
                    clearBox(helper);
                    NeoForge.EVENT_BUS.addListener(neighbours);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                    furnace(helper, controller).startBuild(player);
                })
                .thenExecuteAfter(20, () -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    NeoForge.EVENT_BUS.unregister(neighbours);
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertValueEqual(told[1], 1, "times the neighbours were told of a block the build laid");
                    helper.assertValueEqual(told[0], 0, "times the neighbours were told of a block somebody refused");
                    helper.assertBlock(CORNER.above(3), block -> block == Blocks.AIR,
                            "the block somebody said no to was not placed");
                    helper.assertTrue(machine.buildRefused() > 0, "and the window says it was refused");
                    helper.assertTrue(!machine.isFormed(), "so the box is not formed");
                    helper.assertValueEqual(machine.buildBlocked(), 0, "nothing was in the way; it was not allowed");
                })
                .thenSucceed();
    }

    /**
     * A box that would reach past the world's top is not begun: up there nothing can be laid, a
     * spot reads as air for ever, and every press took a casing for each of them (the acceptance
     * judge, 2026-12-23).
     */
    @GameTest(template = ARENA)
    public static void aBoxThatReachesOutOfTheWorldTakesNoBlockAndSaysSo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos below = helper.absolutePos(CORNER);
        // The controller stands one above the box's floor, so its top course is past the last block.
        BlockPos controller = below.atY(level.getMaxBuildHeight() - 2);
        try {
            level.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(controller) instanceof AnnihilationFurnaceBlockEntity machine)) {
                throw new GameTestAssertException("no furnace at the top of the world");
            }
            player.setPos(Vec3.atCenterOf(controller));
            player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
            for (int press = 0; press < 2; press++) {
                machine.startBuild(player);
                for (int tick = 0; tick < 10; tick++) {
                    machine.serverTick(level, controller, machine.getBlockState());
                }
            }
            helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), 64,
                    "casings a player keeps whose box reaches out of the world");
            helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.build.outside",
                    "message.actualgenerators.build.outside"), "what each press said");
            helper.assertTrue(!AsPlayer.place(level, player, controller.atY(level.getMaxBuildHeight()),
                    Blocks.STONE.defaultBlockState()), "no block is laid past the world's top");
        } finally {
            BlockPos.betweenClosed(controller.offset(-4, -2, -4), controller.offset(4, 1, 4))
                    .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        }
        helper.succeed();
    }

    /**
     * And a furnace that stands as high as the world goes is not taken down for one size taller:
     * its old walls would have come off for a box that can never stand.
     */
    @GameTest(template = ARENA)
    public static void aResizeThatReachesOutOfTheWorldLeavesTheBoxStanding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        // The box's top course is the last one of the world.
        BlockPos corner = CORNER.atY(level.getMaxBuildHeight() - HEIGHT - helper.absolutePos(BlockPos.ZERO).getY());
        BlockPos controller = controllerPos(WIDTH).atY(corner.getY() + controllerPos(WIDTH).getY() - CORNER.getY());
        int[] standing = new int[1];
        int[] blocked = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.ANNIHILATION_FURNACE.get(), WIDTH, HEIGHT, DEPTH, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the rig: a furnace stands as high as the world goes");
                    standing[0] = casings(helper, corner);
                    machine.setPreviewSize(Extent.HEIGHT, HEIGHT + 2);
                    machine.planRebuild(player);
                    blocked[0] = machine.planBlocked();
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                })
                .thenExecuteAfter(20, () -> {
                    int left = casings(helper, corner);
                    boolean formed = furnace(helper, controller).isFormed();
                    BlockPos.betweenClosed(corner, corner.offset(WIDTH, HEIGHT - 1, DEPTH)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.assertValueEqual(left, standing[0], "casings of the box that stands");
                    helper.assertTrue(formed, "and it still stands");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), 64,
                            "casings the player keeps");
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.build.outside"),
                            "what the press said");
                    helper.assertTrue(blocked[0] > 0, "and the popover counts the blocks past the top as in the way");
                })
                .thenSucceed();
    }

    private static int casings(GameTestHelper helper, BlockPos corner) {
        return (int) BlockPos.betweenClosedStream(corner, corner.offset(WIDTH, HEIGHT - 1, DEPTH))
                .filter(pos -> helper.getBlockState(pos).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get())).count();
    }

    /**
     * The floor of a furnace is the world: pouring on it is a block placed and taking it back a
     * block broken, and a claim that lets everyone use its blocks still says no to both.
     */
    @GameTest(template = ARENA)
    public static void aClaimIsAskedForTheFluidOnAFurnacesFloor(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos floor = helper.absolutePos(FLOOR);
        Consumer<BlockEvent.EntityPlaceEvent> places = event -> event.setCanceled(event.getPos().equals(floor) || event.isCanceled());
        Consumer<BlockEvent.BreakEvent> breaks = event -> event.setCanceled(event.getPos().equals(floor) || event.isCanceled());
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box stands");
                    NeoForge.EVENT_BUS.addListener(places);
                    NeoForge.EVENT_BUS.addListener(breaks);
                    try {
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
                        clickFront(helper, player, controller);
                        helper.assertBlock(FLOOR, block -> block == Blocks.AIR, "a refused bucket is not on the floor");
                        helper.assertTrue(player.getMainHandItem().is(Items.LAVA_BUCKET), "it is still in the hand");
                        helper.setBlock(FLOOR, Blocks.LAVA);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                        clickFront(helper, player, controller);
                        helper.assertBlock(FLOOR, block -> block == Blocks.LAVA, "lava the claim keeps is still on the floor");
                        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "and the bucket is empty");
                        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.build.refused",
                                "message.actualgenerators.wrench.refused"), "what each click said");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(places);
                        NeoForge.EVENT_BUS.unregister(breaks);
                    }
                })
                .thenSucceed();
    }

    /** A neighbour throws as it hears of the lava on the floor: the bucket went or came all the same, and one click after the other made lava for nothing. */
    @GameTest(template = ARENA)
    public static void aFloorsLavaAndTheBucketGoTogetherWhenANeighbourThrows(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos floor = helper.absolutePos(FLOOR);
        int[] threw = new int[1];
        Consumer<BlockEvent.NeighborNotifyEvent> broken = event -> {
            if (event.getPos().equals(floor)) {
                threw[0]++;
                throw new GameTestAssertException("a neighbour that throws, as the test wants it");
            }
        };
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box stands");
                    for (boolean pouring : new boolean[] {true, false}) {
                        String what = pouring ? "a bucket poured" : "a bucket taken";
                        helper.setBlock(FLOOR, pouring ? Blocks.AIR : Blocks.LAVA);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pouring ? Items.LAVA_BUCKET : Items.BUCKET));
                        threw[0] = 0;
                        NeoForge.EVENT_BUS.addListener(broken);
                        try {
                            Thrown.by(helper, () -> clickFront(helper, player, controller));
                        } finally {
                            NeoForge.EVENT_BUS.unregister(broken);
                        }
                        helper.assertTrue(threw[0] > 0, "the rig: the neighbour throws, " + what);
                        boolean lava = helper.getBlockState(FLOOR).is(Blocks.LAVA);
                        helper.assertTrue(lava == pouring, "the rig: the floor has changed, " + what);
                        helper.assertTrue(player.getMainHandItem().is(lava ? Items.BUCKET : Items.LAVA_BUCKET),
                                "with " + (lava ? "lava" : "nothing") + " on the floor the hand has " + player.getMainHandItem() + ", " + what);
                    }
                })
                .thenSucceed();
    }

    /**
     * The floor has whole blocks of lava and nothing between: a container that takes or gives less
     * than a bucket a click, or none of it, leaves the floor and itself as they were and says so.
     * One that takes 250 mB emptied the floor and stayed empty (the acceptance judge, 2026-12-23):
     * {@code FluidUtil}'s trial counts any amount as a success.
     */
    @GameTest(template = ARENA)
    public static void aContainerThatMovesNoWholeBucketLeavesAFurnacesFloorAsItWas(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        String whole = "block.actualgenerators.annihilation_furnace.floor_whole_buckets";
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box stands");
                    clickWithAFlask(helper, player, controller, 250, 0, Blocks.LAVA, Blocks.LAVA, 0);
                    clickWithAFlask(helper, player, controller, 0, 0, Blocks.LAVA, Blocks.LAVA, 0);
                    clickWithAFlask(helper, player, controller, 250, 4_000, Blocks.AIR, Blocks.AIR, 4_000);
                    clickWithAFlask(helper, player, controller, 1_000, 999, Blocks.AIR, Blocks.AIR, 999);
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of(whole,
                            "block.actualgenerators.annihilation_furnace.floor_not_this", whole, whole), "what each click said");
                    // One that moves whole buckets does both, whatever else it holds.
                    clickWithAFlask(helper, player, controller, 1_000, 0, Blocks.LAVA, Blocks.AIR, 1_000);
                    clickWithAFlask(helper, player, controller, 16_000, 4_500, Blocks.AIR, Blocks.LAVA, 3_500);
                    helper.assertValueEqual(LogicPadTests.heard(player).size(), 4, "lines after two clicks that went through");
                })
                .thenSucceed();
    }

    /**
     * Corium that spread over the floor is not a full floor: only a source is a bucket somebody
     * poured. One bucket and a short wait, and the furnace took no second one (the acceptance
     * judge, 2026-12-23): the click looked for a block of air.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aFloorTheCoriumSpreadOverTakesTheBucketsItLacks(GameTestHelper helper) {
        int size = 5;
        BlockPos controller = controllerPos(size);
        BlockPos middle = CORNER.offset(2, 1, 2);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    buildBox(helper, size, HEIGHT, size, pos -> true);
                    helper.setBlock(middle, ModBlocks.CORIUM.get());
                })
                .thenWaitUntil(() -> BlockPos.betweenClosedStream(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))
                        .forEach(pos -> helper.assertBlock(pos, block -> block == ModBlocks.CORIUM.get(), "it spreads over the floor")))
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(furnace(helper, controller).heatPermille(), 1000 / 9, "one source of nine, in thousandths of the heat");
                    for (int bucket = 2; bucket <= 9; bucket++) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CORIUM_BUCKET.toStack());
                        clickFront(helper, player, controller);
                        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "bucket " + bucket + " of nine went on to the floor: "
                                + LogicPadTests.heard(player));
                    }
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of(), "what nine buckets on nine blocks were told");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CORIUM_BUCKET.toStack());
                    clickFront(helper, player, controller);
                    helper.assertTrue(player.getMainHandItem().is(ModItems.CORIUM_BUCKET.get()), "a tenth bucket stays in the hand");
                    helper.assertValueEqual(LogicPadTests.heard(player),
                            List.of("block.actualgenerators.annihilation_furnace.floor_full"), "what the tenth was told");
                })
                .thenExecuteAfter(2, () -> helper.assertValueEqual(furnace(helper, controller).heatPermille(), 1000, "the heat of nine buckets"))
                .thenSucceed();
    }

    /** One of a stack of buckets is filled, the rest stay in the hand; and a container that breaks its word is still there. */
    @GameTest(template = ARENA)
    public static void aClickOnAFurnacesFloorNeverCostsAContainer(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box stands");
                    helper.setBlock(FLOOR, Blocks.LAVA);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET, 3));
                    clickFront(helper, player, controller);
                    helper.assertBlock(FLOOR, block -> block == Blocks.AIR, "the lava is off the floor");
                    helper.assertValueEqual(player.getInventory().countItem(Items.BUCKET), 2, "empty buckets left of three");
                    helper.assertValueEqual(player.getInventory().countItem(Items.LAVA_BUCKET), 1, "buckets of lava");
                    helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the empty ones are the ones in the hand");
                    clickWithAFlask(helper, player, controller, -1_000, 4_000, Blocks.AIR, Blocks.LAVA, 4_000);
                    clickWithAFlask(helper, player, controller, -1_000, 0, Blocks.LAVA, Blocks.AIR, 0);
                })
                .thenSucceed();
    }

    private static void clickWithAFlask(GameTestHelper helper, ServerPlayer player, BlockPos controller,
                                        int aCall, int held, Block floor, Block floorAfter, int heldAfter) {
        String what = "a container moving " + aCall + " mB a call with " + held + " mB in it, over " + floor;
        helper.setBlock(FLOOR, floor);
        player.setItemInHand(InteractionHand.MAIN_HAND, Flask.of(aCall, held));
        clickFront(helper, player, controller);
        helper.assertBlock(FLOOR, block -> block == floorAfter, what + ": the floor is not " + floorAfter);
        helper.assertTrue(Flask.isOne(player.getMainHandItem()), what + ": it is gone");
        helper.assertValueEqual(Flask.held(player.getMainHandItem()), heldAfter, what + ": what it holds");
    }

    /** Lava another mod takes off the floor while the claim is asked is not in the bucket too, and the click says why. */
    @GameTest(template = ARENA)
    public static void lavaSomebodyElseTookMeanwhileIsNotInTheBucketToo(GameTestHelper helper) {
        BlockPos controller = controllerPos(WIDTH);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos floor = helper.absolutePos(FLOOR);
        Consumer<BlockEvent.BreakEvent> other = event -> {
            if (event.getPos().equals(floor) && event.getPlayer() == player) {
                helper.setBlock(FLOOR, Blocks.AIR);
            }
        };
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box stands");
                    helper.setBlock(FLOOR, Blocks.LAVA);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                    NeoForge.EVENT_BUS.addListener(other);
                    try {
                        clickFront(helper, player, controller);
                    } finally {
                        NeoForge.EVENT_BUS.unregister(other);
                    }
                    helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket is empty");
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.break.gone"), "what the click said");
                })
                .thenSucceed();
    }

    /**
     * A mod that takes a wall down itself while it is asked (a vein miner) has given the player
     * its item: a resize that hands over another makes a casing out of nothing.
     */
    @GameTest(template = ARENA)
    public static void aWallSomebodyElseTookDownMeanwhileIsNotHandedOverAgain(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        // Out of a box five wide, so a resize takes it down.
        BlockPos wall = helper.absolutePos(CORNER.offset(0, 3, 1));
        int given = 128;
        Consumer<BlockEvent.BreakEvent> other = event -> {
            if (event.getPos().equals(wall) && event.getPlayer() == player) {
                helper.getLevel().removeBlock(wall, false);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, 0, 4))) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), WIDTH, HEIGHT, DEPTH, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), given));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    machine.setPreviewSize(Extent.WIDTH, 5);
                    machine.setPreviewSize(Extent.DEPTH, 5);
                    NeoForge.EVENT_BUS.addListener(other);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                })
                .thenExecuteAfter(40, () -> {
                    NeoForge.EVENT_BUS.unregister(other);
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the big box stands");
                    // 25 walls came down, one of them by the other mod, and 97 went up.
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()),
                            given - 97 + 24, "casings after a resize one of whose walls another mod took down");
                })
                .thenSucceed();
    }

    /**
     * The Build button as it is pressed: through the window's own menu.
     *
     * <p>The rule is to test the gesture and not the method — a test that calls {@code startBuild}
     * proves the arithmetic and nothing about a button. Pressed again while it works, it stops;
     * every press answers on the action bar, because a button that does nothing and says nothing
     * is indistinguishable from a broken one.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theWindowsBuildButtonLaysTheBox(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                    press(helper, player, controller);
                    helper.assertTrue(furnace(helper, controller).isBuilding(), "the button started it");
                    press(helper, player, controller);
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "and pressing it again stopped it");
                    press(helper, player, controller);
                })
                .thenExecuteAfter(20, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "and the box it laid stands");
                    press(helper, player, controller);
                    helper.assertTrue(!machine.isBuilding(), "a formed box has nothing left to build");
                })
                .thenSucceed();
    }

    /**
     * A standing structure grows or shrinks from the slider, the window says what that would do
     * before anything happens, and the rebuild takes down only what is its own. A 3x7x3 box becomes
     * 5x7x5 round the same controller. With a stone left where the new interior goes the plan
     * counts it and Rebuild is refused, and nothing has moved; with it gone the old side and back
     * walls come back to the player, the new walls go up out of the inventory, and the bigger box
     * stands. Every press is the window's own button.
     */
    /**
     * A press that walks the box cannot be sent faster than the controller answers it: a client
     * sending the plan button every packet walked the whole old box and the new shape each time
     * (tens of thousands of positions at the biggest array; review, 2026-12-12). Past the budget
     * a press waits, and the last one is still answered once a walk comes back.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPressThatWalksTheBoxIsAnsweredAtTheControllersPace(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        BlockPos stone = CORNER.offset(1, 2, 3);
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, 0, 4))) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), WIDTH, HEIGHT, DEPTH, pos -> true);
                    helper.setBlock(stone, Blocks.STONE);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the small box stands");
                    machine.setPreviewSize(Extent.WIDTH, 5);
                    machine.setPreviewSize(Extent.DEPTH, 5);
                    for (int press = 0; press < 10 * MultiblockControllerBlockEntity.WALKS_AT_ONCE; press++) {
                        press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    }
                    helper.assertValueEqual(machine.planBlocked(), 1, "the plan counts the stone");
                    helper.setBlock(stone, Blocks.AIR);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 1,
                            "past the budget a press waits: the plan still counts the stone it walked last");
                })
                .thenExecuteAfter(MultiblockControllerBlockEntity.TICKS_PER_WALK + 1, () ->
                        helper.assertValueEqual(furnace(helper, controller).planBlocked(), 0,
                                "and the press that waited is answered once a walk comes back"))
                .thenSucceed();
    }

    /**
     * Two players at one controller, both past its budget: each press is answered, in the order they came. Until
     * 2026-12-24 the controller kept one waiting press for everybody, and the second player's threw the first one's
     * away without a word. And a Build that waited does not stop the build that started before its turn came.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void everyPlayersWaitingPressIsAnswered(GameTestHelper helper) {
        ServerPlayer first = LogicPadTests.testPlayer(helper, "ag-first");
        ServerPlayer second = LogicPadTests.testPlayer(helper, "ag-second");
        BlockPos controller = MultiblockRigs.controllerPos(CORNER.above(), WIDTH);
        int answered = 2 * MultiblockControllerBlockEntity.TICKS_PER_WALK + 2;
        Runnable bothPress = () -> {
            for (int press = 0; press < MultiblockControllerBlockEntity.WALKS_AT_ONCE; press++) {
                press(helper, first, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
            }
            press(helper, first, controller);
            press(helper, second, controller);
            helper.assertTrue(!furnace(helper, controller).isBuilding(), "both presses wait");
        };
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get());
                    // Wide enough that its build is still going when the second press has its turn.
                    furnace(helper, controller).setPreviewSize(Extent.WIDTH, 5);
                    furnace(helper, controller).setPreviewSize(Extent.DEPTH, 5);
                    for (ServerPlayer player : List.of(first, second)) {
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    }
                })
                .thenExecuteAfter(2, bothPress)
                .thenExecuteAfter(answered, () -> {
                    // Neither carries a casing: a build starts, says so and ends for want of blocks.
                    helper.assertTrue(!LogicPadTests.heard(first).isEmpty(), "the first player's waiting Build was never answered");
                    helper.assertTrue(!LogicPadTests.heard(second).isEmpty(), "the second player's waiting Build was never answered");
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "nothing is built out of two empty bags");
                    first.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 150));
                })
                .thenExecuteAfter(MultiblockControllerBlockEntity.WALKS_AT_ONCE * MultiblockControllerBlockEntity.TICKS_PER_WALK, bothPress)
                .thenExecuteAfter(answered, () -> {
                    helper.assertTrue(!LogicPadTests.heard(first).contains("message.actualgenerators.build.stopped")
                            && !LogicPadTests.heard(second).contains("message.actualgenerators.build.stopped"),
                            "the second player's waiting Build stopped the build of the first");
                    helper.assertTrue(LogicPadTests.heard(second).contains("message.actualgenerators.build.already"),
                            "the second player is not told why the press does nothing: " + LogicPadTests.heard(second));
                })
                .thenExecuteAfter(20, () -> helper.assertTrue(furnace(helper, controller).isFormed(),
                        "the first player's build goes on to its end; the first player was told " + LogicPadTests.heard(first)
                                + ", the second " + LogicPadTests.heard(second)))
                .thenSucceed();
    }

    /** Who has walked off, left the world or died before the turn comes starts nothing: no walk over the box, no "Building". */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aWaitingPressOfSomebodyWhoLeftStartsNothing(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-walked");
        ServerPlayer travelled = LogicPadTests.testPlayer(helper, "ag-travelled");
        ServerPlayer dead = LogicPadTests.testPlayer(helper, "ag-dead");
        ServerLevel elsewhere = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(elsewhere != null, "the rig: this server has no second dimension");
        BlockPos controller = MultiblockRigs.controllerPos(CORNER.above(), WIDTH);
        Vec3 beside = helper.absoluteVec(Vec3.atCenterOf(controller));
        helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get());
        List<ServerPlayer> all = List.of(player, travelled, dead);
        all.forEach(one -> one.setPos(beside));
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    for (int press = 0; press < MultiblockControllerBlockEntity.WALKS_AT_ONCE; press++) {
                        press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    }
                    for (ServerPlayer one : all) {
                        press(helper, one, controller);
                        helper.assertTrue(LogicPadTests.heard(one).isEmpty(), "the rig: every Build waits");
                    }
                    player.setPos(beside.add(500, 0, 0));
                    travelled.setServerLevel(elsewhere);
                    dead.setHealth(0);
                })
                .thenExecuteAfter(3 * MultiblockControllerBlockEntity.TICKS_PER_WALK + 2, () -> helper.assertValueEqual(
                        all.stream().map(LogicPadTests::heard).toList(),
                        List.of(List.of("message.actualgenerators.build.outOfReach"),
                                List.of("message.actualgenerators.build.outOfReach"), List.of()),
                        "what who walked off, who left the world and who died hear of the Build that waited"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        // Outside the old box (its back wall is z = 3) and inside the new one's interior.
        BlockPos stone = CORNER.offset(1, 2, 3);
        BlockPos oldWall = CORNER.offset(0, 3, 1);
        BlockPos newWall = CORNER.offset(-1, 3, 1);
        BlockPos newBack = CORNER.offset(1, 3, 4);
        // The old shell is 57 casings; 25 of them (the side walls' middles and the back wall)
        // are inside the new box or off its shell, and the new shell wants 129 minus the 32 that stay.
        int down = 25;
        int laid = 97;
        int given = 128;
        helper.startSequence()
                .thenExecute(() -> {
                    // The arena's floor is where the bigger box's bottom course goes: dug out
                    // first, as a player has to (a build never breaks what is not its own).
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-1, 0, 0), CORNER.offset(3, 0, 4))) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), WIDTH, HEIGHT, DEPTH, pos -> true);
                    helper.setBlock(stone, Blocks.STONE);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), given));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the small box stands");
                    helper.assertTrue(!machine.rebuildWanted(), "and its sliders read its own size");
                    machine.setPreviewSize(Extent.WIDTH, 5);
                    machine.setPreviewSize(Extent.DEPTH, 5);
                    helper.assertTrue(machine.rebuildWanted(), "a bigger size on the sliders is a rebuild waiting");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 1, "the plan counts the stone inside the new box");
                    helper.assertValueEqual(machine.planDown(), down, "and what would come down");
                    helper.assertValueEqual(machine.planUp(), laid, "and what would go up");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(!machine.isBuilding(), "Rebuild is refused while something is in the way");
                    helper.assertTrue(machine.isFormed(), "and nothing has come down");
                    helper.assertBlockPresent(ModBlocks.EXTREME_TEMPERATURE_CASING.get(), oldWall);
                    helper.setBlock(stone, Blocks.AIR);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 0, "cleared, nothing is in the way");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(machine.isBuilding(), "and Rebuild starts it");
                    helper.assertValueEqual(machine.buildLeft(), down + laid, "so many to take down and lay");
                })
                .thenExecuteAfter(40, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(!machine.isBuilding(), "the rebuild is through");
                    helper.assertBlockPresent(Blocks.AIR, oldWall);
                    helper.assertBlockPresent(ModBlocks.EXTREME_TEMPERATURE_CASING.get(), newWall);
                    helper.assertBlockPresent(ModBlocks.EXTREME_TEMPERATURE_CASING.get(), newBack);
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), given - laid + down,
                            "the old walls came back and the new ones went out");
                    helper.assertTrue(machine.isFormed(), "the big box stands");
                    helper.assertValueEqual(machine.structure().sizeX(), 5, "five wide");
                    helper.assertValueEqual(machine.structure().sizeZ(), 5, "five deep");
                    helper.assertTrue(!machine.rebuildWanted(), "and the sliders read it");
                })
                .thenSucceed();
    }

    /**
     * A size set on the sliders is the controller's and survives the window closing: stepped through
     * the window's own buttons, the window closed, the controller made to look at its box again,
     * and a fresh window reads the size back and offers the rebuild.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theSlidersKeepTheirSizeWhenTheWindowIsReopened(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, WIDTH);
        // A loose casing within reach: placed and taken away, it makes the controller look again
        // without unforming anything.
        BlockPos loose = CORNER.offset(-2, 0, 0);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                        WIDTH, HEIGHT, DEPTH, pos -> true))
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the box stands");
                    AbstractContainerMenu window = open(helper, player, controller);
                    press(window, player, MultiblockControllerMenu.previewButton(Extent.WIDTH, 1));
                    press(window, player, MultiblockControllerMenu.previewButton(Extent.WIDTH, 1));
                    press(window, player, MultiblockControllerMenu.previewButton(Extent.DEPTH, 2));
                    helper.assertValueEqual(machine.previewSize(Extent.WIDTH), 5, "two steps up from three");
                    window.removed(player);
                    helper.setBlock(loose, ModBlocks.EXTREME_TEMPERATURE_CASING.get());
                })
                .thenExecuteAfter(5, () -> helper.setBlock(loose, Blocks.AIR))
                .thenExecuteAfter(10, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the box still stands");
                    if (!(open(helper, player, controller) instanceof MultiblockControllerMenu<?> window)) {
                        throw new GameTestAssertException("the controller's window is not a controller's");
                    }
                    helper.assertValueEqual(window.previewSize(Extent.WIDTH), 5, "a fresh window reads the width back");
                    helper.assertValueEqual(window.previewSize(Extent.DEPTH), 5, "and the depth");
                    helper.assertTrue(window.rebuildWanted(), "and offers the rebuild");
                    window.removed(player);
                })
                .thenSucceed();
    }

    /** The window's Build button, pressed the way the client presses it. */
    private static void press(GameTestHelper helper, ServerPlayer player, BlockPos controller) {
        press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
    }

    private static void press(GameTestHelper helper, ServerPlayer player, BlockPos controller, int id) {
        press(open(helper, player, controller), player, id);
    }

    private static void press(AbstractContainerMenu window, ServerPlayer player, int id) {
        if (!window.clickMenuButton(player, id)) {
            throw new GameTestAssertException("the window does not answer button " + id);
        }
    }

    /** The controller's window, opened the way a click opens it. */
    private static AbstractContainerMenu open(GameTestHelper helper, ServerPlayer player, BlockPos controller) {
        if (!(helper.getBlockEntity(controller) instanceof MenuProvider provider)) {
            throw new GameTestAssertException("no window on the controller");
        }
        AbstractContainerMenu window = provider.createMenu(1, player.getInventory(), player);
        if (window == null) {
            throw new GameTestAssertException("the controller opens no window");
        }
        return window;
    }

    /** What a smaller box would lay its casing over, or leave open outside, is in the way: a lake of Corium was gone with one press. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theFloorsFluidIsInTheWayOfASmallerBox(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        BlockPos kept = controller.offset(0, 0, 1).atY(CORNER.getY() + 1);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 5, HEIGHT, 5, pos -> true);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the rig: the box of five stands");
                    machine.setPreviewSize(Extent.WIDTH, 3);
                    machine.setPreviewSize(Extent.DEPTH, 3);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 8, "sources of Corium in the way of the box of three, of nine on the floor");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(!machine.isBuilding() && machine.isFormed(), "the box of five stays while they are there");
                    for (int x = 1; x < 4; x++) {
                        for (int z = 1; z < 4; z++) {
                            BlockPos pos = CORNER.offset(x, 1, z);
                            if (!pos.equals(kept)) {
                                helper.setBlock(pos, Blocks.AIR);
                            }
                        }
                    }
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 0, "and with the lake taken out nothing is: what still runs is no source");
                })
                .thenSucceed();
    }

    /** The same for the rest of a box: a resize stopped after its first blocks and pressed again for a smaller one lays nothing over the lake. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aStoppedResizeLaysNothingOverTheFloorsFluid(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 5, HEIGHT, 5, pos -> true);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    machine.setPreviewSize(Extent.HEIGHT, HEIGHT + 1);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(machine.isBuilding(), "the rig: the box grows");
                })
                .thenWaitUntil(() -> helper.assertTrue(!furnace(helper, controller).isFormed(), "the rig: its first blocks are down"))
                .thenExecute(() -> {
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "the rig: the press stops it");
                })
                .thenExecuteAfter(10, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(!machine.isFormed(), "the rig: half of a box is left");
                    machine.setPreviewSize(Extent.HEIGHT, HEIGHT);
                    machine.setPreviewSize(Extent.WIDTH, 3);
                    machine.setPreviewSize(Extent.DEPTH, 3);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(sources(helper), 9, "buckets of Corium on the floor after a press for a box of three");
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "it waits for them to be taken");
                })
                .thenSucceed();
    }

    /** Nor does a Build where a box fell apart, by a pickaxe or by whatever else, and after the world was opened again: what was poured is there still. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aBuildWhereABoxFellApartLaysNothingOverTheFloorsFluid(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 5, HEIGHT, 5, pos -> true);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box of five stands");
                    helper.setBlock(CORNER.offset(0, HEIGHT - 1, 4), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(!furnace(helper, controller).isFormed(), "the rig: it falls apart"))
                .thenExecute(() -> Saves.reload(helper, controller))
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(!machine.isFormed(), "the rig: it is still apart");
                    machine.setPreviewSize(Extent.WIDTH, 3);
                    machine.setPreviewSize(Extent.DEPTH, 3);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(sources(helper), 9, "buckets of Corium on the floor after a press for a box of three");
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "it waits for them to be taken");
                    furnace(helper, controller).setPreviewSize(Extent.WIDTH, 5);
                    furnace(helper, controller).setPreviewSize(Extent.DEPTH, 5);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
                })
                .thenWaitUntil(() -> helper.assertTrue(furnace(helper, controller).isFormed(), "the same box is not built up again over its own floor"))
                .thenExecute(() -> helper.assertValueEqual(sources(helper), 9, "buckets of Corium on the floor of the box built up again"))
                .thenSucceed();
    }

    /** Nor does a controller that was taken down and laid again, and knows of no box before it: a source where a wall goes is in the way of anyone's. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aControllerLaidAnewLaysNothingOverALake(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 5, HEIGHT, 5, pos -> true);
                    helper.setBlock(CORNER.offset(0, HEIGHT - 1, 4), Blocks.AIR);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                    BlockState front = helper.getBlockState(controller);
                    helper.setBlock(controller, Blocks.AIR);
                    helper.setBlock(controller, front);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    AnnihilationFurnaceBlockEntity machine = furnace(helper, controller);
                    helper.assertTrue(!machine.isFormed(), "the rig: a wall is open");
                    machine.setPreviewSize(Extent.WIDTH, 3);
                    machine.setPreviewSize(Extent.DEPTH, 3);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_BUILD);
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertValueEqual(sources(helper), 9, "buckets of Corium on the floor after a press at a controller laid anew");
                    helper.assertTrue(!furnace(helper, controller).isBuilding(), "it waits for them to be taken");
                })
                .thenSucceed();
    }

    /** What lies on the floor of a box that fell apart is in the way beside a new one, but for water, another box's floor, and all of it once the controller is turned. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void onlyItsOwnLakeIsInTheWayBesideABox(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 5);
        BlockPos other = CORNER.offset(2, 0, 2);
        // A box in front of the controller, clear of the floor.
        BlockPos min = helper.absolutePos(controller).offset(-1, 0, -2);
        BlockPos max = min.offset(2, HEIGHT - 1, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 5, HEIGHT, 5, pos -> true);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(furnace(helper, controller).isFormed(), "the rig: the box of five stands");
                    helper.setBlock(CORNER.offset(0, HEIGHT - 1, 4), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(!furnace(helper, controller).isFormed(), "the rig: it falls apart"))
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace(helper, controller).pouredWhereNoFloorIs(helper.getLevel(), min, max).size(), 9, "sources of Corium in the way");
                    heatFloor(helper, 5, 5, Blocks.WATER);
                    helper.assertValueEqual(furnace(helper, controller).pouredWhereNoFloorIs(helper.getLevel(), min, max).size(), 0, "sources of water in the way");
                    for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(4, HEIGHT - 1, 4))) {
                        if (!pos.equals(controller)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                    MultiblockRigs.buildBox(helper, other, ModBlocks.ANNIHILATION_FURNACE.get(), 3, HEIGHT, 3, pos -> true);
                    helper.setBlock(other.offset(1, 1, 1), ModBlocks.CORIUM.get());
                })
                .thenWaitUntil(() -> helper.assertTrue(furnace(helper, MultiblockRigs.controllerPos(other, 3)).isFormed(), "the rig: another box stands on the old floor"))
                .thenExecute(() -> {
                    helper.assertValueEqual(furnace(helper, controller).pouredWhereNoFloorIs(helper.getLevel(), min, max).size(), 0, "sources on another box's floor in the way");
                    helper.setBlock(MultiblockRigs.controllerPos(other, 3), Blocks.AIR);
                    heatFloor(helper, 5, 5, ModBlocks.CORIUM.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertValueEqual(furnace(helper, controller).pouredWhereNoFloorIs(helper.getLevel(), min, max).size(), 9, "the rig: sources of Corium in the way again");
                    furnace(helper, controller).turned();
                    helper.assertValueEqual(furnace(helper, controller).pouredWhereNoFloorIs(helper.getLevel(), min, max).size(), 0, "sources in the way of a controller that was turned");
                })
                .thenSucceed();
    }

    /** A saved box no config allows is none: a floor from one edge of the world to the other would be walked at the next press. */
    @GameTest(template = ARENA)
    public static void aSavedBoxLargerThanAnyIsForgotten(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.ANNIHILATION_FURNACE.get());
        AnnihilationFurnaceBlockEntity machine = furnace(helper, CORNER);
        BlockPos at = helper.absolutePos(CORNER);
        for (int reach : new int[]{7, 100}) {
            CompoundTag saved = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            for (String box : new String[]{"LastFloor", "HalfDown"}) {
                saved.putLongArray(box, new long[]{at.offset(-reach, 0, -reach).asLong(), at.offset(reach, 7, reach).asLong()});
            }
            machine.loadWithComponents(saved, helper.getLevel().registryAccess());
            CompoundTag kept = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            for (String box : new String[]{"LastFloor", "HalfDown"}) {
                helper.assertValueEqual(kept.contains(box), reach == 7, box + " of " + (2 * reach + 1) + " blocks is kept");
            }
        }
        helper.succeed();
    }

    /** The sources on the floor of a box of five. */
    private static int sources(GameTestHelper helper) {
        int sources = 0;
        for (int x = 1; x < 4; x++) {
            for (int z = 1; z < 4; z++) {
                sources += helper.getLevel().getFluidState(helper.absolutePos(CORNER.offset(x, 1, z))).isSource() ? 1 : 0;
            }
        }
        return sources;
    }

    /** A block that carries something is worth more than its hardness: it is not burned, whoever made it, and a plain one of the same is. */
    @GameTest(template = ARENA)
    public static void aBlockWithSomethingInItDoesNotBurn(GameTestHelper helper) {
        BlockPos at = CORNER.above();
        StoreRigs.crate(helper, at, new ItemStack(Items.DIAMOND), 640);
        ItemStack crate = MultiblockControllerBlockEntity.asItem(helper.getBlockState(at), helper.getBlockEntity(at));
        helper.assertTrue(KeepsContents.holds(crate), "the rig: the Crate's item holds the diamonds");
        ItemStack barrel = new ItemStack(Items.BARREL);
        barrel.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        ItemStack copied = new ItemStack(Items.BARREL);
        CompoundTag kept = new CompoundTag();
        kept.putString("id", "minecraft:barrel");
        kept.putString("Tank", "full");
        copied.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(kept));
        // Another mod keeps what its block holds in a part of its own, which nobody else can read.
        ItemStack foreign = new ItemStack(Items.BARREL);
        foreign.set(ModDataComponents.ENERGY.get(), 5_000_000L);
        List<String> wrong = new ArrayList<>();
        Map.of("a full Crate", crate, "a barrel with a diamond", barrel, "one with data of its block", copied, "one with a part of a mod's own", foreign)
                .forEach((what, stack) -> {
                    if (AnnihilationFurnaceBlockEntity.energyFor(stack) != 0) {
                        wrong.add(what);
                    }
                    if (AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(stack.getItem())) <= 0) {
                        wrong.add("not a plain one of " + what);
                    }
                });
        helper.assertTrue(wrong.isEmpty(), "burned with what is in them: " + wrong);
        helper.succeed();
    }
}
