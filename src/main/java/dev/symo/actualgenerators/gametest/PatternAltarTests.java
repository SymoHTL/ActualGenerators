package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A pattern pushed into a setup: one crafting place made of many blocks, a core and what stands
 * round it ({@code logistics/WholePush}). An example is Draconic Evolution's fusion crafting: one
 * network, 18 pads on the injectors at priority -1 with Keep 1, and the fusion crafter at priority
 * 0 with Keep 1. It has to work for every such setup and not for that one alone, so nobody says
 * here what the blocks are. How much a block gets is its pad's Keep, and when the next craft goes
 * in is the pusher's to say. The same with other mods' own blocks, none of which our code names,
 * are {@link DraconicEvolutionTests} and {@link EmpowererTests} in the compat run.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PatternAltarTests {
    private static final String ARENA = "arena";
    private static final int CHANNEL = 0;
    private static final BlockPos PUSHER = new BlockPos(1, 2, 1);
    private static final BlockPos DOOR = PUSHER.south();
    private static final BlockPos INJECTOR = new BlockPos(3, 4, 1);
    /** Farther from the door than every block of {@link #ROUND}: only its priority puts it first. */
    private static final BlockPos CORE = new BlockPos(8, 2, 7);
    private static final List<BlockPos> ROUND = List.of(new BlockPos(3, 2, 3), new BlockPos(5, 2, 3), new BlockPos(7, 2, 3),
            new BlockPos(3, 2, 5), new BlockPos(5, 2, 5), new BlockPos(7, 2, 5), new BlockPos(3, 2, 7), new BlockPos(5, 2, 7));
    /** A fusion pattern in small: what lies on the core comes first, and two others are wanted more than once. */
    private static final List<ItemStack> RECIPE = List.of(new ItemStack(Items.CHEST), new ItemStack(Items.FURNACE, 3),
            new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.IRON_BLOCK));

    /** AE2's blocking mode, of a provider that has {@link #RECIPE} in it. */
    private static final WholePush.Busy BLOCKING = new WholePush.Busy() {
        @Override
        public boolean holds(ItemStack stack) {
            return RECIPE.stream().anyMatch(part -> ItemStack.isSameItemSameComponents(part, stack));
        }

        @Override
        public boolean holds(FluidStack fluid) {
            return false;
        }
    };

    /** The same pusher with a pattern that has water in it. */
    private static final WholePush.Busy WATER_TOO = new WholePush.Busy() {
        @Override
        public boolean holds(ItemStack stack) {
            return BLOCKING.holds(stack);
        }

        @Override
        public boolean holds(FluidStack fluid) {
            return fluid.is(Fluids.WATER);
        }
    };

    private PatternAltarTests() {
    }

    /**
     * A fusion setup in small, with eight blocks round the core in the place of eighteen: Keep 1 on
     * every pad, the core at priority 0 and the others at -1. The pattern goes in one item a block,
     * its first item on the core. The same again finds no room and waits, and nothing of it moves.
     * Before, it was refused for good: no one of the nine blocks takes it whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternGoesOverTheBlocksOfAnAltarItsFirstItemOnTheCore(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the empty altar: " + blocks(helper));
        assertLaid(helper);
        helper.assertTrue(!push(door, RECIPE), "there is no room for the same again: " + blocks(helper));
        assertLaid(helper);
        clear(helper);
        helper.assertTrue(push(door, RECIPE), "the emptied altar takes the next: " + blocks(helper));
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * How much lies on a block is its pad's Keep and nothing else: where an altar needs one item a
     * block and no Keep 1 is set, a block gets several. Nine chests lie in one stack on the core
     * without a Keep, one on each of the nine blocks with Keep 1, and two and two with Keep 2; a
     * pattern of several items without a Keep lies in a stack each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void howMuchLiesOnABlockIsItsPadsKeep(GameTestHelper helper) {
        PadFace door = altar(helper, 0, 0);
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the altar: " + blocks(helper));
        helper.assertTrue(slotsAt(helper, CORE).getStackInSlot(0).is(Items.CHEST), "its first item on the core: " + blocks(helper));
        helper.assertValueEqual(stacks(helper), List.of(1, 1, 2, 3), "the stacks without a Keep: " + blocks(helper));
        List<ItemStack> chests = List.of(new ItemStack(Items.CHEST, 9));
        List<List<Integer>> wanted = List.of(List.of(9), List.of(1, 1, 1, 1, 1, 1, 1, 1, 1), List.of(1, 2, 2, 2, 2));
        for (int keep = 0; keep < wanted.size(); keep++) {
            clear(helper);
            for (BlockPos pos : all()) {
                LogicPadTests.face(helper, pos.south(), Direction.NORTH).link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, keep);
            }
            helper.assertTrue(push(door, chests), "nine chests go into the altar, Keep " + keep + ": " + blocks(helper));
            helper.assertValueEqual(stacks(helper), wanted.get(keep), "the stacks with Keep " + keep + ": " + blocks(helper));
            helper.assertValueEqual(slotsAt(helper, CORE).getStackInSlot(0).getCount(), wanted.get(keep).getLast(), "chests on the core, Keep " + keep);
        }
        clear(helper);
        for (BlockPos pos : all()) {
            PadFace pad = LogicPadTests.face(helper, pos.south(), Direction.NORTH);
            pad.link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, 0);
            pad.filterHandler().setStackInSlot(PadFace.filterSlot(CHANNEL, TransferKind.ITEM), StoreRigs.filter(
                    FilterContents.Entry.ofItem(new ItemStack(Items.CHEST)).withTerms(FilterTerms.NONE.withKeep(1))));
        }
        helper.assertTrue(push(door, chests), "nine chests go into the altar, an entry for chests with Keep 1 on every pad: " + blocks(helper));
        helper.assertValueEqual(stacks(helper), wanted.get(1), "the stacks with that entry: " + blocks(helper));
        helper.succeed();
    }

    /** The same of a fluid: four buckets go into one basin without a Keep, and a bucket into each of four with a Keep of one. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void howMuchRunsIntoABasinIsItsPadsKeep(GameTestHelper helper) {
        List<PadFace> pads = new ArrayList<>();
        List<ForeignInventories.Tanks> basins = new ArrayList<>();
        PadFace door = null;
        for (int keep : new int[] {0, 1_000}) {
            basins.clear();
            for (BlockPos pos : ROUND.subList(0, 4)) {
                basins.add(ForeignInventories.install(helper, pos, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY)));
                if (door == null) {
                    pads.add(padOn(helper, pos));
                }
            }
            door = door == null ? link(helper, pads, TransferKind.FLUID) : door;
            pads.forEach(pad -> pad.link(CHANNEL, TransferKind.FLUID).setKeep(PadAction.IN, keep));
            helper.assertTrue(pushFluids(door, List.of(new FluidStack(Fluids.WATER, 4_000))), "four buckets go in, Keep " + keep);
            helper.assertValueEqual(basins.stream().map(basin -> basin.amountOf(Fluids.WATER)).filter(amount -> amount > 0).toList(),
                    keep == 0 ? List.of(4_000) : List.of(1_000, 1_000, 1_000, 1_000), "what runs into the basins, Keep " + keep);
        }
        helper.succeed();
    }

    /**
     * When the next craft goes in is the pusher's to say and not the pads': for AE2 it is a setting
     * of AE2's own. A blocking one waits while an ingredient of its patterns lies on any block, the
     * core cleared or not; one that does not block gets rid of whatever there is room for.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theNextCraftIsHeldBackByThePusherAndNotByThePads(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        List<ItemStack> another = List.of(new ItemStack(Items.EMERALD), new ItemStack(Items.LAPIS_LAZULI));
        helper.assertTrue(push(door, RECIPE, BLOCKING), "a blocking pusher's pattern goes into the empty altar: " + blocks(helper));
        slotsAt(helper, CORE).with(0, ItemStack.EMPTY, 0);
        helper.assertTrue(!push(door, another, BLOCKING), "its next went in beside the ingredients of the last: " + blocks(helper));
        assertLaidRound(helper);
        helper.assertTrue(push(door, another), "one that does not block was held back: " + blocks(helper));
        helper.assertTrue(slotsAt(helper, CORE).getStackInSlot(0).is(Items.EMERALD), "the first item lies on the core: " + blocks(helper));
        helper.assertValueEqual(ROUND.stream().filter(pos -> slotsAt(helper, pos).getStackInSlot(0).is(Items.LAPIS_LAZULI)).count(), 1L,
                "blocks round it with the second: " + blocks(helper));
        helper.succeed();
    }

    /**
     * An altar with a basin on its channel, and a blocking pusher with a pattern of items and one with water in it: what is left of the
     * water in the basin keeps the pattern of items waiting, and nothing of it moves.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBlockingPusherSeesTheBasinOfAnAltarThatItsPatternDoesNotFill(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        BlockPos at = new BlockPos(1, 2, 7);
        ForeignInventories.Tanks basin = ForeignInventories.install(helper, at, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY));
        fluidsOnly(helper, door, at, CHANNEL);
        helper.assertTrue(pushFluids(door, List.of(new FluidStack(Fluids.WATER, 1_000))), "the rig: a bucket of water goes into the basin");
        helper.assertTrue(!push(door, RECIPE, WATER_TOO), "a pattern of items went in beside the water of the last one: " + blocks(helper));
        assertEmpty(helper);
        basin.drain(1_000, IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(push(door, RECIPE, WATER_TOO), "with the basin empty the pattern goes in: " + blocks(helper));
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * Water in a basin on another channel, and in a hatch of ours on the altar's own: neither is a block of the altar, and neither
     * holds its pattern of items back.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBlockingPusherIsNotHeldBackByWaterThatIsNotInTheAltar(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        BlockPos beside = new BlockPos(1, 2, 7);
        ForeignInventories.Tanks basin = ForeignInventories.install(helper, beside, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY));
        fluidsOnly(helper, door, beside, CHANNEL + 1);
        helper.assertValueEqual(basin.fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE), 1_000, "the rig: water in the basin");
        helper.assertTrue(push(door, RECIPE, WATER_TOO), "a basin on another channel held the altar's pattern back: " + blocks(helper));
        assertLaid(helper);
        clear(helper);
        basin.drain(1_000, IFluidHandler.FluidAction.EXECUTE);
        BlockPos at = new BlockPos(1, 4, 7);
        helper.setBlock(at, ModBlocks.FLUID_INPUT_HATCH.get());
        IFluidHandler hatch = fluidsOnly(helper, door, at, CHANNEL).targetFluids();
        helper.assertTrue(hatch != null && hatch.fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE) == 1_000,
                "the rig: a bucket of water in the hatch");
        helper.assertTrue(push(door, RECIPE, WATER_TOO), "a hatch of ours held the altar's pattern back: " + blocks(helper));
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * Two machines that could each hold some of all the pattern asks for, but not as much as it
     * asks: the pattern is too big for them, and half of it in each would be stuck there. It waits
     * with nothing moved, whatever their pads keep. So does one of a single item that is too much
     * for either and more than the pads keep for both.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternTooBigForAMachineIsNotSharedOverTwo(GameTestHelper helper) {
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : ROUND.subList(0, 2)) {
            ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(3, 4, true));
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        for (int keep : new int[] {4, 0}) {
            pads.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, keep));
            for (List<ItemStack> pattern : List.of(List.of(new ItemStack(Items.DIAMOND, 10), new ItemStack(Items.IRON_BLOCK)),
                    List.of(new ItemStack(Items.DIAMOND, 6), new ItemStack(Items.IRON_BLOCK)), List.of(new ItemStack(Items.DIAMOND, 16)))) {
                if (keep == 0 && pattern.getFirst().getCount() == 6) {
                    continue;
                }
                helper.assertTrue(!push(door, pattern), pattern + " waits, Keep " + keep + ": neither machine has room for all of it");
                for (BlockPos pos : ROUND.subList(0, 2)) {
                    helper.assertValueEqual(slotsAt(helper, pos).total(), 0L, "what went into the machine at " + pos + " of " + pattern);
                }
            }
        }
        helper.assertTrue(push(door, List.of(new ItemStack(Items.DIAMOND, 4), new ItemStack(Items.IRON_BLOCK, 4))), "one that fits goes");
        helper.succeed();
    }

    /**
     * Eight of one item for two machines that would each hold them all. No block says whether it is a
     * machine or a pedestal, so the pads do: all eight in one without a Keep or with a Keep of eight,
     * four in each with a Keep of four.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternOfOneItemIsSpreadWhereThePadsKeepLessThanItBrings(GameTestHelper helper) {
        List<BlockPos> two = ROUND.subList(0, 2);
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : two) {
            ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(3, 64, true));
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        for (int keep : new int[] {0, 8, 4}) {
            pads.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, keep));
            helper.assertTrue(push(door, List.of(new ItemStack(Items.DIAMOND, 8))), "eight diamonds go in, Keep " + keep);
            List<Long> lies = two.stream().map(pos -> slotsAt(helper, pos).total()).sorted().toList();
            helper.assertValueEqual(lies, keep == 4 ? List.of(4L, 4L) : List.of(0L, 8L), "how many lie in the two machines, Keep " + keep);
            for (BlockPos pos : two) {
                ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(3, 64, true));
            }
        }
        helper.succeed();
    }

    /**
     * Two machines that each take one item and so only a part of the pattern: on one channel they
     * look like the blocks of an altar and get a part each. With a channel each they are two
     * machines, whatever their priorities, and the pattern waits.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void machinesWithAChannelEachAreNeverOneAltar(GameTestHelper helper) {
        List<ItemStack> pattern = List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.IRON_BLOCK));
        List<BlockPos> two = ROUND.subList(0, 2);
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : two) {
            ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(1, 64, true));
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        PadFace apart = pads.getLast();
        apart.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        onAChannel(helper, door, apart, CHANNEL + 1);
        for (int priority = -1; priority <= 1; priority++) {
            apart.link(CHANNEL + 1, TransferKind.ITEM).setPriority(priority);
            helper.assertTrue(!push(door, pattern), "a pattern was shared over two machines with a channel each, the priorities 0 and " + priority);
            for (BlockPos pos : two) {
                helper.assertValueEqual(slotsAt(helper, pos).total(), 0L, "what went into the machine at " + pos);
            }
        }
        apart.link(CHANNEL + 1, TransferKind.ITEM).setRole(false, false);
        apart.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
        helper.assertTrue(push(door, pattern), "on one channel they take it together");
        for (BlockPos pos : two) {
            helper.assertValueEqual(slotsAt(helper, pos).total(), 1L, "what went into the block at " + pos);
        }
        helper.succeed();
    }

    /**
     * The core on a channel of its own and the blocks round it on another. What hangs on the second
     * could take the pattern without the core, and the craft would never start: the first item lies
     * on the core all the same.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aCoreOnAChannelOfItsOwnIsPartOfWhatStandsRoundIt(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        PadFace core = LogicPadTests.face(helper, CORE.south(), Direction.NORTH);
        core.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
        onAChannel(helper, door, core, CHANNEL + 1);
        core.link(CHANNEL + 1, TransferKind.ITEM).setPriority(0);
        core.link(CHANNEL + 1, TransferKind.ITEM).setKeep(PadAction.IN, 1);
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the core and what stands round it: " + blocks(helper));
        assertLaid(helper);
        helper.assertTrue(!push(door, RECIPE), "there is no room for the same again: " + blocks(helper));
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * A block alone on another channel, of a higher priority than anything there: a furnace that
     * has nothing to do with the altar. The altar has a core of its own, so the pattern goes there
     * and nothing of it into the furnace.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBlockAloneIsNotTheCoreOfAnAltarThatHasOne(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        ForeignInventories.DeepSlots furnace = beside(helper, door, new ForeignInventories.DeepSlots(1, 64, true));
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the altar: " + blocks(helper));
        helper.assertValueEqual(furnace.total(), 0L, "what went into the block that is not the altar's");
        assertLaid(helper);
        helper.succeed();
    }

    /**
     * Filters round the core: the block of iron may go to one pedestal alone. The core takes it as
     * well, and it has the fewest ways to go, but the core is the first item's.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theFirstItemLiesOnTheCoreWhateverTheOthersMayGoTo(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        BlockPos only = ROUND.getLast();
        for (BlockPos pos : ROUND.subList(0, ROUND.size() - 1)) {
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, FilterContents.EMPTY.add(
                    FilterContents.Entry.ofItem(new ItemStack(Items.IRON_BLOCK)).withBlacklist(true)));
            LogicPadTests.face(helper, pos.south(), Direction.NORTH).filterHandler()
                    .setStackInSlot(PadFace.filterSlot(CHANNEL, TransferKind.ITEM), filter);
        }
        helper.assertTrue(push(door, RECIPE), "the pattern goes into the altar: " + blocks(helper));
        assertLaid(helper);
        helper.assertTrue(slotsAt(helper, only).getStackInSlot(0).is(Items.IRON_BLOCK), "the iron on the one pedestal that lets it in: " + blocks(helper));
        helper.succeed();
    }

    /**
     * A block that holds something for good, a mould or a leftover, on another channel. One that
     * could never be a machine for the pattern keeps nobody waiting; one that could, emptied, does:
     * by its slots, by the two of one item it would hold, and by its slot and its tank.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void onlyABlockThatCouldTakeThePatternOnceEmptyIsWaitedFor(GameTestHelper helper) {
        PadFace door = altar(helper, 1, 0);
        List<ItemStack> twoOfOne = List.of(new ItemStack(Items.DIAMOND, 4));
        ItemStack mould = new ItemStack(Items.BOWL);

        beside(helper, door, new ForeignInventories.DeepSlots(1, 64, true).with(0, mould, 1));
        helper.assertTrue(push(door, RECIPE), "a block with one slot is no machine for four items: " + blocks(helper));
        assertLaid(helper);
        clear(helper);
        helper.assertTrue(!push(door, twoOfOne), "a slot for a stack could take four of one item");
        assertEmpty(helper);
        beside(helper, door, new ForeignInventories.DeepSlots(1, 1, true).with(0, mould, 1));
        helper.assertTrue(push(door, twoOfOne), "a slot for one item is a stand");
        helper.assertValueEqual(all().stream().mapToLong(pos -> slotsAt(helper, pos).total()).sum(), 4L, "diamonds in the altar: " + blocks(helper));
        clear(helper);
        beside(helper, door, new ForeignInventories.DeepSlots(4, 64, true).with(0, mould, 1));
        helper.assertTrue(!push(door, RECIPE), "four slots, one of them full, could take four items");
        assertEmpty(helper);
        helper.succeed();
    }

    /** The same for a pattern of an item and a fluid: a plant at work with a slot and a tank is waited for, a tank alone is not. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPlantAtWorkIsWaitedForByItsSlotAndItsTank(GameTestHelper helper) {
        ForeignInventories.DeepSlots stand = ForeignInventories.install(helper, ROUND.getFirst(), new ForeignInventories.DeepSlots(1, 64, true));
        ForeignInventories.Tanks basin = ForeignInventories.install(helper, CORE, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY));
        PadFace door = link(helper, List.of(padOn(helper, ROUND.getFirst()), padOn(helper, CORE)), TransferKind.ITEM, TransferKind.FLUID);
        // With no core among them the block beside them would be taken for it.
        LogicPadTests.face(helper, ROUND.getFirst().south(), Direction.NORTH).link(CHANNEL, TransferKind.ITEM).setPriority(1);
        List<ItemStack> item = List.of(new ItemStack(Items.IRON_BLOCK));
        List<FluidStack> fluid = List.of(new FluidStack(Fluids.WATER, 1_000));
        ForeignInventories.Vat plant = new ForeignInventories.Vat(1, new ForeignInventories.Tanks(8_000, new FluidStack(Fluids.LAVA, 500)), 0, null);
        beside(helper, door, plant);
        helper.assertTrue(!door.pushWhole(new PatternParts(item, fluid, List.of()), EnumSet.of(Direction.SOUTH), null), "the pattern waits for the plant");
        helper.assertTrue(stand.total() == 0 && basin.total() == 0, "and nothing lies on the stand or in the basin");
        beside(helper, door, new ForeignInventories.Tanks(8_000, new FluidStack(Fluids.LAVA, 500)));
        helper.assertTrue(door.pushWhole(new PatternParts(item, fluid, List.of()), EnumSet.of(Direction.SOUTH), null), "a tank alone takes no iron, so nobody waits for it");
        helper.assertTrue(stand.total() == 1 && basin.amountOf(Fluids.WATER) == 1_000, "the iron on the stand and the water in the basin");
        helper.succeed();
    }

    /**
     * A machine that takes the whole pattern hangs on the altar's channel or on another, and is
     * full: the pattern waits for it, though the altar's blocks stand empty, Keep or not. Emptied,
     * it gets the pattern whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBusyMachineMakesNoAltarOfItsNeighbours(GameTestHelper helper) {
        PadFace door = altar(helper, 0, 0);
        BlockPos machine = new BlockPos(1, 2, 7);
        ForeignInventories.DeepSlots slots = ForeignInventories.install(helper, machine, new ForeignInventories.DeepSlots(4, 64, true));
        PadFace pad = padOn(helper, machine);
        LogicPadTests.manager(helper).join(pad, door.networkId());
        for (int channel : new int[] {CHANNEL, CHANNEL + 1}) {
            pad.link(CHANNEL, TransferKind.ITEM).setRole(false, false);
            onAChannel(helper, door, pad, channel);
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                slots.with(slot, new ItemStack(Items.COBBLESTONE), 64);
            }
            for (int keep = 0; keep <= 1; keep++) {
                for (BlockPos pos : all()) {
                    LogicPadTests.face(helper, pos.south(), Direction.NORTH).link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, keep);
                }
                helper.assertTrue(!push(door, RECIPE), "the pattern waits for the machine that takes it whole, on channel "
                        + channel + ", Keep " + keep + ": " + blocks(helper));
                assertEmpty(helper);
            }
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                slots.with(slot, ItemStack.EMPTY, 0);
            }
            helper.assertTrue(push(door, RECIPE), "and goes once it is empty, on channel " + channel);
            helper.assertValueEqual(slots.total(), 7L, "whole into the machine");
            assertEmpty(helper);
        }
        helper.succeed();
    }

    /**
     * Two machines of ours, a tank each, are never one altar, Keep or not: a pattern of two fluids
     * waits. Neither are two hatches of a mod we know whose multiblock does not stand, or not yet.
     * Two tanks nobody knows, with the same Keep, take one fluid each.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void machinesOfOursAreNeverTheBlocksOfAnAltar(GameTestHelper helper) {
        List<FluidStack> twoFluids = List.of(new FluidStack(Fluids.WATER, 1_000), new FluidStack(Fluids.LAVA, 1_000));
        List<BlockPos> ours = List.of(new BlockPos(3, 2, 3), new BlockPos(5, 2, 3));
        List<BlockPos> theirs = List.of(new BlockPos(3, 2, 6), new BlockPos(5, 2, 6));
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : ours) {
            helper.setBlock(pos, ModBlocks.FLUID_INPUT_HATCH.get());
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.FLUID);
        pads.forEach(pad -> pad.link(CHANNEL, TransferKind.FLUID).setKeep(PadAction.IN, 4_000));
        helper.assertTrue(!pushFluids(door, twoFluids), "two hatches of ours are two machines");
        for (PadFace pad : pads) {
            helper.assertTrue(pad.targetFluids() != null && pad.targetFluids().getFluidInTank(0).isEmpty(), "and neither got anything");
            pad.link(CHANNEL, TransferKind.FLUID).setRole(false, false);
        }
        List<ForeignInventories.Vat> open = new ArrayList<>();
        for (BlockPos pos : theirs) {
            open.add(ForeignInventories.install(helper, pos,
                    new ForeignInventories.Vat(0, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY), 0, null).open()));
            PadFace pad = padOn(helper, pos);
            LogicPadTests.manager(helper).join(pad, door.networkId());
            pad.link(CHANNEL, TransferKind.FLUID).setRole(true, false);
        }
        helper.assertTrue(!pushFluids(door, twoFluids), "two hatches of a multiblock that does not stand take nothing");
        helper.assertTrue(open.stream().allMatch(vat -> vat.getFluidInTank(0).isEmpty()), "and neither of them got anything");
        List<ForeignInventories.Tanks> tanks = new ArrayList<>();
        for (BlockPos pos : theirs) {
            tanks.add(ForeignInventories.install(helper, pos, new ForeignInventories.Tanks(8_000, FluidStack.EMPTY)));
            LogicPadTests.face(helper, pos.south(), Direction.NORTH).link(CHANNEL, TransferKind.FLUID).setKeep(PadAction.IN, 4_000);
        }
        helper.assertTrue(pushFluids(door, twoFluids), "two tanks nobody knows take a fluid each");
        for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA)) {
            helper.assertValueEqual(tanks.stream().mapToInt(tank -> tank.amountOf(fluid)).max().orElse(0), 1_000, "whole: " + fluid);
        }
        helper.assertTrue(tanks.stream().allMatch(tank -> tank.total() == 1_000), "one in each");
        helper.succeed();
    }

    /**
     * Two altars on two channels, Keep 1 on every pad: the first pattern lies in one of them whole,
     * the second in the other, and a third finds no room in either. Emptied, an altar takes the next
     * while the other still works.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void twoAltarsOnTwoChannelsTakeAPatternEach(GameTestHelper helper) {
        List<List<BlockPos>> places = List.of(
                List.of(new BlockPos(3, 2, 7), new BlockPos(3, 2, 3), new BlockPos(2, 2, 5), new BlockPos(4, 2, 5), new BlockPos(3, 4, 5)),
                List.of(new BlockPos(7, 2, 7), new BlockPos(7, 2, 3), new BlockPos(6, 2, 5), new BlockPos(8, 2, 5), new BlockPos(7, 4, 5)));
        PadFace door = link(helper, List.of(), TransferKind.ITEM);
        for (List<BlockPos> place : places) {
            for (BlockPos pos : place) {
                ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(1, 64, true));
                PadFace pad = padOn(helper, pos);
                LogicPadTests.manager(helper).join(pad, door.networkId());
                onAChannel(helper, door, pad, CHANNEL + places.indexOf(place));
                pad.link(CHANNEL + places.indexOf(place), TransferKind.ITEM).setPriority(pos.equals(place.getFirst()) ? 0 : -1);
                pad.link(CHANNEL + places.indexOf(place), TransferKind.ITEM).setKeep(PadAction.IN, 1);
            }
        }
        List<ItemStack> recipe = List.of(new ItemStack(Items.CHEST), new ItemStack(Items.FURNACE, 3), new ItemStack(Items.DIAMOND));
        for (int pattern = 1; pattern <= 2; pattern++) {
            helper.assertTrue(push(door, recipe), "pattern " + pattern + " goes into an altar of its own");
            assertAltarsLaid(helper, places, pattern);
        }
        helper.assertTrue(!push(door, recipe), "a third waits while both are at work");
        assertAltarsLaid(helper, places, 2);
        slotsAt(helper, places.getLast().getFirst()).with(0, ItemStack.EMPTY, 0);
        helper.assertTrue(!push(door, recipe), "and while the last pattern lies round an empty core");
        places.getLast().forEach(pos -> slotsAt(helper, pos).with(0, ItemStack.EMPTY, 0));
        helper.assertTrue(push(door, recipe), "the emptied altar takes it while the other still works");
        assertAltarsLaid(helper, places, 2);
        helper.succeed();
    }

    /** So many of the altars hold the recipe, an item a block and the chest on the core, and the others nothing. */
    private static void assertAltarsLaid(GameTestHelper helper, List<List<BlockPos>> places, int laid) {
        int found = 0;
        for (List<BlockPos> place : places) {
            List<ItemStack> held = place.stream().map(pos -> slotsAt(helper, pos).getStackInSlot(0)).toList();
            if (held.stream().allMatch(ItemStack::isEmpty)) {
                continue;
            }
            found++;
            helper.assertTrue(held.getFirst().is(Items.CHEST) && held.stream().allMatch(stack -> stack.getCount() == 1)
                    && held.stream().filter(stack -> stack.is(Items.FURNACE)).count() == 3, "one pattern in one altar: " + held);
        }
        helper.assertValueEqual(found, laid, "altars that hold a pattern");
    }

    /** Two stacks of one item are a pattern of one item too: over blocks that keep a stack each it goes a stack a block. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPatternOfTwoStacksOfOneItemIsSpreadToo(GameTestHelper helper) {
        PadFace door = altar(helper, 64, 0);
        helper.assertTrue(push(door, List.of(new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64))),
                "two stacks of cobblestone go over blocks that keep a stack each: " + blocks(helper));
        helper.assertValueEqual(stacks(helper), List.of(64, 64), "the cobblestone on the blocks: " + blocks(helper));
        helper.succeed();
    }

    /**
     * A part that no one door of a machine takes whole is shared out over several of them: a
     * hundred and twenty cobblestone over the two hatches of one structure, sixty-four at most in
     * each, and a bucket and a half over its two tanks of a bucket. Two pads on ONE chest, Keep 1
     * on both, are still one store that is to hold one: two of an item wait there.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPartIsSharedOutOverTheDoorsOfOneMachine(GameTestHelper helper) {
        List<BlockPos> ports = List.of(new BlockPos(4, 2, 4), new BlockPos(6, 2, 4));
        List<ForeignInventories.Vat> vats = new ArrayList<>();
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : ports) {
            vats.add(ForeignInventories.install(helper, pos,
                    new ForeignInventories.Vat(1, new ForeignInventories.Tanks(1_000, FluidStack.EMPTY), 0, helper.absolutePos(ports.getFirst()))));
            pads.add(padOn(helper, pos));
        }
        BlockPos chest = new BlockPos(4, 2, 7);
        helper.setBlock(chest, Blocks.CHEST);
        List<PadFace> onTheChest = List.of(padOn(helper, chest), padOn(helper, chest, Direction.UP));
        List<PadFace> all = new ArrayList<>(pads);
        all.addAll(onTheChest);
        PadFace door = link(helper, all, TransferKind.ITEM, TransferKind.FLUID);
        onTheChest.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setRole(false, false));
        List<ItemStack> stone = List.of(new ItemStack(Items.COBBLESTONE, 120));
        List<FluidStack> water = List.of(new FluidStack(Fluids.WATER, 1_500));
        helper.assertTrue(door.pushWhole(new PatternParts(stone, water, List.of()), EnumSet.of(Direction.SOUTH), null), "the structure takes what one door of it does not");
        helper.assertValueEqual(vats.stream().mapToInt(vat -> vat.count(Items.COBBLESTONE)).sum(), 120, "cobblestone in the structure");
        helper.assertValueEqual(vats.stream().mapToInt(vat -> vat.inputs.amountOf(Fluids.WATER)).sum(), 1_500, "water in the structure");

        pads.forEach(pad -> pad.link(CHANNEL, TransferKind.ITEM).setRole(false, false));
        for (PadFace pad : onTheChest) {
            pad.link(CHANNEL, TransferKind.ITEM).setRole(true, false);
            pad.link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, 1);
        }
        helper.assertTrue(!push(door, List.of(new ItemStack(Items.DIAMOND, 2))), "two pads on one chest that is to hold one take one");
        helper.assertTrue(push(door, List.of(new ItemStack(Items.DIAMOND))), "and one goes");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /** The core and the eight blocks round it, a slot each that takes a full stack, the core one priority up. */
    private static PadFace altar(GameTestHelper helper, int keep, int core) {
        List<PadFace> pads = new ArrayList<>();
        for (BlockPos pos : all()) {
            ForeignInventories.install(helper, pos, new ForeignInventories.DeepSlots(1, 64, true));
            pads.add(padOn(helper, pos));
        }
        PadFace door = link(helper, pads, TransferKind.ITEM);
        for (PadFace pad : pads) {
            pad.link(CHANNEL, TransferKind.ITEM).setKeep(PadAction.IN, keep);
            pad.link(CHANNEL, TransferKind.ITEM).setPriority(pad == pads.getLast() ? core : core - 1);
        }
        return door;
    }

    /** This behind a pad on the next channel, above everything else in priority. */
    private static <S> S beside(GameTestHelper helper, PadFace door, S store) {
        BlockPos at = new BlockPos(1, 2, 7);
        ForeignInventories.install(helper, at, store);
        PadFace pad = padOn(helper, at);
        LogicPadTests.manager(helper).join(pad, door.networkId());
        for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
            onAChannel(helper, door, pad, CHANNEL + 1, kind);
            pad.link(CHANNEL + 1, kind).setPriority(5);
        }
        return store;
    }

    /** A pad on this block that takes fluids on a channel, and nothing else. */
    private static PadFace fluidsOnly(GameTestHelper helper, PadFace door, BlockPos block, int channel) {
        PadFace pad = padOn(helper, block);
        LogicPadTests.manager(helper).join(pad, door.networkId());
        onAChannel(helper, door, pad, channel, TransferKind.FLUID);
        return pad;
    }

    private static List<BlockPos> all() {
        List<BlockPos> all = new ArrayList<>(ROUND);
        all.add(CORE);
        return all;
    }

    private static PadFace padOn(GameTestHelper helper, BlockPos block) {
        return padOn(helper, block, Direction.SOUTH);
    }

    private static PadFace padOn(GameTestHelper helper, BlockPos block, Direction side) {
        LogicPadTests.pad(helper, block.relative(side), side.getOpposite());
        return LogicPadTests.face(helper, block.relative(side), side.getOpposite());
    }

    /** A barrel for the pattern provider, a door on it that pushes, and the receivers on its channel; an injector pays. */
    private static PadFace link(GameTestHelper helper, List<PadFace> receivers, TransferKind... kinds) {
        helper.setBlock(PUSHER, Blocks.BARREL);
        LogicPadTests.pad(helper, DOOR, Direction.NORTH);
        PadFace door = LogicPadTests.face(helper, DOOR, Direction.NORTH);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.join(door, null);
        receivers.forEach(receiver -> manager.join(receiver, network));
        manager.joinInjector(LogicPadTests.injectorAt(helper, INJECTOR), network);
        for (TransferKind kind : kinds) {
            receivers.forEach(receiver -> receiver.link(CHANNEL, kind).setRole(true, false));
            door.link(CHANNEL, kind).setRole(false, false);
            door.link(CHANNEL, kind).setPush(true);
        }
        return door;
    }

    /** Has the door push items on this channel too, and this pad receive them there. */
    private static void onAChannel(GameTestHelper helper, PadFace door, PadFace pad, int channel) {
        onAChannel(helper, door, pad, channel, TransferKind.ITEM);
    }

    private static void onAChannel(GameTestHelper helper, PadFace door, PadFace pad, int channel, TransferKind kind) {
        door.link(channel, kind).setRole(false, false);
        door.link(channel, kind).setPush(true);
        pad.link(channel, kind).setRole(true, false);
    }

    private static void clear(GameTestHelper helper) {
        all().forEach(pos -> slotsAt(helper, pos).with(0, ItemStack.EMPTY, 0));
    }

    private static boolean push(PadFace door, List<ItemStack> items) {
        return push(door, items, null);
    }

    private static boolean push(PadFace door, List<ItemStack> items, WholePush.@Nullable Busy busy) {
        return door.pushWhole(new PatternParts(items.stream().map(ItemStack::copy).toList(), List.of(), List.of()), EnumSet.of(Direction.SOUTH), busy);
    }

    private static boolean pushFluids(PadFace door, List<FluidStack> fluids) {
        return door.pushWhole(new PatternParts(List.of(), fluids.stream().map(FluidStack::copy).toList(), List.of()), EnumSet.of(Direction.SOUTH), null);
    }

    private static ForeignInventories.DeepSlots slotsAt(GameTestHelper helper, BlockPos pos) {
        return ForeignInventories.at(helper, pos, ForeignInventories.DeepSlots.class);
    }

    /** How many lie on every block that holds any, the core too, the fewest first. */
    private static List<Integer> stacks(GameTestHelper helper) {
        return all().stream().map(pos -> slotsAt(helper, pos).getStackInSlot(0).getCount()).filter(count -> count > 0).sorted().toList();
    }

    private static void assertLaid(GameTestHelper helper) {
        ItemStack core = slotsAt(helper, CORE).getStackInSlot(0);
        helper.assertTrue(core.is(Items.CHEST) && core.getCount() == 1, "the pattern's first item lies on the core: " + blocks(helper));
        assertLaidRound(helper);
    }

    private static void assertLaidRound(GameTestHelper helper) {
        for (ItemStack part : RECIPE.subList(1, RECIPE.size())) {
            int found = 0;
            for (BlockPos pos : ROUND) {
                ItemStack held = slotsAt(helper, pos).getStackInSlot(0);
                helper.assertTrue(held.getCount() <= 1, "one item a block: " + blocks(helper));
                found += held.is(part.getItem()) ? 1 : 0;
            }
            helper.assertValueEqual(found, part.getCount(), part + " round the core: " + blocks(helper));
        }
        Set<Item> strangers = new LinkedHashSet<>();
        for (BlockPos pos : ROUND) {
            ItemStack held = slotsAt(helper, pos).getStackInSlot(0);
            if (!held.isEmpty() && RECIPE.subList(1, RECIPE.size()).stream().noneMatch(part -> part.is(held.getItem()))) {
                strangers.add(held.getItem());
            }
        }
        helper.assertTrue(strangers.isEmpty(), "nothing of another pattern lies there: " + strangers);
    }

    private static void assertEmpty(GameTestHelper helper) {
        for (BlockPos pos : all()) {
            helper.assertValueEqual(slotsAt(helper, pos).total(), 0L, "nothing went into the block at " + pos + ": " + blocks(helper));
        }
    }

    /** What lies on the core, then round it, for a failure's message. */
    private static String blocks(GameTestHelper helper) {
        List<String> seen = new ArrayList<>();
        ROUND.forEach(pos -> seen.add(slotsAt(helper, pos).getStackInSlot(0).toString()));
        return slotsAt(helper, CORE).getStackInSlot(0) + " on the core, round it " + seen;
    }
}
