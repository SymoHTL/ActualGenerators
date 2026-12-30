package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.PadColourTests.none;
import static dev.symo.actualgenerators.gametest.PadWindowTests.inside;
import static dev.symo.actualgenerators.gametest.PadWindowTests.window;

/**
 * The cards of the pad's window, In, Push and Out: each with its own numbers, a head that
 * says what it moves or why it does not, and nothing to press on one that is off.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PadCardTests {
    private static final String PLATFORM = "platform";
    private static final BlockPos THIRD = new BlockPos(3, 1, 1);
    private static final BlockPos THIRD_PAD = new BlockPos(3, 1, 2);
    private static final BlockPos FOURTH = new BlockPos(4, 1, 1);
    private static final BlockPos FOURTH_PAD = new BlockPos(4, 1, 2);

    private PadCardTests() {
    }

    // ------------------------------------------------------------------ each card's own

    /**
     * In and Out have a Keep each, Out and Push a spread each: one set in the window leaves the other as it was,
     * whichever way it is set, and all four come over with a label, a Config Card and the clipboard.
     */
    @GameTest(template = PLATFORM)
    public static void eachCardHasAKeepAndASpreadOfItsOwn(GameTestHelper helper) {
        for (BlockPos pos : List.of(SOURCE, NEAR, THIRD, FOURTH)) {
            barrel(helper, pos);
        }
        linkAll(helper, SOURCE_PAD, NEAR_PAD);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu window = window(helper, player, SOURCE_PAD);
        PadChannel link = items(helper, SOURCE_PAD);

        window.setNumber(LogicPadMenu.FIELD_KEEP_IN, 7);
        own(helper, link, window, 7, 0, Distribution.NEAREST_FIRST, Distribution.NEAREST_FIRST, "7 typed on In");
        window.setNumber(LogicPadMenu.FIELD_KEEP_OUT, 20);
        own(helper, link, window, 7, 20, Distribution.NEAREST_FIRST, Distribution.NEAREST_FIRST, "20 typed on Out");
        window.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_KEEP_IN, 1, true));
        own(helper, link, window, 15, 20, Distribution.NEAREST_FIRST, Distribution.NEAREST_FIRST, "In's plus pressed by eight");
        window.clickMenuButton(player, LogicPadMenu.nudgeButton(LogicPadMenu.FIELD_KEEP_OUT, 0, false));
        own(helper, link, window, 15, 19, Distribution.NEAREST_FIRST, Distribution.NEAREST_FIRST, "Out's minus pressed");
        window.clickMenuButton(player, LogicPadMenu.spreadPress(PadAction.OUT, false));
        own(helper, link, window, 15, 19, Distribution.NEAREST_FIRST.next(), Distribution.NEAREST_FIRST, "Out's spread pressed");
        window.clickMenuButton(player, LogicPadMenu.spreadPress(PadAction.PUSH, true));
        Distribution out = Distribution.NEAREST_FIRST.next();
        Distribution push = Distribution.NEAREST_FIRST.previous();
        own(helper, link, window, 15, 19, out, push, "Push's spread pressed with the right button");

        window.setLabel("own", true);
        LogicPadMenu labelled = window(helper, player, NEAR_PAD);
        labelled.setLabel("own", false);
        own(helper, items(helper, NEAR_PAD), labelled, 15, 19, out, push, "taken over with a label");

        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, player, SOURCE_PAD, true);
        ConfigCardItem.applyPad(player, helper.absolutePos(THIRD_PAD), Direction.NORTH, false);
        own(helper, items(helper, THIRD_PAD), window(helper, player, THIRD_PAD), 15, 19, out, push, "written by a Config Card");

        LogicPadMenu last = window(helper, player, FOURTH_PAD);
        last.importText(PadSnapshot.of(face(helper, SOURCE_PAD)).toText());
        own(helper, items(helper, FOURTH_PAD), last, 15, 19, out, push, "read from the clipboard");
        helper.succeed();
    }

    private static void own(GameTestHelper helper, PadChannel link, LogicPadMenu window, int keepIn, int keepOut, Distribution out,
                            Distribution push, String after) {
        String pad = link.keep(PadAction.IN) + ", " + link.keep(PadAction.OUT) + ", " + link.distribution(PadAction.OUT) + ", " + link.distribution(PadAction.PUSH);
        String wanted = keepIn + ", " + keepOut + ", " + out + ", " + push;
        helper.assertValueEqual(pad, wanted, "Keep of In and of Out, spread of Out and of Push, " + after);
        helper.assertValueEqual(window.fieldValueOf(LogicPadMenu.FIELD_KEEP_IN) + ", " + window.fieldValueOf(LogicPadMenu.FIELD_KEEP_OUT) + ", "
                + window.spread(PadAction.OUT) + ", " + window.spread(PadAction.PUSH), wanted, "the same in the window, " + after);
    }

    // ------------------------------------------------------------------ what is there

    /**
     * A card that is off has its head to press and nothing else, one that is on has all of its settings: on every tab, for
     * every set of cards. What is there answers in its middle, lies on something the window draws, and a card that is off
     * says what it does.
     */
    @GameTest(template = PLATFORM)
    public static void aCardThatIsOffHasNothingToPressButItsHead(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu menu = window(helper, player, SOURCE_PAD);
        List<String> wrong = new ArrayList<>();
        int settings = 0;
        for (TransferKind kind : LogicPadMenu.tabs()) {
            menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            for (int press = 0; press < 8; press++) {
                // One switch a round: In, Out, In, Push, In, Out, In, and with none on before that.
                if (press > 0) {
                    menu.clickMenuButton(player, LogicPadMenu.rolePress(PadAction.byOrdinal(Integer.numberOfTrailingZeros(press))));
                }
                String where = kind + " after " + press + " switches: ";
                List<MachineLayout.Box> chrome = menu.chrome();
                for (LogicPadMenu.Target target : LogicPadMenu.targets(kind, LogicPadMenu.tabs().contains(TransferKind.CHEMICAL))) {
                    PadAction card = cardOf(target);
                    boolean there = card == null || menu.roleOn(card) && switch (target.part()) {
                        case MINUS -> menu.canNudge(target.which(), false);
                        case PLUS -> menu.canNudge(target.which(), true);
                        default -> true;
                    };
                    settings += card != null && there ? 1 : 0;
                    MachineLayout.Box box = target.box();
                    LogicPadMenu.Target hit = menu.targetAt(box.x() + box.width() / 2.0, box.y() + box.height() / 2.0);
                    if (there ? hit != target : hit != null) {
                        wrong.add(where + box.name() + (there ? " is not there to press" : " is there to press"));
                    }
                    if (there && chrome.stream().noneMatch(drawn -> inside(box, drawn))) {
                        wrong.add(where + box.name() + " can be pressed and is not drawn");
                    }
                }
                for (PadAction action : PadAction.values()) {
                    PadCards.Card card = PadCards.of(kind).card(action);
                    if (card != null && chrome.contains(card.sentence()) == menu.roleOn(action)) {
                        wrong.add(where + action + (menu.roleOn(action) ? " is on and still says what it does" : " is off and does not say what it does"));
                    }
                }
            }
        }
        none(wrong);
        helper.assertTrue(settings > 150, "the rig: only " + settings + " settings were there");
        helper.succeed();
    }

    /** The card a target is a setting of, or null for what is there whatever is on. */
    private static PadAction cardOf(LogicPadMenu.Target target) {
        return switch (target.part()) {
            case REDSTONE, SPREAD -> PadAction.byOrdinal(target.which());
            case SOURCE -> PadAction.OUT;
            case MINUS, NUMBER, PLUS -> LogicPadMenu.cardOf(target.which());
            default -> null;
        };
    }

    // ------------------------------------------------------------------ what a head says

    /** A card that is on and moves nothing says why in its head, and what to do about it in the head's tooltip, in every language. */
    @GameTest(template = "field")
    public static void aCardThatMovesNothingSaysWhyAndWhatToDo(GameTestHelper helper) {
        barrel(helper, SOURCE);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu menu = window(helper, player, SOURCE_PAD);
        PadFace pad = face(helper, SOURCE_PAD);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        says(helper, menu, LogicPadMenu.Held.NO_NETWORK, "on no network");

        LinkNetworkManager manager = manager(helper);
        UUID network = manager.join(pad, null);
        says(helper, menu, null, "on a network");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
        says(helper, menu, LogicPadMenu.Held.PAUSED, "paused");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_PAUSE);
        pad.link(0, TransferKind.ITEM).setRedstoneMode(PadAction.IN, RedstoneMode.WITH_SIGNAL);
        says(helper, menu, LogicPadMenu.Held.NO_SIGNAL, "it wants a signal");
        helper.setBlock(SOURCE_PAD.above(), Blocks.REDSTONE_BLOCK);
        says(helper, menu, null, "it wants a signal and has one");
        pad.link(0, TransferKind.ITEM).setRedstoneMode(PadAction.IN, RedstoneMode.WITHOUT_SIGNAL);
        says(helper, menu, LogicPadMenu.Held.A_SIGNAL, "it wants none and has one");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        helper.assertTrue(menu.held(PadAction.IN) == null && menu.headFacts(PadAction.IN).isEmpty(), "a card that is off waits for nothing");

        // The network's other pads stand in the far corner, and it reaches from the middle of all of them.
        for (int x = 1; x <= 4; x++) {
            BlockPos far = new BlockPos(x, 1, 22);
            barrel(helper, far.north());
            pad(helper, far, Direction.NORTH);
            manager.join(face(helper, far), network);
        }
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_INSERT);
        pad.link(0, TransferKind.ITEM).setRedstoneMode(PadAction.IN, RedstoneMode.ALWAYS);
        says(helper, menu, LogicPadMenu.Held.TOO_FAR, "its network is out of reach");

        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            for (LogicPadMenu.Held held : LogicPadMenu.Held.values()) {
                for (Component said : List.of(held.whole(), held.whatToDo())) {
                    if (!language.getValue().containsKey(PadPressTests.key(said))) {
                        wrong.add(PadPressTests.key(said) + " is no line in " + language.getKey());
                    }
                }
            }
        }
        none(wrong);
        helper.succeed();
    }

    private static void says(GameTestHelper helper, LogicPadMenu menu, LogicPadMenu.Held held, String when) {
        menu.broadcastChanges();
        helper.assertValueEqual(String.valueOf(menu.held(PadAction.IN)), String.valueOf(held), "why In waits, " + when);
        PadWindowText.Line note = menu.noteLine(PadCards.of(menu.activeKind()).card(PadAction.IN), PadAction.IN);
        if (held != null) {
            helper.assertTrue(note != null && note.tone() == PadWindowText.Tone.WARN, "In's head says it in amber, " + when);
            helper.assertValueEqual(menu.headFacts(PadAction.IN), List.of(held.whole(), held.whatToDo()), "what the tooltip of In's head says, " + when);
        } else {
            helper.assertTrue(note == null || note.tone() != PadWindowText.Tone.WARN, "In's head gives no reason, " + when);
        }
    }

    /**
     * The head of each card says what went through it: every kind, by Out and by Push at the pad that sends and by In at the
     * one that takes both, over the seconds the network has been watched. Nothing is said before one second is over, and
     * once nothing has gone for as long as is looked back it is nothing.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void everyHeadSaysWhatWentThroughItsCard(GameTestHelper helper) {
        List<Pair> pairs = List.of(
                new Pair(TransferKind.ITEM, SOURCE, NEAR, 12, 5), new Pair(TransferKind.FLUID, THIRD, FOURTH, 700, 300),
                new Pair(TransferKind.ENERGY, SOURCE.above(), NEAR.above(), 900, 400), new Pair(TransferKind.CHEMICAL, THIRD.above(), FOURTH.above(), 600, 250));
        barrel(helper, SOURCE).setItem(0, new ItemStack(Items.IRON_INGOT, 12));
        barrel(helper, NEAR);
        behindAPad(helper, THIRD, new ForeignInventories.Tanks(10_000, new FluidStack(Fluids.WATER, 700)));
        behindAPad(helper, FOURTH, new ForeignInventories.Tanks(10_000, FluidStack.EMPTY));
        behindAPad(helper, SOURCE.above(), new ForeignInventories.Battery(10_000, 900, Integer.MAX_VALUE));
        behindAPad(helper, NEAR.above(), new ForeignInventories.Battery(10_000, 0, Integer.MAX_VALUE));
        behindAPad(helper, THIRD.above(), new ForeignInventories.Flasks(1, 10_000).with(0, ForeignInventories.GAS, 600));
        behindAPad(helper, FOURTH.above(), new ForeignInventories.Flasks(1, 10_000));
        linkAll(helper, pairs.stream().flatMap(pair -> List.of(pair.from.south(), pair.to.south()).stream()).toArray(BlockPos[]::new));
        ServerPlayer player = testPlayer(helper);
        List<LogicPadMenu> sending = new ArrayList<>();
        List<LogicPadMenu> taking = new ArrayList<>();
        for (Pair pair : pairs) {
            sending.add(opened(helper, player, pair.from.south(), pair));
            taking.add(opened(helper, player, pair.to.south(), pair));
        }
        LogicPadMenu first = sending.getFirst();
        NetworkLedger ledger = manager(helper).watch(face(helper, SOURCE_PAD).networkId());
        for (Pair pair : pairs) {
            PadFace door = face(helper, pair.from.south());
            PadChannel link = door.link(pair.channel(), pair.kind);
            link.setRole(false, true);
            link.setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            link.setPush(true);
            face(helper, pair.to.south()).link(pair.channel(), pair.kind).setRole(true, false);
            long pushed = switch (pair.kind) {
                case ITEM -> pair.pushed - door.pushItems(new ItemStack(Items.IRON_INGOT, pair.pushed), false).getCount();
                case FLUID -> door.pushFluid(new FluidStack(Fluids.WATER, pair.pushed), IFluidHandler.FluidAction.EXECUTE);
                case ENERGY -> door.pushEnergy(pair.pushed, false);
                case CHEMICAL -> door.pushChemical(ForeignInventories.GAS, pair.pushed, false);
                case REDSTONE -> 0;
            };
            helper.assertValueEqual(pushed, (long) pair.pushed, "the rig: what is pushed of " + pair.kind);
        }
        Runnable look = () -> {
            sending.forEach(LogicPadMenu::broadcastChanges);
            taking.forEach(LogicPadMenu::broadcastChanges);
        };
        look.run();
        helper.assertTrue(Float.isNaN(first.moved(PadAction.OUT)) && note(first, PadAction.OUT) == null, "a head says a number before a second is over");
        helper.startSequence()
                .thenExecuteFor(65, look)
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    for (int index = 0; index < pairs.size(); index++) {
                        Pair pair = pairs.get(index);
                        went(wrong, pair + ", Out", sending.get(index), PadAction.OUT, pair.sent, ledger);
                        went(wrong, pair + ", Push", sending.get(index), PadAction.PUSH, pair.pushed, ledger);
                        went(wrong, pair + ", In", taking.get(index), PadAction.IN, pair.sent + pair.pushed, ledger);
                    }
                    none(wrong);
                })
                .thenExecuteFor((NetworkLedger.KEPT + 1) * NetworkLedger.SECOND, look)
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    for (int index = 0; index < pairs.size(); index++) {
                        went(wrong, pairs.get(index) + ", Out, long after", sending.get(index), PadAction.OUT, 0, ledger);
                        went(wrong, pairs.get(index) + ", In, long after", taking.get(index), PadAction.IN, 0, ledger);
                    }
                    none(wrong);
                })
                .thenSucceed();
    }

    /** Two blocks with a kind of their own on a channel of its own: what the first has to send, and what is pushed in at its pad. */
    private record Pair(TransferKind kind, BlockPos from, BlockPos to, int sent, int pushed) {
        int channel() {
            return kind.ordinal();
        }

        @Override
        public String toString() {
            return kind.toString();
        }
    }

    /** The Config Card goes over 256 pads: the empty places round them counted as pads, and a wall of a hundred was left half done. */
    @GameTest(template = "field")
    public static void aPasteReachesAsManyPadsAsItSays(GameTestHelper helper) {
        List<BlockPos> wall = new ArrayList<>();
        for (int x = 2; x < 19; x++) {
            for (int y = 2; y < 19; y++) {
                BlockPos at = new BlockPos(x, y, 5);
                helper.setBlock(at.north(), Blocks.STONE);
                pad(helper, at, Direction.NORTH);
                wall.add(at);
            }
        }
        BlockPos middle = new BlockPos(10, 10, 5);
        face(helper, middle).setLabel("wall");
        ServerPlayer player = testPlayer(helper);
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(middle.south(2))));
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, middle)));
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        ConfigCardItem.applyPad(player, helper.absolutePos(middle), Direction.NORTH, true);
        long set = wall.stream().filter(at -> face(helper, at).label().equals("wall")).count();
        helper.assertValueEqual(set, 256L, "the pads of a wall of " + wall.size() + " that one paste set up");
        String more = "item.actualgenerators.config_card.pad.more";
        List<String> said = LogicPadTests.saidLast(player);
        helper.assertTrue(said.contains(more), "the paste ended with " + (wall.size() - set) + " pads to go and said nothing of them: " + said);
        // One pad alone, and a wall it does the whole of: nothing is left behind.
        ConfigCardItem.applyPad(player, helper.absolutePos(middle), Direction.NORTH, false);
        helper.assertTrue(!LogicPadTests.saidLast(player).contains(more), "a paste on one pad says that there are more: " + LogicPadTests.saidLast(player));
        for (int index = 256; index < wall.size(); index++) {
            helper.setBlock(wall.get(index), Blocks.AIR);
        }
        ConfigCardItem.applyPad(player, helper.absolutePos(middle), Direction.NORTH, true);
        helper.assertTrue(!LogicPadTests.saidLast(player).contains(more), "a paste over a wall of 256 says that there are more: " + LogicPadTests.saidLast(player));
        helper.succeed();
    }

    private static LogicPadMenu opened(GameTestHelper helper, ServerPlayer player, BlockPos pad, Pair pair) {
        LogicPadMenu menu = window(helper, player, pad);
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + pair.channel());
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + pair.kind.ordinal());
        return menu;
    }

    private static void went(List<String> wrong, String what, LogicPadMenu menu, PadAction action, long amount, NetworkLedger ledger) {
        long said = Math.round((double) menu.moved(action) * ledger.kept() * NetworkLedger.SECOND);
        if (said != amount || note(menu, action) == null || note(menu, action).tone() != (amount > 0 ? PadWindowText.Tone.GOOD : PadWindowText.Tone.QUIET)) {
            wrong.add(what + ": the head tells of " + said + " and " + amount + " went, over " + ledger.kept() + " seconds");
        }
    }

    private static PadWindowText.Line note(LogicPadMenu menu, PadAction action) {
        return menu.noteLine(PadCards.of(menu.activeKind()).card(action), action);
    }

    // ------------------------------------------------------------------ nothing old

    /**
     * The window keeps its words until something they say changes: after every press, after a signal, a Filter and a pause,
     * a window that has been open all along says what one opened that moment says, and in another language it writes its
     * numbers that language's way.
     */
    @GameTest(template = PLATFORM)
    public static void whatTheCardsSayIsNeverOld(GameTestHelper helper) {
        barrel(helper, SOURCE);
        linkAll(helper, SOURCE_PAD);
        ServerPlayer player = testPlayer(helper);
        LogicPadMenu menu = window(helper, player, SOURCE_PAD);
        List<String> wrong = new ArrayList<>();
        int[] said = {0};
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.function.Consumer<String> same = after -> {
            menu.broadcastChanges();
            LogicPadMenu fresh = window(helper, player, SOURCE_PAD);
            fresh.broadcastChanges();
            String now = words(menu.openTab(LogicPadMenu.NOTHING_TYPED));
            String wanted = words(fresh.openTab(LogicPadMenu.NOTHING_TYPED));
            said[0]++;
            seen.add(now);
            if (!now.equals(wanted)) {
                wrong.add(after + ": it says " + now + " and not " + wanted);
            }
        };
        same.accept("a fresh pad");
        for (TransferKind kind : LogicPadMenu.tabs()) {
            List<Integer> presses = new ArrayList<>(List.of(LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal(), LogicPadMenu.BUTTON_INSERT, LogicPadMenu.BUTTON_EXTRACT,
                    LogicPadMenu.BUTTON_PUSH, LogicPadMenu.BUTTON_PAUSE, LogicPadMenu.BUTTON_PAUSE));
            for (PadAction action : PadAction.values()) {
                presses.addAll(List.of(LogicPadMenu.redstonePress(action, false), LogicPadMenu.redstonePress(action, false)));
            }
            for (PadAction action : List.of(PadAction.OUT, PadAction.PUSH)) {
                presses.add(LogicPadMenu.spreadPress(action, false));
            }
            for (SignalSource source : SignalSource.values()) {
                presses.add(LogicPadMenu.BUTTON_SOURCE_BASE + source.ordinal());
            }
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                presses.addAll(List.of(LogicPadMenu.nudgeButton(field, 1, true), LogicPadMenu.nudgeButton(field, 0, false)));
            }
            presses.addAll(List.of(LogicPadMenu.BUTTON_CHANNEL_BASE + 3, LogicPadMenu.BUTTON_CHANNEL_BASE, LogicPadMenu.BUTTON_PUSH));
            for (int press : presses) {
                menu.clickMenuButton(player, press);
                same.accept(kind + ", button " + press);
            }
            int slot = PadFace.filterSlot(0, kind);
            if (slot >= 0) {
                ItemStack filter = ModItems.FILTER.toStack();
                face(helper, SOURCE_PAD).filterHandler().setStackInSlot(slot, filter.copy());
                same.accept(kind + ", a blank Filter put in");
                FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))));
                face(helper, SOURCE_PAD).filterHandler().setStackInSlot(slot, filter);
                same.accept(kind + ", one with an entry put in");
            }
            helper.setBlock(SOURCE_PAD.above(), Blocks.REDSTONE_BLOCK);
            same.accept(kind + ", a signal");
            helper.setBlock(SOURCE_PAD.above(), Blocks.AIR);
            same.accept(kind + ", no signal");
        }
        none(wrong);
        helper.assertTrue(menu.openTab(LogicPadMenu.NOTHING_TYPED) == menu.openTab(LogicPadMenu.NOTHING_TYPED),
                "the words are worked out anew although nothing changed");
        menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + TransferKind.ITEM.ordinal());
        face(helper, SOURCE_PAD).link(0, TransferKind.ITEM).setRole(false, true);
        menu.setNumber(LogicPadMenu.FIELD_DELAY, 1_000);
        for (Map.Entry<String, String> number : Map.of("en_us", "1,000", "de_de", "1.000").entrySet()) {
            String read = NumberTests.readIn(number.getKey(), () -> words(menu.openTab(LogicPadMenu.NOTHING_TYPED)));
            helper.assertTrue(read.contains(number.getValue()), "in " + number.getKey() + " a delay of a thousand ticks is not written " + number.getValue() + ": " + read);
        }
        String typing = words(menu.openTab(LogicPadMenu.FIELD_KEEP_OUT));
        helper.assertTrue(!typing.contains("field " + LogicPadMenu.FIELD_KEEP_OUT + " value"), "the number that is typed stands under what is typed: " + typing);
        helper.assertTrue(seen.size() > 60, "the rig: " + said[0] + " looks and only " + seen.size() + " different windows");
        helper.succeed();
    }

    /** Every word with where it stands, its colour and the picture before it, as one text. */
    private static String words(List<LogicPadMenu.Written> written) {
        StringBuilder all = new StringBuilder();
        for (LogicPadMenu.Written word : written) {
            all.append(word.line().box().name()).append('=').append(word.line().forms().getFirst().apply(Component.empty()).getString())
                    .append(word.line().tone()).append(Integer.toHexString(word.ink())).append(word.mark() == null ? "" : word.mark().icon().name() + Integer.toHexString(word.mark().ink())).append("; ");
        }
        return all.toString();
    }
}
