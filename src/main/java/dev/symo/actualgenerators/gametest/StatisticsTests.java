package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Counting;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import dev.symo.actualgenerators.stats.Subject;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntConsumer;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injector;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;

/**
 * What {@code stats/} counts: that a line of numbers says what counting every second would say, that a
 * full book lets go of the right thing, that nothing is counted while nobody looks, and that each of the
 * five sources writes down what really moved, once ({@code knowledge/statistics.md}). The window that
 * shows it is {@link StatisticsWindowTests}'.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StatisticsTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    /** A store stands a moment after its last block is laid. */
    private static final int STANDS = 5;
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);

    private StatisticsTests() {
    }

    // ------------------------------------------------------------------ one line of numbers

    /**
     * Eight hundred moves with gaps of none, of a few seconds and of eleven hours between them: after
     * each, every range says what adding up all that ever went by, second for second, says.
     */
    @GameTest(template = EMPTY)
    public static void aLineSaysWhatAddingUpEverySecondWouldSay(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20261227);
        int[] gaps = {0, 0, 0, 1, 1, 2, 7, 59, 60, 61, 599, 601, 3_601, 40_000};
        for (boolean level : new boolean[] {false, true}) {
            Series series = level ? Series.level() : Series.flow();
            TreeMap<Long, Long> seconds = new TreeMap<>();
            long now = 0;
            for (int move = 0; move < 800; move++) {
                now += gaps[random.nextInt(gaps.length)];
                long amount = random.nextInt(4) == 0 ? 0 : random.nextInt(100_000);
                if (level) {
                    series.set(now, amount);
                    seconds.put(now, amount);
                } else {
                    series.add(now, amount);
                    seconds.merge(now, amount, Long::sum);
                }
                String when = (level ? "what is held" : "what went by") + " after move " + move + " in second " + now;
                for (Range range : Range.values()) {
                    long[] wanted = new long[Series.COLUMNS];
                    long newest = Math.floorDiv(now - 1, range.columnSeconds());
                    for (int column = 0; column < wanted.length; column++) {
                        long from = (newest - (wanted.length - 1 - column)) * range.columnSeconds();
                        wanted[column] = level ? heldBy(seconds, Math.min(from + range.columnSeconds(), now))
                                : from + range.columnSeconds() <= 0 ? 0
                                : seconds.subMap(from, Math.max(from, Math.min(from + range.columnSeconds(), now))).values().stream().mapToLong(Long::longValue).sum();
                    }
                    helper.assertValueEqual(Arrays.toString(series.columns(range, now, Series.COLUMNS)), Arrays.toString(wanted), when + ", " + range);
                    if (!level) {
                        helper.assertValueEqual(series.sum(range, now), Arrays.stream(wanted).sum(), "the sum of " + when + ", " + range);
                    }
                }
                if (!level) {
                    helper.assertValueEqual(series.last(7, now), seconds.subMap(now - 7, now).values().stream().mapToLong(Long::longValue).sum(),
                            "the last seven seconds of " + when);
                }
            }
        }
        helper.succeed();
    }

    /** The last figure set before this second. */
    private static long heldBy(TreeMap<Long, Long> seconds, long before) {
        Map.Entry<Long, Long> last = seconds.lowerEntry(before);
        return last == null ? 0 : last.getValue();
    }

    /** Numbers no save and no mod should bring: a clock set back, more than a long holds, less than nought, a gap of the age of the world. */
    @GameTest(template = EMPTY)
    public static void aLineStandsUpToDamagedNumbers(GameTestHelper helper) {
        Series flow = Series.flow();
        for (long second = 0; second < 40_000; second++) {
            flow.add(second, Long.MAX_VALUE);
            flow.add(second, Long.MAX_VALUE);
        }
        for (Range range : Range.values()) {
            helper.assertTrue(flow.sum(range, 40_000) > 0, "a sum of the largest numbers there are stays over nought: " + flow.sum(range, 40_000) + ", " + range);
        }
        flow.add(40_000, -5);
        helper.assertValueEqual(flow.last(1, 40_001), 0L, "what a move of less than nothing counts as");

        flow.add(12, 700);
        helper.assertValueEqual(flow.sum(Range.TEN_HOURS, 13), 700L, "what is there after a clock that was set back");
        // A pass for every second of it would not be back this year.
        long far = Long.MAX_VALUE / 2;
        flow.add(far, 3);
        helper.assertValueEqual(flow.sum(Range.TEN_HOURS, far + 1), 3L, "what is there after a gap longer than any range");

        Series level = Series.level();
        level.set(5, Long.MAX_VALUE);
        level.set(70, -9);
        long[] held = level.columns(Range.MINUTE, 71, Series.COLUMNS);
        helper.assertTrue(held[0] == Long.MAX_VALUE && held[59] == 0, "the most and the least a level shows: " + held[0] + ", " + held[59]);
        helper.assertValueEqual(level.columns(Range.HOUR, far, 1)[0], 0L, "a level long after it was set");
        helper.succeed();
    }

    // ------------------------------------------------------------------ one book

    /** A full book gives the line of what moved least to what comes, eight times a second at the most, and loses no item over it. */
    @GameTest(template = EMPTY)
    public static void aFullBookLetsGoOfWhatMovedLeastAndLosesNothing(GameTestHelper helper) {
        Counting<Ledger> counting = Counting.ofBlock();
        Ledger ledger = counting.watch(1_000);
        Book<ItemStack> book = ledger.book(Subject.ITEMS);
        int room = ServerConfig.tuning().statisticsThings();
        long all = 0;
        List<Book.Line<ItemStack>> lines = new ArrayList<>();
        for (int thing = 0; thing < room; thing++) {
            // The fourth moves least.
            long amount = thing == 3 ? 5 : 100 + thing;
            lines.add(book.add(null, thing(thing), 2, amount));
            all += amount;
        }
        helper.assertTrue(book.nameless() == null && book.lines().size() == room, "a book has a line for each of " + room + " things: " + book.lines().size());

        Book.Line<ItemStack> least = lines.get(3);
        Book.Line<ItemStack> came = book.add(null, thing(room), 2, 1_000);
        all += 1_000;
        helper.assertTrue(came != null && book.lines().size() == room && book.known(least) == null, "the one that came has the line of the one that moved least");
        helper.assertTrue(book.known(lines.get(4)) == lines.get(4), "and nobody else's");
        // Its writer still holds the line that was let go, and moves more of the same thing.
        Book.Line<ItemStack> again = book.add(least, thing(3), 2, 2_000);
        all += 2_000;
        helper.assertTrue(again != null && again != least, "a writer that kept a line that was let go is given another");

        int named = 0;
        for (int thing = room + 1; thing < room + 40; thing++) {
            named += book.add(null, thing(thing), 2, 3_000) != null ? 1 : 0;
            all += 3_000;
        }
        helper.assertValueEqual(named, 6, "things given a line in the rest of a second that gave two");
        ledger = counting.watch(1_000 + Ledger.SECOND);
        sameSum(helper, book, ledger, all);
        helper.assertTrue(book.add(null, thing(room + 60), -1, 9) != null, "and the next second gives lines again");
        helper.assertValueEqual(book.lane(2, 1), all, "what went by on the lane");
        helper.succeed();
    }

    static ItemStack thing(int number) {
        // The first of them is air.
        return new ItemStack(BuiltInRegistries.ITEM.byId(number + 1), 7);
    }

    private static void sameSum(GameTestHelper helper, Book<?> book, Ledger ledger, long all) {
        long named = book.lines().stream().mapToLong(line -> line.flow().sum(Range.TEN_HOURS, ledger.now())).sum();
        long nameless = book.nameless() == null ? 0 : book.nameless().sum(Range.TEN_HOURS, ledger.now());
        helper.assertValueEqual(book.total().sum(Range.TEN_HOURS, ledger.now()), all, "all that went by");
        helper.assertValueEqual(named + nameless, all, "what the lines and the others add up to, " + nameless + " of it the others'");
    }

    // ------------------------------------------------------------------ whether anything is counted

    /** Two seconds after the last look the count is gone, and whoever kept a line of it keeps no numbers with it. */
    @GameTest(template = EMPTY)
    public static void aCountIsGoneTwoSecondsAfterTheLastLook(GameTestHelper helper) {
        Counting<Ledger> counting = Counting.ofBlock();
        helper.assertTrue(counting.open(100) == null, "nothing is counted before somebody looks");
        Ledger ledger = counting.watch(100);
        Book.Line<ItemStack> line = ledger.book(Subject.ITEMS).add(null, IRON, -1, 5);
        helper.assertTrue(counting.open(140) == ledger, "a move two seconds after the look is counted");
        helper.assertTrue(counting.watch(141) != ledger, "a look after that begins anew");
        helper.assertTrue(line != null && line.flow() == null, "and a line of the old count has no numbers any more");
        helper.assertTrue(counting.open(181) != null && counting.open(182) == null && counting.open(182) == null, "a move after two seconds is not counted");
        helper.succeed();
    }

    /** A client's chunk goes away on a thread of its own, and in a world of one's own the server's counts are in the same process. */
    @GameTest(template = EMPTY)
    public static void aBlockOfNoServerLeavesTheCountsAlone(GameTestHelper helper) {
        Counting<Ledger> counting = Counting.ofBlock();
        Ledger ledger = counting.watch(100);
        BlockPos at = helper.absolutePos(SOURCE);
        BlockEntity injector = new EnergyInjectorBlockEntity(at, ModBlocks.ENERGY_INJECTOR.get().defaultBlockState());
        counting.unloaded(injector);
        helper.assertTrue(counting.open(110) == ledger, "a block that is in no server's world ends no count when its chunk goes");
        injector.setLevel(helper.getLevel());
        counting.unloaded(injector);
        helper.assertTrue(counting.open(110) == null, "one of the server's does");
        helper.succeed();
    }

    /**
     * With {@code alwaysCount} everything is counted from its first move on, a look that ends ends
     * nothing, and a block whose chunk goes away finds its count again when it comes back. The setting is
     * everybody's, so it is put back within the tick, and nothing else runs beside it.
     */
    @GameTest(template = ARENA, batch = "everythingIsCounted")
    public static void withTheSettingOnEverythingIsCountedAndAChunkThatComesBackHasItsCount(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        EnergyInjectorBlockEntity injector = injector(helper);
        UUID network = injector.networkId();
        injector.energyStorage().setEnergy(0);
        long time = helper.getLevel().getGameTime();
        helper.assertTrue(injector.counting().open(injector) == null, "nobody looks and the setting is off: nothing is counted");
        ServerConfig.STATISTICS_ALWAYS.set(true);
        ServerConfig.invalidate();
        try {
            injector.energyStorage().receiveEnergy(500, false);
            Ledger own = injector.counting().open(injector);
            helper.assertTrue(own != null, "with the setting on an injector is counted with nobody looking");
            helper.assertTrue(injector.counting().open(time + 10_000) == own, "and without an end");
            helper.assertValueEqual(sumNow(own, Subject.ENERGY_IN), 500L, "what it has counted");
            helper.assertValueEqual(manager(helper).watch(network).written(Subject.ENERGY_IN) == null, false, "its network counts too");

            injector.onChunkUnloaded();
            EnergyInjectorBlockEntity back = new EnergyInjectorBlockEntity(injector.getBlockPos(), injector.getBlockState());
            back.setLevel(helper.getLevel());
            helper.assertTrue(back.counting().open(back) == own, "a block that comes back with its chunk goes on where it stopped");
            back.onChunkUnloaded();
            helper.setBlock(NEAR, Blocks.FURNACE);
            Counting<Ledger> other = Counting.ofBlock();
            BlockEntity furnace = helper.getBlockEntity(NEAR);
            helper.assertTrue(other.open(furnace) != own, "another block has a count of its own");
        } finally {
            ServerConfig.STATISTICS_ALWAYS.set(false);
            ServerConfig.invalidate();
        }
        helper.assertTrue(injector.counting().open(injector) == null, "with the setting off again nothing is counted");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what a network moves

    /**
     * FE comes to a network from a battery and out of a cable at its injector, and leaves it into
     * another battery and as the price of sending items. Each has its line, what a pad brings to the
     * injector stays inside, and in less out is what the injector holds more than before.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void theFeOfANetworkAddsUp(GameTestHelper helper) {
        ForeignInventories.Battery from = behindAPad(helper, SOURCE, new ForeignInventories.Battery(50_000, 50_000, Integer.MAX_VALUE));
        ForeignInventories.Battery to = behindAPad(helper, NEAR, new ForeignInventories.Battery(20_000, 0, Integer.MAX_VALUE));
        Container goods = barrel(helper, SOURCE.above());
        goods.setItem(0, IRON.copyWithCount(12));
        barrel(helper, NEAR.above());
        linkAll(helper, SOURCE_PAD, NEAR_PAD, SOURCE_PAD.above(), NEAR_PAD.above());
        EnergyInjectorBlockEntity injector = injector(helper);
        BlockPos beside = new BlockPos(2, 2, 3);
        LogicPadTests.pad(helper, beside, Direction.SOUTH);
        UUID network = face(helper, SOURCE_PAD).networkId();
        LinkNetworkManager manager = manager(helper);
        manager.join(face(helper, beside, Direction.SOUTH), network);
        link(face(helper, SOURCE_PAD), 0, TransferKind.ENERGY, false);
        link(face(helper, NEAR_PAD), 0, TransferKind.ENERGY, true);
        link(face(helper, beside, Direction.SOUTH), 0, TransferKind.ENERGY, true);
        link(face(helper, SOURCE_PAD.above()), 1, TransferKind.ITEM, false);
        link(face(helper, NEAR_PAD.above()), 1, TransferKind.ITEM, true);
        injector.energyStorage().setEnergy(10_000);

        NetworkLedger ledger = manager.watch(network);
        Ledger own = injector.counting().watch(helper.getLevel(), injector);
        helper.assertValueEqual(injector.energyStorage().receiveEnergy(700, true), 700, "the rig: what a cable could bring");
        helper.assertValueEqual(injector.energyStorage().receiveEnergy(700, false), 700, "the rig: what a cable brings");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    manager.watch(network);
                    injector.counting().watch(helper.getLevel(), injector);
                    helper.assertTrue(from.stored() == 0 && goods.isEmpty(), "the rig: everything is sent, " + from.stored() + " FE are left");
                })
                .thenExecuteFor(Ledger.SECOND + 2, () -> {
                    manager.watch(network);
                    injector.counting().watch(helper.getLevel(), injector);
                })
                .thenExecute(() -> {
                    long kept = injector.energyStorage().stored() - 10_000;
                    long fee = 12L * ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10);
                    helper.assertValueEqual(byPlace(helper, ledger, Subject.ENERGY_IN), Map.of("pad " + SOURCE_PAD.toShortString(), 50_000L, "block " + injectorAt(helper), 700L),
                            "what came in and from where");
                    helper.assertValueEqual(byPlace(helper, ledger, Subject.ENERGY_OUT), Map.of("pad " + NEAR_PAD.toShortString(), to.stored(), "block " + injectorAt(helper), fee),
                            "what went out and to where");
                    helper.assertValueEqual(sum(ledger, Subject.ENERGY_IN) - sum(ledger, Subject.ENERGY_OUT), kept, "in less out, against what the injector holds more");
                    // A thousand FE and an item are the same work, a thousand thousandths; what goes from pad to pad is work at both.
                    helper.assertValueEqual(byPlace(helper, ledger, Subject.PADS), Map.of(
                            "pad " + SOURCE_PAD.toShortString(), 50_000L,
                            "pad " + NEAR_PAD.toShortString(), to.stored(),
                            "pad " + beside.toShortString(), 50_000L - to.stored(),
                            "pad " + SOURCE_PAD.above().toShortString(), 12_000L,
                            "pad " + NEAR_PAD.above().toShortString(), 12_000L), "what each pad gave and took");

                    helper.assertValueEqual(sum(own, Subject.ENERGY_IN), 50_000 - to.stored() + 700, "what came into the injector itself");
                    helper.assertValueEqual(sum(own, Subject.ENERGY_OUT), fee, "what it paid");
                    helper.assertValueEqual(own.stored().columns(Range.MINUTE, own.now(), 1)[0], injector.energyStorage().stored(), "what it holds");
                })
                .thenSucceed();
    }

    /**
     * FE that leaves an injector by a face of it that gives is out of the network as what it pays is: into a
     * machine beside it, and through a pad on it into a battery, which is one way out and not in and out again.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void whatAnInjectorGivesByItsFacesIsCounted(GameTestHelper helper) {
        ForeignInventories.Battery to = behindAPad(helper, NEAR, new ForeignInventories.Battery(20_000, 0, Integer.MAX_VALUE));
        linkAll(helper, NEAR_PAD);
        EnergyInjectorBlockEntity injector = injector(helper);
        for (RelativeSide side : RelativeSide.values()) {
            injector.sideConfig().set(TransferKind.ENERGY, side, IoMode.OUTPUT);
        }
        BlockPos beside = new BlockPos(2, 2, 3);
        LogicPadTests.pad(helper, beside, Direction.SOUTH);
        PadFace onIt = face(helper, beside, Direction.SOUTH);
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, NEAR_PAD).networkId();
        manager.join(onIt, network);
        link(face(helper, NEAR_PAD), 0, TransferKind.ENERGY, true);
        injector.energyStorage().setEnergy(30_000);

        NetworkLedger ledger = manager.watch(network);
        Ledger own = injector.counting().watch(helper.getLevel(), injector);
        link(onIt, 0, TransferKind.ENERGY, false);
        IEnergyStorage top = door(helper, Capabilities.EnergyStorage.BLOCK, new BlockPos(2, 2, 4), Direction.UP);
        helper.assertValueEqual(top.extractEnergy(3_000, false), 3_000, "the rig: what a machine beside it takes");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    manager.watch(network);
                    injector.counting().watch(helper.getLevel(), injector);
                    helper.assertValueEqual(to.stored(), 20_000L, "the rig: what the battery has");
                })
                .thenExecuteFor(Ledger.SECOND + 2, () -> {
                    manager.watch(network);
                    injector.counting().watch(helper.getLevel(), injector);
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(injector.energyStorage().stored(), 7_000L, "the rig: what the injector has left");
                    helper.assertValueEqual(byPlace(helper, ledger, Subject.ENERGY_OUT), Map.of("pad " + NEAR_PAD.toShortString(), 20_000L, "block " + injectorAt(helper), 3_000L),
                            "what went out and to where");
                    helper.assertValueEqual(byPlace(helper, ledger, Subject.ENERGY_IN), Map.of(), "what came in and from where");
                    helper.assertValueEqual(sum(own, Subject.ENERGY_OUT), 23_000L, "what left the injector itself");
                })
                .thenSucceed();
    }

    private static String injectorAt(GameTestHelper helper) {
        return inRig(helper, injector(helper).getBlockPos()).toShortString();
    }

    /** Where in the rig a block of the world is; {@code helper.relativePos} turns it half round. */
    private static BlockPos inRig(GameTestHelper helper, BlockPos pos) {
        return pos.subtract(helper.absolutePos(BlockPos.ZERO));
    }

    private static void link(PadFace pad, int channel, TransferKind kind, boolean receives) {
        PadChannel link = pad.link(channel, kind);
        link.setRole(receives, !receives);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    /** What each block or pad of a book has, all told. */
    private static Map<String, Long> byPlace(GameTestHelper helper, Ledger ledger, Subject<Subject.Place> subject) {
        Map<String, Long> amounts = new HashMap<>();
        for (Book.Line<Subject.Place> line : ledger.book(subject).lines()) {
            amounts.put((line.what().pad() == null ? "block " : "pad ") + inRig(helper, line.what().at().pos()).toShortString(),
                    line.flow().sum(Range.HOUR, ledger.now()));
        }
        return amounts;
    }

    static long sum(Ledger ledger, Subject<?> subject) {
        Book<?> book = ledger.written(subject);
        return book == null ? 0 : book.total().sum(Range.HOUR, ledger.now());
    }

    /** What each thing of a book has, all told. */
    private static <K> Map<String, Long> byThing(Ledger ledger, Subject<K> subject, Function<K, ?> name) {
        Map<String, Long> amounts = new HashMap<>();
        Book<K> book = ledger.written(subject);
        if (book != null) {
            book.lines().forEach(line -> amounts.put(name.apply(line.what()).toString(), line.flow().known(ledger.now())));
        }
        return amounts;
    }

    // ------------------------------------------------------------------ what a store moves

    /** A vault counts what goes through its doors; a rack that is taken out, one that comes with a charge and a load from the save move nothing. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aVaultCountsItsDoorsAndNotItsRacks(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        BlockPos taken = rig.inside(1, 0, 0);
        BlockPos wall = rig.inside(1, 0, -1).above();
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        StoreRigs.rack(helper, taken, 0);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    Ledger ledger = look(vault);
                    IEnergyStorage in = door(helper, Capabilities.EnergyStorage.BLOCK, rig.crown(), Direction.UP);
                    IEnergyStorage out = door(helper, Capabilities.EnergyStorage.BLOCK, rig.floor(), Direction.EAST);
                    helper.assertValueEqual(in.receiveEnergy(9_000, true), 9_000, "the rig: what would go in");
                    helper.assertValueEqual(in.receiveEnergy(9_000, false), 9_000, "the rig: what goes in");
                    helper.assertValueEqual(out.extractEnergy(2_000, true), 2_000, "the rig: what would come out");
                    helper.assertValueEqual(out.extractEnergy(2_000, false), 2_000, "the rig: what comes out");
                    helper.assertValueEqual(sumNow(ledger, Subject.ENERGY_IN) + " in, " + sumNow(ledger, Subject.ENERGY_OUT) + " out", "9000 in, 2000 out", "what the vault counts");

                    // The way a save comes in: a charge that is there and did not come through a door.
                    CompoundTag saved = vault.saveWithFullMetadata(helper.getLevel().registryAccess());
                    vault.loadWithComponents(saved, helper.getLevel().registryAccess());
                    in.receiveEnergy(5, false);
                    helper.assertValueEqual(sumNow(ledger, Subject.ENERGY_IN), 9_005L, "what came in by the first move after a load");

                    helper.setBlock(wall, Blocks.AIR);
                    helper.setBlock(taken, Blocks.AIR);
                })
                .thenExecuteFor(STANDS, () -> look(rig, FluxVaultBlockEntity.class))
                .thenExecute(() -> {
                    FluxCrystalItem.setEnergy(StoreRigs.rack(helper, taken, 0).crystal(0), 1_234);
                    helper.setBlock(wall, ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteFor(STANDS, () -> look(rig, FluxVaultBlockEntity.class))
                .thenExecute(() -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    Ledger ledger = look(vault);
                    helper.assertValueEqual(vault.held(), 7_005L + 1_234, "the rig: the crystal's charge is the vault's now");
                    helper.assertValueEqual(sumNow(ledger, Subject.ENERGY_IN) + " in, " + sumNow(ledger, Subject.ENERGY_OUT) + " out", "9005 in, 2000 out",
                            "what the vault counts with a rack taken out and a charged one laid");
                })
                .thenSucceed();
    }

    /** A tank counts each fluid by its name at both doors, and a question what it would take is no move. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTankCountsEachFluidThatGoesThrough(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    Ledger ledger = look(tank);
                    IFluidHandler in = door(helper, Capabilities.FluidHandler.BLOCK, rig.crown(), Direction.UP);
                    IFluidHandler out = door(helper, Capabilities.FluidHandler.BLOCK, rig.floor(), Direction.EAST);
                    for (IFluidHandler.FluidAction action : IFluidHandler.FluidAction.values()) {
                        helper.assertValueEqual(in.fill(new FluidStack(Fluids.WATER, 4_000), action), 4_000, "the rig: water in, " + action);
                        helper.assertValueEqual(in.fill(new FluidStack(Fluids.LAVA, 1_500), action), 1_500, "the rig: lava in, " + action);
                    }
                    for (IFluidHandler.FluidAction action : IFluidHandler.FluidAction.values()) {
                        helper.assertValueEqual(out.drain(new FluidStack(Fluids.WATER, 900), action).getAmount(), 900, "the rig: water out, " + action);
                    }
                    Function<FluidStack, Fluid> name = FluidStack::getFluid;
                    Map<String, Long> came = Map.of(Fluids.WATER.toString(), 4_000L, Fluids.LAVA.toString(), 1_500L);
                    Map<String, Long> left = Map.of(Fluids.WATER.toString(), 900L);
                    tank.counting().watch(helper.getLevel().getGameTime() + Ledger.SECOND);
                    helper.assertValueEqual(byThing(ledger, Subject.FLUIDS_IN, name), came, "what came in");
                    helper.assertValueEqual(byThing(ledger, Subject.FLUIDS_OUT, name), left, "what went out");
                    helper.assertValueEqual(ledger.stored().columns(Range.MINUTE, ledger.now(), 1)[0], 4_600L, "what it holds");
                })
                .thenSucceed();
    }

    /** A depot counts each item by its name in the form it went through in; a Crate that is broken or laid with items in it moved none. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aDepotCountsEachItemThatGoesThroughAndNoCrate(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        StoreRigs.crate(helper, rig.inside(0, 0, 2), ItemStack.EMPTY, 0);
        StoreRigs.crate(helper, rig.inside(2, 1, 2), new ItemStack(Items.DIRT), 7);
        rig.lay(HatchKind.ITEM);
        Map<String, Long> came = Map.of("iron_block", 2L, "gold_ingot", 5L);
        Map<String, Long> left = Map.of("iron_nugget", 4L, "iron_ingot", 3L);
        Function<ItemStack, String> name = stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotBlockEntity depot = rig.depot();
                    helper.assertValueEqual(depot.held(), 7L, "the rig: items in the depot");
                    Ledger ledger = look(depot);
                    IItemHandler in = door(helper, Capabilities.ItemHandler.BLOCK, rig.crown(), Direction.UP);
                    IItemHandler out = door(helper, Capabilities.ItemHandler.BLOCK, rig.floor(), Direction.EAST);
                    for (boolean simulate : new boolean[] {true, false}) {
                        helper.assertTrue(ItemHandlerHelper.insertItem(in, new ItemStack(Items.IRON_BLOCK, 2), simulate).isEmpty(), "the rig: iron goes in");
                    }
                    helper.assertTrue(ItemHandlerHelper.insertItem(in, GOLD.copyWithCount(5), false).isEmpty(), "the rig: gold goes in");
                    for (Item form : List.of(Items.IRON_NUGGET, Items.IRON_INGOT)) {
                        rig.hatch(rig.floor()).filter().setStackInSlot(0, StoreRigs.only(form));
                        int some = form == Items.IRON_NUGGET ? 4 : 3;
                        for (boolean simulate : new boolean[] {true, false}) {
                            helper.assertValueEqual(out.extractItem(slotOf(out, form), some, simulate).getCount(), some, "the rig: " + form + " out");
                        }
                    }
                    depot.counting().watch(helper.getLevel().getGameTime() + Ledger.SECOND);
                    helper.assertValueEqual(byThing(ledger, Subject.ITEMS_IN, name), came, "what came in");
                    helper.assertValueEqual(byThing(ledger, Subject.ITEMS_OUT, name), left, "what went out");
                    // 18 ingots less three and four nuggets are 14 ingots and some nuggets, and beside them the gold and the dirt.
                    helper.assertValueEqual(depot.held(), 14L + 5 + 7, "what it holds, a metal in ingots");
                    helper.assertValueEqual(ledger.stored().columns(Range.MINUTE, ledger.now(), 1)[0], 26L, "and what it says it holds");

                    helper.setBlock(rig.inside(2, 1, 2), Blocks.AIR);
                    StoreRigs.crate(helper, rig.inside(1, 0, 0), new ItemStack(Items.COBBLESTONE), 30);
                })
                .thenExecuteFor(STANDS + Ledger.SECOND, () -> look(rig, DepotBlockEntity.class))
                .thenExecute(() -> {
                    Ledger ledger = look(rig.depot());
                    helper.assertValueEqual(rig.depot().held(), 14L + 5 + 30, "the rig: the Crate with dirt is gone and one with cobblestone is there");
                    helper.assertValueEqual(byThing(ledger, Subject.ITEMS_IN, name), came, "what came in with a Crate laid");
                    helper.assertValueEqual(byThing(ledger, Subject.ITEMS_OUT, name), left, "what went out with a Crate broken");
                })
                .thenSucceed();
    }

    private static int slotOf(IItemHandler items, Item item) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                return slot;
            }
        }
        throw new GameTestAssertException("the rig: no " + item + " to take");
    }

    private static <T> T door(GameTestHelper helper, BlockCapability<T, Direction> kind, BlockPos pos, Direction side) {
        T door = helper.getLevel().getCapability(kind, helper.absolutePos(pos), side);
        if (door == null) {
            throw new GameTestAssertException("the rig: no door at " + pos);
        }
        return door;
    }

    /** As an open window does every tick. */
    static <T extends BlockEntity & CountedBlock> Ledger look(T block) {
        if (block.getLevel() instanceof ServerLevel level) {
            return block.counting().watch(level, block);
        }
        throw new GameTestAssertException("the rig: a block in no world");
    }

    private static <T extends StoreBlockEntity> void look(StoreRigs.Store rig, Class<T> type) {
        look(EnergyBalanceTests.at(rig.helper(), rig.controllerPos(), type));
    }

    /** All that went by, the second that is running among it. */
    static long sumNow(Ledger ledger, Subject<?> subject) {
        Book<?> book = ledger.written(subject);
        return book == null ? 0 : book.total().known(ledger.now());
    }

    // ------------------------------------------------------------------ the pads that stand still

    /** Each pad that moves nothing is listed with its reason, what somebody has to see to first; one that works is not. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void aPadThatStandsStillSaysWhy(GameTestHelper helper) {
        Map<BlockPos, StandingPads.Why> wanted = new HashMap<>();
        UUID network = network(helper);
        LinkNetworkManager manager = manager(helper);
        // A pair that works, on the first channel.
        for (int slot = 0; slot < 27; slot++) {
            sender(helper, network, new BlockPos(1, 1, 1), 0).setItem(slot, IRON.copyWithCount(64));
        }
        receiver(helper, network, new BlockPos(3, 1, 1), 0);
        // One with goods for a barrel that is full, and one that redstone holds.
        sender(helper, network, new BlockPos(5, 1, 1), 1).setItem(0, IRON.copyWithCount(3));
        wanted.put(new BlockPos(5, 1, 1), StandingPads.Why.NO_ROOM);
        Container full = receiver(helper, network, new BlockPos(7, 1, 1), 1);
        for (int slot = 0; slot < 27; slot++) {
            full.setItem(slot, GOLD.copyWithCount(64));
        }
        wanted.put(new BlockPos(7, 1, 1), StandingPads.Why.WAITING);
        sender(helper, network, new BlockPos(9, 1, 1), 1).setItem(0, IRON.copyWithCount(3));
        pad(helper, new BlockPos(9, 1, 1)).link(1, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL);
        wanted.put(new BlockPos(9, 1, 1), StandingPads.Why.REDSTONE);
        // Nothing to send, or no more than it leaves there, nobody to send to, nobody who sends.
        sender(helper, network, new BlockPos(1, 1, 4), 2);
        wanted.put(new BlockPos(1, 1, 4), StandingPads.Why.EMPTY);
        sender(helper, network, new BlockPos(5, 1, 7), 2).setItem(0, IRON.copyWithCount(3));
        pad(helper, new BlockPos(5, 1, 7)).link(2, TransferKind.ITEM).setKeep(PadAction.OUT, 3);
        wanted.put(new BlockPos(5, 1, 7), StandingPads.Why.EMPTY);
        receiver(helper, network, new BlockPos(3, 1, 4), 2);
        wanted.put(new BlockPos(3, 1, 4), StandingPads.Why.WAITING);
        sender(helper, network, new BlockPos(5, 1, 4), 3).setItem(0, IRON.copyWithCount(3));
        wanted.put(new BlockPos(5, 1, 4), StandingPads.Why.NO_RECEIVER);
        receiver(helper, network, new BlockPos(7, 1, 4), 4);
        wanted.put(new BlockPos(7, 1, 4), StandingPads.Why.NO_SENDER);
        // Nothing set on it at all, and paused.
        joined(helper, network, new BlockPos(1, 1, 7));
        wanted.put(new BlockPos(1, 1, 7), StandingPads.Why.UNSET);
        sender(helper, network, new BlockPos(3, 1, 7), 0).setItem(0, IRON.copyWithCount(3));
        pad(helper, new BlockPos(3, 1, 7)).setPaused(true);
        wanted.put(new BlockPos(3, 1, 7), StandingPads.Why.PAUSED);

        StandingPads standing = new StandingPads(manager, network);
        standing.look(manager.watch(network));
        helper.assertTrue(standing.standing() == null, "after its first walk it says that it does not know yet, and not that no pad stands still");
        Set<Object> walks = Collections.newSetFromMap(new IdentityHashMap<>());
        helper.startSequence()
                .thenExecuteFor(270, () -> {
                    standing.look(manager.watch(network));
                    if (standing.standing() != null) {
                        walks.add(standing.standing());
                    }
                })
                .thenExecute(() -> helper.assertTrue(walks.size() > 5 && walks.size() <= 14, "a network this small is walked once a second, and was "
                        + walks.size() + " times in 270 ticks"))
                .thenExecute(() -> {
                    Map<BlockPos, StandingPads.Why> found = new HashMap<>();
                    boolean stuck = true;
                    for (StandingPads.Standing pad : found(standing)) {
                        found.put(inRig(helper, pad.pad().at().pos()).north(), pad.why());
                        helper.assertTrue(stuck || !pad.why().stuck(), "what somebody has to see to comes first: " + standing.standing());
                        stuck = pad.why().stuck();
                    }
                    helper.assertValueEqual(text(found), text(wanted), "which pads stand still and why");
                })
                .thenSucceed();
    }

    /** A pad whose block pushes into it sends whenever that block does: who receives there waits, and is not told that nobody sends to it. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void aReceiverOfABlockThatPushesWaitsForIt(GameTestHelper helper) {
        UUID network = network(helper);
        LinkNetworkManager manager = manager(helper);
        sender(helper, network, new BlockPos(1, 1, 1), 0);
        PadChannel pushed = pad(helper, new BlockPos(1, 1, 1)).link(0, TransferKind.ITEM);
        pushed.setRole(false, false);
        pushed.setPush(true);
        receiver(helper, network, new BlockPos(3, 1, 1), 0);
        receiver(helper, network, new BlockPos(5, 1, 1), 1);
        Map<BlockPos, StandingPads.Why> wanted = Map.of(new BlockPos(1, 1, 1), StandingPads.Why.WAITING, new BlockPos(3, 1, 1), StandingPads.Why.WAITING,
                new BlockPos(5, 1, 1), StandingPads.Why.NO_SENDER);
        StandingPads standing = new StandingPads(manager, network);
        helper.startSequence()
                .thenExecuteFor(270, () -> standing.look(manager.watch(network)))
                .thenExecute(() -> {
                    Map<BlockPos, StandingPads.Why> found = new HashMap<>();
                    found(standing).forEach(pad -> found.put(inRig(helper, pad.pad().at().pos()).north(), pad.why()));
                    helper.assertValueEqual(text(found), text(wanted), "which pads stand still and why, where a block pushes on the first channel");
                })
                .thenSucceed();
    }

    /** An empty injector holds up every pad but those that send FE, and a storage system that is off its own. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void anEmptyInjectorAndASystemThatIsOffAreReasonsToo(GameTestHelper helper) {
        Map<BlockPos, StandingPads.Why> wanted = new HashMap<>();
        UUID network = network(helper);
        LinkNetworkManager manager = manager(helper);
        injector(helper).energyStorage().setEnergy(0);
        sender(helper, network, new BlockPos(1, 1, 1), 0).setItem(0, IRON.copyWithCount(3));
        wanted.put(new BlockPos(1, 1, 1), StandingPads.Why.NO_POWER);
        StandInSystem system = new StandInSystem(1_000);
        system.on = false;
        behindAPad(helper, new BlockPos(3, 1, 1), new StandInSystem.WayIn(system));
        manager.join(pad(helper, new BlockPos(3, 1, 1)), network);
        link(pad(helper, new BlockPos(3, 1, 1)), 0, TransferKind.ITEM, true);
        wanted.put(new BlockPos(3, 1, 1), StandingPads.Why.SYSTEM_OFF);
        receiver(helper, network, new BlockPos(9, 1, 1), 0);
        wanted.put(new BlockPos(9, 1, 1), StandingPads.Why.WAITING);
        behindAPad(helper, new BlockPos(5, 1, 1), new ForeignInventories.Battery(1_000, 1_000, 1_000));
        behindAPad(helper, new BlockPos(7, 1, 1), new ForeignInventories.Battery(1_000, 1_000, 1_000));
        for (int x : new int[] {5, 7}) {
            manager.join(pad(helper, new BlockPos(x, 1, 1)), network);
            link(pad(helper, new BlockPos(x, 1, 1)), 1, TransferKind.ENERGY, x == 7);
        }
        wanted.put(new BlockPos(5, 1, 1), StandingPads.Why.NO_ROOM);
        wanted.put(new BlockPos(7, 1, 1), StandingPads.Why.WAITING);
        StandingPads standing = new StandingPads(manager, network);
        helper.startSequence()
                .thenExecuteFor(270, () -> standing.look(manager.watch(network)))
                .thenExecute(() -> {
                    Map<BlockPos, StandingPads.Why> found = new HashMap<>();
                    found(standing).forEach(pad -> found.put(inRig(helper, pad.pad().at().pos()).north(), pad.why()));
                    helper.assertValueEqual(text(found), text(wanted), "which pads stand still and why");
                })
                .thenSucceed();
    }

    /** Less FE than one item costs moves none, though there is some; of a fluid it still moves a little. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void lessThanTheLeastMoveCostsIsNoPower(GameTestHelper helper) {
        UUID network = network(helper);
        LinkNetworkManager manager = manager(helper);
        injector(helper).energyStorage().setEnergy(ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10) - 1);
        sender(helper, network, new BlockPos(1, 1, 1), 0).setItem(0, IRON.copyWithCount(3));
        receiver(helper, network, new BlockPos(3, 1, 1), 0);
        for (int x : new int[] {5, 7}) {
            behindAPad(helper, new BlockPos(x, 1, 1), new ForeignInventories.Tanks(1_000, new FluidStack(Fluids.WATER, 1_000)));
            manager.join(pad(helper, new BlockPos(x, 1, 1)), network);
            link(pad(helper, new BlockPos(x, 1, 1)), 1, TransferKind.FLUID, x == 7);
        }
        StandingPads standing = new StandingPads(manager, network);
        helper.startSequence()
                .thenExecuteFor(270, () -> standing.look(manager.watch(network)))
                .thenExecute(() -> {
                    Map<BlockPos, StandingPads.Why> found = new HashMap<>();
                    found(standing).forEach(pad -> found.put(inRig(helper, pad.pad().at().pos()).north(), pad.why()));
                    helper.assertValueEqual(text(found), text(Map.of(
                            new BlockPos(1, 1, 1), StandingPads.Why.NO_POWER, new BlockPos(3, 1, 1), StandingPads.Why.WAITING,
                            new BlockPos(5, 1, 1), StandingPads.Why.NO_ROOM, new BlockPos(7, 1, 1), StandingPads.Why.WAITING)), "which pads stand still and why");
                })
                .thenSucceed();
    }

    /** One that sends every fifteen seconds leaves the pad it sends to idle for as long: neither stands still. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void aReceiverOfASlowSenderDoesNotStandStill(GameTestHelper helper) {
        UUID network = network(helper);
        LinkNetworkManager manager = manager(helper);
        Container from = sender(helper, network, new BlockPos(1, 1, 1), 0);
        pad(helper, new BlockPos(1, 1, 1)).link(0, TransferKind.ITEM).setDelay(300);
        for (int slot = 0; slot < 27; slot++) {
            from.setItem(slot, IRON.copyWithCount(64));
        }
        Container to = receiver(helper, network, new BlockPos(3, 1, 1), 0);
        StandingPads standing = new StandingPads(manager, network);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    manager.watch(network);
                    helper.assertTrue(!to.isEmpty(), "the rig: it sends");
                })
                .thenExecuteFor(270, () -> standing.look(manager.watch(network)))
                .thenExecute(() -> helper.assertValueEqual(found(standing).toString(), "[]", "which pads stand still between two sends"))
                .thenSucceed();
    }

    /** A pad at the edge of what is loaded, whose block is in the chunk beyond: that is why, and not that its block is empty. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aPadWhoseBlockIsNotLoadedSaysSo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -73_000, -71_200);
        PadFace[] pads = new PadFace[2];
        StandingPads[] standing = new StandingPads[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    for (int one = 0; one < 2; one++) {
                        BlockPos plate = chunk.at(one == 0 ? 15 : 12, 100, 4);
                        level.setBlock(plate.east(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
                        pads[one] = PadStateTests.padAt(level, plate, Direction.EAST);
                    }
                    UUID network = manager.join(pads[0], null);
                    manager.join(pads[1], network);
                    link(pads[0], 0, TransferKind.ITEM, false);
                    link(pads[1], 0, TransferKind.ITEM, true);
                    standing[0] = new StandingPads(manager, network);
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the chunk beyond is away"))
                .thenExecuteFor(270, () -> standing[0].look(manager.watch(pads[0].networkId())))
                .thenExecute(() -> {
                    Map<Integer, StandingPads.Why> found = new TreeMap<>();
                    found(standing[0]).forEach(pad -> found.put(pad.pad().at().pos().getX() & 15, pad.why()));
                    helper.assertValueEqual(found.get(15), StandingPads.Why.UNLOADED, "why the pad at the edge stands still, of " + found);
                    helper.assertTrue(!chunk.isNextThere(), "looking for the reason loaded the chunk beyond");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    private static List<StandingPads.Standing> found(StandingPads standing) {
        List<StandingPads.Standing> found = standing.standing();
        if (found == null) {
            throw new GameTestAssertException("after all that time it still does not know which pads stand still");
        }
        return found;
    }

    private static String text(Map<BlockPos, StandingPads.Why> pads) {
        Map<String, StandingPads.Why> sorted = new TreeMap<>();
        pads.forEach((pos, why) -> sorted.put(pos.toShortString(), why));
        return sorted.toString();
    }

    /** A network with a full injector and nothing else on it. */
    static UUID network(GameTestHelper helper) {
        barrel(helper, new BlockPos(9, 1, 8));
        PadFace first = pad(helper, new BlockPos(9, 1, 8));
        linkAll(helper, first);
        UUID network = first.networkId();
        manager(helper).leave(first);
        return network;
    }

    /** The pad on the barrel at a place. */
    static PadFace pad(GameTestHelper helper, BlockPos barrel) {
        return face(helper, barrel.south());
    }

    static Container joined(GameTestHelper helper, UUID network, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof Container there) {
            return there;
        }
        Container barrel = barrel(helper, pos);
        manager(helper).join(pad(helper, pos), network);
        return barrel;
    }

    static Container sender(GameTestHelper helper, UUID network, BlockPos pos, int channel) {
        Container barrel = joined(helper, network, pos);
        link(pad(helper, pos), channel, TransferKind.ITEM, false);
        return barrel;
    }

    static Container receiver(GameTestHelper helper, UUID network, BlockPos pos, int channel) {
        Container barrel = joined(helper, network, pos);
        link(pad(helper, pos), channel, TransferKind.ITEM, true);
        return barrel;
    }

    // ------------------------------------------------------------------ what it costs

    /**
     * With nobody looking a move makes no object for the count and none while somebody does, as long as
     * the same thing goes by; and a network at rest costs the same whether it is looked at or not.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void countingMakesNoGarbage(GameTestHelper helper) {
        Counting<Ledger> counting = Counting.ofBlock();
        helper.assertValueEqual(allocated(() -> counting.open(100)), 0L, "bytes a move makes while nobody looks");
        Ledger ledger = counting.watch(100);
        Book<ItemStack> book = ledger.book(Subject.ITEMS);
        Book.Line<?>[] last = {book.add(null, IRON, ITEMS, 1)};
        helper.assertValueEqual(allocated(() -> last[0] = counting.open(100).book(Subject.ITEMS).add(last[0], IRON, ITEMS, 1)), 0L,
                "bytes a move makes while somebody looks");

        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ForeignInventoryTests.send(helper, TransferKind.ITEM);
        UUID network = face(helper, SOURCE_PAD).networkId();
        LinkNetworkManager manager = manager(helper);
        long[] time = {helper.getLevel().getGameTime()};
        long unseen = allocated(() -> manager.passNow(network, time[0]));
        manager.watch(network);
        long seen = allocated(() -> manager.passNow(network, time[0]));
        helper.assertValueEqual(seen, unseen, "bytes a pass over a network at rest makes while it is looked at, against those with nobody looking");
        helper.assertTrue(manager.watch(network).written(Subject.ITEMS) == null, "and nothing is written down of it");
        helper.succeed();
    }

    /** The least one of these makes: another thread and the first calls make some that are not its own. */
    private static long allocated(Runnable run) {
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().threadId();
        long least = Long.MAX_VALUE;
        for (int round = 0; round < 50; round++) {
            long before = threads.getThreadAllocatedBytes(thread);
            for (int call = 0; call < 100; call++) {
                run.run();
            }
            least = Math.min(least, threads.getThreadAllocatedBytes(thread) - before);
        }
        return least / 100;
    }

    /** What a move costs in the four ways it can be counted, and what a full ledger weighs: a reading, {@code [perf]}. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatCountingCosts(GameTestHelper helper) {
        Counting<Ledger> nobody = Counting.ofBlock();
        Counting<Ledger> counting = Counting.ofBlock();
        long time = 1_000;
        Ledger ledger = counting.watch(time);
        ItemStack named = new ItemStack(Items.DIAMOND_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        // As a send has them: another stack each time, not the one the line was opened with.
        ItemStack[] same = {IRON.copyWithCount(64), IRON.copyWithCount(64)};
        ItemStack[] sameNamed = {named.copy(), named.copy()};
        ItemStack[] turns = {IRON.copyWithCount(64), GOLD.copyWithCount(64)};
        Book.Line<?>[] last = new Book.Line<?>[1];
        double unseen = nanos(call -> nobody.open(time));
        double hit = nanos(call -> last[0] = counting.open(time).book(Subject.ITEMS).add(last[0], same[call & 1], ITEMS, 64));
        double hitNamed = nanos(call -> last[0] = counting.open(time).book(Subject.ITEMS).add(last[0], sameNamed[call & 1], ITEMS, 64));
        double miss = nanos(call -> last[0] = counting.open(time).book(Subject.ITEMS).add(last[0], turns[call & 1], ITEMS, 64));
        double missNamed = nanos(call -> last[0] = counting.open(time).book(Subject.ITEMS).add(null, sameNamed[call & 1], ITEMS, 64));
        ActualGenerators.LOGGER.info("[perf] counting one move: {} ns while nobody looks; while somebody does {} ns for the same item again, {} ns with a name on it;"
                        + " looked up {} ns, {} ns with a name on it",
                one(unseen), one(hit), one(hitNamed), one(miss), one(missNamed));
        helper.assertTrue(hit < 1_000 && unseen < 200, "counting a move again costs " + hit + " ns and not counting one " + unseen);

        Ledger small = Counting.ofBlock().watch(time);
        small.holds(1);
        int room = ServerConfig.tuning().statisticsThings();
        Ledger depot = Counting.ofBlock().watch(time);
        Ledger network = Counting.ofBlock().watch(time);
        for (int thing = 0; thing < room + 1; thing++) {
            depot.book(Subject.ITEMS_IN).add(null, thing(thing), -1, 1);
            depot.book(Subject.ITEMS_OUT).add(null, thing(thing), -1, 1);
            network.book(Subject.ITEMS).add(null, thing(thing), thing % 16, 1);
        }
        for (int place = 0; place < 200; place++) {
            Subject.Place pad = Subject.Place.of(GlobalPos.of(helper.getLevel().dimension(), new BlockPos(place, 0, 0)));
            network.book(Subject.PADS).add(null, pad, -1, 1);
        }
        ActualGenerators.LOGGER.info("[perf] what is counted takes {} KB for a store nothing went through, {} KB for a Depot with {} items in and as many out,"
                        + " {} KB for a network with {} items and 200 pads",
                small.weight() / 1024, depot.weight() / 1024, room, network.weight() / 1024, room);
        helper.succeed();
    }

    /** What a whole send costs with nobody looking, looked at and with the setting on: a reading, {@code [perf]}. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatASendCostsCounted(GameTestHelper helper) {
        Container from = barrel(helper, SOURCE);
        Container to = barrel(helper, NEAR);
        for (int slot = 0; slot < 27; slot++) {
            from.setItem(slot, IRON.copyWithCount(64));
        }
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel out = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM);
        out.setRole(false, true);
        face(helper, NEAR_PAD).link(ITEMS, TransferKind.ITEM).setRole(true, false);
        List<PadFace> receivers = List.of(face(helper, NEAR_PAD));
        IItemHandler source = new InvWrapper(from);
        NetworkLedger ledger = manager(helper).watch(face(helper, SOURCE_PAD).networkId());
        double[] best = new double[2];
        // By turns, so a machine that slows down slows both.
        Arrays.fill(best, Double.MAX_VALUE);
        for (int round = 0; round < 40; round++) {
            for (int counted = 0; counted < 2; counted++) {
                NetworkLedger into = counted == 0 ? null : ledger;
                long start = System.nanoTime();
                for (int send = 0; send < 500; send++) {
                    if (LinkTransfer.moveItems(out, out.distribution(PadAction.OUT), source, receivers, ITEMS, 4, new LinkTransfer.PassRefusals(), into) != 4) {
                        throw new GameTestAssertException("the rig: a send of four moves four");
                    }
                    to.setItem(0, ItemStack.EMPTY);
                    from.getItem(0).setCount(64);
                }
                best[counted] = Math.min(best[counted], (System.nanoTime() - start) / 500.0);
            }
        }
        ActualGenerators.LOGGER.info("[perf] a send of four items: {} ns with nobody looking, {} ns counted, whoever it is counted for", one(best[0]), one(best[1]));
        helper.assertTrue(best[1] < best[0] * 2 + 1_000, "a counted send costs " + best[1] + " ns and an uncounted one " + best[0]);
        helper.succeed();
    }

    static double nanos(IntConsumer call) {
        double best = Double.MAX_VALUE;
        for (int round = 0; round < 60; round++) {
            long start = System.nanoTime();
            for (int n = 0; n < 20_000; n++) {
                call.accept(n);
            }
            best = Math.min(best, (System.nanoTime() - start) / 20_000.0);
        }
        return best;
    }

    static String one(double value) {
        return String.format(Locale.ROOT, value < 10 ? "%.1f" : "%.0f", value);
    }
}
