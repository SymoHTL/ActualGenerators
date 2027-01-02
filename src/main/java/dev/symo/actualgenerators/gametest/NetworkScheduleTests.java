package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.FAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.FAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * Which networks a tick looks at: only those that have something to do in it.
 *
 * <p>Two things could go wrong. A network looked at in every tick costs as much as if there were no list of who waits for
 * what, and nobody would see it. One that fell out of the list never sends again until somebody touches a pad of it. The
 * random play of {@code RandomPadTests} asks {@link LinkNetworkManager#wrongSchedule()} after every tick as well.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NetworkScheduleTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos STORE = new BlockPos(2, 3, 0);
    private static final int WATCHED = 120;

    private NetworkScheduleTests() {
    }

    /** A network with nothing to move is looked at when its sender is tried again and in no tick between, and at once when a pad changes. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aNetworkWithNothingToMoveIsLeftOutOfTheTick(GameTestHelper helper) {
        int idle = ServerConfig.valueOr(ServerConfig.LINK_IDLE_INTERVAL_TICKS, 40);
        LinkNetworkManager manager = manager(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel sender = items(helper, SOURCE_PAD);
        sender.setRole(false, true);
        sender.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, NEAR_PAD).setRole(true, false);
        UUID network = face(helper, SOURCE_PAD).networkId();
        Set<Long> looks = new HashSet<>();
        helper.startSequence()
                .thenIdle(85)
                .thenExecuteFor(WATCHED, () -> looks.add(manager.nextLookAt(network)))
                // The sender's Delay is over and its next look still some way off: only a wake makes it send now.
                .thenWaitUntil(() -> assertOnlyAWakeMakesItLook(helper, network))
                .thenExecute(() -> {
                    helper.assertTrue(looks.size() <= WATCHED / idle + 2, "a network with nothing to move was looked at " + looks.size()
                            + " times in " + WATCHED + " ticks, its sender is tried every " + idle);
                    helper.assertTrue(looks.size() >= 2, "the rig: the network was not looked at in " + WATCHED + " ticks");
                    if (helper.getBlockEntity(SOURCE) instanceof Container source) {
                        source.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
                    }
                    long left = manager.nextLookAt(network) - helper.getLevel().getGameTime();
                    helper.assertTrue(left > 3, "the rig: the network is looked at by itself in " + left + " ticks");
                    sender.setAmount(8);
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 8,
                        "a pad that was just set up differently is tried in the next tick: its barrel's cobblestone is at the other end"))
                .thenSucceed();
    }

    /** The next look of a network whose one sender has long had nothing to move is some ticks off, and its Delay without an upgrade is over. */
    static void assertOnlyAWakeMakesItLook(GameTestHelper helper, UUID network) {
        long left = manager(helper).nextLookAt(network) - helper.getLevel().getGameTime();
        helper.assertTrue(left > 3 && left < 18, "the rig: the network is looked at by itself in " + left + " ticks");
    }

    /**
     * Pads that are loaded in one tick send in ticks of their own, each within its Delay: a server that had started sent everything of a
     * base in every twentieth tick, and nothing in the others.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void padsThatWereLoadedTogetherDoNotSendTogether(GameTestHelper helper) {
        DeepSlots store = tenSendersTo(helper, new DeepSlots(1, 100_000, false));
        // The game does this in the tick after, before a network is looked at.
        senders().forEach(at -> Saves.reload(helper, at).onLoad());
        int delay = items(helper, senders().getFirst()).delayTicks();
        Set<Long> ticks = new HashSet<>();
        long[] had = new long[1];
        helper.startSequence()
                .thenExecuteFor(delay, () -> {
                    if (store.total() != had[0]) {
                        ticks.add(helper.getLevel().getGameTime());
                        had[0] = store.total();
                    }
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    long sent = items(helper, senders().getFirst()).amount();
                    helper.assertTrue(store.total() >= senders().size() * sent, "only " + store.total() + " items have arrived "
                            + delay + " ticks after ten pads were loaded that send " + sent + " every " + delay);
                    assertInGroups(helper, ticks, "ten pads that were loaded together sent");
                })
                .thenSucceed();
    }

    /** Whoever sets a pad by a Config Card sees it send in the next tick, as after a setting made by hand, also one that has only stood since it was loaded. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void padsSetByACardSendAtOnce(GameTestHelper helper) {
        DeepSlots store = tenSendersTo(helper, new DeepSlots(1, 100_000, false));
        // With a long wait: that is the one from a send to the next, and none has gone out yet.
        items(helper, senders().getFirst()).setDelay(300);
        PadSnapshot card = PadSnapshot.of(face(helper, senders().getFirst()));
        senders().forEach(at -> items(helper, at).setRole(false, false));
        items(helper, senders().getFirst()).setDelay(0);
        senders().forEach(at -> Saves.reload(helper, at));
        helper.startSequence()
                .thenIdle(items(helper, senders().getFirst()).delayTicks() + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(store.total(), 0L, "the rig: items sent by pads that do not send");
                    senders().forEach(at -> card.applyTo(face(helper, at), null, false));
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(store.total() >= (long) senders().size() * items(helper, senders().getFirst()).amount(),
                        "two ticks after ten pads were set by a card only " + store.total() + " items have arrived"))
                .thenSucceed();
    }

    /** One that waits for a signal sends with the first pulse after a load, however short: a loop that is fed by what comes of it stood still after it. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void padsThatWereLoadedSendWithTheirFirstPulse(GameTestHelper helper) {
        pulsedAfterALoad(helper, false);
    }

    /** And however soon: an observer that saw the machine done in the very next tick pulses once. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void padsThatWereLoadedSendWithAPulseInTheNextTick(GameTestHelper helper) {
        pulsedAfterALoad(helper, true);
    }

    private static void pulsedAfterALoad(GameTestHelper helper, boolean atOnce) {
        DeepSlots store = tenSendersTo(helper, new DeepSlots(1, 100_000, false));
        senders().forEach(at -> items(helper, at).setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL));
        senders().forEach(at -> Saves.reload(helper, at));
        helper.startSequence()
                .thenIdle(atOnce ? 1 : items(helper, senders().getFirst()).delayTicks() + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(store.total(), 0L, "the rig: items sent without a signal");
                    senders().forEach(at -> helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    senders().forEach(at -> helper.setBlock(at.above(), Blocks.AIR));
                    helper.assertTrue(store.total() >= (long) senders().size() * items(helper, senders().getFirst()).amount(),
                            "ten pads that were loaded sent " + store.total() + " items with a pulse of two ticks");
                })
                .thenSucceed();
    }

    /**
     * Pads with nowhere to put a thing rest the longest, and those of each channel look again in a tick of its own: a network that was woken
     * has all of them look in one tick, and that went on every forty ticks for as long as the stores were full.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void channelsThatRestDoNotLookTogether(GameTestHelper helper) {
        ticksOfTenThatRest(helper, 10, ticks -> assertInGroups(helper, ticks, "pads on ten channels in front of a full store looked"));
    }

    /** Not all in one tick, and not in any tick either: each group begins as many ticks after the last one, or none is spared its cold start. */
    private static void assertInGroups(GameTestHelper helper, Set<Long> ticks, String who) {
        helper.assertTrue(ticks.size() > 1, who + " in one tick");
        helper.assertValueEqual(ticks.stream().map(tick -> tick % PadChannel.GROUP_TICKS).distinct().count(), 1L,
                who + " in the ticks " + ticks + ", which are not all a group apart: how many kinds of them");
    }

    /** The pads of one channel go on looking in one tick, where what the store refused the first is not asked again for the others. */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void padsOfAChannelThatRestLookTogether(GameTestHelper helper) {
        ticksOfTenThatRest(helper, 1, ticks -> helper.assertValueEqual(ticks.size(), 1,
                "ticks of forty in which ten pads on one channel looked at a full store"));
    }

    private static void ticksOfTenThatRest(GameTestHelper helper, int channels, Consumer<Set<Long>> check) {
        int idle = ServerConfig.valueOr(ServerConfig.LINK_IDLE_INTERVAL_TICKS, 40);
        DeepSlots full = tenSendersTo(helper, new DeepSlots(1, 100_000, false));
        full.room = 0;
        for (int index = 0; index < senders().size(); index++) {
            items(helper, senders().get(index)).setRole(false, false);
            PadChannel out = face(helper, senders().get(index)).link(index % channels, TransferKind.ITEM);
            out.setRole(false, true);
            out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            face(helper, STORE.south()).link(index % channels, TransferKind.ITEM).setRole(true, false);
        }
        Set<Long> ticks = new HashSet<>();
        full.whenOffered = () -> ticks.add(helper.getLevel().getGameTime());
        UUID network = face(helper, senders().getFirst()).networkId();
        helper.startSequence()
                .thenIdle(4 * idle)
                .thenExecute(() -> {
                    ticks.clear();
                    manager(helper).wake(network);
                })
                // No pad looks again before its own wait is over, woken or not.
                .thenIdle(items(helper, senders().getFirst()).delayTicks() + 1)
                .thenExecute(() -> helper.assertTrue(!ticks.isEmpty(), "a network that was woken has its pads look once their own wait is over"))
                .thenIdle(2 * idle)
                .thenExecute(ticks::clear)
                .thenIdle(idle)
                .thenExecute(() -> check.accept(ticks))
                .thenSucceed();
    }

    /** Ten barrels of cobblestone whose pads all send into that store, every one set up and linked in this tick. */
    private static DeepSlots tenSendersTo(GameTestHelper helper, DeepSlots store) {
        behindAPad(helper, STORE, store);
        for (BlockPos at : senders()) {
            barrel(helper, at.north()).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        }
        linkAll(helper, Stream.concat(senders().stream(), Stream.of(STORE.south())).toArray(BlockPos[]::new));
        for (BlockPos at : senders()) {
            items(helper, at).setRole(false, true);
            items(helper, at).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        }
        items(helper, STORE.south()).setRole(true, false);
        return store;
    }

    private static List<BlockPos> senders() {
        return IntStream.range(0, 10).mapToObj(index -> new BlockPos(index % 5, 1, index < 5 ? 1 : 3)).toList();
    }

    /**
     * A pad that reads what its block holds hears of a change there at once: the chest tells the blocks beside it, as it tells a
     * comparator, and the network does not wait for its next look. Everybody else's pads pass that over.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aPadThatReadsAStockHearsOfAChangeInTheNextTick(GameTestHelper helper) {
        Container barrel = barrel(helper, SOURCE);
        helper.setBlock(NEAR, Blocks.STONE);
        pad(helper, NEAR_PAD, Direction.NORTH);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel sender = face(helper, SOURCE_PAD).link(0, TransferKind.REDSTONE);
        sender.setRole(false, true);
        sender.setSignalSource(SignalSource.STOCK);
        sender.setKeep(64);
        face(helper, NEAR_PAD).link(0, TransferKind.REDSTONE).setRole(true, false);
        UUID network = face(helper, SOURCE_PAD).networkId();
        helper.startSequence()
                .thenIdle(10)
                .thenWaitUntil(() -> isNotDueFor(helper, network, 10))
                .thenExecute(() -> {
                    helper.assertValueEqual(face(helper, NEAR_PAD).signalOut(), 0, "the rig: an empty barrel is level zero");
                    barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 32));
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(face(helper, NEAR_PAD).signalOut(), 8,
                        "the level two ticks after 32 of 64 were put into the barrel, long before the network's next look"))
                .thenSucceed();
    }

    /**
     * Pads that go from a network at rest: its middle is told {@link LinkNetworkManager#SETTLE_TICKS} later, although the network
     * had no other reason to be looked at by then.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void aPadThatWentIsToldOfInTimeOnANetworkAtRest(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        UUID network = face(helper, SOURCE_PAD).networkId();
        helper.startSequence()
                .thenIdle(LinkNetworkManager.SETTLE_TICKS + 10)
                .thenWaitUntil(() -> isNotDueFor(helper, network, LinkNetworkManager.SETTLE_TICKS + 5))
                .thenExecute(() -> {
                    manager.quietly(() -> manager.leave(face(helper, NEAR_PAD)));
                    check(manager, "after a pad went from a network at rest");
                })
                .thenIdle(LinkNetworkManager.SETTLE_TICKS + 1)
                .thenExecute(() -> {
                    Vec3 left = Vec3.atCenterOf(helper.absolutePos(SOURCE_PAD));
                    Vec3 told = face(helper, SOURCE_PAD).networkCenter();
                    helper.assertTrue(told.distanceTo(left) < 0.01, "the pad that is left takes " + told
                            + " for the middle, which is its own place, " + left);
                })
                .thenSucceed();
    }

    /**
     * A pass goes to the senders whose time has come and looks at no other: a thousand that wait cost it a thousand looks in every tick. The
     * clock of one that waits is set back here behind the network's back, which would have it send at once if it were asked. In a batch of its
     * own, since {@code wrongSchedule} finds just that, whoever asks.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400, batch = "a_clock_set_back")
    public static void aSenderThatWaitsIsNotLookedAt(GameTestHelper helper) {
        Container waits = barrel(helper, SOURCE);
        Container busy = barrel(helper, FAR);
        Container into = barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD, FAR_PAD);
        PadChannel waiting = face(helper, SOURCE_PAD).link(0, TransferKind.ITEM);
        PadChannel sending = face(helper, FAR_PAD).link(0, TransferKind.ITEM);
        for (PadChannel link : List.of(waiting, sending)) {
            link.setRole(false, true);
            link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            link.setAmount(1);
        }
        waiting.setDelay(300);
        face(helper, NEAR_PAD).link(0, TransferKind.ITEM).setRole(true, false);
        waits.setItem(0, new ItemStack(Items.DIAMOND, 64));
        busy.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        int[] seen = {0};
        helper.startSequence()
                // In the tick after they were laid the pads are looked at once more, and the pass that comes next asks everybody anew: the second send of the busy one.
                .thenWaitUntil(() -> helper.assertTrue(into.countItem(Items.DIAMOND) == 1 && into.countItem(Items.COBBLESTONE) >= 2, "the rig: both have sent"))
                .thenExecute(() -> {
                    seen[0] = into.countItem(Items.COBBLESTONE);
                    waiting.sentAt(helper.getLevel().getGameTime() - 1_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(into.countItem(Items.COBBLESTONE) >= seen[0] + 2, "the rig: the network goes on sending"))
                .thenExecute(() -> {
                    helper.assertValueEqual(into.countItem(Items.DIAMOND), 1, "what came from the sender that waits for 300 ticks, and was looked at before");
                    waiting.setDelay(299);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(into.countItem(Items.DIAMOND), 2, "what came once a setting of it was changed"))
                .thenSucceed();
    }

    /**
     * A machine that takes a whole stack at once and has room for no more was full at every other try of its pad, which then rested for
     * forty ticks at any tier: it stood still for more than half of the time.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aMachineThatTakesAStackAtATimeIsNeverShortOfOne(GameTestHelper helper) {
        int every = 8;
        int sets = 30;
        Container from = barrel(helper, SOURCE);
        barrel(helper, NEAR);
        ItemStackHandler machine = ForeignInventories.install(helper, NEAR, new ItemStackHandler(1));
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadFace pad = face(helper, SOURCE_PAD);
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.NETHERITE_TIER_UPGRADE.get()));
        PadChannel out = pad.link(0, TransferKind.ITEM);
        out.setRole(false, true);
        out.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, NEAR_PAD).link(0, TransferKind.ITEM).setRole(true, false);
        int[] done = new int[1];
        int[] atWork = new int[1];
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(machine.getStackInSlot(0).getCount(), 64, "the rig: what the machine has to begin with"))
                .thenExecuteFor(every * sets, () -> {
                    for (int slot = 0; slot < from.getContainerSize(); slot++) {
                        from.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                    }
                    atWork[0]--;
                    if (atWork[0] <= 0 && machine.getStackInSlot(0).getCount() == 64) {
                        machine.extractItem(0, 64, false);
                        atWork[0] = every;
                        done[0]++;
                    }
                })
                .thenExecute(() -> helper.assertTrue(done[0] >= sets * 9 / 10, "a machine that takes a stack every " + every + " ticks got "
                        + done[0] + " of " + sets + " from a Netherite pad"))
                .thenSucceed();
    }

    /** A sender that found nothing for a while lies quiet for two seconds, unless its network is woken, as by any change to the block beside a pad. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aSenderThatLiesQuietIsTriedOnceItsNetworkIsWoken(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        Container from = barrel(helper, SOURCE);
        Container into = barrel(helper, NEAR);
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadChannel sending = face(helper, SOURCE_PAD).link(0, TransferKind.ITEM);
        sending.setRole(false, true);
        sending.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, NEAR_PAD).link(0, TransferKind.ITEM).setRole(true, false);
        UUID network = face(helper, SOURCE_PAD).networkId();
        helper.startSequence()
                .thenIdle(90)
                .thenWaitUntil(() -> {
                    // It was tried more than its Delay of 20 ticks ago, and the 40 it lies quiet for are not over.
                    long left = manager.nextLookAt(network) - helper.getLevel().getGameTime();
                    helper.assertTrue(left > 5 && left < 18, "the rig: the network lies quiet, and is looked at in " + left);
                })
                .thenExecute(() -> {
                    from.setItem(0, new ItemStack(Items.DIAMOND));
                    face(helper, SOURCE_PAD).wakeNetwork();
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertValueEqual(into.countItem(Items.DIAMOND), 1, "what came of a sender that lay quiet, three ticks after the network was woken"))
                .thenSucceed();
    }

    /**
     * A time wand, a tick torch or a bottle of time calls a machine's own tick many times within one tick of the world. A pad has no tick
     * of its own: it moves what its tier moves, and a machine that is hurried and uses no more than that is never short of work, nor full.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aFurnaceHurriedByATimeWandIsKeptFedAndEmptied(GameTestHelper helper) {
        BlockPos furnace = new BlockPos(3, 2, 3);
        Container ore = barrel(helper, SOURCE);
        Container into = barrel(helper, FAR);
        helper.setBlock(furnace, Blocks.FURNACE);
        pad(helper, furnace.above(), Direction.DOWN);
        pad(helper, furnace.below(), Direction.UP);
        linkAll(helper, face(helper, SOURCE_PAD), face(helper, FAR_PAD), face(helper, furnace.above(), Direction.DOWN), face(helper, furnace.below(), Direction.UP));
        for (int slot = 0; slot < ore.getContainerSize(); slot++) {
            ore.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        ((Container) helper.getBlockEntity(furnace)).setItem(1, new ItemStack(Items.COAL_BLOCK, 64));
        joins(face(helper, SOURCE_PAD), 0, false, true);
        joins(face(helper, furnace.above(), Direction.DOWN), 0, true, false);
        joins(face(helper, furnace.below(), Direction.UP), 1, false, true);
        joins(face(helper, FAR_PAD), 1, true, false);
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (++ticks[0] <= 400) {
                // With the tick of the world 256: 1.28 items a tick, where a pad with an Iron Upgrade moves 2.
                Hurried.tick(helper.getLevel(), helper.absolutePos(furnace), 255, () -> { });
            }
        });
        helper.startSequence()
                .thenIdle(400)
                .thenExecute(() -> {
                    int made = into.countItem(Items.STONE);
                    helper.assertTrue(made >= 440, "a furnace that could smelt 512 in 400 ticks got " + made + " into the chest");
                })
                .thenSucceed();
    }

    /** A pad with an Iron Upgrade that puts in or takes out on a channel, whatever the redstone. */
    private static void joins(PadFace pad, int channel, boolean in, boolean out) {
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.IRON_TIER_UPGRADE.get()));
        PadChannel link = pad.link(channel, TransferKind.ITEM);
        link.setRole(in, out);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    private static void isNotDueFor(GameTestHelper helper, UUID network, int ticks) {
        long wait = manager(helper).nextLookAt(network) - helper.getLevel().getGameTime();
        helper.assertTrue(wait > ticks, "the rig: the network is looked at again in " + wait + " ticks, never later than " + ticks);
    }

    /** Networks come, are given pads, lose them and are deleted: in every tick each one there is waits for one look, and no other does. */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void everyNetworkWaitsForOneLookAndADeletedOneForNone(GameTestHelper helper) {
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "ag-schedule", 0);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        List<UUID> made = new ArrayList<>();
        int[] tick = {0};
        helper.startSequence()
                .thenExecuteFor(200, () -> {
                    check(manager, "after tick " + tick[0]);
                    int step = tick[0]++ % 20;
                    if (step == 0) {
                        made.add(manager.create("ag schedule " + tick[0], Level.OVERWORLD, owner));
                    } else if (step == 3) {
                        // Many at once, as a Config Card does it: the pads are told of the middle later.
                        manager.quietly(() -> {
                            manager.join(face(helper, SOURCE_PAD), made.getLast(), owner);
                            manager.join(face(helper, NEAR_PAD), made.getLast(), owner);
                        });
                    } else if (step == 12) {
                        manager.leave(face(helper, SOURCE_PAD));
                        manager.leave(face(helper, NEAR_PAD));
                    } else if (step == 14 && tick[0] % 40 < 20) {
                        helper.assertTrue(manager.delete(made.removeLast(), owner), "the rig: a network without a pad is not deleted");
                    }
                    check(manager, "in tick " + tick[0] + ", step " + step);
                })
                .thenExecute(() -> made.forEach(id -> manager.delete(id, owner)))
                .thenExecuteFor(60, () -> check(manager, "with all of them deleted"))
                .thenSucceed();
    }

    private static void check(LinkNetworkManager manager, String when) {
        String wrong = manager.wrongSchedule();
        if (wrong != null) {
            throw new GameTestAssertException(when + ": " + wrong);
        }
    }
}
