package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.menu.ChartPlace;
import dev.symo.actualgenerators.menu.InjectorWindowText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.WindowLeadsBackPayload;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu.Tab;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu.Name;
import dev.symo.actualgenerators.menu.StatisticsMenu.Page;
import dev.symo.actualgenerators.menu.StatisticsMenu.Row;
import dev.symo.actualgenerators.menu.StatisticsMenu.Told;
import dev.symo.actualgenerators.menu.StatisticsWindowText;
import dev.symo.actualgenerators.menu.StoreMenu;
import dev.symo.actualgenerators.network.StatisticsPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.stats.Book;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import dev.symo.actualgenerators.stats.Subject;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.injector;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * The statistics window: what opens it and where its back key leads, which lines it shows and in which
 * colours, what it is told and how often, and every word it draws. What the numbers are made of is
 * {@link StatisticsTests}'.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StatisticsWindowTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final int STANDS = 5;

    private StatisticsWindowTests() {
    }

    /** An open window as the server has it, and the client's of it: all that one is told went over the wire. */
    private record Window(GameTestHelper helper, ServerPlayer player, StatisticsMenu server, StatisticsMenu client) {
        static Window of(GameTestHelper helper, ServerPlayer player) {
            if (player.containerMenu instanceof StatisticsMenu menu) {
                return new Window(helper, player, menu, new StatisticsMenu(menu.containerId, player.getInventory(), LogicPadTests.openedWith(player)));
            }
            throw new GameTestAssertException("no statistics are open, but " + player.containerMenu.getClass().getSimpleName());
        }

        /** One tick with the window open; whether it was told something. */
        boolean look() {
            Optional<Told> news = server.look();
            news.ifPresent(told -> client.accept(overTheWire(helper, told)));
            return news.isPresent();
        }

        void press(int button, String what) {
            helper.assertTrue(server.clickMenuButton(player, button), what + " is a button");
            helper.assertTrue(look(), what + " is answered at once");
        }

        void press(Row row, String what) {
            press(StatisticsMenu.BUTTON_LINE_BASE + row.id(), what);
        }

        Row at(int place) {
            Row row = client.rowAt(place);
            if (row == null) {
                throw new GameTestAssertException("nothing is in row " + place + " of the page " + client.page());
            }
            return row;
        }

        /** The colours of the rows from the first on, a point for one that is on no graph. */
        String colours() {
            StringBuilder colours = new StringBuilder();
            for (int place = 0; place < StatisticsMenu.ROWS; place++) {
                Row row = client.rowAt(place);
                colours.append(row == null ? ' ' : row.isPicked() ? (char) ('0' + row.pick()) : '.');
            }
            return colours.toString().stripTrailing();
        }
    }

    private static Told overTheWire(GameTestHelper helper, Told told) {
        RegistryFriendlyByteBuf sent = written(helper, told);
        Told read = StatisticsPayload.STREAM_CODEC.decode(sent).told();
        helper.assertTrue(!sent.isReadable(), sent.readableBytes() + " bytes are left over");
        helper.assertValueEqual(text(read), text(told), "what is read, against what was told");
        return read;
    }

    /** All of it: the records cannot say themselves whether two of them are the same, for their numbers and their pictures. */
    private static String text(Told told) {
        StringBuilder text = new StringBuilder(told.page() + " " + told.range() + " " + told.scroll() + "/" + told.scrolls() + " " + told.second() + " " + told.standing());
        told.rows().forEach(row -> text.append("; ").append(row.id()).append(' ').append(row.place()).append(' ').append(row.pick()).append(' ').append(row.why())
                .append(' ').append(Arrays.toString(row.columns())));
        told.names().forEach(name -> text.append("; ").append(name.id()).append(' ').append(name.picture().item()).append(' ').append(name.picture().fluid())
                .append(' ').append(name.picture().chemical()).append(' ').append(name.label()).append(' ').append(name.at()));
        return text.toString();
    }

    private static RegistryFriendlyByteBuf written(GameTestHelper helper, Told told) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        StatisticsPayload.STREAM_CODEC.encode(buffer, new StatisticsPayload(7, told));
        return buffer;
    }

    private static UUID ownNetwork(GameTestHelper helper, ServerPlayer owner) {
        return manager(helper).create("Statistics", helper.getLevel().dimension(), owner);
    }

    private static Window openNetwork(GameTestHelper helper, ServerPlayer player, UUID network) {
        StatisticsMenu.openNetwork(player, network, null);
        return Window.of(helper, player);
    }

    // ------------------------------------------------------------------ the rows and the lines

    /**
     * Eleven things that moved: the busiest first, those with the first three colours until somebody
     * picks. Then what is picked stays, keeps its colour, out of sight and on the way to another page as
     * well, and a fifth takes the colour of the one that was picked the longest ago.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void theBusiestComeFirstAndAPickedLineKeepsItsColour(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        UUID network = ownNetwork(helper, player);
        Window window = openNetwork(helper, player, network);
        window.look();
        helper.assertTrue(!window.client().hasCounted() && window.client().rowAt(0) == null, "before a second is over there is nothing to show");
        Book<ItemStack> book = manager(helper).watch(network).book(Subject.ITEMS);
        for (int thing = 0; thing < 11; thing++) {
            // Not in the order they are to be shown in.
            int size = (thing * 4 + 3) % 11;
            book.add(null, StatisticsTests.thing(size), 0, 2_000 - 100 * size);
        }
        helper.startSequence()
                .thenExecuteFor(Ledger.SECOND + 1, window::look)
                .thenExecute(() -> {
                    StatisticsMenu seen = window.client();
                    for (int place = 0; place < StatisticsMenu.ROWS; place++) {
                        // One second was counted, of twenty ticks.
                        helper.assertValueEqual(seen.value(window.at(place)), (2_000 - 100 * place) / 20.0, "items a tick in row " + place);
                        Name name = seen.name(window.at(place));
                        helper.assertTrue(name != null && name.picture().item().is(StatisticsTests.thing(place).getItem()), "row " + place + " is about " + name);
                    }
                    helper.assertValueEqual(window.colours(), "012.....", "the colours before anything is picked");
                    helper.assertValueEqual(seen.scrolls(), 1, "how far eleven things in eight rows go on");
                    helper.assertValueEqual(seen.peak(), 100.0, "the highest point of the graph");

                    window.press(window.at(4), "a row");
                    helper.assertTrue(!window.look(), "and nothing more is told in that second");
                    helper.assertValueEqual(window.colours(), "012.3...", "the colours with a fourth picked");
                    window.press(window.at(5), "a fifth row");
                    helper.assertValueEqual(window.colours(), ".12.30..", "the colours with a fifth picked");
                    window.press(window.at(1), "a picked row");
                    helper.assertValueEqual(window.colours(), "..2.30..", "the colours with one taken off");
                    window.press(window.at(7), "another row");
                    helper.assertValueEqual(window.colours(), "..2.30.1", "the colours with another picked");
                })
                .thenExecuteAfter(1, () -> {
                    StatisticsMenu seen = window.client();
                    // The bar, pulled to its end and past it, and back.
                    window.press(StatisticsMenu.BUTTON_SCROLL_TO_BASE + 1, "the bar pulled down");
                    helper.assertValueEqual(seen.scroll(), 1, "where the bar was pulled to");
                    window.press(StatisticsMenu.BUTTON_SCROLL_TO_BASE + 900, "the bar pulled past the end of the list");
                    helper.assertValueEqual(seen.scroll(), 1, "where a bar pulled too far stands");
                    window.press(StatisticsMenu.BUTTON_SCROLL_TO_BASE, "the bar pulled up");
                    helper.assertValueEqual(seen.scroll(), 0, "where the bar was pulled back to");
                })
                .thenExecuteAfter(1, () -> {
                    StatisticsMenu seen = window.client();
                    window.press(StatisticsMenu.BUTTON_SCROLL_DOWN, "down");
                    window.press(StatisticsMenu.BUTTON_SCROLL_DOWN, "down again");
                    helper.assertValueEqual(seen.scroll(), 1, "the list stops at its end");
                    helper.assertValueEqual(window.colours(), "30.1...", "the colours one column on");
                    helper.assertValueEqual(seen.picked().size(), 4, "lines on the graph, one of them of a row out of sight");
                    window.press(StatisticsMenu.BUTTON_SCROLL_UP, "up");
                    window.press(StatisticsMenu.BUTTON_PAGE_BASE + Page.FLUIDS.ordinal(), "a tab");
                    helper.assertTrue(seen.page() == Page.FLUIDS && seen.picked().isEmpty() && window.colours().isEmpty(), "no fluid moved");
                    window.press(StatisticsMenu.BUTTON_RANGE_BASE + Range.HOUR.ordinal(), "a range");
                    window.press(StatisticsMenu.BUTTON_PAGE_BASE + Page.ITEMS.ordinal(), "the first tab");
                    helper.assertTrue(seen.range() == Range.HOUR, "the range is the window's and not the page's");
                    helper.assertValueEqual(seen.value(window.at(0)), 100.0, "a second's items over the one second that was counted");
                    helper.assertValueEqual(window.colours(), "..2.30.1", "the colours back on the page");

                    int[] none = {StatisticsMenu.BUTTON_LINE_BASE + Integer.MAX_VALUE / 2, StatisticsMenu.BUTTON_PAGE_BASE + Page.STORED.ordinal(),
                            StatisticsMenu.BUTTON_PAGE_BASE + 9, StatisticsMenu.BUTTON_RANGE_BASE + Range.values().length, 0, -1};
                    for (int button : none) {
                        helper.assertTrue(!window.server().clickMenuButton(player, button), "button " + button + " is none of this window's");
                    }
                    // What moved least is what moves most from here on.
                    manager(helper).watch(network).book(Subject.ITEMS).add(null, StatisticsTests.thing(10), 0, 9_000);
                })
                .thenExecuteFor(Ledger.SECOND, window::look)
                .thenExecute(() -> {
                    helper.assertValueEqual(window.at(0).id(), idOf(book, 10), "the busiest thing is in the first row");
                    helper.assertValueEqual(window.colours(), "...2.30.", "the colours with another thing before them all");
                    helper.assertValueEqual(window.client().value(window.at(0)), (1_000 + 9_000) / 40.0, "its items over two seconds");
                })
                .thenSucceed();
    }

    private static int idOf(Book<ItemStack> book, int thing) {
        Book.Line<ItemStack> line = book.find(StatisticsTests.thing(thing));
        return line == null ? -1 : line.id();
    }

    /** In and out are two lists, each under its total; the totals are what the graph shows first. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatComesInAndWhatGoesOutAreTwoLists(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        UUID network = ownNetwork(helper, player);
        Window window = openNetwork(helper, player, network);
        window.press(StatisticsMenu.BUTTON_PAGE_BASE + Page.ENERGY.ordinal(), "the energy tab");
        Ledger ledger = manager(helper).watch(network);
        for (int block = 0; block < 5; block++) {
            Subject.Place place = Subject.Place.of(GlobalPos.of(Level.OVERWORLD, new BlockPos(block, 64, 0)));
            ledger.book(Subject.ENERGY_IN).add(null, place, -1, 1_000 * (block + 1));
        }
        ledger.book(Subject.ENERGY_OUT).add(400);
        helper.startSequence()
                .thenExecuteFor(Ledger.SECOND + 1, window::look)
                .thenExecute(() -> {
                    helper.assertValueEqual(window.at(0).id(), StatisticsMenu.TOTAL_IN, "the head of the left list");
                    helper.assertValueEqual(window.at(4).id(), StatisticsMenu.TOTAL_OUT, "the head of the right list");
                    helper.assertValueEqual(rates(window), List.of(750.0, 250.0, 200.0, 150.0, 20.0), "FE a tick, row by row");
                    helper.assertValueEqual(window.colours(), "0...1", "the colours before anything is picked");
                    window.press(StatisticsMenu.BUTTON_SCROLL_DOWN, "down");
                    helper.assertValueEqual(rates(window), List.of(750.0, 100.0, 50.0, 20.0), "FE a tick with the heads still there, further down the list");
                    window.press(window.at(1), "a feeder");
                    helper.assertValueEqual(window.colours(), "02. 1", "the colours with a feeder picked");
                    Name name = window.client().name(window.at(1));
                    helper.assertTrue(name != null && name.at().isPresent() && name.at().get().pos().getX() == 1, "its name says where it is: " + name);
                })
                .thenSucceed();
    }

    private static List<Double> rates(Window window) {
        List<Double> rates = new ArrayList<>();
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            if (window.client().rowAt(place) != null) {
                rates.add(window.client().value(window.at(place)));
            }
        }
        return rates;
    }

    /** What the graph makes of the columns: the newest of a wide range is not over yet, and one before the beginning was not counted. */
    @GameTest(template = EMPTY)
    public static void aColumnIsWhatWentByInTheTimeItStandsFor(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        Window window = openNetwork(helper, player, ownNetwork(helper, player));
        StatisticsMenu seen = window.client();
        long[] columns = new long[Series.COLUMNS];
        columns[59] = 100;
        columns[58] = 400;
        columns[52] = 1_000;
        // 75 seconds: seven whole columns of ten, and five seconds of the eighth.
        Row row = new Row(1, 0, 0, -1, columns);
        seen.accept(new Told(Page.ITEMS, Range.TEN_MINUTES, 0, 0, 75, -1, List.of(row), List.of()));
        helper.assertTrue(seen.isCounted(52) && !seen.isCounted(51), "eight columns were counted");
        helper.assertValueEqual(seen.value(row, 59), 1.0, "items a tick in the five seconds of the newest");
        helper.assertValueEqual(seen.value(row, 58), 2.0, "items a tick in ten seconds");
        helper.assertValueEqual(seen.value(row), 1.0, "items a tick over the 75 seconds");
        helper.assertValueEqual(seen.secondsAgo(59) + " " + seen.secondsAgo(58) + " " + seen.secondsAgo(52), "0 5 65", "seconds since a column was over");
        helper.assertValueEqual(seen.peak(), 5.0, "the highest point");

        seen.accept(new Told(Page.PADS, Range.MINUTE, 0, 0, 1, -1, List.of(row), List.of()));
        helper.assertValueEqual(seen.value(row, 59), 0.005, "a pad's thousandths");

        RandomSource random = RandomSource.create(20261227);
        for (boolean level : new boolean[] {false, true}) {
            double least = level ? 1 : 0.01;
            for (int n = 0; n < 2_000; n++) {
                double peak = n == 0 ? 0 : Math.pow(10, random.nextDouble() * 20 - 3);
                double step = StatisticsMenu.step(peak, level);
                helper.assertTrue(step * StatisticsMenu.GRID >= peak, "the chart ends over its peak " + peak + ": " + step);
                helper.assertTrue(step == least || step * StatisticsMenu.GRID < peak * 2.6, "and not far over it: " + step + " for " + peak);
                String figures = new java.math.BigDecimal(step).round(new java.math.MathContext(3)).stripTrailingZeros().unscaledValue().toString();
                helper.assertTrue(figures.length() == 1, "the marks are round: " + step);
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ how often, how much

    /** Once a second and at once after a click, to the player who has it open; and a window that is not told anything any more is still a window. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aWindowIsToldOnceASecond(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        UUID network = ownNetwork(helper, player);
        Window window = openNetwork(helper, player, network);
        helper.assertTrue(window.look(), "the first look tells it something");
        helper.assertTrue(!window.look(), "and the next one in the same second nothing");
        int[] told = {0};
        helper.startSequence()
                .thenExecuteFor(60, () -> told[0] += window.look() ? 1 : 0)
                .thenExecute(() -> {
                    helper.assertTrue(told[0] == 2 || told[0] == 3, "times it is told in sixty ticks: " + told[0]);
                    window.server().clickMenuButton(player, StatisticsMenu.BUTTON_RANGE_BASE + Range.TEN_HOURS.ordinal());
                    player.containerMenu.broadcastChanges();
                    helper.assertTrue(LogicPadTests.toldLast(player) instanceof StatisticsPayload(int id, Told news) && id == player.containerMenu.containerId
                            && news.range() == Range.TEN_HOURS, "a packet with the new range is sent to the player: " + LogicPadTests.toldLast(player));
                    helper.assertTrue(manager(helper).delete(network, player), "the rig: the network is deleted");
                    helper.assertTrue(!window.look() && !player.containerMenu.stillValid(player), "the window of a network that is gone is told nothing and closes");
                })
                .thenSucceed();
    }

    /** A hundred clicks in a tick are answered a few times and not a hundred, and what the last of them asked for in the next tick. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStormOfClicksIsAnsweredAFewTimes(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        Window window = openNetwork(helper, player, ownNetwork(helper, player));
        window.look();
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> {
                    int told = 0;
                    for (int click = 0; click < 100; click++) {
                        Range range = Range.byOrdinal(click);
                        helper.assertTrue(window.server().clickMenuButton(player, StatisticsMenu.BUTTON_RANGE_BASE + range.ordinal()), "the rig: a range is a button");
                        told += window.look() ? 1 : 0;
                    }
                    helper.assertValueEqual(told, Costly.A_TICK, "answers to a hundred clicks in one tick");
                    window.server().clickMenuButton(player, StatisticsMenu.BUTTON_RANGE_BASE + Range.TEN_HOURS.ordinal());
                    helper.assertTrue(!window.look(), "the hundred and first is not answered at once");
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertTrue(window.look(), "it is in the next tick");
                    helper.assertValueEqual(window.client().range(), Range.TEN_HOURS, "the range the window ends with");
                })
                .thenSucceed();
    }

    /** That no pad stands still is not known before one could have stood still for long enough. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void thatNoPadStandsStillIsSaidWhenItIsKnown(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        Window window = openNetwork(helper, player, ownNetwork(helper, player));
        window.press(StatisticsMenu.BUTTON_PAGE_BASE + Page.PADS.ordinal(), "the pads' tab");
        helper.startSequence()
                .thenExecuteFor(100, window::look)
                .thenExecute(() -> helper.assertValueEqual(window.client().standing(), -1, "pads that stand still, after five seconds"))
                .thenExecuteFor(150, window::look)
                .thenExecute(() -> helper.assertValueEqual(window.client().standing(), 0, "pads that stand still, after twelve seconds"))
                .thenSucceed();
    }

    /** What a full page weighs on the wire and what putting it together costs: a reading, {@code [perf]}. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void whatAnOpenWindowCosts(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20261227);
        List<Row> rows = new ArrayList<>();
        List<Name> names = new ArrayList<>();
        // Eight rows in sight and four lines of the graph that are not, each up to 64 stacks a second.
        for (int line = 0; line < StatisticsMenu.ROWS + StatisticsMenu.PICKS; line++) {
            boolean inSight = line < StatisticsMenu.ROWS;
            long[] columns = new long[Series.COLUMNS];
            Arrays.setAll(columns, column -> random.nextInt(4_096));
            rows.add(new Row(1_000 + line, inSight ? line : -1, inSight ? -1 : line - StatisticsMenu.ROWS, -1, columns));
            names.add(new Name(1_000 + line, FilterContents.Entry.ofItem(StatisticsTests.thing(line)), "", Optional.empty()));
        }
        Told first = new Told(Page.ITEMS, Range.MINUTE, 0, 6, 3_600, -1, rows, names);
        int full = written(helper, first).readableBytes();
        int next = written(helper, new Told(Page.ITEMS, Range.MINUTE, 0, 6, 3_600, -1, rows, List.of())).readableBytes();
        overTheWire(helper, first);
        // The largest numbers there are, and a pad with the longest label at the end of the world.
        rows.replaceAll(row -> new Row(Integer.MIN_VALUE, row.place(), row.pick(), 13, filled(Series.MOST)));
        names.replaceAll(name -> new Name(Integer.MIN_VALUE, name.picture(), "@".repeat(LinkNetworkManager.MAX_LABEL_LENGTH),
                Optional.of(GlobalPos.of(Level.NETHER, new BlockPos(-29_999_984, -64, 29_999_984)))));
        Told most = new Told(Page.PADS, Range.TEN_HOURS, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, rows, names);
        int widest = written(helper, most).readableBytes();
        overTheWire(helper, most);

        ServerPlayer player = testPlayer(helper);
        UUID network = ownNetwork(helper, player);
        Window window = openNetwork(helper, player, network);
        Ledger ledger = manager(helper).watch(network);
        for (int thing = 0; thing < 64; thing++) {
            ledger.book(Subject.ITEMS).add(null, StatisticsTests.thing(thing), thing % 16, 100 + thing);
        }
        for (int block = 0; block < 200; block++) {
            Subject.Place place = Subject.Place.of(GlobalPos.of(Level.OVERWORLD, new BlockPos(block, 64, 0)));
            ledger.book(Subject.PADS).add(null, place, -1, 100 + block);
        }
        double items = telling(window, Page.ITEMS);
        double pads = telling(window, Page.PADS);
        ActualGenerators.LOGGER.info("[perf] an open statistics window is told {} bytes at first and {} a second from then on, {} at the very most; putting it together takes {} us"
                + " for 64 items and {} us for 200 pads", full, next, widest, StatisticsTests.one(items / 1_000), StatisticsTests.one(pads / 1_000));
        helper.assertTrue(next < 4_096, "a busy page is " + next + " bytes a second");
        helper.assertTrue(items < 1_000_000 && pads < 1_000_000, "telling a page takes " + items + " ns and " + pads);
        helper.succeed();
    }

    private static long[] filled(long value) {
        long[] columns = new long[Series.COLUMNS];
        Arrays.fill(columns, value);
        return columns;
    }

    private static double telling(Window window, Page page) {
        int button = StatisticsMenu.BUTTON_PAGE_BASE + page.ordinal();
        return StatisticsTests.nanos(call -> {
            // Only one in twenty: the rest of the rounds would take a second.
            if (call % 20 == 0) {
                window.server().clickMenuButton(window.player(), button);
                window.server().look();
            }
        }) * 20;
    }

    // ------------------------------------------------------------------ what opens it

    /** At an injector and at a pad the network's; at an injector on no network its own. The back key leads to where it was opened. */
    @GameTest(template = PLATFORM)
    public static void anInjectorAndAPadOpenTheirNetworksStatistics(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        Vec3 beside = helper.absoluteVec(new Vec3(3.5, 1, 3.5));
        player.setPos(beside);
        BlockPos linked = injector(helper).getBlockPos().subtract(helper.absolutePos(BlockPos.ZERO));
        opensAndLeadsBack(helper, player, () -> rightClick(helper, player, linked, false), EnergyInjectorMenu.class, MachineMenu.BUTTON_STATISTICS, null);
        opensAndLeadsBack(helper, player, () -> rightClick(helper, player, SOURCE_PAD, false), LogicPadMenu.class, LogicPadMenu.BUTTON_STATISTICS, null);
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu pad && !pad.isFromAfar(), "the pad's own window is back");

        BlockPos alone = new BlockPos(4, 1, 4);
        helper.setBlock(alone, ModBlocks.ENERGY_INJECTOR.get());
        opensAndLeadsBack(helper, player, () -> rightClick(helper, player, alone, false), EnergyInjectorMenu.class, MachineMenu.BUTTON_STATISTICS, TransferKind.ENERGY);

        player.closeContainer();
        rightClick(helper, player, linked, false);
        player.containerMenu.clickMenuButton(player, MachineMenu.BUTTON_STATISTICS);
        AbstractContainerMenu open = player.containerMenu;
        player.setPos(beside.add(30, 0, 0));
        helper.assertTrue(!open.stillValid(player), "it closes when the player walks away from the injector");
        player.setPos(beside);
        helper.setBlock(linked, Blocks.AIR);
        helper.assertTrue(!open.stillValid(player), "and when the injector is gone");
        helper.succeed();
    }

    /** @param counted what the pages are of: a block that counts this, or null for a network */
    private static void opensAndLeadsBack(GameTestHelper helper, ServerPlayer player, Runnable open, Class<?> from, int button, TransferKind counted) {
        player.closeContainer();
        open.run();
        helper.assertTrue(from.isInstance(player.containerMenu), "the rig: a " + from.getSimpleName() + " is open, but " + player.containerMenu.getClass().getSimpleName());
        helper.assertTrue(player.containerMenu.clickMenuButton(player, button), "a " + from.getSimpleName() + " has a button for statistics");
        Window window = Window.of(helper, player);
        helper.assertValueEqual(window.client().pages(), StatisticsMenu.pages(counted), "the pages a " + from.getSimpleName() + " opens");
        helper.assertTrue(window.look() && window.server().stillValid(player), "it is told something and stays open");
        Windows.back(player);
        helper.assertTrue(from.isInstance(player.containerMenu), "which leads back to a " + from.getSimpleName() + ", but to "
                + player.containerMenu.getClass().getSimpleName());
    }

    /** The pad's tab for statistics is a detour: the way back ends on the same pad, channel and kind. */
    @GameTest(template = PLATFORM)
    public static void aPadsStatisticsLeadBackToTheSameChannelAndKind(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(3.5, 1, 3.5)));
        opensAndLeadsBack(helper, player, () -> {
            rightClick(helper, player, SOURCE_PAD, false);
            player.containerMenu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + 5);
            player.containerMenu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.FLUID.ordinal());
        }, LogicPadMenu.class, LogicPadMenu.BUTTON_STATISTICS, null);
        LogicPadMenu back = LogicPadTests.padWindow(helper, player);
        helper.assertTrue(back.face() == face(helper, SOURCE_PAD), "back at another pad");
        helper.assertTrue(back.activeChannel() == 5 && back.activeKind() == TransferKind.FLUID,
                "back on channel " + back.activeChannel() + ", " + back.activeKind());

        manager(helper).leave(face(helper, SOURCE_PAD));
        helper.assertTrue(!back.clickMenuButton(player, LogicPadMenu.BUTTON_STATISTICS) && player.containerMenu == back, "a pad on no network has none to show");
        helper.succeed();
    }

    /** From a pad's window that was opened out of the overview's list, twenty blocks away. */
    @GameTest(template = FIELD)
    public static void aPadFarAwayOpensThemToo(GameTestHelper helper) {
        BlockPos afar = new BlockPos(20, 1, 20);
        ServerPlayer player = PadOverviewTests.besideTheSource(helper, afar);
        UUID network = face(helper, SOURCE_PAD).networkId();
        opensAndLeadsBack(helper, player, () -> {
            NetworkOverviewMenu list = PadOverviewTests.overview(helper, player, network, helper.absolutePos(SOURCE_PAD), Tab.PADS);
            player.containerMenu = list;
            PadOverviewTests.press(helper, player, list, afar.south());
        }, LogicPadMenu.class, LogicPadMenu.BUTTON_STATISTICS, null);
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu pad && pad.isFromAfar() && pad.face() == face(helper, afar.south()),
                "it is the far pad's window again");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aVaultOpensItsOwnStatistics(GameTestHelper helper) {
        aStoreOpensItsOwn(helper, StoreRigs.vault(helper, new BlockPos(1, 1, 1), 5), HatchKind.ENERGY, TransferKind.ENERGY);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTankOpensItsOwnStatistics(GameTestHelper helper) {
        aStoreOpensItsOwn(helper, StoreRigs.tank(helper, new BlockPos(1, 1, 1), 5), HatchKind.FLUID, TransferKind.FLUID);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aDepotOpensItsOwnStatistics(GameTestHelper helper) {
        aStoreOpensItsOwn(helper, StoreRigs.depot(helper, new BlockPos(1, 1, 1), 5), HatchKind.ITEM, TransferKind.ITEM);
    }

    private static void aStoreOpensItsOwn(GameTestHelper helper, StoreRigs.Store rig, HatchKind doors, TransferKind counted) {
        BlockPos alone = new BlockPos(8, 1, 8);
        if (counted == TransferKind.ENERGY) {
            StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        } else if (counted == TransferKind.ITEM) {
            StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.DIRT), 7);
        }
        rig.lay(doors);
        helper.setBlock(alone, rig.controller());
        ServerPlayer player = testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(alone.above())));
                    rightClick(helper, player, alone, false);
                    helper.assertTrue(player.containerMenu instanceof StoreMenu<?> store && !store.hasStatistics()
                            && !store.clickMenuButton(player, MachineMenu.BUTTON_STATISTICS), "a store that does not stand has no statistics");
                    player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(rig.controllerPos().north())));
                    opensAndLeadsBack(helper, player, () -> rightClick(helper, player, rig.controllerPos(), false), StoreMenu.class, MachineMenu.BUTTON_STATISTICS, counted);
                    // What it holds over time, and how much of it that is.
                    player.containerMenu.clickMenuButton(player, MachineMenu.BUTTON_STATISTICS);
                })
                .thenExecuteFor(Ledger.SECOND + 1, () -> stored(helper, player))
                .thenExecute(() -> {
                    Window window = stored(helper, player);
                    window.press(StatisticsMenu.BUTTON_PAGE_BASE + Page.STORED.ordinal(), "the last tab");
                    helper.assertTrue(window.client().isLevel() && window.at(0).id() == StatisticsMenu.STORED && window.at(0).pick() == 0,
                            "its fill is on the graph by itself");
                    helper.assertValueEqual(window.client().value(window.at(0)), counted == TransferKind.ITEM ? 7.0 : 0.0, "what it holds");
                    helper.assertValueEqual(window.client().kind(), counted, "in what");
                    helper.assertTrue(StatisticsWindowText.tooltip(window.client(), window.at(0), 7).stream()
                                    .anyMatch(line -> keysOf(line).stream().anyMatch(key -> key.startsWith("gui.actualgenerators.statistics.held."))),
                            "a fill is told as an amount and not as a rate");
                })
                .thenSucceed();
    }

    /** Looks once. The buffer the window was opened with is read once only, so each look has a client of its own. */
    private static Window stored(GameTestHelper helper, ServerPlayer player) {
        if (!(player.containerMenu instanceof StatisticsMenu menu)) {
            throw new GameTestAssertException("no statistics are open");
        }
        RegistryFriendlyByteBuf opening = LogicPadTests.openedWith(player);
        opening.readerIndex(0);
        Window window = new Window(helper, player, menu, new StatisticsMenu(menu.containerId, player.getInventory(), opening));
        window.look();
        return window;
    }

    /** With the Linking Tool used on nothing: the network it holds, from anywhere, for a player it lets in and as long as it does. */
    @GameTest(template = PLATFORM, skyAccess = true)
    public static void theLinkingToolUsedInTheAirOpensTheStatistics(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        ServerPlayer friend = testPlayer(helper, "ag-friend");
        LinkNetworkManager manager = manager(helper);
        UUID network = ownNetwork(helper, owner);
        for (ServerPlayer player : List.of(owner, friend)) {
            player.setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
        }
        owner.setXRot(-90);
        friend.setXRot(-90);
        useInTheAir(helper, owner);
        helper.assertTrue(owner.containerMenu == owner.inventoryMenu, "a tool that holds no network opens nothing");

        remember(owner, network);
        owner.setXRot(90);
        useInTheAir(helper, owner);
        helper.assertTrue(owner.containerMenu == owner.inventoryMenu, "used while looking at a block it opens nothing");
        owner.setXRot(-90);
        useInTheAir(helper, owner);
        Window window = Window.of(helper, owner);
        helper.assertTrue(!(LogicPadTests.toldLast(owner) instanceof WindowLeadsBackPayload), "out of the hand there is no window to go back to");
        owner.setPos(owner.position().add(5_000, 0, 5_000));
        helper.assertTrue(window.server().stillValid(owner), "it stays open wherever the player goes");
        owner.closeContainer();
        owner.setItemInHand(InteractionHand.OFF_HAND, owner.getMainHandItem());
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        owner.gameMode.useItem(owner, helper.getLevel(), owner.getOffhandItem(), InteractionHand.OFF_HAND);
        helper.assertTrue(owner.containerMenu == owner.inventoryMenu, "out of the other hand it opens nothing: every click into the air would");

        remember(friend, network);
        useInTheAir(helper, friend);
        helper.assertTrue(friend.containerMenu == friend.inventoryMenu && LogicPadTests.heard(friend).contains("gui.actualgenerators.link.no_access"),
                "a player the network does not let in is told so: " + LogicPadTests.heard(friend));
        helper.assertTrue(manager.invite(network, owner, friend.getUUID(), "ag-friend"), "the rig: the friend is invited");
        useInTheAir(helper, friend);
        helper.assertTrue(Window.of(helper, friend).server().stillValid(friend), "an invited one looks at it");
        helper.assertTrue(manager.removeMember(network, owner, friend.getUUID()), "the rig: and is sent away again");
        helper.assertTrue(!friend.containerMenu.stillValid(friend), "and the window closes when the invitation is over");
        helper.succeed();
    }

    private static void remember(ServerPlayer player, UUID network) {
        player.getMainHandItem().set(ModDataComponents.LAST_NETWORK.get(), network);
    }

    private static void useInTheAir(GameTestHelper helper, ServerPlayer player) {
        player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    // ------------------------------------------------------------------ the injector's own two minutes

    /** An injector's own window is told each second what came in and what went out of it, and remembers two minutes. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void anInjectorsWindowRemembersTwoMinutes(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = EnergyBalanceTests.at(helper, at, EnergyInjectorBlockEntity.class);
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 1, 3.5)));
        rightClick(helper, player, at, false);
        AbstractContainerMenu open = player.containerMenu;
        EnergyInjectorMenu client = new EnergyInjectorMenu(open.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        open.setSynchronizer(new ContainerSynchronizer() {
            @Override
            public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
                for (int index = 0; index < data.length; index++) {
                    client.setData(index, data[index]);
                }
            }

            @Override
            public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {
            }

            @Override
            public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {
            }

            @Override
            public void sendDataChange(AbstractContainerMenu menu, int index, int value) {
                // As wide as the wire is.
                client.setData(index, (short) value);
            }
        });
        helper.assertValueEqual(client.flowSeconds(), 0, "seconds the window knows of when it opens");
        helper.startSequence()
                .thenExecuteFor(70, () -> {
                    open.broadcastChanges();
                    injector.energyStorage().receiveEnergy(3_000, false);
                    injector.energyStorage().extractEnergy(5, false);
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(client.flowSeconds(), 3, "seconds in seventy ticks");
                    for (int ago = 0; ago < 3; ago++) {
                        helper.assertValueEqual(client.flowIn(ago), 60_000L, "FE that came in " + ago + " seconds ago");
                    }
                    helper.assertValueEqual(client.flowIn(3), 0L, "FE that came in before it was open");

                    for (int second = 10; second < 140; second++) {
                        // One amount twice is two seconds; a number that is said again is none.
                        client.setData(EnergyInjectorMenu.DATA_FLOW_IN, second / 2);
                        client.setData(EnergyInjectorMenu.DATA_FLOW_SECOND, second);
                        client.setData(EnergyInjectorMenu.DATA_FLOW_SECOND, second);
                    }
                    helper.assertValueEqual(client.flowSeconds(), EnergyInjectorMenu.FLOW_SECONDS, "seconds it remembers at the most");
                    helper.assertValueEqual((client.flowIn(0) & 0xFFFF) + " " + (client.flowIn(1) & 0xFFFF) + " " + (client.flowIn(119) & 0xFFFF) + " " + client.flowIn(120),
                            "69 69 10 0", "the newest two, the oldest and the one before it");
                })
                .thenSucceed();
    }

    /**
     * The injector's chart: the newest second at the right edge, as tall as it is of the chart's height, a second before
     * the window was open not drawn, and the place under the mouse the column that is drawn there, in both charts.
     */
    @GameTest(template = PLATFORM)
    public static void anInjectorsChartSaysWhatCameWhen(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.ENERGY_INJECTOR.get());
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 1, 3.5)));
        rightClick(helper, player, at, false);
        EnergyInjectorMenu client = new EnergyInjectorMenu(player.containerMenu.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        int last = EnergyInjectorMenu.FLOW_SECONDS - 1;
        helper.assertTrue(!client.isCounted(last) && client.flowTop() > 0, "a chart before its first second has nothing in it, and a height all the same");
        int[] in = {400, 60, 2_000};
        for (int second = 0; second < in.length; second++) {
            client.setData(EnergyInjectorMenu.DATA_FLOW_IN, in[second]);
            client.setData(EnergyInjectorMenu.DATA_FLOW_OUT, 20 * second);
            client.setData(EnergyInjectorMenu.DATA_FLOW_SECOND, 7 + second);
        }
        List<String> said = new ArrayList<>();
        for (int column = 0; column <= last; column++) {
            if (client.isCounted(column)) {
                said.add(EnergyInjectorMenu.secondsAgo(column) + "s:" + client.flowPerTick(true, column) + "/" + client.flowPerTick(false, column));
            }
        }
        helper.assertValueEqual(String.join(" ", said), "2s:20.0/0.0 1s:3.0/1.0 0s:100.0/2.0", "the seconds of the chart from left to right, FE a tick in and out");
        helper.assertValueEqual(client.flowTop(), 120.0, "FE a tick at the chart's top, over the most there was");
        for (ChartPlace chart : List.of(InjectorWindowText.CHART, StatisticsMenu.CHART)) {
            MachineLayout.Box box = chart.box();
            helper.assertValueEqual(chart.columnX(0) + " " + chart.columnX(chart.columns()), box.x() + " " + (box.x() + box.width()), "where the columns begin and end");
            helper.assertTrue(chart.height(0) == box.y() + box.height() - 1 && chart.height(1) == box.y() + 1, "nought is at the foot and the top is inside: " + box);
            for (int x = box.x(); x < box.x() + box.width(); x++) {
                int column = chart.columnAt(x + 0.5);
                helper.assertTrue(chart.columnX(column) <= x && x < chart.columnX(column + 1), "the column under the mouse at " + x + " is said to be " + column
                        + ", which goes from " + chart.columnX(column) + " to " + chart.columnX(column + 1));
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ every word

    /** Every line that is the injector's own, in every language, at its longest: each name, count, rate, reach and moment. */
    @GameTest(template = PLATFORM)
    public static void everyLineOfAnInjectorFits(GameTestHelper helper) {
        Map<String, String> failures = new LinkedHashMap<>();
        int[] measured = {0};
        // While the mouse is on the chart, which moment that is stands in place of its two ends' words.
        List<MachineLayout.Box> boxes = new ArrayList<>(InjectorWindowText.chrome());
        for (int column = 0; column < EnergyInjectorMenu.FLOW_SECONDS; column++) {
            boxes.add(InjectorWindowText.CHART.momentBelow(column, 2));
        }
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), boxes, failures, measured);
            check.fits("the button of one on no network", InjectorWindowText.network(false, ""));
            check.fits("the button that asks whether to leave", InjectorWindowText.leaving());
            PadWindowTests.names(LinkNetworkManager.MAX_NAME_LENGTH).forEach(name -> check.fits("a network", InjectorWindowText.network(true, name)));
            for (int pads : new int[] {0, 1, 12, 999, 9_999, Short.MAX_VALUE}) {
                check.fitsAsWritten("its pads", InjectorWindowText.pads(pads));
            }
            for (boolean in : new boolean[] {true, false}) {
                check.fitsAsWritten("a row", InjectorWindowText.way(in));
                for (double rate = 0.05; rate < 1e18; rate *= 7.77) {
                    check.fitsAsWritten("a rate", InjectorWindowText.rate(in, rate));
                }
            }
            check.fitsAsWritten("where the chart begins", InjectorWindowText.from());
            check.fitsAsWritten("now", InjectorWindowText.now());
            check.fitsAsWritten("a chart with nothing in it", InjectorWindowText.nothingYet());
            for (int column = 0; column < EnergyInjectorMenu.FLOW_SECONDS; column++) {
                check.fitsAsWritten("a moment", InjectorWindowText.moment(column));
            }
            check.fitsAsWritten("the word for the reach", InjectorWindowText.reachWord());
            for (int upgrades = 0; upgrades < Integer.SIZE; upgrades++) {
                check.fits("a reach", InjectorWindowText.reach(new LinkReach(upgrades, false)));
            }
            check.fits("a reach", InjectorWindowText.reach(new LinkReach(0, true)));
        }
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the injector's own text", failures));
        }
        helper.assertTrue(measured[0] > 400, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        helper.succeed();
    }

    /**
     * Every line the window draws, in every language, at its longest numbers: its tabs and ranges, each
     * moment of each range, a chart with nothing in it, a rate and a fill of any size, the heads of the
     * lists and each reason a pad stands still. A thing's name is as long as its mod made it, and is cut.
     */
    @GameTest(template = PLATFORM)
    public static void everyLineFits(GameTestHelper helper) {
        Map<String, String> failures = new LinkedHashMap<>();
        int[] measured = {0};
        ServerPlayer player = testPlayer(helper);
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            Map<String, String> lang = language.getValue();
            for (TransferKind counted : new TransferKind[] {null, TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY}) {
                for (boolean back : new boolean[] {false, true}) {
                    List<Page> pages = StatisticsMenu.pages(counted);
                    PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), lang, StatisticsMenu.chrome(pages), failures, measured);
                    List<String> names = new ArrayList<>(PadWindowTests.names(LinkNetworkManager.MAX_NAME_LENGTH));
                    names.addAll(List.of("Energy Injector", "Energieinjektor", "Stratum Tank", "Flux Vault"));
                    names.forEach(name -> check.placed("the title", StatisticsWindowText.title(name)));
                    names.stream().skip(5).forEach(name -> check.fits("the title of a block", StatisticsWindowText.title(name)));
                    for (Page page : pages) {
                        check.fits("the tab " + page, StatisticsWindowText.tab(pages, page));
                        StatisticsMenu menu = window(player, counted, back);
                        menu.accept(new Told(page, Range.MINUTE, 0, 0, 1, -1, List.of(), List.of()));
                        check.fits("the unit on " + page, StatisticsWindowText.unit(menu));
                    }
                }
            }
            PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), lang, StatisticsMenu.chrome(StatisticsMenu.pages(null)), failures, measured);
            theChartsLines(check, player);
            theRows(check, lang, failures, player);
        }
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the statistics window's text", failures));
        }
        helper.assertTrue(measured[0] > 10_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        helper.succeed();
    }

    /** A client's window. */
    private static StatisticsMenu window(ServerPlayer player, TransferKind counted, boolean back) {
        RegistryFriendlyByteBuf opening = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        opening.writeByte(counted == null ? -1 : counted.ordinal());
        opening.writeBoolean(back);
        opening.writeInt(Accents.PADS);
        return new StatisticsMenu(1, player.getInventory(), opening);
    }

    private static void theChartsLines(PadWindowTests.LineCheck check, ServerPlayer player) {
        StatisticsMenu menu = window(player, null, true);
        for (Range range : Range.values()) {
            check.fitsAsWritten("a range", StatisticsWindowText.range(range));
            check.fitsAsWritten("where the chart begins", StatisticsWindowText.from(range));
            int hours = 36_000;
            // The seconds the newest column can have in it, each with every column before it.
            for (int second = hours; second < hours + range.columnSeconds(); second += Math.max(1, range.columnSeconds() / 60)) {
                menu.accept(new Told(Page.ITEMS, range, 0, 0, second, -1, List.of(), List.of()));
                for (int column = 0; column < Series.COLUMNS; column++) {
                    check.fitsAsWritten("a moment", StatisticsWindowText.moment(column, menu.secondsAgo(column)));
                }
            }
        }
        check.fits("now", StatisticsWindowText.now());
        for (boolean counted : new boolean[] {false, true}) {
            for (boolean anything : new boolean[] {false, true}) {
                check.fits("a chart with nothing in it", StatisticsWindowText.chartEmpty(counted, anything));
            }
        }
        for (double peak = 0.001; peak < 2e17; peak *= 1.17) {
            for (boolean level : new boolean[] {false, true}) {
                for (int line = 0; line <= StatisticsMenu.GRID; line++) {
                    check.fitsAsWritten("a mark of the chart", StatisticsWindowText.mark(line, StatisticsMenu.step(peak, level)));
                }
            }
        }
    }

    private static void theRows(PadWindowTests.LineCheck check, Map<String, String> lang, Map<String, String> failures, ServerPlayer player) {
        FilterContents.Entry barrel = FilterContents.Entry.ofItem(new ItemStack(Items.BARREL));
        Optional<GlobalPos> at = Optional.of(GlobalPos.of(Level.OVERWORLD, new BlockPos(-1234, 64, 1234)));
        StatisticsMenu menu = window(player, null, true);
        Consumer<List<Component>> known = lines -> lines.forEach(line -> keysOf(line).stream()
                .filter(key -> key.contains(ActualGenerators.MODID) && !lang.containsKey(key))
                .forEach(key -> failures.putIfAbsent(key, "no text for " + key)));
        long[] line = filled(5);
        for (int place = 0; place < StatisticsMenu.ROWS; place++) {
            for (int head : new int[] {StatisticsMenu.TOTAL_IN, StatisticsMenu.TOTAL_OUT, StatisticsMenu.ALL_PADS, StatisticsMenu.STORED,
                    StatisticsMenu.OTHERS_IN, StatisticsMenu.OTHERS_OUT, StatisticsMenu.DESTROYED}) {
                Row row = new Row(head, place, 0, -1, line);
                check.fits("the head " + head, StatisticsWindowText.rowName(row, null, -1));
                known.accept(StatisticsWindowText.tooltip(menu, row, 1_234));
            }
            Row standing = new Row(StatisticsMenu.STANDING, place, -1, -1, new long[0]);
            for (int count : new int[] {-1, 0, 1, 2, 9_999}) {
                check.fits("how many stand still", StatisticsWindowText.rowName(standing, null, count));
            }
            Row thing = new Row(1, place, -1, -1, line);
            for (double rate : PadWindowTests.RATES) {
                check.fitsAsWritten("a rate", StatisticsWindowText.rowRate(thing, rate, false));
                check.fitsAsWritten("a fill", StatisticsWindowText.rowRate(thing, Math.floor(rate), true));
            }
            check.fitsAsWritten("the largest rate there is", StatisticsWindowText.rowRate(thing, Series.MOST / 20.0, false));
            check.fitsAsWritten("the largest fill there is", StatisticsWindowText.rowRate(thing, Series.MOST, true));
            for (String label : PadWindowTests.names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
                check.placed("a name", StatisticsWindowText.rowName(thing, new Name(1, barrel, label, at), 0));
            }
            for (StandingPads.Why why : StandingPads.Why.values()) {
                Row pad = new Row(StatisticsMenu.STANDING_PADS, place, -1, why.ordinal(), new long[0]);
                check.placed("a pad that stands still", StatisticsWindowText.rowName(pad, new Name(pad.id(), barrel, "", at), 3));
                check.fits("why it stands still: " + why, StatisticsWindowText.rowReason(pad));
                menu.accept(new Told(Page.PADS, Range.MINUTE, 0, 0, 1, 3, List.of(pad), List.of(new Name(pad.id(), barrel, "Ore", at))));
                known.accept(StatisticsWindowText.tooltip(menu, pad, 0));
            }
        }
        for (Page page : Page.values()) {
            for (boolean picked : new boolean[] {false, true}) {
                Row row = new Row(1, 0, picked ? 0 : -1, -1, line);
                menu.accept(new Told(page, Range.MINUTE, 0, 0, 1, 3, List.of(row), List.of()));
                known.accept(StatisticsWindowText.tooltip(menu, row, 1_234));
            }
        }
    }

    /**
     * Every reason a pad stands still for says under its name what to do about it, or what it waits for, in every
     * language: five of them named only the state ("Paused", "Out of reach"), and the window left the reader there.
     */
    @GameTest(template = "empty")
    public static void everyReasonAPadStandsStillForSaysWhatToDo(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        StatisticsMenu menu = window(player, null, true);
        List<String> wrong = new ArrayList<>();
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        for (StandingPads.Why why : StandingPads.Why.values()) {
            Row pad = new Row(StatisticsMenu.STANDING_PADS, 0, -1, why.ordinal(), new long[0]);
            List<String> keys = StatisticsWindowText.tooltip(menu, pad, 0).stream().flatMap(line -> keysOf(line).stream()).toList();
            int reason = keys.indexOf(keysOf(StatisticsWindowText.reason(why)).getFirst());
            String advice = reason < 0 || reason + 1 >= keys.size() ? "" : keys.get(reason + 1);
            languages.forEach((language, lines) -> {
                String said = lines.getOrDefault(advice, "");
                if (said.isBlank() || said.equals(lines.get(keys.get(Math.max(0, reason))))) {
                    wrong.add(language + ": " + why + " does not say what to do about it");
                } else if (TextWidth.width(said) > StatusHelpTests.LONGEST) {
                    wrong.add(language + ": " + why + " is too long: " + said);
                }
            });
        }
        helper.assertTrue(languages.size() >= 2, "both languages are read");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " reasons of a pad that stands still: " + wrong);
        helper.succeed();
    }

    /** Every translation key in a line, those within its arguments too. */
    private static List<String> keysOf(Component line) {
        List<String> keys = new ArrayList<>();
        if (line.getContents() instanceof TranslatableContents text) {
            keys.add(text.getKey());
            for (Object argument : text.getArgs()) {
                if (argument instanceof Component nested) {
                    keys.addAll(keysOf(nested));
                }
            }
        }
        line.getSiblings().forEach(sibling -> keys.addAll(keysOf(sibling)));
        return keys;
    }
}
