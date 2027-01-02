package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.AddOnTabs;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.CraftingRecipePayload;
import dev.symo.actualgenerators.network.DepotListPayload;
import dev.symo.actualgenerators.network.OverviewLivePayload;
import dev.symo.actualgenerators.network.PickerSnapshotPayload;
import dev.symo.actualgenerators.network.StatisticsPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CraftingGrids;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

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

    /**
     * The doors that make a whole list anew: the Linking Tool on a pad and on an injector, on a network and on none, and into the air,
     * the presses that open one window out of another and the way back, and the clicks that give a network another reach. Mutation: a
     * door does not ask {@link Costly}.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200, skyAccess = true)
    public static void aStormAtEveryDoorOpensAFewWindows(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-doors");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 3))));
        LogicPadTests.barrel(helper, BARREL);
        LogicPadTests.pad(helper, PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, PAD);
        BlockPos injectorAt = new BlockPos(3, 2, 1);
        EnergyInjectorBlockEntity injector = LogicPadTests.injectorAt(helper, injectorAt);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = manager.create("Doors", helper.getLevel().dimension(), player);
        int[] windows = new int[1];
        AbstractContainerMenu[] last = {player.containerMenu};
        Runnable look = () -> {
            if (player.containerMenu != last[0]) {
                last[0] = player.containerMenu;
                windows[0] += last[0] == player.inventoryMenu ? 0 : 1;
            }
        };
        IntSupplier opened = () -> windows[0];
        Runnable on = () -> {
            manager.join(pad, network, player);
            manager.joinInjector(injector, network, player);
        };
        Runnable off = () -> {
            manager.leave(pad);
            manager.leaveInjector(injector);
        };
        ItemStack tool = ModItems.LINKING_TOOL.toStack();
        tool.set(ModDataComponents.LAST_NETWORK.get(), network);
        IntConsumer onThePad = press -> {
            LogicPadTests.rightClick(helper, player, PAD, false);
            look.run();
        };
        IntConsumer onTheInjector = press -> {
            LogicPadTests.rightClick(helper, player, injectorAt, false);
            look.run();
        };
        Runnable withTheTool = () -> {
            player.closeContainer();
            look.run();
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        };
        LinkedPlace padPlace = new LinkedPlace(helper.absolutePos(PAD), Direction.NORTH);
        LinkedPlace injectorPlace = new LinkedPlace(helper.absolutePos(injectorAt), null);
        List<Storm> storms = new ArrayList<>();
        storms.add(new Storm("the Linking Tool on a pad on no network", () -> {
            off.run();
            withTheTool.run();
        }, onThePad, opened));
        storms.add(new Storm("the Linking Tool on an injector on none", withTheTool, onTheInjector, opened));
        storms.add(new Storm("the Linking Tool on a pad on a network", () -> {
            on.run();
            withTheTool.run();
        }, onThePad, opened));
        storms.add(new Storm("the Linking Tool on an injector on a network", withTheTool, onTheInjector, opened));
        storms.add(new Storm("the Linking Tool into the air", () -> {
            withTheTool.run();
            player.setXRot(-90);
        }, press -> {
            GearRigs.useInTheAir(helper, player, false);
            look.run();
        }, opened));
        for (LinkedPlace place : List.of(padPlace, injectorPlace)) {
            String whose = place == padPlace ? "a pad's " : "an injector's ";
            for (boolean statistics : new boolean[]{false, true}) {
                int button = place == padPlace ? statistics ? LogicPadMenu.BUTTON_STATISTICS : LogicPadMenu.BUTTON_NETWORK_PICK
                        : statistics ? MachineMenu.BUTTON_STATISTICS : EnergyInjectorMenu.BUTTON_NETWORK_PICK;
                storms.add(new Storm(whose + (statistics ? "statistics" : "networks") + " and back", () -> {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    Windows.openAt(player, place);
                    look.run();
                }, press -> {
                    if (press % 2 == 0) {
                        click(player, button);
                    } else {
                        Windows.back(player);
                    }
                    look.run();
                }, opened));
            }
        }
        IntSupplier reached = () -> pad.host().syncs();
        storms.add(new Storm("a Link Range Upgrade in and out", () -> {
            Windows.openAt(player, injectorPlace);
            player.containerMenu.setCarried(ModItems.LINK_RANGE_UPGRADE.toStack());
        }, press -> player.containerMenu.clicked(EnergyInjectorBlockEntity.SLOT_RANGE, 0, ClickType.PICKUP, player), reached));
        storms.add(new Storm("a Link Range Upgrade shifted in and out", () -> {
            player.closeContainer();
            player.getInventory().clearContent();
            injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE, ItemStack.EMPTY);
            player.getInventory().setItem(9, ModItems.LINK_RANGE_UPGRADE.toStack());
            Windows.openAt(player, injectorPlace);
        }, press -> {
            AbstractContainerMenu window = player.containerMenu;
            for (Slot slot : List.copyOf(window.slots)) {
                if (slot.getItem().is(ModItems.LINK_RANGE_UPGRADE.get())) {
                    window.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                    return;
                }
            }
        }, reached));

        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence();
        for (Storm storm : storms) {
            steps.thenExecuteAfter(2, storm.open).thenExecuteAfter(2, () -> {
                int before = storm.reached.getAsInt();
                for (int press = 0; press < PRESSES; press++) {
                    storm.press.accept(press);
                }
                int times = storm.reached.getAsInt() - before;
                if (times > Costly.A_TICK || times < 1) {
                    wrong.add(storm.what + ": " + times);
                }
            });
        }
        steps.thenExecute(() -> {
            player.closeContainer();
            off.run();
            manager.delete(network, player);
            helper.assertTrue(wrong.isEmpty(), PRESSES + " clicks in a tick are to open a window or reach the network's pads 1 to " + Costly.A_TICK + " times: " + wrong);
        }).thenSucceed();
    }

    /**
     * A Depot tells its whole list, or what changed in it, after a click that put something in. The game looks after every click, so a
     * storm of them sent as many lists; one goes a tick, and the next has what the storm came to. Mutation: {@code StoreMenu.sendSoon}
     * lets every look send.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aStormOfClicksInADepotSendsItsListOnceATick(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(1, 1, 1), 5);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.DIRT), 10);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-depot");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(rig.controllerPos().north())));
        IntSupplier lists = told(player, DepotListPayload.class);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    rig.depot();
                    LogicPadTests.rightClick(helper, player, rig.controllerPos(), false);
                    player.containerMenu.broadcastChanges();
                    helper.assertValueEqual(lists.getAsInt(), 1, "the rig: the lists a window that just opened was sent");
                    player.containerMenu.setCarried(new ItemStack(Items.DIRT, 60));
                    for (int press = 0; press < 30; press++) {
                        click(player, DepotMenu.BUTTON_PUT_ONE);
                    }
                    helper.assertValueEqual(player.containerMenu.getCarried().getCount(), 30, "the rig: dirt on the cursor after thirty presses");
                    helper.assertTrue(lists.getAsInt() <= 2, "thirty presses in the tick of a list sent " + (lists.getAsInt() - 1) + " more");
                })
                .thenExecuteAfter(1, () -> {
                    int before = lists.getAsInt();
                    player.containerMenu.broadcastChanges();
                    helper.assertValueEqual(lists.getAsInt() - before, 1, "the lists sent in the tick after");
                    long said = LogicPadTests.toldLast(player) instanceof DepotListPayload list ? list.rows().stream().mapToLong(DepotMenu.Row::count).sum() : -1;
                    helper.assertValueEqual(said, 40L, "the dirt that list tells of");
                    for (int press = 0; press < 30; press++) {
                        click(player, DepotMenu.BUTTON_PUT_ONE);
                    }
                    helper.assertTrue(lists.getAsInt() - before <= 2, "thirty more presses sent " + (lists.getAsInt() - before - 1) + " more lists");
                    player.closeContainer();
                })
                .thenSucceed();
    }

    /**
     * The presses of the crafting page: a craft, a recipe out of a recipe viewer, another result and another tab are worked out a few
     * times a tick. Mutation: the page does not ask {@link Costly} before a craft.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aStormAtTheCraftingAddOnCraftsAFewTimes(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(1, 1, 1), 5).with(StoreAddOn.values());
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.OAK_PLANKS), 5_000);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-crafts");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(rig.controllerPos().north())));
        int[] counted = new int[2];
        ResourceLocation stick = ResourceLocation.withDefaultNamespace("stick");
        ResourceLocation button = ResourceLocation.withDefaultNamespace("oak_button");
        Runnable open = () -> {
            player.getInventory().clearContent();
            Windows.open(player, rig.addOn(StoreAddOn.CRAFTING));
            CraftingGrids.of(player, rig.depot()).mark(helper.getLevel().getRecipeManager().byKey(stick).orElseThrow());
        };
        List<Storm> storms = new ArrayList<>();
        storms.add(new Storm("a craft", open, press -> click(player, CraftingAddOnMenu.BUTTON_CRAFT), () -> player.getInventory().countItem(Items.STICK) / 4));
        storms.add(new Storm("a stack of them", open, press -> {
            player.getInventory().clearContent();
            click(player, CraftingAddOnMenu.BUTTON_CRAFT_A_STACK);
            counted[0] += player.getInventory().isEmpty() ? 0 : 1;
        }, () -> counted[0]));
        IntSupplier marks = () -> CraftingGrids.of(player, rig.depot()).changes();
        storms.add(new Storm("another result", open, press -> click(player, CraftingAddOnMenu.BUTTON_RESULT), marks));
        storms.add(new Storm("a recipe of a recipe viewer", open, press -> CraftingRecipePayload.handle(new CraftingRecipePayload(player.containerMenu.containerId,
                press % 2 == 0 ? button : stick), new ServerPayloadContext(player.connection, CraftingRecipePayload.TYPE.id())), marks));
        storms.add(new Storm("another tab", open, press -> {
            AbstractContainerMenu before = player.containerMenu;
            click(player, AddOnTabs.button(press % 2 == 0 ? StoreAddOn.VOID : StoreAddOn.CRAFTING));
            counted[1] += player.containerMenu == before ? 0 : 1;
        }, () -> counted[1]));
        List<String> wrong = new ArrayList<>();
        var steps = helper.startSequence().thenIdle(5);
        for (Storm storm : storms) {
            steps.thenExecuteAfter(2, storm.open).thenExecuteAfter(2, () -> {
                int before = storm.reached.getAsInt();
                for (int press = 0; press < PRESSES; press++) {
                    storm.press.accept(press);
                }
                int times = storm.reached.getAsInt() - before;
                if (times > Costly.A_TICK || times < 1) {
                    wrong.add(storm.what + ": " + times);
                }
            });
        }
        steps.thenExecute(() -> {
            player.closeContainer();
            helper.assertTrue(wrong.isEmpty(), PRESSES + " presses in a tick are to be answered 1 to " + Costly.A_TICK + " times: " + wrong);
        }).thenSucceed();
    }

    /**
     * Another form for what pipes see of a metal is written down, lays the slots anew and has the storage systems at the doors look again.
     * Mutation: {@code DepotMenu} does not ask {@link Costly} before it.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aStormOnTheFormPipesSeeTurnsItAFewTimes(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, new BlockPos(1, 1, 1), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 100);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-show-as-storm");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(rig.controllerPos().north())));
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    LogicPadTests.rightClick(helper, player, rig.controllerPos(), false);
                    player.containerMenu.broadcastChanges();
                })
                .thenExecuteAfter(2, () -> {
                    int before = rig.depot().changes();
                    for (int press = 0; press < PRESSES; press++) {
                        click(player, DepotMenu.BUTTON_SHOW_AS);
                    }
                    int times = rig.depot().changes() - before;
                    helper.assertTrue(times >= 1 && times <= Costly.A_TICK, PRESSES + " presses in a tick are to be answered 1 to " + Costly.A_TICK + " times: " + times);
                    player.closeContainer();
                })
                .thenSucceed();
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
