package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.JustSet;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Turns;
import dev.symo.actualgenerators.menu.Wheel;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.CalculatorPage;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.CraftingGrid;
import dev.symo.actualgenerators.storage.CraftingGrids;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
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
 * <p>Which button is one is found by trying: a press that a few more of the same undo is one that is turned. The
 * numbers with arrows are counted as well.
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

    /** Up counts up and down counts down by the arrows' own steps, a click is left to the arrows, and at an end nothing is pressed. */
    @GameTest(template = EMPTY)
    public static void aNumberCountsUpWithANotchUp(GameTestHelper helper) {
        Turn number = Turn.number(ONE, (size, up) -> 100 + size * 10 + (up ? 1 : 0));
        for (int size = 0; size < 3; size++) {
            helper.assertValueEqual(new Wheel().scroll(number.by(size), UP, 0), 101 + size * 10, "a notch up by step " + size);
            helper.assertValueEqual(new Wheel().scroll(number.by(size), DOWN, 0), 100 + size * 10, "a notch down by step " + size);
        }
        for (int button = 0; button < 3; button++) {
            helper.assertValueEqual(new Wheel().click(number, button, 0), Turn.NOTHING, "what mouse button " + button + " presses on a number by itself");
        }
        Turn atItsEnd = Turn.number(ONE, (size, up) -> up ? Turn.NOTHING : 7);
        helper.assertValueEqual(new Wheel().scroll(atItsEnd, UP, 0), Turn.NOTHING, "a notch up on a number at its end");
        helper.assertValueEqual(new Wheel().scroll(atItsEnd, DOWN, 0), 7, "a notch down from there");

        Wheel touchpad = new Wheel();
        int presses = 0;
        for (int tenth = 0; tenth < 30; tenth++) {
            presses += touchpad.scroll(number, 0.1, 0) == 101 ? 1 : 0;
        }
        helper.assertValueEqual(presses, 3, "steps of thirty tenths of a notch");
        for (int tenth = 0; tenth < 9; tenth++) {
            touchpad.scroll(number, 0.1, 0);
        }
        helper.assertValueEqual(touchpad.scroll(Turn.number(OTHER, (size, up) -> 100), 0.1, 0), Turn.NOTHING, "what is left of a notch on the next number");
        helper.succeed();
    }

    /** The calculator's numbers and the size on a recipe's page in the recipe viewer, by the same wheel. */
    @GameTest(template = EMPTY)
    public static void theWheelCountsTheNumbersOfTheRecipeViewer(GameTestHelper helper) {
        int numbers = 0;
        for (Calculator calculator : Calculator.all(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess())) {
            for (Calculator.Tab tab : Calculator.Tab.values()) {
                calculator.press(Calculator.Act.TAB, tab.ordinal(), 1);
                for (CalculatorPage.Count count : calculator.page().counts()) {
                    String what = calculator.block() + ", " + count.turn().box().name();
                    numbers++;
                    for (int way : new int[]{1, -1}) {
                        CalculatorPage.Button arrow = calculator.page().buttons().stream()
                                .filter(button -> button.act() == count.act() && button.index() == count.index() && button.by() == way).findFirst().orElse(null);
                        // A choice goes on with a notch down, as every button that goes through its settings does; a number goes up with one up.
                        double notch = count.turn().isNumber() == way > 0 ? UP : DOWN;
                        helper.assertValueEqual(new Wheel().scroll(count.turn(), notch, 0), arrow == null ? Turn.NOTHING : way,
                                "what the wheel steps where the arrow " + (arrow == null ? "is not there" : "goes " + way) + ", " + what);
                        if (arrow != null) {
                            MachineLayout.Box key = arrow.box();
                            helper.assertTrue(Turn.at(List.of(count.turn()), key.x(), key.y()) != null
                                            && Turn.at(List.of(count.turn()), key.x() + key.width() - 1, key.y() + key.height() - 1) != null,
                                    "the wheel works on the arrow itself, " + what);
                        }
                    }
                }
                long arrows = calculator.page().buttons().stream().filter(button -> button.picture() != null)
                        .map(button -> button.act() + " " + button.index()).distinct().count();
                helper.assertValueEqual((long) calculator.page().counts().size() >= arrows, true, "every number with an arrow is the wheel's too, "
                        + calculator.block() + " on " + tab + ": " + calculator.page().counts().size() + " for " + arrows);
            }
        }
        helper.assertTrue(numbers > 30, "the walk found the numbers of the calculators: " + numbers);

        int sizes = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof ChemicalRecipe chemical)) {
                continue;
            }
            for (MultiblockPlan size : MultiblockPlan.of(ModBlocks.plant(chemical.kind())).sizes()) {
                RecipePage.Strip strip = RecipePage.of(chemical, size).strip();
                sizes++;
                for (int way : new int[]{1, -1}) {
                    RecipePage.Step key = strip.steps().stream().filter(step -> step.by() == way).findFirst().orElse(null);
                    helper.assertValueEqual(new Wheel().scroll(strip.turn(), way > 0 ? UP : DOWN, 0), key == null ? Turn.NOTHING : way,
                            "what the wheel makes of the size on the page of " + holder.id() + " where the key " + (key == null ? "is not there" : "goes " + way));
                    helper.assertTrue(key == null || Turn.at(List.of(strip.turn()), key.box().x(), key.box().y()) != null
                            && Turn.at(List.of(strip.turn()), key.box().x() + key.box().width() - 1, key.box().y() + key.box().height() - 1) != null,
                            "the wheel works on the size's own key, " + holder.id());
                }
            }
        }
        helper.assertTrue(sizes > 30, "the walk found the sizes on the recipe pages: " + sizes);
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
    private static final Set<String> OF_NETWORKS = Set.of("machine_card", "network_overview", "network_picker", "pad_area", "statistics");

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
    static Map<ServerPlayer, Object> asked() {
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
        long numbers = open.turns.get().stream().filter(Turn::isNumber).count();
        if (numbers != numbersOf(open.menu())) {
            found.wrong.add(open.name + ": the wheel reaches " + numbers + " of its " + numbersOf(open.menu()) + " numbers with arrows");
        }
        everyTurnIsOne(open, found);
        everyOneIsATurn(open, found);
    }

    /** Whatever the menu names can be turned: one on and one back is where it was, it comes round, a switch says what it is, and none asks first. */
    private static void everyTurnIsOne(Open open, Found found) {
        for (Turn turn : open.turns.get()) {
            String what = open.name + ", " + turn.box().name();
            found.turned.merge(open.menu().getClass().getSimpleName() + (turn.isSwitch() ? " switch" : turn.isNumber() ? " number" : " cycle"), 1, Integer::sum);
            if (turn.isNumber()) {
                counts(open, turn, what, found);
                continue;
            }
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

    /** A step of a number and one back is where it was, by every size, and at neither end is there a press that does nothing. */
    private static void counts(Open open, Turn turn, String what, Found found) {
        if (turn.back() == Turn.NOTHING && turn.on() == Turn.NOTHING) {
            // A size there is only one of is written without arrows.
            if (!(open.menu() instanceof MultiblockControllerMenu<?> multiblock) || Arrays.stream(multiblock.sliders())
                    .noneMatch(extent -> multiblock.stepperBox(extent).equals(turn.box()) && multiblock.sliderMin(extent) == multiblock.sliderMax(extent))) {
                found.wrong.add(what + ": the wheel steps it neither way");
            }
            return;
        }
        int moved = 0;
        long small = 0;
        // Once there and back beforehand: a number nobody has touched is not written down until then.
        boolean up = turn.back() != Turn.NOTHING;
        open.press(up ? turn.back() : turn.on());
        Turn there = again(open, turn);
        open.press(up ? there.on() : there.back());
        for (int size = 0; size < 3; size++) {
            Turn sized = again(open, turn).by(size);
            Object start = open.state.get();
            long before = value(open.menu(), turn);
            if (!open.press(up ? sized.back() : sized.on())) {
                found.wrong.add(what + ": no press of it, by step " + size);
                continue;
            }
            long step = value(open.menu(), turn) - before;
            if (up ? step <= 0 : step >= 0) {
                found.wrong.add(what + ": a notch " + (up ? "up" : "down") + " makes " + (before + step) + " of " + before + ", by step " + size);
            }
            found.presses++;
            if (open.state.get().equals(start)) {
                found.wrong.add(what + ": a press changes nothing, by step " + size);
                continue;
            }
            moved++;
            Turn now = again(open, turn).by(size);
            boolean atItsEnd = (up ? now.back() : now.on()) == Turn.NOTHING;
            if (size == 1 && !atItsEnd && Math.abs(step) <= small) {
                found.wrong.add(what + ": with Shift a notch goes no further than without, " + step);
            }
            small = Math.max(small, Math.abs(step));
            open.press(up ? now.on() : now.back());
            if (size == 0 && !open.state.get().equals(start)) {
                found.wrong.add(what + ": a notch down does not take back what one up did");
            }
        }
        if (moved == 0) {
            found.wrong.add(what + ": the wheel moves it by no step");
        }
    }

    /** What stands between the arrows of a number. */
    private static long value(AbstractContainerMenu menu, Turn turn) {
        switch (menu) {
            case AreaMachineMenu<?> area -> {
                for (int index = 0; index < WorkArea.NUMBERS; index++) {
                    if (AreaMachineMenu.stepperBox(index).equals(turn.box())) {
                        return area.areaNumber(index);
                    }
                }
            }
            case MultiblockControllerMenu<?> multiblock -> {
                for (Extent extent : multiblock.sliders()) {
                    if (multiblock.stepperBox(extent).equals(turn.box())) {
                        return multiblock.previewSize(extent);
                    }
                }
            }
            case LogicPadMenu pad -> {
                for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                    PadCards.Stepper number = PadCards.of(pad.activeKind()).number(field);
                    if (number != null && number.whole().equals(turn.box())) {
                        return pad.fieldValueOf(field);
                    }
                }
            }
            default -> {
            }
        }
        throw new GameTestAssertException("a number the test cannot read: " + turn.box());
    }

    /** The same number as the window has it now. */
    private static Turn again(Open open, Turn turn) {
        return open.turns.get().stream().filter(each -> each.box().equals(turn.box())).findFirst().orElse(turn);
    }

    /** How many numbers with arrows a window draws as it stands. */
    private static int numbersOf(AbstractContainerMenu menu) {
        return switch (menu) {
            case AreaMachineMenu<?> area -> WorkArea.NUMBERS;
            case MultiblockControllerMenu<?> multiblock -> multiblock.showsPreviewRow() ? multiblock.sliders().length : 0;
            case LogicPadMenu pad -> (int) LogicPadMenu.targets(pad.activeKind(), Chemicals.present()).stream()
                    .filter(target -> target.part() == LogicPadMenu.Part.PLUS || target.part() == LogicPadMenu.Part.MINUS)
                    .map(LogicPadMenu.Target::which).distinct().count();
            default -> 0;
        };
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
                if (open.menu() instanceof AreaMachineMenu<?> area) {
                    turns.addAll(area.areaTurns());
                }
                return turns;
            };
            if (player.containerMenu instanceof CraftingAddOnMenu && entity instanceof StoreAddOnBlockEntity addOn) {
                // Its switches are the player's own and not the block's.
                open.state = () -> {
                    DepotBlockEntity depot = (DepotBlockEntity) Objects.requireNonNull(addOn.store());
                    CraftingGrid.Look look = CraftingGrids.of(player, depot).look(player, depot);
                    return List.of(look.depotFirst(), look.intoInventory());
                };
            }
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
        report(helper, "every block's window", found, ofBlocks(), Map.of("CorrosionCellMenu cycle", 13, "CorrosionCellMenu switch", 4,
                "HatchMenu cycle", 12, "TeslaArrayMenu cycle", 1, "HarvesterMenu cycle", 7, "BlockShifterMenu cycle", 8, "LogicPadMenu cycle", 20,
                "LogicPadMenu switch", 14, "LogicPadMenu number", 12, "BlockShifterMenu number", WorkArea.NUMBERS));
        helper.assertValueEqual(found.turned.get("CraftingAddOnMenu cycle"), 2, "buttons that come round in the Crafting Add-on's window");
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
    static void standing(MultiblockControllerBlockEntity controller, BlockPos at) {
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

        ServerPlayer setter = MachineCardTests.withACardOnAWall(helper);
        MachineCardMenu card = (MachineCardMenu) setter.containerMenu;
        Open machines = new Open("machine_card", setter, () -> List.of(card.state().lit(), card.state().all()), () -> {
            throw new GameTestAssertException("the rig: a press shut the window over the machines");
        });
        // Not Set Up, which shuts it.
        machines.first = MachineCardMenu.BUTTON_SET_UP + 1;
        walk(machines, found);
        setter.closeContainer();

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
        report(helper, "networks and areas", found, OF_NETWORKS, Map.of("PadAreaMenu switch", 7, "MachineCardMenu switch", 3, "NetworkPickerMenu cycle", 1));
        helper.succeed();
    }

    /** With a slow connection the server's answers to the steps before come in while the knob already stands further on. */
    @GameTest(template = EMPTY)
    public static void aSliderStaysWhereItWasPutWhileOlderAnswersComeIn(GameTestHelper helper) {
        JustSet<GearMenu.Slider> kept = new JustSet<>();
        helper.assertValueEqual(kept.stepOf(GearMenu.Slider.WALK, 3, 0), 3, "a slider nobody touched stands where the piece says: it");
        kept.set(GearMenu.Slider.WALK, 5, 1000);
        kept.set(GearMenu.Slider.WALK, 6, 1200);
        helper.assertValueEqual(kept.stepOf(GearMenu.Slider.WALK, 4, 1000 + JustSet.MILLIS), 6, "an older answer pulled the slider back: it");
        helper.assertValueEqual(kept.stepOf(GearMenu.Slider.SPRINT, 3, 1300), 3, "the slider beside the one that was set went with it: it");
        helper.assertValueEqual(kept.stepOf(GearMenu.Slider.WALK, 4, 1200 + JustSet.MILLIS), 4, "what the piece says does not count any more: the slider");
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
