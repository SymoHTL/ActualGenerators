package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.EnergyInjectorMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What the machines' windows have in common to the eye: the grid, a colour each, arrows large enough to hit. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class MachineLookTests {
    private static final String EMPTY = "empty";
    /** The least a click may ask for, either way (WCAG 2.5.8 has 24 of a screen's pixels, two of ours at the size the game picks). */
    private static final int HIT = 12;

    private interface Look {
        void at(String name, MachineMenu<?> menu);
    }

    /** Every machine's window, opened by a click on its block. */
    private static List<String> everyMachineWindow(GameTestHelper helper, Look look) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2))));
        List<String> machines = new ArrayList<>();
        MachineFrameworkTests.everyWindow(helper, player, new ArrayList<>(), entity -> {
        }, (entity, name) -> {
            if (player.containerMenu instanceof MachineMenu<?> menu) {
                machines.add(name);
                look.at(name, menu);
            }
            return 0;
        });
        helper.assertTrue(machines.size() > 40, "only " + machines.size() + " windows of machines were walked");
        return machines;
    }

    private static void none(Collection<String> wrong) {
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(wrong.size() + " wrong: " + String.join("; ", wrong.stream().limit(6).toList()));
        }
    }

    /**
     * A machine's own slots stand under each other's columns, which are the player's slots', or have
     * the window's middle in the middle of their row, so that every machine is aligned the same way.
     */
    @GameTest(template = EMPTY)
    public static void everyMachineWindowStandsOnTheGrid(GameTestHelper helper) {
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] slots = {0};
        everyMachineWindow(helper, (name, menu) -> {
            Map<Integer, List<Slot>> rows = new TreeMap<>();
            for (Slot slot : menu.slots) {
                if (!(slot.container instanceof Inventory) && slot.isActive() && slot.x >= 0 && slot.x < MachineLayout.WIDTH) {
                    rows.computeIfAbsent(slot.y, y -> new ArrayList<>()).add(slot);
                }
            }
            rows.forEach((y, row) -> {
                slots[0] += row.size();
                row.sort(java.util.Comparator.comparingInt(slot -> slot.x));
                // A slot that does not touch the one before it is a thing of its own: a hatch's Filter beside its slots.
                for (int from = 0, to = 1; to <= row.size(); to++) {
                    if (to < row.size() && row.get(to).x - row.get(to - 1).x == MachineLayout.PITCH) {
                        continue;
                    }
                    int first = row.get(from).x;
                    boolean middle = Math.abs(first + row.get(to - 1).x + 16 - MachineLayout.WIDTH) <= 1;
                    boolean column = (first - 1 - MachineLayout.COLUMN_X) % MachineLayout.PITCH == 0;
                    if (!middle && !column) {
                        wrong.putIfAbsent(name + " " + y + " " + first, name + ": the slots from " + first + ", " + y
                                + " on stand on no column and not round the middle");
                    }
                    from = to;
                }
            });
        });
        none(wrong.values());
        helper.assertTrue(slots[0] > 60, "only " + slots[0] + " slots were looked at");
        helper.succeed();
    }

    /** A window grows with its slots, and the smallest screen the game gives one is 320 by 240: a row it does not show can not be used. */
    @GameTest(template = EMPTY)
    public static void noMachinesWindowIsHigherThanTheSmallestScreen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] windows = {0};
        everyMachineWindow(helper, (name, menu) -> {
            windows[0]++;
            if (menu.windowHeight() > 240) {
                wrong.add(name + " is " + menu.windowHeight() + " high");
            }
        });
        none(wrong);
        helper.assertTrue(windows[0] > 30, "the rig: only " + windows[0] + " windows");
        helper.succeed();
    }

    /**
     * The upgrade panel lay past the left edge of a screen of 384 (1920x1200 at the GUI scale the game picks), and of an upgrade in it no slot was
     * left to click. A window moves aside for what stands open beside it, and of two panels that have no room one is shut.
     */
    @GameTest(template = EMPTY)
    public static void whateverStandsOpenBesideAWindowIsOnTheScreen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] seen = {0, 0};
        List<Integer> screens = List.of(MachineLayout.NARROWEST_SCREEN, 347, 360, 376, 384, 400, 426, 480, 640);
        everyMachineWindow(helper, (name, menu) -> {
            for (boolean upgrades : new boolean[]{false, true}) {
                for (boolean sides : new boolean[]{false, true}) {
                    menu.setUpgradesOpen(upgrades);
                    if (sides && !menu.hasSideConfig() || upgrades && !menu.hasUpgradeTab()) {
                        continue;
                    }
                    seen[sides ? 1 : 0]++;
                    if (upgrades && menu.besideLeft() != -menu.upgradePanel().x()) {
                        wrong.add(name + " does not say how far its upgrade panel reaches");
                    }
                    for (int screen : screens) {
                        if (MachineLayout.hasRoom(screen, MachineLayout.WIDTH, menu.besideLeft(), menu.besideRight(sides))) {
                            onTheScreen(wrong, name, screen, MachineLayout.WIDTH, menu.besideLeft(), menu.besideRight(sides));
                        } else if (!upgrades || !sides) {
                            wrong.add(name + " has no room for one panel at " + screen);
                        }
                    }
                }
            }
            menu.setUpgradesOpen(true);
        });
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        for (Item tool : List.of(ModItems.TUNING_DRILL.get(), ModItems.ARC_CUTTER.get(), ModItems.ARC_CASTER.get(), ModItems.ARC_CHESTPLATE.get())) {
            player.getInventory().setItem(0, new ItemStack(tool));
            GearMenu menu = new GearMenu(1, player.getInventory(), 0);
            helper.assertValueEqual(menu.besideLeft() > 0, tool != ModItems.ARC_CHESTPLATE.get(), "whether " + tool + " has its modules beside the window");
            screens.forEach(screen -> onTheScreen(wrong, tool.toString(), screen, MachineLayout.WIDTH, menu.besideLeft(), MachineLayout.BAY_WIDTH));
        }
        player.getInventory().clearContent();
        screens.forEach(screen -> onTheScreen(wrong, "the pad", screen, LogicPadMenu.WIDTH, 0, MachineLayout.BAY_WIDTH));
        none(wrong);
        helper.assertTrue(seen[0] > 60 && seen[1] > 20, "the rig: only " + seen[0] + " and " + seen[1] + " windows");
        helper.succeed();
    }

    private static void onTheScreen(List<String> wrong, String name, int screen, int window, int left, int right) {
        int x = MachineLayout.windowX(screen, window, left, right);
        int middle = (screen - window) / 2;
        if (x < left || x + window + right > screen) {
            wrong.add(name + " at " + screen + " stands from " + (x - left) + " to " + (x + window + right));
        } else if (x != middle && middle >= left && middle + window + right <= screen) {
            wrong.add(name + " at " + screen + " is not in the middle");
        }
    }

    /**
     * A machine that gathers more kinds than it has recipes for has sixteen slots for them, 4x4 and
     * not 3x3. A hatch's are its grade's.
     */
    @GameTest(template = EMPTY)
    public static void whatAMachineGathersLiesInFourByFourSlots(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        List<String> gather = new ArrayList<>();
        everyMachineWindow(helper, (name, menu) -> {
            long results = menu.slots.stream().filter(slot -> !(slot.container instanceof Inventory) && slot.x >= 0
                    && slot.x < MachineLayout.WIDTH && slot.getClass().getSimpleName().equals("ResultSlot")).count();
            if (results > 4 && !name.endsWith("_hatch")) {
                gather.add(name);
                if (results < 16) {
                    wrong.add(name + " has " + results);
                }
            }
        });
        none(wrong);
        helper.assertTrue(gather.size() >= 3, "the rig: only " + gather + " gather");
        helper.succeed();
    }

    /**
     * The left edge of whatever else a machine's window draws beside its slots stands on a column too: bars, keys, tanks and
     * gauges by their frame, a line by its first letter. What is not on one has the window's middle in its own, or stands
     * between two slots, or a slot and the tank, with as much air before it as after it. The Energy Injector's window has a grid of its own.
     *
     * <p>Each window is the one of a block just placed: what a standing multiblock's or a store's window has beyond that is
     * held apart by {@link MachineFrameworkTests#assertWindow}, and to no column.
     */
    @GameTest(template = EMPTY)
    public static void everyBarAndEveryLineStandsOnTheGrid(GameTestHelper helper) {
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] looked = {0, 0};
        everyMachineWindow(helper, (name, menu) -> {
            if (menu instanceof EnergyInjectorMenu) {
                return;
            }
            List<MachineLayout.Box> boxes = new ArrayList<>(menu.sharedChrome().stream()
                    .filter(box -> !box.equals(WindowText.TITLE) && !box.equals(WindowText.inventoryBox(menu.windowHeight()))).toList());
            boxes.addAll(menu.extraChrome());
            if (menu.hasProgressArrow()) {
                boxes.add(menu.progressBox().grow(1));
            }
            menu.turns().forEach(turn -> boxes.add(turn.box()));
            if (menu.hasRamp()) {
                boxes.add(menu.rampFill().grow(1));
            }
            if (menu.hasGauge()) {
                boxes.add(MachineLayout.gauge());
            }
            menu.tanks().forEach(tank -> boxes.add(tank.fill().grow(1)));
            for (MachineLayout.Box box : boxes) {
                boolean middle = Math.abs(2 * box.x() + box.width() - MachineLayout.WIDTH) <= 1;
                if (box.x() < MachineLayout.WIDTH) {
                    looked[0]++;
                    if (!middle && (box.x() - MachineLayout.COLUMN_X) % MachineLayout.PITCH != 0 && !evenlyBetween(menu, box)) {
                        wrong.putIfAbsent(name + box, name + ": " + box + " stands on no column, nor round a middle");
                    }
                }
            }
            MachineMenu.TextLine status = menu.statusLine();
            for (MachineMenu.TextLine line : menu.textLines()) {
                if (status == null || !line.box().equals(status.box())) {
                    looked[1]++;
                    if ((line.box().x() - MachineLayout.TEXT_X) % MachineLayout.PITCH != 0) {
                        wrong.putIfAbsent(name + line.box(), name + ": " + line.box() + " begins on no column of text");
                    }
                }
            }
        });
        none(wrong.values());
        helper.assertTrue(looked[0] > 120 && looked[1] > 100, "only " + looked[0] + " boxes and " + looked[1] + " lines were looked at");
        helper.succeed();
    }

    /** Whether a box is as far from what stands before it in its row as from what stands after it: slots, those of another mode too, and the tank. */
    private static boolean evenlyBetween(MachineMenu<?> menu, MachineLayout.Box box) {
        int before = Integer.MIN_VALUE;
        int after = Integer.MAX_VALUE;
        for (MachineMenu.Tank tank : menu.tanks()) {
            MachineLayout.Box frame = tank.fill().grow(1);
            if (frame.y() < box.y() + box.height() && box.y() < frame.y() + frame.height()) {
                before = frame.x() < box.x() ? Math.max(before, frame.x() + frame.width()) : before;
                after = frame.x() > box.x() ? Math.min(after, frame.x()) : after;
            }
        }
        for (Slot slot : menu.slots) {
            if (slot.x >= 0 && slot.y < box.y() + box.height() && box.y() < slot.y + 16) {
                before = slot.x < box.x() ? Math.max(before, slot.x + 17) : before;
                after = slot.x > box.x() ? Math.min(after, slot.x - 1) : after;
            }
        }
        return before != Integer.MIN_VALUE && after < MachineLayout.WIDTH && Math.abs(box.x() - before - (after - box.x() - box.width())) <= 1;
    }

    /** The line under a window's name tells the machines apart, and is seen on the header. Hatches share theirs by what goes through them. */
    @GameTest(template = EMPTY)
    public static void everyMachineHasAColourOfItsOwn(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Map<Integer, String> taken = new HashMap<>();
        everyMachineWindow(helper, (name, menu) -> {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name));
            Integer own = Accents.own(block);
            if (own == null) {
                wrong.add(name + " has no colour in Accents");
                return;
            }
            double seen = WindowColours.contrast(own, WindowColours.HEADER);
            if (seen < WindowColours.PICTURES) {
                wrong.add(name + "'s colour is " + String.format(Locale.ROOT, "%.2f", seen) + " to 1 on the header");
            }
            String other = name.endsWith("_hatch") ? null : taken.putIfAbsent(own, name);
            if (other != null) {
                wrong.add(name + " has the colour of " + other);
            }
        });
        none(wrong);
        helper.succeed();
    }

    /** A stepper shows the first letter of what its tooltip calls it, in both languages; the pump's and the others' area steppers have their words beside them. */
    @GameTest(template = EMPTY)
    public static void everyStepperIsCalledWhatItsTooltipSays(GameTestHelper helper) {
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] steppers = {0};
        everyMachineWindow(helper, (name, menu) -> {
            if (!(menu instanceof MultiblockControllerMenu<?> controller)) {
                return;
            }
            for (Extent extent : controller.sliders()) {
                String key = controller.stepperName(extent);
                for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                    String called = language.getValue().getOrDefault(key, "");
                    String letter = language.getValue().getOrDefault(key + ".letter", "?");
                    steppers[0]++;
                    if (!called.startsWith(letter)) {
                        wrong.putIfAbsent(key + language.getKey(), name + ": \"" + letter + "\" is called \"" + called + "\" in " + language.getKey());
                    }
                }
            }
        });
        none(wrong.values());
        helper.assertTrue(steppers[0] > 20, "only " + steppers[0] + " steppers were read");
        helper.succeed();
    }

    /** What a click has to hit in a machine's window is twelve pixels by twelve or more, a stepper's two halves each for itself. */
    @GameTest(template = EMPTY)
    public static void everyClickTargetIsAtLeastTwelve(GameTestHelper helper) {
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] targets = {0};
        everyMachineWindow(helper, (name, menu) -> {
            List<MachineLayout.Box> hit = new ArrayList<>();
            if (menu.redstoneButton() != null) {
                hit.add(menu.redstoneButton());
            }
            if (menu.configButton() != null) {
                hit.add(menu.configButton());
            }
            List<MachineLayout.Box> steppers = new ArrayList<>();
            if (menu instanceof MultiblockControllerMenu<?> controller) {
                hit.add(MachineLayout.PREVIEW_BUTTON);
                for (Extent extent : controller.sliders()) {
                    steppers.add(controller.stepperBox(extent));
                }
            }
            if (menu instanceof AreaMachineMenu<?>) {
                for (int index = 0; index < 6; index++) {
                    steppers.add(AreaMachineMenu.stepperBox(index));
                }
            }
            for (MachineLayout.Box stepper : steppers) {
                hit.add(MachineLayout.stepHalf(stepper, false));
                hit.add(MachineLayout.stepHalf(stepper, true));
            }
            for (MachineLayout.Box box : hit) {
                targets[0]++;
                if (box.width() < HIT || box.height() < HIT) {
                    wrong.putIfAbsent(box.name(), name + ": " + box + " is hit in fewer than " + HIT + " by " + HIT);
                }
            }
        });
        none(wrong.values());
        helper.assertTrue(targets[0] > 100, "only " + targets[0] + " targets were measured");
        helper.succeed();
    }

    /** A number in a slot's corner is never wider than the slot, nor drawn so small that it is not read. */
    @GameTest(template = EMPTY)
    public static void everyCompactCountFitsItsSlot(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (long count = 1; count < Long.MAX_VALUE / 2; count += count / 9 + 1) {
            for (long shown : new long[] {count, Math.max(1, count - 1)}) {
                String text = Numbers.compact(shown);
                int width = TextWidth.width(text);
                float scale = MachineLayout.countScale(width);
                if (width * scale > 16.01F || scale < 0.6F) {
                    wrong.add(shown + " is written \"" + text + "\", " + width + " wide, at " + scale);
                }
            }
        }
        none(wrong);
        helper.succeed();
    }
}
