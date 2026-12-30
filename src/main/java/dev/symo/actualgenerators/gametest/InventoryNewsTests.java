package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.menu.InventoryNewsText;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.InventoryNewsPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.forgetNews;
import static dev.symo.actualgenerators.gametest.LogicPadTests.inventoryNews;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.PadColourTests.none;
import static dev.symo.actualgenerators.gametest.PadLabelFilterTests.window;

/**
 * Whatever takes something out of a player's inventory without that player's own hand, as a label
 * or the Config Card does, says what and how many, once a press, and so does what brings something
 * back. What is told is held against what the inventory really has less and more of.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class InventoryNewsTests {
    private static final String PLATFORM = "platform";
    private static final String LABEL = "feed";
    private static final BlockPos FAR_PAD = new BlockPos(4, 1, 2);
    private static final int BAG = 9;

    private InventoryNewsTests() {
    }

    // ------------------------------------------------------------------ every press

    /** One press on three pads that wear a label, the third of which lacks the label's Filter. */
    private final static class Press {
        private final GameTestHelper helper;
        private final ServerPlayer player;
        /** What the player's own hand put into a pad or took out of one, by the item: no news. */
        private final Map<Item, Integer> byHand = new java.util.HashMap<>();

        private Press(GameTestHelper helper, ServerPlayer player) {
            this.helper = helper;
            this.player = player;
        }

        private void bag(int slot, ItemStack stack) {
            player.getInventory().setItem(slot, stack);
        }

        private LogicPadMenu window(BlockPos pad) {
            return PadLabelFilterTests.window(helper, player, pad);
        }

        private void tierSlot(LogicPadMenu window) {
            for (Slot slot : window.slots) {
                if (slot instanceof LogicPadMenu.UpgradeSlot) {
                    window.clicked(slot.index, 0, ClickType.PICKUP, player);
                    window.broadcastChanges();
                    return;
                }
            }
        }

        private void fullBag() {
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
                }
            }
        }

        /** What the player has, on the cursor too. */
        private Map<Item, Integer> has() {
            Map<Item, Integer> has = new TreeMap<>(Comparator.comparing(Item::getDescriptionId));
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                count(has, inventory.getItem(slot), 1);
            }
            count(has, player.containerMenu.getCarried(), 1);
            return has;
        }

        private static void count(Map<Item, Integer> has, ItemStack stack, int way) {
            if (!stack.isEmpty()) {
                has.merge(stack.getItem(), stack.getCount() * way, Integer::sum);
                has.values().removeIf(count -> count == 0);
            }
        }
    }

    private static void press(GameTestHelper helper, List<String> wrong, String name, int expected, Consumer<Press> given, Consumer<Press> act) {
        ServerPlayer player = testPlayer(helper, "ag-news");
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        for (BlockPos pad : List.of(SOURCE_PAD, NEAR_PAD, FAR_PAD)) {
            // The press before this one left them set up.
            helper.setBlock(pad, Blocks.AIR);
        }
        PadLabelFilterTests.theLabelWithOnePadLacking(helper, player);
        player.getInventory().clearContent();
        Press press = new Press(helper, player);
        given.accept(press);
        InventoryNews.ofThePress(player).tell();
        forgetNews(player);
        Map<Item, Integer> before = press.has();
        act.accept(press);
        Map<Item, Integer> after = press.has();
        // The end of the tick, without waiting for it: the next press begins with these pads new.
        InventoryNews.ofThePress(player).tell();
        List<InventoryNewsPayload> news = inventoryNews(player);

        Map<Item, Integer> told = new TreeMap<>(Comparator.comparing(Item::getDescriptionId));
        for (InventoryNewsPayload each : news) {
            each.taken().kinds().forEach(kind -> told.merge(kind.item(), -kind.count(), Integer::sum));
            each.back().kinds().forEach(kind -> told.merge(kind.item(), kind.count(), Integer::sum));
        }
        Map<Item, Integer> moved = new TreeMap<>(Comparator.comparing(Item::getDescriptionId));
        after.forEach((item, count) -> moved.merge(item, count, Integer::sum));
        before.forEach((item, count) -> moved.merge(item, -count, Integer::sum));
        press.byHand.forEach((item, count) -> moved.merge(item, -count, Integer::sum));
        moved.values().removeIf(count -> count == 0);
        if (!told.equals(moved)) {
            wrong.add(name + ": the inventory has " + moved + " besides what the hand itself did, and the player is told " + told);
        }
        if (moved.values().stream().mapToInt(Math::abs).sum() != expected) {
            wrong.add("the rig: " + name + " moves " + moved + " and not " + expected + " things");
        }
        if (news.size() != (expected == 0 ? 0 : 1)) {
            wrong.add(name + ": told " + news.size() + " times");
        }
    }

    /** Every press of the pad's window, of a Config Card and of a tier in the hand that takes out of the inventory or puts back. */
    @GameTest(template = PLATFORM)
    public static void whateverIsTakenOutOfTheInventoryIsTold(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Item filter = ModItems.FILTER.get();
        Item gold = ModItems.GOLD_TIER_UPGRADE.get();

        press(helper, wrong, "a number changed, with one Filter owed", 1, on -> on.bag(BAG, new ItemStack(filter, 5)),
                on -> on.window(SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5));
        press(helper, wrong, "a number changed, with one owed and none to give", 0, on -> {
        }, on -> on.window(SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5));
        press(helper, wrong, "a number changed in creative, with one owed", 1, on -> {
            on.bag(BAG, new ItemStack(filter, 5));
            on.player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        }, on -> on.window(SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5));
        press(helper, wrong, "the label's settings taken", 1, on -> {
            on.window(FAR_PAD).setLabel("", false);
            on.bag(BAG, new ItemStack(filter, 5));
        }, on -> on.window(FAR_PAD).setLabel(LABEL, false));
        press(helper, wrong, "a pad's settings put on the label", 1, on -> {
            on.window(NEAR_PAD).setLabel("", false);
            on.bag(BAG, new ItemStack(filter, 5));
        }, on -> on.window(NEAR_PAD).setLabel(LABEL, true));
        press(helper, wrong, "settings imported", 1, on -> on.bag(BAG, new ItemStack(filter, 5)),
                on -> on.window(FAR_PAD).importText(PadSnapshot.of(face(helper, SOURCE_PAD)).toText()));
        press(helper, wrong, "a Config Card used on one pad", 1, on -> {
            PadLabelFilterTests.holdACardOf(helper, on.player, SOURCE_PAD);
            on.bag(BAG, new ItemStack(filter, 5));
        }, on -> ConfigCardItem.applyPad(on.player, helper.absolutePos(FAR_PAD), Direction.NORTH, false));
        press(helper, wrong, "a Config Card with a tier used on two pads side by side that have another", 4, on -> {
            fit(helper, SOURCE_PAD, MachineTier.GOLD);
            PadLabelFilterTests.holdACardOf(helper, on.player, SOURCE_PAD);
            fit(helper, SOURCE_PAD, MachineTier.IRON);
            fit(helper, NEAR_PAD, MachineTier.IRON);
            on.bag(BAG, new ItemStack(gold, 5));
        }, on -> ConfigCardItem.applyPad(on.player, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true));
        press(helper, wrong, "a tier put into the slot by hand", 2, on -> on.window(SOURCE_PAD).setCarried(new ItemStack(gold, 5)), on -> {
            on.byHand.put(gold, -1);
            on.tierSlot((LogicPadMenu) on.player.containerMenu);
        });
        press(helper, wrong, "a tier used on the pad", 2, on -> {
            on.window(SOURCE_PAD);
            on.player.closeContainer();
            on.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(gold, 5));
        }, on -> {
            on.byHand.put(gold, -1);
            LogicPadTests.rightClick(helper, on.player, SOURCE_PAD, true);
            on.player.setShiftKeyDown(false);
        });
        Consumer<Press> allGold = on -> {
            on.window(SOURCE_PAD).setCarried(new ItemStack(gold, 3));
            on.tierSlot((LogicPadMenu) on.player.containerMenu);
            on.player.containerMenu.setCarried(ItemStack.EMPTY);
        };
        press(helper, wrong, "a tier taken out by hand", 2, allGold, on -> {
            on.byHand.put(gold, 1);
            on.tierSlot(on.window(SOURCE_PAD));
        });
        press(helper, wrong, "a pad reset", 2, allGold, on -> on.window(SOURCE_PAD).clickMenuButton(on.player, LogicPadMenu.BUTTON_RESET));
        press(helper, wrong, "the label taken off", 0, allGold, on -> on.window(SOURCE_PAD).setLabel("", false));
        press(helper, wrong, "a number changed with nothing owed", 0, on -> {
            on.bag(BAG, new ItemStack(filter, 5));
            on.window(SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 5);
        }, on -> on.window(SOURCE_PAD).setNumber(LogicPadMenu.FIELD_KEEP_IN, 6));
        none(wrong);
        helper.succeed();
    }

    private static void fit(GameTestHelper helper, BlockPos pad, MachineTier tier) {
        face(helper, pad).upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, PadLabelTierTests.stack(tier, 1));
    }

    /** What has no room in a bag is still in the stack, in creative too, where the game empties a stack it has no room for. */
    @GameTest(template = "empty")
    public static void whatHasNoRoomIsStillInTheStack(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            for (int room : new int[] {0, 10}) {
                ServerPlayer player = testPlayer(helper);
                player.setGameMode(mode);
                for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                    player.getInventory().setItem(slot, new ItemStack(Items.DIRT, slot == 0 ? 64 - room : 64));
                }
                ItemStack dirt = new ItemStack(Items.DIRT, 40);
                new InventoryNews(player).put(dirt);
                helper.assertValueEqual(dirt.getCount(), 40 - room, "of 40 dirt put into a bag with room for " + room + " in " + mode.getName() + ", what is left over");
            }
        }
        helper.succeed();
    }

    /** What has no room is not said to be back in the inventory, and one an anvil named is told by that name. */
    @GameTest(template = PLATFORM)
    public static void whatFindsNoRoomIsToldToLieOnTheGround(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-news");
        Press press = new Press(helper, player);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 62));
        press.fullBag();
        InventoryNews news = InventoryNews.ofThePress(player);
        news.giveBack(new ItemStack(Items.IRON_INGOT, 5));
        news.tell();
        helper.assertValueEqual(inventoryNews(player).size(), 1, "times it was told");
        InventoryNewsPayload told = inventoryNews(player).getFirst();
        helper.assertValueEqual(told.back(), new InventoryNewsPayload.Told(List.of(new InventoryNewsPayload.Kind(Items.IRON_INGOT, "", 2)), 0), "back in the inventory");
        helper.assertValueEqual(told.fell(), 3, "told to lie on the ground");

        ItemStack named = new ItemStack(Items.IRON_INGOT, 4);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("My ingots".repeat(20)));
        player.getInventory().clearContent();
        player.getInventory().setItem(0, named.copy());
        news.take(stack -> stack.is(Items.IRON_INGOT), 1);
        news.tell();
        InventoryNewsPayload.Kind kind = inventoryNews(player).getLast().taken().kinds().getFirst();
        helper.assertTrue(kind.name().startsWith("My ingots") && kind.name().length() == 50, "a name no anvil lets be is cut, not sent whole: " + kind.name());
        helper.succeed();
    }

    /** What is taken and given back in one press is no news, two presses in one tick are one message, and it comes by itself. */
    @GameTest(template = PLATFORM)
    public static void aPressIsToldOnceWhenItsTickIsOver(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-news");
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        InventoryNews.ofThePress(player).take(stack -> stack.is(Items.IRON_INGOT), 4);
        InventoryNews.ofThePress(player).giveBack(new ItemStack(Items.IRON_INGOT, 1));
        InventoryNews.ofThePress(player).giveBack(new ItemStack(Items.IRON_INGOT, 1));
        ServerPlayer other = testPlayer(helper, "ag-other");
        other.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        InventoryNews.ofThePress(other).giveBack(InventoryNews.ofThePress(other).take(stack -> stack.is(Items.IRON_INGOT), 4));
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(inventoryNews(player), List.of(new InventoryNewsPayload(
                    new InventoryNewsPayload.Told(List.of(new InventoryNewsPayload.Kind(Items.IRON_INGOT, "", 2)), 0),
                    new InventoryNewsPayload.Told(List.of(), 0), 0)), "what the player was told two ticks later");
            helper.assertValueEqual(inventoryNews(other), List.of(), "what somebody was told who has all back");
            helper.succeed();
        });
    }

    /** A run over a row of machines, which takes ticks: one message at its end for all it placed, one for all it took off. */
    @GameTest(template = "arena")
    public static void aRunIsToldOnceAtItsEnd(GameTestHelper helper) {
        PadAreaTests.row(helper);
        ServerPlayer player = PadAreaTests.withACard(helper);
        PadAreaTests.give(player, ModItems.LOGIC_PAD.get(), 6);
        PadAreaTests.give(player, ModItems.FILTER.get(), 7);
        PadAreaTests.overTheRow(helper, player);
        PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(PadRun.of(player) == null, "the rig: the run is over");
                    helper.assertValueEqual(inventoryNews(player), List.of(news(true, 5, 5)), "what a run that placed five pads told");
                    forgetNews(player);
                    player.containerMenu.broadcastChanges();
                    PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_TAKE_OFF);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertValueEqual(inventoryNews(player), List.of(news(false, 5, 5)), "what a run that took them off told"))
                .thenSucceed();
    }

    private static InventoryNewsPayload news(boolean taken, int pads, int filters) {
        InventoryNewsPayload.Kind pad = new InventoryNewsPayload.Kind(ModItems.LOGIC_PAD.get(), "", pads);
        InventoryNewsPayload.Kind filter = new InventoryNewsPayload.Kind(ModItems.FILTER.get(), "", filters);
        // As many of one as of the other: whichever moved first, and a pad is emptied before it comes off.
        InventoryNewsPayload.Told some = new InventoryNewsPayload.Told(taken ? List.of(pad, filter) : List.of(filter, pad), 0);
        InventoryNewsPayload.Told nothing = new InventoryNewsPayload.Told(List.of(), 0);
        return taken ? new InventoryNewsPayload(some, nothing, 0) : new InventoryNewsPayload(nothing, some, 0);
    }

    // ------------------------------------------------------------------ the text over the hotbar

    /** The least a window of the game is wide and high, a usual one, and a wide one. */
    private static final int[] SCREENS = {320, 427, 640};
    private static final int LOWEST_SCREEN = 240;

    private static InventoryNewsPayload.Told told(List<Item> things, int count, int more) {
        return new InventoryNewsPayload.Told(things.stream().map(item -> new InventoryNewsPayload.Kind(item, "", count)).toList(), more);
    }

    /**
     * On every screen, in every language, whatever it has to say at once: two lines at most, each whole on the screen, and
     * what it has no room for is counted. Only where one line says all three things may a name of ours be cut.
     */
    @GameTest(template = "empty")
    public static void theMessageIsTwoLinesThatFitTheSmallestScreen(GameTestHelper helper) {
        List<Item> things = List.of(ModItems.LOGIC_PAD.get(), ModItems.FILTER.get(), ModItems.IRON_TIER_UPGRADE.get(), ModItems.GOLD_TIER_UPGRADE.get(),
                ModItems.DIAMOND_TIER_UPGRADE.get(), ModItems.NETHERITE_TIER_UPGRADE.get());
        InventoryNewsPayload.Told nothing = told(List.of(), 0, 0);
        Map<String, String> failures = new TreeMap<>();
        int[] measured = {0};
        MachineWindowText.languages().forEach((language, lang) -> {
            for (int screen : SCREENS) {
                for (int from = 0; from < things.size(); from++) {
                    List<Item> kinds = new ArrayList<>(things.subList(from, things.size()));
                    kinds.addAll(things.subList(0, from));
                    for (int count : new int[] {1, 2_048}) {
                        for (int more : new int[] {0, 28}) {
                            InventoryNewsPayload.Told some = told(kinds, count, more);
                            for (InventoryNewsPayload news : List.of(new InventoryNewsPayload(some, nothing, 0), new InventoryNewsPayload(nothing, some, 0),
                                    new InventoryNewsPayload(some, some, 0), new InventoryNewsPayload(some, nothing, count), new InventoryNewsPayload(nothing, some, count),
                                    new InventoryNewsPayload(nothing, nothing, count), new InventoryNewsPayload(some, some, count))) {
                                boolean allThree = !news.taken().kinds().isEmpty() && !news.back().kinds().isEmpty() && news.fell() > 0;
                                List<PadWindowText.Line> lines = InventoryNewsText.lines(news, screen);
                                PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language, lang, lines.stream().map(PadWindowText.Line::box).toList(),
                                        failures, measured);
                                String where = "on a screen " + screen + " wide";
                                if (lines.isEmpty() || lines.size() > 2) {
                                    failures.putIfAbsent("lines", where + " it has " + lines.size() + " lines for " + news);
                                }
                                int named = 0;
                                for (PadWindowText.Line line : lines) {
                                    check.fitsAsWritten(line.box().name() + " " + where, line);
                                    Component text = line.fit(check.written);
                                    if (!line.box().fitsInWindow(screen, InventoryNewsText.height(2))) {
                                        failures.putIfAbsent("edge", line.box() + " lies over the edge " + where);
                                    }
                                    if (!allThree && TextWidth.asWritten(text, lang).contains(PadWindowText.CUT)) {
                                        failures.putIfAbsent("cut " + language, where + " a name of ours is cut: " + TextWidth.asWritten(text, lang));
                                    }
                                    named += counted(text);
                                }
                                int all = (kinds.size() + more) * ((news.taken().kinds().isEmpty() ? 0 : 1) + (news.back().kinds().isEmpty() ? 0 : 1));
                                if (named != all) {
                                    failures.putIfAbsent("counted " + language, where + " it names or counts " + named + " kinds of " + all);
                                }
                            }
                        }
                    }
                }
            }
        });
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the message", failures));
        }
        helper.assertTrue(measured[0] > 1_500, "every line was measured: " + measured[0]);

        Map<String, String> english = MachineWindowText.languages().get("en_us");
        InventoryNewsPayload shown = new InventoryNewsPayload(new InventoryNewsPayload.Told(List.of(
                new InventoryNewsPayload.Kind(ModItems.DIAMOND_TIER_UPGRADE.get(), "", 4), new InventoryNewsPayload.Kind(ModItems.FILTER.get(), "", 2)), 0), nothing, 0);
        helper.assertValueEqual(says(shown, 320, english), List.of("Taken from your inventory:", "4x Diamond Tier Upgrade, 2x Filter"), "what a tier and a Filter taken say");
        helper.assertValueEqual(says(new InventoryNewsPayload(shown.taken(), told(List.of(ModItems.FILTER.get()), 3, 0), 3), 640, english),
                List.of("Taken from your inventory: 4x Diamond Tier Upgrade, 2x Filter", "Back in your inventory: 3x Filter, 3 on the ground"), "what all three say on a wide screen");
        helper.assertValueEqual(says(new InventoryNewsPayload(told(List.of(ModItems.GOLD_TIER_UPGRADE.get()), 12, 0), told(List.of(ModItems.IRON_TIER_UPGRADE.get()), 12, 0), 0), 320, english),
                List.of("Taken from your inventory: 12x Gold Tier Upgrade", "Back in your inventory: 12x Iron Tier Upgrade"), "what a swapped tier says on the smallest screen");
        InventoryNewsPayload named = new InventoryNewsPayload(new InventoryNewsPayload.Told(List.of(new InventoryNewsPayload.Kind(Items.STICK, "W".repeat(50), 64)), 5),
                nothing, 9);
        List<String> cut = says(named, 320, english);
        helper.assertTrue(cut.getFirst().endsWith("..., +5 more") && TextWidth.width(cut.getFirst()) <= 320, "a name longer than the screen is cut, and the rest still counted: " + cut);
        helper.succeed();
    }

    private static List<String> says(InventoryNewsPayload news, int screen, Map<String, String> lang) {
        return InventoryNewsText.lines(news, screen).stream()
                .map(line -> TextWidth.asWritten(line.fit(text -> TextWidth.width(TextWidth.asWritten(text, lang))), lang)).toList();
    }

    /** The kinds a line names, and those it only counts. */
    private static int counted(Component text) {
        int found = 0;
        if (text.getContents() instanceof TranslatableContents says) {
            if (says.getKey().endsWith("inventory.kind")) {
                found++;
            } else if (says.getKey().endsWith("inventory.more")) {
                found += Integer.parseInt(((Component) says.getArgs()[0]).getString());
            }
        }
        for (Component part : text.getSiblings()) {
            found += counted(part);
        }
        return found;
    }

    /** It never lies on the game's own line over the hotbar, however many hearts there are, and it reads over any window. */
    @GameTest(template = "empty")
    public static void theMessageStandsOverTheGamesOwnLineAndReads(GameTestHelper helper) {
        for (int screen = LOWEST_SCREEN; screen <= 1_080; screen += 60) {
            for (int hearts = 39; hearts <= 109; hearts += 10) {
                for (int lines = 1; lines <= 2; lines++) {
                    int from = InventoryNewsText.top(screen, hearts, lines) - InventoryNewsText.STRIP;
                    // The game's own strip reaches two over its letters.
                    int own = InventoryNewsText.ownLine(screen, hearts) - 2;
                    helper.assertTrue(from >= 0 && from + InventoryNewsText.height(lines) == own, lines + " lines on a screen " + screen + " high with " + hearts
                            + " of hearts lie from " + from + " to " + (from + InventoryNewsText.height(lines)) + ", the game's own line from " + own);
                }
            }
        }
        InventoryNewsPayload.Told some = told(List.of(ModItems.FILTER.get()), 1, 1);
        List<Integer> inks = new ArrayList<>();
        for (InventoryNewsPayload news : List.of(new InventoryNewsPayload(some, some, 1), new InventoryNewsPayload(some, told(List.of(), 0, 0), 1))) {
            InventoryNewsText.lines(news, 640).forEach(line -> inks(line.fit(text -> 0), line.tone().colour, inks));
        }
        helper.assertTrue(inks.stream().distinct().count() == 3, "the rig: grey, white and red are asked, " + inks);
        for (int window : new int[] {GAME_WINDOW, WindowColours.PANEL, WindowColours.HULL, WindowColours.KEY_LIGHT}) {
            int ground = WindowColours.towards(window, WindowColours.OVER_A_WINDOW, (WindowColours.OVER_A_WINDOW >>> 24) / 255.0F);
            for (int ink : inks) {
                double reads = WindowColours.contrast(ink, ground);
                helper.assertTrue(reads >= WindowColours.WORDS, "the colour " + Integer.toHexString(ink) + " is only " + reads + " to 1 over a window "
                        + Integer.toHexString(window));
            }
        }
        helper.succeed();
    }

    /** The light grey the game's own windows are made of. */
    private static final int GAME_WINDOW = 0xFFC6C6C6;

    private static void inks(Component text, int otherwise, List<Integer> found) {
        int ink = text.getStyle().getColor() == null ? otherwise : text.getStyle().getColor().getValue();
        if (text.getContents() instanceof TranslatableContents) {
            found.add(ink);
        }
        text.getSiblings().forEach(part -> inks(part, ink, found));
    }

    /** A new message is there at once in the place of the one before, for its own four seconds, and then nothing is. */
    @GameTest(template = "empty")
    public static void aNewMessageTakesThePlaceOfTheOneBefore(GameTestHelper helper) {
        InventoryNewsText.Shown shown = new InventoryNewsText.Shown();
        helper.assertTrue(shown.at(0, 1) == null, "nothing is shown before anything was said");
        InventoryNewsPayload first = news(true, 1, 1);
        InventoryNewsPayload second = news(false, 2, 2);
        shown.say(first, 1_000);
        helper.assertTrue(shown.at(1_000, 1) == first, "the message is there at once");
        shown.say(second, 4_000);
        helper.assertTrue(shown.at(4_000, 1) == second, "the new message is there and the old one gone");
        helper.assertTrue(shown.at(7_999, 1) == second, "the new message has its own four seconds");
        helper.assertTrue(shown.at(8_000, 1) == null, "after four seconds it is gone");
        shown.say(first, 10_000);
        helper.assertTrue(shown.at(17_999, 2) == first && shown.at(18_000, 2) == null, "who has the game's messages stay twice as long has this one so too");
        helper.succeed();
    }
}
