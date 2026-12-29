package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Turns;
import dev.symo.actualgenerators.menu.Wheel;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;

/**
 * The mouse wheel turns every button that goes through its settings and every switch. A window's menu names those
 * buttons ({@link Turns}), the screens' shared base brings clicks and wheel to them, and what a notch presses is
 * {@link Wheel}'s.
 *
 * <p>Which button is one is not taken from anybody's word: a press that a few more of the same undo is one that is turned.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WheelTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** The most settings a button of ours goes through, and one more. */
    private static final int ROUND = 12;
    /** One more than the highest fixed button of a machine's window; the rows of a store begin far above. */
    private static final int OF_A_BLOCK = 640;
    /** The same of a window of a pad, an item, a network or an area. */
    private static final int OF_A_PAD = 120;

    private WheelTests() {
    }

    // ------------------------------------------------------------------ what a notch presses

    private static final MachineLayout.Box ONE = new MachineLayout.Box("one", 0, 0, 12, 12);
    private static final MachineLayout.Box OTHER = new MachineLayout.Box("other", 20, 0, 12, 12);
    private static final double UP = 1;
    private static final double DOWN = -1;

    /** Down is the left click, up the right one; a touchpad's tenths make a notch, and ten notches at once are one press. */
    @GameTest(template = EMPTY)
    public static void aNotchIsTheClickOfItsWay(GameTestHelper helper) {
        Turn cycle = Turn.cycle(ONE, 7, 8);
        helper.assertValueEqual(new Wheel().scroll(cycle, DOWN, 0), 7, "the button a notch down presses, the left click's");
        helper.assertValueEqual(new Wheel().scroll(cycle, UP, 0), 8, "the button a notch up presses, the right click's");
        helper.assertValueEqual(new Wheel().click(cycle, 0, 0), 7, "the button a left click presses");
        helper.assertValueEqual(new Wheel().click(cycle, 1, 0), 8, "the button a right click presses");
        helper.assertValueEqual(new Wheel().click(cycle, 2, 0), Turn.NOTHING, "the button the wheel's own click presses");
        helper.assertValueEqual(new Wheel().scroll(cycle.asking(true), DOWN, 0), Turn.NOTHING, "what a notch presses on a button that asks first");
        helper.assertValueEqual(new Wheel().click(cycle.asking(true), 0, 0), 7, "what a click presses there");

        Wheel touchpad = new Wheel();
        int presses = 0;
        for (int tenth = 0; tenth < 30; tenth++) {
            presses += touchpad.scroll(cycle, -0.1, 0) == 7 ? 1 : 0;
        }
        helper.assertValueEqual(presses, 3, "presses of thirty tenths of a notch");
        for (int tenth = 0; tenth < 9; tenth++) {
            helper.assertValueEqual(touchpad.scroll(cycle, -0.1, 0), Turn.NOTHING, "what less than a notch presses");
        }
        helper.assertValueEqual(touchpad.scroll(Turn.cycle(OTHER, 9, 10), -0.1, 0), Turn.NOTHING, "what is left of a notch on the next button");
        helper.assertValueEqual(touchpad.scroll(cycle, 0.1, 0), Turn.NOTHING, "what is left of a notch the other way");

        Wheel spun = new Wheel();
        helper.assertValueEqual(spun.scroll(cycle, 10 * DOWN, 0), 7, "ten notches in one turn of the wheel");
        helper.assertValueEqual(spun.scroll(cycle, DOWN / 2, 0), Turn.NOTHING, "and nothing of them is left for later");
        helper.succeed();
    }

    /**
     * Up puts a switch on and down puts it off, and where it is so already nothing is pressed. The window hears of a press
     * from the server a moment later: a second notch in the meantime is no second press, which would take it back.
     */
    @GameTest(template = EMPTY)
    public static void aSwitchIsPutOnByANotchUpAndOffByANotchDown(GameTestHelper helper) {
        Turn off = Turn.toggle(ONE, 7, false);
        Turn on = Turn.toggle(ONE, 7, true);
        helper.assertValueEqual(new Wheel().scroll(off, UP, 0), 7, "a notch up on a switch that is off");
        helper.assertValueEqual(new Wheel().scroll(on, DOWN, 0), 7, "a notch down on a switch that is on");
        helper.assertValueEqual(new Wheel().scroll(on, UP, 0), Turn.NOTHING, "a notch up on a switch that is on");
        helper.assertValueEqual(new Wheel().scroll(off, DOWN, 0), Turn.NOTHING, "a notch down on a switch that is off");

        Wheel wheel = new Wheel();
        helper.assertValueEqual(wheel.scroll(off, UP, 0), 7, "the first of two notches up");
        helper.assertValueEqual(wheel.scroll(off, UP, 100), Turn.NOTHING, "the second, before the window has heard of the first");
        helper.assertValueEqual(wheel.scroll(off, DOWN, 200), 7, "a notch back, before the window has heard of it");
        helper.assertValueEqual(wheel.scroll(off, UP, 300 + Wheel.MILLIS), 7, "a notch up long after a press the server did not take");

        Wheel clicked = new Wheel();
        helper.assertValueEqual(clicked.click(off, 0, 0), 7, "a click on a switch that is off");
        helper.assertValueEqual(clicked.scroll(off, UP, 100), Turn.NOTHING, "a notch up right after it");
        helper.assertValueEqual(clicked.scroll(off, DOWN, 200), 7, "and a notch down");
        helper.assertValueEqual(new Wheel().click(off, 1, 0), Turn.NOTHING, "a right click on a switch for the left button alone");
        helper.assertValueEqual(new Wheel().click(Turn.eitherWay(ONE, 7, false), 1, 0), 7, "a right click on one for either");
        helper.succeed();
    }

    // ------------------------------------------------------------------ which buttons are turned

    /**
     * What a press may undo and still is no setting: it does something in the world, and a notch too far would do it.
     * By the menu and its button.
     */
    private static final Map<Integer, String> DOES_SOMETHING = Map.of(
            MultiblockControllerMenu.BUTTON_BUILD, "starts a build, and stops it");

    /** The windows the two walks below open; whatever else there is, a block opens. */
    private static final Set<String> OF_ITEMS = Set.of("filter", "flux_coupler", "gear");
    private static final Set<String> OF_NETWORKS = Set.of("network_overview", "network_picker", "pad_area", "statistics");

    private static Set<String> ofBlocks() {
        Set<String> windows = new TreeSet<>();
        ModMenus.MENUS.getEntries().forEach(entry -> windows.add(entry.getId().getPath()));
        windows.removeAll(OF_ITEMS);
        windows.removeAll(OF_NETWORKS);
        return windows;
    }

    /** One window as it stands open. */
    private static final class Open {
        final String name;
        final ServerPlayer player;
        /** Presses every button from the first of these to the one before the second. */
        int first;
        int end = OF_A_PAD;
        /** What a press can change. */
        Supplier<Object> state;
        Supplier<List<Turn>> turns = () -> menu() instanceof Turns own ? own.turns() : List.of();
        /** Brings the window back to where its buttons are all there. */
        Runnable ready = () -> {
        };
        Runnable open;
        IntPredicate press = id -> menu().clickMenuButton(player(), id);

        Open(String name, ServerPlayer player, Supplier<Object> state, Runnable open) {
            this.name = name;
            this.player = player;
            this.state = state;
            this.open = open;
        }

        ServerPlayer player() {
            return player;
        }

        AbstractContainerMenu menu() {
            return player.containerMenu;
        }

        /** As if it came in a tick of its own: the server answers so many of the costly ones in a tick and no more. */
        boolean press(int id) {
            asked().remove(player);
            return press.test(id);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<ServerPlayer, Object> asked() {
        try {
            Field asked = Costly.class.getDeclaredField("ASKED");
            asked.setAccessible(true);
            return (Map<ServerPlayer, Object>) asked.get(null);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the rig: no count of the costly presses: " + e);
        }
    }

    /** What the walk found: how many of which button, and what is wrong with any. */
    private static final class Found {
        final Map<String, Integer> turned = new TreeMap<>();
        final List<String> wrong = new ArrayList<>();
        final Set<String> windows = new TreeSet<>();
        int presses;
    }

    private static void walk(Open open, Found found) {
        open.ready.run();
        found.windows.add(Objects.requireNonNull(BuiltInRegistries.MENU.getKey(open.menu().getType())).getPath());
        everyTurnIsOne(open, found);
        everyOneIsATurn(open, found);
    }

    /** Whatever the menu names can be turned: one on and one back is where it was, it comes round, a switch says what it is, and none asks first. */
    private static void everyTurnIsOne(Open open, Found found) {
        for (Turn turn : open.turns.get()) {
            String what = open.name + ", " + turn.box().name();
            found.turned.merge(open.menu().getClass().getSimpleName() + (turn.isSwitch() ? " switch" : " cycle"), 1, Integer::sum);
            boolean asksFirst = open.menu() instanceof SecondPress.Asks asks && (asks.asksTwice(turn.on()) || asks.asksTwice(turn.back()));
            if (asksFirst != turn.asks()) {
                found.wrong.add(what + (asksFirst ? ": the first press only asks, and the wheel presses it"
                        : ": nothing asks first, and the wheel leaves it alone"));
                continue;
            }
            Object start = open.state.get();
            if (!open.press(turn.on())) {
                found.wrong.add(what + ": the window takes no press of it");
                continue;
            }
            found.presses++;
            if (open.state.get().equals(start)) {
                found.wrong.add(what + ": a press changes nothing");
                continue;
            }
            if (turn.isSwitch()) {
                Turn now = open.turns.get().stream().filter(each -> each.on() == turn.on()).findFirst().orElse(null);
                if (now == null || now.lit().equals(turn.lit())) {
                    found.wrong.add(what + ": it was " + (turn.lit() ? "on" : "off") + " and says the same after a press");
                }
            } else {
                open.press(turn.back());
                if (!open.state.get().equals(start)) {
                    found.wrong.add(what + ": a right click does not take back what a left click did");
                }
                open.press(turn.on());
            }
            if (!comesRound(open, turn.on(), start, found)) {
                found.wrong.add(what + ": no number of presses brings back what it was, so it does something and is no setting");
                open.open.run();
                open.ready.run();
            }
        }
    }

    /** And whatever comes round is named: any other button the wheel does not reach. */
    private static void everyOneIsATurn(Open open, Found found) {
        for (int id = open.first; id < open.end; id++) {
            open.ready.run();
            Set<Integer> reached = new HashSet<>();
            for (Turn turn : open.turns.get()) {
                reached.add(turn.on());
                reached.add(turn.back());
            }
            AbstractContainerMenu before = open.menu();
            Object start = open.state.get();
            if (reached.contains(id) || DOES_SOMETHING.containsKey(id) && before instanceof MultiblockControllerMenu<?> || !open.press(id)) {
                continue;
            }
            found.presses++;
            if (open.menu() != before) {
                // It opened another window, or shut this one.
                open.open.run();
            } else if (!open.state.get().equals(start) && comesRound(open, id, start, found)) {
                found.wrong.add(open.name + ": button " + id + " comes round and the wheel does not reach it");
            }
        }
    }

    private static boolean comesRound(Open open, int id, Object start, Found found) {
        for (int again = 1; again < ROUND; again++) {
            open.press(id);
            found.presses++;
            if (open.state.get().equals(start)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param windows which ones the walk has to have opened
     * @param least   of which button it has to have found how many, or it walked past something
     */
    private static void report(GameTestHelper helper, String where, Found found, Set<String> windows, Map<String, Integer> least) {
        ActualGenerators.LOGGER.info("[wheel] {}: {} presses, turned buttons {}, {} wrong", where, found.presses, found.turned, found.wrong.size());
        found.wrong.forEach(line -> ActualGenerators.LOGGER.info("[wheel] {}", line));
        helper.assertTrue(found.wrong.isEmpty(), found.wrong.size() + " buttons go wrong under the wheel, every one in the log as [wheel]; the first: "
                + (found.wrong.isEmpty() ? "" : found.wrong.getFirst()));
        Set<String> missed = new TreeSet<>(windows);
        missed.removeAll(found.windows);
        helper.assertTrue(missed.isEmpty(), "the walk did not open " + missed + ", so nothing of them is known");
        least.forEach((what, count) -> helper.assertTrue(found.turned.getOrDefault(what, 0) >= count,
                "the walk found " + count + " of " + what + ", but " + found.turned));
    }

    private static Object saved(GameTestHelper helper, BlockEntity entity) {
        return entity.saveWithFullMetadata(helper.getLevel().registryAccess());
    }

    /** Every window a block of ours opens, with the side panel on every tab, and a pad's on every tab with every card on. */
    @GameTest(template = EMPTY)
    public static void theWheelTurnsEveryButtonThatComesRoundInEveryBlocksWindow(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-wheel");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2))));
        List<String> windows = new ArrayList<>();
        Found found = new Found();
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            boolean pad = name.startsWith("logic_pad");
            BlockPos clicked = pad ? MachineFrameworkTests.WINDOW_SPOT.above() : MachineFrameworkTests.WINDOW_SPOT;
            Open open = new Open(name, player, () -> saved(helper, entity), () -> LogicPadTests.rightClick(helper, player, clicked, false));
            if (pad) {
                for (TransferKind kind : TransferKind.all()) {
                    aPad(open, kind);
                    walk(open, found);
                }
                return found.presses;
            }
            open.end = OF_A_BLOCK;
            Supplier<List<Turn>> own = open.turns;
            open.turns = () -> {
                List<Turn> turns = new ArrayList<>(own.get());
                if (open.menu() instanceof MachineMenu<?> machine && machine.hasSideConfig()) {
                    machine.sideKinds().forEach(kind -> turns.addAll(machine.sideTurns(kind)));
                }
                return turns;
            };
            if (entity instanceof MultiblockControllerBlockEntity controller && player.containerMenu instanceof TeslaArrayMenu) {
                // Its seed mode is there once the array stands, and the window asks the block alone whether it does.
                standing(controller, clicked);
                walk(open, found);
                standing(controller, null);
                return found.presses;
            }
            walk(open, found);
            return found.presses;
        });
        report(helper, "every block's window", found, ofBlocks(), Map.of("ResonanceCrusherMenu cycle", 13, "ResonanceCrusherMenu switch", 4,
                "HatchMenu cycle", 12, "TeslaArrayMenu cycle", 1, "HarvesterMenu cycle", 7, "BlockShifterMenu cycle", 8, "LogicPadMenu cycle", 20,
                "LogicPadMenu switch", 14));
        helper.assertTrue(windows.size() > 20, "the walk opened the windows: " + windows.size());
        helper.succeed();
    }

    /** The first channel, this tab, and every card of it on. */
    private static void aPad(Open open, TransferKind kind) {
        open.ready = () -> {
            open.press(LogicPadMenu.BUTTON_CHANNEL_BASE);
            open.press(LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            for (Turn turn : open.turns.get()) {
                if (turn.isSwitch() && !turn.lit()) {
                    open.press(turn.on());
                }
            }
        };
    }

    /** Lets a controller believe in a structure of itself alone, or in none. */
    private static void standing(MultiblockControllerBlockEntity controller, BlockPos at) {
        BlockPos place = controller.getBlockPos();
        try {
            Field structure = MultiblockControllerBlockEntity.class.getDeclaredField("structure");
            structure.setAccessible(true);
            structure.set(controller, at == null ? null : new MultiblockControllerBlockEntity.Structure(place, place, List.of(), List.of()));
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the rig: no structure to set: " + e);
        }
    }

    /** Every tool, every piece of the suit with all its modules, the Flux Coupler, and the Filter on the page of each kind of entry. */
    @GameTest(template = EMPTY)
    public static void theWheelTurnsEveryButtonThatComesRoundInEveryItemsWindow(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-wheel");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 3, 1))));
        Found found = new Found();
        List<String> windows = new ArrayList<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            ItemStack stack = ItemWindowTests.readyFor(entry.get());
            if (stack.getItem() instanceof FilterItem) {
                FilterItem.setContents(stack, entries());
            }
            Runnable use = () -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
                GearRigs.useInTheAir(helper, player, true);
                if (player.containerMenu == player.inventoryMenu) {
                    GearRigs.useInTheAir(helper, player, false);
                }
            };
            player.closeContainer();
            use.run();
            if (player.containerMenu == player.inventoryMenu) {
                continue;
            }
            String name = entry.getId().getPath();
            windows.add(name);
            Open open = new Open(name, player, () -> OversizedStacks.write(player.getMainHandItem(), helper.getLevel().registryAccess()), use);
            if (!(player.containerMenu instanceof FilterMenu)) {
                walk(open, found);
                continue;
            }
            for (int index = 0; index < entries().size(); index++) {
                int at = index;
                open.turns = () -> ((FilterMenu) open.menu()).turns(at, true);
                open.first = FilterMenu.entryButton(at, 0);
                open.end = FilterMenu.entryButton(at + 1, 0);
                open.press = id -> {
                    FilterMenu filter = (FilterMenu) open.menu();
                    FilterContents.Entry turned = FilterMenu.turned(filter.entry(at), id);
                    if (turned != null) {
                        filter.setEntry(at, turned);
                    }
                    return turned != null || filter.clickMenuButton(player, id);
                };
                walk(open, found);
                use.run();
            }
        }
        player.closeContainer();
        report(helper, "every item's window", found, OF_ITEMS, Map.of("GearMenu switch", 12, "GearMenu cycle", 4, "FluxCouplerMenu switch", 1,
                "FilterMenu switch", 14, "FilterMenu cycle", 2));
        helper.assertTrue(windows.size() >= 9, "the Filter, the Flux Coupler and the seven tools and pieces have windows: " + windows);
        helper.succeed();
    }

    /** An item, a tag with a name to look for, and a mod: between them they have every button of the page. */
    private static FilterContents entries() {
        return FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)))
                .add(FilterContents.Entry.ofTag(ItemTags.PLANKS.location()).withTerms(FilterTerms.NONE.withName(NamePattern.of("oak"))))
                .add(FilterContents.Entry.ofMod("minecraft"));
    }

    /** What one of its private fields holds. */
    private static Object held(Object holder, String name) {
        try {
            Field field = holder.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(holder);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the rig: no " + name + ": " + e);
        }
    }

    /** The windows of a network (who may use it, what it does, what it moved), and the one over many machines at once. */
    @GameTest(template = ARENA)
    public static void theWheelTurnsEveryButtonThatComesRoundInTheWindowsOfNetworksAndAreas(GameTestHelper helper) {
        Found found = new Found();
        PadAreaTests.row(helper);
        ServerPlayer player = PadAreaTests.withACard(helper);
        UUID network = LogicPadTests.face(helper, SOURCE_PAD).networkId();
        // With a pad there already, as only then there is a word to say about it.
        BlockPos beside = PadAreaTests.ROW.getFirst().north();
        LogicPadTests.pad(helper, beside, Direction.SOUTH);
        manager(helper).join(LogicPadTests.face(helper, beside, Direction.SOUTH), network);
        PadAreaMenu area = PadAreaTests.overTheRow(helper, player);
        Open many = new Open("pad_area", player, () -> List.of(area.state().sides(), area.state().also(), area.state().kind()), () -> {
            throw new GameTestAssertException("the rig: a press shut the window over the machines");
        });
        // Not Place, Take off and Stop, which run for many ticks.
        many.first = PadAreaMenu.BUTTON_ALSO;
        walk(many, found);
        player.closeContainer();

        UUID own = manager(helper).create("Wheel", helper.getLevel().dimension(), player);
        manager(helper).join(LogicPadTests.face(helper, SOURCE_PAD), own);
        Runnable use = () -> NetworkPickerMenu.open(player, helper.getLevel(), new LinkedPlace(helper.absolutePos(SOURCE_PAD), Direction.NORTH));
        use.run();
        Open picker = new Open("network_picker", player, () -> manager(helper).save(new CompoundTag(), helper.getLevel().registryAccess()), use);
        picker.press = id -> player.containerMenu.clickMenuButton(player, ((NetworkPickerMenu) player.containerMenu).pressOf(id));
        // Not Leave: the rest of the buttons are the network's.
        picker.first = NetworkPickerMenu.BUTTON_LEAVE + 1;
        walk(picker, found);
        player.closeContainer();

        // These two only show things: tabs, rows to pick one from, and lists.
        Runnable look = () -> NetworkOverviewMenu.open(player, new LinkedPlace(helper.absolutePos(SOURCE_PAD), Direction.NORTH),
                Objects.requireNonNull(manager(helper).overview(own)), NetworkOverviewMenu.Tab.LIVE);
        look.run();
        walk(new Open("network_overview", player, () -> player.containerMenu instanceof NetworkOverviewMenu shown
                ? List.of(shown.tab(), shown.kind(), shown.channel()) : List.of(), look), found);
        player.closeContainer();
        Runnable count = () -> StatisticsMenu.openNetwork(player, own, null);
        count.run();
        walk(new Open("statistics", player, () -> {
            Object teller = held(player.containerMenu, "teller");
            return List.of(held(teller, "page"), held(teller, "range"), held(teller, "scroll"));
        }, count), found);
        player.closeContainer();
        report(helper, "networks and areas", found, OF_NETWORKS, Map.of("PadAreaMenu switch", 7, "NetworkPickerMenu cycle", 1));
        helper.succeed();
    }

    /** The small windows with nothing behind them on the server: a key that shows whether it is on is a switch, and only such a one. */
    @GameTest(template = EMPTY)
    public static void aKeyOfASmallWindowIsASwitchOnlyWhereItShowsWhetherItIsOn(GameTestHelper helper) {
        for (boolean on : new boolean[]{false, true}) {
            for (DialogText.Key key : DialogText.overlayKeys(index -> on)) {
                helper.assertTrue(key.lit() != null && key.lit() == on, key.box().name() + " is " + (on ? "on" : "off") + " and says " + key.lit());
            }
        }
        List<DialogText.Key> once = new ArrayList<>(DialogText.applyKeys());
        once.addAll(DialogText.rateKeys());
        for (DialogText.Key key : once) {
            helper.assertTrue(key.lit() == null, key.box().name() + " does something once, and the wheel would press it");
        }
        helper.succeed();
    }
}
