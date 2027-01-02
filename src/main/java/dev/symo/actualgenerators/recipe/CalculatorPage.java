package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan.Choice;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan.Figures;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan.Stream;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout.Box;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.recipe.Calculator.Act;
import dev.symo.actualgenerators.recipe.Calculator.Tab;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.IntPredicate;
import java.util.function.ToDoubleFunction;

/**
 * Where everything on a calculator page goes, for one state of a {@link Calculator}: the picture
 * of the box with the steppers under it on the left, the Blocks or the Output tab on the right.
 * Every line is in a box, every button and slot is one, so the test reads the page on a server in
 * both languages.
 */
public record CalculatorPage(Box picture, List<Button> buttons, List<Icon> icons, List<Slot> slots, List<Line> lines, List<Count> counts) {
    /** What a press of an arrow with Shift or the right button moves by. */
    public static final int BIG_STEP = 8;
    public static final int WIDTH = 174;
    public static final int HEIGHT = 158;
    /** The most slots any state has: a pool the viewer makes once and deals out. */
    public static final int MOST_SLOTS = 28;

    /**
     * A button: what is written on it or the picture it wears, what it does and by how much, and
     * whether it is the tab in use.
     */
    public record Button(Box box, @Nullable Component label, @Nullable Icons.Icon picture, Act act, int index, int by, boolean lit) {
        private static Button step(Box box, Icons.Icon picture, Act act, int index, int by) {
            return new Button(box, null, picture, act, index, by, false);
        }

        /** The words on it, or null on one that wears a picture. */
        public @Nullable Line line() {
            return label == null ? null : PadWindowText.aligned(PadWindowText.part(box, "text", 1, (box.height() - 7) / 2, box.width() - 2, 9),
                    Align.CENTRE, 0, Tone.LIGHT, label);
        }
    }

    /** What the wheel turns: a number between its two buttons, or the recipe the figures are for. The ids are how far it goes. */
    public record Count(Act act, int index, Turn turn) {
    }

    /** By as much as a press of the arrows, and by nothing at an end. */
    static Turn number(Box box, IntPredicate can) {
        return Turn.number(box, (size, up) -> can.test(up ? 1 : -1) ? (up ? 1 : -1) * (size > 0 ? BIG_STEP : 1) : Turn.NOTHING);
    }

    /** What the mouse is told on a button. */
    public static List<Component> hints(Calculator calculator, Button button) {
        return switch (button.act()) {
            case SIZE, UPGRADE -> List.of(stepHint());
            case TAB -> List.of(hint(button.index() == Tab.BLOCKS.ordinal() ? "tab.blocks" : calculator.plan().hasRings() ? "tab.holds" : "tab.output"));
            case COIL -> List.of(hint("coil"));
            case RING -> List.of(hint("ring"));
            case CHOICE -> List.of(hint(button.by() < 0 ? "choice.before" : "choice.next"));
            case RATE -> calculator.boxesWanted() > 1 ? List.of(hint("boxes"), hint("set").withStyle(ChatFormatting.GRAY)) : List.of(hint("set"));
        };
    }

    private static MutableComponent hint(String key) {
        return Component.translatable("jei.actualgenerators.calculator." + key + ".hint");
    }

    public static Component stepHint() {
        return Component.translatable("jei.actualgenerators.step.hint").withStyle(ChatFormatting.GRAY);
    }

    /** A picture that is no slot: the upgrade or the coil a stepper is for. */
    public record Icon(Box box, ItemStack stack) {
    }

    /** Something with a recipe of its own, the number written at it, and the whole number for its tooltip. */
    public record Slot(Box frame, List<ItemStack> items, List<FluidStack> fluids, Line label, Component exact) {
    }

    private static final int LEFT = 4;
    private static final int LEFT_WIDTH = 74;
    private static final int RIGHT = 84;
    private static final int RIGHT_WIDTH = 86;
    private static final int ROWS_Y = 64;
    private static final int ROW = 16;
    private static final int STEP = 11;
    /** How far the words in place of the last button may run past where it ends, towards the right half. */
    private static final int PAST_THE_BUTTON = 2;
    private static final int GRID = 4;
    /** The most rows the blocks take, and how far one row is from the next. */
    private static final int GRID_ROWS = 3;
    private static final int GRID_PITCH = 18;
    private static final int GRID_Y = 19;
    /** Materials without a slot that the last one names. */
    private static final int MOST_NAMED = 4;
    /** From one ingredient to the next; with more than three an item has only what its number needs, and this much at the least. */
    private static final int PITCH = 29;
    private static final int TIGHT_PITCH = 20;

    /** The lines that say how many ingredients, or products, there was no room for. */
    public static final String LEFT_OUT_INGREDIENTS = "ingredients left out";
    public static final String LEFT_OUT_PRODUCTS = "products left out";

    static CalculatorPage of(Calculator calculator) {
        List<Button> buttons = new ArrayList<>();
        List<Icon> icons = new ArrayList<>();
        List<Slot> slots = new ArrayList<>();
        List<Line> lines = new ArrayList<>();
        List<Count> counts = new ArrayList<>();
        steppers(calculator, buttons, icons, lines, counts);
        int half = RIGHT_WIDTH / 2;
        for (Tab tab : Tab.values()) {
            buttons.add(new Button(new Box("the " + tab.name().toLowerCase(Locale.ROOT) + " tab", RIGHT + tab.ordinal() * half, LEFT,
                    half - tab.ordinal(), 13), Component.translatable("jei.actualgenerators.calculator."
                    + (tab == Tab.OUTPUT && calculator.plan().hasRings() ? "holds" : tab.name().toLowerCase(Locale.ROOT))), null,
                    Act.TAB, tab.ordinal(), 1, tab == calculator.tab()));
        }
        if (calculator.tab() == Tab.BLOCKS) {
            blocks(calculator, slots, lines);
        } else {
            output(calculator, buttons, slots, lines, counts);
        }
        return new CalculatorPage(new Box("the picture", LEFT, LEFT, LEFT_WIDTH, 58), List.copyOf(buttons), List.copyOf(icons),
                List.copyOf(slots), List.copyOf(lines), List.copyOf(counts));
    }

    // ------------------------------------------------------------------ the left side

    private static void steppers(Calculator calculator, List<Button> buttons, List<Icon> icons, List<Line> lines, List<Count> counts) {
        MultiblockPlan plan = calculator.plan();
        int row = 0;
        Extent[] sliders = plan.sliders();
        for (int index = 0; index < sliders.length; index++, row++) {
            Component size = sliders.length == 1 ? plan.sizeName()
                    : Component.translatable("jei.actualgenerators.calculator." + sliders[index].name().toLowerCase(Locale.ROOT),
                            Numbers.grouped(plan.size(sliders[index])));
            stepper(calculator, buttons, lines, counts, row, 0, Act.SIZE, index, size);
        }
        if (plan.hasCoils()) {
            icons.add(new Icon(new Box("the coil", LEFT, ROWS_Y + row * ROW, 16, 16), new ItemStack(plan.coil())));
            stepper(calculator, buttons, lines, counts, row++, 18, Act.COIL, 0, Component.translatable("jei.actualgenerators.heat", Numbers.grouped(plan.coil().heat())),
                    Component.literal(Numbers.grouped(plan.coil().heat())));
        }
        if (plan.hasRings()) {
            StorageRing ring = plan.ring();
            if (ring != null) {
                icons.add(new Icon(new Box("the ring", LEFT, ROWS_Y + row * ROW, 16, 16), new ItemStack(ModBlocks.STORAGE_RINGS.get(ring).get())));
            }
            stepper(calculator, buttons, lines, counts, row++, ring == null ? 0 : 18, Act.RING, 0, ring == null
                    ? Component.translatable("jei.actualgenerators.calculator.no_ring")
                    : ring == StorageRing.EXOTIC_MATTER ? ring.written() : Component.literal("×").append(ring.written()));
        }
        for (UpgradeType type : plan.upgradesTaken()) {
            icons.add(new Icon(new Box("the " + type.name().toLowerCase(Locale.ROOT) + " upgrade", LEFT, ROWS_Y + row * ROW, 16, 16),
                    new ItemStack(ModItems.upgradeItem(type).get())));
            stepper(calculator, buttons, lines, counts, row++, 18, Act.UPGRADE, type.ordinal(),
                    Component.literal(Numbers.grouped(plan.upgrades(type)) + " / " + Numbers.grouped(plan.maxUpgrades(type))));
        }
    }

    /** Two buttons, each there only while a press moves the number, and the number between them. */
    private static void stepper(Calculator calculator, List<Button> buttons, List<Line> lines, List<Count> counts, int row, int indent,
                                Act act, int index, Component... value) {
        int y = ROWS_Y + row * ROW + 2;
        String name = act.name().toLowerCase(Locale.ROOT) + " " + index;
        if (calculator.can(act, index, -1)) {
            buttons.add(Button.step(new Box("less " + name, LEFT + indent, y, STEP, STEP), Icons.MINUS, act, index, -1));
        }
        if (calculator.can(act, index, 1)) {
            buttons.add(Button.step(new Box("more " + name, LEFT + LEFT_WIDTH - STEP, y, STEP, STEP), Icons.PLUS, act, index, 1));
        }
        counts.add(new Count(act, index, number(new Box(name + " and its buttons", LEFT + indent, y, LEFT_WIDTH - indent, STEP),
                by -> calculator.can(act, index, by))));
        int x = LEFT + indent + STEP + 1;
        // The last ring's factor is two words, and there is none after it: they take the place of the button that is not there.
        int end = LEFT + LEFT_WIDTH + (act == Act.RING && !calculator.can(act, index, 1) ? PAST_THE_BUTTON : -STEP - 1);
        lines.add(PadWindowText.aligned(new Box("the value of " + name, x, y + 2, end - x, 9),
                Align.CENTRE, 0, Tone.TEXT, value));
    }

    // ------------------------------------------------------------------ the Blocks tab

    private static void blocks(Calculator calculator, List<Slot> slots, List<Line> lines) {
        List<RawBill.Material> parts = new ArrayList<>();
        calculator.plan().blocks().forEach((item, count) -> parts.add(new RawBill.Material(List.of(new ItemStack(item)), count)));
        bill(parts, calculator.materials(), slots, lines);
    }

    /** A box's blocks over what they are made of; the heading between them says how many materials there was no slot for. */
    public static void bill(List<RawBill.Material> parts, List<RawBill.Material> materials, List<Slot> slots, List<Line> lines) {
        grid("block", parts, GRID_Y, GRID_ROWS, slots);
        // Seven rows of slots between them: what the blocks do not take is the materials'.
        int rows = (Math.min(parts.size(), GRID * GRID_ROWS) + GRID - 1) / GRID;
        int heading = GRID_Y + rows * GRID_PITCH + 2;
        int leftOut = materials.size() - (MOST_SLOTS - rows * GRID);
        lines.add(PadWindowText.line(new Box("the materials' heading", RIGHT, heading, RIGHT_WIDTH, 9), Tone.TEXT,
                leftOut <= 0 ? Component.translatable("jei.actualgenerators.calculator.made_of")
                        : Component.translatable("jei.actualgenerators.calculator.made_of.more", Numbers.grouped(leftOut))));
        grid("material", materials, heading + 9, MOST_SLOTS / GRID - rows, slots);
        if (leftOut > 0 && leftOut < materials.size()) {
            namesTheRest(slots, materials.get(materials.size() - leftOut - 1), materials.subList(materials.size() - leftOut, materials.size()));
        }
    }

    /** The last slot's tooltip names what has none: a heading that says "+1" tells nobody what to bring. */
    private static void namesTheRest(List<Slot> slots, RawBill.Material shown, List<RawBill.Material> rest) {
        MutableComponent names = Component.empty();
        for (RawBill.Material each : rest.subList(0, Math.min(rest.size(), MOST_NAMED))) {
            names.append(names.getSiblings().isEmpty() ? "" : ", ").append(Numbers.grouped(each.count())).append(" × ").append(each.anyOf().getFirst().getHoverName());
        }
        if (rest.size() > MOST_NAMED) {
            names.append(", …");
        }
        Slot last = slots.removeLast();
        slots.add(new Slot(last.frame(), last.items(), last.fluids(), last.label(),
                Component.translatable("jei.actualgenerators.calculator.count.and_more", Numbers.grouped(shown.count()), names)));
    }

    private static void grid(String name, List<RawBill.Material> parts, int top, int rows, List<Slot> slots) {
        for (int index = 0; index < Math.min(parts.size(), GRID * rows); index++) {
            RawBill.Material part = parts.get(index);
            Box frame = new Box(name + " " + (index + 1), RIGHT + index % GRID * 22, top + index / GRID * GRID_PITCH, 18, 18);
            // Over the stack's lower right corner, as a count is; the gap between two slots is its room to the left.
            Line count = PadWindowText.aligned(new Box(frame.name() + "'s count", frame.x() - 3, frame.y() + 10, 22, 8),
                    Align.RIGHT, 0, Tone.LIGHT, Component.literal(part.count() == 1 ? "" : shortCount(part.count())));
            slots.add(new Slot(frame, part.anyOf().stream().map(stack -> stack.copyWithCount(1)).toList(), List.of(), count,
                    Component.translatable("jei.actualgenerators.calculator.count", Numbers.grouped(part.count()))));
        }
    }

    /** "999", "1.2k", "12k": what the corner of a slot has room for. */
    static String shortCount(long count) {
        if (count < 1000) {
            return Numbers.grouped(count);
        }
        if (count < 9_950) {
            return Numbers.multiplier(Math.round(count / 100.0) / 10.0) + "k";
        }
        return PadWindowText.compact(Math.max(count, 10_000));
    }

    /** "0.81B" for the 810 mB there was no room for, "12.5B", "1.2kB": never rounded to another amount. Nobody types it, and it has no room for a gap. */
    static String shortBuckets(long millibuckets) {
        if (millibuckets >= 100 && millibuckets < 1000) {
            return Numbers.decimal(millibuckets / 1000.0, 2) + "B";
        }
        return millibuckets < 1_000_000 ? PadWindowText.buckets(millibuckets) : shortCount(Math.round(millibuckets / 1000.0)) + "B";
    }

    // ------------------------------------------------------------------ the Output tab

    private static void output(Calculator calculator, List<Button> buttons, List<Slot> slots, List<Line> lines, List<Count> counts) {
        MultiblockPlan plan = calculator.plan();
        if (plan.hasRings()) {
            rooms(plan, slots, lines);
            return;
        }
        Choice choice = calculator.choice();
        if (choice == null) {
            lines.add(PadWindowText.line(new Box("no recipe", RIGHT, 24, RIGHT_WIDTH, 9), Tone.BAD,
                    Component.translatable("jei.actualgenerators.calculator.no_recipe")));
            return;
        }
        chooser(calculator, choice, buttons, slots, lines, counts);
        if (!plan.runs(choice)) {
            Box whyNot = new Box("why not", RIGHT, 42, RIGHT_WIDTH, 9);
            // The fastest collision has more digits than there is room for: then that a larger ring is what it takes.
            lines.add(plan.hasBeam() ? PadWindowText.line(whyNot, Tone.BAD, Component.translatable("jei.actualgenerators.calculator.needs_beam", BeamSpeed.tev(choice.beam())),
                    Component.translatable("jei.actualgenerators.calculator.needs_ring"))
                    : PadWindowText.line(whyNot, Tone.BAD, Component.translatable("jei.actualgenerators.calculator.needs_heat", Numbers.grouped(choice.heat()))));
            return;
        }
        Figures figures = plan.figures(choice);
        int y = 42;
        if (!plan.continuous()) {
            y = fact(lines, y, Component.translatable("jei.actualgenerators.calculator.batch", Numbers.grouped(figures.lot())));
            y = fact(lines, y, Component.translatable("jei.actualgenerators.calculator.every", RecipePage.seconds(figures.ticks())));
        }
        if (plan.burnsFuel()) {
            fact(lines, y, Component.translatable("jei.actualgenerators.calculator.coal",
                    perMinute(plan.fuelTicksAMinute(figures) / MultiblockPlan.coalTicks())));
        } else if (!plan.generates()) {
            fact(lines, y, Component.translatable("jei.actualgenerators.calculator.draws", PadWindowText.compact(figures.fe())));
        }
        streams(choice.streams(), figures::perMinute, false, 74, slots, lines);
        boolean tooFew = calculator.boxesWanted() > 1;
        lines.add(PadWindowText.line(new Box("the products' heading", RIGHT, 115, 54, 9), tooFew ? Tone.BAD : Tone.MUTED,
                tooFew ? Component.translatable("jei.actualgenerators.calculator.boxes", Numbers.grouped(calculator.boxesWanted()))
                        : Component.translatable(plan.generates() ? "jei.actualgenerators.calculator.makes_fe" : "jei.actualgenerators.calculator.makes")));
        buttons.add(new Button(new Box("the rate button", RIGHT + 56, 113, 30, 11),
                Component.translatable("jei.actualgenerators.calculator.set"), null, Act.RATE, 0, 1, false));
        if (plan.generates()) {
            lines.add(PadWindowText.line(new Box("what it makes", RIGHT, 126, RIGHT_WIDTH, 9), Tone.TEXT,
                    Component.literal(Numbers.grouped(figures.fe()))));
            note(choice, lines);
            // What a tap brings up beside its FE stands where a consumer says its batch.
            streams(choice.streams(), figures::perMinute, true, 44, slots, lines);
        } else {
            streams(choice.streams(), figures::perMinute, true, 125, slots, lines);
            if (choice.share() != 1) {
                // Right of the one ore: how much of what a rig brings up it is, at the most, before a map adds to it; or right of
                // the one dust, how much more of it the figure reckons with than the crusher gives before it knows the material.
                boolean bonus = choice.share() > 1;
                String said = "jei.actualgenerators.calculator.note." + (bonus ? "bonus." : "share.");
                long percent = Math.round((bonus ? choice.share() - 1 : choice.share()) * 100);
                for (int line = 1; line <= 3; line++) {
                    lines.add(PadWindowText.line(new Box("share " + line, RIGHT + 30, 117 + line * 9, RIGHT_WIDTH - 30, 9), Tone.MUTED,
                            Component.translatable(said + line, Numbers.grouped(percent))));
                }
            }
        }
    }

    /** A store makes nothing: what it holds at this size with this ring, a vault's full of one crystal under the other. */
    private static void rooms(MultiblockPlan plan, List<Slot> slots, List<Line> lines) {
        int y = GRID_Y;
        for (StoreBlockEntity.Room room : plan.rooms()) {
            String number = " " + (slots.size() + 1);
            slots.add(new Slot(new Box("what it holds" + number, RIGHT, y, 18, 18), List.of(room.of()), List.of(),
                    PadWindowText.line(new Box("nothing" + number, RIGHT, y + 10, 0, 0), Tone.LIGHT, Component.empty()), room.wholly()));
            lines.add(PadWindowText.line(new Box("how much it holds" + number, RIGHT + 21, y + 5, RIGHT_WIDTH - 21, 9), Tone.TEXT, room.shortly()));
            y += GRID_PITCH + 2;
        }
    }

    private static int fact(List<Line> lines, int y, Component text) {
        lines.add(PadWindowText.line(new Box("a fact at " + y, RIGHT, y, RIGHT_WIDTH, 9), Tone.TEXT, text));
        return y + 10;
    }

    /** What the figure stands on, in two lines under it: the ground's heat or the sky. */
    private static void note(Choice choice, List<Line> lines) {
        String of = choice.key().equals("depth") ? "depth" : "sky";
        for (int line = 1; line <= 2; line++) {
            lines.add(PadWindowText.line(new Box("note " + line, RIGHT, 127 + line * 9, RIGHT_WIDTH, 9), Tone.MUTED,
                    Component.translatable("jei.actualgenerators.calculator.note." + of + "." + line)));
        }
    }

    /** The thing it is reckoned with, a step to either side, and which of how many it is. */
    private static void chooser(Calculator calculator, Choice choice, List<Button> buttons, List<Slot> slots, List<Line> lines, List<Count> counts) {
        Stream face = choice.face();
        int x = RIGHT;
        if (face != null) {
            slots.add(new Slot(new Box("the recipe", x, 20, 18, 18), one(face), of(face, face.amount()),
                    PadWindowText.line(new Box("nothing", x, 30, 0, 0), Tone.LIGHT, Component.empty()), Component.empty()));
            x += 21;
        }
        if (calculator.can(Act.CHOICE, 0, 1)) {
            buttons.add(Button.step(new Box("the one before", x, 24, STEP, STEP), Icons.BEFORE, Act.CHOICE, 0, -1));
            buttons.add(Button.step(new Box("the next one", x + STEP + 2, 24, STEP, STEP), Icons.NEXT, Act.CHOICE, 0, 1));
            counts.add(new Count(Act.CHOICE, 0, Turn.cycle(new Box("both ways to another", x, 24, 2 * STEP + 2, STEP), 1, -1)));
            x += 2 * STEP + 5;
        }
        Component which = !choice.key().isEmpty() ? Component.translatable("jei.actualgenerators.calculator.choice." + choice.key())
                : Component.translatable("jei.actualgenerators.calculator.of", Numbers.grouped(calculator.choiceIndex() + 1), Numbers.grouped(calculator.choices().size()));
        lines.add(PadWindowText.line(new Box("which of them", x, 26, RIGHT + RIGHT_WIDTH - x, 9), Tone.MUTED, which));
    }

    /**
     * What goes in, or what comes out, one beside the other. The two crystals grown out of three things and brine lost the brine
     * here without a word: four fit, and past that the last place says how many there are besides.
     */
    public static void streams(List<Stream> all, ToDoubleFunction<Stream> perMinute, boolean made, int top, List<Slot> slots, List<Line> lines) {
        List<Stream> streams = all.stream().filter(stream -> stream.made() == made).toList();
        if (!made && !streams.isEmpty()) {
            lines.add(PadWindowText.line(new Box("the ingredients' heading", RIGHT, top, RIGHT_WIDTH, 9), Tone.MUTED,
                    Component.translatable("jei.actualgenerators.calculator.takes")));
            top += 10;
        }
        boolean tight = streams.size() * PITCH > RIGHT_WIDTH + 1;
        // An item's frame begins where the heading does.
        int x = tight ? RIGHT - 1 : RIGHT;
        int end = WIDTH - 1;
        int shown = 0;
        for (int next = x; shown < streams.size(); shown++) {
            next += pitch(streams.get(shown), perMinute, tight);
            if (next + (shown + 1 < streams.size() ? TIGHT_PITCH : 0) > end && next + after(streams, shown + 1, perMinute, tight) > end) {
                break;
            }
        }
        for (int index = 0; index < shown; index++) {
            Stream stream = streams.get(index);
            int pitch = pitch(stream, perMinute, tight);
            Box frame = new Box((made ? "product " : "ingredient ") + (index + 1), x + (pitch - 18) / 2, top, 18, 18);
            double rate = perMinute.applyAsDouble(stream);
            Line label = PadWindowText.aligned(new Box(frame.name() + "'s rate", x, top + 19, pitch, 9), Align.CENTRE, 0, Tone.TEXT,
                    stream.fluid() ? new Component[]{Component.literal(RecipePage.fluidAmount(Math.round(rate))), Component.literal(shortBuckets(Math.round(rate)))}
                            : rate < 10 ? new Component[]{Component.literal(perMinute(rate))}
                            : new Component[]{Component.literal(perMinute(rate)), Component.literal(shortCount(Math.round(rate)))});
            slots.add(new Slot(frame, one(stream), of(stream, rate), label, Component.translatable("jei.actualgenerators.calculator.a_minute",
                    stream.fluid() ? exactly(rate) + " mB" : exactly(rate))));
            x += pitch;
        }
        if (shown < streams.size()) {
            lines.add(PadWindowText.aligned(new Box(made ? LEFT_OUT_PRODUCTS : LEFT_OUT_INGREDIENTS, x, top + 5, TIGHT_PITCH, 9), Align.CENTRE, 0, Tone.MUTED,
                    Component.literal("+" + Numbers.grouped(streams.size() - shown))));
        }
    }

    private static int pitch(Stream stream, ToDoubleFunction<Stream> perMinute, boolean tight) {
        if (!tight || stream.fluid()) {
            return PITCH;
        }
        double rate = perMinute.applyAsDouble(stream);
        return Math.clamp(TextWidth.width(rate < 10 ? perMinute(rate) : shortCount(Math.round(rate))), TIGHT_PITCH, PITCH);
    }

    /** How much of the row those from here on take. */
    private static int after(List<Stream> streams, int from, ToDoubleFunction<Stream> perMinute, boolean tight) {
        return streams.stream().skip(from).mapToInt(stream -> pitch(stream, perMinute, tight)).sum();
    }

    private static List<ItemStack> one(Stream stream) {
        return stream.items().stream().map(stack -> stack.copyWithCount(1)).toList();
    }

    /** The fluids of a stream at an amount, which is what the viewer's tooltip says of them. */
    private static List<FluidStack> of(Stream stream, double millibuckets) {
        int amount = (int) Math.clamp(Math.round(millibuckets), 1, Integer.MAX_VALUE);
        return stream.fluids().stream().map(fluid -> fluid.copyWithAmount(amount)).toList();
    }

    /** "4,536", "45k", and under ten with a decimal: "2.5". */
    static String perMinute(double rate) {
        return rate < 10 && Math.abs(rate - Math.rint(rate)) > 0.049 ? Numbers.decimal(rate, 1) : PadWindowText.compact(Math.round(rate));
    }

    private static String exactly(double rate) {
        return rate < 10 && Math.abs(rate - Math.rint(rate)) > 0.0049 ? Numbers.decimal(rate, 2) : Numbers.grouped(Math.round(rate));
    }

    // ------------------------------------------------------------------ for the drawing and the test

    /** Everything that stands on the page, but the counts that sit on their slots. */
    public List<Box> boxes() {
        List<Box> boxes = new ArrayList<>();
        boxes.add(picture);
        buttons.forEach(button -> boxes.add(button.box()));
        icons.forEach(icon -> boxes.add(icon.box()));
        slots.forEach(slot -> {
            boxes.add(slot.frame());
            if (!slot.label().box().overlaps(slot.frame()) && slot.label().box().width() > 0) {
                boxes.add(slot.label().box());
            }
        });
        lines.forEach(line -> boxes.add(line.box()));
        return boxes;
    }

    /** Every line on the page, the buttons' and the slots' included. */
    public List<Line> text() {
        List<Line> all = new ArrayList<>(lines);
        buttons.stream().map(Button::line).filter(Objects::nonNull).forEach(all::add);
        slots.forEach(slot -> all.add(slot.label()));
        return all;
    }
}
