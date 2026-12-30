package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.network.WindowLeadsBackPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * A window opened out of another one leads back to it, one at a time, however long the row is: closing shuts only the
 * innermost one, in every window. What Escape and the key in the header do on the client is not seen here: they ask
 * for {@link Windows#back} where the server has said there is a way.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WindowWayTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    /** Past the last button id any window of a block has. */
    private static final int BUTTONS = 1_000;
    /** Ticks after which a multiblock that was laid stands. */
    private static final int STANDS = 5;

    private WindowWayTests() {
    }

    /** A row of windows, each opened out of the one before. */
    private static final class Row {
        private final GameTestHelper helper;
        private final ServerPlayer player;
        private final Deque<Class<?>> open = new ArrayDeque<>();

        Row(GameTestHelper helper, ServerPlayer player, Class<?> first) {
            this.helper = helper;
            this.player = player;
            is(first, "the rig: the first window");
            helper.assertTrue(!saidToLeadBack(player), "a " + first.getSimpleName() + " opened by itself leads nowhere");
            open.push(first);
        }

        Row press(int button, Class<?> opens) {
            helper.assertTrue(player.containerMenu.clickMenuButton(player, button), "button " + button + " of the " + open.peek().getSimpleName() + " is a button");
            return opened(opens);
        }

        Row opened(Class<?> opens) {
            is(opens, "out of the " + open.peek().getSimpleName());
            helper.assertTrue(saidToLeadBack(player), "the player's game is told that the " + opens.getSimpleName() + " leads back to the " + open.peek().getSimpleName());
            open.push(opens);
            return this;
        }

        Row back() {
            String from = open.pop().getSimpleName();
            Windows.back(player);
            if (open.isEmpty()) {
                helper.assertTrue(player.containerMenu == player.inventoryMenu, "back from the first window closes it");
                return this;
            }
            is(open.peek(), "back from the " + from);
            helper.assertTrue(saidToLeadBack(player) == open.size() > 1, "after the way back from the " + from + " the " + open.peek().getSimpleName()
                    + (open.size() > 1 ? " still leads" : " no longer leads") + " to the window before it");
            return this;
        }

        void allTheWayBack() {
            while (!open.isEmpty()) {
                back();
            }
        }

        private void is(Class<?> wanted, String when) {
            helper.assertTrue(wanted.isInstance(player.containerMenu), when + " a " + wanted.getSimpleName() + " is open, but "
                    + player.containerMenu.getClass().getSimpleName());
            helper.assertTrue(!LogicPadTests.shutFirst(player), when + " the player's game shuts no window first: the mouse would jump to the middle");
        }
    }

    /** Whether the player's game was told last that the window it has open leads back. */
    private static boolean saidToLeadBack(ServerPlayer player) {
        return LogicPadTests.toldLast(player) instanceof WindowLeadsBackPayload told && told.containerId() == player.containerMenu.containerId;
    }

    @GameTest(template = FIELD)
    public static void theWindowsOfAStoreLeadBackOneByOne(GameTestHelper helper) {
        StoreRigs.Store store = StoreRigs.vault(helper, new BlockPos(1, 1, 1), 5).lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(store.floor().east())));
        helper.startSequence().thenExecuteAfter(STANDS, () -> hatchAndBack(helper, player, store)).thenSucceed();
    }

    private static void hatchAndBack(GameTestHelper helper, ServerPlayer player, StoreRigs.Store store) {
        store.vault();
        LogicPadTests.rightClick(helper, player, store.floor(), false);
        new Row(helper, player, HatchMenu.class).press(HatchMenu.BUTTON_CONTROLLER, FluxVaultMenu.class)
                .press(MachineMenu.BUTTON_STATISTICS, StatisticsMenu.class).allTheWayBack();
        LogicPadTests.rightClick(helper, player, store.floor(), false);
        Row row = new Row(helper, player, HatchMenu.class).press(HatchMenu.BUTTON_CONTROLLER, FluxVaultMenu.class);
        helper.setBlock(store.floor(), net.minecraft.world.level.block.Blocks.AIR);
        Windows.back(player);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "with the hatch gone the way back closes the window: " + row.open);
    }

    /** Everything that opens from a pad's window, and from the pads far away in its network's list. */
    @GameTest(template = FIELD)
    public static void theWindowsOfAPadLeadBackOneByOne(GameTestHelper helper) {
        BlockPos afar = new BlockPos(20, 1, 20);
        ServerPlayer player = PadOverviewTests.besideTheSource(helper, afar);
        UUID network = LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD).networkId();
        LogicPadTests.rightClick(helper, player, LogicPadTests.SOURCE_PAD, false);
        Row row = new Row(helper, player, LogicPadMenu.class).press(LogicPadMenu.BUTTON_STATISTICS, StatisticsMenu.class).back();
        withAFilter(helper, player);
        row.press(LogicPadMenu.BUTTON_FILTER, FilterMenu.class).back();
        // Windows are answered so many a tick, so the hand goes on in the ones after.
        helper.startSequence()
                .thenExecuteAfter(1, () -> toAFarPad(helper, player, row, network, afar))
                .thenExecuteAfter(1, () -> outOfTheFarPad(helper, player, row))
                .thenSucceed();
    }

    private static void toAFarPad(GameTestHelper helper, ServerPlayer player, Row row, UUID network, BlockPos afar) {
        row.press(LogicPadMenu.BUTTON_NETWORK_PICK, NetworkPickerMenu.class);
        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
        int at = picker.choices().stream().map(each -> each.id()).toList().indexOf(network);
        row.press(picker.pressOf(NetworkPickerMenu.BUTTON_VIEW_BASE + at), NetworkOverviewMenu.class);
        NetworkOverviewMenu overview = (NetworkOverviewMenu) player.containerMenu;
        overview.clickMenuButton(player, NetworkOverviewMenu.BUTTON_TAB_BASE + NetworkOverviewMenu.Tab.PADS.ordinal());
        overview.clickMenuButton(player, NetworkOverviewMenu.BUTTON_CHANNEL_BASE + 4);
        PadOverviewTests.press(helper, player, overview, afar.south());
        row.opened(LogicPadMenu.class);
    }

    private static void outOfTheFarPad(GameTestHelper helper, ServerPlayer player, Row row) {
        withAFilter(helper, player);
        row.press(LogicPadMenu.BUTTON_FILTER, FilterMenu.class).back().press(LogicPadMenu.BUTTON_STATISTICS, StatisticsMenu.class).back();
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu pad && pad.isFromAfar(), "the far pad's window is the far pad's again");
        row.back();
        helper.assertTrue(player.containerMenu instanceof NetworkOverviewMenu again && again.tab() == NetworkOverviewMenu.Tab.PADS && again.channel() == 3,
                "the overview is on the tab and the channel it was left on");
        row.allTheWayBack();
    }

    @GameTest(template = FIELD)
    public static void theWindowsOfAnInjectorLeadBackOneByOne(GameTestHelper helper) {
        ServerPlayer player = PadOverviewTests.besideTheSource(helper, new BlockPos(20, 1, 20));
        UUID network = LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD).networkId();
        BlockPos at = new BlockPos(4, 1, 4);
        helper.setBlock(at, dev.symo.actualgenerators.registry.ModBlocks.ENERGY_INJECTOR.get());
        new LinkedPlace(helper.absolutePos(at), null).join(helper.getLevel(), network, player);
        LogicPadTests.rightClick(helper, player, at, false);
        Row row = new Row(helper, player, EnergyInjectorMenu.class).press(MachineMenu.BUTTON_STATISTICS, StatisticsMenu.class).back()
                .press(EnergyInjectorMenu.BUTTON_NETWORK_PICK, NetworkPickerMenu.class);
        NetworkPickerMenu picker = LogicPadTests.picker(helper, player);
        int own = picker.choices().stream().map(each -> each.id()).toList().indexOf(network);
        row.press(picker.pressOf(NetworkPickerMenu.BUTTON_VIEW_BASE + own), NetworkOverviewMenu.class).back();
        // A network picked is the way back as well, to the window that asked for one.
        picker = LogicPadTests.picker(helper, player);
        picker.clickMenuButton(player, picker.pressOf(NetworkPickerMenu.BUTTON_PICK_BASE + own));
        helper.assertTrue(player.containerMenu instanceof EnergyInjectorMenu && !saidToLeadBack(player), "a pick leads back to the injector, but to "
                + player.containerMenu.getClass().getSimpleName());
        helper.succeed();
    }

    /**
     * Every button of every block's window: one that opens another window has said so to the player's game, and the way
     * back from there is the window it was pressed in.
     */
    @GameTest(template = EMPTY)
    public static void noButtonOpensAWindowWithoutAWayBack(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2))));
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        int[] led = {0};
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            for (int button = 0; button < BUTTONS; button++) {
                AbstractContainerMenu from = player.containerMenu;
                if (from == player.inventoryMenu || !from.clickMenuButton(player, button) || player.containerMenu == from) {
                    continue;
                }
                if (player.containerMenu == player.inventoryMenu) {
                    wrong.add(name + ": button " + button + " closes the window");
                    break;
                }
                String opened = player.containerMenu.getClass().getSimpleName();
                boolean said = saidToLeadBack(player);
                Windows.back(player);
                led[0]++;
                if (!said || player.containerMenu.getClass() != from.getClass()) {
                    wrong.add(name + ": button " + button + " opens a " + opened + (said ? "" : ", which is not said to lead back")
                            + ", and back from it is " + player.containerMenu.getClass().getSimpleName());
                    break;
                }
            }
            return BUTTONS;
        });
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " windows go wrong: " + String.join(", ", wrong.subList(0, Math.min(5, wrong.size()))));
        helper.assertTrue(windows.size() > 20 && led[0] >= 3, "the walk opened " + windows.size() + " windows and " + led[0] + " out of those");
        helper.succeed();
    }

    /** Puts a Filter into the slot of the open pad's Fluids tab, as a hand does. */
    private static void withAFilter(GameTestHelper helper, ServerPlayer player) {
        LogicPadMenu pad = LogicPadTests.padWindow(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        pad.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.FLUID.ordinal());
        pad.setCarried(ModItems.FILTER.toStack());
        if (pad.openFilterSlot() == null) {
            throw new GameTestAssertException("the rig: the tab has no Filter slot");
        }
        pad.clicked(pad.openFilterSlot().index, 0, ClickType.PICKUP, player);
        helper.assertTrue(pad.opensFilter(), "the rig: a Filter is in the slot and the hand is empty");
    }
}
