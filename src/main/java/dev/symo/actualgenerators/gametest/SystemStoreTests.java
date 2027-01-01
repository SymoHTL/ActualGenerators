package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.gametest.StandInSystem.WayIn;
import dev.symo.actualgenerators.gametest.StandInSystem.WayInWithTanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static dev.symo.actualgenerators.gametest.ForeignInventories.ACID;
import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventories.install;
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
 * block has in stock. Here with a stand-in of either mod ({@link StandInSystem}); with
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

    /** What goes to a system is added to it directly, with no buffer between: items and fluids, all of them. */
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

    /**
     * Behind nearly every pad is a block that is no way into a system, and a send asked every mod for one: once is enough, until
     * the block there says that it offers something else.
     */
    @GameTest(template = PLATFORM)
    public static void aPlainStoreIsAskedForASystemOnce(GameTestHelper helper) {
        BlockPos theirs = helper.absolutePos(SOURCE);
        int[] asked = new int[1];
        WayIn[] there = new WayIn[1];
        SystemStores.ask((level, pos, side) -> () -> {
            if (!pos.equals(theirs)) {
                return null;
            }
            asked[0]++;
            return there[0];
        });
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        PadFace pad = face(helper, SOURCE_PAD);
        for (int send = 0; send < 20; send++) {
            helper.assertTrue(pad.targetItems() != null && pad.targetSystem() == null, "a barrel is a plain store");
        }
        int first = asked[0];
        helper.assertTrue(first <= 2, "a pad on a barrel asked a storage mod " + first + " times whether it is a way into a system");
        there[0] = new WayIn(new StandInSystem(1_000));
        helper.getLevel().invalidateCapabilities(theirs);
        helper.assertTrue(pad.targetSystem() == there[0], "the block says that it offers something else, and no pad asks what");
        there[0] = null;
        helper.assertTrue(pad.targetSystem() == null, "a system that is gone is still sent to");
        there[0] = new WayIn(new StandInSystem(1_000));
        helper.getLevel().invalidateCapabilities(theirs);
        helper.assertTrue(pad.targetSystem() == there[0], "the second time the block says so nobody hears it");
        helper.succeed();
    }

    /** The same for a fluid. Out of the system it does not come, whatever a filter names: the interface has none in stock. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFluidGoesIntoTheSystemAndStaysThere(GameTestHelper helper) {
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
                .thenIdle(40)
                .thenExecute(() -> helper.assertValueEqual(tanks.getFluidInTank(0).getAmount(), 0, "the water that came out of the system, in mB"))
                .thenSucceed();
    }

    /**
     * A system that keeps chemicals takes them as it does a fluid, past the interface's own tanks, and Keep counts all of it.
     * Out comes what those tanks have in stock and nothing of the system.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aChemicalGoesIntoASystemThatKeepsThemAndStaysThere(GameTestHelper helper) {
        Flasks flasks = behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 700));
        StandInSystem system = new StandInSystem(100_000).with(ACID, 9_000);
        WayInWithTanks way = behindAPad(helper, NEAR, new WayInWithTanks(system, new Flasks(1, 100_000)));
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.CHEMICAL);
                    link(helper, NEAR_PAD, TransferKind.CHEMICAL).setKeep(PadAction.IN, 500);
                })
                .thenWaitUntil(() -> helper.assertTrue(system.holds(GAS) >= 500, "the gas goes into the system, up to what it is to keep"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(system.holds(GAS), 500L, "the gas in the system while it keeps 500 mB");
                    link(helper, NEAR_PAD, TransferKind.CHEMICAL).setKeep(PadAction.IN, 0);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(system.holds(GAS), 700L, "all the gas in the system, in mB"))
                .thenExecute(() -> {
                    helper.assertValueEqual(way.tanks.amountOf(GAS), 0L, "the gas in the interface's own tank, in mB");
                    filter(helper, NEAR_PAD, TransferKind.CHEMICAL, FilterContents.Entry.ofChemical(GAS));
                    turn(helper, TransferKind.CHEMICAL);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(flasks.amountOf(GAS), 0L, "the gas that came out of the system, in mB");
                    way.tanks.with(0, GAS, 300);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(flasks.amountOf(GAS), 300L, "the gas the interface had in stock, in mB"))
                .thenExecute(() -> helper.assertValueEqual(system.holds(GAS), 700L, "the gas in the system behind it, in mB"))
                .thenSucceed();
    }

    /** Two ways into one system carry no chemical between them, no more than an item. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChemicalIsNeverCarriedFromASystemIntoItself(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(GAS, 5_000);
        WayInWithTanks from = behindAPad(helper, SOURCE, new WayInWithTanks(system, new Flasks(1, 100_000).with(0, GAS, 400)));
        behindAPad(helper, NEAR, new WayInWithTanks(system, new Flasks(1, 100_000)));
        helper.startSequence()
                .thenExecute(() -> send(helper, TransferKind.CHEMICAL))
                .thenIdle(40)
                .thenExecute(() -> helper.assertValueEqual(from.tanks.amountOf(GAS), 400L, "the gas in stock at one way into a system, with a pad that receives at another, in mB"))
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
                    link(helper, THIRD_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 200);
                    link(helper, NEAR_PAD, TransferKind.ITEM).setKeep(PadAction.IN, 200);
                })
                .thenIdle(30)
                .thenExecute(() -> helper.assertValueEqual(system.holds(IRON), 200L,
                        "the iron in a system that held 60, with Keep 200 on both pads before it"))
                .thenSucceed();
    }

    /**
     * Only what is in stock is pulled: out of an interface comes what lies in its own slots, and nothing else of the
     * system, whatever a filter allows.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void onlyWhatTheInterfaceHasInStockComesOut(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(100_000).with(IRON, 100).with(DIAMOND, 70);
        WayIn way = behindAPad(helper, NEAR, new WayIn(system));
        way.slots.with(0, DIAMOND, 10);
        helper.startSequence()
                .thenExecute(() -> {
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                    turn(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.DIAMOND), 10, "diamonds out of the interface's own slot"))
                .thenExecute(() -> {
                    filter(helper, NEAR_PAD, TransferKind.ITEM, FilterContents.Entry.ofItem(IRON), FilterContents.Entry.ofItem(DIAMOND));
                    way.slots.with(3, IRON, 5);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, SOURCE, Items.IRON_INGOT), 5, "the iron it has in stock since"))
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, SOURCE, Items.IRON_INGOT) + count(helper, SOURCE, Items.DIAMOND), 15, "what came out in all");
                    helper.assertValueEqual(system.total(), 170L, "what the system holds, with an Allow entry for both");
                })
                .thenSucceed();
    }

    /** On a network that is everybody's anybody could write the entry that counts what the system holds. */
    @GameTest(template = PLATFORM)
    public static void aPublicNetworkReadsNothingOfTheSystem(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(IRON, 500);
        behindAPad(helper, NEAR, new WayIn(system));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        PadChannel link = link(helper, NEAR_PAD, TransferKind.REDSTONE);
        link.setSignalSource(SignalSource.STOCK);
        link.setKeep(1_000);
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofItem(IRON));
        PadFace pad = face(helper, NEAR_PAD);
        helper.assertValueEqual(pad.readSignal(ITEMS), 8, "the rig: 500 iron of 1.000 on a network of one's own");
        helper.assertTrue(manager(helper).share(pad.networkId(), testPlayer(helper, "ag-sys-op", 2), Sharing.PUBLIC), "the rig: the network is public");
        helper.assertValueEqual(pad.readSignal(ITEMS), 0, "the same on one that is everybody's");
        helper.succeed();
    }

    /** Off, or with no channel: nothing goes in, nothing comes out, and nothing is lost over it. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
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

    /** What an interface has in stock goes into no other way into its system, and not back through itself: it would be stocked again for ever. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSystemIsNeverCarriedIntoItself(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(IRON, 1_000);
        StandInSystem other = new StandInSystem(100_000);
        WayIn way = behindAPad(helper, SOURCE, new WayIn(system));
        way.slots.with(0, IRON, 40);
        behindAPad(helper, NEAR, new WayIn(system));
        BlockPos onTop = SOURCE.above();
        LogicPadTests.pad(helper, onTop, Direction.DOWN);
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    manager(helper).join(face(helper, onTop, Direction.DOWN), face(helper, SOURCE_PAD).networkId());
                    face(helper, onTop, Direction.DOWN).link(ITEMS, TransferKind.ITEM).setRole(true, false);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(way.slots.total(), 40L, "the iron in stock, with a pad on another way in and one on the same");
                    helper.assertValueEqual(system.holds(IRON), 1_000L, "the iron in the system");
                    install(helper, NEAR, new WayIn(other));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(way.slots.total() + "/" + other.holds(IRON), "0/40", "the rig: in stock and in a system of its own beside it"))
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

    /** A kind the system had none of when it was first asked counts as well once it has some. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStockReadingHearsOfAKindThatCameLater(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(IRON, 500);
        behindAPad(helper, NEAR, new WayIn(system));
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        send(helper, TransferKind.ITEM);
        PadChannel link = link(helper, NEAR_PAD, TransferKind.REDSTONE);
        link.setSignalSource(SignalSource.STOCK);
        link.setKeep(1_000);
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofItem(IRON), FilterContents.Entry.ofItem(GOLD));
        helper.assertValueEqual(face(helper, NEAR_PAD).readSignal(ITEMS), 8, "500 iron and no gold of 1.000");
        system.with(GOLD, 9_000);
        helper.startSequence()
                .thenIdle(SystemStores.LISTED_FOR + 1)
                .thenExecute(() -> helper.assertValueEqual(face(helper, NEAR_PAD).readSignal(ITEMS), 15, "500 iron and 9.000 gold of 1.000"))
                .thenSucceed();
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

    /** An item the system has no end of, beside another: the two together are more than a number holds, and the level was that of nothing. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStockWithoutAnEndReadsFullBesideAnother(GameTestHelper helper) {
        StandInSystem few = new StandInSystem(100_000).with(IRON, 100).with(GOLD, Long.MAX_VALUE);
        StandInSystem many = new StandInSystem(100_000);
        List<Item> kinds = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR
                && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")).limit(700).toList();
        for (int index = 0; index < kinds.size(); index++) {
            many.with(new ItemStack(kinds.get(index)), index == 1 ? Long.MAX_VALUE : 1);
        }
        behindAPad(helper, SOURCE, new WayIn(few));
        behindAPad(helper, NEAR, new WayIn(many));
        send(helper, TransferKind.ITEM);
        for (BlockPos pad : List.of(SOURCE_PAD, NEAR_PAD)) {
            link(helper, pad, TransferKind.REDSTONE).setSignalSource(SignalSource.STOCK);
            link(helper, pad, TransferKind.REDSTONE).setKeep(1_000);
        }
        filter(helper, SOURCE_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofItem(IRON), FilterContents.Entry.ofItem(GOLD));
        filter(helper, NEAR_PAD, TransferKind.REDSTONE, FilterContents.Entry.ofMod("minecraft"));
        helper.assertValueEqual(face(helper, SOURCE_PAD).readSignal(ITEMS) + "/" + face(helper, NEAR_PAD).readSignal(ITEMS), "15/15",
                "the levels for iron beside gold without an end/for 700 kinds with one of them without an end, of 1.000");
        helper.succeed();
    }

    /** What a big system costs the pads that read its stock: its list of everything is made once in {@link SystemStores#LISTED_FOR} ticks for all of them. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aSystemOfFiveThousandKindsIsListedOnceForAllItsPads(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000_000);
        for (int kind = 0; kind < 5_000; kind++) {
            ItemStack named = new ItemStack(Items.PAPER);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("kind " + kind));
            system.with(named, 1_000);
        }
        behindAPad(helper, SOURCE, new WayIn(system));
        behindAPad(helper, NEAR, new WayIn(system));
        send(helper, TransferKind.ITEM);
        for (BlockPos pad : List.of(SOURCE_PAD, NEAR_PAD)) {
            link(helper, pad, TransferKind.REDSTONE).setSignalSource(SignalSource.STOCK);
            link(helper, pad, TransferKind.REDSTONE).setKeep(5_000_000);
            filter(helper, pad, TransferKind.REDSTONE, FilterContents.Entry.ofItem(new ItemStack(Items.PAPER)));
        }
        system.listed = 0;
        helper.startSequence()
                .thenExecuteFor(80, () -> {
                    helper.assertValueEqual(face(helper, SOURCE_PAD).readSignal(ITEMS), 15, "5.000.000 things of 5.000.000, read at one pad");
                    helper.assertValueEqual(face(helper, NEAR_PAD).readSignal(ITEMS), 15, "and at the other");
                })
                .thenExecute(() -> {
                    LOGGER.info("[perf] a system of 5,000 kinds read by two pads for 80 ticks: listed {} times", system.listed);
                    helper.assertTrue(system.listed <= 80 / SystemStores.LISTED_FOR + 1,
                            "80 ticks and two pads made the list of 5.000 things " + system.listed + " times");
                })
                .thenSucceed();
    }

    /**
     * A pipe or a pusher that asks what would fit has put nothing in yet: a system asked for a thing of each kind
     * holds none of it, and holds it once when it is given.
     */
    @GameTest(template = PLATFORM)
    public static void aSystemThatIsOnlyAskedTakesNothing(GameTestHelper helper) {
        StandInSystem system = new StandInSystem(100_000).with(GAS, 5);
        behindAPad(helper, NEAR, new WayIn(system));
        PadFace pad = face(helper, NEAR_PAD);
        FluidStack water = new FluidStack(Fluids.WATER, 1_000);
        helper.assertValueEqual(pad.targetFluids().fill(water, IFluidHandler.FluidAction.SIMULATE), 1_000, "the water it says it would take");
        helper.assertValueEqual(system.holds(Fluids.WATER.getFluidType()), 0, "the water in a system that was only asked, in mB");
        helper.assertValueEqual(pad.targetFluids().fill(water, IFluidHandler.FluidAction.EXECUTE), 1_000, "the water it took");
        helper.assertValueEqual(system.holds(Fluids.WATER.getFluidType()), 1_000, "the water in it then, in mB");

        helper.assertTrue(pad.targetItems().insertItem(0, IRON.copyWithCount(20), true).isEmpty(), "it says it would take the iron");
        helper.assertValueEqual(system.holds(IRON), 0L, "the iron in a system that was only asked");
        helper.assertTrue(pad.targetItems().insertItem(0, IRON.copyWithCount(20), false).isEmpty(), "it takes the iron");
        helper.assertValueEqual(system.holds(IRON), 20L, "the iron in it then");

        helper.assertValueEqual(pad.targetChemicals().insert(GAS, 300, true), 300L, "the gas it says it would take");
        helper.assertValueEqual(system.holds(GAS), 5L, "the gas in a system that was only asked, in mB");
        helper.assertValueEqual(pad.targetChemicals().insert(GAS, 300, false), 300L, "the gas it took");
        helper.assertValueEqual(system.holds(GAS), 305L, "the gas in it then, in mB");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    private static boolean push(PadFace door, List<ItemStack> items, List<FluidStack> fluids, WholePush.Busy busy) {
        return door.pushWhole(new PatternParts(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList(), List.of()),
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
