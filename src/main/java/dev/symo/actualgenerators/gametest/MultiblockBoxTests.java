package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.ElectricBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The multiblock framework: what every box shares, whatever it does inside.
 *
 * <p>What matters: a box a player builds becomes a machine the moment the last casing goes in
 * and stops being one the moment a casing comes out; Build and Resize lay and take down nothing
 * that is not theirs and pay for every block; the hatches are the only doors and the redstone
 * hatch says what it is told to.
 *
 * <p>The box is the Stratum Tank, whose walls are casing all round: the controller in the bottom
 * row of the front wall, the wall centred on it. Where a test needs items or FE at a hatch, a
 * blast furnace stands in its place.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MultiblockBoxTests {
    static final String ARENA = "arena";

    /** The box's near corner; the arena's floor is y=1 and the shell's bottom layer replaces it. */
    static final BlockPos CORNER = new BlockPos(1, 1, 1);

    /** The smallest tank, and the one after it: both are cubes round one controller. */
    static final int SIZE = 3;
    static final int LARGER = 5;
    static final BlockPos CONTROLLER = MultiblockRigs.controllerPos(CORNER, SIZE);
    /** Room for both, the floor the larger one's bottom course stands in included. */
    static final BlockPos ROOM_FROM = CORNER.offset(-1, 0, 0);
    static final BlockPos ROOM_TO = ROOM_FROM.offset(LARGER - 1, LARGER - 1, LARGER - 1);

    /** What a resize from the one to the other takes down, and lays: the front and the floor of the small one stay. */
    static final int DOWN = 11;
    static final int LAID = shellOf(LARGER) - (shellOf(SIZE) - DOWN);

    /** The Electric Blast Furnace of the tests that need a door for items and one for FE. */
    private static final int STOP = ElectricBlastFurnaceBlockEntity.MIN_STOP;

    private MultiblockBoxTests() {
    }

    // ------------------------------------------------------------------ forming

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void formsWhenAPlayerPlacesTheLastCasingAndComesApartWhenOneBreaks(GameTestHelper helper) {
        BlockPos controller = CONTROLLER;
        BlockPos missing = CORNER.offset(1, 1, 2);
        BlockPos beside = missing.west();
        BlockPos side = CORNER.offset(2, 1, 1);
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> buildBox(helper, SIZE, pos -> !pos.equals(missing)))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!tank(helper, controller).isFormed(), "a box with a hole in it is not a box");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, false);
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, false);

                    // The last casing goes in as a player would put it: clicked on to the casing beside the gap.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.MACHINE_CASING.toStack());
                    BlockPos worldBeside = helper.absolutePos(beside);
                    BlockHitResult hit = new BlockHitResult(
                            worldBeside.getCenter().relative(Direction.EAST, 0.5), Direction.EAST, worldBeside, false);
                    player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                    helper.assertBlock(missing, block -> block == ModBlocks.MACHINE_CASING.get(), "the click placed the casing");
                })
                .thenExecuteAfter(2, () -> {
                    StratumTankBlockEntity tank = tank(helper, controller);
                    helper.assertTrue(tank.isFormed(), "the box formed on the tick after the last casing went in");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, true);
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, true);
                    helper.assertBlockProperty(missing, MultiblockCasingBlock.FORMED, true);
                    MultiblockControllerBlockEntity.Structure structure = tank.structure();
                    helper.assertTrue(structure != null && structure.describe().equals("3×3×3"),
                            "a 3x3x3 box is a 3x3x3 box");
                    helper.assertValueEqual(tank.interiorVolume(), 1, "blocks inside");

                    helper.destroyBlock(side);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!tank(helper, controller).isFormed(), "a broken casing takes the box apart");
                    helper.assertBlockProperty(controller, MultiblockControllerBlock.FORMED, false);
                    helper.assertBlockProperty(missing, MultiblockCasingBlock.FORMED, false);
                    helper.setBlock(side, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(tank(helper, controller).isFormed(), "and the casing going back in forms it again");
                    helper.assertBlockProperty(side, MultiblockCasingBlock.FORMED, true);
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nothingFormsRoundAFilledInteriorASecondControllerOrABoxOfNoSize(GameTestHelper helper) {
        BlockPos controller = CONTROLLER;
        BlockPos inside = CORNER.offset(1, 1, 1);
        BlockPos second = CORNER.offset(2, 1, 1);

        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, CORNER, ModBlocks.STRATUM_TANK.get(), SIZE, LARGER, SIZE, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!tank(helper, controller).isFormed(), "a 3x5x3 is not a cube");
                    buildBox(helper, SIZE, pos -> true);
                    helper.setBlock(inside, Blocks.STONE);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!tank(helper, controller).isFormed(), "a box with something in it is not hollow");
                    helper.setBlock(inside, Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(tank(helper, controller).isFormed(), "emptied, it forms");
                    helper.setBlock(second, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.EAST));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!tank(helper, controller).isFormed(), "two controllers in one shell form nothing");
                    helper.assertTrue(!tank(helper, second).isFormed(), "for either of them");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ hatches

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theHatchesAreTheOnlyDoorsAndAHatchClickOpensTheController(GameTestHelper helper) {
        BlockPos itemHatch = MultiblockRigs.furnaceInlet(CORNER, STOP);
        BlockPos energyHatch = MultiblockRigs.furnacePower(CORNER, STOP);
        BlockPos casing = CORNER;
        int pushed = 1_000;
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> buildFurnace(helper))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper).isFormed(), "hatches are shell");
                    helper.assertBlockProperty(itemHatch, MultiblockCasingBlock.FORMED, true);

                    helper.assertTrue(items(helper, itemHatch, Direction.WEST) != null, "an item hatch offers items on its outer face");
                    helper.assertTrue(items(helper, energyHatch, Direction.SOUTH) == null, "an energy hatch offers none");
                    helper.assertTrue(items(helper, CONTROLLER, Direction.NORTH) == null, "nor does the controller");
                    helper.assertTrue(items(helper, casing, Direction.WEST) == null, "nor a casing");

                    IEnergyStorage energy = energy(helper, energyHatch, Direction.SOUTH);
                    helper.assertTrue(energy != null, "an energy hatch offers energy");
                    helper.assertTrue(energy(helper, itemHatch, Direction.WEST) == null, "an item hatch offers none");
                    helper.assertTrue(energy(helper, CONTROLLER, Direction.NORTH) == null, "nor does the controller");

                    // A click on the item hatch is the hatch's own window, which names the controller.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, itemHatch, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu window && window.formed(),
                            "the item hatch opens its own window on a standing box, but " + player.containerMenu.getClass().getSimpleName());
                    player.closeContainer();

                    helper.assertValueEqual(energy.receiveEnergy(pushed, false), pushed, "FE taken in at the hatch");
                    helper.assertValueEqual(furnace(helper).energyStorage().stored(), (long) pushed, "FE in the controller's buffer");

                    // Take the box apart: the hatch is still there, its door is not.
                    helper.destroyBlock(CORNER.offset(0, 1, 0));
                })
                .thenExecuteAfter(2, () -> {
                    IEnergyStorage energy = energy(helper, energyHatch, Direction.SOUTH);
                    helper.assertTrue(energy != null, "the capability stays, so a cached cable is not stale");
                    helper.assertValueEqual(energy.receiveEnergy(pushed, false), 0, "but it takes nothing without a box");
                    helper.assertValueEqual(furnace(helper).energyStorage().stored(), (long) pushed, "FE the controller keeps");
                    IItemHandler items = items(helper, itemHatch, Direction.WEST);
                    helper.assertTrue(items != null && items.getSlots() > 0, "and the item hatch keeps its own slots");
                    helper.assertBlockProperty(itemHatch, MultiblockCasingBlock.FORMED, false);

                    LogicPadTests.rightClick(helper, player, itemHatch, false);
                    helper.assertTrue(player.containerMenu instanceof HatchMenu window && !window.formed(),
                            "and a click on it opens its window, which says there is no structure");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aRedstoneHatchGatesTheController(GameTestHelper helper) {
        BlockPos redstoneHatch = CORNER.offset(1, 1, 2);
        BlockPos lever = redstoneHatch.south();

        helper.startSequence()
                .thenExecute(() -> {
                    CrudeBlastFurnaceTests.build(helper, 3);
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                    helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE, AttachFace.WALL)
                            .setValue(LeverBlock.FACING, Direction.SOUTH));
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "a redstone hatch is shell too");
                    helper.assertValueEqual(hatch(helper, redstoneHatch).mode(), HatchSignal.CONTROL, "and starts as a control");
                    chargeForASignal(helper);
                })
                .thenExecuteAfter(10, () -> {
                    assertWaits(helper, "without a signal");
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(25, () -> helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).lit(),
                        "a lever on the hatch, away from the controller, starts it"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aRedstoneHatchReportsWhatItsWindowTellsItTo(GameTestHelper helper) {
        BlockPos redstoneHatch = MultiblockRigs.furnaceOutlet(CORNER, STOP);
        BlockPos lamp = redstoneHatch.east();
        ServerPlayer player = LogicPadTests.testPlayer(helper);

        helper.startSequence()
                .thenExecute(() -> {
                    buildFurnace(helper);
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                    helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(furnace(helper).isFormed(), "the box stands");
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
                    helper.assertValueEqual(((RedstoneHatchMenu) player.containerMenu).controllerBlock(), ModBlocks.ELECTRIC_BLAST_FURNACE.get(),
                            "the block on the tab");
                    player.containerMenu.clickMenuButton(player, RedstoneHatchMenu.BUTTON_CONTROLLER);
                    helper.assertTrue(player.containerMenu instanceof ElectricBlastFurnaceMenu, "the tab opens the controller's window, but "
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
                    furnace(helper).energyStorage().setEnergy(furnace(helper).energyStorage().capacity() / 2);
                })
                .thenExecuteAfter(25, () -> {
                    helper.assertTrue(hatch(helper, redstoneHatch).emitted() > 0, "a buffer with something in it is a signal");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> lit, "and the lamp is on again");
                    helper.destroyBlock(CORNER.offset(0, 1, 0));
                })
                .thenExecuteAfter(8, () -> {
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 0, "a hatch with no box behind it reports nothing");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, lit -> !lit, "and the lamp is out");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aReportingHatchBesideTheControllerDoesNotPowerItButALeverDoes(GameTestHelper helper) {
        BlockPos redstoneHatch = CONTROLLER.east();
        BlockPos lever = CONTROLLER.north();

        helper.startSequence()
                .thenExecute(() -> {
                    CrudeBlastFurnaceTests.build(helper, 3);
                    helper.setBlock(redstoneHatch, ModBlocks.REDSTONE_HATCH.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).isFormed(), "the box stands");
                    hatch(helper, redstoneHatch).setMode(HatchSignal.FORMED);
                    helper.assertValueEqual(hatch(helper, redstoneHatch).emitted(), 15, "the hatch beside the controller is a full signal");
                    chargeForASignal(helper);
                })
                .thenExecuteAfter(15, () -> {
                    helper.assertTrue(!CrudeBlastFurnaceTests.furnace(helper).readPower(), "which the controller does not read: a hatch never feeds its own box");
                    assertWaits(helper, "so");
                    helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE, AttachFace.WALL)
                            .setValue(LeverBlock.FACING, Direction.NORTH));
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(25, () -> {
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).readPower(), "a lever on the controller is read");
                    helper.assertTrue(CrudeBlastFurnaceTests.furnace(helper).lit(), "and starts it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ rig

    /** The smallest Electric Blast Furnace, which has a door for items and one for FE: input hatch west, output hatch east, power at the back. */
    private static void buildFurnace(GameTestHelper helper) {
        MultiblockRigs.buildElectricFurnace(helper, CORNER, STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
        helper.setBlock(MultiblockRigs.furnaceInlet(CORNER, STOP), ModBlocks.ITEM_INPUT_HATCH.get());
        helper.setBlock(MultiblockRigs.furnaceOutlet(CORNER, STOP), ModBlocks.ITEM_OUTPUT_HATCH.get());
        helper.setBlock(MultiblockRigs.furnacePower(CORNER, STOP), ModBlocks.ENERGY_INPUT_HATCH.get());
    }

    private static ElectricBlastFurnaceBlockEntity furnace(GameTestHelper helper) {
        if (helper.getBlockEntity(MultiblockRigs.controllerPos(CORNER, ElectricBlastFurnaceBlockEntity.side(STOP))) instanceof ElectricBlastFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new GameTestAssertException("no electric blast furnace");
    }

    /** A crude furnace's charge for one steel, coal and all, behind "works with a signal". */
    private static void chargeForASignal(GameTestHelper helper) {
        CrudeBlastFurnaceBlockEntity furnace = CrudeBlastFurnaceTests.furnace(helper);
        furnace.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        for (ItemStack stack : List.of(new ItemStack(Items.COAL), new ItemStack(ModItems.IRON_DUST.get(), 2), ModItems.CALCITE_BLEND.toStack())) {
            helper.assertTrue(ItemHandlerHelper.insertItem(furnace.inputItems(), stack, false).isEmpty(), "the rig: the charge goes in");
        }
    }

    private static void assertWaits(GameTestHelper helper, String when) {
        helper.assertValueEqual(CrudeBlastFurnaceTests.furnace(helper).inputItems().count(), 4, when + " nothing is taken: items in the input hatch");
        helper.assertTrue(!CrudeBlastFurnaceTests.furnace(helper).lit(), when + " no fire is lit");
    }

    /** A hollow cube of casing from {@link #CORNER} with the tank's controller in its front wall. */
    private static void buildBox(GameTestHelper helper, int size, Predicate<BlockPos> place) {
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.STRATUM_TANK.get(), size, size, size, place);
    }

    /** Every slider the window has, set to one length. */
    static void resizeTo(MultiblockControllerBlockEntity machine, int size) {
        for (Extent extent : machine.sliders()) {
            machine.setPreviewSize(extent, size);
        }
    }

    /** The casings of a hollow cube beside its controller. */
    static int shellOf(int size) {
        return size * size * size - (size - 2) * (size - 2) * (size - 2) - 1;
    }

    /** Right-clicks the north face of the controller with what is in hand, as a player standing in front of it would. */
    static void clickFront(GameTestHelper helper, ServerPlayer player, BlockPos controller) {
        BlockPos worldPos = helper.absolutePos(controller);
        BlockHitResult hit = new BlockHitResult(
                worldPos.getCenter().relative(Direction.NORTH, 0.5), Direction.NORTH, worldPos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    static StratumTankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof StratumTankBlockEntity tank) {
            return tank;
        }
        throw new GameTestAssertException("no stratum tank at " + pos);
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
        BlockPos controller = CONTROLLER;
        int shell = shellOf(SIZE);
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(!machine.isFormed(), "nothing stands yet");
                    machine.startBuild(player);
                    helper.assertTrue(machine.isBuilding(), "and it has something to lay");
                    helper.assertValueEqual(machine.buildLeft(), shell, "every block of the shell but its own");
                })
                .thenExecuteAfter(1, () -> assertLaidFromTheGround(helper, controller))
                .thenExecuteAfter(20, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "and it built itself");
                    MachineFrameworkTests.assertWindowFits(helper, controller, "stratum_tank formed");
                    helper.assertTrue(!machine.isBuilding(), "and stopped when there was nothing left");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()),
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
        BlockPos far = CORNER.offset(SIZE - 1, SIZE - 1, SIZE - 1);
        int top = Integer.MIN_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
            if (helper.getBlockState(pos).is(ModBlocks.MACHINE_CASING.get())) {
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
                helper.assertBlockPresent(ModBlocks.MACHINE_CASING.get(), pos.immutable());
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
        BlockPos controller = CONTROLLER;
        BlockPos inTheWay = CORNER.above(SIZE - 1);
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    helper.setBlock(inTheWay, Blocks.OBSIDIAN);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 8));
                    tank(helper, controller).startBuild(player);
                })
                .thenExecuteAfter(20, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertValueEqual(machine.buildBlocked(), 1, "the obsidian is counted, not broken");
                    helper.assertBlockPresent(Blocks.OBSIDIAN, inTheWay);
                    helper.assertTrue(!machine.isBuilding(), "and it gave up when the casings ran out");
                    helper.assertTrue(!machine.isFormed(), "half a box is not a box");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 0,
                            "every casing it had went into the wall");
                })
                .thenSucceed();
    }

    /** The room of the small box and the larger one, its floor too. */
    static void clearRoom(GameTestHelper helper) {
        BlockPos.betweenClosed(ROOM_FROM, ROOM_TO).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
    }

    /**
     * The footprint dug out, which is what a player does before pressing Build: the arena's floor
     * stands in the box's bottom layer, and a build skips what is in the way rather than breaking
     * it.
     */
    static void clearBox(GameTestHelper helper) {
        BlockPos.betweenClosed(CORNER, CORNER.offset(SIZE - 1, SIZE - 1, SIZE - 1)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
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
        BlockPos controller = CONTROLLER;
        BlockPos refused = helper.absolutePos(CORNER.above(2));
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(refused)) {
                event.setCanceled(true);
            }
        };
        // A refused block is told to no neighbour; the one laid beside it is, once.
        BlockPos laid = helper.absolutePos(CORNER.above(1));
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
                    helper.setBlock(controller, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    tank(helper, controller).startBuild(player);
                })
                .thenExecuteAfter(20, () -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    NeoForge.EVENT_BUS.unregister(neighbours);
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertValueEqual(told[1], 1, "times the neighbours were told of a block the build laid");
                    helper.assertValueEqual(told[0], 0, "times the neighbours were told of a block somebody refused");
                    helper.assertBlock(CORNER.above(2), block -> block == Blocks.AIR,
                            "the block somebody said no to was not placed");
                    helper.assertTrue(machine.buildRefused() > 0, "and the window says it was refused");
                    helper.assertTrue(!machine.isFormed(), "so the box is not formed");
                    helper.assertValueEqual(machine.buildBlocked(), 0, "nothing was in the way; it was not allowed");
                })
                .thenSucceed();
    }

    /**
     * A box that would reach past the world's top is not begun: up there nothing can be laid, a
     * spot reads as air for ever, and every press took a casing for each of them.
     */
    @GameTest(template = ARENA)
    public static void aBoxThatReachesOutOfTheWorldTakesNoBlockAndSaysSo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos below = helper.absolutePos(CORNER);
        // The controller stands in the lowest of three courses, so the top one is past the last block.
        BlockPos controller = below.atY(level.getMaxBuildHeight() - 2);
        try {
            level.setBlock(controller, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
            if (!(level.getBlockEntity(controller) instanceof StratumTankBlockEntity machine)) {
                throw new GameTestAssertException("no tank at the top of the world");
            }
            player.setPos(Vec3.atCenterOf(controller));
            player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
            for (int press = 0; press < 2; press++) {
                machine.startBuild(player);
                for (int tick = 0; tick < 10; tick++) {
                    machine.serverTick(level, controller, machine.getBlockState());
                }
            }
            helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 64,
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
     * And a tank that stands as high as the world goes is not taken down for one size taller:
     * its old walls would have come off for a box that can never stand.
     */
    @GameTest(template = ARENA)
    public static void aResizeThatReachesOutOfTheWorldLeavesTheBoxStanding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        // The box's top course is the last one of the world.
        BlockPos corner = CORNER.atY(level.getMaxBuildHeight() - SIZE - helper.absolutePos(BlockPos.ZERO).getY());
        BlockPos controller = MultiblockRigs.controllerPos(corner, SIZE);
        int[] standing = new int[1];
        int[] blocked = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, corner, ModBlocks.STRATUM_TANK.get(), SIZE, SIZE, SIZE, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                })
                .thenExecuteAfter(5, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the rig: a tank stands as high as the world goes");
                    standing[0] = casings(helper, corner);
                    resizeTo(machine, LARGER);
                    machine.planRebuild(player);
                    blocked[0] = machine.planBlocked();
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                })
                .thenExecuteAfter(20, () -> {
                    int left = casings(helper, corner);
                    boolean formed = tank(helper, controller).isFormed();
                    BlockPos.betweenClosed(corner, corner.offset(SIZE, SIZE - 1, SIZE)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.assertValueEqual(left, standing[0], "casings of the box that stands");
                    helper.assertTrue(formed, "and it still stands");
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), 64,
                            "casings the player keeps");
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.build.outside"),
                            "what the press said");
                    helper.assertTrue(blocked[0] > 0, "and the popover counts the blocks past the top as in the way");
                })
                .thenSucceed();
    }

    private static int casings(GameTestHelper helper, BlockPos corner) {
        return (int) BlockPos.betweenClosedStream(corner, corner.offset(SIZE, SIZE - 1, SIZE))
                .filter(pos -> helper.getBlockState(pos).is(ModBlocks.MACHINE_CASING.get())).count();
    }

    /**
     * A mod that takes a wall down itself while it is asked (a vein miner) has given the player
     * its item: a resize that hands over another makes a casing out of nothing.
     */
    @GameTest(template = ARENA)
    public static void aWallSomebodyElseTookDownMeanwhileIsNotHandedOverAgain(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = CONTROLLER;
        // Out of a box five wide, so a resize takes it down.
        BlockPos wall = helper.absolutePos(CORNER.offset(0, 1, 1));
        int given = 128;
        Consumer<BlockEvent.BreakEvent> other = event -> {
            if (event.getPos().equals(wall) && event.getPlayer() == player) {
                helper.getLevel().removeBlock(wall, false);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    clearRoom(helper);
                    buildBox(helper, SIZE, pos -> true);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), given));
                })
                .thenExecuteAfter(5, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    resizeTo(machine, LARGER);
                    NeoForge.EVENT_BUS.addListener(other);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                })
                .thenExecuteAfter(40, () -> {
                    NeoForge.EVENT_BUS.unregister(other);
                    helper.assertTrue(tank(helper, controller).isFormed(), "the rig: the big box stands");
                    // One of the walls that came down was the other mod's.
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()),
                            given - LAID + DOWN - 1, "casings after a resize one of whose walls another mod took down");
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
        BlockPos controller = CONTROLLER;
        helper.startSequence()
                .thenExecute(() -> {
                    clearBox(helper);
                    helper.setBlock(controller, ModBlocks.STRATUM_TANK.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                    press(helper, player, controller);
                    helper.assertTrue(tank(helper, controller).isBuilding(), "the button started it");
                    press(helper, player, controller);
                    helper.assertTrue(!tank(helper, controller).isBuilding(), "and pressing it again stopped it");
                    press(helper, player, controller);
                })
                .thenExecuteAfter(20, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "and the box it laid stands");
                    press(helper, player, controller);
                    helper.assertTrue(!machine.isBuilding(), "a formed box has nothing left to build");
                })
                .thenSucceed();
    }

    /**
     * A press that walks the box cannot be sent faster than the controller answers it: a client
     * sending the plan button every packet walked the whole old box and the new shape each time
     * (tens of thousands of positions at the biggest array). Past the budget a press waits, and the last one is still answered once a walk comes back.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aPressThatWalksTheBoxIsAnsweredAtTheControllersPace(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = CONTROLLER;
        BlockPos stone = CORNER.offset(1, 2, 3);
        helper.startSequence()
                .thenExecute(() -> {
                    clearRoom(helper);
                    buildBox(helper, SIZE, pos -> true);
                    helper.setBlock(stone, Blocks.STONE);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                })
                .thenExecuteAfter(5, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the small box stands");
                    resizeTo(machine, LARGER);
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
                        helper.assertValueEqual(tank(helper, controller).planBlocked(), 0,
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
        BlockPos controller = CONTROLLER.above();
        int answered = 2 * MultiblockControllerBlockEntity.TICKS_PER_WALK + 2;
        Runnable bothPress = () -> {
            for (int press = 0; press < MultiblockControllerBlockEntity.WALKS_AT_ONCE; press++) {
                press(helper, first, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
            }
            press(helper, first, controller);
            press(helper, second, controller);
            helper.assertTrue(!tank(helper, controller).isBuilding(), "both presses wait");
        };
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(controller, ModBlocks.STRATUM_TANK.get());
                    // Wide enough that its build is still going when the second press has its turn.
                    resizeTo(tank(helper, controller), LARGER);
                    for (ServerPlayer player : List.of(first, second)) {
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    }
                })
                .thenExecuteAfter(2, bothPress)
                .thenExecuteAfter(answered, () -> {
                    // Neither carries a casing: a build starts, says so and ends for want of blocks.
                    helper.assertTrue(!LogicPadTests.heard(first).isEmpty(), "the first player's waiting Build was never answered");
                    helper.assertTrue(!LogicPadTests.heard(second).isEmpty(), "the second player's waiting Build was never answered");
                    helper.assertTrue(!tank(helper, controller).isBuilding(), "nothing is built out of two empty bags");
                    first.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 150));
                })
                .thenExecuteAfter(MultiblockControllerBlockEntity.WALKS_AT_ONCE * MultiblockControllerBlockEntity.TICKS_PER_WALK, bothPress)
                .thenExecuteAfter(answered, () -> {
                    helper.assertTrue(!LogicPadTests.heard(first).contains("message.actualgenerators.build.stopped")
                            && !LogicPadTests.heard(second).contains("message.actualgenerators.build.stopped"),
                            "the second player's waiting Build stopped the build of the first");
                    helper.assertTrue(LogicPadTests.heard(second).contains("message.actualgenerators.build.already"),
                            "the second player is not told why the press does nothing: " + LogicPadTests.heard(second));
                })
                .thenExecuteAfter(20, () -> helper.assertTrue(tank(helper, controller).isFormed(),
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
        BlockPos controller = CONTROLLER.above();
        Vec3 beside = helper.absoluteVec(Vec3.atCenterOf(controller));
        helper.setBlock(controller, ModBlocks.STRATUM_TANK.get());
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

    /**
     * A standing structure grows or shrinks from the slider, the window says what that would do
     * before anything happens, and the rebuild takes down only what is its own. A cube of three becomes
     * one of five round the same controller. With a stone left where the new interior goes the plan
     * counts it and Rebuild is refused, and nothing has moved; with it gone the old side and back
     * walls come back to the player, the new walls go up out of the inventory, and the bigger box
     * stands. Every press is the window's own button.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = CONTROLLER;
        // Outside the old box (its back wall is z = 3) and inside the new one's interior.
        BlockPos stone = CORNER.offset(1, 2, 3);
        BlockPos oldWall = CORNER.offset(0, 1, 1);
        BlockPos newWall = CORNER.offset(-1, 3, 1);
        BlockPos newBack = CORNER.offset(1, 3, 4);
        int down = DOWN;
        int laid = LAID;
        int given = 128;
        helper.startSequence()
                .thenExecute(() -> {
                    // The arena's floor is where the bigger box's bottom course goes: dug out
                    // first, as a player has to (a build never breaks what is not its own).
                    clearRoom(helper);
                    buildBox(helper, SIZE, pos -> true);
                    helper.setBlock(stone, Blocks.STONE);
                    player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                    player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), given));
                })
                .thenExecuteAfter(5, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the small box stands");
                    helper.assertTrue(!machine.rebuildWanted(), "and its sliders read its own size");
                    resizeTo(machine, LARGER);
                    helper.assertTrue(machine.rebuildWanted(), "a bigger size on the sliders is a rebuild waiting");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 1, "the plan counts the stone inside the new box");
                    helper.assertValueEqual(machine.planDown(), down, "and what would come down");
                    helper.assertValueEqual(machine.planUp(), laid, "and what would go up");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(!machine.isBuilding(), "Rebuild is refused while something is in the way");
                    helper.assertTrue(machine.isFormed(), "and nothing has come down");
                    helper.assertBlockPresent(ModBlocks.MACHINE_CASING.get(), oldWall);
                    helper.setBlock(stone, Blocks.AIR);
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD_PLAN);
                    helper.assertValueEqual(machine.planBlocked(), 0, "cleared, nothing is in the way");
                    press(helper, player, controller, MultiblockControllerMenu.BUTTON_REBUILD);
                    helper.assertTrue(machine.isBuilding(), "and Rebuild starts it");
                    helper.assertValueEqual(machine.buildLeft(), down + laid, "so many to take down and lay");
                })
                .thenExecuteAfter(40, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(!machine.isBuilding(), "the rebuild is through");
                    helper.assertBlockPresent(Blocks.AIR, oldWall);
                    helper.assertBlockPresent(ModBlocks.MACHINE_CASING.get(), newWall);
                    helper.assertBlockPresent(ModBlocks.MACHINE_CASING.get(), newBack);
                    helper.assertValueEqual(player.getInventory().countItem(ModItems.MACHINE_CASING.get()), given - laid + down,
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
        BlockPos controller = CONTROLLER;
        // A loose casing within reach: placed and taken away, it makes the controller look again
        // without unforming anything.
        BlockPos loose = CORNER.offset(-1, 1, 0);
        helper.startSequence()
                .thenExecute(() -> buildBox(helper, SIZE, pos -> true))
                .thenExecuteAfter(5, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the box stands");
                    AbstractContainerMenu window = open(helper, player, controller);
                    for (Extent extent : machine.sliders()) {
                        press(window, player, MultiblockControllerMenu.previewButton(extent, machine.sizeStep(extent)));
                        helper.assertValueEqual(machine.previewSize(extent), LARGER, "a step up from three: " + extent);
                    }
                    window.removed(player);
                    helper.setBlock(loose, ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(5, () -> helper.setBlock(loose, Blocks.AIR))
                .thenExecuteAfter(10, () -> {
                    StratumTankBlockEntity machine = tank(helper, controller);
                    helper.assertTrue(machine.isFormed(), "the box still stands");
                    if (!(open(helper, player, controller) instanceof MultiblockControllerMenu<?> window)) {
                        throw new GameTestAssertException("the controller's window is not a controller's");
                    }
                    for (Extent extent : machine.sliders()) {
                        helper.assertValueEqual(window.previewSize(extent), LARGER, "what a fresh window reads back: " + extent);
                    }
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

    /** A saved box no config allows is none: a floor from one edge of the world to the other would be walked at the next press. */
    @GameTest(template = ARENA)
    public static void aSavedBoxLargerThanAnyIsForgotten(GameTestHelper helper) {
        helper.setBlock(CORNER, ModBlocks.STRATUM_TANK.get());
        StratumTankBlockEntity machine = tank(helper, CORNER);
        BlockPos at = helper.absolutePos(CORNER);
        for (int reach : new int[]{4, 100}) {
            CompoundTag saved = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            saved.putLongArray("HalfDown", new long[]{at.offset(-reach, 0, -reach).asLong(), at.offset(reach, 8, reach).asLong()});
            machine.loadWithComponents(saved, helper.getLevel().registryAccess());
            CompoundTag kept = machine.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertValueEqual(kept.contains("HalfDown"), reach == 4, "a half-down box of " + (2 * reach + 1) + " blocks is kept");
        }
        helper.succeed();
    }

}
