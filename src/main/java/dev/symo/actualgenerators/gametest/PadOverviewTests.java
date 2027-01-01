package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.Flasks;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Flow;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Live;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Row;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.StatisticsWindowText;
import dev.symo.actualgenerators.network.OpenPadPayload;
import dev.symo.actualgenerators.network.OverviewLivePayload;
import dev.symo.actualgenerators.network.OverviewPadsPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.ForeignInventories.GAS;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.doorFor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The network overview while it is open: what the network moves is counted then and only then, so
 * that it costs nothing while nobody looks, the pads come over in parts, and a pad's own window
 * opens from its row.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadOverviewTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT);

    private PadOverviewTests() {
    }

    // ------------------------------------------------------------------ what is counted

    /** Nobody looking, nothing is counted: two seconds after the last look the counts are gone, and a new look starts from nought. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aNetworkIsCountedOnlyWhileSomebodyLooks(GameTestHelper helper) {
        barrel(helper, SOURCE).setItem(0, IRON.copyWithCount(64));
        barrel(helper, NEAR);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        NetworkLedger[] first = new NetworkLedger[1];
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    first[0] = watched(helper);
                })
                .thenExecuteFor(50, () -> helper.assertTrue(watched(helper) == first[0], "one count for as long as somebody looks"))
                .thenExecute(() -> {
                    helper.assertTrue(first[0].seconds() >= 2, "fifty ticks are two whole seconds, but " + first[0].seconds() + " were counted");
                    helper.assertTrue(first[0].kept() == first[0].seconds(), "and both are kept");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    NetworkLedger second = watched(helper);
                    helper.assertTrue(second != first[0] && second.seconds() == 0 && second.kept() == 0,
                            "two seconds after the last look the count is dropped, and a new look begins at nought, but "
                                    + second.seconds() + " seconds are there");
                })
                .thenSucceed();
    }

    /** Every item a send brings is written down under its name, on its channel and no other, the most first. */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void whatASendBringsIsCountedByItsNameAndItsChannel(GameTestHelper helper) {
        Container from = barrel(helper, SOURCE);
        from.setItem(0, GOLD.copyWithCount(5));
        from.setItem(1, IRON.copyWithCount(20));
        Container to = barrel(helper, NEAR);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        long[] seen = new long[2];
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    seen[0] = watched(helper).seconds();
                })
                .thenWaitUntil(() -> {
                    NetworkLedger traffic = watched(helper);
                    if (traffic.seconds() != seen[0]) {
                        seen[0] = traffic.seconds();
                        seen[1] += traffic.lastSecond(ITEMS, TransferKind.ITEM);
                    }
                    helper.assertTrue(from.isEmpty() && seen[1] == 25, "the seconds add up to every item sent, but to " + seen[1] + " of 25");
                })
                .thenExecute(() -> {
                    NetworkLedger traffic = watched(helper);
                    helper.assertValueEqual(counted(traffic, ITEMS, TransferKind.ITEM), "20 iron_ingot, 5 gold_ingot", "the busiest on the channel");
                    helper.assertValueEqual(counted(traffic, NetworkLedger.EVERY_CHANNEL, TransferKind.ITEM), "20 iron_ingot, 5 gold_ingot",
                            "the busiest of the whole network");
                    helper.assertValueEqual(traffic.busiest(ITEMS, TransferKind.ITEM, 1).size(), 1, "how many things are named when one is asked for");
                    helper.assertValueEqual(counted(traffic, ITEMS + 1, TransferKind.ITEM), "", "the busiest on a channel that moved nothing");
                    helper.assertValueEqual(traffic.lastSecond(ITEMS, TransferKind.FLUID), 0L, "millibuckets on a channel of items");
                    helper.assertTrue(!to.isEmpty(), "the rig: and it arrived");
                })
                .thenSucceed();
    }

    /** A pipe's own stack goes on changing after the push: what was counted keeps the name it came with. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatAPipePushedKeepsItsNameInTheCount(GameTestHelper helper) {
        ForeignInventoryTests.behindAPad(helper, NEAR, new ForeignInventories.DeepSlots(4, 1_000, false));
        PadFace door = ForeignInventoryTests.doorFor(helper, TransferKind.ITEM);
        ItemStack pipes = IRON.copyWithCount(20);
        helper.startSequence()
                .thenExecute(() -> {
                    watched(helper);
                    helper.assertTrue(door.pushItems(pipes, false).isEmpty(), "the rig: twenty iron go through the door");
                    // As a pipe does with the stack it holds once all of it went.
                    pipes.setCount(0);
                })
                .thenExecuteFor(30, () -> watched(helper))
                .thenExecute(() -> helper.assertValueEqual(counted(watched(helper), NetworkLedger.EVERY_CHANNEL, TransferKind.ITEM), "20 iron_ingot",
                        "what the count says went through the door"))
                .thenSucceed();
    }

    /** The busiest things are those of the last ten seconds: what moved before that is let go. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void whatMovedLongerAgoThanTenSecondsIsLetGo(GameTestHelper helper) {
        // One send's worth, so nothing arrives later.
        barrel(helper, SOURCE).setItem(0, IRON.copyWithCount(4));
        barrel(helper, NEAR);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        helper.startSequence()
                .thenExecute(() -> {
                    send(helper, TransferKind.ITEM);
                    watched(helper);
                })
                .thenExecuteFor(5 * NetworkLedger.SECOND, () -> watched(helper))
                .thenExecute(() -> helper.assertValueEqual(counted(watched(helper), ITEMS, TransferKind.ITEM), "4 iron_ingot", "after five seconds"))
                .thenExecuteFor(8 * NetworkLedger.SECOND, () -> watched(helper))
                .thenExecute(() -> {
                    NetworkLedger traffic = watched(helper);
                    helper.assertTrue(traffic.seconds() >= 12, "thirteen seconds were counted, but " + traffic.seconds());
                    helper.assertValueEqual(traffic.kept(), NetworkLedger.KEPT, "seconds that are kept");
                    helper.assertValueEqual(counted(traffic, ITEMS, TransferKind.ITEM), "", "after thirteen seconds");
                })
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFluidSentIsCounted(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Tanks(16_000, new FluidStack(Fluids.WATER, 700)));
        behindAPad(helper, NEAR, new Tanks(16_000, FluidStack.EMPTY));
        send(helper, TransferKind.FLUID);
        waitForTheCount(helper, TransferKind.FLUID, 700, "700 water");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChemicalSentIsCounted(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Flasks(1, 100_000).with(0, GAS, 700));
        behindAPad(helper, NEAR, new Flasks(1, 100_000));
        send(helper, TransferKind.CHEMICAL);
        waitForTheCount(helper, TransferKind.CHEMICAL, 700, "700 " + GAS.getPath());
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void energySentIsCountedAndHasNoName(GameTestHelper helper) {
        behindAPad(helper, SOURCE, new Battery(500, 500, Integer.MAX_VALUE));
        behindAPad(helper, NEAR, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        send(helper, TransferKind.ENERGY);
        waitForTheCount(helper, TransferKind.ENERGY, 500, "");
    }

    // A push goes past the clock, so each kind of it writes itself down; a simulated one moves nothing and is nothing.

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void itemsPushedAreCountedOnceAndASimulatedPushIsNot(GameTestHelper helper) {
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        barrel(helper, NEAR);
        PadFace door = doorFor(helper, TransferKind.ITEM);
        watched(helper);
        helper.assertTrue(door.pushItems(IRON.copyWithCount(40), true).isEmpty(), "the rig: the push would go");
        helper.assertTrue(door.pushItems(IRON.copyWithCount(40), false).isEmpty(), "the rig: the push goes");
        waitForTheCount(helper, TransferKind.ITEM, 40, "40 iron_ingot");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aFluidPushedIsCountedOnceAndASimulatedPushIsNot(GameTestHelper helper) {
        behindAPad(helper, NEAR, new Tanks(16_000, FluidStack.EMPTY));
        PadFace door = doorFor(helper, TransferKind.FLUID);
        watched(helper);
        FluidStack water = new FluidStack(Fluids.WATER, 1_500);
        helper.assertValueEqual(door.pushFluid(water, IFluidHandler.FluidAction.SIMULATE), 1_500, "the rig: what would go");
        helper.assertValueEqual(door.pushFluid(water, IFluidHandler.FluidAction.EXECUTE), 1_500, "the rig: what goes");
        waitForTheCount(helper, TransferKind.FLUID, 1_500, "1500 water");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aChemicalPushedIsCountedOnceAndASimulatedPushIsNot(GameTestHelper helper) {
        behindAPad(helper, NEAR, new Flasks(1, 100_000));
        PadFace door = doorFor(helper, TransferKind.CHEMICAL);
        watched(helper);
        helper.assertValueEqual(door.pushChemical(GAS, 1_500, true), 1_500L, "the rig: what would go");
        helper.assertValueEqual(door.pushChemical(GAS, 1_500, false), 1_500L, "the rig: what goes");
        waitForTheCount(helper, TransferKind.CHEMICAL, 1_500, "1500 " + GAS.getPath());
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void energyPushedIsCountedOnceAndASimulatedPushIsNot(GameTestHelper helper) {
        behindAPad(helper, NEAR, new Battery(Integer.MAX_VALUE, 0, Integer.MAX_VALUE));
        PadFace door = doorFor(helper, TransferKind.ENERGY);
        watched(helper);
        helper.assertValueEqual(door.pushEnergy(3_000, true), 3_000, "the rig: what would go");
        helper.assertValueEqual(door.pushEnergy(3_000, false), 3_000, "the rig: what goes");
        waitForTheCount(helper, TransferKind.ENERGY, 3_000, "");
    }

    /** An AE2 pattern's whole push takes a way of its own past every other count. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aWholePatternPushedIsCounted(GameTestHelper helper) {
        behindAPad(helper, NEAR, new ForeignInventories.Vat(1, new Tanks(4_000, FluidStack.EMPTY), 0, null));
        PadFace door = doorFor(helper, TransferKind.ITEM);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.FLUID).setPush(true);
        face(helper, NEAR_PAD).link(ITEMS, TransferKind.FLUID).setRole(true, false);
        watched(helper);
        helper.assertTrue(door.pushWhole(new PatternParts(List.of(IRON.copyWithCount(3)), List.of(new FluidStack(Fluids.WATER, 250)), List.of()),
                EnumSet.of(Direction.NORTH), null), "the rig: the pattern goes into the vat");
        long[] sum = new long[2];
        int[] second = {0};
        helper.startSequence().thenWaitUntil(() -> {
            NetworkLedger traffic = watched(helper);
            if (traffic.seconds() != second[0]) {
                second[0] = traffic.seconds();
                sum[0] += traffic.lastSecond(ITEMS, TransferKind.ITEM);
                sum[1] += traffic.lastSecond(ITEMS, TransferKind.FLUID);
            }
            helper.assertTrue(second[0] > 0, "a second passes");
        }).thenExecute(() -> {
            helper.assertValueEqual(sum[0], 3L, "items the push is counted as");
            helper.assertValueEqual(sum[1], 250L, "millibuckets the push is counted as");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ what the window is told

    /**
     * Two hundred pads: a hundred and twenty-eight in the first look and the rest in the next.
     * After that a pad is told again only when it changed, and one that is gone leaves its place empty.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void thePadsComeInPartsAndThenOnlyWhatChanged(GameTestHelper helper) {
        List<PadFace> pads = twoHundredPads(helper);
        ServerPlayer player = testPlayer(helper);
        UUID network = network(helper, player, pads);
        LinkNetworkManager manager = manager(helper);
        NetworkOverviewMenu menu = overview(helper, player, network, helper.absolutePos(BlockPos.ZERO), Tab.PADS);
        NetworkOverviewMenu window = windowOf(helper, player, network, Tab.PADS);
        helper.runAfterDelay(5, () -> {
            List<Row> first = menu.lookAtPads();
            List<Row> second = menu.lookAtPads();
            helper.assertValueEqual(first.size(), NetworkOverviewMenu.PADS_A_LOOK, "pads in the first look");
            helper.assertValueEqual(second.size(), 200 - NetworkOverviewMenu.PADS_A_LOOK, "pads in the second");
            window.acceptPads(first);
            window.acceptPads(second);
            helper.assertValueEqual(window.found("").size(), 200, "pads in the window");
            helper.assertValueEqual(looks(menu).size(), 0, "rows told again when nothing changed");

            PadFace named = pads.get(150);
            named.setLabel("Ore intake");
            PadFace gone = pads.get(20);
            manager.leave(gone);
            List<Row> changed = looks(menu);
            helper.assertValueEqual(changed.size(), 2, "rows told after one pad got a label and another left");
            window.acceptPads(changed);
            helper.assertValueEqual(window.found("").size(), 199, "pads left in the window");
            helper.assertValueEqual(window.found("ore IN").size(), 1, "pads found by a part of the label");
            helper.assertTrue(window.pads().get(window.found("").getFirst()).label().equals("Ore intake"), "the pad with a label comes first");

            manager.join(gone, network);
            List<Row> back = looks(menu);
            helper.assertTrue(back.size() == 1 && back.getFirst().pad().isPresent(), "a pad back on the network is told once: " + back.size());
            window.acceptPads(back);
            helper.assertValueEqual(window.found("").size(), 200, "pads in the window with it back");
            helper.succeed();
        });
    }

    /** A pad on a way into a storage system says when that system is off, and stops saying it when it is on again. */
    @GameTest(template = PLATFORM)
    public static void aPadBeforeASystemThatIsOffSaysSo(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        StandInSystem system = new StandInSystem(1_000);
        behindAPad(helper, NEAR, new StandInSystem.WayIn(system));
        send(helper, TransferKind.ITEM);
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(whyNothingMoves(helper, NEAR_PAD), "", "what is wrong with a pad before a system that is on");
            system.on = false;
            helper.assertValueEqual(whyNothingMoves(helper, NEAR_PAD), "gui.actualgenerators.overview.pad.system.off", "and before one that is off");
            helper.assertValueEqual(whyNothingMoves(helper, SOURCE_PAD), "", "and with the pad on a barrel of the same network");
            system.on = true;
            helper.assertValueEqual(whyNothingMoves(helper, NEAR_PAD), "", "and with the system on again");
            helper.succeed();
        });
    }

    /**
     * A pad in the last chunk that is loaded, on a block in the first that is not: the overview, which looks every second, and a
     * network, which reads its signals every pass, load nothing, and still read the redstone that is there.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void aPadAtTheEdgeOfTheLoadedWorldLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A forced chunk ticks and so does the next one; the one after that is only there, and the one beyond is not.
        ChunkPos forced = new ChunkPos(-70_000, 70_000);
        BlockPos at = new ChunkPos(forced.x + 2, forced.z).getBlockAt(15, 100, 8);
        level.setChunkForced(forced.x, forced.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.hasChunk(forced.x + 2, forced.z), "the chunks are loaded"))
                .thenExecute(() -> {
                    int quietly = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
                    loadsNothing(helper, forced, "the rig");
                    level.setBlock(at.above(), Blocks.STONE.defaultBlockState(), quietly);
                    level.setBlock(at, ModBlocks.LOGIC_PAD.get().defaultBlockState()
                            .setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.EAST), true), quietly);
                    loadsNothing(helper, forced, "a pad that is put there");
                    if (!(level.getBlockEntity(at) instanceof LogicPadBlockEntity block)) {
                        throw new GameTestAssertException("the rig: no pad at the edge");
                    }
                    block.addFace(Direction.EAST);
                    PadFace pad = block.face(Direction.EAST);
                    LinkNetworkManager manager = manager(helper);
                    UUID network = manager.create("Edge", level.dimension());
                    manager.join(pad, network);
                    loadsNothing(helper, forced, "a pad that joins a network");
                    PadChannel link = pad.link(ITEMS, TransferKind.REDSTONE);
                    for (SignalSource source : SignalSource.values()) {
                        link.setSignalSource(source);
                        helper.assertValueEqual(pad.readSignal(ITEMS), 0, "what " + source + " reads with nothing there");
                        loadsNothing(helper, forced, "reading " + source);
                    }
                    helper.assertTrue(!block.readPower(level), "nothing powers the pad");
                    loadsNothing(helper, forced, "asking whether it is powered");
                    NetworkOverview.Pad row = manager.overviewPad(network, pad.ref());
                    helper.assertTrue(row != null && row.loaded(), "the overview has the pad: " + row);
                    loadsNothing(helper, forced, "the overview's row");

                    level.setBlock(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), quietly);
                    link.setSignalSource(SignalSource.SIGNAL);
                    helper.assertValueEqual(pad.readSignal(ITEMS), 15, "a block of redstone on the side that is loaded");
                    helper.assertTrue(block.readPower(level), "and it powers the pad");
                    loadsNothing(helper, forced, "reading that");
                    manager.join(pad, null);
                    level.setChunkForced(forced.x, forced.z, false);
                })
                .thenSucceed();
    }

    private static void loadsNothing(GameTestHelper helper, ChunkPos forced, String what) {
        helper.assertTrue(!helper.getLevel().hasChunk(forced.x + 3, forced.z), what + " loaded the chunk beyond the edge");
    }

    private static String whyNothingMoves(GameTestHelper helper, BlockPos pos) {
        PadFace pad = face(helper, pos);
        Component trouble = OverviewWindowText.trouble(manager(helper).overviewPad(pad.networkId(), pad.ref()));
        return trouble == null ? "" : ((TranslatableContents) trouble.getContents()).getKey();
    }

    /** The search goes by the label, the block, the place and the dimension, and an unloaded pad is found by its place. */
    @GameTest(template = PLATFORM)
    public static void aSearchFindsAPadByLabelBlockAndPlace(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        NetworkOverviewMenu window = new NetworkOverviewMenu(1, player.getInventory(), BlockPos.ZERO, null, NetworkOverview.EMPTY, Tab.PADS);
        window.acceptPads(List.of(
                new Row(0, Optional.of(pad(10, 64, -7, Blocks.FURNACE, ""))),
                new Row(1, Optional.of(pad(11, 64, -7, Blocks.BARREL, "Smelter out"))),
                new Row(3, Optional.of(pad(12, 64, -7, Blocks.BARREL, "ash"))),
                new Row(4, Optional.of(NetworkOverview.Pad.away(new PadRef(GlobalPos.of(Level.NETHER, new BlockPos(500, 30, 2)), Direction.UP))))));
        helper.assertValueEqual(window.found(""), List.of(3, 1, 0, 4), "all of them: the labelled by label, then as they came");
        helper.assertValueEqual(window.found("  SMELT "), List.of(1), "by the label, whatever its case");
        helper.assertValueEqual(window.found(Blocks.BARREL.getName().getString()), List.of(3, 1), "by the block, labelled or not");
        helper.assertValueEqual(window.found("10 64"), List.of(0), "by the place");
        helper.assertValueEqual(window.found("500 30 2"), List.of(4), "an unloaded pad by its place");
        helper.assertValueEqual(window.found("nether"), List.of(4), "and by its dimension");
        helper.assertValueEqual(window.found("no such"), List.of(), "and nothing by what nothing has");
        helper.succeed();
    }

    /** A click on a tab, a kind or a channel is answered on the next tick with what was picked, and then once a second. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aClickIsAnsweredAtOnceAndTheRestOnceASecond(GameTestHelper helper) {
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        send(helper, TransferKind.ENERGY);
        ServerPlayer player = testPlayer(helper);
        UUID network = face(helper, SOURCE_PAD).networkId();
        NetworkOverviewMenu menu = overview(helper, player, network, helper.absolutePos(SOURCE_PAD), Tab.LIVE);
        NetworkOverviewMenu window = windowOf(helper, player, network, Tab.LIVE);
        helper.assertValueEqual(window.kind(), TransferKind.ENERGY, "a network of nothing but energy opens on energy");
        helper.assertTrue(window.channels().size() == 1 && window.channels().getFirst().channel() == ITEMS, "with the channel that carries it");
        window.accept(menu.lookAtTraffic().orElseThrow(() -> new GameTestAssertException("the first look tells the window something")));
        helper.assertTrue(menu.lookAtTraffic().isEmpty(), "and nothing more in the same second");
        helper.assertValueEqual(window.seconds(), 0, "columns in the chart before a second has passed");

        player.containerMenu = menu;
        helper.assertTrue(menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_TAB_BASE + Tab.INJECTORS.ordinal()), "a tab is a button");
        window.accept(menu.lookAtTraffic().orElseThrow(() -> new GameTestAssertException("a click on a tab is answered at once")));
        helper.assertTrue(window.tab() == Tab.INJECTORS && window.injectors().size() == 1 && window.injectors().getFirst().loaded(),
                "with that tab and its injectors");
        menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_TAB_BASE + Tab.LIVE.ordinal());
        menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_KIND_BASE + NetworkOverviewMenu.KINDS.indexOf(TransferKind.FLUID));
        menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_CHANNEL_BASE + 1 + 15);
        window.accept(menu.lookAtTraffic().orElseThrow(() -> new GameTestAssertException("a click on a channel is answered at once")));
        helper.assertTrue(window.tab() == Tab.LIVE && window.kind() == TransferKind.FLUID && window.channel() == 15, "with what was picked");
        menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_CHANNEL_BASE);
        window.accept(menu.lookAtTraffic().orElseThrow(() -> new GameTestAssertException("and so is one on the whole network")));
        helper.assertValueEqual(window.channel(), NetworkLedger.EVERY_CHANNEL, "the whole network's button");
        helper.assertTrue(!menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_CHANNEL_BASE + 17), "there is no seventeenth channel");

        int[] told = {0};
        helper.startSequence()
                .thenExecuteFor(60, () -> menu.lookAtTraffic().ifPresent(live -> {
                    told[0]++;
                    window.accept(live);
                }))
                .thenExecute(() -> {
                    helper.assertTrue(told[0] == 3 || told[0] == 2, "times the window is told in sixty ticks: " + told[0]);
                    helper.assertValueEqual(window.seconds(), told[0], "columns in the chart");
                })
                .thenSucceed();
    }

    /** The chart holds two minutes, a column a second, and a channel's rate is the middle of its last ten. */
    @GameTest(template = PLATFORM)
    public static void theChartHoldsTwoMinutesAndARateIsTenSecondsMiddle(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        NetworkOverviewMenu window = new NetworkOverviewMenu(1, player.getInventory(), BlockPos.ZERO, null, NetworkOverview.EMPTY, Tab.LIVE);
        window.accept(news(0, 0, 0));
        helper.assertValueEqual(window.seconds(), 0, "columns before anything was counted");
        for (int second = 1; second <= 130; second++) {
            window.accept(news(second, Math.min(second, NetworkLedger.KEPT), second));
        }
        window.accept(news(130, NetworkLedger.KEPT, 9_999));
        helper.assertValueEqual(window.seconds(), NetworkOverviewMenu.CHART_SECONDS, "columns after 130 seconds");
        helper.assertValueEqual(window.second(3, 0), 130L, "the last second, told twice and counted once");
        helper.assertValueEqual(window.second(3, 119), 11L, "the oldest column");
        helper.assertValueEqual(window.second(3, 120), 0L, "a column past the chart");
        helper.assertValueEqual(window.second(4, 0), 1L, "the other channel's");
        helper.assertValueEqual(window.second(NetworkLedger.EVERY_CHANNEL, 0), 131L, "the whole network's");
        // 121 to 130 are 1,255 over ten seconds of twenty ticks.
        helper.assertTrue(Math.abs(window.perTick(3) - 1_255 / 200.0) < 1e-9, "a channel's rate a tick: " + window.perTick(3));
        helper.assertTrue(Math.abs(window.thingPerTick(0) - 1_255 / 200.0) < 1e-9, "a thing's rate a tick: " + window.thingPerTick(0));
        helper.succeed();
    }

    /** What is sent is what arrives: the two payloads of the overview and the pad's, with every field set. */
    @GameTest(template = PLATFORM)
    public static void theOverviewsPayloadsArriveAsTheyWereSent(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.pad(helper, NEAR_PAD, Direction.NORTH);
        barrel(helper, NEAR);
        send(helper, TransferKind.FLUID);
        face(helper, SOURCE_PAD).setLabel("in");
        NetworkOverview overview = manager(helper).overview(face(helper, SOURCE_PAD).networkId());
        PadRef ref = face(helper, SOURCE_PAD).ref();
        NetworkOverview.Pad pad = manager(helper).overviewPad(overview.id(), ref);
        same(helper, OverviewPadsPayload.STREAM_CODEC, new OverviewPadsPayload(7, List.of(new Row(3, Optional.of(pad)),
                new Row(300, Optional.empty()),
                new Row(5, Optional.of(new NetworkOverview.Pad(ref.at(), Direction.UP, true, false, true, false, Blocks.BARREL, pad.links(), ""))),
                new Row(6, Optional.of(new NetworkOverview.Pad(ref.at(), Direction.UP, true, false, false, true, Blocks.BARREL, List.of(), ""))),
                new Row(4, Optional.of(NetworkOverview.Pad.away(ref))))));
        Live live = new Live(Tab.INJECTORS, TransferKind.CHEMICAL, NetworkLedger.EVERY_CHANNEL, 700, 10,
                List.of(new Flow(15, TransferKind.ENERGY, Long.MAX_VALUE), new Flow(0, TransferKind.ITEM, 1)), true,
                Optional.of(List.of(FilterContents.Entry.ofItem(IRON), FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1)),
                        FilterContents.Entry.ofChemical(GAS))), List.of(5L, 6_000_000_000L, 7L),
                manager(helper).overviewInjectors(overview.id()), Optional.of(overview), true);
        same(helper, OverviewLivePayload.STREAM_CODEC, new OverviewLivePayload(8, live));
        same(helper, OverviewLivePayload.STREAM_CODEC, new OverviewLivePayload(9, news(2, 2, 40)));
        CompoundTag tag = new CompoundTag();
        tag.putString("Label", "in");
        same(helper, OpenPadPayload.STREAM_CODEC, new OpenPadPayload(10, tag));
        helper.succeed();
    }

    // ------------------------------------------------------------------ a pad's window from its row

    /**
     * From a row twenty blocks away: the pad's own window opens, a click in it changes that pad,
     * its network line leads back to the list, and it closes when the pad leaves the network.
     */
    @GameTest(template = FIELD)
    public static void aPadsWindowOpensFromItsRowAndLeadsBack(GameTestHelper helper) {
        BlockPos afar = new BlockPos(20, 1, 20);
        ServerPlayer player = besideTheSource(helper, afar);
        UUID network = face(helper, SOURCE_PAD).networkId();
        NetworkOverviewMenu menu = overview(helper, player, network, helper.absolutePos(SOURCE_PAD), Tab.PADS);
        player.containerMenu = menu;
        press(helper, player, menu, afar.south());
        LogicPadMenu window = LogicPadTests.padWindow(helper, player);
        helper.assertTrue(window.isFromAfar() && window.stillValid(player), "the far pad's window is open, and stays open from here");

        PadFace far = face(helper, afar.south());
        boolean before = far.link(ITEMS, TransferKind.ITEM).insertEnabled();
        helper.assertTrue(window.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT), "a role is a button in it");
        helper.assertTrue(far.link(ITEMS, TransferKind.ITEM).insertEnabled() != before, "and the click is the far pad's");

        window.clickMenuButton(player, LogicPadMenu.BUTTON_NETWORK_PICK);
        helper.assertTrue(player.containerMenu instanceof NetworkOverviewMenu back && back.tab() == Tab.PADS && back.overview().id().equals(network),
                "its network line leads back to the pads' list, but to " + player.containerMenu.getClass().getSimpleName());

        menu = (NetworkOverviewMenu) player.containerMenu;
        press(helper, player, menu, afar.south());
        window = LogicPadTests.padWindow(helper, player);
        manager(helper).leave(far);
        helper.assertTrue(!window.stillValid(player), "and it closes when the pad is no longer on the network");
        helper.succeed();
    }

    /**
     * The viewer's client need not have the far pad at all: its window is built from the opening
     * packet and told again after every change.
     */
    @GameTest(template = FIELD)
    public static void aPadsWindowFromAfarShowsWhatTheServerTellsIt(GameTestHelper helper) {
        BlockPos afar = new BlockPos(20, 1, 20);
        ServerPlayer player = besideTheSource(helper, afar);
        PadFace far = face(helper, afar.south());
        far.setLabel("Over the hill");
        far.link(ITEMS, TransferKind.ITEM).setRole(false, true);
        NetworkOverviewMenu menu = overview(helper, player, far.networkId(), helper.absolutePos(SOURCE_PAD), Tab.PADS);
        player.containerMenu = menu;
        press(helper, player, menu, afar.south());
        LogicPadMenu window = LogicPadTests.padWindow(helper, player);
        LogicPadMenu seen = new LogicPadMenu(window.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        PadFace shown = seen.face();
        helper.assertTrue(seen.isFromAfar() && shown != null && shown != far, "the client's window has a pad of its own");
        helper.assertValueEqual(shown.label(), "Over the hill", "its label");
        helper.assertTrue(shown.link(ITEMS, TransferKind.ITEM).extractEnabled() && !shown.link(ITEMS, TransferKind.ITEM).insertEnabled(), "and its roles");

        window.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.runAfterDelay(2, () -> {
            window.broadcastChanges();
            if (!(LogicPadTests.toldLast(player) instanceof OpenPadPayload told)) {
                throw new GameTestAssertException("after a click the window is told of the pad again");
            }
            helper.assertValueEqual(told.containerId(), window.containerId, "the window it is for");
            seen.acceptPad(told.pad());
            helper.assertValueEqual(seen.face().link(ITEMS, TransferKind.ITEM).insertEnabled(), far.link(ITEMS, TransferKind.ITEM).insertEnabled(),
                    "In, as the client has it after the click");
            helper.assertTrue(far.link(ITEMS, TransferKind.ITEM).insertEnabled(), "the rig: which was switched on");
            helper.succeed();
        });
    }

    /** From afar the window asks what a click at the pad would: a claim, the network, the dimension; and it closes with the viewer's distance. */
    @GameTest(template = FIELD)
    public static void aPadsWindowDoesNotOpenPastAClaim(GameTestHelper helper) {
        BlockPos afar = new BlockPos(20, 1, 20);
        ServerPlayer player = besideTheSource(helper, afar);
        UUID network = face(helper, SOURCE_PAD).networkId();
        NetworkOverviewMenu menu = overview(helper, player, network, helper.absolutePos(SOURCE_PAD), Tab.PADS);
        player.containerMenu = menu;
        BlockPos claimed = helper.absolutePos(afar.south());
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(claimed)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            press(helper, player, menu, afar.south());
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertTrue(player.containerMenu == menu && menu.refused(), "a claim keeps the window shut, and the overview says it did not open");
        press(helper, player, menu, afar.south());
        LogicPadMenu window = LogicPadTests.padWindow(helper, player);
        player.setPos(helper.absoluteVec(new Vec3(12, 2, 12)));
        helper.assertTrue(!window.stillValid(player) && !menu.stillValid(player), "both close when the viewer walks off");

        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 3.5)));
        player.containerMenu = menu;
        manager(helper).leave(face(helper, afar.south()));
        press(helper, player, menu, afar.south());
        helper.assertTrue(player.containerMenu == menu && menu.refused(), "a pad off the network does not open");
        helper.assertTrue(!menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_PAD_BASE + 5_000), "and a row past the list is no button");
        helper.succeed();
    }

    /** A guest the owner takes off the network is out of its overview and of a pad's window opened from it. */
    @GameTest(template = PLATFORM)
    public static void theOverviewClosesForAGuestTakenOffTheNetwork(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ov-owner");
        ServerPlayer guest = testPlayer(helper, "ov-guest");
        guest.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        LinkNetworkManager manager = manager(helper);
        UUID mine = manager.create("Private " + UUID.randomUUID(), helper.getLevel().dimension(), owner);
        helper.assertTrue(manager.invite(mine, owner, guest.getUUID(), "ov-guest"), "the guest is invited");
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        manager.join(face(helper, SOURCE_PAD), mine);
        NetworkOverviewMenu menu = overview(helper, guest, mine, helper.absolutePos(SOURCE_PAD), Tab.PADS);
        guest.containerMenu = menu;
        press(helper, guest, menu, SOURCE_PAD);
        LogicPadMenu window = LogicPadTests.padWindow(helper, guest);
        helper.assertTrue(menu.stillValid(guest) && window.stillValid(guest), "an invited guest has both windows");
        helper.assertTrue(manager.removeMember(mine, owner, guest.getUUID()), "the owner takes the guest off");
        helper.assertTrue(!menu.stillValid(guest), "and the overview is no longer the guest's");
        helper.assertTrue(!window.stillValid(guest), "nor is the pad's window");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what it costs

    /**
     * [perf] What an open overview costs: the same sends counted and not counted, and one look at
     * a hundred and twenty-eight pads. Nobody looking, a send pays one null check.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void anOpenOverviewCostsLittle(GameTestHelper helper) {
        List<PadFace> pads = twoHundredPads(helper);
        ServerPlayer player = testPlayer(helper);
        UUID network = network(helper, player, pads);
        Container from = barrel(helper, new BlockPos(1, 1, 1));
        Container to = barrel(helper, new BlockPos(3, 1, 1));
        for (int slot = 0; slot < 27; slot++) {
            from.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.IRON_INGOT : Items.GOLD_INGOT, 64));
        }
        LogicPadTests.pad(helper, new BlockPos(1, 1, 2), Direction.NORTH);
        LogicPadTests.pad(helper, new BlockPos(3, 1, 2), Direction.NORTH);
        PadFace sender = face(helper, new BlockPos(1, 1, 2));
        PadFace receiver = face(helper, new BlockPos(3, 1, 2));
        PadChannel out = sender.link(ITEMS, TransferKind.ITEM);
        out.setRole(false, true);
        receiver.link(ITEMS, TransferKind.ITEM).setRole(true, false);
        NetworkOverviewMenu menu = overview(helper, player, network, helper.absolutePos(BlockPos.ZERO), Tab.PADS);
        NetworkLedger traffic = manager(helper).watch(network);
        IItemHandler source = new InvWrapper(from);
        int sends = 2_000;
        helper.runAfterDelay(5, () -> {
            double[] best = {Double.MAX_VALUE, Double.MAX_VALUE};
            for (int round = 0; round < 8; round++) {
                for (int counted = 0; counted < 2; counted++) {
                    long start = System.nanoTime();
                    for (int n = 0; n < sends; n++) {
                        int moved = LinkTransfer.moveItems(out, out.distribution(PadAction.OUT), source, List.of(receiver), ITEMS, 64,
                                new LinkTransfer.PassRefusals(), counted == 1 ? traffic : null);
                        if (moved > 0) {
                            // Back where it was, so every send is the same send.
                            to.clearContent();
                            for (int slot = 0; slot < 3; slot++) {
                                from.setItem(slot, new ItemStack(slot % 2 == 0 ? Items.IRON_INGOT : Items.GOLD_INGOT, 64));
                            }
                        } else {
                            throw new GameTestAssertException("the rig: a send moves nothing");
                        }
                    }
                    best[counted] = Math.min(best[counted], (System.nanoTime() - start) / 1e3 / sends);
                }
            }
            looks(menu);
            double look = Double.MAX_VALUE;
            for (int round = 0; round < 200; round++) {
                // Two looks go once over the 202 pads.
                long start = System.nanoTime();
                for (int tick = 0; tick < 2 * NetworkOverviewMenu.LOOK_EVERY; tick++) {
                    menu.lookAtPads();
                }
                look = Math.min(look, (System.nanoTime() - start) / 1e6);
            }
            LOGGER.info("[perf] a send takes {} us uncounted and {} us counted while an overview is open; the overview looks at 202 pads in {} ms at best",
                    String.format(java.util.Locale.ROOT, "%.2f", best[0]), String.format(java.util.Locale.ROOT, "%.2f", best[1]),
                    String.format(java.util.Locale.ROOT, "%.3f", look));
            helper.assertTrue(best[1] < best[0] * 3 + 5, "a counted send costs " + best[1] + " us and an uncounted one " + best[0]);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ helpers

    /** Asks for the source pad's network's count, as an open window does every tick. */
    private static NetworkLedger watched(GameTestHelper helper) {
        NetworkLedger traffic = manager(helper).watch(face(helper, SOURCE_PAD).networkId());
        if (traffic == null) {
            throw new GameTestAssertException("the rig: the source pad's network is there to be watched");
        }
        return traffic;
    }

    private static String counted(NetworkLedger traffic, int channel, TransferKind kind) {
        List<String> things = new ArrayList<>();
        for (NetworkLedger.Moved moved : traffic.busiest(channel, kind, 16)) {
            FilterContents.Entry what = moved.what();
            things.add(moved.amount() + " " + (what.isFluid() ? what.fluid().getFluidHolder().getKey().location().getPath()
                    : what.isChemical() ? what.chemical().orElseThrow().getPath()
                    : what.item().getItemHolder().getKey().location().getPath()));
        }
        return String.join(", ", things);
    }

    /** Looks every tick until the seconds add up to this much, and a second later they still do. */
    private static void waitForTheCount(GameTestHelper helper, TransferKind kind, long amount, String things) {
        watched(helper);
        int[] second = {0};
        long[] sum = {0};
        Runnable look = () -> {
            NetworkLedger traffic = watched(helper);
            if (traffic.seconds() != second[0]) {
                second[0] = traffic.seconds();
                sum[0] += traffic.lastSecond(ITEMS, kind);
            }
        };
        helper.startSequence()
                .thenWaitUntil(() -> {
                    look.run();
                    helper.assertTrue(sum[0] >= amount, "the seconds add up to " + amount + ", but to " + sum[0]);
                })
                .thenExecuteFor(NetworkLedger.SECOND + 2, look)
                .thenExecute(() -> {
                    helper.assertValueEqual(sum[0], amount, "what the seconds add up to");
                    helper.assertValueEqual(counted(watched(helper), ITEMS, kind), things, "and by name");
                })
                .thenSucceed();
    }

    /** What the server's side of an open overview tells in the looks until it has gone round its list twice. */
    private static List<Row> looks(NetworkOverviewMenu menu) {
        List<Row> rows = new ArrayList<>();
        for (int tick = 0; tick < 4 * NetworkOverviewMenu.LOOK_EVERY; tick++) {
            rows.addAll(menu.lookAtPads());
        }
        return rows;
    }

    static NetworkOverviewMenu overview(GameTestHelper helper, ServerPlayer player, UUID network, BlockPos at, Tab tab) {
        NetworkOverview overview = manager(helper).overview(network);
        if (overview == null) {
            throw new GameTestAssertException("the rig: the network has an overview");
        }
        return new NetworkOverviewMenu(1, player.getInventory(), at, Direction.NORTH, overview, tab);
    }

    /** Another of the same, to be told what the first one tells: what the client has. */
    private static NetworkOverviewMenu windowOf(GameTestHelper helper, ServerPlayer player, UUID network, Tab tab) {
        return overview(helper, player, network, BlockPos.ZERO, tab);
    }

    /** Presses the open button of the pad at this place, once the list has it. */
    static void press(GameTestHelper helper, ServerPlayer player, NetworkOverviewMenu menu, BlockPos pad) {
        looks(menu);
        List<PadRef> places = new ArrayList<>(menu.places());
        for (int index = 0; index < places.size(); index++) {
            if (places.get(index).at().pos().equals(helper.absolutePos(pad))) {
                helper.assertTrue(menu.clickMenuButton(player, NetworkOverviewMenu.BUTTON_PAD_BASE + index), "the open button is a button");
                return;
            }
        }
        throw new GameTestAssertException("the overview does not list the pad at " + pad);
    }

    /** A pad on a barrel beside the player and one on a barrel over the hill, on the player's network. */
    static ServerPlayer besideTheSource(GameTestHelper helper, BlockPos afar) {
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        barrel(helper, afar);
        LogicPadTests.pad(helper, afar.south(), Direction.NORTH);
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 3.5)));
        network(helper, player, List.of(face(helper, SOURCE_PAD), face(helper, afar.south())));
        helper.assertTrue(!player.canInteractWithBlock(helper.absolutePos(afar.south()), 4.0), "the rig: the far pad is out of the player's reach");
        return player;
    }

    private static UUID network(GameTestHelper helper, ServerPlayer owner, List<PadFace> pads) {
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.create("Overview " + UUID.randomUUID(), helper.getLevel().dimension(), owner);
        pads.forEach(pad -> manager.join(pad, network));
        return network;
    }

    /** A hundred on a floor of stone and a hundred under it. */
    private static List<PadFace> twoHundredPads(GameTestHelper helper) {
        List<PadFace> pads = new ArrayList<>();
        for (Direction towards : new Direction[]{Direction.DOWN, Direction.UP}) {
            for (int x = 0; x < 10; x++) {
                for (int z = 0; z < 10; z++) {
                    BlockPos stone = new BlockPos(x, 5, z);
                    helper.setBlock(stone, Blocks.STONE);
                    BlockPos at = stone.relative(towards.getOpposite());
                    LogicPadTests.pad(helper, at, towards);
                    pads.add(face(helper, at, towards));
                }
            }
        }
        return pads;
    }

    /** Whatever keeps a pad from moving anything says in its row's tooltip what to do about it, right under it; a pad that can has none of it. */
    @GameTest(template = "empty")
    public static void whateverKeepsAPadFromMovingSaysWhatToDo(GameTestHelper helper) {
        GlobalPos at = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        List<NetworkOverview.Link> set = List.of(new NetworkOverview.Link(0, TransferKind.ITEM, true, false, false));
        Map<StandingPads.Why, NetworkOverview.Pad> pads = new EnumMap<>(StandingPads.Why.class);
        pads.put(StandingPads.Why.UNLOADED, new NetworkOverview.Pad(at, Direction.UP, false, false, false, false, Blocks.AIR, List.of(), ""));
        pads.put(StandingPads.Why.OUT_OF_REACH, new NetworkOverview.Pad(at, Direction.UP, true, false, false, false, Blocks.BARREL, set, ""));
        pads.put(StandingPads.Why.PAUSED, new NetworkOverview.Pad(at, Direction.UP, true, true, true, false, Blocks.BARREL, set, ""));
        pads.put(StandingPads.Why.UNSET, new NetworkOverview.Pad(at, Direction.UP, true, true, false, false, Blocks.BARREL, List.of(), ""));
        pads.put(StandingPads.Why.SYSTEM_OFF, new NetworkOverview.Pad(at, Direction.UP, true, true, false, true, Blocks.BARREL, set, ""));
        List<String> wrong = new ArrayList<>();
        pads.forEach((why, pad) -> {
            List<String> says = OverviewWindowText.standing(pad, Component.literal("32")).stream().map(PadPressTests::key).toList();
            int trouble = says.indexOf(PadPressTests.key(OverviewWindowText.trouble(pad)).replace(".out.short", ".out"));
            if (trouble < 0 || trouble + 1 >= says.size() || !says.get(trouble + 1).equals(PadPressTests.key(StatisticsWindowText.advice(why)))) {
                wrong.add(why + " says " + says);
            }
        });
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " troubles of a pad do not say what to do: " + wrong);
        NetworkOverview.Pad runs = new NetworkOverview.Pad(at, Direction.UP, true, true, false, false, Blocks.BARREL, set, "");
        helper.assertTrue(OverviewWindowText.trouble(runs) == null && OverviewWindowText.standing(runs, Component.literal("32")).size() == 1,
                "a pad that can move things says only that it is in reach");
        helper.succeed();
    }

    private static NetworkOverview.Pad pad(int x, int y, int z, Block host, String label) {
        return new NetworkOverview.Pad(GlobalPos.of(Level.OVERWORLD, new BlockPos(x, y, z)), Direction.NORTH, true, true, false, false, host, List.of(), label);
    }

    /** A second in which channel 3 moved this many items and channel 4 one; the busiest thing has the last ten seconds' worth of a count that goes up by one. */
    private static Live news(int second, int kept, long amount) {
        return new Live(Tab.LIVE, TransferKind.ITEM, 3, second, kept, List.of(new Flow(3, TransferKind.ITEM, amount), new Flow(4, TransferKind.ITEM, 1)),
                false, Optional.of(List.of(FilterContents.Entry.ofItem(IRON))), List.of(1_255L), List.of(), Optional.empty(), false);
    }

    private static <T> void same(GameTestHelper helper, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, T payload) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        codec.encode(buffer, payload);
        T arrived = codec.decode(buffer);
        helper.assertValueEqual(arrived, payload, "what arrives");
        helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
    }
}
