package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.HoleRigs.Place;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.Catching;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.ContainmentCellBlock;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.datagen.ModGameTestStructureProvider.EMPTY;

/** The Containment Cell: how it closes round a black hole, what it holds and lets through, what it says, and how it ends. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ContainmentCellTests {
    private static final Direction FRONT = Direction.NORTH;
    private static final HatchBlock POWER = ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE).get();
    private static final HatchBlock FOOD = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get();

    private ContainmentCellTests() {
    }

    /** A hole in the air over a floor, which a player with a cell in the hand looks at from six blocks away. */
    private static ServerPlayer catcher(GameTestHelper helper, Place place, String name) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, name);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 middle = place.middle().getCenter();
        player.moveTo(middle.x, middle.y - 1.6, middle.z - 7, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CONTAINMENT_CELL.get(), 2));
        return player;
    }

    private static InteractionResult use(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        return held.use(player.level(), player, InteractionHand.MAIN_HAND).getResult();
    }

    private static void floor(ServerLevel level, Place place) {
        BlockPos middle = place.middle();
        BlockPos.betweenClosed(middle.offset(-7, -3, -7), middle.offset(7, -3, 7)).forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), HoleRigs.QUIETLY));
    }

    /**
     * One item, a click that looks at the hole, two seconds: the cell stands round it with a front towards whoever used it, charged, with the same
     * three doors in each side of its base: power on the left, things on the right, and between them what says the size. What came in its way
     * lies in front of it, and the hole is as large as it was.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_closes")
    public static void aCellClosesRoundALooseHole(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_000);
        ServerLevel level = helper.getLevel();
        floor(level, place);
        ServerPlayer player = catcher(helper, place, "ag-cell-catcher");
        helper.assertValueEqual(use(player), InteractionResult.FAIL, "used where no hole is");
        helper.assertValueEqual(LogicPadTests.saidLast(player), List.of("message.actualgenerators.containment_cell.no_hole"), "said where no hole is");
        BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
        BlockPos chest = place.middle().offset(-2, 1, 0);
        double[] size = new double[1];
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(use(player).consumesAction(), "the click on the hole closes no cell: " + LogicPadTests.saidLast(player));
                    helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "cells left in the hand");
                    size[0] = hole.mass().size();
                })
                .thenExecuteAfter(1, () -> {
                    level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
                    ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 40));
                    helper.assertValueEqual(use(player), InteractionResult.FAIL, "a second cell on the same hole");
                    helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "cells left in the hand after that");
                })
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    helper.assertTrue(hole.isRemoved(), "the loose hole is still there");
                    String wrong = HoleRigs.whatIsWrongWith(level, place, FRONT);
                    helper.assertTrue(wrong == null, "the cell: " + wrong);
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne() && Math.abs(cell.mass().size() - size[0]) < 0.01, "it holds a hole of " + cell.mass().size() + ", and it was " + size[0]);
                    int hatches = 0;
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos says = CellShape.signal(place.middle(), side);
                        List<HatchBlock> doors = side == FRONT ? List.of(POWER, FOOD) : List.of(POWER, FOOD, ModBlocks.REDSTONE_HATCH.get());
                        List<BlockPos> places = List.of(says.relative(side.getClockWise()), says.relative(side.getCounterClockWise()), says);
                        for (int door = 0; door < doors.size(); door++) {
                            BlockState there = level.getBlockState(places.get(door));
                            String what = "in its " + side + " side, where its " + doors.get(door).getName().getString() + " is meant to be: ";
                            helper.assertTrue(there.is(doors.get(door)) && there.getValue(HatchBlock.FACING) == side, what + there);
                            helper.assertTrue(level.getBlockEntity(places.get(door)) instanceof HatchBlockEntity hatch && hatch.isBuiltIn()
                                    && (hatch.kind() != HatchKind.REDSTONE || hatch.mode() == HatchSignal.SIZE), what + "one that did not come with it, or does not say the size");
                            hatches++;
                        }
                    }
                    helper.assertValueEqual(hatches, 11, "hatches in its base beside the controller");
                    helper.assertValueEqual(HoleRigs.count(HoleRigs.lying(level, place, Items.DIAMOND)), 40, "diamonds of a chest in its way");
                    helper.assertValueEqual(HoleRigs.count(HoleRigs.lying(level, place, Items.CHEST)), 1, "chests in its way");
                    AABB box = new AABB(place.middle()).inflate(2);
                    helper.assertTrue(HoleRigs.lying(level, place, Items.DIAMOND).stream().noneMatch(item -> box.intersects(item.getBoundingBox())), "they lie in the cell");
                })
                .thenExecute(() -> place.clear(level))
                .thenSucceed();
    }

    /** A hole over four fifths is too large for it, and it says no more than that; neither hole nor item changes. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "cell_too_large")
    public static void aHoleThatIsTooLargeStaysLoose(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_100);
        ServerPlayer player = catcher(helper, place, "ag-cell-too-large");
        BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
        hole.mass().resize(80.5);
        helper.assertValueEqual(use(player), InteractionResult.FAIL, "used on a hole of 80.5 %");
        helper.assertValueEqual(LogicPadTests.saidLast(player), List.of("message.actualgenerators.containment_cell.too_large"), "said of it");
        helper.assertTrue(!hole.isBeingCaught() && player.getMainHandItem().getCount() == 2, "it is caught, or the item is gone");
        hole.mass().resize(80);
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    hole.mass().resize(80);
                    helper.assertTrue(use(player).consumesAction() && hole.isBeingCaught(), "a hole of 80 % is not caught: " + LogicPadTests.saidLast(player));
                    hole.discard();
                    place.clear(helper.getLevel());
                })
                .thenSucceed();
    }

    /** What would stay in its way, for whatever reason, is named with its place, before anything is touched. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "cell_in_the_way")
    public static void whatStaysInTheWayOfACellIsNamed(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_200);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = catcher(helper, place, "ag-cell-in-the-way");
        BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
        BlockPos there = place.middle().offset(2, 0, 1);
        level.setBlock(there, Blocks.BEDROCK.defaultBlockState(), HoleRigs.QUIETLY);
        helper.assertValueEqual(use(player), InteractionResult.FAIL, "used with bedrock in its way");
        helper.assertValueEqual(LogicPadTests.saidLast(player), List.of("message.actualgenerators.containment_cell.in_the_way"), "said of bedrock in its way");
        level.setBlock(there, Blocks.AIR.defaultBlockState(), HoleRigs.QUIETLY);
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    try (HoleRigs.Claim claim = new HoleRigs.Claim(there::equals)) {
                        level.setBlock(there, Blocks.STONE.defaultBlockState(), HoleRigs.QUIETLY);
                        helper.assertValueEqual(use(player), InteractionResult.FAIL, "used with a claimed block in its way");
                        helper.assertValueEqual(LogicPadTests.saidLast(player), List.of("message.actualgenerators.containment_cell.protected"), "said of a claimed block");
                        helper.assertTrue(claim.questions >= 1, "the rig: the claim was asked");
                    }
                    helper.assertTrue(!hole.isBeingCaught() && player.getMainHandItem().getCount() == 2, "it is caught, or the item is gone");
                    helper.assertTrue(level.getBlockState(CellShape.controller(place.middle(), FRONT)).isAir(), "something of the cell stands");
                    hole.discard();
                    place.clear(level);
                })
                .thenSucceed();
    }

    /**
     * Something may get into its way after it began, or break a part that stood already: it gives up, what stood of it is gone, and the item
     * is its user's again or lies there, with the name somebody gave it.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "cell_gives_up")
    public static void aCellThatCannotCloseIsGivenBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameTestSequence sequence = helper.startSequence();
        for (boolean broken : new boolean[] {false, true}) {
            String how = broken ? "a part of it was broken: " : "bedrock in its way: ";
            Place place = Place.at(helper, -81_000, broken ? -81_900 : -80_300);
            BlackHoleEntity[] hole = new BlackHoleEntity[1];
            sequence.thenExecute(() -> {
                        floor(level, place);
                        hole[0] = HoleRigs.close(helper, place, 30, FRONT, HoleRigs.named());
                    })
                    .thenExecuteAfter(15, () -> {
                        if (broken) {
                            BlockPos corner = place.middle().offset(-2, -2, -2);
                            helper.assertTrue(level.getBlockState(corner).is(ModBlocks.CONTAINMENT_PROJECTOR.get()), "the rig: no projector there yet");
                            level.removeBlock(corner, false);
                        } else {
                            level.setBlock(place.middle().offset(2, 2, 2), Blocks.BEDROCK.defaultBlockState(), HoleRigs.QUIETLY);
                        }
                    })
                    .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                        helper.assertTrue(!hole[0].isRemoved() && !hole[0].isBeingCaught(), how + "the hole is not loose");
                        List<ItemEntity> lying = HoleRigs.lying(level, place, ModItems.CONTAINMENT_CELL.get());
                        helper.assertValueEqual(HoleRigs.count(lying), 1, how + "cells that lie there");
                        helper.assertTrue(ItemStack.matches(lying.getFirst().getItem(), HoleRigs.named()), how + "the cell that lies there has lost its name");
                        for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-2, -2, -2), place.middle().offset(2, 2, 2))) {
                            helper.assertTrue(level.getBlockState(pos).isAir() || level.getBlockState(pos).is(Blocks.BEDROCK), how + "left of it: " + level.getBlockState(pos));
                        }
                        hole[0].discard();
                        place.clear(level);
                    });
        }
        sequence.thenSucceed();
    }

    /** One that was closing when the world stopped goes on with it. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_saved_half")
    public static void aHalfClosedCellGoesOnAfterAReload(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_400);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.close(helper, place, 50, FRONT);
        helper.startSequence()
                .thenExecuteAfter(Catching.TICKS / 2, () -> {
                    CompoundTag saved = new CompoundTag();
                    helper.assertTrue(hole.save(saved), "the rig: it is saved");
                    hole.discard();
                    level.addFreshEntity(EntityType.loadEntityRecursive(saved, level, entity -> entity));
                })
                .thenExecuteAfter(HoleRigs.CLOSED / 2, () -> {
                    String wrong = HoleRigs.whatIsWrongWith(level, place, FRONT);
                    helper.assertTrue(wrong == null, "the cell: " + wrong);
                    helper.assertTrue(HoleRigs.cell(level, place, FRONT).holdsOne(), "it holds nothing");
                })
                .thenExecute(() -> place.clear(level))
                .thenSucceed();
    }

    /**
     * With no cable at all it holds its hole for as long as what it comes with lasts, and a tick later it does not. The number of ticks is
     * the config's, and it is the most it holds as well.
     */
    @GameTest(template = EMPTY, timeoutTicks = 300, batch = "cell_charge")
    public static void aFreshCellHoldsForAsLongAsItsChargeLasts(GameTestHelper helper) {
        int ticks = 50;
        Place place = Place.at(helper, -81_000, -80_500);
        ServerLevel level = helper.getLevel();
        long cost = ServerConfig.CELL_ENERGY_PER_TICK.get();
        ServerConfig.CELL_TICKS_HELD.set(ticks);
        HoleRigs.close(helper, place, 30, FRONT);
        ContainmentCellBlockEntity[] cell = new ContainmentCellBlockEntity[1];
        long[] since = new long[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    cell[0] = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell[0].holdsOne(), "not closed yet");
                    since[0] = cell[0].energyStorage().stored() / cost;
                })
                .thenWaitUntil(() -> helper.assertTrue(!cell[0].holdsOne() || cell[0].energyStorage().stored() == cost, "more than a tick's worth is left"))
                .thenExecute(() -> {
                    helper.assertTrue(since[0] >= ticks - 2 && since[0] <= ticks, "ticks it is charged for when it closes: " + since[0]);
                    helper.assertTrue(cell[0].holdsOne() && !cell[0].isRemoved(), "it let go with a tick's worth left");
                    helper.assertValueEqual(cell[0].ticksLeft(), 1, "ticks its window says are left");
                })
                .thenExecuteAfter(1, () -> helper.assertTrue(cell[0].holdsOne() && cell[0].energyStorage().stored() == 0, "it let go in the last tick it could pay for"))
                .thenExecuteAfter(1, () -> {
                    helper.assertFalse(cell[0].holdsOne(), "it holds its hole for nothing");
                    ServerConfig.CELL_TICKS_HELD.set(ServerConfig.CELL_TICKS_HELD.getDefault());
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertTrue(BlackHoles.in(level).stream().anyMatch(hole -> hole.isLoose() && hole.middle().distanceTo(place.middle().getCenter()) < 0.1),
                            "no loose hole where it was");
                    place.clear(level);
                })
                .thenSucceed();
    }

    /**
     * Nothing ever takes back what it holds: every one of its 125 blocks, its hatches among them, asked on each of its sides and on none, and
     * again after a card of a machine that gives its energy away.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_no_way_out")
    public static void nothingTakesTheChargeOutOfACell(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_600);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED + 3, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne(), "the rig: it holds its hole");
                    assertNothingComesOut(helper, place, "as it came");
                    BlockPos vault = place.middle().offset(0, -2, -6);
                    level.setBlockAndUpdate(vault, ModBlocks.CORROSION_CELL.get().defaultBlockState());
                    MachineBlockEntity generator = (MachineBlockEntity) level.getBlockEntity(vault);
                    for (Direction side : Direction.values()) {
                        generator.sideConfig().set(TransferKind.ENERGY, RelativeSide.fromDirection(generator.facing(), side), IoMode.OUTPUT);
                    }
                    MachineConfigSnapshot.copyOf(generator).applyTo(cell);
                    assertNothingComesOut(helper, place, "after a card of a generator");
                    place.clear(level);
                })
                .thenSucceed();
    }

    private static void assertNothingComesOut(GameTestHelper helper, Place place, String when) {
        ServerLevel level = helper.getLevel();
        long held = HoleRigs.cell(level, place, FRONT).energyStorage().stored();
        int doors = 0;
        int ways = 0;
        for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-2, -2, -2), place.middle().offset(2, 2, 2))) {
            for (int side = -1; side < 6; side++) {
                IEnergyStorage door = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.immutable(), side < 0 ? null : Direction.from3DDataValue(side));
                if (door == null) {
                    continue;
                }
                doors++;
                ways += door.canReceive() ? 1 : 0;
                String where = level.getBlockState(pos).getBlock() + ", side " + side + ", " + when;
                helper.assertFalse(door.canExtract(), "says that it gives energy: " + where);
                helper.assertValueEqual(door.extractEnergy(Integer.MAX_VALUE, true), 0, "FE it would give: " + where);
                helper.assertValueEqual(door.extractEnergy(Integer.MAX_VALUE, false), 0, "FE it gave: " + where);
            }
        }
        helper.assertTrue(doors >= 8 && ways >= 8, "the rig: its four energy hatches on a side and on none, doors and ways in: " + doors + " and " + ways);
        helper.assertValueEqual(HoleRigs.cell(level, place, FRONT).energyStorage().stored(), held, "FE in it");
    }

    /**
     * The hatches it comes with are all it ever has. Every hatch of the mod, used while sneaking on every block of a cell, goes back into the hand
     * with a word that says why, and so does a plain click with one where no window would open. The cell stays as it came.
     */
    @GameTest(template = EMPTY, timeoutTicks = 300, batch = "cell_hatches")
    public static void noHatchGoesIntoACellOrTakesThePlaceOfOne(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_700);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-cell-builder");
        player.setGameMode(GameType.SURVIVAL);
        HoleRigs.close(helper, place, 30, FRONT);
        List<Block> hatches = new ArrayList<>(ModBlocks.allHatches().stream().<Block>map(hatch -> hatch.get()).toList());
        hatches.add(ModBlocks.REDSTONE_HATCH.get());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HoleRigs.cell(level, place, FRONT).holdsOne(), "not closed yet"))
                .thenExecute(() -> {
                    int clicks = 0;
                    for (BlockPos at : BlockPos.betweenClosed(place.middle().offset(-2, -2, -2), place.middle().offset(2, 2, 2))) {
                        BlockState there = level.getBlockState(at);
                        if (there.isAir()) {
                            continue;
                        }
                        for (Block hatch : hatches) {
                            for (boolean sneaking : new boolean[] {true, false}) {
                                int heard = LogicPadTests.heard(player).size();
                                ItemStack held = new ItemStack(hatch, 2);
                                InteractionResult went = HoleRigs.use(player, at.immutable(), held, sneaking);
                                String what = (sneaking ? "sneaking with a " : "a click with a ") + hatch.getName().getString() + " on " + there.getBlock().getName().getString();
                                boolean opens = !sneaking && there.getBlock() instanceof EntityBlock;
                                helper.assertValueEqual(went, opens ? InteractionResult.PASS : InteractionResult.FAIL, what);
                                if (!opens) {
                                    helper.assertTrue(LogicPadTests.heard(player).size() == heard + 1
                                            && LogicPadTests.saidLast(player).equals(List.of("message.actualgenerators.hatch.built_in")), "said of " + what + ": " + LogicPadTests.saidLast(player));
                                }
                                helper.assertTrue(held.getCount() == 2 && level.getBlockState(at) == there, what + " changed something");
                                clicks++;
                            }
                        }
                    }
                    helper.assertTrue(clicks > 90 * hatches.size() * 2, "the rig: clicks with a hatch on a cell, only " + clicks);
                    String wrong = HoleRigs.whatIsWrongWith(level, place, FRONT);
                    helper.assertTrue(wrong == null, "the cell after all that: " + wrong);
                })
                .thenExecuteAfter(3, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne() && cell.isFormed(), "a moment later it " + (cell.isFormed() ? "holds no hole" : "does not stand"));
                    for (Block hatch : hatches) {
                        helper.assertFalse(cell.letsIn(hatch), "a green frame round its blocks for whoever holds a " + hatch.getName().getString());
                    }
                    place.clear(level);
                })
                .thenSucceed();
    }

    /**
     * One side of it is enough: each of its four energy hatches alone carries all that holding a hole takes, tick after tick, and each of its four
     * item hatches feeds the hole.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "cell_each_hatch")
    public static void eachHatchOfACellAloneIsEnough(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -82_100);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        long cost = ServerConfig.CELL_ENERGY_PER_TICK.get();
        int dirt = 10;
        double[] size = new double[1];
        GameTestSequence sequence = helper.startSequence().thenIdle(HoleRigs.CLOSED);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            sequence.thenExecute(() -> {
                ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                cell.energyStorage().setEnergy(2 * cost);
                size[0] = cell.mass().size();
                IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, CellShape.food(place.middle(), side), side);
                helper.assertTrue(slots != null && ItemHandlerHelper.insertItem(slots, new ItemStack(Items.DIRT, dirt), false).isEmpty(), "the item hatch in its " + side + " side takes nothing");
            });
            for (int tick = 0; tick < 2 * dirt; tick++) {
                sequence.thenExecuteAfter(1, () -> {
                    IEnergyStorage door = level.getCapability(Capabilities.EnergyStorage.BLOCK, CellShape.power(place.middle(), side), side);
                    helper.assertTrue(door != null, "no energy hatch in its " + side + " side");
                    helper.assertValueEqual((long) door.receiveEnergy((int) cost, false), cost, "FE the energy hatch in its " + side + " side takes in a tick");
                });
            }
            sequence.thenExecute(() -> {
                ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                helper.assertTrue(cell.holdsOne() && cell.energyStorage().stored() >= 2 * cost, "held by the energy hatch in its " + side + " side alone, it has "
                        + cell.energyStorage().stored() + " FE left of " + 2 * cost);
                double grown = cell.mass().size() - size[0];
                helper.assertTrue(Math.abs(grown - dirt * 0.02) < 0.002, dirt + " dirt in the item hatch in its " + side + " side made its hole larger by " + grown);
            });
        }
        sequence.thenExecute(() -> place.clear(level)).thenSucceed();
    }

    /** Any block of it gone, the hole is loose, as large as it was, and eats on from three blocks out; nothing of the cell is left and nothing drops. */
    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "cell_broken")
    public static void anyBlockOfACellGoneLetsTheHoleLoose(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_800);
        ServerLevel level = helper.getLevel();
        BlockPos middle = place.middle();
        Map<String, BlockPos> parts = new LinkedHashMap<>();
        parts.put("an energy hatch", CellShape.power(middle, FRONT));
        parts.put("an item hatch", CellShape.food(middle, Direction.WEST));
        parts.put("the floor", middle.below(2));
        parts.put("a projector", middle.offset(2, 2, 2));
        parts.put("the field", middle.offset(0, 1, 2));
        parts.put("a redstone hatch", CellShape.signal(middle, Direction.EAST));
        parts.put("the controller", CellShape.controller(middle, FRONT));
        parts.put("an item hatch, which an energy hatch is in the place of", CellShape.food(middle, Direction.SOUTH));
        GameTestSequence sequence = helper.startSequence();
        parts.forEach((what, at) -> sequence
                .thenExecute(() -> HoleRigs.close(helper, place, 42, FRONT))
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    helper.assertTrue(HoleRigs.cell(level, place, FRONT).holdsOne(), "the rig: a cell before it loses " + what);
                    if (what.contains("in the place of")) {
                        level.setBlockAndUpdate(at, POWER.defaultBlockState());
                    } else {
                        level.destroyBlock(at, true);
                    }
                })
                .thenExecuteAfter(4, () -> {
                    Hole loose = BlackHoles.nearest(level, middle.getCenter(), 1);
                    helper.assertTrue(loose instanceof BlackHoleEntity, "without " + what + " the hole is " + loose);
                    BlackHoleEntity hole = (BlackHoleEntity) loose;
                    helper.assertTrue(Math.abs(hole.mass().size() - 42) < 0.02, "without " + what + " it is " + hole.mass().size() + " large");
                    helper.assertValueEqual(hole.reach(), 3, "blocks it eats from its middle, without " + what);
                    helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, place.around(8)).isEmpty(), "something lies there without " + what);
                    for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -3, -3), middle.offset(3, 3, 3))) {
                        helper.assertTrue(level.getBlockState(pos).isAir(), "left without " + what + ": " + level.getBlockState(pos));
                    }
                    hole.discard();
                }));
        sequence.thenExecute(() -> place.clear(level)).thenSucceed();
    }

    /** A building with a cell in it, turned or mirrored by whatever copies buildings, has a cell that holds. */
    @GameTest(template = EMPTY, timeoutTicks = 1000, batch = "cell_copied")
    public static void aCopyOfACellHoldsHoweverItIsTurned(GameTestHelper helper) {
        Place model = Place.at(helper, -81_000, -82_000);
        Place copy = Place.at(helper, -81_000, -82_100);
        ServerLevel level = helper.getLevel();
        StructureTemplate building = new StructureTemplate();
        HoleRigs.close(helper, model, 42, FRONT);
        GameTestSequence sequence = helper.startSequence().thenExecuteAfter(HoleRigs.CLOSED, () -> {
            helper.assertTrue(HoleRigs.cell(level, model, FRONT).holdsOne(), "the rig: a cell to copy");
            building.fillFromWorld(level, CellShape.min(model.middle()), new BlockPos(CellShape.SIZE, CellShape.SIZE, CellShape.SIZE), false, null);
            model.clear(level);
        });
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                String how = mirror + " " + rotation;
                Direction front = rotation.rotate(mirror.mirror(FRONT));
                sequence.thenExecute(() -> {
                    BlockPos corner = building.getZeroPositionWithTransform(CellShape.min(copy.middle()), mirror, rotation);
                    building.placeInWorld(level, corner, corner, new StructurePlaceSettings().setMirror(mirror).setRotation(rotation), RandomSource.create(1), Block.UPDATE_CLIENTS);
                }).thenExecuteAfter(25, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, copy, front);
                    helper.assertTrue(cell.isFormed() && cell.holdsOne(), how + ": the copy stands " + cell.isFormed() + " and has a hole " + cell.holdsOne());
                    helper.assertTrue(Math.abs(cell.mass().size() - 42) < 0.1, how + ": its hole is " + cell.mass().size() + " large");
                    BlockPos min = CellShape.min(copy.middle());
                    BlockPos.betweenClosed(min, min.offset(CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1)).forEach(pos -> {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), HoleRigs.QUIETLY);
                    });
                }).thenIdle(2);
            }
        }
        sequence.thenExecute(() -> copy.clear(level)).thenSucceed();
    }

    /** A card from a hatch that hears the signal, or says what a cell has no word for, leaves the hatches of a cell at the size of its hole. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "cell_card")
    public static void aCardDoesNotSilenceTheHatchesOfACell(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -82_200);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 50, FRONT);
        helper.startSequence().thenExecuteAfter(HoleRigs.CLOSED, () -> {
            BlockPos beside = place.middle().offset(6, 0, 0);
            level.setBlockAndUpdate(beside, ModBlocks.REDSTONE_HATCH.get().defaultBlockState());
            HatchBlockEntity model = (HatchBlockEntity) level.getBlockEntity(beside);
            HatchBlockEntity hatch = (HatchBlockEntity) level.getBlockEntity(CellShape.signal(place.middle(), Direction.EAST));
            helper.assertTrue(hatch.controller() instanceof ContainmentCellBlockEntity, "the rig: the hatch is a cell's");
            int refused = 0;
            for (HatchSignal signal : HatchSignal.values()) {
                hatch.setMode(HatchSignal.SIZE);
                model.setMode(signal);
                MachineConfigSnapshot.copyOf(model).applyTo(hatch);
                boolean has = ModBlocks.CONTAINMENT_CELL.get().says(signal);
                refused += has ? 0 : 1;
                helper.assertValueEqual(hatch.mode(), has ? signal : HatchSignal.SIZE, "what a hatch of the cell says under a card with " + signal);
            }
            helper.assertTrue(refused > 0, "the rig: signals a cell never gives, " + refused);
            place.clear(level);
        }).thenSucceed();
    }

    /**
     * The hole in it shrank away: the cell stands empty, and comes off as the one item it was, by a Wrench and by losing any block, with the
     * name it had and no word of a charge on it, and its hatches with it. One that holds a hole a Wrench leaves alone.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "cell_empty")
    public static void anEmptyCellIsOneItem(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -80_900);
        ServerLevel level = helper.getLevel();
        floor(level, place);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-cell-wrench");
        player.setGameMode(GameType.SURVIVAL);
        GameTestSequence sequence = helper.startSequence();
        for (boolean wrench : new boolean[]{true, false}) {
            String how = wrench ? "by a Wrench" : "by a pickaxe";
            sequence.thenExecute(() -> HoleRigs.close(helper, place, 30, FRONT, HoleRigs.named()))
                    .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                        ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                        ((ContainmentCellBlock) cell.getBlockState().getBlock()).takeDown(level, cell.getBlockPos(), cell.getBlockState(), player);
                        helper.assertTrue(cell.holdsOne() && !cell.isRemoved(), "a Wrench let the hole loose");
                        helper.assertValueEqual(LogicPadTests.saidLast(player), List.of("message.actualgenerators.containment_cell.not_empty"), "said of a Wrench on a full cell");
                        cell.mass().resize(5);
                    })
                    .thenExecuteAfter(4, () -> {
                        ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                        helper.assertTrue(!cell.holdsOne() && cell.isFormed(), "a hole of under 5 % is still there, or its cell is not");
                        helper.assertTrue(BlackHoles.nearest(level, place.middle().getCenter(), 2) == null, "a hole is on the list of those that are there");
                        helper.assertValueEqual(cell.halt(), Halt.NO_HOLE, "what an empty cell says");
                        player.getInventory().clearContent();
                        if (wrench) {
                            ((ContainmentCellBlock) cell.getBlockState().getBlock()).takeDown(level, cell.getBlockPos(), cell.getBlockState(), player);
                        } else {
                            player.gameMode.destroyBlock(CellShape.power(place.middle(), Direction.SOUTH));
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        List<ItemStack> got = new ArrayList<>(player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).toList());
                        level.getEntitiesOfClass(ItemEntity.class, place.around(8)).forEach(item -> got.add(item.getItem()));
                        helper.assertTrue(got.size() == 1 && ItemStack.matches(got.getFirst(), HoleRigs.named()), "taken down " + how + " it is " + got
                                + (got.isEmpty() ? "" : " with " + got.getFirst().getComponentsPatch()));
                        for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-2, -2, -2), place.middle().offset(2, 2, 2))) {
                            helper.assertTrue(level.getBlockState(pos).isAir(),
                                    "taken down " + how + " there is " + level.getBlockState(pos) + " at " + pos.subtract(place.middle()).toShortString());
                        }
                        level.getEntitiesOfClass(ItemEntity.class, place.around(8)).forEach(Entity::discard);
                    });
        }
        sequence.thenExecute(() -> place.clear(level)).thenSucceed();
    }

    /** Over nine tenths the field cracks: ten seconds of that and the hole is loose, but one that gets smaller in time stays. */
    @GameTest(template = EMPTY, timeoutTicks = 800, batch = "cell_cracks")
    public static void aHoleThatGrowsTooLargeBreaksOut(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_000);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 89, FRONT);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED + 50, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne() && cell.halt() != Halt.TOO_LARGE && cell.strainPermille() == 0, "at 89 % it says " + cell.halt());
                    cell.mass().resize(93);
                })
                .thenExecuteAfter(150, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertValueEqual(cell.halt(), Halt.TOO_LARGE, "what it says at 93 %");
                    cell.mass().resize(85);
                })
                .thenExecuteAfter(100, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne() && cell.strainPermille() == 0 && cell.halt() != Halt.TOO_LARGE, "smaller again it says " + cell.halt() + " and has " + cell.strainPermille());
                    cell.mass().resize(93);
                })
                .thenExecuteAfter(195, () -> helper.assertTrue(HoleRigs.cell(level, place, FRONT).holdsOne(), "it let go before its 200 ticks"))
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(BlackHoles.nearest(level, place.middle().getCenter(), 1) instanceof BlackHoleEntity, "over its 200 ticks it still holds");
                    place.clear(level);
                })
                .thenSucceed();
    }

    /**
     * It says how large its hole is as a comparator would: nothing for none, then one to fifteen. In the middle of all four sides of its base,
     * the controller's among them, and a wire is told only when the number is another one.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "cell_signal")
    public static void aCellSaysTheSizeOfItsHoleOnEverySide(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_100);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        int[][] table = {{30, 5}, {50, 8}, {80, 12}, {90, 13}, {100, 15}};
        List<BlockPos> hatches = Direction.Plane.HORIZONTAL.stream().map(side -> CellShape.signal(place.middle(), side)).toList();
        List<BlockPos> told = new ArrayList<>();
        Consumer<BlockEvent.NeighborNotifyEvent> wires = event -> {
            if (hatches.contains(event.getPos())) {
                told.add(event.getPos().immutable());
            }
        };
        GameTestSequence sequence = helper.startSequence().thenIdle(HoleRigs.CLOSED);
        for (int[] row : table) {
            sequence.thenExecute(() -> HoleRigs.cell(level, place, FRONT).mass().resize(row[0] + 0.001))
                    .thenExecuteAfter(3, () -> assertSignal(helper, hatches, row[1], row[0] + " %"));
        }
        sequence.thenExecute(() -> HoleRigs.cell(level, place, FRONT).mass().resize(60))
                .thenExecuteAfter(3, () -> {
                    told.clear();
                    NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class, wires);
                })
                .thenExecuteAfter(60, () -> {
                    helper.assertTrue(HoleRigs.cell(level, place, FRONT).mass().size() < 60, "the rig: it shrinks");
                    helper.assertValueEqual(told.size(), 0, "times a neighbor was told while the number stayed");
                    HoleRigs.cell(level, place, FRONT).mass().resize(70);
                })
                .thenExecuteAfter(3, () -> {
                    NeoForge.EVENT_BUS.unregister(wires);
                    helper.assertTrue(told.size() == 4 && told.containsAll(hatches), "told of another number: " + told.size() + " times");
                    HoleRigs.cell(level, place, FRONT).mass().resize(5);
                })
                .thenExecuteAfter(4, () -> {
                    assertSignal(helper, hatches, 0, "without a hole");
                    place.clear(level);
                })
                .thenSucceed();
    }

    private static void assertSignal(GameTestHelper helper, List<BlockPos> hatches, int meant, String when) {
        for (BlockPos pos : hatches) {
            BlockState hatch = helper.getLevel().getBlockState(pos);
            for (Direction side : Direction.values()) {
                helper.assertValueEqual(hatch.getSignal(helper.getLevel(), pos, side), meant, "the signal at " + when + ", " + side);
            }
        }
    }

    /** Nobody is anywhere near: as long as its chunk is there the hole shrinks and the cell pays for every tick. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_alone")
    public static void aCellNobodyIsNearToShrinksItsHoleAndUsesPower(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_200);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        double[] size = new double[1];
        long[] held = new long[2];
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    Vec3 middle = place.middle().getCenter();
                    helper.assertTrue(level.players().stream().noneMatch(player -> player.distanceToSqr(middle) < 1000 * 1000), "the rig: nobody is near");
                    size[0] = HoleRigs.cell(level, place, FRONT).mass().size();
                    held[0] = HoleRigs.cell(level, place, FRONT).energyStorage().stored();
                    held[1] = level.getGameTime();
                })
                .thenExecuteAfter(50, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    long ticks = level.getGameTime() - held[1];
                    helper.assertValueEqual(held[0] - cell.energyStorage().stored(), ticks * ServerConfig.CELL_ENERGY_PER_TICK.get(), "FE used in " + ticks + " ticks");
                    helper.assertTrue(Math.abs(size[0] - cell.mass().size() - ticks / 72_000.0) < 1.0e-6, "it shrank by " + (size[0] - cell.mass().size()));
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** What is thrown goes through the field both ways; whoever lives does not, nor what carries somebody. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_field")
    public static void theFieldLetsThingsThroughAndNobody(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_300);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        Vec3 middle = place.middle().getCenter();
        double[] size = new double[1];
        ItemEntity[] thrown = new ItemEntity[2];
        Entity[] shot = new Entity[1];
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    size[0] = HoleRigs.cell(level, place, FRONT).mass().size();
                    thrown[0] = new ItemEntity(level, middle.x + 4, middle.y, middle.z, new ItemStack(Items.COBBLESTONE, 10), -0.6, 0.15, 0);
                    thrown[1] = new ItemEntity(level, middle.x, middle.y, middle.z, new ItemStack(ModItems.EXOTIC_MATTER.get()), 0, 0.2, 1.3);
                    Arrow arrow = new Arrow(level, middle.x, middle.y, middle.z - 5, new ItemStack(Items.ARROW), null);
                    arrow.shoot(0, 0, 1, 2, 0);
                    shot[0] = arrow;
                    level.addFreshEntity(thrown[0]);
                    level.addFreshEntity(thrown[1]);
                    level.addFreshEntity(arrow);
                    for (EntityType<?> kind : List.of(EntityType.ZOMBIE, EntityType.BOAT, EntityType.CHICKEN)) {
                        Entity body = kind.create(level);
                        for (Vec3 from : List.of(new Vec3(5, 0, 0), new Vec3(-5, 0.5, 0), new Vec3(0, 5, 0), new Vec3(0.3, 0, 5))) {
                            body.setPos(middle.add(from));
                            body.move(MoverType.SELF, from.scale(-1));
                            AABB field = AABB.ofSize(middle, 4.99, 4.99, 4.99);
                            helper.assertFalse(field.intersects(body.getBoundingBox()), kind.getDescriptionId() + " went in from " + from);
                        }
                    }
                })
                .thenExecuteAfter(6, () -> helper.assertTrue(!thrown[1].isRemoved() && thrown[1].getZ() > middle.z + 2.6, "what flies out of it got to " + thrown[1].position().subtract(middle)))
                .thenExecuteAfter(25, () -> {
                    helper.assertTrue(thrown[0].isRemoved() && shot[0].isRemoved(), "thrown in and not eaten: " + (thrown[0].isRemoved() ? "the arrow, at " + shot[0].position().subtract(middle)
                            : "the stones, at " + thrown[0].position().subtract(middle)));
                    double grown = HoleRigs.cell(level, place, FRONT).mass().size() - size[0];
                    helper.assertTrue(Math.abs(grown - 11 * 0.02) < 0.01, "ten stones and an arrow made it larger by " + grown);
                    thrown[1].discard();
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** Wherever in a cell something comes to rest, in the field's own layer too, the hole gets it. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_eats")
    public static void whateverLiesInACellIsEaten(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_400);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        Vec3 floor = place.middle().getCenter().subtract(0, 1.5, 0);
        double[] size = new double[1];
        List<ItemEntity> lie = new ArrayList<>();
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    size[0] = HoleRigs.cell(level, place, FRONT).mass().size();
                    double[] across = {-2.37, -1.6, -0.8, 0, 0.8, 1.6, 2.37};
                    for (double x : across) {
                        for (double z : across) {
                            ItemEntity item = new ItemEntity(level, floor.x + x, floor.y, floor.z + z, new ItemStack(Items.COBBLESTONE), 0, 0, 0);
                            level.addFreshEntity(item);
                            lie.add(item);
                        }
                    }
                })
                .thenExecuteAfter(40, () -> {
                    for (ItemEntity item : lie) {
                        helper.assertTrue(item.isRemoved(), "a stone still lies in the cell after 40 ticks, " + item.position().subtract(floor) + " from the middle of its floor");
                    }
                    double grown = HoleRigs.cell(level, place, FRONT).mass().size() - size[0];
                    helper.assertTrue(Math.abs(grown - 49 * 0.02) < 0.01, "49 stones made it larger by " + grown);
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** A hatch that is never empty feeds the hole until the field breaks: nothing stops it on the way, and the window says so. Its own matter stays where it is. */
    @GameTest(template = EMPTY, timeoutTicks = 500, batch = "cell_fed")
    public static void aHatchFeedsAHoleUntilItBreaksOut(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -82_300);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 79.5, FRONT);
        BlockPos items = CellShape.food(place.middle(), Direction.NORTH);
        Runnable pipe = () -> {
            IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, items, Direction.NORTH);
            if (slots != null) {
                ItemHandlerHelper.insertItem(slots, new ItemStack(Items.DIRT, 64), false);
            }
        };
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, items, Direction.NORTH);
                    ItemHandlerHelper.insertItem(slots, new ItemStack(ModItems.EXOTIC_MATTER.get(), 3), false);
                })
                .thenExecuteFor(100, pipe)
                .thenExecute(() -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    double size = cell.mass().size();
                    helper.assertTrue(size > 81.3 && size < 81.6, "fed out of a hatch for 100 ticks it is " + size);
                    IItemHandler slots = level.getCapability(Capabilities.ItemHandler.BLOCK, items, Direction.NORTH);
                    int matter = 0;
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        matter += slots.getStackInSlot(slot).is(ModItems.EXOTIC_MATTER.get()) ? slots.getStackInSlot(slot).getCount() : 0;
                    }
                    helper.assertValueEqual(matter, 3, "Exotic Matter left in the hatch");
                    cell.mass().resize(89.9);
                })
                .thenExecuteFor(150, pipe)
                .thenExecute(() -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.holdsOne() && cell.halt() == Halt.TOO_LARGE && cell.mass().size() > 92, "still fed it is " + cell.mass().size() + " and says " + cell.halt());
                })
                .thenExecuteFor(70, pipe)
                .thenExecute(() -> {
                    helper.assertTrue(BlackHoles.nearest(level, place.middle().getCenter(), 1) instanceof BlackHoleEntity, "fed on and on it is still held");
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** Where a pebble splits is nobody's to read: it is in the save of a hole and of a cell, and in nothing a client is ever told of them. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_told")
    public static void noClientIsToldWhereAPebbleSplits(GameTestHelper helper) {
        Place place = Place.at(helper, -81_000, -81_500);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.close(helper, place, 30, FRONT);
        double hidden = 4.321987;
        hole.mass().splitAt(hidden);
        CompoundTag saved = new CompoundTag();
        hole.save(saved);
        helper.assertTrue(saved.toString().contains("4.321987"), "the rig: it is in the save of a hole, " + saved);
        List<SynchedEntityData.DataValue<?>> told = hole.getEntityData().getNonDefaultValues();
        helper.assertTrue(told == null || told.stream().noneMatch(value -> value.value() instanceof Number number && Math.abs(number.doubleValue() - hidden) < 0.001),
                "a client is told of it with the hole: " + told);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    ContainmentCellBlockEntity cell = HoleRigs.cell(level, place, FRONT);
                    helper.assertTrue(cell.saveWithFullMetadata(level.registryAccess()).toString().contains("4.321987"), "the rig: it is in the save of a cell");
                    CompoundTag tag = cell.getUpdateTag(level.registryAccess());
                    helper.assertTrue(tag.toString().contains("Size") && !tag.toString().contains("4.321987") && !tag.toString().contains("Owner"), "a client is told " + tag);
                    place.clear(level);
                })
                .thenSucceed();
    }
}
