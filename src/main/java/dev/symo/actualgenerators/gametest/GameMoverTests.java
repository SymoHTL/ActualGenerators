package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.CountedItems;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.VanillaInventoryCodeHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The game's own movers at our doors: a hopper, a dropper and a crafter putting in, a hopper minecart taking out. They ask
 * slot by slot and put nothing where a slot shows another thing, so a door a pipe can use may still be shut to them.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GameMoverTests {
    private static final int AT_ONCE = 3;

    private GameMoverTests() {
    }

    /** At every side of every block of ours: what a pipe can put in or take out they can, and nothing is made or lost by it. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void theGamesOwnMoversReachWhatAPipeReaches(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Map<String, Integer> moved = new TreeMap<>();
        BlockPos at = BlocksOthersMoveTests.FROM;
        BlocksOthersMoveTests.forEachOfOurs(helper, (block, name) -> {
            for (Direction side : Direction.values()) {
                sides(helper, at, IoMode.INPUT);
                for (Mover mover : Mover.values()) {
                    ItemStack item = taken(door(helper, at, side));
                    if (!item.isEmpty()) {
                        put(helper, mover, at, side, item, name, wrong, moved);
                    }
                }
            }
            sides(helper, at, IoMode.OUTPUT);
            BlocksOthersMoveTests.fill(helper, at);
            takeOut(helper, at, name, wrong, moved);
        }, () -> {
            ActualGenerators.LOGGER.info("[movers] {}", moved);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[movers] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " movers of the game go wrong: " + wrong.stream().limit(12).toList());
            for (Mover mover : Mover.values()) {
                helper.assertTrue(moved.getOrDefault(mover.name(), 0) >= 40, "the rig: " + mover + " put something in at few sides: " + moved);
            }
            helper.assertTrue(moved.getOrDefault("a cart", 0) >= 12, "the rig: a cart took something out of few blocks: " + moved);
        });
    }

    /** At a Crate, and at a Depot with a Compression Add-on, where one slot stands for a metal in all its forms: each form goes in, and an ingot comes out. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void theGamesOwnMoversReachAStoreInEveryForm(GameTestHelper helper) {
        BlockPos crate = new BlockPos(2, 3, 2);
        StoreRigs.crate(helper, crate, new ItemStack(Items.IRON_INGOT), 500);
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(9, 4, 9), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 500);
        StoreRigs.crate(helper, depot.inside(1, 0, 0), new ItemStack(Items.DIRT), 500);
        StoreRigs.crate(helper, depot.inside(2, 0, 0), ItemStack.EMPTY, 0);
        depot.lay(HatchKind.ITEM);
        helper.startSequence().thenExecuteAfter(40, () -> {
            depot.depot();
            List<String> wrong = new ArrayList<>();
            Map<String, Integer> moved = new TreeMap<>();
            for (Item item : List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK, Items.DIRT, Items.GOLD_NUGGET, Items.GOLD_BLOCK)) {
                for (Mover mover : Mover.values()) {
                    if (item == Items.IRON_INGOT) {
                        put(helper, mover, crate, Direction.UP, new ItemStack(item), "Crate", wrong, moved);
                    }
                    put(helper, mover, depot.controllerPos(), Direction.NORTH, new ItemStack(item), "Depot", wrong, moved);
                    put(helper, mover, depot.crown(), Direction.UP, new ItemStack(item), "Depot's hatch", wrong, moved);
                }
            }
            takeOut(helper, crate, "Crate", wrong, moved);
            takeOut(helper, depot.controllerPos(), "Depot", wrong, moved);
            ActualGenerators.LOGGER.info("[movers] stores {}", moved);
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[movers] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " movers of the game go wrong at a store: " + wrong.stream().limit(12).toList());
            helper.assertTrue(moved.values().stream().mapToInt(Integer::intValue).sum() >= 40, "the rig: moved at a store: " + moved);
        }).thenSucceed();
    }

    private enum Mover {
        HOPPER, DROPPER, CRAFTER
    }

    /** Lets a mover push three of an item at a side, and compares what it is short of with what the door has more. */
    private static void put(GameTestHelper helper, Mover mover, BlockPos at, Direction side, ItemStack item, String name, List<String> wrong,
                            Map<String, Integer> moved) {
        if (mover == Mover.HOPPER && side == Direction.DOWN) {
            return;
        }
        BlockPos beside = at.relative(side);
        BlockState stood = helper.getBlockState(beside);
        Direction front = side.getOpposite();
        helper.setBlock(beside, switch (mover) {
            case HOPPER -> Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, front);
            case DROPPER -> Blocks.DROPPER.defaultBlockState().setValue(BlockStateProperties.FACING, front);
            case CRAFTER -> Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION,
                    FrontAndTop.fromFrontAndTop(front, front.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP));
        });
        IItemHandler door = door(helper, at, side);
        String what = mover + " at " + name + " " + side + " with " + item.getItem();
        if (door == null) {
            wrong.add(what + ": the door is gone with the mover beside it");
        } else {
            long before = CountedItems.in(door, item);
            boolean fits = ItemHandlerHelper.insertItem(door, item.copyWithCount(mover == Mover.CRAFTER ? AT_ONCE : 1), true).isEmpty();
            int left = push(helper, mover, beside, item);
            long came = CountedItems.in(door, item) - before;
            if (came != AT_ONCE - left) {
                wrong.add(what + ": " + (AT_ONCE - left) + " gone and " + came + " there");
            } else if (fits && came == 0) {
                wrong.add(what + ": a pipe gets it in and this does not");
            }
            moved.merge(mover.name(), came > 0 ? 1 : 0, Integer::sum);
        }
        helper.setBlock(beside, stood);
    }

    /** Three tries of one each, or the three at once a crafter hands over: what it has left. */
    private static int push(GameTestHelper helper, Mover mover, BlockPos beside, ItemStack item) {
        BlockPos pos = helper.absolutePos(beside);
        if (mover == Mover.CRAFTER) {
            CrafterBlockEntity crafter = helper.getBlockEntity(beside);
            return VanillaInventoryCodeHooks.insertCrafterOutput(helper.getLevel(), pos, crafter, item.copyWithCount(AT_ONCE)).getCount();
        }
        Container slots = helper.getBlockEntity(beside);
        slots.setItem(0, item.copyWithCount(AT_ONCE));
        for (int time = 0; time < AT_ONCE && !slots.getItem(0).isEmpty(); time++) {
            if (slots instanceof HopperBlockEntity hopper) {
                VanillaInventoryCodeHooks.insertHook(hopper);
            } else {
                VanillaInventoryCodeHooks.dropperInsertHook(helper.getLevel(), pos, (DispenserBlockEntity) slots, 0, slots.getItem(0));
            }
        }
        int left = slots.getItem(0).getCount();
        slots.clearContent();
        return left;
    }

    /** A hopper minecart under the block: it takes one of what the door gives, and the door has one less. */
    private static void takeOut(GameTestHelper helper, BlockPos at, String name, List<String> wrong, Map<String, Integer> moved) {
        IItemHandler door = door(helper, at, Direction.DOWN);
        if (door == null) {
            return;
        }
        ItemStack given = ItemStack.EMPTY;
        for (int slot = 0; slot < door.getSlots() && given.isEmpty(); slot++) {
            given = door.extractItem(slot, 1, true);
        }
        if (given.isEmpty()) {
            return;
        }
        long before = CountedItems.in(door, given);
        BlockPos pos = helper.absolutePos(at);
        MinecartHopper cart = new MinecartHopper(helper.getLevel(), pos.getX() + 0.5, pos.getY() - 1, pos.getZ() + 0.5);
        VanillaInventoryCodeHooks.extractHook(helper.getLevel(), cart);
        int got = cart.countItem(given.getItem());
        long gone = before - CountedItems.in(door, given);
        if (got != 1 || gone != 1) {
            wrong.add("a cart under " + name + " got " + got + " " + given.getItem() + " and " + gone + " are gone");
        }
        moved.merge("a cart", got, Integer::sum);
    }

    private static @Nullable IItemHandler door(GameTestHelper helper, BlockPos at, Direction side) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), side);
    }

    /** The first item there is that a pipe could put in, three of it if so many fit; none where the door is shut. */
    private static ItemStack taken(@Nullable IItemHandler door) {
        if (door != null) {
            for (int count : new int[] {AT_ONCE, 1}) {
                for (Item item : BuiltInRegistries.ITEM) {
                    ItemStack stack = new ItemStack(item, count);
                    if (item != Items.AIR && ItemHandlerHelper.insertItem(door, stack, true).isEmpty()) {
                        return stack.copyWithCount(1);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static void sides(GameTestHelper helper, BlockPos at, IoMode mode) {
        if (helper.getBlockEntity(at) instanceof MachineBlockEntity machine) {
            machine.sideConfig().setAll(TransferKind.ITEM, mode);
        }
    }
}
