package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.logistics.FilterContents.Entry;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.doorFor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.SystemStoreTests.filter;

/**
 * What a pad does with the Keep, the Amount and the slots an entry of its filter names: each thing on a
 * filter has an amount to keep of its own. What the list itself answers is {@link FilterTermsTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FilterMoveTests {
    private static final String PLATFORM = "platform";
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);
    private static final ItemStack DIRT = new ItemStack(Items.DIRT);

    private FilterMoveTests() {
    }

    /** The sender leaves each thing's own Keep behind, and the pad's of what no entry gives one. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aSenderLeavesWhatEachEntryKeeps(GameTestHelper helper) {
        DeepSlots from = behindAPad(helper, SOURCE, new DeepSlots(3, 1_000, false).with(0, IRON, 60).with(1, GOLD, 100).with(2, IRON, 40));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    items(helper, SOURCE_PAD).setKeep(PadAction.OUT, 10);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(FilterTerms.NONE.withKeep(45)), Entry.ofItem(GOLD));
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(from, IRON), 45, "iron left behind by an entry that keeps 45, beside a pad that keeps 10");
                    helper.assertValueEqual(held(from, GOLD), 10, "gold left behind by an entry without a Keep: the pad's 10");
                    helper.assertValueEqual(held(to, IRON) + held(to, GOLD), 145, "and the rest arrived");
                })
                .thenSucceed();
    }

    /** The receiver fills up to each thing's own Keep: a machine with 8 of one ingredient and 64 of the other. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aReceiverFillsUpToWhatEachEntryKeeps(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new DeepSlots(3, 1_000, false).with(0, IRON, 500).with(1, GOLD, 500).with(2, DIRT, 500));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(6, 1_000, false).with(5, IRON, 3));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    items(helper, NEAR_PAD).setKeep(PadAction.IN, 30);
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(FilterTerms.NONE.withKeep(8)),
                            Entry.ofItem(GOLD).withTerms(FilterTerms.NONE.withKeep(64)), Entry.ofItem(DIRT));
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(to, IRON), 8, "iron, its entry keeps 8 and 3 were there");
                    helper.assertValueEqual(held(to, GOLD), 64, "gold, its entry keeps 64");
                    helper.assertValueEqual(held(to, DIRT), 30, "dirt, its entry says nothing and the pad keeps 30");
                })
                .thenSucceed();
    }

    /** A send takes no more of a thing than its entry's Amount, over all its slots; an Amount on the receiver's filter says nothing. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aSendCarriesNoMoreOfAThingThanItsEntrysAmount(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new DeepSlots(3, 1_000, false).with(0, IRON, 2).with(1, GOLD, 30).with(2, IRON, 500));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        List<Integer> steps = new ArrayList<>();
        int[] before = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    items(helper, SOURCE_PAD).setDelay(10);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(FilterTerms.NONE.withAmount(5)), Entry.ofItem(GOLD));
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(FilterTerms.NONE.withAmount(1)),
                            Entry.ofItem(GOLD).withTerms(FilterTerms.NONE.withAmount(1)));
                })
                .thenExecuteFor(60, () -> {
                    int now = held(to, IRON);
                    if (now != before[0]) {
                        steps.add(now - before[0]);
                        before[0] = now;
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(steps.size() > 2 && steps.stream().allMatch(step -> step == 5), "iron came in sends of 5, its entry's Amount: " + steps);
                    helper.assertValueEqual(held(to, GOLD), 30, "gold, whose entry names none, went at the pad's own");
                })
                .thenSucceed();
    }

    /** Slots on the sender: out of those alone. Slots on the receiver: into those alone, a stack begun elsewhere left as it is. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aThingGoesOutOfAndIntoTheSlotsItsEntryNames(GameTestHelper helper) {
        DeepSlots from = behindAPad(helper, SOURCE, new DeepSlots(5, 1_000, false).with(0, IRON, 10).with(1, IRON, 10).with(2, IRON, 10)
                .with(3, IRON, 10).with(4, GOLD, 10));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(6, 1_000, false).with(0, IRON, 1));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("2-3")), Entry.ofItem(GOLD));
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("4")),
                            Entry.ofItem(GOLD).withTerms(slots("2")));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(counts(from), List.of(10, 0, 0, 10, 0), "what is left in the sender's slots, iron leaves the second and third");
                    helper.assertValueEqual(counts(to), List.of(1, 10, 0, 20, 0, 0), "what lies in the receiver's: iron in the fourth, gold in the second");
                })
                .thenSucceed();
    }

    /** Block with slots: the thing goes, but not there. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aBlockForSomeSlotsKeepsAThingOutOfThoseAlone(GameTestHelper helper) {
        DeepSlots from = behindAPad(helper, SOURCE, new DeepSlots(3, 1_000, false).with(0, IRON, 10).with(1, IRON, 10).with(2, DIRT, 10));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withTerms(slots("1")));
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withTerms(slots("1-3")));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(counts(from), List.of(10, 0, 0), "what is left: the iron in the blocked first slot");
                    helper.assertValueEqual(counts(to), List.of(10, 0, 0, 10), "what arrived: dirt in the first slot, iron in the fourth");
                })
                .thenSucceed();
    }

    /** What a pipe or a hopper pushes through a pad's door keeps to the receiver's slots and its Keep as well. */
    @GameTest(template = PLATFORM)
    public static void aPushKeepsToTheSlotsAndTheKeepOfAnEntry(GameTestHelper helper) {
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false).with(0, IRON, 1).with(1, GOLD, 1));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("2")));
        helper.assertValueEqual(door.pushItems(IRON.copyWithCount(64), true).getCount(), 64, "iron a push is told will not fit where gold lies in its one slot");
        filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("3").withKeep(20)));
        helper.assertValueEqual(door.pushItems(IRON.copyWithCount(64), true).getCount(), 45, "iron a push is told will not fit");
        helper.assertValueEqual(door.pushItems(IRON.copyWithCount(64), false).getCount(), 45, "iron that comes back");
        helper.assertValueEqual(counts(to), List.of(1, 1, 19, 0), "what lies in the block, 20 iron in all, the new ones in the third slot");
        helper.succeed();
    }

    /** An AE2 pattern lands in the slots the entries name, and not at all where they leave no room for a part of it. */
    @GameTest(template = PLATFORM)
    public static void aPatternLandsInTheSlotsItsEntriesName(GameTestHelper helper) {
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(5, 64, false));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("3")), Entry.ofItem(GOLD).withTerms(slots("5")));
        List<ItemStack> pattern = List.of(IRON.copyWithCount(40), GOLD.copyWithCount(2));
        helper.assertTrue(door.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.NORTH), null), "the pattern goes in");
        helper.assertValueEqual(counts(to), List.of(0, 0, 40, 0, 2), "the block's slots after one pattern");
        helper.assertTrue(!door.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.NORTH), null), "a second one has no room in the third slot, though others are empty");
        helper.assertValueEqual(counts(to), List.of(0, 0, 40, 0, 2), "and nothing of it went in");
        helper.succeed();
    }

    /**
     * What is pushed into a pad goes by the entries for Push, and by none of those for Out: an entry says
     * for itself whether it applies to Push, beside In and Out. A pipe's items, a fluid, a chemical
     * and a whole pattern, each its own way in.
     */
    @GameTest(template = PLATFORM)
    public static void aPushGoesByTheEntriesForPush(GameTestHelper helper) {
        behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withDirections(false, false, true));
        helper.assertTrue(door.pushItems(IRON, true).isEmpty(), "iron, allowed for Push, goes through the door");
        helper.assertValueEqual(door.pushItems(GOLD, true).getCount(), 1, "gold that comes back, with iron alone allowed for Push");
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withDirections(true, true, false));
        helper.assertTrue(door.pushItems(GOLD, true).isEmpty(), "gold goes through where the one entry counts for In and Out alone");
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withDirections(false, true, false));
        helper.assertTrue(door.pushItems(IRON, true).isEmpty(), "iron blocked for Out can still be pushed");
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withDirections(false, false, true).withTerms(slots("2")));
        helper.assertValueEqual(door.pushItems(IRON, true).getCount(), 1, "iron blocked for Push alone comes back, slots it was given earlier or not");

        List<ItemStack> pattern = List.of(IRON.copyWithCount(2), GOLD.copyWithCount(1));
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(GOLD).withBlacklist(true).withDirections(true, false, true));
        helper.assertTrue(!door.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.NORTH), null), "a pattern with gold in it, blocked for Push, is refused");
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(GOLD).withBlacklist(true).withDirections(true, true, false));
        helper.assertTrue(door.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.NORTH), null), "and goes in where gold is blocked for In and Out alone");
        helper.succeed();
    }

    /** The same for a fluid, and for the fluid of a pattern. */
    @GameTest(template = PLATFORM)
    public static void aPushedFluidGoesByTheEntriesForPush(GameTestHelper helper) {
        behindAPad(helper, NEAR, new Tanks(20_000, FluidStack.EMPTY, FluidStack.EMPTY));
        PadFace door = doorFor(helper, TransferKind.FLUID);
        FluidStack water = new FluidStack(Fluids.WATER, 100);
        Entry block = Entry.ofFluid(water).withBlacklist(true);
        filter(helper, SOURCE_PAD, TransferKind.FLUID, block.withDirections(true, true, false));
        helper.assertValueEqual(door.pushFluid(water, IFluidHandler.FluidAction.SIMULATE), 100, "water taken where it is blocked for In and Out alone");
        helper.assertTrue(door.pushWhole(new PatternParts(List.of(), List.of(water), List.of()), EnumSet.of(Direction.NORTH), null), "and as a pattern");
        filter(helper, SOURCE_PAD, TransferKind.FLUID, block.withDirections(false, false, true));
        helper.assertValueEqual(door.pushFluid(water, IFluidHandler.FluidAction.SIMULATE), 0, "water taken where it is blocked for Push");
        helper.assertTrue(!door.pushWhole(new PatternParts(List.of(), List.of(water), List.of()), EnumSet.of(Direction.NORTH), null), "nor as a pattern");
        helper.succeed();
    }

    /** And for a chemical. */
    @GameTest(template = PLATFORM)
    public static void aPushedChemicalGoesByTheEntriesForPush(GameTestHelper helper) {
        behindAPad(helper, NEAR, new Flasks(2, 20_000));
        PadFace door = doorFor(helper, TransferKind.CHEMICAL);
        Entry block = Entry.ofChemical(GAS).withBlacklist(true);
        filter(helper, SOURCE_PAD, TransferKind.CHEMICAL, block.withDirections(true, true, false));
        helper.assertValueEqual(door.pushChemical(GAS, 100, true), 100L, "gas taken where it is blocked for In and Out alone");
        filter(helper, SOURCE_PAD, TransferKind.CHEMICAL, block.withDirections(false, false, true));
        helper.assertValueEqual(door.pushChemical(GAS, 100, true), 0L, "gas taken where it is blocked for Push");
        helper.succeed();
    }

    /**
     * A Block for some slots where there are no slots blocks it all: at a pad's own door, and for a fluid or a chemical. An entry on
     * for Push alone did, and the very same one with In switched on as well let everything through.
     */
    @GameTest(template = PLATFORM)
    public static void aBlockForSomeSlotsBlocksWhereNobodyAsksForASlot(GameTestHelper helper) {
        List<String> through = new ArrayList<>();
        behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withDirections(true, false, true).withTerms(slots("1-2")));
        if (door.pushItems(IRON, true).isEmpty()) {
            through.add("iron at a door");
        }
        // One that names no thing is on every tab, slots and all.
        Entry vanilla = Entry.ofMod("minecraft").withBlacklist(true).withDirections(true, false, false).withTerms(slots("1-2"));
        behindAPad(helper, NEAR, new Tanks(20_000, FluidStack.EMPTY, FluidStack.EMPTY));
        doorFor(helper, TransferKind.FLUID);
        filter(helper, NEAR_PAD, TransferKind.FLUID, vanilla);
        if (door.pushFluid(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.SIMULATE) > 0) {
            through.add("water into a pad that blocks it");
        }
        behindAPad(helper, NEAR, new Flasks(2, 20_000));
        doorFor(helper, TransferKind.CHEMICAL);
        filter(helper, NEAR_PAD, TransferKind.CHEMICAL, Entry.ofMod(GAS.getNamespace()).withBlacklist(true).withDirections(true, false, false).withTerms(slots("1-2")));
        if (door.pushChemical(GAS, 100, true) > 0) {
            through.add("gas into a pad that blocks it");
        }
        helper.assertTrue(through.isEmpty(), "a Block that names slots lets through " + through);
        helper.succeed();
    }

    /** The other way round: what a pad takes out of its block by itself takes no notice of an entry for Push alone. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatAPadSendsByItselfIgnoresTheEntriesForPush(GameTestHelper helper) {
        DeepSlots from = behindAPad(helper, SOURCE, new DeepSlots(2, 1_000, false).with(0, IRON, 60).with(1, GOLD, 60));
        behindAPad(helper, NEAR, new DeepSlots(4, 1_000, false));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withBlacklist(true).withDirections(true, false, true),
                            Entry.ofItem(DIRT).withDirections(true, false, true));
                })
                .thenIdle(100)
                .thenExecute(() -> helper.assertValueEqual(held(from, IRON) + held(from, GOLD), 0,
                        "iron and gold still in the block, where iron is blocked and dirt alone allowed, both for In and Push"))
                .thenSucceed();
    }

    /** Keep and Amount of an entry hold for a fluid too, at both ends. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aFluidsEntryKeepsAndMeters(GameTestHelper helper) {
        Tanks from = behindAPad(helper, SOURCE, new Tanks(20_000, new FluidStack(Fluids.WATER, 10_000), new FluidStack(Fluids.LAVA, 10_000)));
        Tanks to = behindAPad(helper, NEAR, new Tanks(20_000, FluidStack.EMPTY, FluidStack.EMPTY));
        Entry water = Entry.ofFluid(new FluidStack(Fluids.WATER, 1));
        Entry lava = Entry.ofFluid(new FluidStack(Fluids.LAVA, 1));
        List<Integer> steps = new ArrayList<>();
        int[] before = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.FLUID);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setDelay(10);
                    filter(helper, SOURCE_PAD, TransferKind.FLUID, water.withTerms(FilterTerms.NONE.withAmount(70)), lava.withTerms(FilterTerms.NONE.withKeep(4_000)));
                    filter(helper, NEAR_PAD, TransferKind.FLUID, water.withTerms(FilterTerms.NONE.withKeep(210)), lava);
                })
                .thenExecuteFor(120, () -> {
                    int now = to.amountOf(Fluids.WATER);
                    if (now != before[0]) {
                        steps.add(now - before[0]);
                        before[0] = now;
                    }
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(steps, List.of(70, 70, 70), "water a send, its entry sends 70 and the receiver's keeps 210");
                    helper.assertValueEqual(from.amountOf(Fluids.LAVA), 4_000, "lava left behind by an entry that keeps 4.000");
                    helper.assertValueEqual(to.amountOf(Fluids.LAVA), 6_000, "and the rest of it arrived");
                })
                .thenSucceed();
    }

    /** And for a chemical. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aChemicalsEntryKeepsAndMeters(GameTestHelper helper) {
        Flasks from = behindAPad(helper, SOURCE, new Flasks(2, 20_000).with(0, GAS, 10_000).with(1, ACID, 10_000));
        Flasks to = behindAPad(helper, NEAR, new Flasks(2, 20_000));
        List<Long> steps = new ArrayList<>();
        long[] before = {0};
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.CHEMICAL);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setDelay(10);
                    filter(helper, SOURCE_PAD, TransferKind.CHEMICAL, Entry.ofChemical(GAS).withTerms(FilterTerms.NONE.withAmount(70)),
                            Entry.ofChemical(ACID).withTerms(FilterTerms.NONE.withKeep(4_000)));
                    filter(helper, NEAR_PAD, TransferKind.CHEMICAL, Entry.ofChemical(GAS).withTerms(FilterTerms.NONE.withKeep(210)),
                            Entry.ofChemical(ACID));
                })
                .thenExecuteFor(120, () -> {
                    long now = to.amountOf(GAS);
                    if (now != before[0]) {
                        steps.add(now - before[0]);
                        before[0] = now;
                    }
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(steps, List.of(70L, 70L, 70L), "gas a send, its entry sends 70 and the receiver's keeps 210");
                    helper.assertValueEqual(from.amountOf(ACID), 4_000L, "acid left behind by an entry that keeps 4.000");
                    helper.assertValueEqual(to.amountOf(ACID), 6_000L, "and the rest of it arrived");
                })
                .thenSucceed();
    }

    /** A whole system has no slots a player could count: an entry's slots say nothing there, its Keep still does. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aStorageSystemHasNoSlotsAnEntryCouldName(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new DeepSlots(1, 1_000, false).with(0, IRON, 500));
        StandInSystem system = new StandInSystem(100_000).with(IRON, 60);
        behindAPad(helper, NEAR, new StandInSystem.WayIn(system));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON).withTerms(slots("400").withKeep(200)));
                })
                .thenIdle(80)
                .thenExecute(() -> helper.assertValueEqual(system.holds(IRON), 200L, "iron in a system that had 60, its entry keeps 200 and names slot 400"))
                .thenSucceed();
    }

    /** The redstone tab's stock counts only the slots an entry names, and is full at the number of its sending side. */
    @GameTest(template = PLATFORM)
    public static void aStockReadingCountsTheSlotsAnEntryNames(GameTestHelper helper) {
        behindAPad(helper, NEAR, new DeepSlots(3, 1_000, false).with(0, IRON, 500).with(2, IRON, 1_000));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        PadChannel link = face(helper, NEAR_PAD).link(ITEMS, TransferKind.REDSTONE);
        link.setSignalSource(SignalSource.STOCK);
        link.setKeep(PadAction.IN, 3_000);
        link.setKeep(PadAction.OUT, 1_000);
        PadFace pad = face(helper, NEAR_PAD);
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, Entry.ofItem(IRON));
        helper.assertValueEqual(pad.readSignal(ITEMS), 15, "1.500 iron of 1.000");
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, Entry.ofItem(IRON).withTerms(slots("1-2")));
        helper.assertValueEqual(pad.readSignal(ITEMS), 8, "the 500 iron in the first two slots, of 1.000");
        helper.succeed();
    }

    /** A Keep in the billions holds a block to the item, by a pad's own number and by an entry's, and the redstone level is reckoned from it. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aKeepInTheBillionsHoldsABlockToTheItem(GameTestHelper helper) {
        int many = 1_999_999_000;
        DeepSlots from = behindAPad(helper, SOURCE, new DeepSlots(2, 2_100_000_000L, false).with(0, IRON, many + 70L).with(1, GOLD, 500));
        DeepSlots to = behindAPad(helper, NEAR, new DeepSlots(4, 2_100_000_000L, false).with(0, GOLD, many - 30L));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    items(helper, SOURCE_PAD).setKeep(PadAction.OUT, many);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, Entry.ofItem(IRON), Entry.ofItem(GOLD).withTerms(FilterTerms.NONE.withKeep(1)));
                    filter(helper, NEAR_PAD, TransferKind.ITEM, Entry.ofItem(IRON), Entry.ofItem(GOLD).withTerms(FilterTerms.NONE.withKeep(many)));
                    PadChannel level = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE);
                    level.setSignalSource(SignalSource.STOCK);
                    level.setKeep(PadAction.OUT, PadChannel.MAX_KEEP);
                    filter(helper, SOURCE_PAD, TransferKind.REDSTONE, Entry.ofItem(IRON));
                    helper.assertValueEqual(face(helper, SOURCE_PAD).readSignal(ITEMS), 14, "the signal of a stock a thousand under two billion");
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(from, IRON), many, "iron left behind by a pad that keeps " + many);
                    helper.assertValueEqual(held(to, GOLD), many, "gold in a block whose entry keeps " + many);
                    helper.assertValueEqual(held(from, GOLD), 470, "gold still in the first block");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    private static PadChannel items(GameTestHelper helper, BlockPos pad) {
        return face(helper, pad).link(ITEMS, TransferKind.ITEM);
    }

    private static FilterTerms slots(String typed) {
        return FilterTerms.NONE.withSlots(SlotList.parse(typed));
    }

    private static int held(DeepSlots store, ItemStack item) {
        int held = 0;
        for (int slot = 0; slot < store.getSlots(); slot++) {
            ItemStack there = store.getStackInSlot(slot);
            held += there.is(item.getItem()) ? there.getCount() : 0;
        }
        return held;
    }

    private static List<Integer> counts(DeepSlots store) {
        List<Integer> counts = new ArrayList<>();
        for (int slot = 0; slot < store.getSlots(); slot++) {
            counts.add(store.getStackInSlot(slot).getCount());
        }
        return counts;
    }

    /**
     * A block that shows one fluid in two tanks sends it once a send. The first of them, emptied on the way, no longer
     * showed it, and the second sent the entry's Amount once more.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aFluidInTwoTanksIsSentOnceASend(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Tanks(20_000, new FluidStack(Fluids.WATER, 50), new FluidStack(Fluids.WATER, 5_000)));
        Tanks to = behindAPad(helper, NEAR, new Tanks(20_000, FluidStack.EMPTY));
        List<Long> steps = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.FLUID);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setDelay(10);
                    filter(helper, SOURCE_PAD, TransferKind.FLUID,
                            Entry.ofFluid(new FluidStack(Fluids.WATER, 1)).withTerms(FilterTerms.NONE.withAmount(70)));
                })
                .thenExecuteFor(35, () -> step(steps, to.amountOf(Fluids.WATER)))
                .thenExecute(() -> assertSteps(helper, steps, "water"))
                .thenSucceed();
    }

    /** And a chemical. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aChemicalInTwoTanksIsSentOnceASend(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Flasks(2, 20_000).with(0, GAS, 50).with(1, GAS, 5_000));
        Flasks to = behindAPad(helper, NEAR, new Flasks(1, 20_000));
        List<Long> steps = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.CHEMICAL);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.CHEMICAL).setDelay(10);
                    filter(helper, SOURCE_PAD, TransferKind.CHEMICAL, Entry.ofChemical(GAS).withTerms(FilterTerms.NONE.withAmount(70)));
                })
                .thenExecuteFor(35, () -> step(steps, to.amountOf(GAS)))
                .thenExecute(() -> assertSteps(helper, steps, "gas"))
                .thenSucceed();
    }

    private static void step(List<Long> steps, long now) {
        long before = steps.stream().mapToLong(Long::longValue).sum();
        if (now != before) {
            steps.add(now - before);
        }
    }

    private static void assertSteps(GameTestHelper helper, List<Long> steps, String what) {
        helper.assertTrue(steps.size() > 1, "the rig: more than one send of " + what + " arrived: " + steps);
        helper.assertTrue(steps.stream().allMatch(step -> step <= 70), "an entry that sends 70 of a " + what + " shown in two tanks sent " + steps);
    }
}
