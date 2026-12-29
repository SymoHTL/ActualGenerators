package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.OverviewLivePayload;
import dev.symo.actualgenerators.network.PickerSnapshotPayload;
import dev.symo.actualgenerators.network.StatisticsPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** A client that sends a hundred presses in one tick: what a press costs the server and the other clients is paid a few times. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PressStormTests {
    private static final String PLATFORM = "platform";
    private static final int PRESSES = 100;
    private static final BlockPos BARREL = new BlockPos(1, 2, 1);
    private static final BlockPos PAD = BARREL.south();

    private PressStormTests() {
    }

    /** A press, and how often it has reached the network's pads or a client since the count was last asked. */
    private record Storm(String what, Runnable open, IntConsumer press, IntSupplier reached) {
    }

    /**
     * Every press that goes to all pads of a network, builds the whole list of networks or tells a window all it shows, through
     * the packet a click sends. Mutation: {@code isTooOften} says no, or the window looks without {@code OnceATick}.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStormOfPressesReachesTheNetworkAFewTimes(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-storm");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        LogicPadTests.barrel(helper, BARREL);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, PAD);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Storm", helper.getLevel().dimension(), player);
        manager.join(pad, network, player);
        LinkedPlace place = new LinkedPlace(helper.absolutePos(PAD), Direction.NORTH);
        Runnable picker = () -> NetworkPickerMenu.open(player, helper.getLevel(), place);
        IntConsumer pickerButton = id -> click(player, LogicPadTests.picker(helper, player).pressOf(id));
        List<Storm> storms = new ArrayList<>();
        int[] named = new int[1];
        storms.add(new Storm("a network's colour", picker, press -> pickerButton.accept(NetworkPickerMenu.BUTTON_COLOUR_BASE + 1 + press % 2),
                () -> pad.host().syncs()));
        storms.add(new Storm("who may use a network", picker, press -> pickerButton.accept(NetworkPickerMenu.BUTTON_SHARED), told(player, PickerSnapshotPayload.class)));
        storms.add(new Storm("a network's name", picker, press -> LogicPadTests.picker(helper, player).rename(player, network, "Storm " + press),
                told(player, PickerSnapshotPayload.class)));
        storms.add(new Storm("a channel's name", () -> Windows.openAt(player, place), press -> {
            LogicPadTests.padWindow(helper, player).setChannelName(3, "ch " + press);
            // Whoever is told of it stands in the server's list, and a test's player does not.
            named[0] += manager.channelNames(network).get(3).equals("ch " + press) ? 1 : 0;
        }, () -> named[0]));
        storms.add(new Storm("a channel in the overview", () -> NetworkOverviewMenu.open(player, place, overview(manager, network), NetworkOverviewMenu.Tab.LIVE),
                press -> click(player, NetworkOverviewMenu.BUTTON_CHANNEL_BASE + press % PadFace.CHANNELS), told(player, OverviewLivePayload.class)));
        storms.add(new Storm("a page of the statistics", () -> StatisticsMenu.openNetwork(player, network, null),
                press -> click(player, StatisticsMenu.BUTTON_RANGE_BASE + press % 2), told(player, StatisticsPayload.class)));

        List<String> tooOften = new ArrayList<>();
        var steps = helper.startSequence();
        for (Storm storm : storms) {
            steps.thenExecuteAfter(2, storm.open).thenExecuteAfter(2, () -> {
                int before = storm.reached.getAsInt();
                for (int press = 0; press < PRESSES; press++) {
                    storm.press.accept(press);
                }
                int reached = storm.reached.getAsInt() - before;
                if (reached > Costly.A_TICK || reached < 1) {
                    tooOften.add(storm.what + ": " + reached);
                }
            });
        }
        steps.thenExecute(() -> {
            player.closeContainer();
            manager.leave(pad);
            manager.delete(network, player);
            helper.assertTrue(tooOften.isEmpty(), PRESSES + " presses in a tick are to be answered 1 to " + Costly.A_TICK + " times: " + tooOften);
        }).thenSucceed();
    }

    /** The way a click comes in, with what the game does after one that was answered. */
    private static void click(ServerPlayer player, int button) {
        player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(player.containerMenu.containerId, button));
    }

    private static IntSupplier told(ServerPlayer player, Class<? extends CustomPacketPayload> what) {
        return () -> LogicPadTests.timesTold(player, what);
    }

    private static NetworkOverview overview(LinkNetworkManager manager, UUID network) {
        NetworkOverview overview = manager.overview(network);
        if (overview == null) {
            throw new GameTestAssertException("the rig: the network has an overview");
        }
        return overview;
    }
}
