package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.gametest.StandInSystem.WayIn;
import dev.symo.actualgenerators.gametest.StandInSystem.WayInWithTanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.logistics.WholePush;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * A pad on a block that is a way into a whole storage system, an ME Interface or a Refined Storage one: what it
 * puts in goes to the system and not into the block's few slots, Keep counts the whole system, and out comes only what the
 * filter names ({@code design/pads-many-machines.md}, 4). Here with a stand-in of either mod ({@link StandInSystem}); with
 * the mods themselves in {@link CompatTests}, in the compat run.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SystemStoreTests {
    private static final String PLATFORM = "platform";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);
    private static final ItemStack DIAMOND = new ItemStack(Items.DIAMOND);
    private static final BlockPos THIRD = new BlockPos(3, 1, 1);
    private static final BlockPos THIRD_PAD = new BlockPos(3, 1, 2);

    private SystemStoreTests() {
    }

    /** "we should skip the buffer and directly tell them to add it" (Symo, 2026-12-24): items and fluids, all of them. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSendGoesIntoTheSystemAndNotIntoItsInterface(GameTestHelper helper) {
        Container barrel = barrel(helper, SOURCE);
        List<Item> kinds = List.of(Items.COBBLESTONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.OAK_LOG, Items.STICK,
                Items.STRING, Items.FLINT, Items.CLAY_BALL, Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT);
        for (int slot = 0; slot < kinds.size(); slot++) {
            barrel.setItem(slot, new ItemStack(kinds.get(slot), 64));
        }
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000);
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertTrue(barrel.isEmpty(), "the barrel empties, and still holds " + count(helper, SOURCE, Items.GOLD_INGOT) + " gold"))
                .thenExecute(() -> {
                    helper.assertValueEqual(way.slots.total(), 0L, "what lies in the interface's own slots of twelve stacks sent");
                    helper.assertValueEqual(system.total(), 12L * 64, "what the system holds of them");
                })
                .thenSucceed();
    }

    /** The same for a fluid, and out of the system again by the filter's name for it. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFluidGoesIntoTheSystemAndComesOutByItsName(GameTestHelper helper) {
        Tanks tanks = behindAPad(helper, SOURCE, new Tanks(16_000, new FluidStack(Fluids.WATER, 3_000)));
        StandInSystem system = new StandInSystem(0).with(new FluidStack(Fluids.LAVA, 9_000));
        behindAPad(helper, NEAR, new WayIn(system));
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.FLUID))
                .thenWaitUntil(() -> helper.assertValueEqual(system.holds(Fluids.WATER.getFluidType()), 3_000, "the water in the system, in mB"))
                .thenExecute(() -> {
                    filter(helper, NEAR_PAD, TransferKind.FLUID, FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000)));
                    turn(helper, TransferKind.FLUID);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(tanks.getFluidInTank(0).getAmount(), 3_000, "the water back in the tank, in mB"))
                .thenExecute(() -> helper.assertValueEqual(system.holds(Fluids.LAVA.getFluidType()), 9_000, "the lava the filter does not name, in mB"))
                .thenSucceed();
    }

    /** A system that keeps chemicals takes and gives them as it does a fluid, past the interface's own tanks; Keep counts all of it. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aChemicalGoesIntoASystemThatKeepsThemAndComesOutByItsName(GameTestHelper helper) {
        Flasks flasks = behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 700));
        StandInSystem system = new StandInSystem(100_000).with(ACID, 9_000);
        WayInWithTanks way = behindAPad(helper, NEAR, new WayInWithTanks(system, new Flasks(1, 100_000)));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    link(helper, NEAR_PAD, TransferKind.CHEMICAL).setKeep(500);
                })
                .thenWaitUntil(() -> helper.assertTrue(system.holds(GAS) >= 500, "the gas goes into the system, up to what it is to keep"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(system.holds(GAS), 500L, "the gas in the system while it keeps 500 mB");
                    link(helper, NEAR_PAD, TransferKind.CHEMICAL).setKeep(0);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(system.holds(GAS), 700L, "all the gas in the system, in mB"))
                .thenExecute(() -> {
                    helper.assertValueEqual(way.tanks.amountOf(GAS), 0L, "the gas in the interface's own tank, in mB");
                    turn(helper, TransferKind.CHEMICAL);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(flasks.amountOf(GAS), 0L, "what comes out while no filter names anything, in mB");
                    link(helper, NEAR_PAD, TransferKind.CHEMICAL).setKeep(100);
                    filter(helper, NEAR_PAD, TransferKind.CHEMICAL, FilterContents.Entry.ofChemical(GAS));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(flasks.amountOf(GAS), 600L, "the gas back where it came from but for the 100 it keeps, in mB"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(system.holds(GAS), 100L, "what the system keeps of the gas, in mB");
                    helper.assertValueEqual(system.holds(ACID), 9_000L, "the acid the filter does not name, in mB");
                })
                .thenSucceed();
    }

    /** Two ways into one system carry no chemical between them, no more than an item. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChemicalIsNeverCarriedFromASystemIntoItself(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(GAS, 5_000);
        behindAPad(helper, SOURCE, new WayInWithTanks(system, new Flasks(1, 100_000)));
        behindAPad(helper, NEAR, new WayInWithTanks(system, new Flasks(1, 100_000)));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    filter(helper, SOURCE_PAD, TransferKind.CHEMICAL, FilterContents.Entry.ofChemical(GAS));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(system.listed > 0, "the rig: the pad looked into the system");
                    helper.assertValueEqual(system.gave, 0, "how often gas went out of the system, only to go back in");
                })
                .thenSucceed();
    }

    /** One that keeps none is no way in for them: they go into the interface's own tanks and out of them. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChemicalGoesThroughTheInterfacesOwnTanks(GameTestHelper helper) {
        Flasks flasks = behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 700));
        WayInWithTanks way = behindAPad(helper, NEAR, new WayInWithTanks(new StandInSystem(100_000), new Flasks(1, 100_000)));
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.CHEMICAL))
                .thenWaitUntil(() -> helper.assertValueEqual(way.tanks.amountOf(GAS), 700L, "the gas in the interface's own tank, in mB"))
                .thenExecute(() -> turn(helper, TransferKind.CHEMICAL))
                .thenWaitUntil(() -> helper.assertValueEqual(flasks.amountOf(GAS), 700L, "the gas back where it came from, in mB"))
                .thenSucceed();
    }

    /** Keep on a pad before a system is about all the system holds, whoever put it there and through whichever way. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void keepCountsAllASystemHoldsAndTwoWaysIntoItAreOne(GameTestHelper helper) {
        Container barrel = barrel(helper, SOURCE);
        for (int slot = 0; slot < 8; slot++) {
            barrel.setItem(slot, new ItemStack(Items.IRON_INGOT, 64));
        }
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000).with(IRON, 60);
        behindAPad(helper, NEAR, new WayIn(system));
        behindAPad(helper, THIRD, new WayIn(system));
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    send(helper, TransferKind.ITEM);
                    manager(helper).join(face(helper, THIRD_PAD), face(helper, SOURCE_PAD).networkId());
                    link(helper, SOURCE_PAD, TransferKind.ITEM).setDistribution(Distribution.EVEN_SPLIT);
                    link(helper, THIRD_PAD, TransferKind.ITEM).setRole(true, false);
                    link(helper, THIRD_PAD, TransferKind.ITEM).setKeep(200);
                    link(helper, NEAR_PAD, TransferKind.ITEM).setKeep(200);
                })
                .thenIdle(30)
                .thenExecute(() -> helper.assertValueEqual(system.holds(IRON), 200L,
                        "the iron in a system that held 60, with Keep 200 on both pads before it"))
                .thenSucceed();
    }

    /** His pick, "Only what the filter allows": without an Allow entry a pad sees the interface's own slots, as before. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void onlyWhatTheFilterAllowsComesOutOfASystem(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000).with(IRON, 100).with(GOLD, 50).with(DIAMOND, 70);
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        way.slots.with(0, DIAMOND, 10);
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                    turn(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.DIAMOND), 10, "diamonds out of the interface's own slot"))
                .thenExecute(() -> filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(GOLD).withBlacklist(true)))
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(system.total(), 220L, "what the system holds while no entry says Allow");
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(IRON).withTag(Tags.Items.INGOTS.location()),
                            FilterContents.Entry.ofItem(GOLD).withBlacklist(true));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.IRON_INGOT), 100, "the iron, by the tag that names it"))
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(system.holds(GOLD), 50L, "the gold of the same tag, which another entry blocks");
                    helper.assertValueEqual(system.holds(DIAMOND), 70L, "the diamonds no entry names");
                })
                .thenSucceed();
    }

    /** On a network that is everybody's anybody could write the entry that empties the system. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPublicNetworkTakesNothingOutOfASystem(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000).with(IRON, 100);
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        way.slots.with(0, IRON, 10);
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    LinkNetworkManager networks = manager(helper);
                    helper.assertTrue(networks.share(face(helper, NEAR_PAD).networkId(), testPlayer(helper, "ag-sys-op", 2),
                                    Sharing.PUBLIC),
                            "the rig: the network is public");
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(IRON));
                    turn(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.IRON_INGOT), 10, "the iron the interface stocks"))
                .thenIdle(50)
                .thenExecute(() -> helper.assertValueEqual(system.holds(IRON), 100L, "the iron in the system behind it"))
                .thenSucceed();
    }

    /** A system does not run out of the first thing named the way a chest does: the second has to have its turn. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void everythingAFilterNamesHasItsTurnToLeaveASystem(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(10_000_000).with(IRON, 1_000_000).with(GOLD, 1_000_000).with(DIAMOND, 1_000_000);
        behindAPad(helper, NEAR, new WayIn(system));
        StandInSystem other = new StandInSystem(10_000_000);
        behindAPad(helper, SOURCE, new WayIn(other));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(IRON), FilterContents.Entry.ofItem(GOLD),
                            FilterContents.Entry.ofItem(DIAMOND));
                    turn(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    for (ItemStack each : List.of(IRON, GOLD, DIAMOND)) {
                        helper.assertTrue(other.holds(each) > 0, "a million each of three things, and no " + each.getHoverName().getString() + " has left");
                    }
                })
                .thenSucceed();
    }

    /** Off, or with no channel: nothing goes in, nothing comes out, and nothing is lost over it. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSystemThatIsOffTakesAndGivesNothing(GameTestHelper helper) {
        Container barrel = barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.DIRT, 64));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000).with(IRON, 100);
        system.on = false;
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.ITEM))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.DIRT), 64, "the dirt before a system that is off");
                    helper.assertValueEqual(way.slots.total(), 0L, "what lies in the interface's slots");
                    system.on = true;
                })
                .thenWaitUntil(() -> helper.assertValueEqual(system.holds(new ItemStack(Items.DIRT)), 64L, "the dirt in the system once it is on"))
                .thenSucceed();
    }

    /** Two ways into one system on one channel: a send from one to the other moves nothing and costs nothing. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSystemIsNeverCarriedIntoItself(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(IRON, 1_000).with(new FluidStack(Fluids.WATER, 5_000));
        behindAPad(helper, SOURCE, new WayIn(system));
        behindAPad(helper, NEAR, new WayIn(system));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    send(helper, TransferKind.FLUID);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(IRON));
                    filter(helper, SOURCE_PAD, TransferKind.FLUID, FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000)));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(system.asked > 0, "the rig: the pad looked at the iron it may take out");
                    helper.assertValueEqual(system.gave, 0, "how often the system gave something up to itself");
                })
                .thenSucceed();
    }

    /** A pattern goes in whole, however many parts it has, and a blocking pusher asks the system what it holds of it now. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPatternGoesIntoASystemWholeAndBlockingAsksTheSystem(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000);
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        send(helper, TransferKind.ITEM);
        manager(helper).setChannelKind(face(helper, SOURCE_PAD).networkId(), ITEMS, TransferKind.FLUID, true);
        for (TransferKind kind : List.of(TransferKind.ITEM, TransferKind.FLUID)) {
            link(helper, SOURCE_PAD, kind).setRole(false, false);
            link(helper, SOURCE_PAD, kind).setPush(true);
            link(helper, NEAR_PAD, kind).setRole(true, false);
        }
        List<ItemStack> parts = new ArrayList<>();
        for (int part = 0; part < 12; part++) {
            ItemStack named = new ItemStack(Items.PAPER, 100 % (part + 60) + 1);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("part " + part));
            parts.add(named);
        }
        List<FluidStack> fluids = List.of(new FluidStack(Fluids.WATER, 500), new FluidStack(Fluids.LAVA, 500));
        long whole = parts.stream().mapToLong(ItemStack::getCount).sum();
        PadFace door = face(helper, SOURCE_PAD);
        WholePush.Busy papers = new WholePush.Busy() {
            @Override
            public boolean holds(ItemStack stack) {
                return stack.is(Items.PAPER);
            }

            @Override
            public boolean holds(FluidStack fluid) {
                return false;
            }
        };
        helper.assertTrue(push(door, parts, fluids, papers), "a pattern of twelve items and two fluids goes into an empty system");
        helper.assertValueEqual(system.total(), whole, "the items of it in the system");
        helper.assertValueEqual(system.holds(Fluids.WATER.getFluidType()) + system.holds(Fluids.LAVA.getFluidType()), 1_000, "the fluids of it, in mB");
        helper.assertValueEqual(way.slots.total(), 0L, "what lies in the interface's slots");
        helper.runAfterDelay(SystemStores.LISTED_FOR + 2, () -> {
            helper.assertTrue(!push(door, parts, fluids, papers), "a blocking pusher waits while the system holds an input of the pattern");
            helper.assertTrue(push(door, parts, fluids, null), "one that does not block pushes on");
            helper.assertValueEqual(system.total(), 2 * whole, "the items of both in the system");
            helper.succeed();
        });
    }

    /** The redstone tab's stock on such a pad: a level for how much the whole system has of what the filter names. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStockReadingReadsTheWholeSystem(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(IRON, 500).with(GOLD, 9_000);
        behindAPad(helper, NEAR, new WayIn(system));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        PadChannel link = link(helper, NEAR_PAD, TransferKind.REDSTONE);
        link.setSignalSource(SignalSource.STOCK);
        link.setKeep(1_000);
        PadFace pad = face(helper, NEAR_PAD);
        helper.assertValueEqual(pad.readSignal(ITEMS), 0, "with no filter the interface's own empty slots are read");
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofItem(IRON));
        helper.assertValueEqual(pad.readSignal(ITEMS), 8, "500 iron of 1.000");
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofItem(GOLD));
        helper.assertValueEqual(pad.readSignal(ITEMS), 15, "9.000 gold of 1.000");
        helper.succeed();
    }

    /**
     * A filter that names more kinds than one send looks at reads the same level every time, and the right one: all of them
     * count, and not the next few hundred at each look.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStockOfHundredsOfKindsReadsTheSameEveryTime(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(1_000_000);
        List<Item> kinds = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR
                && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")).limit(700).toList();
        for (int index = 0; index < kinds.size(); index++) {
            // The first three hundred are nearly all there is.
            system.with(new ItemStack(kinds.get(index)), index < 300 ? 10 : 1);
        }
        behindAPad(helper, NEAR, new WayIn(system));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        PadChannel link = link(helper, NEAR_PAD, TransferKind.REDSTONE);
        link.setSignalSource(SignalSource.STOCK);
        link.setKeep(6_800);
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofMod("minecraft"));
        PadFace pad = face(helper, NEAR_PAD);
        List<Integer> read = new ArrayList<>();
        for (int look = 0; look < 6; look++) {
            read.add(pad.readSignal(ITEMS));
        }
        // 3.400 of 6.800: a comparator over a half full block reads 8.
        helper.assertValueEqual(read, List.of(8, 8, 8, 8, 8, 8), "3.400 things of 700 kinds of 6.800, looked at six times");
        helper.succeed();
    }

    /**
     * What a big system costs the pads on it: its list of everything is made once in {@link SystemStores#LISTED_FOR} ticks for all of
     * them, and one send asks for no more kinds of thing than {@code SystemViews.KINDS_A_SEND}, twice each at most.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSystemOfFiveThousandKindsIsListedOnceForAllItsPads(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000_000);
        for (int kind = 0; kind < 5_000; kind++) {
            ItemStack named = new ItemStack(Items.PAPER);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("kind " + kind));
            system.with(named, 1_000);
        }
        behindAPad(helper, SOURCE, new WayIn(system));
        behindAPad(helper, THIRD, new WayIn(system));
        // Full for good, so every send has to ask for everything it may.
        behindAPad(helper, NEAR, new WayIn(new StandInSystem(0)));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    manager(helper).join(face(helper, THIRD_PAD), face(helper, SOURCE_PAD).networkId());
                    link(helper, THIRD_PAD, TransferKind.ITEM).setRole(false, true);
                    link(helper, THIRD_PAD, TransferKind.ITEM).setRedstoneMode(PadAction.OUT,
                            RedstoneMode.ALWAYS);
                    filter(helper, SOURCE_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.PAPER)));
                    filter(helper, THIRD_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(new ItemStack(Items.PAPER)));
                    system.listed = 0;
                    system.asked = 0;
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(system.asked > 0, "the rig: the pads looked");
                    int sends = 2 * (80 / 10 + 2);
                    LOGGER.info("[perf] a system of 5,000 kinds behind two pads for 80 ticks: listed {} times, asked for something {} times",
                            system.listed, system.asked);
                    helper.assertTrue(system.listed <= 80 / SystemStores.LISTED_FOR + 1,
                            "80 ticks and two pads made the list of 5.000 things " + system.listed + " times");
                    helper.assertTrue(system.asked <= sends * 256,
                            "a send asks for at most 256 kinds, and " + sends + " sends at most asked " + system.asked + " times");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    private static boolean push(PadFace door, List<ItemStack> items, List<FluidStack> fluids, WholePush.Busy busy) {
        return door.pushWhole(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList(),
                EnumSet.of(Direction.SOUTH), busy);
    }

    private static PadChannel link(GameTestHelper helper, BlockPos pad, TransferKind kind) {
        return face(helper, pad).link(ITEMS, kind);
    }

    /** The source pad receives from now on and the near one sends. */
    static void turn(GameTestHelper helper, TransferKind kind) {
        link(helper, SOURCE_PAD, kind).setRole(true, false);
        link(helper, NEAR_PAD, kind).setRole(false, true);
        link(helper, NEAR_PAD, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    static void filter(GameTestHelper helper, BlockPos pad, TransferKind kind, FilterContents.Entry... entries) {
        FilterContents contents = FilterContents.EMPTY;
        for (FilterContents.Entry entry : entries) {
            contents = contents.add(entry);
        }
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, contents);
        face(helper, pad).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, kind), filter);
    }
}
