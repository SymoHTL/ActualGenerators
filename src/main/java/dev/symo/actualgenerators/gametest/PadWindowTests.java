package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.PortChannel;
import dev.symo.actualgenerators.logistics.PortFace;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.menu.LinkPortMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import static dev.symo.actualgenerators.gametest.LinkPortTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LinkPortTests.LOT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.barrel;
import static dev.symo.actualgenerators.gametest.LinkPortTests.carry;
import static dev.symo.actualgenerators.gametest.LinkPortTests.count;
import static dev.symo.actualgenerators.gametest.LinkPortTests.face;
import static dev.symo.actualgenerators.gametest.LinkPortTests.items;
import static dev.symo.actualgenerators.gametest.LinkPortTests.linkAll;
import static dev.symo.actualgenerators.gametest.LinkPortTests.manager;
import static dev.symo.actualgenerators.gametest.LinkPortTests.pad;
import static dev.symo.actualgenerators.gametest.LinkPortTests.rightClick;
import static dev.symo.actualgenerators.gametest.LinkPortTests.testPlayer;

/**
 * What the pad window's new controls do to the pad (Symo's picks in {@code design/pad-window.md}):
 * the Pause tab, the Reset tab and the channel names. Every one is pressed through the window, as
 * the screen presses it, never through the pad's own method.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadWindowTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PORT = new BlockPos(4, 1, 2);

    private PadWindowTests() {
    }

    // ------------------------------------------------------------------ pause

    /**
     * A paused pad moves nothing on any channel, whichever end it is, and takes no push; it keeps
     * every setting, and once it runs again the stuff moves.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aPausedPadMovesNothingAndKeepsItsSetup(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PORT, NEAR_PORT);
        carry(helper, ITEMS, TransferKind.ITEM);
        items(helper, SOURCE_PORT).setRole(false, true);
        items(helper, SOURCE_PORT).setPush(true);
        items(helper, NEAR_PORT).setRole(true, false);
        LinkPortMenu sender = window(helper, player, SOURCE_PORT);

        sender.clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
        PortFace source = face(helper, SOURCE_PORT);
        helper.assertTrue(source.paused() && sender.paused(), "the Pause tab pauses the pad");
        PortChannel link = items(helper, SOURCE_PORT);
        helper.assertTrue(link.extractEnabled() && link.pushEnabled(), "and keeps what it was told");
        ItemStack refused = source.pushItems(new ItemStack(Items.COBBLESTONE, 4), true);
        helper.assertValueEqual(refused.getCount(), 4, "a paused pad takes no push");

        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "a paused sender sends nothing");
                    sender.clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                    helper.assertTrue(!face(helper, SOURCE_PORT).paused(), "a second click runs it again");
                    helper.assertValueEqual(face(helper, SOURCE_PORT).pushItems(new ItemStack(Items.COBBLESTONE, 4), true)
                            .getCount(), 0, "and a running pad takes the same push");
                    window(helper, player, NEAR_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                    helper.assertTrue(face(helper, NEAR_PORT).paused(), "the receiver is paused now");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "a paused receiver takes nothing");
                    helper.assertTrue(items(helper, NEAR_PORT).insertEnabled(), "and is still a receiver");
                    window(helper, player, NEAR_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), LOT,
                        "both running: everything arrives"))
                .thenSucceed();
    }

    /** A paused receiver of redstone puts out nothing, and its lamp goes out; run again, it lights. */
    @GameTest(template = PLATFORM)
    public static void aPausedRedstoneReceiverPutsOutNothing(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        helper.setBlock(SOURCE, Blocks.STONE);
        pad(helper, SOURCE_PORT, Direction.NORTH);
        BlockPos lever = SOURCE_PORT.south();
        helper.setBlock(lever.south(), Blocks.STONE);
        helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH));
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PORT, Direction.NORTH);
        BlockPos lamp = FAR_PORT.south();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PORT), null);
        manager.join(face(helper, FAR_PORT), network);
        manager.setChannelKind(network, ITEMS, TransferKind.REDSTONE, true);
        face(helper, SOURCE_PORT).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, FAR_PORT).link(ITEMS, TransferKind.REDSTONE).toggleInsert();
        helper.pullLever(lever);

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PORT).signalOut(), 15, "the rig: the lever's level is across");
                    window(helper, player, FAR_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PORT).signalOut(), 0, "a paused receiver puts out nothing");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                    window(helper, player, FAR_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PORT).signalOut(), 15, "run again, it does");
                    window(helper, player, SOURCE_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> helper.assertValueEqual(face(helper, FAR_PORT).signalOut(), 0,
                        "and a paused sender of redstone reads nothing for the channel"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ reset

    /**
     * The Reset tab blanks the pad: every link, the label and the pause go, the filters and
     * upgrades go back into the player's inventory, and the pad stays on its network, which keeps
     * what its channels carry.
     */
    @GameTest(template = PLATFORM)
    public static void theResetTabBlanksThePadAndGivesBackItsFiltersAndUpgrades(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        linkAll(helper, SOURCE_PORT, NEAR_PORT);
        carry(helper, ITEMS, TransferKind.ITEM);
        PortFace source = face(helper, SOURCE_PORT);
        UUID network = source.networkId();
        PortChannel link = items(helper, SOURCE_PORT);
        link.setRole(true, true);
        link.setPriority(5);
        link.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        source.link(7, TransferKind.ENERGY).setRole(true, false);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        source.filterHandler().setStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM), filter);
        helper.assertTrue(source.upgradeHandler().insertItem(PortFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), false)
                .isEmpty(), "the rig: the tier upgrade goes in");
        manager(helper).relabel(source, "smelter in", false, player);
        source.setPaused(true);
        helper.assertValueEqual(source.label(), "smelter in", "the rig: the pad wears a label");

        window(helper, player, SOURCE_PORT).clickMenuButton(player, LinkPortMenu.BUTTON_RESET);

        for (int channel = 0; channel < PortFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                helper.assertTrue(source.link(channel, kind).isBlank(), "every link is blank, but channel " + channel
                        + " " + kind + " is not");
            }
        }
        helper.assertValueEqual(source.label(), "", "the label is off");
        helper.assertTrue(!source.paused(), "and the pause");
        helper.assertTrue(source.filterHandler().getStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty()
                && source.upgradeHandler().getStackInSlot(PortFace.SLOT_TIER).isEmpty(), "the slots are empty");
        helper.assertValueEqual(held(player.getInventory(), ModItems.FILTER.get()), 1, "the filter is the player's again");
        helper.assertValueEqual(held(player.getInventory(), ModItems.IRON_TIER_UPGRADE.get()), 1, "and the upgrade");
        helper.assertValueEqual(source.networkId(), network, "the pad stays on its network");
        helper.assertTrue(manager(helper).channelCarries(network, ITEMS, TransferKind.ITEM),
                "and the network still carries what it did on the channel");
        helper.assertTrue(manager(helper).labels(network).contains("smelter in"),
                "and the label stays the network's for the pads still wearing it");
        helper.succeed();
    }

    // ------------------------------------------------------------------ channel names

    /**
     * A channel's name belongs to the network: typed in one pad's window it is what every pad on
     * the network calls that channel, cut at sixteen characters, and only a player who may use
     * the network names one. A pad on no network has no names.
     */
    @GameTest(template = PLATFORM)
    public static void aChannelNameIsTheNetworksAndOnlyItsPlayersNameIt(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "names_owner");
        ServerPlayer guest = testPlayer(helper, "names_guest");
        UUID network = manager.create("Names", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);

        LinkPortMenu named = window(helper, owner, SOURCE_PORT);
        named.setChannelName(3, "Smelter feed");
        helper.assertValueEqual(named.channelName(3), "Smelter feed", "the window that named it says it");
        helper.assertValueEqual(window(helper, owner, NEAR_PORT).channelName(3), "Smelter feed",
                "and so does a window on another pad of the network");
        helper.assertValueEqual(manager.channelNames(network).get(4), "", "a channel nobody named has no name");
        named.setChannelName(4, "§cA name far too long for it");
        String cut = manager.channelNames(network).get(4);
        helper.assertValueEqual(cut, "A name far too l", "no formatting, cut at sixteen");
        helper.assertValueEqual(cut.length(), ChannelSettings.MAX_NAME_LENGTH, "sixteen");
        named.setChannelName(4, "");
        helper.assertValueEqual(manager.channelNames(network).get(4), "", "an empty name takes it off");

        window(helper, guest, SOURCE_PORT).setChannelName(3, "Mine now");
        helper.assertValueEqual(manager.channelNames(network).get(3), "Smelter feed",
                "a player the network is not shared with names nothing");
        helper.assertValueEqual(window(helper, owner, FAR_PORT).channelName(3), "", "a pad on no network has no names");
        window(helper, owner, FAR_PORT).setChannelName(3, "Nowhere");
        helper.assertValueEqual(manager.channelNames(network).get(3), "Smelter feed", "and names nothing");

        // The client's copy: the opener's list and every rename after it.
        named.acceptChannelNames(List.of("a", "b", "c", "Ore line"));
        helper.assertValueEqual(named.channelName(3), "Smelter feed",
                "on the server the window reads the network, never a copy");
        helper.succeed();
    }

    // ------------------------------------------------------------------ every line fits

    /** Counts of pads, injectors and pads short of something, up to the most a network can hold. */
    private static final int[] COUNTS = {0, 1, 9, 99, 999, 9_999, 32_767};
    /** The popover's rows (the screen lists at most six suggestions). */
    private static final int LABEL_ROWS = 6;

    /**
     * Every line the pad window draws fits its box, in every language we ship, at every value it
     * can show: the screen draws text through {@code Chrome.drawLine} and nothing else (the
     * build's {@code checkPadWindowTextIsFitted}), so the lines built here are what is drawn.
     *
     * <p>The numbers are swept, not sampled: every m·10^e and the one under it, and four-digit
     * mantissas at the formatter's rounding edges (157,700 is "158k"; the old formatter wrote
     * "157.7k"), clamped to what the field can hold for the kind; every priority and every delay;
     * and the rate over the product of amount and delay. Names are the widest a player can type
     * ('@', and full-width glyphs) at the longest they are kept. Then the real window on every
     * tab: each line it draws lies inside a box of its chrome, and each carry box inside its tab.
     *
     * <p>Seen red (2026-12-11), all three in one run, nine boxes named: the old formatter's one
     * decimal up to 999 ({@code shortDecimal} at {@code < 999.5}: "123.4k" in field 1's value
     * box), the Delay caption given 22 pixels ({@code CAPTION_WIDTH {24, 22}}), and the label
     * and label-row lines without their name cut.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void everyLineOfThePadWindowFits(GameTestHelper helper) {
        // The first failure of each box, so one run shows every box that overflows.
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        int[] measured = {0};
        Map<TransferKind, List<PadWindowText.Line>> real = realWindow(helper);
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            Map<String, String> lang = language.getValue();
            ToIntFunction<Component> width = text -> TextWidth.width(TextWidth.worstCase(text, lang));
            Consumer<PadWindowText.Line> fits = line -> {
                measured[0]++;
                Component text = line.fit(width);
                int drawn = width.applyAsInt(text);
                if (drawn > line.room()) {
                    failures.putIfAbsent(line.box().name(), language.getKey() + ": \"" + TextWidth.worstCase(text, lang)
                            + "\" is " + drawn + " pixels and its " + line.box().name() + " has " + line.room());
                }
            };
            staticLines(fits);
            real.values().forEach(lines -> lines.forEach(fits));
        }

        // Where the real window draws: every line inside a box of its chrome, every carry box inside its tab.
        for (Map.Entry<TransferKind, List<PadWindowText.Line>> tab : real.entrySet()) {
            List<MachineLayout.Box> chrome = LinkPortMenu.chrome(tab.getKey());
            for (PadWindowText.Line line : tab.getValue()) {
                if (chrome.stream().noneMatch(box -> inside(line.box(), box))) {
                    failures.putIfAbsent(tab.getKey() + " " + line.box().name(),
                            tab.getKey() + ": " + line.box().name() + " " + line.box() + " lies in no box of the window");
                }
            }
        }
        for (TransferKind kind : TransferKind.all()) {
            helper.assertTrue(inside(LinkPortMenu.carryBox(kind), LinkPortMenu.tabButton(kind)),
                    kind + "'s carry box lies inside its tab");
        }
        for (int row = 0; row < LABEL_ROWS; row++) {
            helper.assertTrue(inside(LinkPortMenu.labelRowText(row), LinkPortMenu.labelRow(row)), "row " + row + "'s text in its row");
        }
        for (MachineLayout.Box button : List.of(LinkPortMenu.LABEL_PULL_BUTTON, LinkPortMenu.LABEL_PUSH_BUTTON)) {
            helper.assertTrue(inside(LinkPortMenu.buttonText(button), button), button.name() + "'s text on its button");
        }

        if (!failures.isEmpty()) {
            helper.fail(failures.size() + " boxes of the pad window overflow:\n  " + String.join("\n  ", failures.values()));
        }
        helper.assertTrue(measured[0] > 10_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        ActualGenerators.LOGGER.info("[padwindow] {} lines measured in {} languages, every one fits",
                measured[0], MachineWindowText.languages().size());
        helper.succeed();
    }

    /** Every line the builders make, at the extremes of what goes into them. */
    private static void staticLines(Consumer<PadWindowText.Line> fits) {
        // The label box and its popover.
        fits.accept(PadWindowText.labelEmpty(LinkPortMenu.LABEL_TEXT));
        for (String name : names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
            fits.accept(PadWindowText.label(LinkPortMenu.LABEL_TEXT, name));
            fits.accept(PadWindowText.labelCaption(LinkPortMenu.LABEL_CAPTION, name));
            for (int row = 0; row < LABEL_ROWS; row++) {
                fits.accept(PadWindowText.labelRow(LinkPortMenu.labelRowText(row), name));
            }
        }
        for (int filters : COUNTS) {
            for (int upgrades : COUNTS) {
                fits.accept(PadWindowText.banner(LinkPortMenu.LABEL_TEXT, filters, upgrades));
            }
        }
        for (int row = 0; row < LABEL_ROWS; row++) {
            fits.accept(PadWindowText.labelNone(LinkPortMenu.labelRowText(row), true));
            fits.accept(PadWindowText.labelNone(LinkPortMenu.labelRowText(row), false));
        }
        fits.accept(PadWindowText.popover(LinkPortMenu.buttonText(LinkPortMenu.LABEL_PULL_BUTTON), "gui.actualgenerators.link.label.pull"));
        fits.accept(PadWindowText.popover(LinkPortMenu.buttonText(LinkPortMenu.LABEL_PUSH_BUTTON), "gui.actualgenerators.link.label.push"));

        // The band, under every colour, unnamed and named.
        for (int channel = 0; channel < PortFace.CHANNELS; channel++) {
            fits.accept(PadWindowText.band(LinkPortMenu.BAND_TEXT, channel, ""));
            for (String name : names(ChannelSettings.MAX_NAME_LENGTH)) {
                fits.accept(PadWindowText.band(LinkPortMenu.BAND_TEXT, channel, name));
            }
        }

        // The roles and the strips' segments, picked or not.
        for (int button : new int[]{LinkPortMenu.BUTTON_INSERT, LinkPortMenu.BUTTON_EXTRACT, LinkPortMenu.BUTTON_PUSH}) {
            fits.accept(LinkPortMenu.roleLine(button));
        }
        for (boolean picked : new boolean[]{false, true}) {
            for (SignalSource source : SignalSource.values()) {
                fits.accept(PadWindowText.segment(LinkPortMenu.segmentText(LinkPortMenu.sourceSegment(source)),
                        source.shortLabel(), picked));
            }
            for (int index = 0; index < LinkPortMenu.SPREAD_ORDER.length; index++) {
                fits.accept(PadWindowText.segment(LinkPortMenu.segmentText(LinkPortMenu.spreadSegment(index)),
                        LinkPortMenu.SPREAD_ORDER[index].shortLabel(), picked));
            }
        }

        // The four numbers, captions and values, on every tab.
        for (TransferKind kind : TransferKind.all()) {
            for (int field = 0; field < LinkPortMenu.FIELD_COUNT; field++) {
                fits.accept(PadWindowText.caption(LinkPortMenu.fieldCaption(field), field, kind));
                for (long value : fieldValues(field, kind)) {
                    fits.accept(PadWindowText.value(LinkPortMenu.fieldValueText(field), field, kind, (int) value, false));
                    fits.accept(PadWindowText.value(LinkPortMenu.fieldValueText(field), field, kind, (int) value, true));
                }
            }
        }

        // The rate line: every state it can be in on every tab, then every flow amount by delay.
        for (TransferKind kind : TransferKind.all()) {
            for (int bits = 0; bits < 64; bits++) {
                for (SignalSource source : SignalSource.values()) {
                    fits.accept(PadWindowText.rate(LinkPortMenu.RATE_LINE, kind, new PadWindowText.Flow(
                            (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0,
                            (bits & 32) != 0, source, 1, 1)));
                }
            }
            if (kind == TransferKind.REDSTONE) {
                continue;
            }
            for (long amount : sweep(PortChannel.unitFor(kind), PortChannel.ceilingFor(kind))) {
                for (long delay : sweep(1, PortChannel.MAX_DELAY_TICKS)) {
                    fits.accept(PadWindowText.rate(LinkPortMenu.RATE_LINE, kind, new PadWindowText.Flow(
                            true, true, false, true, true, false, SignalSource.SIGNAL, (int) amount, (int) delay)));
                }
            }
        }

        // The network line: none, then every name by every count, in reach and out of it.
        fits.accept(PadWindowText.network(LinkPortMenu.NETWORK_TEXT, null));
        for (String name : names(LinkNetworkManager.MAX_NAME_LENGTH)) {
            for (int pads : COUNTS) {
                for (int injectors : COUNTS) {
                    for (boolean inReach : new boolean[]{true, false}) {
                        fits.accept(PadWindowText.network(LinkPortMenu.NETWORK_TEXT,
                                new PadWindowText.Network(name, pads, injectors, inReach)));
                    }
                }
            }
        }
    }

    /** The lines of a real window on every tab, on a network whose name, channel names and counts are as wide as they get. */
    private static Map<TransferKind, List<PadWindowText.Line>> realWindow(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "fit_owner");
        UUID network = manager.create("@".repeat(LinkNetworkManager.MAX_NAME_LENGTH), helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);
        LinkPortMenu menu = window(helper, owner, SOURCE_PORT);
        for (int channel = 0; channel < PortFace.CHANNELS; channel++) {
            menu.setChannelName(channel, "@".repeat(ChannelSettings.MAX_NAME_LENGTH));
        }
        Map<TransferKind, List<PadWindowText.Line>> tabs = new java.util.EnumMap<>(TransferKind.class);
        for (TransferKind kind : TransferKind.all()) {
            menu.clickMenuButton(owner, LinkPortMenu.BUTTON_TAB_BASE + kind.ordinal());
            menu.clickMenuButton(owner, LinkPortMenu.BUTTON_EXTRACT);
            tabs.put(kind, menu.textLines());
        }
        return tabs;
    }

    /** The names to try at a length: none, one letter, the widest ASCII glyph and a full-width one, each at the most kept. */
    private static List<String> names(int length) {
        return List.of("", "A", "@".repeat(length), "電".repeat(length), "Ab ".repeat(length / 3 + 1).substring(0, length));
    }

    /** What a field can hold for a kind: every priority and every delay, and the sweep of keep and amount. */
    private static List<Long> fieldValues(int field, TransferKind kind) {
        return switch (field) {
            case LinkPortMenu.FIELD_PRIORITY -> sweepAll(PortChannel.MIN_PRIORITY, PortChannel.MAX_PRIORITY);
            case LinkPortMenu.FIELD_DELAY -> sweepAll(1, PortChannel.MAX_DELAY_TICKS);
            case LinkPortMenu.FIELD_KEEP -> sweep(0, PortChannel.ceilingFor(kind));
            default -> sweep(PortChannel.unitFor(kind), PortChannel.ceilingFor(kind));
        };
    }

    private static List<Long> sweepAll(long low, long high) {
        List<Long> values = new ArrayList<>();
        for (long value = low; value <= high; value++) {
            values.add(value);
        }
        return values;
    }

    /** Four significant digits where a shortened number rounds or gains a digit. */
    private static final long[] EDGES = {1234, 1577, 4321, 9876, 9949, 9950, 9951, 9994, 9995, 9999};

    /**
     * Every m·10^e and the one under it for m one to nine, and every {@link #EDGES} mantissa at
     * every power, clamped to {@code [low, high]}, and both ends.
     */
    private static List<Long> sweep(long low, long high) {
        java.util.TreeSet<Long> values = new java.util.TreeSet<>(List.of(low, high));
        for (long power = 1; power <= 10_000_000_000L; power *= 10) {
            for (long m = 1; m <= 9; m++) {
                values.add(Math.clamp(m * power, low, high));
                values.add(Math.clamp(m * power - 1, low, high));
            }
            for (long edge : EDGES) {
                values.add(Math.clamp(edge * power / 1000, low, high));
            }
        }
        return new ArrayList<>(values);
    }

    private static boolean inside(MachineLayout.Box inner, MachineLayout.Box outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    // ------------------------------------------------------------------ upgrades by hand

    /**
     * A pad upgrade goes in the way a machine upgrade does: crouch and use it on the pad (Symo's
     * pick 9, {@code design/pad-window.md}); a player the network is not shared with fits nothing.
     * On a labelled pad the tier reaches every other pad wearing the label, out of the player's
     * inventory, as a drop into the window's slot does. Reach is no longer a pad's: that is
     * {@link #rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand}.
     *
     * <p>Seen red (2026-12-11) before the range upgrade and the card had a crouch-use, and with
     * the tier's pad branch as it was: the peer kept no tier and the guest's gold went in.
     */
    @GameTest(template = PLATFORM)
    public static void anUpgradeUsedOnAPadGoesInAndReachesItsLabel(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "fit_owner_by_hand");
        ServerPlayer guest = testPlayer(helper, "fit_guest_by_hand");
        UUID network = manager.create("Fitted by hand", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);
        manager.join(face(helper, FAR_PORT), network);
        window(helper, owner, SOURCE_PORT).setLabel("feed", true);
        window(helper, owner, NEAR_PORT).setLabel("feed", false);
        owner.containerMenu = owner.inventoryMenu;

        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.IRON_TIER_UPGRADE.toStack(2));
        rightClick(helper, owner, SOURCE_PORT, true);
        helper.assertValueEqual(face(helper, SOURCE_PORT).tier(), MachineTier.IRON, "a crouch-use fits the tier");
        helper.assertValueEqual(face(helper, NEAR_PORT).tier(), MachineTier.IRON, "and reaches the label too");
        helper.assertTrue(owner.getMainHandItem().isEmpty(), "both out of the stack in hand");

        guest.setItemInHand(InteractionHand.MAIN_HAND, ModItems.GOLD_TIER_UPGRADE.toStack());
        rightClick(helper, guest, SOURCE_PORT, true);
        helper.assertValueEqual(face(helper, SOURCE_PORT).tier(), MachineTier.IRON,
                "a player the network is not shared with fits nothing");
        helper.assertValueEqual(guest.getMainHandItem().getCount(), 1, "and keeps what they held");
        helper.succeed();
    }

    /**
     * Reach is the network's (Symo, 2026-12-12): range upgrades and the Unbound Link Card go in by a
     * crouch-use on its Energy Injector. Range upgrades fill the slot up to what an injector counts,
     * which is the whole dimension for every pad of the network, and a full slot takes no more; the
     * card goes into one injector of a network and is refused by the next; a crouch-use on a pad
     * puts neither in; a player the network is not shared with fits nothing.
     */
    @GameTest(template = PLATFORM)
    public static void rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "reach_owner_by_hand");
        ServerPlayer guest = testPlayer(helper, "reach_guest_by_hand");
        UUID network = manager.create("Reach by hand", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);
        BlockPos firstAt = new BlockPos(2, 2, 4);
        BlockPos secondAt = new BlockPos(4, 2, 4);
        EnergyInjectorBlockEntity first = injectorOn(helper, firstAt, network);
        EnergyInjectorBlockEntity second = injectorOn(helper, secondAt, network);
        owner.containerMenu = owner.inventoryMenu;

        int max = LinkReach.maxUpgrades();
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINK_RANGE_UPGRADE.toStack(max + 1));
        rightClick(helper, owner, SOURCE_PORT, true);
        helper.assertValueEqual(face(helper, SOURCE_PORT).reach().upgrades(), 0, "a crouch-use on a pad puts no range upgrade in");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), max + 1, "and the stack stays in hand");
        rightClick(helper, owner, firstAt, true);
        helper.assertValueEqual(first.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE).getCount(), max,
                "a crouch-use on the injector fills its range slot");
        helper.assertTrue(face(helper, SOURCE_PORT).reach().wholeDimension() && face(helper, NEAR_PORT).reach().wholeDimension(),
                "and every pad of the network reaches the whole dimension");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "out of the stack in hand");
        rightClick(helper, owner, firstAt, true);
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "a full slot takes no more");

        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.UNBOUND_LINK_CARD.toStack(2));
        rightClick(helper, owner, firstAt, true);
        helper.assertTrue(face(helper, NEAR_PORT).reach().unbound(), "the card goes into the injector and the network is unbound");
        rightClick(helper, owner, secondAt, true);
        helper.assertTrue(second.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_CARD).isEmpty(),
                "and into no second injector of the network");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "the one refused stays in hand");

        guest.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINK_RANGE_UPGRADE.toStack());
        rightClick(helper, guest, secondAt, true);
        helper.assertTrue(second.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE).isEmpty(),
                "a player the network is not shared with fits nothing");
        helper.assertValueEqual(guest.getMainHandItem().getCount(), 1, "and keeps what they held");
        helper.succeed();
    }

    private static EnergyInjectorBlockEntity injectorOn(GameTestHelper helper, BlockPos pos, UUID network) {
        helper.setBlock(pos, ModBlocks.ENERGY_INJECTOR.get());
        if (!(helper.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector)) {
            throw new IllegalStateException("no energy injector at " + pos);
        }
        manager(helper).joinInjector(injector, network);
        return injector;
    }

    /**
     * An ingredient dragged out of JEI onto the pad window's filter slot goes on the Filter in that
     * slot (Symo's C6): JEI's drop sends {@code SetFilterPayload}, whose handler calls
     * {@link LinkPortMenu#addToOpenFilter}, so the test calls that. Once a list, a pad wearing the
     * same label follows, the energy tab has no filter to add to, and a player the network is not
     * shared with adds nothing. Seen red with the entry written onto the filter in place instead of
     * set back into the slot (the label's pad kept a blank filter), and with the access check gone
     * (the guest's dirt went on).
     */
    @GameTest(template = PLATFORM)
    public static void anEntryDroppedOnThePadsFilterSlotGoesOnTheFilterInIt(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "drop_owner_on_filter");
        ServerPlayer guest = testPlayer(helper, "drop_guest_on_filter");
        UUID network = manager.create("Dropped on", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PORT), network);
        manager.join(face(helper, NEAR_PORT), network);
        window(helper, owner, SOURCE_PORT).setLabel("sorted", true);
        window(helper, owner, NEAR_PORT).setLabel("sorted", false);
        int slot = PortFace.filterSlot(ITEMS, TransferKind.ITEM);

        LinkPortMenu menu = window(helper, owner, SOURCE_PORT);
        menu.clickMenuButton(owner, LinkPortMenu.BUTTON_CHANNEL_BASE + ITEMS);
        menu.clickMenuButton(owner, LinkPortMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(face(helper, SOURCE_PORT).filterHandler().getStackInSlot(slot).isEmpty(),
                "an empty slot has no filter to add to");
        owner.getInventory().add(ModItems.FILTER.toStack());
        menu.setCarried(ModItems.FILTER.toStack());
        menu.clicked(menu.openFilterSlot().index, 0, net.minecraft.world.inventory.ClickType.PICKUP, owner);
        helper.assertTrue(face(helper, SOURCE_PORT).filterHandler().getStackInSlot(slot).is(ModItems.FILTER.get()),
                "the rig: a click puts the filter into the open slot");

        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)));
        List<FilterContents.Entry> wanted = List.of(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)),
                FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)));
        helper.assertValueEqual(FilterItem.contents(face(helper, SOURCE_PORT).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "each drop goes on the filter once, in order");
        helper.assertValueEqual(FilterItem.contents(face(helper, NEAR_PORT).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "and the pad wearing the label follows");

        menu.clickMenuButton(owner, LinkPortMenu.BUTTON_TAB_BASE + TransferKind.ENERGY.ordinal());
        helper.assertTrue(menu.openFilterSlot() == null, "the energy tab has no filter slot");
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)));

        // The pad remembers the view it was left on and opens on it; a guest's own clicks are refused.
        menu.clickMenuButton(owner, LinkPortMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        LinkPortMenu theirs = window(helper, guest, SOURCE_PORT);
        helper.assertTrue(theirs.openFilterSlot() != null && theirs.openFilterSlot().getItem().is(ModItems.FILTER.get()),
                "the rig: the guest's window opens on the filter");
        theirs.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)));
        helper.assertValueEqual(FilterItem.contents(face(helper, SOURCE_PORT).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "nothing from the energy tab, and nothing from a player the network is not shared with");
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** A pad window on the north pad at {@code pos}, as {@code player} opens it. */
    private static LinkPortMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof LinkPortBlockEntity port)) {
            throw new IllegalStateException("no logic port at " + pos);
        }
        LinkPortMenu menu = new LinkPortMenu(1, player.getInventory(), port, Direction.NORTH);
        player.containerMenu = menu;
        return menu;
    }

    private static int held(Inventory inventory, Item item) {
        int found = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                found += inventory.getItem(slot).getCount();
            }
        }
        return found;
    }
}
