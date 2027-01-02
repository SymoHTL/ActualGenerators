package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkReach;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.logistics.SlotList;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.network.InviteMemberPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.LOT;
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
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * What the pad window's controls do to the pad: the Pause tab, the Reset tab and the channel
 * names. Every one is pressed through the window, as the screen presses it, never through the
 * pad's own method.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadWindowTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos FAR = new BlockPos(4, 1, 1);
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);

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
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        items(helper, SOURCE_PAD).setRole(false, true);
        items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        items(helper, SOURCE_PAD).setPush(true);
        items(helper, NEAR_PAD).setRole(true, false);
        LogicPadMenu sender = window(helper, player, SOURCE_PAD);

        sender.clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
        PadFace source = face(helper, SOURCE_PAD);
        helper.assertTrue(source.paused() && sender.paused(), "the Pause tab pauses the pad");
        PadChannel link = items(helper, SOURCE_PAD);
        helper.assertTrue(link.extractEnabled() && link.pushEnabled(), "and keeps what it was told");
        ItemStack refused = source.pushItems(new ItemStack(Items.COBBLESTONE, 4), true);
        helper.assertValueEqual(refused.getCount(), 4, "a paused pad takes no push");

        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "a paused sender sends nothing");
                    sender.clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                    helper.assertTrue(!face(helper, SOURCE_PAD).paused(), "a second click runs it again");
                    helper.assertValueEqual(face(helper, SOURCE_PAD).pushItems(new ItemStack(Items.COBBLESTONE, 4), true)
                            .getCount(), 0, "and a running pad takes the same push");
                    window(helper, player, NEAR_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                    helper.assertTrue(face(helper, NEAR_PAD).paused(), "the receiver is paused now");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(count(helper, NEAR, Items.COBBLESTONE), 0, "a paused receiver takes nothing");
                    helper.assertTrue(items(helper, NEAR_PAD).insertEnabled(), "and is still a receiver");
                    window(helper, player, NEAR_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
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
        pad(helper, SOURCE_PAD, Direction.NORTH);
        BlockPos lever = SOURCE_PAD.south();
        helper.setBlock(lever.south(), Blocks.STONE);
        helper.setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, Direction.NORTH));
        helper.setBlock(FAR, Blocks.STONE);
        pad(helper, FAR_PAD, Direction.NORTH);
        BlockPos lamp = FAR_PAD.south();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(face(helper, SOURCE_PAD), null);
        manager.join(face(helper, FAR_PAD), network);
        face(helper, SOURCE_PAD).link(ITEMS, TransferKind.REDSTONE).toggleExtract();
        face(helper, FAR_PAD).link(ITEMS, TransferKind.REDSTONE).toggleInsert();
        helper.pullLever(lever);

        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 15, "the rig: the lever's level is across");
                    window(helper, player, FAR_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0, "a paused receiver puts out nothing");
                    helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
                    window(helper, player, FAR_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 15, "run again, it does");
                    window(helper, player, SOURCE_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
                })
                .thenExecuteAfter(5, () -> helper.assertValueEqual(face(helper, FAR_PAD).signalOut(), 0,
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
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        PadFace source = face(helper, SOURCE_PAD);
        UUID network = source.networkId();
        PadChannel link = items(helper, SOURCE_PAD);
        link.setRole(true, true);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        link.setPriority(5);
        link.setRedstoneMode(PadAction.OUT, RedstoneMode.WITH_SIGNAL);
        link.setDistribution(Distribution.ROUND_ROBIN);
        source.link(7, TransferKind.ENERGY).setRole(true, false);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        source.filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM), filter);
        helper.assertTrue(source.upgradeHandler().insertItem(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack(), false)
                .isEmpty(), "the rig: the tier upgrade goes in");
        manager(helper).relabel(source, "smelter in", false, player);
        source.setPaused(true);
        helper.assertValueEqual(source.label(), "smelter in", "the rig: the pad wears a label");

        window(helper, player, SOURCE_PAD).clickMenuButton(player, LogicPadMenu.BUTTON_RESET);

        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                helper.assertTrue(source.link(channel, kind).isBlank(), "every link is blank, but channel " + channel
                        + " " + kind + " is not");
            }
        }
        helper.assertValueEqual(source.label(), "", "the label is off");
        helper.assertTrue(!source.paused(), "and the pause");
        helper.assertTrue(source.filterHandler().getStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.ITEM)).isEmpty()
                && source.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER).isEmpty(), "the slots are empty");
        helper.assertValueEqual(held(player.getInventory(), ModItems.FILTER.get()), 1, "the filter is the player's again");
        helper.assertValueEqual(held(player.getInventory(), ModItems.IRON_TIER_UPGRADE.get()), 1, "and the upgrade");
        helper.assertValueEqual(source.networkId(), network, "the pad stays on its network");
        helper.assertTrue(!manager(helper).channelCarries(network, ITEMS, TransferKind.ITEM),
                "and with its cards off nobody has items on the channel any more");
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
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);

        LogicPadMenu named = window(helper, owner, SOURCE_PAD);
        named.setChannelName(3, "Smelter feed");
        helper.assertValueEqual(named.channelName(3), "Smelter feed", "the window that named it says it");
        helper.assertValueEqual(window(helper, owner, NEAR_PAD).channelName(3), "Smelter feed",
                "and so does a window on another pad of the network");
        helper.assertValueEqual(manager.channelNames(network).get(4), "", "a channel nobody named has no name");
        named.setChannelName(4, "§cA name far too long for it");
        String cut = manager.channelNames(network).get(4);
        helper.assertValueEqual(cut, "A name far too l", "no formatting, cut at sixteen");
        helper.assertValueEqual(cut.length(), ChannelSettings.MAX_NAME_LENGTH, "sixteen");
        named.setChannelName(4, "");
        helper.assertValueEqual(manager.channelNames(network).get(4), "", "an empty name takes it off");

        window(helper, guest, SOURCE_PAD).setChannelName(3, "Mine now");
        helper.assertValueEqual(manager.channelNames(network).get(3), "Smelter feed",
                "a player the network is not shared with names nothing");
        helper.assertValueEqual(window(helper, owner, FAR_PAD).channelName(3), "", "a pad on no network has no names");
        window(helper, owner, FAR_PAD).setChannelName(3, "Nowhere");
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
     * tab with every set of its cards on: each line it draws lies inside a box of its chrome.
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
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        List<Drawn> windows = realWindow(helper, languages);
        for (Map.Entry<String, Map<String, String>> language : languages.entrySet()) {
            Map<String, String> lang = language.getValue();
            ToIntFunction<Component> width = widthIn(lang);
            Consumer<PadWindowText.Line> fits = line -> {
                measured[0]++;
                Component text = line.fit(width);
                int drawn = width.applyAsInt(text);
                if (drawn > line.room()) {
                    failures.putIfAbsent(line.box().name(), language.getKey() + ": \"" + TextWidth.worstCase(text, lang)
                            + "\" is " + drawn + " pixels and its " + line.box().name() + " has " + line.room());
                }
            };
            staticLines(fits, width);
            windows.stream().filter(drawn -> drawn.language.equals(language.getKey())).forEach(drawn -> drawn.lines.forEach(fits));
        }

        // Where the real window draws: every line inside a box of its chrome.
        for (Drawn drawn : windows) {
            for (PadWindowText.Line line : drawn.lines) {
                if (drawn.chrome.stream().noneMatch(box -> inside(line.box(), box))) {
                    failures.putIfAbsent(drawn.kind + " " + line.box().name(),
                            drawn.kind + ": " + line.box().name() + " " + line.box() + " lies in no box of the window");
                }
            }
        }
        for (int row = 0; row < LogicPadMenu.LABEL_ROWS; row++) {
            helper.assertTrue(inside(LogicPadMenu.labelRowText(row), LogicPadMenu.labelRow(row)), "row " + row + "'s text in its row");
            MachineLayout.Box bin = LogicPadMenu.labelBin(row);
            helper.assertTrue(bin.x() > LogicPadMenu.labelRow(row).x() + LogicPadMenu.labelRow(row).width() - 1 && bin.y() == LogicPadMenu.labelRow(row).y(),
                    "row " + row + "'s bin beside it");
        }
        for (MachineLayout.Box button : List.of(LogicPadMenu.LABEL_PULL_BUTTON, LogicPadMenu.LABEL_PUSH_BUTTON)) {
            helper.assertTrue(inside(LogicPadMenu.buttonText(button), button), button.name() + "'s text on its button");
        }

        if (!failures.isEmpty()) {
            helper.fail(failures.size() + " boxes of the pad window overflow:\n  " + String.join("\n  ", failures.values()));
        }
        helper.assertTrue(measured[0] > 10_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        ActualGenerators.LOGGER.info("[padwindow] {} lines measured in {} languages, every one fits",
                measured[0], MachineWindowText.languages().size());
        helper.succeed();
    }

    /**
     * The network picker's text: a row's name, whose the network is and what is on it stand in boxes
     * that never meet, all of them on the row and before its keys, whatever the names, the counts and
     * the language; a name is drawn whole whenever the row has the room for it; and every other line of
     * the window (the title, every button's word, the owner, the invited) fits the box it is drawn in,
     * which lies in a box of the window. A long name once ran over the count of pads: the screen set the
     * two strings at the two ends of the row with nothing between them, and no test could see a string
     * the screen drew itself; {@code checkPadWindowTextIsFitted} now refuses one there too.
     */
    @GameTest(template = PLATFORM)
    public static void aNetworksNameAndItsCountsNeverMeetInThePicker(GameTestHelper helper) {
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        int[] measured = {0};
        int cut = 0;
        int owned = 0;
        List<MachineLayout.Box> chrome = new ArrayList<>(NetworkPickerMenu.unlinkedChrome());
        for (boolean each : new boolean[] {false, true}) {
            chrome.addAll(NetworkPickerMenu.chrome(each, true, each));
            chrome.addAll(NetworkPickerMenu.chrome(each, false, each));
        }
        // A row with fewer keys than all of them gives its words the room, and an empty list has its words on a row too.
        for (int row = 0; row < NetworkPickerMenu.ROWS; row++) {
            chrome.add(NetworkPickerMenu.row(row));
        }
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            Map<String, String> lang = language.getValue();
            LineCheck check = new LineCheck(language.getKey(), lang, chrome, failures, measured);
            check.fits("the title at an injector", PickerWindowText.title(Component.translatable("gui.actualgenerators.picker.title.injector")));
            for (Direction face : Direction.values()) {
                check.fits("the title at a pad", PickerWindowText.title(Component.translatable("gui.actualgenerators.picker.title.pad",
                        Component.translatable("gui.actualgenerators.facing." + face.getName()))));
            }
            check.fits("Create", PickerWindowText.button(NetworkPickerMenu.CREATE_BUTTON, "gui.actualgenerators.picker.create"));
            check.fits("Leave", PickerWindowText.button(NetworkPickerMenu.LEAVE_BUTTON, "gui.actualgenerators.picker.leave"));
            check.fits("Claim", PickerWindowText.button(NetworkPickerMenu.OWNER_LINE, "gui.actualgenerators.picker.claim"));
            check.fits("Invite", PickerWindowText.button(NetworkPickerMenu.INVITE_BUTTON, "gui.actualgenerators.picker.invite"));
            for (Sharing sharing : Sharing.values()) {
                check.fits("the sharing button", PickerWindowText.button(NetworkPickerMenu.SHARED_BUTTON, sharing.key()));
                check.fits("who else may use it", PickerWindowText.shared(sharing));
            }
            answers().forEach(answer -> check.fits("the answer " + answer, answer.line(NetworkPickerMenu.TITLE)));
            check.fits("the search box", PickerWindowText.search());
            check.fits("nothing found", PickerWindowText.nothingFound());
            check.fits("the invite box", PickerWindowText.inviteName());
            PickerWindowText.empty().forEach(line -> check.fits("no networks, " + line.box().name(), line));
            PickerWindowText.unlinked(true).forEach(line -> check.fits(line.box().name(), line));
            List<String> players = names(InviteMemberPayload.MAX_NAME_LENGTH);
            for (boolean owns : new boolean[] {false, true}) {
                check.fits("the line over the invited", PickerWindowText.members(owns, true));
                check.fits("the line for nobody invited", PickerWindowText.members(owns, false));
                for (String player : players) {
                    check.fits("the owner", PickerWindowText.owner(player));
                    for (int row = 0; row < NetworkPickerMenu.memberRows(owns); row++) {
                        check.fits("an invited player", PickerWindowText.member(row, owns, player));
                    }
                }
            }

            List<String> networkNames = new ArrayList<>(names(LinkNetworkManager.MAX_NAME_LENGTH));
            networkNames.addAll(List.of("Base", "Showroom", "Ore processing", "i".repeat(LinkNetworkManager.MAX_NAME_LENGTH)));
            List<String> owners = new ArrayList<>(players);
            owners.addAll(List.of("", "Alex"));
            ToIntFunction<Component> width = text -> TextWidth.width(TextWidth.worstCase(text, lang));
            for (String name : networkNames) {
                check.fits("the network the block is on", PickerWindowText.current(name));
                for (String owner : owners) {
                    for (int[] counts : ON_A_ROW) {
                        for (boolean mine : new boolean[] {false, true}) {
                            LinkNetworkManager.Summary summary = new LinkNetworkManager.Summary(new UUID(0, 1), name, 0, counts[0], counts[1],
                                    new LinkNetworkManager.Access(owner, Sharing.TEAM, mine));
                            int index = measured[0] % NetworkPickerMenu.ROWS;
                            PickerWindowText.Row row = PickerWindowText.row(index, summary, width);
                            String what = language.getKey() + ": \"" + name + "\" of \"" + owner + "\" with " + counts[0] + " pads and " + counts[1] + " injectors";
                            row.lines().forEach(line -> check.fits("a row's " + line.box().name(), line));
                            meetingsOnARow(index, summary, row, what, failures);
                            boolean whole = row.name().fit(width).getString().equals(name);
                            cut += whole ? 0 : 1;
                            owned += row.owner() == null ? 0 : 1;
                            if (!whole && width.applyAsInt(Component.literal(name)) <= NetworkPickerMenu.rowLine(index, summary, 0).width()) {
                                failures.putIfAbsent("cut", what + ": the name is drawn \"" + row.name().fit(width).getString() + "\" though its row has room for all of it");
                            }
                        }
                    }
                }
            }
        }
        if (!failures.isEmpty()) {
            helper.fail(LineCheck.report("the picker's text", failures));
        }
        helper.assertTrue(measured[0] > 2_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        helper.assertTrue(cut > 0, "no name of the sweep was ever cut, so nothing here tried a name too long for its row");
        helper.assertTrue(owned > 0, "no row of the sweep said whose its network is");
        ActualGenerators.LOGGER.info("[picker] {} lines measured, {} names cut, {} owners said, none meets another", measured[0], cut, owned);
        helper.succeed();
    }

    /** Whether two lines of a row lie on each other or closer than {@link PickerWindowText#GAP}, or one leaves the row or runs under a key. */
    private static void meetingsOnARow(int index, LinkNetworkManager.Summary summary, PickerWindowText.Row row, String what, Map<String, String> failures) {
        List<MachineLayout.Box> pieces = new ArrayList<>(List.of(NetworkPickerMenu.rowColour(index), NetworkPickerMenu.rowView(index)));
        if (NetworkPickerMenu.canRename(summary)) {
            pieces.add(NetworkPickerMenu.rowRename(index));
        }
        if (NetworkPickerMenu.canDelete(summary)) {
            pieces.add(NetworkPickerMenu.rowDelete(index));
        }
        int keys = pieces.size();
        row.lines().forEach(line -> pieces.add(line.box()));
        for (int at = keys; at < pieces.size(); at++) {
            MachineLayout.Box box = pieces.get(at);
            if (!inside(box, NetworkPickerMenu.row(index))) {
                failures.putIfAbsent("row", what + ": " + box + " leaves its row " + NetworkPickerMenu.row(index));
            }
            for (int before = 0; before < at; before++) {
                if (box.overlaps(pieces.get(before))) {
                    failures.putIfAbsent("meet", what + ": " + box + " lies on " + pieces.get(before));
                }
            }
        }
        if (row.owner() != null && row.name().box().x() + row.name().box().width() + PickerWindowText.GAP > row.owner().box().x()) {
            failures.putIfAbsent("gap", what + ": the name's box " + row.name().box() + " and the owner's " + row.owner().box() + " are under "
                    + PickerWindowText.GAP + " clear pixels apart");
        }
    }

    /**
     * What a walker holds a line of a window to. Every failure is kept, the first of each kind,
     * so one run names every line that is wrong.
     */
    static final class LineCheck {
        /** A line the drawer cuts keeps room for a few letters and the cut mark. */
        static final int ROOM_FOR_A_CUT_LINE = 30;

        private final String language;
        private final Map<String, String> lang;
        private final List<MachineLayout.Box> chrome;
        private final Map<String, String> failures;
        private final int[] measured;
        final ToIntFunction<Component> worst;
        final ToIntFunction<Component> written;

        LineCheck(String language, Map<String, String> lang, List<MachineLayout.Box> chrome, Map<String, String> failures,
                  int[] measured) {
            this.language = language;
            this.lang = lang;
            this.chrome = chrome;
            this.failures = failures;
            this.measured = measured;
            this.worst = text -> TextWidth.width(TextWidth.worstCase(text, lang));
            this.written = text -> TextWidth.width(TextWidth.asWritten(text, lang));
        }

        /** The line fits its box with the widest number a window could show in the place of each of its own. */
        void fits(String what, PadWindowText.Line line) {
            measured[0]++;
            Component text = line.fit(worst);
            int drawn = worst.applyAsInt(text);
            if (drawn > line.room()) {
                failures.putIfAbsent(what, language + ", " + what + ": \"" + TextWidth.worstCase(text, lang) + "\" is " + drawn
                        + " pixels and its " + line.box().name() + " has " + line.room());
            }
            where(what, line);
        }

        void fits(PadWindowText.Line line) {
            fits(line.box().name(), line);
        }

        /** The line fits its box as it is written: for figures the walker sweeps itself. */
        void fitsAsWritten(String what, PadWindowText.Line line) {
            fitsAsWritten(what, line, 1);
        }

        /** A window's name, which its drawer writes up to a quarter smaller ({@code Chrome.drawTitle}). */
        void fitsSqueezed(String what, PadWindowText.Line line) {
            fitsAsWritten(what, line, 0.75F);
        }

        private void fitsAsWritten(String what, PadWindowText.Line line, float smallest) {
            measured[0]++;
            Component text = line.fit(written);
            int drawn = (int) Math.ceil(written.applyAsInt(text) * smallest);
            if (drawn > line.room()) {
                failures.putIfAbsent(what, language + ", " + what + ": \"" + TextWidth.asWritten(text, lang) + "\" is " + drawn
                        + " pixels and its " + line.box().name() + " has " + line.room());
            }
            where(what, line);
        }

        /**
         * A line somebody else made as long as they liked (a label, a parser's complaint, a
         * dimension's name): the drawer cuts it, so it is held to where it stands and to room
         * enough for a cut line to say something.
         */
        void placed(String what, PadWindowText.Line line) {
            measured[0]++;
            if (line.room() < ROOM_FOR_A_CUT_LINE) {
                failures.putIfAbsent(what, language + ", " + what + ": its " + line.box().name() + " has " + line.room()
                        + " pixels, under the " + ROOM_FOR_A_CUT_LINE + " a cut line needs");
            }
            where(what, line);
        }

        /** The failures as one message a test report can carry: the first few, and every one in the log as {@code [text]}. */
        static String report(String window, Map<String, String> failures) {
            failures.values().forEach(line -> ActualGenerators.LOGGER.info("[text] {}: {}", window, line));
            List<String> first = failures.values().stream().limit(5).toList();
            return failures.size() + " things wrong with " + window
                    + (failures.size() > first.size() ? ", every one in the log as [text]; the first " + first.size() : "")
                    + ":\n  " + String.join("\n  ", first);
        }

        private void where(String what, PadWindowText.Line line) {
            if (chrome.stream().noneMatch(box -> inside(line.box(), box))) {
                failures.putIfAbsent("where " + what, language + ", " + what + ": " + line.box() + " lies in no box of the window");
            }
        }
    }

    /**
     * Every line the filter's window draws, in every shipped language. A line whose words are
     * ours fits its box whole in every state it has; a line a player or another mod made as
     * long as they liked (the filter's name off an anvil, a tag's id) is cut to its box; what
     * the drawer cuts (a thing's name beside the marks, a parser's complaint) has a box with
     * room to say something; and every line's box lies in a box of the window, so the layout
     * check sees where it stands. The page that names the two ways to pick a tag was one
     * sentence of 313 pixels on a row of 160, and "No entries: anything passes" stood in the 72
     * pixels of a row's label: the screen placed both itself and no test could see them
     * ({@code checkPadWindowTextIsFitted} now refuses a string that screen draws).
     */
    @GameTest(template = PLATFORM)
    public static void everyLineOfTheFilterWindowFits(GameTestHelper helper) {
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        int[] measured = {0};
        List<MachineLayout.Box> chrome = new ArrayList<>();
        List.of(FilterMenu.chrome(), FilterMenu.fullChrome(), FilterMenu.emptyChrome(), FilterMenu.mobChrome(), FilterMenu.entryChrome(FilterContents.Entry.EMPTY))
                .forEach(chrome::addAll);
        List<FilterContents.Entry> entries = FilterTests.oneOfEveryKind();
        entries.forEach(entry -> Stream.of(FilterMenu.entryChrome(entry), FilterMenu.pickingChrome(entry), FilterMenu.dataChrome(entry),
                FilterMenu.termsChrome(entry)).forEach(chrome::addAll));
        // Everything an entry can say at once, and each of it alone.
        List<FilterContents.Entry> said = new ArrayList<>();
        for (FilterContents.Entry entry : entries) {
            FilterTerms full = entry.terms().withAmount(2_147_483_647).withKeep(64).withSlots(SlotList.parse("1-9, 12"))
                    .withDurability(10, 90).withEnchanted(FilterTerms.Enchanted.NO);
            said.add(entry.withTerms(full));
            said.add(entry.withTerms(entry.terms().withAmount(9_999)));
            said.add(entry.withTerms(entry.terms().withEnchanted(FilterTerms.Enchanted.NO)));
            said.add(entry.withTerms(entry.terms().withDurability(10, 100)));
        }
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            LineCheck check = new LineCheck(language.getKey(), language.getValue(), chrome, failures, measured);
            FilterWindowText.fixed().forEach(check::fits);
            answers().forEach(answer -> check.fits(answer.line(FilterMenu.TITLE)));
            for (FilterTermsLayout.Placed placed : entries.stream().flatMap(entry -> FilterTermsLayout.of(entry).stream()).distinct().toList()) {
                check.fits(FilterWindowText.caption(placed));
                if (placed.term().isTyped()) {
                    check.fits(FilterWindowText.hint(placed));
                } else {
                    for (FilterTerms.Enchanted state : FilterTerms.Enchanted.values()) {
                        check.fits(FilterWindowText.enchanted(placed.control(), state));
                    }
                }
            }
            for (FilterContents.Entry entry : said) {
                check.fits("what a row's entry says", FilterWindowText.rowTerms(0, entry));
                FilterWindowText.said(entry).forEach(line -> check.placed("a condition under More", line));
            }
            check.fits(FilterWindowText.dataStatus(Component.translatable("gui.actualgenerators.filter.entry.data.applied"), false));
            for (String name : names(50)) {
                check.fits("the filter's name", FilterWindowText.title(name));
                check.placed("an entry's name", FilterWindowText.entryName(Component.literal(name)));
                check.placed("what the parser said", FilterWindowText.dataStatus(
                        Component.translatable("gui.actualgenerators.filter.entry.data.bad", name), true));
                for (int row = 0; row < FilterMenu.ROWS; row++) {
                    check.placed("a row's label", FilterWindowText.rowLabel(row, Component.literal(name)));
                }
                check.placed("the name on an entry's key", FilterWindowText.key(FilterContents.Entry.ofName(NamePattern.of(name))));
                for (int row = 0; row < FilterMenu.PICK_ROWS; row++) {
                    check.fits("a tag's id", FilterWindowText.tag(row, name));
                    check.fits("a mod's name", FilterWindowText.mod(row, name));
                    check.fits("what a name fits", FilterWindowText.found(row, name));
                }
                for (int row = 0; row < FilterMenu.MOB_ROWS; row++) {
                    check.fits("a mob's name", FilterWindowText.mob(row, name));
                }
            }
            // A tag as the pack writes them is on its row whole.
            for (String tag : List.of("c:ingots/iron", "minecraft:planks", "c:storage_blocks/raw_iron")) {
                PadWindowText.Line line = FilterWindowText.tag(0, tag);
                String drawn = line.fit(check.worst).getString();
                if (!drawn.equals("#" + tag)) {
                    failures.putIfAbsent("an ordinary tag", language.getKey() + ": #" + tag + " is drawn \"" + drawn + "\"");
                }
            }
        }
        if (!failures.isEmpty()) {
            helper.fail(LineCheck.report("the filter window's text", failures));
        }
        helper.assertTrue(measured[0] > 150, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        ActualGenerators.LOGGER.info("[filter text] {} lines measured, each in its box", measured[0]);
        helper.succeed();
    }

    /** Where a network's centre or an injector can be and still be written out: the origin, a base, the far end of a big pack world. */
    private static final int[][] NEAR_SPOTS = {{0, 0, 0}, {-1234, 64, -1234}, {8, -64, 8}, {-99_999, -64, -99_999}, {99_999, 320, 99_999}};
    /** The world border, where only the place of a line is held. */
    private static final int[][] FAR_SPOTS = {{-29_999_984, -64, -29_999_984}, {29_999_984, 320, 29_999_984}};
    /** What an injector holds and can hold. */
    private static final long[][] CHARGES = {{0, 1_000_000}, {1, 1}, {999_999, 2_000_000}, {1_500_000, 2_000_000},
            {123_456_789_012L, 999_999_999_999L}, {Long.MAX_VALUE, Long.MAX_VALUE}};
    /** What can have come in over ten minutes. */
    private static final long[] AMOUNTS = {0, 9, 999, 1_000, 8_888, 9_949, 9_950, 10_000, 99_499, 99_500, 999_499, 999_500, 8_888_888, 888_888_888, 1_288_490_188_800L};
    /** What moves a tick: nothing, a trickle, a hopper's worth, and up to what no network has. */
    static final double[] RATES = {0, 0.004, 0.05, 0.4, 3.2, 9.96, 64, 999.9, 1_000, 12_345.6, 999_999.9, 1_500_000, 2.1e9, 9e15};

    /**
     * Every line the network overview draws, in every shipped language: the head (the name, its
     * counts, whose it is, where the centre is), the kinds' tabs, every rate of every kind, a
     * channel by its colour and by any name, and what an injector holds and pays. The words
     * that say why a pad moves nothing come first on its line and fit there. A line nobody bounds
     * (a pad's label, its place at the world border) is cut by the drawer and held to its place.
     */
    @GameTest(template = PLATFORM)
    public static void everyLineOfTheOverviewFits(GameTestHelper helper) {
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        int[] measured = {0};
        NetworkOverview overview = NetworkOverview.EMPTY;
        helper.assertTrue(overview.home().equals(Level.OVERWORLD), "the empty overview's home is the overworld");
        List<String> networkNames = new ArrayList<>(names(LinkNetworkManager.MAX_NAME_LENGTH));
        networkNames.addAll(List.of("Base", "Showroom", "Ore processing"));
        List<NetworkOverview.Link> everyLink = new ArrayList<>();
        for (int channel = 0; channel < 16; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                everyLink.add(new NetworkOverview.Link(channel, kind, true, true, true));
            }
        }
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            Map<String, String> lang = language.getValue();
            LineCheck head = new LineCheck(language.getKey(), lang, NetworkOverviewMenu.chrome(NetworkOverviewMenu.Tab.LIVE, false), failures, measured);
            head.fits("a pad that did not open", OverviewWindowText.refused());
            NetworkOverviewMenu.KINDS.forEach(kind -> head.fits("the tab " + kind, OverviewWindowText.kind(kind)));
            networkNames.forEach(name -> head.fits("the name", OverviewWindowText.title(name)));
            for (int pads : PICKER_COUNTS) {
                for (int injectors : PICKER_COUNTS) {
                    head.fits("the counts", OverviewWindowText.counts(pads, injectors));
                }
            }
            for (String player : names(InviteMemberPayload.MAX_NAME_LENGTH)) {
                for (Sharing sharing : Sharing.values()) {
                    head.fits("the owner", OverviewWindowText.owner(player, sharing));
                }
            }
            for (int[] at : NEAR_SPOTS) {
                head.fitsAsWritten("the centre", OverviewWindowText.centre(at[0], at[1], at[2]));
            }
            for (int[] at : FAR_SPOTS) {
                head.fitsAsWritten("the centre at the world border", OverviewWindowText.centre(at[0], at[1], at[2]));
            }
            overviewsLiveTab(language.getKey(), lang, networkNames, failures, measured);

            // What stands in an empty list has a whole row for it, and a pad without a channel their room.
            LineCheck pads = new LineCheck(language.getKey(), lang, withFirstRow(NetworkOverviewMenu.Tab.PADS), failures, measured);
            pads.fits("the search box", OverviewWindowText.search());
            pads.fits("no pad", OverviewWindowText.padsNone(false));
            pads.fits("no pad found", OverviewWindowText.padsNone(true));
            LineCheck injectors = new LineCheck(language.getKey(), lang, withFirstRow(NetworkOverviewMenu.Tab.INJECTORS), failures, measured);
            injectors.fits("no injector", OverviewWindowText.injectorsNone());
            GlobalPos here = GlobalPos.of(Level.OVERWORLD, new BlockPos(8, -64, 8));
            for (int row = 0; row < NetworkOverviewMenu.PAD_ROWS; row++) {
                List<NetworkOverview.Pad> troubled = List.of(NetworkOverview.Pad.away(new PadRef(here, Direction.UP)),
                        new NetworkOverview.Pad(here, Direction.UP, true, false, false, false, Blocks.BARREL, List.of(), ""),
                        new NetworkOverview.Pad(here, Direction.UP, true, true, true, false, Blocks.BARREL, List.of(), ""),
                        new NetworkOverview.Pad(here, Direction.UP, true, true, false, false, Blocks.BARREL, List.of(), ""),
                        new NetworkOverview.Pad(here, Direction.UP, true, true, false, true, Blocks.BARREL,
                                List.of(new NetworkOverview.Link(15, TransferKind.CHEMICAL, true, true, true)), ""));
                for (NetworkOverview.Pad pad : troubled) {
                    PadWindowText.Line drawn = OverviewWindowText.padState(row, overview, pad);
                    pads.placed("a pad's second line", drawn);
                    Component trouble = OverviewWindowText.trouble(pad);
                    if (trouble == null) {
                        failures.putIfAbsent("trouble", "a pad that moves nothing does not say why: " + pad);
                    } else {
                        pads.fits("why a pad moves nothing", PadWindowText.line(drawn.box(), drawn.tone(), trouble));
                    }
                }
                for (int[] at : FAR_SPOTS) {
                    GlobalPos far = GlobalPos.of(Level.NETHER, new BlockPos(at[0], at[1], at[2]));
                    for (String label : names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
                        NetworkOverview.Pad pad = new NetworkOverview.Pad(far, Direction.UP, true, true, false, false, Blocks.BARREL, everyLink, label);
                        pads.placed("a pad's name", OverviewWindowText.padName(row, pad));
                        pads.placed("a pad's state and place", OverviewWindowText.padState(row, overview, pad));
                    }
                }
                pads.fits("how many links more", OverviewWindowText.moreLinks(row, NetworkOverviewMenu.links(row, everyLink), everyLink.size()));
            }
            for (int row = 0; row < NetworkOverviewMenu.INJECTOR_ROWS; row++) {
                PadWindowText.Line unloaded = OverviewWindowText.injectorState(row, new NetworkOverview.Injector(here, false, 0, 0, 0));
                injectors.fits("an unloaded injector", unloaded);
                helper.assertTrue(!unloaded.forms().equals(OverviewWindowText.injectorState(row, new NetworkOverview.Injector(here, true, 0, 0, 0)).forms())
                        && unloaded.tone() == PadWindowText.Tone.QUIET, "an injector that is not loaded says so, and not that it is empty: " + unloaded);
                for (long[] charge : CHARGES) {
                    for (double rate : RATES) {
                        injectors.fitsAsWritten("what an injector holds", OverviewWindowText.injectorState(row,
                                new NetworkOverview.Injector(here, true, charge[0], charge[1], (long) (rate * 20))));
                        injectors.fitsAsWritten("what an injector pays", OverviewWindowText.injectorPays(row,
                                new NetworkOverview.Injector(here, true, charge[0], charge[1], (long) (rate * 20))));
                    }
                }
                for (int[] at : NEAR_SPOTS) {
                    injectors.fitsAsWritten("where an injector is", OverviewWindowText.injectorPlace(row, overview, new NetworkOverview.Injector(
                            GlobalPos.of(Level.OVERWORLD, new BlockPos(at[0], at[1], at[2])), true, 0, 0, 0)));
                }
            }
        }
        if (!failures.isEmpty()) {
            helper.fail(LineCheck.report("the overview's text", failures));
        }
        helper.assertTrue(measured[0] > 3_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        ActualGenerators.LOGGER.info("[overview text] {} lines measured", measured[0]);
        helper.succeed();
    }

    private static List<MachineLayout.Box> withFirstRow(NetworkOverviewMenu.Tab tab) {
        List<MachineLayout.Box> chrome = new ArrayList<>(NetworkOverviewMenu.chrome(tab, false));
        chrome.add(NetworkOverviewMenu.row(tab, 0));
        for (int row = 0; tab == NetworkOverviewMenu.Tab.PADS && row < NetworkOverviewMenu.PAD_ROWS; row++) {
            chrome.add(NetworkOverviewMenu.padLine(row, 1, false));
        }
        return chrome;
    }

    /**
     * What a pad does stands on its row as a piece a link, side by side and inside the row; where not all of
     * them fit, the row says how many more there are, beside the last one.
     */
    @GameTest(template = PLATFORM)
    public static void aRowOfTheOverviewShowsWhatItsPadDoes(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (int count = 0; count <= 16; count++) {
            for (int ways = 1; ways < 8; ways++) {
                List<NetworkOverview.Link> links = new ArrayList<>();
                for (int channel = 0; channel < count; channel++) {
                    links.add(new NetworkOverview.Link(channel, TransferKind.ITEM, (ways & 1) != 0, (ways & 2) != 0, (ways & 4) != 0));
                }
                List<MachineLayout.Box> boxes = NetworkOverviewMenu.links(0, links);
                List<MachineLayout.Box> drawn = new ArrayList<>(boxes);
                if (boxes.size() < count) {
                    drawn.add(NetworkOverviewMenu.moreLinks(0, boxes));
                }
                String what = count + " links with " + NetworkOverviewMenu.arrows(new NetworkOverview.Link(0, TransferKind.ITEM, (ways & 1) != 0,
                        (ways & 2) != 0, (ways & 4) != 0)) + ": ";
                if (count > 0 && boxes.isEmpty()) {
                    wrong.add(what + "none of them is shown");
                }
                for (int at = 0; at < drawn.size(); at++) {
                    if (!inside(drawn.get(at), NetworkOverviewMenu.rowLinks(0))) {
                        wrong.add(what + drawn.get(at) + " is outside its row's place for them");
                    }
                    if (at > 0 && drawn.get(at).x() < drawn.get(at - 1).x() + drawn.get(at - 1).width()) {
                        wrong.add(what + drawn.get(at) + " lies over " + drawn.get(at - 1));
                    }
                }
            }
        }
        PadColourTests.none(wrong);
        helper.succeed();
    }

    /** What a window of the pads draws and nobody presses, by its name: words, pictures and bars. */
    private static final java.util.regex.Pattern NOT_PRESSED = java.util.regex.Pattern.compile(".*picture|.*scrollbar|.* bar|.*line.*|.*title|.*caption"
            + "|row \\d+ (label|marks|colour|energy|pays)|(hint|said|fact) \\d+|entry name|data status|network|label|current network"
            + "|subtitle|centre|counts|total|peak|busiest|takes along|copied from|comes back");
    /** How small a thing to press may be, slots and the cells of a grid aside, at every scale of the interface. */
    private static final int LEAST_TARGET = 12;

    /**
     * Everything there is to press in the Filter's window, the overview's, the picker's and the two of a Config Card
     * is at least twelve pixels wide and high. It goes through all the boxes a window says it draws: a smaller one is
     * a word, a picture or a bar by its name, or it is reported, so a new button is held to this without being listed here.
     */
    @GameTest(template = PLATFORM)
    public static void whateverThePadsWindowsHaveToPressIsLargeEnough(GameTestHelper helper) {
        Map<String, List<List<MachineLayout.Box>>> windows = new java.util.LinkedHashMap<>();
        List<List<MachineLayout.Box>> filter = new ArrayList<>(List.of(FilterMenu.chrome(), FilterMenu.emptyChrome(), FilterMenu.fullChrome(),
                FilterMenu.mobChrome()));
        for (FilterContents.Entry entry : FilterTests.oneOfEveryKind()) {
            filter.addAll(List.of(FilterMenu.entryChrome(entry), FilterMenu.pickingChrome(entry), FilterMenu.dataChrome(entry), FilterMenu.termsChrome(entry)));
        }
        windows.put("the Filter", filter);
        List<List<MachineLayout.Box>> overview = new ArrayList<>();
        for (NetworkOverviewMenu.Tab tab : NetworkOverviewMenu.Tab.values()) {
            overview.addAll(List.of(NetworkOverviewMenu.chrome(tab, false), NetworkOverviewMenu.chrome(tab, true)));
        }
        windows.put("the overview", overview);
        List<List<MachineLayout.Box>> picker = new ArrayList<>(List.of(NetworkPickerMenu.unlinkedChrome()));
        for (boolean owns : new boolean[] {false, true}) {
            picker.addAll(List.of(NetworkPickerMenu.chrome(true, owns, true), NetworkPickerMenu.chrome(false, owns, false)));
        }
        windows.put("the picker", picker);
        windows.put("the box of a Config Card", List.of(PadAreaMenu.chrome()));
        windows.put("a Config Card on a machine", List.of(MachineCardMenu.chrome()));

        Set<String> small = new java.util.TreeSet<>();
        windows.forEach((window, lists) -> {
            int pressed = 0;
            for (List<MachineLayout.Box> list : lists) {
                for (MachineLayout.Box box : list) {
                    if (NOT_PRESSED.matcher(box.name()).matches()) {
                        continue;
                    }
                    pressed++;
                    if (Math.min(box.width(), box.height()) < LEAST_TARGET) {
                        small.add(window + ": " + box);
                    }
                }
            }
            helper.assertTrue(pressed > 10, "only " + pressed + " things to press in " + window);
        });
        helper.assertTrue(small.isEmpty(), small.size() + " things to press under " + LEAST_TARGET + " pixels:\n  " + String.join("\n  ", small));
        helper.succeed();
    }

    /** The rates, the chart and the channels, for energy and for what has things to name. */
    private static void overviewsLiveTab(String code, Map<String, String> lang, List<String> names, Map<String, String> failures, int[] measured) {
        for (TransferKind kind : NetworkOverviewMenu.KINDS) {
            boolean energy = kind == TransferKind.ENERGY;
            LineCheck check = new LineCheck(code, lang, NetworkOverviewMenu.chrome(NetworkOverviewMenu.Tab.LIVE, energy), failures, measured);
            check.fits("the empty chart", OverviewWindowText.chartEmpty());
            check.fits("no channel", OverviewWindowText.channelsNone(energy));
            for (double rate : RATES) {
                check.fitsAsWritten("what the channel moves", OverviewWindowText.total(kind, rate));
                check.fitsAsWritten("the chart's top", OverviewWindowText.peak(kind, rate));
            }
            for (int row = 0; row < NetworkOverviewMenu.CHANNEL_ROWS; row++) {
                for (int channel = NetworkLedger.EVERY_CHANNEL; channel < 16; channel++) {
                    check.fits("a channel's colour", OverviewWindowText.channelName(row, energy, channel, ""));
                }
                for (String name : names) {
                    check.fits("a channel's name", OverviewWindowText.channelName(row, energy, 3, name));
                }
                for (double rate : RATES) {
                    check.fitsAsWritten("a channel's rate", OverviewWindowText.channelRate(row, kind, rate));
                }
            }
            if (!energy) {
                for (int cell = 0; cell < NetworkOverviewMenu.CELLS; cell++) {
                    for (long amount : AMOUNTS) {
                        check.fitsAsWritten("how much of a thing", OverviewWindowText.cellAmount(cell, amount));
                    }
                }
                for (int seconds = 0; seconds <= NetworkLedger.KEPT; seconds++) {
                    check.fitsAsWritten("the busiest things", OverviewWindowText.busiest(true, 1, seconds, true));
                    check.fitsAsWritten("nothing moved", OverviewWindowText.busiest(true, 1, seconds, false));
                    check.fits("no injector", OverviewWindowText.busiest(false, 0, seconds, false));
                    check.fits("empty injectors", OverviewWindowText.busiest(false, 2, seconds, false));
                }
            }
        }
    }

    /** Pads and injectors of a network in the picker: an empty one has a key more on its row. */
    private static final int[][] ON_A_ROW = {{0, 0}, {1, 1}, {68, 1}, {9_999, 100_000}, {Integer.MAX_VALUE, Integer.MAX_VALUE}};
    /** What a row of the picker counts: nothing, 1, 68, and past what any world has. */
    private static final int[] PICKER_COUNTS = {0, 1, 68, 9_999, 100_000, Integer.MAX_VALUE};

    /** Every line the builders make, at the extremes of what goes into them. */
    private static void staticLines(Consumer<PadWindowText.Line> fits, ToIntFunction<Component> width) {
        // The label box and its popover.
        fits.accept(PadWindowText.labelEmpty(LogicPadMenu.LABEL_TEXT));
        for (String name : names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
            fits.accept(PadWindowText.label(LogicPadMenu.LABEL_TEXT, name));
            fits.accept(PadWindowText.labelCaption(LogicPadMenu.LABEL_CAPTION, name));
            for (int row = 0; row < LogicPadMenu.LABEL_ROWS; row++) {
                fits.accept(PadWindowText.labelRow(LogicPadMenu.labelRowText(row), name));
            }
        }
        for (int filters : COUNTS) {
            fits.accept(PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, filters, 0));
            fits.accept(PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, 0, filters));
            fits.accept(PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, filters, filters));
        }
        for (int row = 0; row < LogicPadMenu.LABEL_ROWS; row++) {
            fits.accept(PadWindowText.labelNone(LogicPadMenu.labelRowText(row), true));
            fits.accept(PadWindowText.labelNone(LogicPadMenu.labelRowText(row), false));
        }
        fits.accept(PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PULL_BUTTON), "gui.actualgenerators.link.label.pull"));
        fits.accept(PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PUSH_BUTTON), "gui.actualgenerators.link.label.push"));

        // The channels, and what the open one is called.
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            fits.accept(LogicPadMenu.cellLine(channel, false));
            fits.accept(LogicPadMenu.cellLine(channel, true));
        }
        for (String name : names(ChannelSettings.MAX_NAME_LENGTH)) {
            fits.accept(PadWindowText.channelName(LogicPadMenu.NAME_TEXT, name));
        }

        // The tabs' words, with chemicals and without, and the Filter's glass.
        for (boolean chemicals : new boolean[]{false, true}) {
            for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
                for (boolean open : new boolean[]{false, true}) {
                    fits.accept(LogicPadMenu.tabLine(LogicPadMenu.tab(kind, chemicals), kind, open));
                }
            }
        }
        for (TransferKind kind : TransferKind.all()) {
            LogicPadMenu.filterLines(kind, false, 0).forEach(fits);
            for (int entries = 0; entries <= FilterContents.MAX_ENTRIES; entries++) {
                LogicPadMenu.filterLines(kind, true, entries).forEach(fits);
            }
        }

        // The cards of every tab: their words on and off, what they move or why not, and their keys.
        for (TransferKind kind : TransferKind.all()) {
            PadCards cards = PadCards.of(kind);
            LogicPadMenu.aside(kind).forEach(fits);
            for (PadAction action : PadAction.values()) {
                PadCards.Card card = cards.card(action);
                helper(card != null, action.worksWith(kind), action + "'s card on the " + kind + " tab");
                if (card == null) {
                    continue;
                }
                fits.accept(LogicPadMenu.roleLine(card, action, true));
                fits.accept(LogicPadMenu.roleLine(card, action, false));
                LogicPadMenu.sentence(card, action, kind).forEach(fits);
                for (LogicPadMenu.Held held : LogicPadMenu.Held.values()) {
                    fits.accept(PadWindowText.held(card.note(), held));
                }
                // The most a send may carry, every tick, is more than any pad moves.
                for (long moved : kind == TransferKind.REDSTONE ? sweepAll(0, 15) : sweep(0, PadChannel.ceilingFor(kind))) {
                    fits.accept(PadWindowText.moved(card.note(), kind, moved));
                    fits.accept(PadWindowText.moved(card.note(), kind, moved / 200.0F));
                }
                for (RedstoneMode mode : RedstoneMode.values()) {
                    fits.accept(PadWindowText.redstoneWord(cards.redstone(action).text(), mode, false));
                }
                if (cards.redstone(action).captionText() != null) {
                    fits.accept(PadWindowText.keyName(cards.redstone(action).captionText(), true));
                }
                if (cards.spread(action) != null) {
                    for (Distribution spread : Distribution.values()) {
                        fits.accept(PadWindowText.spreadWord(cards.spread(action).text(), spread));
                    }
                    if (cards.spread(action).captionText() != null) {
                        fits.accept(PadWindowText.keyName(cards.spread(action).captionText(), false));
                    }
                }
            }
            for (SignalSource source : SignalSource.values()) {
                if (cards.source(source) != null) {
                    fits.accept(LogicPadMenu.sourceLine(cards.source(source), source, true));
                }
            }
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                PadCards.Stepper number = cards.number(field);
                helper(number != null, LogicPadMenu.fieldApplies(field, kind), "number " + field + " on the " + kind + " tab");
                if (number == null) {
                    continue;
                }
                fits.accept(PadWindowText.caption(number.captionText(), field, kind));
                for (long value : fieldValues(field, kind)) {
                    fits.accept(PadWindowText.value(number.valueText(), field, kind, (int) value, false));
                    fits.accept(PadWindowText.value(number.valueText(), field, kind, (int) value, true));
                }
            }
        }

        // What a press came to stands on the network's key.
        for (WindowAnswer answer : answers()) {
            fits.accept(answer.line(LogicPadMenu.leaveLine().box()));
        }

        // The network line: none, asked whether to leave, then every name by every count, in reach and out of it.
        LogicPadMenu.networkWords(null, width).lines().forEach(fits);
        fits.accept(LogicPadMenu.leaveLine());
        for (String name : names(LinkNetworkManager.MAX_NAME_LENGTH)) {
            for (int pads : COUNTS) {
                for (int injectors : COUNTS) {
                    for (boolean inReach : new boolean[]{true, false}) {
                        LogicPadMenu.networkWords(new PadWindowText.Network(name, pads, injectors, inReach, 0xFFFFFF), width).lines().forEach(fits);
                    }
                }
            }
        }
    }

    private static void helper(boolean is, boolean should, String what) {
        if (is != should) {
            throw new GameTestAssertException(what + (is ? " is there" : " is missing"));
        }
    }

    /** Everything a window can say to a press: every one can stand in every window that says one. */
    static List<WindowAnswer> answers() {
        return Stream.of(WindowAnswer.values()).filter(answer -> answer != WindowAnswer.NONE).toList();
    }

    static ToIntFunction<Component> widthIn(Map<String, String> language) {
        return text -> TextWidth.width(TextWidth.worstCase(text, language));
    }

    /** The pads there was no upgrade for are counted in the label box itself, in the form that fits it, whatever their number. */
    @GameTest(template = PLATFORM)
    public static void theBannerCountsThePadsOfAnotherTierInEveryLanguage(GameTestHelper helper) {
        MachineWindowText.languages().forEach((code, language) -> {
            for (int pads : COUNTS) {
                if (pads > 0) {
                    Component drawn = PadWindowText.bannerInHeader(LogicPadMenu.LABEL_TEXT, 0, pads).fit(widthIn(language));
                    String words = TextWidth.worstCase(drawn, language);
                    helper.assertTrue(words.chars().anyMatch(Character::isDigit),
                            code + ": the banner of " + pads + " pads of another tier says \"" + words + "\" and not how many");
                }
            }
        });
        helper.succeed();
    }

    /** A real window as it stood once: on which tab, in which language, its lines, and what it is made of. */
    private record Drawn(TransferKind kind, String language, List<PadWindowText.Line> lines, List<MachineLayout.Box> chrome) {
    }

    /**
     * A real window on every tab with every set of its cards on, in every language (a line that shares its room with
     * another is laid by how wide that one is), on a network whose name, channel names and counts are as wide as they get.
     */
    private static List<Drawn> realWindow(GameTestHelper helper, Map<String, Map<String, String>> languages) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "fit_owner");
        UUID network = manager.create("@".repeat(LinkNetworkManager.MAX_NAME_LENGTH), helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            menu.setChannelName(channel, "@".repeat(ChannelSettings.MAX_NAME_LENGTH));
        }
        List<Drawn> windows = new ArrayList<>();
        for (TransferKind kind : TransferKind.all()) {
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            // One switch a round: In, Out, In, Push, In, Out, In, and with none on before that.
            for (int press = 0; press < 8; press++) {
                if (press > 0) {
                    menu.clickMenuButton(owner, LogicPadMenu.rolePress(PadAction.byOrdinal(Integer.numberOfTrailingZeros(press))));
                }
                languages.forEach((name, language) -> windows.add(new Drawn(menu.activeKind(), name, menu.textLines(widthIn(language)), menu.chrome())));
            }
        }
        return windows;
    }

    /** The names to try at a length: none, one letter, the widest ASCII glyph and a full-width one, each at the most kept. */
    static List<String> names(int length) {
        return List.of("", "A", "@".repeat(length), "電".repeat(length), "Ab ".repeat(length / 3 + 1).substring(0, length));
    }

    /** What a field can hold for a kind: every priority and every delay, and the sweep of keep and amount. */
    private static List<Long> fieldValues(int field, TransferKind kind) {
        return switch (field) {
            case LogicPadMenu.FIELD_PRIORITY -> sweepAll(PadChannel.MIN_PRIORITY, PadChannel.MAX_PRIORITY);
            case LogicPadMenu.FIELD_DELAY -> sweepAll(1, PadChannel.MAX_DELAY_TICKS);
            case LogicPadMenu.FIELD_KEEP_IN, LogicPadMenu.FIELD_KEEP_OUT -> sweep(0, PadChannel.MAX_KEEP);
            default -> sweep(PadChannel.unitFor(kind), PadChannel.ceilingFor(kind));
        };
    }

    /**
     * What a field shows can be typed back into it: "12k" is the 12,000 it says and "2M B" two million buckets, not the two
     * millibuckets "2MB" was read as. And its tooltip says the number to the last item.
     */
    @GameTest(template = PLATFORM)
    public static void whatAFieldShowsCanBeTypedBack(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String language : MachineWindowText.languages().keySet()) {
            NumberTests.readIn(language, () -> wrong.addAll(misread(language)));
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " numbers mean something else typed back: " + wrong.stream().limit(6).toList());
        helper.succeed();
    }

    private static List<String> misread(String language) {
        List<String> wrong = new ArrayList<>();
        for (TransferKind kind : TransferKind.values()) {
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                if (!LogicPadMenu.fieldApplies(field, kind)) {
                    continue;
                }
                for (long value : fieldValues(field, kind)) {
                    if (value == 0) {
                        // "Off" is a word and no number.
                        continue;
                    }
                    String shown = PadWindowText.valueText(field, kind, (int) value).getString();
                    OptionalLong typed = LogicPadMenu.typed(field, kind, shown);
                    if (typed.isEmpty() || !PadWindowText.valueText(field, kind, (int) typed.getAsLong()).getString().equals(shown)) {
                        wrong.add(language + ", " + kind + ": " + value + " is shown as " + shown + " and read back as " + typed);
                    }
                    String whole = PadWindowText.wholeValueText(field, kind, (int) value).getString();
                    OptionalLong read = LogicPadMenu.typed(field, kind, whole);
                    if (value >= 10_000 && (read.isEmpty() || read.getAsLong() != value)) {
                        wrong.add(language + ", " + kind + ": the tooltip of " + value + " says " + whole);
                    }
                }
            }
        }
        return wrong;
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

    static boolean inside(MachineLayout.Box inner, MachineLayout.Box outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    // ------------------------------------------------------------------ upgrades by hand

    /**
     * Reach is the network's: range upgrades and the Unbound Link Card go in by a crouch-use on its
     * Energy Injector. Range upgrades fill the slot up to what an injector counts, which is the whole
     * dimension for every pad of the network, and a full slot takes no more; the card goes into one
     * injector of a network and is refused by the next; a crouch-use on a pad puts neither in; a
     * player the network is not shared with fits nothing.
     */
    @GameTest(template = PLATFORM)
    public static void rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "reach_owner_by_hand");
        ServerPlayer guest = testPlayer(helper, "reach_guest_by_hand");
        UUID network = manager.create("Reach by hand", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        BlockPos firstAt = new BlockPos(2, 2, 4);
        BlockPos secondAt = new BlockPos(4, 2, 4);
        EnergyInjectorBlockEntity first = injectorOn(helper, firstAt, network);
        EnergyInjectorBlockEntity second = injectorOn(helper, secondAt, network);
        owner.containerMenu = owner.inventoryMenu;

        int max = LinkReach.maxUpgrades();
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINK_RANGE_UPGRADE.toStack(max + 1));
        rightClick(helper, owner, SOURCE_PAD, true);
        helper.assertValueEqual(face(helper, SOURCE_PAD).reach().upgrades(), 0, "a crouch-use on a pad puts no range upgrade in");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), max + 1, "and the stack stays in hand");
        rightClick(helper, owner, firstAt, true);
        helper.assertValueEqual(first.linkUpgrades().getStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE).getCount(), max,
                "a crouch-use on the injector fills its range slot");
        helper.assertTrue(face(helper, SOURCE_PAD).reach().wholeDimension() && face(helper, NEAR_PAD).reach().wholeDimension(),
                "and every pad of the network reaches the whole dimension");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "out of the stack in hand");
        rightClick(helper, owner, firstAt, true);
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "a full slot takes no more");

        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.UNBOUND_LINK_CARD.toStack(2));
        rightClick(helper, owner, firstAt, true);
        helper.assertTrue(face(helper, NEAR_PAD).reach().unbound(), "the card goes into the injector and the network is unbound");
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
            throw new GameTestAssertException("no energy injector at " + pos);
        }
        manager(helper).joinInjector(injector, network);
        return injector;
    }

    /**
     * An ingredient dragged out of JEI onto the pad window's filter slot goes on the Filter in that
     * slot: JEI's drop sends {@code SetFilterPayload}, whose handler calls
     * {@link LogicPadMenu#addToOpenFilter}, so the test calls that. Once a list, a pad wearing the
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
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        window(helper, owner, SOURCE_PAD).setLabel("sorted", true);
        window(helper, owner, NEAR_PAD).setLabel("sorted", false);
        int slot = PadFace.filterSlot(ITEMS, TransferKind.ITEM);

        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + ITEMS);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(face(helper, SOURCE_PAD).filterHandler().getStackInSlot(slot).isEmpty(),
                "an empty slot has no filter to add to");
        owner.getInventory().add(ModItems.FILTER.toStack());
        menu.setCarried(ModItems.FILTER.toStack());
        menu.clicked(menu.openFilterSlot().index, 0, net.minecraft.world.inventory.ClickType.PICKUP, owner);
        helper.assertTrue(face(helper, SOURCE_PAD).filterHandler().getStackInSlot(slot).is(ModItems.FILTER.get()),
                "the rig: a click puts the filter into the open slot");

        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)));
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)));
        List<FilterContents.Entry> wanted = List.of(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)),
                FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)));
        helper.assertValueEqual(FilterItem.contents(face(helper, SOURCE_PAD).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "each drop goes on the filter once, in order");
        helper.assertValueEqual(FilterItem.contents(face(helper, NEAR_PAD).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "and the pad wearing the label follows");

        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ENERGY.ordinal());
        helper.assertTrue(menu.openFilterSlot() == null, "the energy tab has no filter slot");
        menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)));

        // The pad remembers the view it was left on and opens on it; a guest's own clicks are refused.
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        LogicPadMenu theirs = window(helper, guest, SOURCE_PAD);
        helper.assertTrue(theirs.openFilterSlot() != null && theirs.openFilterSlot().getItem().is(ModItems.FILTER.get()),
                "the rig: the guest's window opens on the filter");
        theirs.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)));
        helper.assertValueEqual(FilterItem.contents(face(helper, SOURCE_PAD).filterHandler().getStackInSlot(slot))
                .entries(), wanted, "nothing from the energy tab, and nothing from a player the network is not shared with");
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * The pad window's Guide tab (there only in a game with GuideME) opens a page of the guide:
     * the page it names is a file of the guide's folder, and the tab's place is kept on every
     * page of the window whether GuideME is there or not, so nothing else is ever laid on it.
     * The click itself is the screen's and no gametest loads it.
     *
     * <p>Seen red on 2026-12-17 with the page named {@code logic-ports.md}, the pads' old name:
     * "the pad window's Guide tab opens logic-ports.md, which is no page of the guide".
     */
    @GameTest(template = PLATFORM)
    public static void theGuideTabOpensAPageTheGuideHas(GameTestHelper helper) {
        java.nio.file.Path page = net.neoforged.fml.ModList.get()
                .getModFileById(dev.symo.actualgenerators.ActualGenerators.MODID).getFile()
                .findResource("assets", "actualgenerators", "guides", "actualgenerators", "guide", LogicPadMenu.GUIDE_PAGE);
        if (!java.nio.file.Files.isRegularFile(page)) {
            throw new GameTestAssertException("the pad window's Guide tab opens " + LogicPadMenu.GUIDE_PAGE
                    + ", which is no page of the guide");
        }
        for (TransferKind kind : TransferKind.values()) {
            if (!LogicPadMenu.chrome(kind, true, action -> false).contains(LogicPadMenu.GUIDE_TAB)) {
                throw new GameTestAssertException("the Guide tab has no place kept on the " + kind + " page of the pad window");
            }
        }
        helper.succeed();
    }

    /**
     * The row of channels and the tabs say what the pad DOES there, and follow every switch of it: the line under a
     * channel's number is as bright as its colour only while the pad does something on it, the number is only while
     * the channel carries something, and a tab has its green line only while the channel carries the kind. Every step
     * is a press of the window's own button, on a linked pad and on one that is on no network: Out and In on, each
     * off again (the last one takes the green line away, which has no switch of its own), then the pause, which is
     * said in the heads and changes nothing here.
     */
    @GameTest(template = PLATFORM)
    public static void theChannelsAndTabsShowWhatThePadDoesAfterEveryPress(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "arrow_owner");
        UUID network = manager.create("Arrows", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);

        List<String> wrong = new ArrayList<>();
        for (BlockPos pad : List.of(SOURCE_PAD, FAR_PAD)) {
            String where = pad.equals(SOURCE_PAD) ? "linked" : "on no network";
            LogicPadMenu menu = window(helper, owner, pad);
            shows(wrong, where + ", a fresh pad", menu, owner, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
            shows(wrong, where + ", Out pressed", menu, owner, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
            shows(wrong, where + ", Out and In pressed", menu, owner, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
            shows(wrong, where + ", Out off again, In still on", menu, owner, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
            shows(wrong, where + ", the last card off", menu, owner, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PUSH);
            shows(wrong, where + ", Push on", menu, owner, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
            shows(wrong, where + ", paused", menu, owner, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PUSH);
            shows(wrong, where + ", Push off", menu, owner, false, false);
        }
        owner.containerMenu = owner.inventoryMenu;
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the channels and tabs of the pad window: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /**
     * A channel's cell and a kind's tab mark exactly the ways this pad works there, and the cell's tooltip says them
     * in words, so the window shows on which channels the pad does anything. Another pad's cards are the network's
     * and mark nothing here. Mutations: {@code worksOn} takes every kind for the one asked, {@code doneOn} leaves
     * Push out.
     */
    @GameTest(template = PLATFORM)
    public static void aCellAndATabMarkWhatThisPadDoes(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "marks_owner");
        UUID network = manager.create("Marks", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        LogicPadMenu other = window(helper, owner, NEAR_PAD);
        other.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + 5);
        other.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);

        record Card(int channel, TransferKind kind, PadAction way, int press) {
        }
        List<Card> on = List.of(new Card(2, TransferKind.ITEM, PadAction.IN, LogicPadMenu.BUTTON_INSERT),
                new Card(2, TransferKind.FLUID, PadAction.PUSH, LogicPadMenu.BUTTON_PUSH),
                new Card(7, TransferKind.ENERGY, PadAction.OUT, LogicPadMenu.BUTTON_EXTRACT),
                new Card(7, TransferKind.ENERGY, PadAction.IN, LogicPadMenu.BUTTON_INSERT));
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        for (Card card : on) {
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + card.channel());
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + card.kind().ordinal());
            menu.clickMenuButton(owner, card.press());
        }
        List<String> wrong = new ArrayList<>();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            int at = channel;
            for (PadAction way : LogicPadMenu.ways()) {
                boolean cell = on.stream().anyMatch(card -> card.channel() == at && card.way() == way);
                if (menu.worksOn(channel, null, way) != cell) {
                    wrong.add("the cell of channel " + channel + " marks " + way + " " + !cell);
                }
                for (TransferKind kind : TransferKind.listed()) {
                    boolean tab = on.stream().anyMatch(card -> card.channel() == at && card.way() == way && card.kind() == kind);
                    if (menu.worksOn(channel, kind, way) != tab) {
                        wrong.add("channel " + channel + ", the tab " + kind + " marks " + way + " " + !tab);
                    }
                }
            }
            MachineLayout.Box cell = LogicPadMenu.channelCell(channel);
            MachineLayout.Box number = LogicPadMenu.cellLine(channel, true).box();
            MachineLayout.Box before = null;
            for (PadAction way : LogicPadMenu.ways()) {
                MachineLayout.Box mark = LogicPadMenu.cellMark(channel, way);
                if (!inside(mark, cell) || mark.y() < number.y() + number.height() || before != null && mark.x() <= before.x() + before.width()) {
                    wrong.add("the mark " + mark + " of channel " + channel + " does not stand clear in its cell");
                }
                before = mark;
            }
        }
        Map<String, String> english = MachineWindowText.languages().get("en_us");
        for (var said : Map.of(2, "This pad: Items In \u00b7 Fluids Push", 7, "This pad: Energy In, Out", 5, "This pad: Not on it").entrySet()) {
            String told = TextWidth.asWritten(PadWindowText.doneOn(menu.face(), said.getKey()), english);
            if (!told.equals(said.getValue())) {
                wrong.add("channel " + said.getKey() + " says \"" + told + "\" and not \"" + said.getValue() + "\"");
            }
        }
        String carried = TextWidth.asWritten(PadWindowText.carriedOn(menu.channelKinds(5)), english);
        if (!carried.equals("On the network: Items")) {
            wrong.add("channel 5, where the other pad sends, says \"" + carried + "\"");
        }
        owner.containerMenu = owner.inventoryMenu;
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the marks: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /** Whether the first channel's line and its number say so with another channel open, whose number is lit for being that, and the open tab with the first. */
    private static void shows(List<String> wrong, String where, LogicPadMenu menu, ServerPlayer player, boolean works, boolean carries) {
        for (int open : new int[] {2, 0}) {
            menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + open);
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                boolean lit = channel == open || channel == 0 && carries;
                if (menu.worksOn(channel) != (channel == 0 && works)) {
                    wrong.add(where + ", channel " + open + " open: channel " + channel + " is filled as if the pad worked on it: " + menu.worksOn(channel));
                }
                if (menu.cellLine(channel) != LogicPadMenu.cellLine(channel, lit)) {
                    wrong.add(where + ", channel " + open + " open: the number of channel " + channel + " is lit " + !lit);
                }
            }
        }
        if (menu.channelCarries(menu.activeChannel(), menu.activeKind()) != carries) {
            wrong.add(where + ": the open tab says its kind is carried " + menu.channelCarries(menu.activeChannel(), menu.activeKind()));
        }
    }

    /** A pad window on the north pad at {@code pos}, as {@code player} opens it. */
    static LogicPadMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        if (!(helper.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + pos);
        }
        LogicPadMenu menu = new LogicPadMenu(1, player.getInventory(), padBlock, Direction.NORTH);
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
