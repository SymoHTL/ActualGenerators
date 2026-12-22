package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A pattern pushed into a pad whole ({@code logistics/WholePush}, Symo's pick of 2026-12-13 in
 * {@code design/pads-and-ae2-patterns.md}): every part to ONE machine the receivers reach, or
 * nothing at all. AE2 is not on this server, so the push is made as AE2's hook makes it
 * ({@code compat/ae2/PadCraftingMachine} calls {@link PadFace#pushWhole}); the gesture itself,
 * an AE2 crafting job through four Metallurgic Infusers, is {@code CompatTests.anAe2JobOfFour
 * AlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach} in the compat run.
 *
 * <p>The rig: a barrel stands for the pattern provider, with a door pad on its south face and
 * another on its top, and three furnaces each have a pad on the top (the input slot) and one on
 * the south face (the fuel slot). A pattern is raw iron and coal: the iron can go only through
 * a top pad, the coal through either.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternPushTests {
    private static final String ARENA = "arena";

    private static final BlockPos PUSHER = new BlockPos(1, 2, 1);
    private static final BlockPos SOUTH_DOOR = PUSHER.south();
    private static final BlockPos TOP_DOOR = PUSHER.above();
    private static final List<BlockPos> FURNACES = List.of(new BlockPos(4, 2, 2), new BlockPos(6, 2, 2), new BlockPos(8, 2, 2));
    private static final BlockPos FIRST_INJECTOR = new BlockPos(3, 4, 1);
    private static final BlockPos SECOND_INJECTOR = new BlockPos(5, 4, 1);
    private static final int CHANNEL = 0;
    private static final int INPUT = 0;
    private static final int FUEL = 1;
    /** The provider's sides with a door on them. */
    private static final Set<Direction> BOTH_DOORS = EnumSet.of(Direction.SOUTH, Direction.UP);
    /** AE2's blocking switch for this pattern: a furnace holding raw iron or coal is busy. */
    private static final WholePush.Busy BLOCKING = new WholePush.Busy() {
        @Override
        public boolean holds(ItemStack stack) {
            return stack.is(Items.RAW_IRON) || stack.is(Items.COAL);
        }

        @Override
        public boolean holds(FluidStack fluid) {
            return false;
        }
    };

    private PatternPushTests() {
    }

    /**
     * Symo's setup with three furnaces for his twenty machines: the south door on a network of
     * the top pads, the top door on a network of the fuel pads. With blocking on, three
     * patterns go to three furnaces, each with its iron AND its coal, and a fourth is refused
     * while all three are busy, with nothing moved.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void blockingSendsEachPatternWholeToAMachineOfItsOwnThroughTwoNetworks(GameTestHelper helper) {
        PadFace door = twoNetworks(helper);
        for (int pattern = 0; pattern < FURNACES.size(); pattern++) {
            helper.assertTrue(push(door, BLOCKING), "pattern " + (pattern + 1) + " goes whole to a furnace not yet busy: " + furnaces(helper));
        }
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertTrue(!push(door, BLOCKING), "a fourth pattern waits while every furnace is busy: " + furnaces(helper));
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertValueEqual(stockOf(helper, Items.RAW_IRON) + stockOf(helper, Items.COAL), 0,
                "nothing went back into the provider");
        helper.succeed();
    }

    /** The same rig with blocking off: every pattern goes whole to the nearest furnace, as AE2 does with a chest. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void withoutBlockingEveryPatternGoesWholeToTheNearestMachine(GameTestHelper helper) {
        PadFace door = twoNetworks(helper);
        for (int pattern = 0; pattern < 3; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        assertHolds(helper, FURNACES.get(0), 3, 3);
        assertHolds(helper, FURNACES.get(1), 0, 0);
        assertHolds(helper, FURNACES.get(2), 0, 0);
        helper.succeed();
    }

    /**
     * One door whose network reaches both pads of every furnace. The coal could go through either
     * pad, the iron only through the top one, and the top pad's block has ONE slot for both: the
     * coal goes through the fuel pad. With every fuel slot full of charcoal there is no room for
     * the pattern anywhere, though a simulated insert into the empty input slot says yes to the
     * iron and yes to the coal: it is refused and nothing moves.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoPartsThatWouldShareOneSlotAreNotBothPlannedIntoIt(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        helper.assertTrue(push(door, BLOCKING), "a pattern goes whole through one door: " + furnaces(helper));
        assertHolds(helper, FURNACES.get(0), 1, 1);
        for (BlockPos furnace : FURNACES) {
            container(helper, furnace).setItem(FUEL, new ItemStack(Items.CHARCOAL, 64));
        }
        helper.assertTrue(!push(door, null), "with every fuel slot full, no furnace takes the pattern whole: " + furnaces(helper));
        assertHolds(helper, FURNACES.get(0), 1, 0);
        assertHolds(helper, FURNACES.get(1), 0, 0);
        assertHolds(helper, FURNACES.get(2), 0, 0);
        helper.assertValueEqual(stockOf(helper, Items.RAW_IRON) + stockOf(helper, Items.COAL), 0,
                "nothing went back into the provider");
        helper.succeed();
    }

    /**
     * A part goes into one machine or nowhere: two raw iron, and every furnace with room for one
     * more. Before, a push handed one to each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPartIsNeverSplitOverMachines(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        for (BlockPos furnace : FURNACES) {
            container(helper, furnace).setItem(INPUT, new ItemStack(Items.RAW_IRON, 63));
        }
        helper.assertTrue(!door.pushWhole(List.of(new ItemStack(Items.RAW_IRON, 2)), List.of(), BOTH_DOORS, null),
                "two irons that fit one to a furnace are refused: " + furnaces(helper));
        for (BlockPos furnace : FURNACES) {
            helper.assertValueEqual(container(helper, furnace).getItem(INPUT).getCount(), 63, "nothing went into " + furnace);
        }
        helper.succeed();
    }

    /** Round robin on the door's channel: without blocking, three patterns go to three furnaces in turn. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRoundRobinDoorGoesOnFromTheMachineAfterTheLastOneServed(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(Distribution.ROUND_ROBIN);
        for (int pattern = 0; pattern < FURNACES.size(); pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        for (BlockPos furnace : FURNACES) {
            assertHolds(helper, furnace, 1, 1);
        }
        helper.assertTrue(push(door, null), "and the fourth comes round to a furnace that has one already: " + furnaces(helper));
        int doubled = 0;
        for (BlockPos furnace : FURNACES) {
            doubled += container(helper, furnace).getItem(INPUT).getCount() == 2 ? 1 : 0;
        }
        helper.assertValueEqual(doubled, 1, "one furnace has two patterns: " + furnaces(helper));
        helper.succeed();
    }

    /**
     * Priority comes before the spread (Symo's pick, 2026-12-20): with the far furnace's pads one
     * priority up, a round robin door sends every pattern there and never takes a turn below it.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRoundRobinDoorServesTheMachineOfTheHighestPriority(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(Distribution.ROUND_ROBIN);
        for (int pattern = 0; pattern < 3; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 3,
                "round robin: all three patterns are in the furnace of the higher priority: " + furnaces(helper));
        helper.assertValueEqual(countOf(container(helper, far).getItem(FUEL), Items.COAL), 3,
                "round robin: with their coal: " + furnaces(helper));
        helper.succeed();
    }

    /** The same with a random door: twelve rolls, none below the highest priority. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aRandomDoorServesTheMachineOfTheHighestPriority(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(Distribution.RANDOM);
        for (int pattern = 0; pattern < 12; pattern++) {
            helper.assertTrue(push(door, null), "pattern " + (pattern + 1) + " goes: " + furnaces(helper));
        }
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 12,
                "random: all twelve patterns are in the furnace of the higher priority: " + furnaces(helper));
        helper.succeed();
    }

    /** A machine of the highest priority that is busy lets the pattern go one priority down, and gets the next once it is free. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternGoesOnePriorityDownOnlyWhileEveryMachineAboveIsBusy(GameTestHelper helper) {
        PadFace door = oneNetwork(helper);
        BlockPos far = favourTheFarFurnace(helper);
        door.link(CHANNEL, TransferKind.ITEM).setDistribution(Distribution.ROUND_ROBIN);
        helper.assertTrue(push(door, BLOCKING), "the first pattern goes: " + furnaces(helper));
        assertHolds(helper, far, 1, 1);
        helper.assertTrue(push(door, BLOCKING), "the second goes while the furnace above is busy: " + furnaces(helper));
        helper.assertTrue(push(door, BLOCKING), "and the third: " + furnaces(helper));
        assertHolds(helper, far, 1, 1);
        assertHolds(helper, FURNACES.get(0), 1, 1);
        assertHolds(helper, FURNACES.get(1), 1, 1);
        helper.assertFalse(push(door, BLOCKING), "a fourth is refused while all three are busy: " + furnaces(helper));
        container(helper, far).clearContent();
        helper.assertTrue(push(door, BLOCKING), "the furnace of the higher priority is free again: " + furnaces(helper));
        helper.assertValueEqual(countOf(container(helper, far).getItem(INPUT), Items.RAW_IRON), 1,
                "blocking: the next pattern goes to the furnace of the higher priority the moment it is free: " + furnaces(helper));
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /** Both pads of the furnace farthest from the door one priority up; returns that furnace. */
    private static BlockPos favourTheFarFurnace(GameTestHelper helper) {
        BlockPos far = FURNACES.get(2);
        LogicPadTests.face(helper, far.above(), Direction.DOWN).link(CHANNEL, TransferKind.ITEM).setPriority(1);
        LogicPadTests.face(helper, far.south(), Direction.NORTH).link(CHANNEL, TransferKind.ITEM).setPriority(1);
        return far;
    }

    private static boolean push(PadFace door, WholePush.Busy busy) {
        return door.pushWhole(List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.COAL)), List.of(), BOTH_DOORS, busy);
    }

    /** The barrel and the three furnaces, a pad on each furnace's top and south face; returns the top pads, then the fuel pads. */
    private static List<List<PadFace>> theRig(GameTestHelper helper) {
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, SOUTH_DOOR, Direction.NORTH);
        LogicPadTests.pad(helper, TOP_DOOR, Direction.DOWN);
        List<PadFace> tops = new ArrayList<>();
        List<PadFace> fuels = new ArrayList<>();
        for (BlockPos furnace : FURNACES) {
            helper.setBlock(furnace, Blocks.FURNACE);
            LogicPadTests.pad(helper, furnace.above(), Direction.DOWN);
            LogicPadTests.pad(helper, furnace.south(), Direction.NORTH);
            tops.add(LogicPadTests.face(helper, furnace.above(), Direction.DOWN));
            fuels.add(LogicPadTests.face(helper, furnace.south(), Direction.NORTH));
        }
        return List.of(tops, fuels);
    }

    /** The south door on a network of the top pads, the top door on a network of the fuel pads: Symo's two pads a machine. */
    private static PadFace twoNetworks(GameTestHelper helper) {
        List<List<PadFace>> pads = theRig(helper);
        PadFace south = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        PadFace top = LogicPadTests.face(helper, TOP_DOOR, Direction.DOWN);
        network(helper, south, pads.get(0), FIRST_INJECTOR);
        network(helper, top, pads.get(1), SECOND_INJECTOR);
        return south;
    }

    /** The south door alone, on one network with both pads of every furnace. */
    private static PadFace oneNetwork(GameTestHelper helper) {
        List<List<PadFace>> pads = theRig(helper);
        PadFace south = LogicPadTests.face(helper, SOUTH_DOOR, Direction.NORTH);
        List<PadFace> all = new ArrayList<>(pads.get(0));
        all.addAll(pads.get(1));
        network(helper, south, all, FIRST_INJECTOR);
        return south;
    }

    /** A door pushing on the channel, its receivers taking in on it, and an injector paying for it. */
    private static void network(GameTestHelper helper, PadFace door, List<PadFace> receivers, BlockPos injector) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.join(door, null);
        for (PadFace receiver : receivers) {
            manager.join(receiver, network);
            receiver.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
        }
        manager.setChannelKind(network, CHANNEL, TransferKind.ITEM, true);
        manager.joinInjector(LogicPadTests.injectorAt(helper, injector), network);
        door.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        door.link(CHANNEL, TransferKind.ITEM).setPush(true);
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof Container container) {
            return container;
        }
        throw new GameTestAssertException("no container at " + pos);
    }

    private static void assertHolds(GameTestHelper helper, BlockPos pos, int iron, int coal) {
        Container furnace = container(helper, pos);
        helper.assertValueEqual(countOf(furnace.getItem(INPUT), Items.RAW_IRON), iron, "raw iron in the furnace at " + pos + ": " + furnaces(helper));
        helper.assertValueEqual(countOf(furnace.getItem(FUEL), Items.COAL), coal, "coal in the furnace at " + pos + ": " + furnaces(helper));
    }

    private static int countOf(ItemStack stack, Item item) {
        return stack.is(item) ? stack.getCount() : 0;
    }

    private static int stockOf(GameTestHelper helper, Item item) {
        Container barrel = container(helper, PUSHER);
        int found = 0;
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            found += countOf(barrel.getItem(slot), item);
        }
        return found;
    }

    /** Every furnace's input and fuel, for a failure's message. */
    private static String furnaces(GameTestHelper helper) {
        StringBuilder seen = new StringBuilder();
        for (BlockPos pos : FURNACES) {
            Container furnace = container(helper, pos);
            seen.append(' ').append(furnace.getItem(INPUT)).append(" + ").append(furnace.getItem(FUEL));
        }
        return seen.toString().trim();
    }
}
