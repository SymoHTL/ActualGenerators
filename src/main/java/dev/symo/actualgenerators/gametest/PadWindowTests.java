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
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.NetworkTraffic;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.OverviewWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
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
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.LOT;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.carry;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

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
        carry(helper, ITEMS, TransferKind.ITEM);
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
        manager.setChannelKind(network, ITEMS, TransferKind.REDSTONE, true);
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
        carry(helper, ITEMS, TransferKind.ITEM);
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
            List<MachineLayout.Box> chrome = LogicPadMenu.chrome(tab.getKey());
            for (PadWindowText.Line line : tab.getValue()) {
                if (chrome.stream().noneMatch(box -> inside(line.box(), box))) {
                    failures.putIfAbsent(tab.getKey() + " " + line.box().name(),
                            tab.getKey() + ": " + line.box().name() + " " + line.box() + " lies in no box of the window");
                }
            }
        }
        for (TransferKind kind : TransferKind.all()) {
            helper.assertTrue(inside(LogicPadMenu.carryBox(kind), LogicPadMenu.tabButton(kind)),
                    kind + "'s carry box lies inside its tab");
        }
        for (int row = 0; row < LABEL_ROWS; row++) {
            helper.assertTrue(inside(LogicPadMenu.labelRowText(row), LogicPadMenu.labelRow(row)), "row " + row + "'s text in its row");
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
     * The network picker's text: a row's name and its counts stand in two boxes with clear
     * pixels between them, both inside the row, whatever the name, the counts and the language;
     * a name is drawn whole whenever it fits beside the counts as bare numbers; and every other
     * line of the window (the title, every button's word, the owner, the invited) fits the box
     * it is drawn in, which lies in a box of the window. Symo, 2026-12-17: "in the network
     * screen the names overlap with the amount of pads" (the screen set the two strings at the
     * two ends of the row with nothing between them, and no test could see a string the
     * screen drew itself; {@code checkPadWindowTextIsFitted} now refuses one there too).
     */
    @GameTest(template = PLATFORM)
    public static void aNetworksNameAndItsCountsNeverMeetInThePicker(GameTestHelper helper) {
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        int[] measured = {0};
        int[] cut = {0};
        List<MachineLayout.Box> chrome = new ArrayList<>(NetworkPickerMenu.chrome(true));
        // A row with nothing to forget is as long as its cross would let it be.
        for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
            chrome.add(NetworkPickerMenu.row(index, false));
        }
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
                if (chrome.stream().noneMatch(box -> inside(line.box(), box))) {
                    failures.putIfAbsent("where " + line.box().name(), line.box().name() + " " + line.box() + " lies in no box of the picker");
                }
            };
            fits.accept(PickerWindowText.title(Component.translatable("gui.actualgenerators.picker.title.injector")));
            for (Direction face : Direction.values()) {
                fits.accept(PickerWindowText.title(Component.translatable("gui.actualgenerators.picker.title.pad",
                        Component.translatable("gui.actualgenerators.facing." + face.getName()))));
            }
            fits.accept(PickerWindowText.button(NetworkPickerMenu.CREATE_BUTTON, "gui.actualgenerators.picker.create"));
            fits.accept(PickerWindowText.button(NetworkPickerMenu.LEAVE_BUTTON, "gui.actualgenerators.picker.leave"));
            fits.accept(PickerWindowText.button(NetworkPickerMenu.OWNER_LINE, "gui.actualgenerators.picker.claim"));
            fits.accept(PickerWindowText.button(NetworkPickerMenu.INVITE_BUTTON, "gui.actualgenerators.picker.invite"));
            for (Sharing sharing : Sharing.values()) {
                fits.accept(PickerWindowText.button(NetworkPickerMenu.SHARED_BUTTON, sharing.key()));
                fits.accept(PickerWindowText.word(NetworkPickerMenu.SHARED_BUTTON, sharing.key()));
            }
            fits.accept(PickerWindowText.search());
            fits.accept(PickerWindowText.nothingFound());
            fits.accept(PickerWindowText.inviteName());
            PickerWindowText.empty().forEach(fits);
            fits.accept(PickerWindowText.membersNone());
            for (String player : names(InviteMemberPayload.MAX_NAME_LENGTH)) {
                fits.accept(PickerWindowText.owner(player));
                for (int row = 0; row < NetworkPickerMenu.MEMBER_ROWS; row++) {
                    fits.accept(PickerWindowText.member(row, player));
                }
            }

            List<String> networkNames = new ArrayList<>(names(LinkNetworkManager.MAX_NAME_LENGTH));
            networkNames.addAll(List.of("Base", "Showroom", "Ore processing", "i".repeat(LinkNetworkManager.MAX_NAME_LENGTH)));
            for (int each = 0; each < 2 * NetworkPickerMenu.ROWS; each++) {
                int index = each / 2;
                boolean crossed = each % 2 == 1;
                MachineLayout.Box row = NetworkPickerMenu.row(index, crossed);
                for (String name : networkNames) {
                    for (int pads : PICKER_COUNTS) {
                        for (int injectors : PICKER_COUNTS) {
                            PickerWindowText.Row text = PickerWindowText.row(index, crossed, name, pads, injectors, width);
                            fits.accept(text.name());
                            fits.accept(text.count());
                            String what = language.getKey() + ": \"" + name + "\" with " + pads + " pads and " + injectors + " injectors";
                            MachineLayout.Box nameBox = text.name().box();
                            MachineLayout.Box countBox = text.count().box();
                            if (nameBox.x() + nameBox.width() + PickerWindowText.GAP > countBox.x()) {
                                failures.putIfAbsent("meet", what + ": the name's box ends at " + (nameBox.x() + nameBox.width())
                                        + " and the counts start at " + countBox.x() + ", under " + PickerWindowText.GAP + " clear pixels apart");
                            }
                            if (!inside(nameBox, row) || !inside(countBox, row)) {
                                failures.putIfAbsent("row", what + ": " + nameBox + " or " + countBox + " leaves its row " + row);
                            }
                            // The name comes first: it is cut only when it would not fit beside two bare numbers.
                            Component bare = Component.literal(PadWindowText.compact(pads) + " \u00b7 " + PadWindowText.compact(injectors));
                            int room = row.width() - (nameBox.x() - row.x()) - (row.x() + row.width() - countBox.x() - countBox.width());
                            boolean fitsBesideBare = width.applyAsInt(Component.literal(name)) + PickerWindowText.GAP
                                    + width.applyAsInt(bare) <= room;
                            boolean whole = text.name().fit(width).getString().equals(name);
                            if (!whole) {
                                cut[0]++;
                            }
                            if (fitsBesideBare && !whole) {
                                failures.putIfAbsent("cut", what + ": the name is drawn \"" + text.name().fit(width).getString()
                                        + "\" though it fits whole beside \"" + bare.getString() + "\"");
                            }
                        }
                    }
                }
            }
        }
        if (!failures.isEmpty()) {
            helper.fail(failures.size() + " things wrong with the picker's text:\n  " + String.join("\n  ", failures.values()));
        }
        helper.assertTrue(measured[0] > 2_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
        helper.assertTrue(cut[0] > 0, "no name of the sweep was ever cut, so nothing here tried a name too long for its row");
        ActualGenerators.LOGGER.info("[picker] {} lines measured, {} names cut, none meets its counts", measured[0], cut[0]);
        helper.succeed();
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
            measured[0]++;
            Component text = line.fit(written);
            int drawn = written.applyAsInt(text);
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
        for (List<MachineLayout.Box> page : List.of(FilterMenu.chrome(), FilterMenu.addingChrome(), FilterMenu.fullChrome(),
                FilterMenu.emptyChrome(), FilterMenu.itemEntryChrome(), FilterMenu.listEntryChrome())) {
            chrome.addAll(page);
        }
        List<FilterContents.Entry> entries = FilterTests.oneOfEveryKind();
        entries.forEach(entry -> chrome.addAll(FilterTermsLayout.chrome(entry)));
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            LineCheck check = new LineCheck(language.getKey(), language.getValue(), chrome, failures, measured);
            FilterWindowText.fixed().forEach(check::fits);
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
            check.fits(FilterWindowText.inventory(Component.literal("Inventory")));
            check.fits(FilterWindowText.dataStatus(Component.translatable("gui.actualgenerators.filter.entry.data.applied"), false));
            for (String name : names(50)) {
                check.fits("the filter's name", FilterWindowText.title(name));
                check.placed("an entry's name", FilterWindowText.entryName(Component.literal(name)));
                check.placed("what the parser said", FilterWindowText.dataStatus(
                        Component.translatable("gui.actualgenerators.filter.entry.data.bad", name), true));
                for (int row = 0; row < FilterMenu.ROWS; row++) {
                    check.placed("a row's label", FilterWindowText.rowLabel(row, Component.literal(name)));
                }
                for (int row = 0; row < FilterMenu.ENTRY_ROWS; row++) {
                    check.fits("a tag's id", FilterWindowText.tag(row, name));
                    check.fits("a mod's name", FilterWindowText.mod(row, name));
                    check.fits("what a name fits", FilterWindowText.found(row, name));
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
    /** What moves a tick: nothing, a trickle, a hopper's worth, and up to what no network has. */
    private static final double[] RATES = {0, 0.004, 0.05, 0.4, 3.2, 9.96, 64, 999.9, 1_000, 12_345.6, 999_999.9, 1_500_000, 2.1e9, 9e15};

    /**
     * Every line the network overview draws, in every shipped language: the head (the name and
     * its counts, whose it is, where the centre is), the three tabs, every rate of every kind, a
     * channel by its colour and by any name, and what an injector holds and pays. The words
     * that say why a pad moves nothing come first on its line and fit there. A row nobody bounds
     * (a pad's label, its place at the world border, a mark for every link) is cut by the drawer
     * and held to its place.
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
            head.fits(OverviewWindowText.back());
            head.fits("a pad that did not open", OverviewWindowText.refused());
            for (NetworkOverviewMenu.Tab tab : NetworkOverviewMenu.Tab.values()) {
                head.fits("the tab " + tab, OverviewWindowText.tab(tab));
            }
            for (String name : networkNames) {
                for (int pads : PICKER_COUNTS) {
                    for (int injectors : PICKER_COUNTS) {
                        head.fits("the name and its counts", OverviewWindowText.title(name, pads, injectors));
                    }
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

            LineCheck pads = new LineCheck(language.getKey(), lang, NetworkOverviewMenu.chrome(NetworkOverviewMenu.Tab.PADS, false), failures, measured);
            pads.fits("the search box", OverviewWindowText.search());
            pads.fits("no pad", OverviewWindowText.padsNone(false));
            pads.fits("no pad found", OverviewWindowText.padsNone(true));
            LineCheck injectors = new LineCheck(language.getKey(), lang, NetworkOverviewMenu.chrome(NetworkOverviewMenu.Tab.INJECTORS, false), failures, measured);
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
                        pads.placed("a pad's place and marks", OverviewWindowText.padState(row, overview, pad));
                    }
                }
            }
            for (int row = 0; row < NetworkOverviewMenu.INJECTOR_ROWS; row++) {
                injectors.fits("an unloaded injector", OverviewWindowText.injectorState(row, new NetworkOverview.Injector(here, false, 0, 0, 0)));
                for (long[] charge : CHARGES) {
                    for (double rate : RATES) {
                        injectors.fitsAsWritten("what an injector holds and pays", OverviewWindowText.injectorState(row,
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

    /** The rates, the chart and the channels, for energy and for what has things to name. */
    private static void overviewsLiveTab(String code, Map<String, String> lang, List<String> names, Map<String, String> failures, int[] measured) {
        for (TransferKind kind : NetworkOverviewMenu.KINDS) {
            boolean energy = kind == TransferKind.ENERGY;
            LineCheck check = new LineCheck(code, lang, NetworkOverviewMenu.chrome(NetworkOverviewMenu.Tab.LIVE, energy), failures, measured);
            check.fits("the empty chart", OverviewWindowText.chartEmpty());
            check.fits("no channel", OverviewWindowText.channelsNone());
            for (double rate : RATES) {
                check.fitsAsWritten("what the channel moves", OverviewWindowText.total(kind, rate));
                check.fitsAsWritten("the chart's top", OverviewWindowText.peak(kind, rate));
            }
            for (int row = 0; row < (energy ? NetworkOverviewMenu.ENERGY_CHANNEL_ROWS : NetworkOverviewMenu.CHANNEL_ROWS); row++) {
                for (int channel = NetworkTraffic.EVERY_CHANNEL; channel < 16; channel++) {
                    check.fits("a channel's colour", OverviewWindowText.channelName(row, channel, ""));
                }
                for (String name : names) {
                    check.fits("a channel's name", OverviewWindowText.channelName(row, 3, name));
                }
                for (double rate : RATES) {
                    check.fitsAsWritten("a channel's rate", OverviewWindowText.channelRate(row, kind, rate));
                }
            }
            if (!energy) {
                for (int seconds = 0; seconds <= NetworkTraffic.KEPT; seconds++) {
                    check.fitsAsWritten("the busiest things", OverviewWindowText.busiest(true, 1, seconds, true));
                    check.fitsAsWritten("nothing moved", OverviewWindowText.busiest(true, 1, seconds, false));
                    check.fits("no injector", OverviewWindowText.busiest(false, 0, seconds, false));
                    check.fits("empty injectors", OverviewWindowText.busiest(false, 2, seconds, false));
                }
            }
        }
    }

    /** What a row of the picker counts: his screenshot's 1 and 68, and past what any world has. */
    private static final int[] PICKER_COUNTS = {0, 1, 68, 9_999, 100_000, Integer.MAX_VALUE};

    /** Every line the builders make, at the extremes of what goes into them. */
    private static void staticLines(Consumer<PadWindowText.Line> fits) {
        // The label box and its popover.
        fits.accept(PadWindowText.labelEmpty(LogicPadMenu.LABEL_TEXT));
        for (String name : names(LinkNetworkManager.MAX_LABEL_LENGTH)) {
            fits.accept(PadWindowText.label(LogicPadMenu.LABEL_TEXT, name));
            fits.accept(PadWindowText.labelCaption(LogicPadMenu.LABEL_CAPTION, name));
            for (int row = 0; row < LABEL_ROWS; row++) {
                fits.accept(PadWindowText.labelRow(LogicPadMenu.labelRowText(row), name));
            }
        }
        for (int filters : COUNTS) {
            fits.accept(PadWindowText.banner(LogicPadMenu.LABEL_TEXT, filters));
        }
        for (int row = 0; row < LABEL_ROWS; row++) {
            fits.accept(PadWindowText.labelNone(LogicPadMenu.labelRowText(row), true));
            fits.accept(PadWindowText.labelNone(LogicPadMenu.labelRowText(row), false));
        }
        fits.accept(PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PULL_BUTTON), "gui.actualgenerators.link.label.pull"));
        fits.accept(PadWindowText.popover(LogicPadMenu.buttonText(LogicPadMenu.LABEL_PUSH_BUTTON), "gui.actualgenerators.link.label.push"));

        // The band, under every colour, unnamed and named.
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            fits.accept(PadWindowText.band(LogicPadMenu.BAND_TEXT, channel, ""));
            for (String name : names(ChannelSettings.MAX_NAME_LENGTH)) {
                fits.accept(PadWindowText.band(LogicPadMenu.BAND_TEXT, channel, name));
            }
        }

        // The roles and the strips' segments, picked or not.
        for (int button : new int[]{LogicPadMenu.BUTTON_INSERT, LogicPadMenu.BUTTON_EXTRACT, LogicPadMenu.BUTTON_PUSH}) {
            fits.accept(LogicPadMenu.roleLine(button));
        }
        for (boolean picked : new boolean[]{false, true}) {
            for (SignalSource source : SignalSource.values()) {
                fits.accept(PadWindowText.segment(LogicPadMenu.segmentText(LogicPadMenu.sourceSegment(source)),
                        source.shortLabel(), picked));
            }
            for (Distribution spread : Distribution.values()) {
                fits.accept(PadWindowText.segment(LogicPadMenu.SPREAD_TEXT, spread.shortLabel(), picked));
            }
        }

        // The four numbers, captions and values, on every tab.
        for (TransferKind kind : TransferKind.all()) {
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                fits.accept(PadWindowText.caption(LogicPadMenu.fieldCaption(field), field, kind));
                for (long value : fieldValues(field, kind)) {
                    fits.accept(PadWindowText.value(LogicPadMenu.fieldValueText(field), field, kind, (int) value, false));
                    fits.accept(PadWindowText.value(LogicPadMenu.fieldValueText(field), field, kind, (int) value, true));
                }
            }
        }

        // The rate line: every state it can be in on every tab, then every flow amount by delay.
        for (TransferKind kind : TransferKind.all()) {
            for (int bits = 0; bits < 64; bits++) {
                for (SignalSource source : SignalSource.values()) {
                    fits.accept(PadWindowText.rate(LogicPadMenu.RATE_LINE, kind, new PadWindowText.Flow(
                            (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0,
                            (bits & 32) != 0, source, 1, 1)));
                }
            }
            if (kind == TransferKind.REDSTONE) {
                continue;
            }
            for (long amount : sweep(PadChannel.unitFor(kind), PadChannel.ceilingFor(kind))) {
                for (long delay : sweep(1, PadChannel.MAX_DELAY_TICKS)) {
                    fits.accept(PadWindowText.rate(LogicPadMenu.RATE_LINE, kind, new PadWindowText.Flow(
                            true, true, false, true, true, false, SignalSource.SIGNAL, (int) amount, (int) delay)));
                }
            }
        }

        // The network line: none, then every name by every count, in reach and out of it.
        fits.accept(PadWindowText.network(LogicPadMenu.NETWORK_TEXT, null));
        for (String name : names(LinkNetworkManager.MAX_NAME_LENGTH)) {
            for (int pads : COUNTS) {
                for (int injectors : COUNTS) {
                    for (boolean inReach : new boolean[]{true, false}) {
                        fits.accept(PadWindowText.network(LogicPadMenu.NETWORK_TEXT,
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
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            menu.setChannelName(channel, "@".repeat(ChannelSettings.MAX_NAME_LENGTH));
        }
        Map<TransferKind, List<PadWindowText.Line>> tabs = new java.util.EnumMap<>(TransferKind.class);
        for (TransferKind kind : TransferKind.all()) {
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
            tabs.put(kind, menu.textLines());
        }
        return tabs;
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
            case LogicPadMenu.FIELD_KEEP -> sweep(0, PadChannel.ceilingFor(kind));
            default -> sweep(PadChannel.unitFor(kind), PadChannel.ceilingFor(kind));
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

    static boolean inside(MachineLayout.Box inner, MachineLayout.Box outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y()
                && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    // ------------------------------------------------------------------ upgrades by hand

    /**
     * A pad upgrade goes in the way a machine upgrade does: crouch and use it on the pad (Symo's
     * pick 9, {@code design/pad-window.md}); a player the network is not shared with fits nothing.
     * It goes into that pad and no other, whatever label the pad wears (Symo, 2026-12-16; every
     * other thing a label does is {@link #nothingALabelDoesPutsAnUpgradeInOrTakesOneOut}). Reach
     * is no longer a pad's: that is {@link #rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand}.
     *
     * <p>Seen red (2026-12-11) before the range upgrade and the card had a crouch-use, and with
     * the tier's pad branch as it was: the guest's gold went in.
     */
    @GameTest(template = PLATFORM)
    public static void anUpgradeUsedOnAPadGoesIntoThatPadAndNoOther(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "fit_owner_by_hand");
        ServerPlayer guest = testPlayer(helper, "fit_guest_by_hand");
        UUID network = manager.create("Fitted by hand", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        manager.join(face(helper, FAR_PAD), network);
        window(helper, owner, SOURCE_PAD).setLabel("feed", true);
        window(helper, owner, NEAR_PAD).setLabel("feed", false);
        owner.containerMenu = owner.inventoryMenu;

        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.IRON_TIER_UPGRADE.toStack(2));
        rightClick(helper, owner, SOURCE_PAD, true);
        helper.assertValueEqual(face(helper, SOURCE_PAD).tier(), MachineTier.IRON, "a crouch-use fits the tier");
        helper.assertValueEqual(face(helper, NEAR_PAD).tier(), MachineTier.NONE, "and the other pad wearing the label gets none");
        helper.assertValueEqual(owner.getMainHandItem().getCount(), 1, "one out of the stack in hand, the other stays there");

        guest.setItemInHand(InteractionHand.MAIN_HAND, ModItems.GOLD_TIER_UPGRADE.toStack());
        rightClick(helper, guest, SOURCE_PAD, true);
        helper.assertValueEqual(face(helper, SOURCE_PAD).tier(), MachineTier.IRON,
                "a player the network is not shared with fits nothing");
        helper.assertValueEqual(guest.getMainHandItem().getCount(), 1, "and keeps what they held");
        helper.succeed();
    }

    /**
     * A label carries settings and never an upgrade (Symo, 2026-12-16: "when i took the upgrade out
     * of 1 pad i got only 1 back and in the second one it was also gone, remove this feature").
     * Everything a label does is done here with tiers in the pads and spare tiers in the player's
     * inventory for a label to help itself to: a tier clicked into a labelled pad's window, one
     * crouch-used onto a labelled pad, one clicked out of a window, a setting changed, a labelled
     * pad joining, a label taken with the pad's settings going out and with the label's coming
     * in, a better tier crouch-used onto a pad that holds one. After each, every pad holds the tier
     * it held and the player what the gesture alone left them; the setting still reaches the other
     * pads.
     *
     * <p>Seen red on 2026-12-16 with {@code PadSnapshot.labelOf} and {@code applyAsLabel} carrying
     * upgrades again: "6 of 9 steps moved an upgrade a label has no business with".
     */
    @GameTest(template = PLATFORM)
    public static void nothingALabelDoesPutsAnUpgradeInOrTakesOneOut(GameTestHelper helper) {
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        barrel(helper, FAR);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "label_tier_owner");
        UUID network = manager.create("Labels and tiers", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.join(face(helper, NEAR_PAD), network);
        window(helper, owner, SOURCE_PAD).setLabel("feed", true);
        window(helper, owner, NEAR_PAD).setLabel("feed", false);
        owner.containerMenu = owner.inventoryMenu;
        // Out of the hotbar, so the hand a crouch-use needs stays free.
        Inventory inventory = owner.getInventory();
        inventory.setItem(9, ModItems.IRON_TIER_UPGRADE.toStack(4));
        inventory.setItem(10, ModItems.GOLD_TIER_UPGRADE.toStack(4));
        inventory.setItem(11, ModItems.DIAMOND_TIER_UPGRADE.toStack(4));
        List<String> wrong = new ArrayList<>();
        TierLedger ledger = new TierLedger(helper, owner, wrong);
        ledger.check("the rig", MachineTier.NONE, MachineTier.NONE, MachineTier.NONE, 4, 4, 4);

        LogicPadMenu menu = window(helper, owner, SOURCE_PAD);
        menu.setCarried(inventory.removeItem(9, 1));
        menu.clicked(tierSlot(menu), 0, net.minecraft.world.inventory.ClickType.PICKUP, owner);
        ledger.check("an iron tier clicked into the window of one of two pads with a label",
                MachineTier.IRON, MachineTier.NONE, MachineTier.NONE, 3, 4, 4);

        owner.containerMenu = owner.inventoryMenu;
        owner.setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(10, 1));
        rightClick(helper, owner, NEAR_PAD, true);
        ledger.check("a gold tier crouch-used onto the other pad with the label",
                MachineTier.IRON, MachineTier.GOLD, MachineTier.NONE, 3, 3, 4);

        menu = window(helper, owner, SOURCE_PAD);
        menu.clicked(tierSlot(menu), 0, net.minecraft.world.inventory.ClickType.PICKUP, owner);
        ledger.check("the iron tier clicked out of the first pad's window",
                MachineTier.NONE, MachineTier.GOLD, MachineTier.NONE, 4, 3, 4);
        inventory.add(menu.getCarried());
        menu.setCarried(ItemStack.EMPTY);

        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_CHANNEL_BASE + ITEMS);
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        boolean took = items(helper, NEAR_PAD).insertEnabled();
        menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(items(helper, NEAR_PAD).insertEnabled() != took,
                "a setting changed in one pad's window still reaches the other pad with the label");
        ledger.check("In switched in the first pad's window", MachineTier.NONE, MachineTier.GOLD, MachineTier.NONE, 4, 3, 4);

        // A third pad comes to the network wearing the label already, a diamond tier in it.
        menu = window(helper, owner, FAR_PAD);
        menu.setLabel("feed", false);
        menu.setCarried(inventory.removeItem(11, 1));
        menu.clicked(tierSlot(menu), 0, net.minecraft.world.inventory.ClickType.PICKUP, owner);
        manager.join(face(helper, FAR_PAD), network);
        helper.assertValueEqual(items(helper, FAR_PAD).insertEnabled(), items(helper, NEAR_PAD).insertEnabled(),
                "a pad that joins wearing the label is set up like it");
        ledger.check("a pad with the label and a diamond tier joining the network",
                MachineTier.NONE, MachineTier.GOLD, MachineTier.DIAMOND, 4, 3, 3);

        window(helper, owner, FAR_PAD).setLabel("feed", true);
        ledger.check("the third pad taking the label again with its own settings going out",
                MachineTier.NONE, MachineTier.GOLD, MachineTier.DIAMOND, 4, 3, 3);

        window(helper, owner, SOURCE_PAD).setLabel("spare", true);
        ledger.check("the first pad taking a label of its own", MachineTier.NONE, MachineTier.GOLD, MachineTier.DIAMOND, 4, 3, 3);
        window(helper, owner, SOURCE_PAD).setLabel("feed", false);
        ledger.check("the first pad taking the label back with the label's settings coming in",
                MachineTier.NONE, MachineTier.GOLD, MachineTier.DIAMOND, 4, 3, 3);

        owner.containerMenu = owner.inventoryMenu;
        owner.setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(11, 1));
        rightClick(helper, owner, NEAR_PAD, true);
        ledger.check("a diamond tier crouch-used onto the pad holding a gold one, which comes back",
                MachineTier.NONE, MachineTier.DIAMOND, MachineTier.DIAMOND, 4, 4, 2);

        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of 9 steps moved an upgrade a label has no business with: "
                + String.join("; ", wrong));
        helper.succeed();
    }

    /** The tier in each of the three pads and the tiers the player holds, inventory and cursor, against what a step should leave. */
    private record TierLedger(GameTestHelper helper, ServerPlayer player, List<String> wrong) {
        void check(String after, MachineTier source, MachineTier near, MachineTier far, int iron, int gold, int diamond) {
            String should = "pads " + source + " " + near + " " + far + ", player " + iron + " iron " + gold + " gold "
                    + diamond + " diamond";
            String is = "pads " + face(helper, SOURCE_PAD).tier() + " " + face(helper, NEAR_PAD).tier() + " "
                    + face(helper, FAR_PAD).tier() + ", player " + holds(ModItems.IRON_TIER_UPGRADE.get()) + " iron "
                    + holds(ModItems.GOLD_TIER_UPGRADE.get()) + " gold " + holds(ModItems.DIAMOND_TIER_UPGRADE.get()) + " diamond";
            if (!should.equals(is)) {
                wrong.add("after " + after + ": " + is + ", should be " + should);
            }
        }

        private int holds(Item item) {
            ItemStack carried = player.containerMenu.getCarried();
            return held(player.getInventory(), item) + (carried.is(item) ? carried.getCount() : 0);
        }
    }

    /** The window's slot for the pad's tier. */
    private static int tierSlot(LogicPadMenu menu) {
        for (net.minecraft.world.inventory.Slot slot : menu.slots) {
            if (slot instanceof LogicPadMenu.UpgradeSlot) {
                return slot.index;
            }
        }
        throw new GameTestAssertException("the pad window has no upgrade slot");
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
     * slot (Symo's C6): JEI's drop sends {@code SetFilterPayload}, whose handler calls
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

    /** A pad window on the north pad at {@code pos}, as {@code player} opens it. */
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
            if (!LogicPadMenu.chrome(kind).contains(LogicPadMenu.GUIDE_TAB)) {
                throw new GameTestAssertException("the Guide tab has no place kept on the " + kind + " page of the pad window");
            }
        }
        helper.succeed();
    }

    /**
     * The triangles on a palette cell and on a tab say what the pad DOES there (Symo, 2026-12-15:
     * "the UI at teh top doesnt update its arrows when i toggle the whole thing off and then
     * toggle in/out"). Every step is a press of the window's own button, on a linked pad and on
     * one that is on no network: Out and In on, the tab's carry box off (nothing moves, so no
     * triangle on the tab or on the cell), In off and on again (the press carries the kind
     * again, and both come back), then the pause (the triangles stay, marked held).
     *
     * <p>Seen red on 2026-12-16 with the triangles read off the roles alone, as the screen read
     * them: "12 wrong of the triangles at the top of the pad window".
     */
    @GameTest(template = PLATFORM)
    public static void theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress(GameTestHelper helper) {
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
            int channel = menu.activeChannel();
            TransferKind kind = menu.activeKind();
            int carry = LogicPadMenu.BUTTON_CARRY_BASE + kind.ordinal();
            arrows(wrong, where, "a fresh pad", menu, channel, kind, false, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_EXTRACT);
            arrows(wrong, where, "Out pressed", menu, channel, kind, true, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
            arrows(wrong, where, "Out and In pressed", menu, channel, kind, true, true, false);
            menu.clickMenuButton(owner, carry);
            if (menu.channelCarries(channel, kind)) {
                wrong.add(where + ": the carry box pressed and the channel still carries " + kind);
            }
            arrows(wrong, where, "the carry box off", menu, channel, kind, false, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
            arrows(wrong, where, "the carry box off, In off", menu, channel, kind, false, false, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_INSERT);
            arrows(wrong, where, "In on again, which carries the kind again", menu, channel, kind, true, true, false);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
            arrows(wrong, where, "paused", menu, channel, kind, true, true, true);
            menu.clickMenuButton(owner, LogicPadMenu.BUTTON_PAUSE);
            arrows(wrong, where, "running again", menu, channel, kind, true, true, false);
        }
        owner.containerMenu = owner.inventoryMenu;
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong of the triangles at the top of the pad window: " + String.join("; ", wrong));
        }
        helper.succeed();
    }

    /** One reading of the tab's triangles and of the palette cell's, which are the same while one kind is set. */
    private static void arrows(List<String> wrong, String where, String after, LogicPadMenu menu, int channel,
                               TransferKind kind, boolean sends, boolean receives, boolean held) {
        LogicPadMenu.Arrows expected = new LogicPadMenu.Arrows(sends, receives, held);
        LogicPadMenu.Arrows tab = menu.arrows(channel, kind);
        LogicPadMenu.Arrows cell = menu.arrows(channel);
        if (!tab.equals(expected)) {
            wrong.add(where + ", " + after + ": the tab shows " + tab + " for " + expected);
        }
        if (!cell.equals(expected)) {
            wrong.add(where + ", " + after + ": the cell shows " + cell + " for " + expected);
        }
    }

    private static LogicPadMenu window(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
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
