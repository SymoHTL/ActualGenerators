package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.PadSummary;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.BoxLeft;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.heard;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.padWindow;
import static dev.symo.actualgenerators.gametest.LogicPadTests.picker;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.PadColourTests.none;
import static dev.symo.actualgenerators.gametest.PadWindowTests.window;

/**
 * What a press in the logistics windows does and says: which ones ask a second time, what the window answers, what a
 * pad waits for, and the way into a pad's Filter and back.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadPressTests {
    private static final String PLATFORM = "platform";
    private static final String EMPTY = "empty";
    private static final int CHANNEL = 5;

    private PadPressTests() {
    }

    // ------------------------------------------------------------------ what a pad waits for

    /**
     * What stands still for want of a signal says so, each of In, Out and Push in the head of its own card. Every set
     * of roles with every mode of each, with and without a signal at the pad: a card that is off says nothing, one
     * that can run does not wait, and a redstone key is lit where the head says so.
     */
    @GameTest(template = PLATFORM)
    public static void aPadThatWaitsForASignalSaysSo(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu menu = window(helper, player, SOURCE_PAD);
        PadChannel link = face(helper, SOURCE_PAD).link(menu.activeChannel(), TransferKind.ITEM);
        List<String> wrong = new ArrayList<>();
        int waiting = 0;
        for (boolean signal : new boolean[] {false, true}) {
            helper.setBlock(SOURCE_PAD.above(), signal ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
            helper.assertValueEqual(menu.hasSignal(), signal, "the signal the window knows of");
            for (int roles = 1; roles < 8; roles++) {
                boolean in = (roles & 1) != 0;
                boolean out = (roles & 2) != 0;
                boolean push = (roles & 4) != 0;
                link.setRole(in, out);
                link.setPush(push);
                for (RedstoneMode inMode : RedstoneMode.values()) {
                    for (RedstoneMode outMode : RedstoneMode.values()) {
                        for (RedstoneMode pushMode : RedstoneMode.values()) {
                            link.setRedstoneMode(PadAction.IN, inMode);
                            link.setRedstoneMode(PadAction.OUT, outMode);
                            link.setRedstoneMode(PadAction.PUSH, pushMode);
                            String what = "In " + (in ? inMode : "off") + ", Out " + (out ? outMode : "off") + ", Push " + (push ? pushMode : "off")
                                    + (signal ? " with" : " without") + " a signal: ";
                            for (PadAction action : PadAction.values()) {
                                boolean on = action == PadAction.IN ? in : action == PadAction.OUT ? out : push;
                                RedstoneMode mode = action == PadAction.IN ? inMode : action == PadAction.OUT ? outMode : pushMode;
                                boolean waits = on && !mode.canRun(signal);
                                LogicPadMenu.Held held = !waits ? null : signal ? LogicPadMenu.Held.A_SIGNAL : LogicPadMenu.Held.NO_SIGNAL;
                                PadWindowText.Line note = menu.noteLine(PadCards.of(TransferKind.ITEM).card(action), action);
                                String said = note == null ? "nothing" : key(note.forms().getFirst().apply(Component.empty()));
                                if (menu.held(action) != held || said.endsWith("held.no_signal") != waits || !on && note != null || menu.isHeldByRedstone(action) != waits) {
                                    wrong.add(what + action + " is held by " + menu.held(action) + " and not by " + held + ", its head says " + said
                                            + ", its key is lit " + menu.isHeldByRedstone(action));
                                }
                                waiting += waits ? 1 : 0;
                            }
                        }
                    }
                }
            }
        }
        none(wrong);
        helper.assertTrue(waiting > 50, "the rig: only " + waiting + " of the settings wait");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the second press

    /**
     * What cannot be taken back asks a second time, in every window of the pads, and nothing else does. Every button
     * id of each window is asked, on a window with something to lose and on one without.
     */
    @GameTest(template = PLATFORM)
    public static void whatCannotBeTakenBackNeedsTwoPresses(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "asks_owner");
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        List<String> wrong = new ArrayList<>();

        LogicPadMenu pad = window(helper, owner, SOURCE_PAD);
        asks(wrong, "a pad with nothing set, on no network", pad, 1 << 9, LogicPadMenu.BUTTON_RESET);
        linkAll(helper, SOURCE_PAD);
        asks(wrong, "a pad with nothing set, on a network", pad, 1 << 9, LogicPadMenu.BUTTON_RESET, LogicPadMenu.BUTTON_NETWORK_LEAVE);
        for (Setting setting : settings(helper)) {
            setting.set.run();
            asks(wrong, "a pad with " + setting.what, pad, 1 << 9, LogicPadMenu.BUTTON_RESET, LogicPadMenu.BUTTON_NETWORK_LEAVE,
                    LogicPadMenu.PRESS_IMPORT);
            face(helper, SOURCE_PAD).blank();
        }
        LinkNetworkManager manager = manager(helper);
        for (String label : List.of("ores", "ingots", "")) {
            manager.relabel(face(helper, SOURCE_PAD), label, false, null);
        }
        LogicPadMenu listing = window(helper, owner, SOURCE_PAD);
        asks(wrong, "a pad on a network with two labels", listing, 1 << 9, LogicPadMenu.BUTTON_RESET, LogicPadMenu.BUTTON_NETWORK_LEAVE,
                LogicPadMenu.PRESS_DELETE_LABEL, LogicPadMenu.PRESS_DELETE_LABEL - 1);
        listing.labelDeleted("ingots");
        asks(wrong, "the same with one of them deleted", listing, 1 << 9, LogicPadMenu.BUTTON_RESET, LogicPadMenu.BUTTON_NETWORK_LEAVE,
                LogicPadMenu.PRESS_DELETE_LABEL);
        if (listing.binPress("ores") != LogicPadMenu.PRESS_DELETE_LABEL) {
            wrong.add("the bin of the label that is left asks as " + listing.binPress("ores"));
        }
        manager.leave(face(helper, SOURCE_PAD));
        asks(wrong, "a window with a list of labels whose pad left the network", listing, 1 << 9, LogicPadMenu.BUTTON_RESET);

        EnergyInjectorBlockEntity injector = LogicPadTests.injector(helper);
        EnergyInjectorMenu linked = new EnergyInjectorMenu(1, owner.getInventory(), injector);
        asks(wrong, "an injector on a network", linked, 1 << 9, EnergyInjectorMenu.BUTTON_NETWORK_LEAVE);
        manager(helper).leaveInjector(injector);
        asks(wrong, "an injector on none", linked, 1 << 9);

        UUID network = manager.create("Asks", helper.getLevel().dimension(), owner);
        manager.join(face(helper, NEAR_PAD), network);
        for (String name : List.of("asks_one", "asks_two")) {
            helper.assertTrue(manager.invite(network, owner, testPlayer(helper, name).getUUID(), name), "the rig: " + name + " is invited");
        }
        NetworkPickerMenu.open(owner, helper.getLevel(), new LinkedPlace(helper.absolutePos(NEAR_PAD), Direction.NORTH));
        NetworkPickerMenu picker = picker(helper, owner);
        helper.assertValueEqual(picker.members().size(), 2, "the rig: players on the list");
        asks(wrong, "the picker with two players invited", picker, 6 * NetworkPickerMenu.LIST_ROOM, NetworkPickerMenu.BUTTON_LEAVE,
                NetworkPickerMenu.BUTTON_MEMBER_BASE, NetworkPickerMenu.BUTTON_MEMBER_BASE + 1,
                NetworkPickerMenu.BUTTON_TRANSFER_BASE, NetworkPickerMenu.BUTTON_TRANSFER_BASE + 1);

        FilterContents.Entry iron = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        List<FilterContents.Entry> plain = List.of(iron, iron.withBlacklist(true), iron.withDirections(true, false, false),
                FilterContents.Entry.ofMod("minecraft"), FilterContents.Entry.ofName(NamePattern.of("raw *")));
        List<FilterContents.Entry> more = List.of(iron.withMatchComponents(true), iron.withTerms(iron.terms().withKeep(5)),
                FilterContents.Entry.ofMod("minecraft").withTerms(iron.terms().withName(NamePattern.of("*ingot*"))));
        FilterContents contents = FilterContents.EMPTY;
        Set<Integer> asking = new TreeSet<>(Set.of(FilterMenu.BUTTON_RESET));
        for (FilterContents.Entry entry : plain) {
            contents = contents.set(contents.size(), entry);
        }
        for (FilterContents.Entry entry : more) {
            asking.add(FilterMenu.entryButton(contents.size(), FilterMenu.ENTRY_REMOVE));
            contents = contents.set(contents.size(), entry);
        }
        helper.assertValueEqual(contents.size(), plain.size() + more.size(), "the rig: entries on the Filter");
        ItemStack filter = ModItems.FILTER.toStack();
        owner.getInventory().setItem(3, filter);
        FilterMenu held = new FilterMenu(1, owner.getInventory(), 3);
        asks(wrong, "a Filter with nothing on it", held, 1 << 9);
        FilterItem.setContents(filter, contents);
        asks(wrong, "a Filter", held, 1 << 9, asking.stream().mapToInt(Integer::intValue).toArray());

        none(wrong);
        helper.succeed();
    }

    /** The window of a linked injector is its network's: whoever may not use the network presses nothing in it, whatever their client sends. */
    @GameTest(template = PLATFORM)
    public static void aStrangerPressesNothingInAnInjectorsWindow(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "injects_owner");
        ServerPlayer stranger = testPlayer(helper, "injects_stranger");
        LinkNetworkManager manager = manager(helper);
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = LogicPadTests.injector(helper);
        manager.joinInjector(injector, manager.create("Mine alone", helper.getLevel().dimension(), owner));
        helper.assertTrue(injector.isLinked() && injector.mayBeSetBy(owner) && !injector.mayBeSetBy(stranger), "the rig: the owner's injector");
        CompoundTag before = injector.saveWithoutMetadata(helper.getLevel().registryAccess());
        EnergyInjectorMenu window = new EnergyInjectorMenu(1, stranger.getInventory(), injector);
        List<Integer> taken = new ArrayList<>();
        for (int button = 0; button < 1 << 9; button++) {
            if (window.clickMenuButton(stranger, button)) {
                taken.add(button);
            }
        }
        helper.assertTrue(taken.isEmpty(), "a stranger's presses on somebody else's injector are taken: " + taken);
        helper.assertValueEqual(injector.saveWithoutMetadata(helper.getLevel().registryAccess()), before, "the injector after a stranger's presses");
        helper.succeed();
    }

    /**
     * On a player's own game too: the pad it knows has no Filters ({@code saveForWindow}), the window's slots do. A Filter
     * alone in a pad was written over with the first press.
     */
    @GameTest(template = PLATFORM)
    public static void anImportOverAFilterAsksInAPlayersOwnGame(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu theirs = new LogicPadMenu(player.containerMenu.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        helper.assertTrue(!theirs.asksTwice(LogicPadMenu.PRESS_IMPORT), "with nothing set, an import goes through at once");
        int slot = PadFace.filterSlot(7, TransferKind.FLUID);
        theirs.getSlot(slot).set(ModItems.FILTER.toStack());
        LogicPadBlockEntity block = (LogicPadBlockEntity) helper.getBlockEntity(SOURCE_PAD);
        theirs.acceptPad(block.tagOf(Direction.NORTH, helper.getLevel().registryAccess()));
        helper.assertTrue(theirs.getSlot(slot).hasItem() && !Objects.requireNonNull(theirs.face()).hasAnythingSet(), "the rig: the window shows a Filter the pad does not have");
        helper.assertTrue(theirs.asksTwice(LogicPadMenu.PRESS_IMPORT), "with a Filter in a slot, an import asks first");
        helper.succeed();
    }

    /** One thing that an import would write over. */
    private record Setting(String what, Runnable set) {
    }

    private static List<Setting> settings(GameTestHelper helper) {
        PadFace face = face(helper, SOURCE_PAD);
        PadChannel link = face.link(CHANNEL, TransferKind.FLUID);
        return List.of(new Setting("a role on a channel nobody looks at", () -> link.setRole(true, false)),
                new Setting("a Keep", () -> link.setKeep(1000)),
                new Setting("a redstone mode", () -> link.setRedstoneMode(PadAction.IN, RedstoneMode.WITH_SIGNAL)),
                new Setting("a Filter", () -> face.filterHandler().setStackInSlot(7, ModItems.FILTER.toStack())),
                new Setting("an upgrade", () -> face.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, ModItems.IRON_TIER_UPGRADE.toStack())),
                new Setting("a label", () -> face.setLabel("worn")));
    }

    /**
     * That exactly these buttons of all under {@code end} ask, that each takes two presses and says what is lost, in
     * every language, and that every other goes through at once.
     */
    private static void asks(List<String> wrong, String window, SecondPress.Asks menu, int end, int... buttons) {
        Set<Integer> expected = new TreeSet<>();
        for (int button : buttons) {
            expected.add(button);
        }
        Set<Integer> asking = new TreeSet<>();
        for (int button = -32; button < end; button++) {
            if (menu.asksTwice(button)) {
                asking.add(button);
            }
        }
        if (!asking.equals(expected)) {
            wrong.add(window + ": the buttons that ask a second time are " + asking + " and not " + expected);
        }
        for (int button : asking) {
            SecondPress asked = new SecondPress();
            if (asked.goesThrough(menu, button, 0) || !asked.goesThrough(menu, button, SecondPress.MILLIS - 1)) {
                wrong.add(window + ": button " + button + " goes through with the first press, or not with the second");
            }
            List<Component> says = menu.askedAgain(button);
            for (Map<String, String> lang : MachineWindowText.languages().values()) {
                if (says.size() < 2 || says.stream().anyMatch(line -> !lang.containsKey(key(line)))) {
                    wrong.add(window + ": button " + button + " does not say what a second press does and what is lost: " + says);
                }
            }
        }
    }

    /** The question stands for {@link SecondPress#MILLIS}, for the button it was asked at, and no longer. */
    @GameTest(template = EMPTY)
    public static void aFirstPressIsForgottenAfterAWhileAndByAnyOther(GameTestHelper helper) {
        SecondPress.Asks both = new SecondPress.Asks() {
            @Override
            public boolean asksTwice(int button) {
                return button < 2;
            }

            @Override
            public List<Component> askedAgain(int button) {
                return List.of();
            }
        };
        long end = SecondPress.MILLIS;
        SecondPress asked = new SecondPress();
        helper.assertTrue(!asked.goesThrough(both, 0, 0) && asked.isArmed(0, end - 1), "the first press asks, and is remembered");
        helper.assertTrue(!asked.isArmed(0, end) && !asked.goesThrough(both, 0, end), "too late, the second press is a first one");
        helper.assertTrue(!asked.isArmed(1, end + 1) && !asked.goesThrough(both, 1, end + 1), "another button asks for itself");
        helper.assertTrue(!asked.goesThrough(both, 0, end + 2), "which forgets the first one");
        helper.assertTrue(asked.goesThrough(both, 2, end + 3), "a button that asks nothing goes through");
        helper.assertTrue(!asked.goesThrough(both, 0, end + 4), "and forgets the question before it");
        helper.assertTrue(asked.goesThrough(both, 0, end + 5) && !asked.isArmed(0, end + 6), "a press that went through asks anew");
        asked.goesThrough(both, 0, end + 7);
        asked.forget();
        helper.assertTrue(!asked.isArmed(0, end + 8), "nor does the question outlive what it was about");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the Filter in a pad

    /**
     * A right click on the Filter in the pad opens it, and back leads to the same channel and tab. What is written
     * goes into the pad and to its label's pads, and there is one Filter all along.
     */
    @GameTest(template = PLATFORM)
    public static void aPadsFilterOpensAndLeadsBackToTheSameTab(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        barrel(helper, NEAR);
        manager(helper).join(face(helper, NEAR_PAD), face(helper, SOURCE_PAD).networkId());
        LogicPadMenu pad = withAFilter(helper, player);
        player.getInventory().add(ModItems.FILTER.toStack());
        pad.setLabel("sorted", true);
        window(helper, player, NEAR_PAD).setLabel("sorted", false);
        int slot = PadFace.filterSlot(CHANNEL, TransferKind.FLUID);

        pad.setCarried(new ItemStack(Items.STICK));
        helper.assertTrue(!pad.opensFilter() && !pad.clickMenuButton(player, LogicPadMenu.BUTTON_FILTER), "with something in the hand the slot is a slot");
        pad.setCarried(ItemStack.EMPTY);
        FilterMenu filter = open(player, pad);
        FilterMenu seen = new FilterMenu(filter.containerId, player.getInventory(), LogicPadTests.openedWith(player));
        helper.assertTrue(seen.isInAPad() && seen.slots.size() == filter.slots.size(), "the player's game builds the same window");
        helper.assertTrue(filter.slots.stream().noneMatch(each -> each.container != player.getInventory() && (each.isActive() || each.mayPickup(player))),
                "no hand reaches the Filter in it");

        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(filter.setEntry(0, entry) && filter.stillValid(player), "an entry is written, and the window stays");
        helper.assertTrue(filter.clickMenuButton(player, FilterMenu.entryButton(0, FilterMenu.ENTRY_MODE)), "and one of its buttons takes a press");
        List<FilterContents.Entry> wanted = List.of(entry.withBlacklist(true));
        helper.assertValueEqual(inThe(helper, SOURCE_PAD), wanted, "on the Filter in the pad");
        Windows.back(player);
        LogicPadMenu back = padWindow(helper, player);
        helper.assertTrue(back.activeChannel() == CHANNEL && back.activeKind() == TransferKind.FLUID,
                "back on channel " + back.activeChannel() + ", " + back.activeKind());
        helper.assertValueEqual(inThe(helper, NEAR_PAD), wanted, "on the Filter of the pad with the same label");
        helper.assertTrue(face(helper, SOURCE_PAD).filterHandler().getStackInSlot(slot).getCount() == 1
                && player.getInventory().countItem(ModItems.FILTER.get()) == 0 && back.getCarried().isEmpty(), "two Filters went in and two are there");
        helper.succeed();
    }

    /** Closed in the very tick of the last change, after more of them than a tick answers: that change reaches the label's other pads too. */
    @GameTest(template = PLATFORM)
    public static void aFilterClosedAtOnceStillReachesItsLabel(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        barrel(helper, NEAR);
        manager(helper).join(face(helper, NEAR_PAD), face(helper, SOURCE_PAD).networkId());
        LogicPadMenu pad = withAFilter(helper, player);
        player.getInventory().add(ModItems.FILTER.toStack());
        pad.setLabel("in a hurry", true);
        window(helper, player, NEAR_PAD).setLabel("in a hurry", false);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    FilterMenu filter = open(player, pad);
                    while (Costly.allows(player)) {
                    }
                    FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
                    helper.assertTrue(filter.setEntry(0, entry), "the rig: an entry is written");
                    helper.assertValueEqual(inThe(helper, NEAR_PAD), List.of(), "the rig: entries that went out at once, past what a tick answers");
                    player.closeContainer();
                    helper.assertValueEqual(inThe(helper, NEAR_PAD), List.of(entry), "entries on the label's other pad once the window is closed");
                })
                .thenSucceed();
    }

    /** The glass beside the player's slots shows what the open slot's Filter holds: all that fits, how many more there are, and nothing without one. */
    @GameTest(template = PLATFORM)
    public static void theFilterGlassShowsWhatTheSlotsFilterHolds(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        LogicPadMenu pad = withAFilter(helper, player);
        helper.assertValueEqual(pad.filterShown(), new LogicPadMenu.FilterShown(List.of(), 0, 0), "what a blank Filter shows");

        List<FilterContents.Entry> entries = new ArrayList<>();
        int places = LogicPadMenu.FILTER_PLACES;
        FilterContents contents = FilterContents.EMPTY;
        for (int made = 1; made <= places + 3; made++) {
            FilterContents.Entry entry = FilterContents.Entry.ofName(NamePattern.of("thing " + made));
            entries.add(entry);
            contents = contents.add(entry);
            // As Minecraft tells the player's game of a changed slot: another stack lies in it.
            ItemStack filter = ModItems.FILTER.toStack();
            FilterItem.setContents(filter, contents);
            pad.openFilterSlot().set(filter);
            int shown = made <= places ? made : places - 1;
            helper.assertValueEqual(pad.filterShown(), new LogicPadMenu.FilterShown(entries.subList(0, shown), made - shown, made),
                    "what a Filter with " + made + " entries shows");
        }

        pad.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        helper.assertValueEqual(pad.filterShown().all(), 0, "entries on a tab with no Filter in its slot");
        pad.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.FLUID.ordinal());
        helper.assertValueEqual(pad.filterShown().all(), entries.size(), "entries back on the Filter's tab");
        pad.openFilterSlot().set(ItemStack.EMPTY);
        helper.assertValueEqual(pad.filterShown().all(), 0, "entries once the Filter is taken out");
        helper.succeed();
    }

    /**
     * Whatever happens to the pad or its Filter while somebody has it open, nothing is written into another Filter and
     * none is made: the window shuts.
     */
    @GameTest(template = PLATFORM)
    public static void aPadsFilterShutsWhenItIsNoLongerThere(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        FilterContents.Entry other = FilterContents.Entry.ofItem(new ItemStack(Items.DIRT));
        PadFace face = face(helper, SOURCE_PAD);
        int slot = PadFace.filterSlot(CHANNEL, TransferKind.FLUID);

        FilterMenu filter = open(player, withAFilter(helper, player));
        helper.assertTrue(filter.setEntry(0, entry), "the rig: an entry is written");
        ItemStack out = face.filterHandler().extractItem(slot, 1, false);
        shut(helper, player, filter, entry, "its Filter was taken out");
        helper.assertTrue(face.filterHandler().getStackInSlot(slot).isEmpty(), "and none is in the slot again");

        ItemStack another = ModItems.FILTER.toStack();
        FilterItem.setContents(another, FilterContents.EMPTY.add(other));
        face.filterHandler().setStackInSlot(slot, another);
        shut(helper, player, filter, entry, "another Filter lies there");
        helper.assertValueEqual(inThe(helper, SOURCE_PAD), List.of(other), "what is on the other one");
        helper.assertValueEqual(FilterItem.contents(out).entries(), List.of(entry), "and what is on the one taken out");

        rightClick(helper, player, SOURCE_PAD, false);
        FilterMenu again = open(player, padWindow(helper, player));
        helper.setBlock(SOURCE_PAD, Blocks.AIR);
        shut(helper, player, again, entry, "the pad was broken");
        List<ItemEntity> dropped = helper.getEntities(EntityType.ITEM).stream()
                .filter(item -> item.getItem().is(ModItems.FILTER.get())).toList();
        helper.assertValueEqual(dropped.size(), 1, "Filters that dropped with the pad");
        helper.assertValueEqual(FilterItem.contents(dropped.getFirst().getItem()).entries(), List.of(other), "and what is on it");
        helper.succeed();
    }

    /**
     * What a label or a Config Card writes over a Filter somebody has open is another list, and a press names its entry
     * by its place: the window shuts. The same list written again changes nothing and shuts nothing.
     */
    @GameTest(template = PLATFORM)
    public static void aPadsFilterShutsWhenItsLabelWritesOverIt(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        FilterContents.Entry iron = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        FilterContents.Entry dirt = FilterContents.Entry.ofItem(new ItemStack(Items.DIRT));
        PadFace face = face(helper, SOURCE_PAD);
        FilterMenu filter = open(player, withAFilter(helper, player));
        helper.assertTrue(filter.setEntry(0, iron) && filter.setEntry(1, dirt), "the rig: two entries are written");
        PadSnapshot asItIs = PadSnapshot.of(face);
        asItIs.applyTo(face, null, false);
        helper.assertTrue(filter.stillValid(player), "the same settings written over it shut the window");
        helper.assertTrue(filter.setEntry(1, iron), "the window writes on after them");

        asItIs.applyTo(face, null, false);
        helper.assertValueEqual(inThe(helper, SOURCE_PAD), List.of(iron, dirt), "the rig: what the settings wrote");
        shut(helper, player, filter, dirt, "other entries were written over it");
        helper.assertValueEqual(inThe(helper, SOURCE_PAD), List.of(iron, dirt), "what is on it then");
        helper.succeed();
    }

    /** One player at a time in a pad's Filter, and only while they may change the pad. */
    @GameTest(template = PLATFORM)
    public static void aPadsFilterIsOpenToOnePlayerWhoMayChangeThePad(GameTestHelper helper) {
        barrel(helper, SOURCE);
        LinkNetworkManager manager = manager(helper);
        ServerPlayer owner = testPlayer(helper, "filter_owner");
        ServerPlayer guest = testPlayer(helper, "filter_guest");
        UUID network = manager.create("Filters", helper.getLevel().dimension(), owner);
        manager.join(face(helper, SOURCE_PAD), network);
        manager.invite(network, owner, guest.getUUID(), "filter_guest");
        List.of(owner, guest).forEach(player -> player.setPos(helper.absoluteVec(new Vec3(1.5, 1.0, 3.5))));

        FilterMenu filter = open(guest, withAFilter(helper, guest));
        rightClick(helper, owner, SOURCE_PAD, false);
        LogicPadMenu theirs = padWindow(helper, owner);
        whileOnline(helper, guest, () -> theirs.clickMenuButton(owner, LogicPadMenu.BUTTON_FILTER));
        helper.assertTrue(owner.containerMenu == theirs && theirs.answer() == WindowAnswer.FILTER_BUSY,
                "the second to open it is told that it is open, and is in " + owner.containerMenu.getClass().getSimpleName() + " with " + theirs.answer());

        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(filter.setEntry(0, entry), "the guest may write on it");
        helper.assertTrue(manager.removeMember(network, owner, guest.getUUID()), "the rig: the owner puts the guest off");
        manager.join(face(helper, SOURCE_PAD), network);
        shut(helper, guest, filter, FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)), "the player was put off the network");
        helper.assertValueEqual(inThe(helper, SOURCE_PAD), List.of(entry), "what is on the Filter");

        guest.containerMenu = guest.inventoryMenu;
        helper.assertTrue(open(owner, theirs).stillValid(owner), "and once nobody has it open it opens");
        helper.succeed();
    }

    /** From afar as from beside the pad: the way back is the far pad's window, on the same tab. */
    @GameTest(template = PLATFORM)
    public static void aFarPadsFilterLeadsBackToTheFarPad(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        barrel(helper, NEAR);
        UUID network = face(helper, SOURCE_PAD).networkId();
        manager(helper).join(face(helper, NEAR_PAD), network);
        withAFilter(helper, player);
        LogicPadMenu.openFromAfar(player, face(helper, SOURCE_PAD), new LogicPadMenu.Afar(
                new LinkedPlace(helper.absolutePos(NEAR_PAD), Direction.NORTH), network));
        LogicPadMenu far = padWindow(helper, player);
        helper.assertTrue(far.isFromAfar(), "the rig: the window is a far pad's");
        FilterMenu filter = open(player, far);
        helper.assertTrue(filter.stillValid(player) && filter.setEntry(0, FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))), "it is written on from afar");
        Windows.back(player);
        LogicPadMenu back = padWindow(helper, player);
        helper.assertTrue(back.isFromAfar() && back.activeChannel() == CHANNEL && back.activeKind() == TransferKind.FLUID,
                "back in the far pad's window, from afar " + back.isFromAfar() + ", on channel " + back.activeChannel() + ", " + back.activeKind());
        helper.succeed();
    }

    /** A player with empty hands beside a pad on a network of its own. */
    private static ServerPlayer byThePad(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(1.5, 1.0, 3.5)));
        return player;
    }

    /** The pad's window as a click opens it, on a channel and a tab that are not the first, with a blank Filter in the slot. */
    private static LogicPadMenu withAFilter(GameTestHelper helper, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu pad = padWindow(helper, player);
        pad.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + CHANNEL);
        pad.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.FLUID.ordinal());
        helper.assertTrue(!pad.opensFilter() && !pad.clickMenuButton(player, LogicPadMenu.BUTTON_FILTER), "an empty slot opens nothing");
        pad.setCarried(ModItems.FILTER.toStack());
        if (!(pad.openFilterSlot() instanceof Slot slot)) {
            throw new GameTestAssertException("the rig: the tab has no Filter slot");
        }
        pad.clicked(slot.index, 0, ClickType.PICKUP, player);
        helper.assertTrue(pad.opensFilter(), "the rig: a Filter is in the slot and the hand is empty");
        return pad;
    }

    /** With this player among those the server has, for as long as this takes: no join is run for a test player. */
    @SuppressWarnings("unchecked")
    private static void whileOnline(GameTestHelper helper, ServerPlayer player, Runnable what) {
        List<ServerPlayer> players;
        try {
            Field field = PlayerList.class.getDeclaredField("players");
            field.setAccessible(true);
            players = (List<ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new GameTestAssertException("the rig: the server's players cannot be reached: " + e);
        }
        players.add(player);
        try {
            what.run();
        } finally {
            players.remove(player);
        }
    }

    private static FilterMenu open(ServerPlayer player, LogicPadMenu pad) {
        if (!pad.clickMenuButton(player, LogicPadMenu.BUTTON_FILTER) || !(player.containerMenu instanceof FilterMenu filter) || !filter.isInAPad()) {
            throw new GameTestAssertException("the right click on the Filter opened " + player.containerMenu.getClass().getSimpleName());
        }
        return filter;
    }

    private static List<FilterContents.Entry> inThe(GameTestHelper helper, BlockPos pad) {
        return FilterItem.contents(face(helper, pad).filterHandler().getStackInSlot(PadFace.filterSlot(CHANNEL, TransferKind.FLUID))).entries();
    }

    private static void shut(GameTestHelper helper, ServerPlayer player, FilterMenu filter, FilterContents.Entry entry, String why) {
        helper.assertTrue(!filter.stillValid(player), why + ", and its window stays open");
        helper.assertTrue(!filter.setEntry(0, entry) && !filter.clickMenuButton(player, FilterMenu.entryButton(0, FilterMenu.ENTRY_MODE)),
                why + ", and its window still writes");
    }

    // ------------------------------------------------------------------ boxes to type in

    /** Enter takes what fits and says so when it does not, a click beside the box takes what fits, Escape takes nothing. */
    @GameTest(template = EMPTY)
    public static void aClickBesideTheBoxKeepsWhatWasTyped(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        left(wrong, BoxLeft.ENTER, true, true, true);
        left(wrong, BoxLeft.ENTER, false, false, false);
        left(wrong, BoxLeft.CLICK, true, true, true);
        left(wrong, BoxLeft.CLICK, false, false, true);
        left(wrong, BoxLeft.ESCAPE, true, false, true);
        left(wrong, BoxLeft.ESCAPE, false, false, true);
        none(wrong);
        helper.succeed();
    }

    private static void left(List<String> wrong, BoxLeft how, boolean fits, boolean takes, boolean shuts) {
        if (how.takes(fits) != takes || how.shuts(fits) != shuts) {
            wrong.add(how + " on a text that " + (fits ? "fits" : "does not fit") + ": taken " + how.takes(fits) + ", shut " + how.shuts(fits));
        }
    }

    /** What is said at a red box names texts that box takes, and a number's box refuses something, or it would never be red. */
    @GameTest(template = EMPTY)
    public static void whatIsSaidAtARedBoxFitsIt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int boxes = 0;
        for (TransferKind kind : TransferKind.all()) {
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                if (!LogicPadMenu.fieldApplies(field, kind)) {
                    continue;
                }
                boxes++;
                for (String example : LogicPadMenu.whatFits(field).examples()) {
                    if (LogicPadMenu.typed(field, kind, example).isEmpty()) {
                        wrong.add("the number " + field + " of " + kind + " does not take \"" + example + "\"");
                    }
                }
                if (LogicPadMenu.typed(field, kind, "nothing").isPresent()) {
                    wrong.add("the number " + field + " of " + kind + " takes \"nothing\"");
                }
            }
        }
        FilterThings things = new FilterThings();
        for (FilterContents.Entry entry : FilterTests.oneOfEveryKind()) {
            for (FilterTermsLayout.Placed placed : FilterTermsLayout.of(entry)) {
                if (!placed.term().isTyped()) {
                    continue;
                }
                boxes++;
                for (String example : FilterTermsLayout.whatFits(placed.term()).examples()) {
                    if (FilterTermsLayout.typed(placed.term(), example, entry, things) == null) {
                        wrong.add(placed.term() + " of " + entry.kind() + " does not take \"" + example + "\"");
                    }
                }
            }
        }
        for (TransferKind kind : TransferKind.values()) {
            for (String example : DialogText.RATE_FITS.examples()) {
                if (DialogText.goal(example, kind).isEmpty()) {
                    wrong.add("the calculator's goal in " + kind + " does not take \"" + example + "\"");
                }
            }
            for (String refused : List.of("", "0", "-4", "many")) {
                if (DialogText.goal(refused, kind).isPresent()) {
                    wrong.add("the calculator's goal in " + kind + " takes \"" + refused + "\"");
                }
            }
        }
        for (String example : WhatFits.TAG.examples()) {
            if (things.tag(example) == null) {
                wrong.add("no tag is called \"" + example + "\"");
            }
        }
        for (WhatFits fits : WhatFits.values()) {
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                String words = language.getValue().getOrDefault(key(fits.line()), "");
                int places = words.split("%s", -1).length - 1;
                if (places != fits.examples().size()) {
                    wrong.add(fits + " in " + language.getKey() + " has " + places + " places for " + fits.examples().size() + " examples: \"" + words + "\"");
                }
            }
        }
        none(wrong);
        helper.assertTrue(boxes > 30, "only " + boxes + " boxes were asked");
        helper.succeed();
    }

    // ------------------------------------------------------------------ where a click counts

    /**
     * Whatever a click means something on in the pad's window is at least twelve pixels by twelve, inside the window or its
     * bay, and never two at once: every tab, with a mod's chemicals and without, and the list and the question under the
     * label's box. The screen has no other place to press ({@code LogicPadMenu.targetAt}), slots excepted.
     */
    @GameTest(template = EMPTY)
    public static void everyClickTargetOfThePadWindowIsAtLeastTwelveByTwelve(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        java.util.Set<LogicPadMenu.Part> seen = java.util.EnumSet.noneOf(LogicPadMenu.Part.class);
        for (boolean chemicals : new boolean[] {false, true}) {
            for (TransferKind open : LogicPadMenu.tabs(chemicals)) {
                List<MachineLayout.Box> boxes = new ArrayList<>();
                for (LogicPadMenu.Target target : LogicPadMenu.targets(open, chemicals)) {
                    seen.add(target.part());
                    boxes.add(target.box());
                }
                pressable(wrong, "the " + open + " tab", boxes);
            }
        }
        List<MachineLayout.Box> rows = new ArrayList<>();
        for (int row = 0; row < LogicPadMenu.LABEL_ROWS; row++) {
            rows.add(LogicPadMenu.labelRow(row));
            rows.add(LogicPadMenu.labelBin(row));
        }
        pressable(wrong, "the label's list", rows);
        pressable(wrong, "the label's question", List.of(LogicPadMenu.LABEL_PULL_BUTTON, LogicPadMenu.LABEL_PUSH_BUTTON));
        none(wrong);
        helper.assertValueEqual(seen, java.util.EnumSet.allOf(LogicPadMenu.Part.class), "the parts of the window that were asked");
        helper.succeed();
    }

    /**
     * Whatever hands a setup to one pad or to many says, in every language and before the press, that what they lack for it
     * comes out of the inventory: both answers to a known label's question, the Import tab and both keys of the Config
     * Card's question. "Push mine to it" fitted every pad of the label and said nothing before or after. An import fits the
     * other pads of its label too, and says that as well.
     */
    @GameTest(template = "empty")
    public static void whatFitsPadsOutOfTheInventorySaysSoBefore(GameTestHelper helper) {
        Map<String, List<Component>> presses = new LinkedHashMap<>();
        presses.put("Take its settings", LogicPadMenu.labelAnswer(false));
        presses.put("Push mine to it", LogicPadMenu.labelAnswer(true));
        presses.put("Import", LogicPadMenu.importTooltip());
        for (int place : new int[] {DialogText.APPLY_THIS, DialogText.APPLY_FLOOD}) {
            DialogText.Key key = DialogText.applyKeys().get(place);
            presses.put(key.box().name(), key.hint() == null ? List.of() : List.of(key.hint()));
        }
        List<String> wrong = new ArrayList<>();
        Map<String, String> inventory = Map.of("en_us", "inventory", "de_de", "Inventar");
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        languages.forEach((language, lines) -> presses.forEach((press, tooltip) -> {
            List<String> said = tooltip.stream().map(line -> lines.getOrDefault(key(line), "")).toList();
            if (said.stream().anyMatch(line -> line.isBlank() || TextWidth.width(line) > StatusHelpTests.LONGEST)
                    || said.stream().noneMatch(line -> line.contains(inventory.getOrDefault(language, "?")))) {
                wrong.add(language + ": \"" + press + "\" does not say what it takes: " + said);
            }
            if (press.equals("Import") && said.stream().noneMatch(line -> line.toLowerCase(Locale.ROOT).contains("label"))) {
                wrong.add(language + ": \"Import\" does not say that it fits the other pads of its label: " + said);
            }
        }));
        helper.assertTrue(languages.size() >= 2, "both languages are read");
        none(wrong);
        helper.succeed();
    }

    private static void pressable(List<String> wrong, String where, List<MachineLayout.Box> boxes) {
        for (MachineLayout.Box box : boxes) {
            if (box.width() < 12 || box.height() < 12) {
                wrong.add(where + ": " + box + " is under twelve by twelve pixels");
            }
            if (box.x() < 0 || box.y() < 0 || box.x() + box.width() > LogicPadMenu.WIDTH + LogicPadMenu.BAY_WIDTH || box.y() + box.height() > LogicPadMenu.HEIGHT) {
                wrong.add(where + ": " + box + " leaves the window");
            }
            for (MachineLayout.Box other : boxes) {
                if (other != box && overlap(box, other)) {
                    wrong.add(where + ": " + box + " and " + other + " are hit by one click");
                }
            }
        }
    }

    private static boolean overlap(MachineLayout.Box one, MachineLayout.Box other) {
        return one.x() < other.x() + other.width() && other.x() < one.x() + one.width()
                && one.y() < other.y() + other.height() && other.y() < one.y() + one.height();
    }

    // ------------------------------------------------------------------ what a window answers

    /** What a press came to is said in the window for three seconds, and over the hotbar only where no window can say it. */
    @GameTest(template = PLATFORM)
    public static void anAnswerIsSaidInTheWindowForThreeSeconds(GameTestHelper helper) {
        ServerPlayer player = byThePad(helper);
        rightClick(helper, player, SOURCE_PAD, false);
        LogicPadMenu pad = padWindow(helper, player);
        helper.assertValueEqual(pad.answer(), WindowAnswer.NONE, "what a fresh window says");
        pad.importText("no pad's settings");
        helper.assertValueEqual(pad.answer(), WindowAnswer.IMPORT_BAD, "what the window says to a text that is none");
        pad.importText(PadSnapshot.of(face(helper, SOURCE_PAD)).toText());
        helper.assertValueEqual(pad.answer(), WindowAnswer.IMPORTED, "what the window says to one that is");
        pad.clickMenuButton(player, LogicPadMenu.BUTTON_EXPORT);
        helper.assertValueEqual(pad.answer(), WindowAnswer.EXPORTED, "what the window says to Export");
        helper.assertTrue(heard(player).stream().noneMatch(key -> key.contains(".link.")), "and over the hotbar behind it: " + heard(player));

        ServerPlayer bystander = testPlayer(helper, "no_window");
        List<String> wrong = new ArrayList<>();
        for (WindowAnswer answer : PadWindowTests.answers()) {
            WindowAnswer.tell(bystander, answer);
            String key = key(answer.whole());
            if (!heard(bystander).contains(key)) {
                wrong.add(answer + " is said nowhere without a window");
            }
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                if (!language.getValue().containsKey(key)) {
                    wrong.add(key + " is no line in " + language.getKey());
                }
            }
        }
        none(wrong);
        helper.runAfterDelay(WindowAnswer.TICKS - 5, () -> helper.assertValueEqual(pad.answer(), WindowAnswer.EXPORTED, "just before three seconds are over"));
        helper.runAfterDelay(WindowAnswer.TICKS + 1, () -> {
            helper.assertValueEqual(pad.answer(), WindowAnswer.NONE, "after three seconds");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ in the world

    /** What is said of a pad one looks at stays short however much it is set to do, and counts what it leaves out. */
    @GameTest(template = PLATFORM)
    public static void aPadOneLooksAtIsToldInSixLinesAndHowManyMore(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.SOUTH);
        if (!(helper.getBlockEntity(SOURCE_PAD) instanceof LogicPadBlockEntity block)) {
            throw new GameTestAssertException("the rig: no pad block");
        }
        for (int each = 0; each <= 9; each++) {
            PadSummary summary = PadSummary.of(block, player);
            int said = summary.pads().stream().mapToInt(pad -> pad.lines().size()).sum();
            helper.assertValueEqual(summary.pads().size(), 2, "pads named, with " + each + " links set");
            helper.assertValueEqual(said, Math.min(each, 6), "lines of links with " + each + " set");
            helper.assertValueEqual(summary.more(), Math.max(0, each - 6), "links left out with " + each + " set");
            // On the two pads in turn, so that the limit is the block's and not each pad's.
            face(helper, SOURCE_PAD, each % 2 == 0 ? Direction.NORTH : Direction.SOUTH).link(each, TransferKind.ITEM).setRole(true, false);
        }
        helper.succeed();
    }

    /** Nobody but who a network lets in is told its name, or what a pad on it does. */
    @GameTest(template = PLATFORM)
    public static void aStrangerWhoLooksAtAPadIsToldOnlyThatItIsNotTheirs(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "looks_owner");
        ServerPlayer stranger = testPlayer(helper, "looks_stranger");
        barrel(helper, SOURCE);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.SOUTH);
        if (!(helper.getBlockEntity(SOURCE_PAD) instanceof LogicPadBlockEntity block)) {
            throw new GameTestAssertException("the rig: no pad block");
        }
        PadFace mine = face(helper, SOURCE_PAD, Direction.SOUTH);
        mine.link(3, TransferKind.ITEM).setRole(true, false);
        manager(helper).join(mine, manager(helper).create("Mine alone", helper.getLevel().dimension(), owner));
        for (ServerPlayer player : List.of(owner, stranger)) {
            boolean let = player == owner;
            for (PadSummary.Pad pad : PadSummary.of(block, player).pads()) {
                boolean foreign = pad.face() == Direction.SOUTH && !let;
                String who = (let ? "the owner" : "a stranger") + " looking at the pad that faces " + pad.face();
                helper.assertValueEqual(pad.foreign(), foreign, who + ": told that it is not their network");
                helper.assertValueEqual(String.valueOf(pad.network()), pad.face() == Direction.SOUTH && let ? "Mine alone" : "null", who + ": the network's name");
                helper.assertValueEqual(pad.lines().size(), pad.face() == Direction.SOUTH && let ? 1 : 0, who + ": lines of what it does");
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** The key a line is asked for by, or its words where it is no line of a language file. */
    static String key(Component text) {
        return text.getContents() instanceof TranslatableContents said ? said.getKey() : text.getString();
    }

    /**
     * Nor puts one anything into it with a crouch and an upgrade in hand: the item goes to the machine without a window,
     * and a stranger's Energy Upgrades went into a private injector.
     */
    @GameTest(template = PLATFORM)
    public static void aStrangerFitsNothingIntoAnInjector(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "fits_owner");
        ServerPlayer stranger = testPlayer(helper, "fits_stranger");
        LinkNetworkManager manager = manager(helper);
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = LogicPadTests.injector(helper);
        manager.joinInjector(injector, manager.create("Mine alone", helper.getLevel().dimension(), owner));
        List<String> wrong = new ArrayList<>();
        int fitted = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof UpgradeItem || item instanceof TierUpgradeItem)) {
                continue;
            }
            stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            rightClick(helper, stranger, LogicPadTests.INJECTOR, true);
            if (stranger.getMainHandItem().isEmpty()) {
                wrong.add(BuiltInRegistries.ITEM.getKey(item).getPath());
            }
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            rightClick(helper, owner, LogicPadTests.INJECTOR, true);
            fitted += owner.getMainHandItem().isEmpty() ? 1 : 0;
        }
        helper.assertTrue(wrong.isEmpty(), "a stranger fitted into somebody else's injector: " + wrong);
        helper.assertTrue(fitted > 0, "the rig: its owner fits something into it");
        helper.succeed();
    }
}
