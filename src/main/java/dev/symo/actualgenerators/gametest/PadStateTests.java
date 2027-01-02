package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.network.SetFilterPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injector;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.padWindow;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The states of pads, injectors and networks, read against the questions of {@code knowledge/state-machines.md}: what
 * ends each one, what wakes it, what is left of the one before, what a save keeps and whose place it means.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadStateTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";

    private PadStateTests() {
    }

    /**
     * A pad at the edge of a chunk is on a block of the next one. With that one only in memory, what the pad took
     * out of the block or put in was not written down with what it moved here: a crash had the items twice, or not
     * at all.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aPadOnABlockThatOnlyStaysInMemoryMovesNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_400, -71_000);
        Container[] barrels = new Container[2];
        PadFace[] pads = new PadFace[2];
        UUID[] network = new UUID[1];
        int[] before = new int[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    network[0] = manager.create("Over the edge", level.dimension(), owner);
                    barrels[0] = barrelAt(level, chunk.at(16, 100, 4));
                    barrels[1] = barrelAt(level, chunk.at(10, 100, 4));
                    pads[0] = padAt(level, chunk.at(15, 100, 4), Direction.EAST);
                    pads[1] = padAt(level, chunk.at(9, 100, 4), Direction.EAST);
                    for (PadFace each : pads) {
                        manager.join(each, network[0]);
                    }
                    pads[0].link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    pads[0].link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    pads[1].link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    BlockPos at = chunk.at(7, 100, 8);
                    level.setBlock(at, ModBlocks.ENERGY_INJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (!(level.getBlockEntity(at) instanceof EnergyInjectorBlockEntity injector)) {
                        throw new GameTestAssertException("the rig: no injector far away");
                    }
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                    manager.joinInjector(injector, network[0]);
                    for (int slot = 0; slot < 27; slot++) {
                        barrels[0].setItem(slot, new ItemStack(Items.IRON_INGOT, 64));
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > 0, "the network works while both chunks are there"))
                .thenExecute(() -> chunk.hold(HeldChunks.ALONE))
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the block's chunk is only in memory"))
                .thenExecute(() -> {
                    before[0] = iron(barrels[1]);
                    helper.assertTrue(iron(barrels[0]) > 0, "the rig: something is left to send");
                    helper.assertTrue(pads[0].targetItems() == null, "the pad gives out the slots of a block that only stays in memory");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(iron(barrels[1]), before[0], "iron that came out of a block only in memory, after 60 ticks");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > before[0], "the network goes on when the block's chunk is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(iron(barrels[0]) + iron(barrels[1]), 27 * 64, "iron in both barrels");
                    manager.delete(network[0], owner);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /**
     * A list of the network's pads that is made while a chunk is away lacks the pads in it. The chunk that came back
     * before the network's next pass had been there at the last one and was there at this, and nobody looked again.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aChunkThatWasAwayBetweenTwoPassesIsHeardOf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_400, -71_100);
        BlockPos here = new BlockPos(1, 1, 1);
        PadFace[] pads = new PadFace[2];
        UUID[] network = new UUID[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    network[0] = manager.create("Back in time", level.dimension(), owner);
                    barrel(helper, here);
                    helper.setBlock(here.west(), ModBlocks.ENERGY_INJECTOR.get());
                    EnergyInjectorBlockEntity injector = helper.getBlockEntity(here.west());
                    manager.joinInjector(injector, network[0]);
                    barrelAt(level, chunk.at(4, 100, 4));
                    pads[0] = face(helper, here.south());
                    pads[1] = padAt(level, chunk.at(3, 100, 4), Direction.EAST);
                    for (PadFace each : pads) {
                        manager.join(each, network[0]);
                    }
                })
                .thenExecuteAfter(5, () -> manager.wake(network[0]))
                .thenExecuteAfter(2, () -> {
                    // The pass the waking brought is over, and the next one is an idle interval away.
                    helper.assertValueEqual(loaded(manager, network[0]), 2, "the rig: pads that are there");
                    chunk.hold(HeldChunks.ONLY_IN_MEMORY);
                })
                .thenWaitUntil(() -> helper.assertTrue(!chunk.isThere(), "the chunk is only in memory"))
                .thenExecute(() -> {
                    // One injector fewer: the list that is kept goes and nobody is woken, and the next list is
                    // made without the chunk. A pad that leaves wakes the network, and its pass sees the chunk away.
                    manager.leaveInjector(helper.getBlockEntity(here.west()));
                    manager.rename(network[0], owner, "Back in no time");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is back"))
                .thenExecuteAfter(50, () -> {
                    helper.assertValueEqual(pads[1].networkName(), "Back in no time", "the name the pad in the chunk says after a pass");
                    manager.delete(network[0], owner);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** The client's copy of the window has the open channel and tab in its numbers alone: its steppers looked at another one. */
    @GameTest(template = PLATFORM)
    public static void theSteppersOnTheClientAreThoseOfTheOpenTab(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        int channel = 3;
        for (TransferKind kind : TransferKind.all()) {
            PadChannel link = face(helper, at.south()).link(channel, kind);
            link.setPriority(Integer.MAX_VALUE);
            link.setDelay(PadChannel.MAX_DELAY_TICKS);
        }
        ServerPlayer player = testPlayer(helper);
        rightClick(helper, player, at.south(), false);
        LogicPadMenu window = padWindow(helper, player);
        LogicPadMenu seen = new LogicPadMenu(window.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        window.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + channel);
        seen.setData(LogicPadMenu.DATA_CHANNEL, channel);
        List<String> wrong = new ArrayList<>();
        for (TransferKind kind : TransferKind.all()) {
            window.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            seen.setData(LogicPadMenu.DATA_KIND, kind.ordinal());
            helper.assertTrue(window.activeChannel() == seen.activeChannel() && window.activeKind() == seen.activeKind(),
                    "the rig: both windows are open at the same tab");
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                for (boolean up : new boolean[] {false, true}) {
                    if (window.canNudge(field, up) != seen.canNudge(field, up)) {
                        wrong.add(kind + " number " + field + (up ? " plus" : " minus"));
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "steppers the client shows otherwise than the server has them: " + wrong);
        helper.succeed();
    }

    /** An injector whose data is put into one that already stands (a paste, a command) said it was linked and paid for nobody. */
    @GameTest(template = PLATFORM)
    public static void anInjectorPastedWhereOneStandsIsOnItsNetwork(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        linkAll(helper, at.south());
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, at.south()).networkId();
        UUID other = manager.create("Another", helper.getLevel().dimension(), null);
        BlockPos beside = new BlockPos(4, 2, 1);
        helper.setBlock(beside, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(beside) instanceof EnergyInjectorBlockEntity pasted)) {
            throw new GameTestAssertException("the rig: no second injector");
        }
        manager.joinInjector(pasted, other);
        helper.assertTrue(manager.injectorCount(other) == 1 && manager.injectorCount(network) == 1, "the rig: one injector on each");
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        pasted.loadWithComponents(injector(helper).saveWithoutMetadata(registries), registries);
        helper.assertValueEqual(pasted.networkId(), network, "the network the pasted one says it is on");
        helper.assertValueEqual(manager.injectorCount(network), 2, "injectors that network counts");
        helper.assertValueEqual(manager.injectorCount(other), 0, "injectors the one before it counts");
        helper.succeed();
    }

    /**
     * A pass puts a level into a block, and the dust beside that wakes the pad it leads to at once, in the middle of the
     * pass: the waking was written over at its end, and the level went on after an idle interval.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aLevelGoesOnOverASecondChannelAtOnce(GameTestHelper helper) {
        BlockPos lever = new BlockPos(1, 2, 3);
        BlockPos first = new BlockPos(1, 2, 2);
        BlockPos between = new BlockPos(5, 2, 2);
        BlockPos dust = new BlockPos(6, 2, 1);
        BlockPos onward = new BlockPos(7, 2, 1);
        BlockPos last = new BlockPos(8, 2, 7);
        for (BlockPos each : List.of(first, between, onward, last)) {
            helper.setBlock(each.north(), Blocks.STONE);
            pad(helper, each, Direction.NORTH);
        }
        lever(helper, lever);
        // Pads do not hear pads: the level goes on over dust, from the block the pad between lights.
        helper.setBlock(dust, Blocks.REDSTONE_WIRE);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, first), null);
        for (BlockPos each : List.of(between, onward, last)) {
            manager.join(face(helper, each), network);
        }
        face(helper, first).link(0, TransferKind.REDSTONE).toggleExtract();
        face(helper, between).link(0, TransferKind.REDSTONE).toggleInsert();
        face(helper, onward).link(1, TransferKind.REDSTONE).toggleExtract();
        face(helper, last).link(1, TransferKind.REDSTONE).toggleInsert();
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, last).signalOut(), 0, "the rig: the level before the lever");
                    helper.pullLever(lever);
                })
                .thenExecuteAfter(4, () -> {
                    helper.assertValueEqual(face(helper, between).signalOut(), 15, "the rig: the level after the first channel");
                    helper.assertValueEqual(face(helper, onward).readSignal(1), 15, "the rig: the level the dust brings");
                    helper.assertValueEqual(face(helper, last).signalOut(), 15, "the level after the second channel, four ticks after the lever");
                })
                .thenSucceed();
    }

    /**
     * The pads on one pusher are one door. AE2 takes the first one's no for all of them, and a pad out of its network's
     * reach said no before it asked the others.
     */
    @GameTest(template = FIELD)
    public static void aPadOutOfReachAsksTheOthersOnItsPusher(GameTestHelper helper) {
        BlockPos pusher = new BlockPos(20, 1, 3);
        barrel(helper, pusher);
        pad(helper, pusher.south(), Direction.NORTH);
        PadFace door = face(helper, pusher.south());
        pad(helper, pusher.north(), Direction.SOUTH);
        PadFace away = face(helper, pusher.north(), Direction.SOUTH);
        BlockPos to = new BlockPos(16, 1, 3);
        Container into = barrel(helper, to);
        linkAll(helper, door, face(helper, to.south()));
        LinkNetworkManager manager = manager(helper);
        UUID network = door.networkId();
        door.link(ITEMS, TransferKind.ITEM).setPush(true);
        face(helper, to.south()).link(ITEMS, TransferKind.ITEM).setRole(true, false);
        // A network of its own, with its other pads in the far corner.
        UUID far = null;
        for (BlockPos each : List.of(new BlockPos(1, 1, 22), new BlockPos(2, 1, 22), new BlockPos(3, 1, 22), new BlockPos(4, 1, 22))) {
            barrel(helper, each.north());
            far = manager.join(face(helper, each), far);
        }
        manager.join(away, far);
        helper.assertTrue(door.inReach() && !away.inReach() && away.isLinked(), "the rig: one pad in reach of its network and one out of it");
        List<ItemStack> pattern = List.of(new ItemStack(Items.IRON_INGOT, 4));
        helper.assertTrue(away.pushWhole(new PatternParts(pattern, List.of(), List.of()), EnumSet.of(Direction.NORTH, Direction.SOUTH), null),
                "a pattern shown to the pad out of reach goes through the other one");
        helper.assertValueEqual(iron(into), 4, "iron that arrived");
        helper.succeed();
    }

    /** A pad that comes back beside a lever that is on did not know it until its block ticked: "Needs no signal" sent meanwhile. */
    @GameTest(template = PLATFORM)
    public static void aPadKnowsItsSignalFromTheMomentItLoads(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        helper.setBlock(at.south().west(), Blocks.REDSTONE_BLOCK);
        PadFace pad = face(helper, at.south());
        PadChannel link = pad.link(ITEMS, TransferKind.ITEM);
        link.setRole(false, true);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.WITHOUT_SIGNAL);
        helper.assertTrue(pad.isPowered() && !link.canRun(PadAction.OUT), "the rig: a signal holds the pad");
        Saves.reload(helper, at.south());
        PadFace back = face(helper, at.south());
        helper.assertTrue(back != pad, "the rig: the pad is a new one");
        helper.assertTrue(!back.link(ITEMS, TransferKind.ITEM).canRun(PadAction.OUT), "held by a signal it was saved with, the pad runs right after it loads");
        helper.succeed();
    }

    /** What changed beside a pad while its chunk was away told it nothing: it looks once itself when it is back. */
    @GameTest(template = PLATFORM)
    public static void aPadHearsOfTheSignalThatCameWhileItWasAway(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        helper.assertTrue(!face(helper, at.south()).isPowered(), "the rig: no signal at first");
        helper.startSequence()
                .thenExecuteAfter(3, () -> Saves.reload(helper, at.south(), saved -> helper.getLevel().setBlock(helper.absolutePos(at.south().west()),
                        Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)))
                .thenExecuteAfter(3, () -> helper.assertTrue(face(helper, at.south()).isPowered(), "a pad that was away has not heard of the signal beside it"))
                .thenSucceed();
    }

    /** A block that pushes asks its pad once and again only when it is told to: one of two pads in a block is taken off, and it has lost the way in there. */
    @GameTest(template = PLATFORM)
    public static void aPusherLetsGoOfOneOfTwoPadsThatWasTakenOff(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos pads = at.south();
        barrel(helper, at);
        barrel(helper, pads.above());
        pad(helper, pads, Direction.NORTH);
        pad(helper, pads, Direction.UP);
        var pusher = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, helper.getLevel(), helper.absolutePos(pads), Direction.UP);
        helper.assertTrue(pusher.getCapability() != null, "the rig: a pad is a way in at its face");
        helper.setBlock(pads, helper.getBlockState(pads).setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.UP), false));
        helper.assertTrue(face(helper, pads) != null && helper.getLevel().getBlockEntity(helper.absolutePos(pads)) instanceof LogicPadBlockEntity block
                && block.face(Direction.UP) == null, "the rig: one pad is off and the other one is there");
        helper.assertTrue(pusher.getCapability() == null, "a block still pushes into the pad that was taken off it");
        helper.succeed();
    }

    /** What stands at a place on a network's record may be a pad of another one by now (a chunk put back from a copy). */
    @GameTest(template = PLATFORM)
    public static void aPadThatCameBackOnAnotherNetworkIsOnThatOneAlone(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos beside = new BlockPos(3, 2, 1);
        barrel(helper, at);
        barrel(helper, beside);
        linkAll(helper, at.south(), beside.south());
        LinkNetworkManager manager = manager(helper);
        UUID network = face(helper, at.south()).networkId();
        UUID other = manager.create("Another", helper.getLevel().dimension(), null);
        Saves.reload(helper, at.south(), saved -> saved.getList("Faces", Tag.TAG_COMPOUND).getCompound(0).putUUID("Network", other));
        helper.assertValueEqual(face(helper, at.south()).networkId(), other, "the rig: the network the pad is on now");
        helper.assertTrue(manager.overviewPad(network, face(helper, at.south()).ref()) == null,
                "the overview of the network the pad was on shows the pad of another one");
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    // The overview looks the pads up again, and what is no longer the network's goes off its record.
                    manager.overview(network);
                    helper.assertValueEqual(manager.padCount(other), 1, "pads the network it is on counts");
                    helper.assertValueEqual(manager.padCount(network), 1, "pads the network it was on counts");
                    manager.delete(other, null);
                })
                .thenSucceed();
    }

    /** Tried again after its own wait, then after twice as long each time up to the longest, and from the start once something went. */
    @GameTest(template = PLATFORM)
    public static void aPadThatMovesNothingLooksMoreAndMoreSeldom(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        PadChannel link = face(helper, at.south()).link(ITEMS, TransferKind.ITEM);
        link.setDelay(20);
        long now = 1000;
        for (int wait : new int[]{20, 40, 80, 100, 100}) {
            now = triedInVain(helper, link, now, 0, wait);
        }
        // Woken before its time, it found nothing again: that is no reason to begin anew.
        now = triedInVain(helper, link, now - 50, 1, 100);
        link.sentAt(now);
        link.movedSomething();
        helper.assertValueEqual(link.nextTryAt(1), now + 20, "the next send of a pad that moved something");
        now = triedInVain(helper, link, now + 20, 1, 20);
        triedInVain(helper, link, now, 1, 40);
        link.setDelay(300);
        triedInVain(helper, link, now, 1, 300);
        // One that finds nothing all night looks as seldom at the end of it.
        link.setDelay(20);
        now += 300;
        for (int tries = 0; tries < 70; tries++) {
            now = triedInVain(helper, link, now, 1, 100);
        }
        helper.succeed();
    }

    /** A try that moves nothing, and the tick of the next one: {@code wait} ticks later, a hundred being the longest. */
    private static long triedInVain(GameTestHelper helper, PadChannel link, long now, long wake, int wait) {
        link.sentAt(now);
        // Its channel's tick is the one it is due in anyway.
        link.movedNothing(100, wake, (int) -(now + wait));
        helper.assertValueEqual(link.nextTryAt(wake) - now, (long) wait, "ticks until a pad that moved nothing is tried again");
        helper.assertTrue(!link.dueAt(now + wait - 1, wake) && link.dueAt(now + wait, wake), "the pad is not due exactly " + wait + " ticks later");
        return now + wait;
    }

    /** A wait set shorter went on for as long as it was when the last send went: a minute, at the longest one. */
    @GameTest(template = PLATFORM)
    public static void aShorterDelayCountsFromTheLastSend(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        PadChannel link = face(helper, at.south()).link(ITEMS, TransferKind.ITEM);
        link.setDelay(PadChannel.MAX_DELAY_TICKS);
        link.sentAt(1000);
        helper.assertTrue(!link.dueAt(1100, 0) && link.nextTryAt(0) == 1000 + PadChannel.MAX_DELAY_TICKS, "the rig: the pad waits");
        link.setDelay(40);
        helper.assertTrue(!link.dueAt(1039, 0), "a pad set to 40 ticks sends sooner than that");
        helper.assertTrue(link.dueAt(1040, 0), "a pad set to 40 ticks goes on waiting 40 ticks after its last send");
        helper.assertValueEqual(link.nextTryAt(0), 1040L, "when its network looks at it again");
        helper.succeed();
    }

    /**
     * The rows of the picker go to the server as numbers. One pressed while a fresh list was on its way meant another
     * network on it: the cross of one took the next one away.
     */
    @GameTest(template = PLATFORM)
    public static void aRowPressedOnAnOldListDoesNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        ServerPlayer player = testPlayer(helper, "ag-rows");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(at.south(2))));
        LinkNetworkManager manager = manager(helper);
        List<UUID> made = new ArrayList<>();
        for (String name : List.of("First", "Second", "Third")) {
            made.add(manager.create(name, helper.getLevel().dimension(), player));
        }
        NetworkPickerMenu.open(player, helper.getLevel(), new LinkedPlace(helper.absolutePos(at.south()), Direction.NORTH));
        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
        List<UUID> rows = listed(picker, made);
        helper.assertValueEqual(rows.size(), 3, "the rig: networks the player made on the list");
        int first = picker.pressOf(NetworkPickerMenu.BUTTON_DELETE_BASE + rowOf(picker, rows.get(0)));
        int second = picker.pressOf(NetworkPickerMenu.BUTTON_DELETE_BASE + rowOf(picker, rows.get(1)));
        helper.assertTrue(picker.clickMenuButton(player, first), "the rig: the first one goes");
        helper.assertTrue(!picker.clickMenuButton(player, second), "a press on the list from before is taken");
        helper.assertValueEqual(listed(picker, made), rows.subList(1, 3), "the player's networks after one was deleted");
        helper.assertTrue(picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_DELETE_BASE + rowOf(picker, rows.get(1)))),
                "a press on the list as it is now is not taken");
        helper.assertValueEqual(listed(picker, made), rows.subList(2, 3), "the player's networks after two were deleted");
        for (UUID each : rows.subList(1, 3)) {
            manager.delete(each, player);
        }
        helper.succeed();
    }

    /** The picker and the overview of a pad or an injector that is no longer there stayed open, with every button dead. */
    @GameTest(template = PLATFORM)
    public static void theWindowsOfABlockCloseWhenItIsGone(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        linkAll(helper, at.south());
        ServerPlayer player = testPlayer(helper, "ag-gone");
        BlockPos padAt = helper.absolutePos(at.south());
        BlockPos injectorAt = injector(helper).getBlockPos();
        UUID network = face(helper, at.south()).networkId();
        NetworkOverview overview = manager(helper).overview(network);
        if (overview == null) {
            throw new GameTestAssertException("the rig: the network has no overview");
        }
        player.setPos(Vec3.atCenterOf(padAt.south()));
        List<NetworkPickerMenu> pickers = new ArrayList<>();
        for (boolean ofThePad : new boolean[] {true, false}) {
            NetworkPickerMenu.open(player, helper.getLevel(), ofThePad ? new LinkedPlace(padAt, Direction.NORTH) : new LinkedPlace(injectorAt, null));
            pickers.add(LogicPadTests.picker(helper, player));
        }
        List<NetworkOverviewMenu> overviews = List.of(
                new NetworkOverviewMenu(1, player.getInventory(), padAt, Direction.NORTH, overview, NetworkOverviewMenu.Tab.PADS),
                new NetworkOverviewMenu(1, player.getInventory(), injectorAt, null, overview, NetworkOverviewMenu.Tab.PADS));
        helper.assertTrue(pickers.stream().allMatch(each -> each.stillValid(player)) && overviews.stream().allMatch(each -> each.stillValid(player)),
                "the rig: windows that stay open");
        helper.getLevel().setBlock(padAt, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.getLevel().setBlock(injectorAt, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        List<String> open = new ArrayList<>();
        for (int index = 0; index < 2; index++) {
            String of = index == 0 ? "the pad" : "the injector";
            if (pickers.get(index).stillValid(player)) {
                open.add("the picker of " + of);
            }
            if (overviews.get(index).stillValid(player)) {
                open.add("the overview at " + of);
            }
        }
        helper.assertTrue(open.isEmpty(), "still open with the block gone: " + open);
        helper.succeed();
    }

    /** The other hand is no slot of the bag: the answer to an entry that was turned down left it out. The window has a locked one for it. */
    @GameTest(template = PLATFORM)
    public static void anEntryTurnedDownIsTakenBackInTheOtherHandToo(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-other-hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ModItems.FILTER.toStack());
        ModItems.FILTER.get().use(helper.getLevel(), player, InteractionHand.OFF_HAND);
        if (!(player.containerMenu instanceof FilterMenu window)) {
            throw new GameTestAssertException("the rig: the Filter's window does not open");
        }
        List<Integer> told = new ArrayList<>();
        window.setSynchronizer(new ContainerSynchronizer() {
            @Override
            public void sendInitialData(AbstractContainerMenu open, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
                open.slots.stream().filter(slot -> slot.container == player.getInventory()).forEach(slot -> told.add(slot.getContainerSlot()));
            }

            @Override
            public void sendSlotChange(AbstractContainerMenu open, int slot, ItemStack stack) {
                if (open.getSlot(slot).container == player.getInventory()) {
                    told.add(open.getSlot(slot).getContainerSlot());
                }
            }

            @Override
            public void sendCarriedChange(AbstractContainerMenu open, ItemStack stack) {
            }

            @Override
            public void sendDataChange(AbstractContainerMenu open, int index, int value) {
            }
        });
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    window.broadcastChanges();
                    told.clear();
                    // More entries in one tick than a player is let in with: the ones past that are turned down.
                    List<Item> things = List.of(Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.CLAY, Items.IRON_INGOT,
                            Items.GOLD_INGOT, Items.COPPER_INGOT, Items.DIAMOND, Items.EMERALD, Items.COAL, Items.FLINT);
                    for (int index = 0; index < things.size(); index++) {
                        SetFilterPayload.apply(new SetFilterPayload(window.containerId, index, FilterContents.Entry.ofItem(new ItemStack(things.get(index)))), player);
                    }
                    int kept = window.contents().entries().size();
                    helper.assertTrue(kept > 0 && kept < things.size(), "the rig: some entries are turned down; kept " + kept);
                })
                .thenExecuteAfter(2, () -> {
                    window.broadcastChanges();
                    helper.assertTrue(told.contains(Inventory.SLOT_OFFHAND), "the client is not told what its other hand holds; told of " + told);
                })
                .thenSucceed();
    }

    /**
     * Telling the blocks around a pad of its redstone reads them, and reading a block loads its chunk: a clock on a
     * channel loaded the chunk beyond the edge of the world that is there at every beat, and a pad that left its
     * network did it once. The blocks hear of it when everything around them is back.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aSignalAtTheEdgeOfTheLoadedWorldLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_400, -71_200);
        BlockPos besideThePad = chunk.at(14, 101, 4);
        BlockPos besideTheBlock = chunk.at(15, 101, 4);
        PadFace[] pad = new PadFace[1];
        UUID[] network = new UUID[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    level.setBlock(chunk.at(15, 100, 4), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(besideThePad, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(besideTheBlock, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_ALL);
                    pad[0] = padAt(level, chunk.at(14, 100, 4), Direction.EAST);
                    network[0] = manager.join(pad[0], null);
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the chunk beyond is away"))
                .thenExecute(() -> {
                    pad[0].setSignalOut(15);
                    helper.assertTrue(!chunk.isNextThere(), "a level put out at the edge loaded the chunk beyond");
                    manager.leave(pad[0]);
                    helper.assertValueEqual(pad[0].signalOut(), 0, "the level of a pad that left its network");
                    helper.assertTrue(!chunk.isNextThere(), "a pad that left its network at the edge loaded the chunk beyond");
                    pad[0].setSignalOut(15);
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(isLit(level, besideThePad), "the lamp beside the pad hears of the level when the chunk beyond is back"))
                .thenWaitUntil(() -> helper.assertTrue(isLit(level, besideTheBlock), "the lamp beside the block hears of the level when the chunk beyond is back"))
                .thenExecute(chunk::letGo)
                .thenSucceed();
    }

    /**
     * What a container holds is told to the comparators beside it, two blocks on through a solid one, and a chunk at
     * the edge of what is loaded has nothing there to read: every send into a chest by a wall loaded the chunk
     * beyond on the spot, over and over. In the last chunks a network does not work.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aSendAtTheEdgeOfTheLoadedWorldLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = testPlayer(helper);
        LinkNetworkManager manager = manager(helper);
        HeldChunks chunk = new HeldChunks(helper, -71_400, -71_300);
        Container[] barrels = new Container[2];
        UUID[] network = new UUID[1];
        int[] before = new int[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    network[0] = manager.create("At the edge", level.dimension(), owner);
                    level.setBlock(chunk.at(15, 100, 4), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    barrels[0] = barrelAt(level, chunk.at(8, 100, 4));
                    barrels[1] = barrelAt(level, chunk.at(14, 100, 4));
                    PadFace from = padAt(level, chunk.at(7, 100, 4), Direction.EAST);
                    PadFace to = padAt(level, chunk.at(13, 100, 4), Direction.EAST);
                    manager.join(from, network[0]);
                    manager.join(to, network[0]);
                    from.link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    from.link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    to.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    BlockPos at = chunk.at(5, 100, 8);
                    level.setBlock(at, ModBlocks.ENERGY_INJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (!(level.getBlockEntity(at) instanceof EnergyInjectorBlockEntity injector)) {
                        throw new GameTestAssertException("the rig: no injector far away");
                    }
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                    manager.joinInjector(injector, network[0]);
                    for (int slot = 0; slot < 27; slot++) {
                        barrels[0].setItem(slot, new ItemStack(Items.IRON_INGOT, 64));
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > 0, "the network works while both chunks are there"))
                .thenExecute(() -> chunk.hold(HeldChunks.ALONE))
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the chunk beyond is away"))
                .thenExecute(() -> {
                    before[0] = iron(barrels[1]);
                    helper.assertTrue(iron(barrels[0]) > 0, "the rig: something is left to send");
                })
                .thenExecuteFor(60, () -> helper.assertTrue(!chunk.isNextThere(), "a send at the edge loaded the chunk beyond"))
                .thenExecute(() -> chunk.hold(HeldChunks.TICKED))
                .thenWaitUntil(() -> helper.assertTrue(iron(barrels[1]) > before[0], "the network goes on when the chunk beyond is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(iron(barrels[0]) + iron(barrels[1]), 27 * 64, "iron in both barrels");
                    manager.delete(network[0], owner);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** The same edge, and a hatch of a big multiblock at it. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aHatchesSignalAtTheEdgeOfTheLoadedWorldLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_400, -71_400);
        BlockPos at = chunk.at(15, 100, 4);
        BlockPos lamp = chunk.at(14, 100, 4);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    level.setBlock(at, ModBlocks.REDSTONE_HATCH.get().defaultBlockState(), Block.UPDATE_ALL);
                    Saves.reload(helper, chunk.of(15, 100, 4), saved -> saved.putInt("Emitted", 15));
                    level.setBlock(lamp, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), Block.UPDATE_ALL);
                    helper.assertTrue(level.hasNeighborSignal(lamp), "the rig: the hatch powers the lamp");
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the chunk beyond is away"))
                .thenExecute(() -> {
                    if (!(level.getBlockEntity(at) instanceof HatchBlockEntity hatch)) {
                        throw new GameTestAssertException("the rig: no hatch far away");
                    }
                    hatch.setMode(hatch.mode() == HatchSignal.CONTROL ? HatchSignal.values()[1] : HatchSignal.CONTROL);
                    helper.assertValueEqual(hatch.emitted(), 0, "the rig: the level of a hatch no controller has");
                    helper.assertTrue(!chunk.isNextThere(), "a hatch's level at the edge loaded the chunk beyond");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(!isLit(level, lamp), "the lamp hears of the level when the chunk beyond is back"))
                .thenExecute(chunk::letGo)
                .thenSucceed();
    }

    /** A signal from over the edge of the chunk changes nothing else in it: the pad was saved with the one before, and sent once after a restart. */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void whetherASignalReachesAPadIsWrittenDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_500, -71_000);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    barrelAt(level, chunk.at(14, 100, 4));
                    PadFace pad = padAt(level, chunk.at(15, 100, 4), Direction.WEST);
                    LevelChunk own = level.getChunkAt(chunk.at(15, 100, 4));
                    own.setUnsaved(false);
                    level.setBlock(chunk.at(16, 100, 4), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(pad.isPowered(), "the rig: the signal reaches the pad");
                    helper.assertTrue(own.isUnsaved(), "the pad's chunk is not to be saved after a signal reached the pad");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** A label given in the window was a new one to it when it was typed again, and what the pad was set to in between was put back unasked. */
    @GameTest(template = PLATFORM)
    public static void aLabelGivenInTheWindowIsKnownToIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        barrel(helper, at);
        pad(helper, at.south(), Direction.NORTH);
        manager(helper).join(face(helper, at.south()), null);
        ServerPlayer player = testPlayer(helper);
        rightClick(helper, player, at.south(), false);
        LogicPadMenu window = padWindow(helper, player);
        helper.assertValueEqual(window.labels(), List.of(), "the rig: labels the network knows");
        for (String each : List.of("Ore", "  ", "alloys", "Ore ", "")) {
            window.labelGiven(each);
        }
        helper.assertValueEqual(window.labels(), List.of("alloys", "Ore"), "labels the window knows after two were given in it");
        helper.succeed();
    }

    // ------------------------------------------------------------------ rigs

    private static boolean isLit(ServerLevel level, BlockPos lamp) {
        BlockState state = level.getBlockState(lamp);
        return state.is(Blocks.REDSTONE_LAMP) && state.getValue(RedstoneLampBlock.LIT);
    }

    /** A number typed into the window of a pad nothing else was ever set on is there after a save, whichever number it is. */
    @GameTest(template = PLATFORM)
    public static void aNumberThatIsAllThatWasSetIsKept(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        barrel(helper, at.north());
        List<String> lost = new ArrayList<>();
        for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
            helper.setBlock(at, Blocks.AIR);
            pad(helper, at, Direction.NORTH);
            ServerPlayer player = testPlayer(helper);
            String before = face(helper, at).link(ITEMS, TransferKind.ITEM).save().toString();
            // More than an iron pad sends at once stands for "as much as it can", which is how it began.
            PadLabelFilterTests.window(helper, player, at).setNumber(field, field == LogicPadMenu.FIELD_AMOUNT ? 3 : 57);
            player.closeContainer();
            String set = face(helper, at).link(ITEMS, TransferKind.ITEM).save().toString();
            helper.assertTrue(!set.equals(before), "the rig: number " + field + " is one the window sets");
            Saves.reload(helper, at);
            String kept = face(helper, at).link(ITEMS, TransferKind.ITEM).save().toString();
            if (!kept.equals(set)) {
                lost.add("number " + field + ": " + set + " came back as " + kept);
            }
        }
        helper.assertTrue(lost.isEmpty(), "numbers that a save forgets when nothing else is set: " + lost);
        helper.succeed();
    }

    /** How many pads of a network are there right now. */
    private static int loaded(LinkNetworkManager manager, UUID network) {
        return (int) manager.pads(network).stream().map(ref -> manager.overviewPad(network, ref)).filter(pad -> pad != null && pad.loaded()).count();
    }

    /** Which of these networks are on the picker's list, in its order. */
    private static List<UUID> listed(NetworkPickerMenu picker, List<UUID> of) {
        return picker.choices().stream().map(LinkNetworkManager.Summary::id).filter(of::contains).toList();
    }

    private static int rowOf(NetworkPickerMenu picker, UUID network) {
        return picker.choices().stream().map(LinkNetworkManager.Summary::id).toList().indexOf(network);
    }

    private static void lever(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at.south(), Blocks.STONE);
        helper.setBlock(at, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH));
    }

    private static Container barrelAt(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof Container barrel) {
            return barrel;
        }
        throw new GameTestAssertException("the rig: no barrel far away");
    }

    static PadFace padAt(ServerLevel level, BlockPos at, Direction towards) {
        BlockState plate = ModBlocks.LOGIC_PAD.get().defaultBlockState().setValue(LogicPadBlock.FACE_PROPERTIES.get(towards), true);
        level.setBlock(at, plate, Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof LogicPadBlockEntity pad) {
            pad.addFace(towards);
            PadFace face = pad.face(towards);
            if (face != null) {
                return face;
            }
        }
        throw new GameTestAssertException("the rig: no pad far away");
    }

    private static int iron(Container barrel) {
        return barrel.countItem(Items.IRON_INGOT);
    }
}
