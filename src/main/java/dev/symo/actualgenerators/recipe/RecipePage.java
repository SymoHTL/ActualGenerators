package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on one of our recipe pages goes. A page is the machine's own window: slots, a
 * tall gauge for a fluid with its amount under it, the arrow with the time over it and what it
 * draws under it, the energy bar, and at the foot of a multiblock's page a strip that steps
 * through its sizes. The pages of the recipe viewer draw from this and from nothing else, and it
 * names no class of the viewer, so a test on a server without it lays out every recipe and reads
 * the result.
 *
 * <p>It exists because the pages laid results eighteen pixels apart inside frames twenty-six
 * wide, so three results stood in each other, and a fluid said nowhere how much of it a recipe
 * takes or gives.
 *
 * @param arrowTicks how long the arrow takes to fill: the recipe's own time, bare
 * @param energy     the energy bar, or null for a machine that burns coal
 * @param total      what one operation takes in all, for the energy bar's tooltip, or null
 * @param tool       what a furnace needs in its walls, drawn as an item beside its line, or null
 * @param hole       where the picture of a black hole stands, in the place of a result, or null
 */
public record RecipePage(int width, int height, List<Cell> cells, MachineLayout.Box arrow, int arrowTicks,
                         MachineLayout.@Nullable Box energy, @Nullable Component total, @Nullable Tool tool,
                         List<Line> lines, @Nullable Strip strip, MachineLayout.@Nullable Box hole) {

    /**
     * One ingredient or result. An item says its amount on its stack, as in every inventory; a
     * fluid stands in a gauge and says it on the line under it. Cells come inputs first, items
     * before fluids, in the order the recipe lists them.
     */
    public record Cell(boolean output, boolean fluid, int amount, MachineLayout.Box frame, @Nullable Line label) {
        /** Where the picture inside the frame starts. */
        public int x() {
            return frame.x() + 1;
        }

        public int y() {
            return frame.y() + 1;
        }
    }

    /**
     * The coil, or the furnace, a recipe needs; the magnets of its ring, the pipe that goes down for it.
     *
     * @param need how hot, how fast or under where, for the picture's tooltip
     */
    public record Tool(MachineLayout.Box icon, Block block, Component need) {
    }

    /**
     * The strip at the foot: the size, a step down, a step up, what the box does at that size.
     *
     * @param choice the recipe the size is for: a step down stops at the smallest box that can do it
     */
    public record Strip(MachineLayout.Box divider, MachineLayout.Box minus, MachineLayout.Box plus, boolean down, boolean up,
                        MultiblockPlan.Choice choice) {
        /** The size and its two keys, for the wheel. */
        public Turn turn() {
            return CalculatorPage.number(new MachineLayout.Box("the size and its keys", 0, minus.y(), plus.x() + plus.width(), minus.height()),
                    by -> by > 0 ? up : down);
        }

        /** Each step that is there and the picture on it: a step that would move nothing is not drawn. */
        public List<Step> steps() {
            List<Step> steps = new ArrayList<>();
            if (down) {
                steps.add(new Step(minus, Icons.MINUS, -1));
            }
            if (up) {
                steps.add(new Step(plus, Icons.PLUS, 1));
            }
            return steps;
        }
    }

    /** A step of the strip: its key, the picture on it and which way it goes. */
    public record Step(MachineLayout.Box box, Icons.Icon picture, int by) {
    }

    /**
     * What a page is told by: its machine's price, time and size.
     *
     * @param caption the word over the line of what it needs, or null where the line says it itself
     * @param outcome what the two that collide come to, or null where nothing collides
     */
    private record Setting(int ticks, long fe, boolean energy, @Nullable Block tool, @Nullable Component caption, List<Component> needs,
                           @Nullable MultiblockPlan plan, MultiblockPlan.@Nullable Choice choice, ChemicalRecipe.@Nullable Outcome outcome) {
        Setting(int ticks, long fe, boolean energy, @Nullable Block tool, @Nullable Component caption, List<Component> needs,
                @Nullable MultiblockPlan plan, MultiblockPlan.@Nullable Choice choice) {
            this(ticks, fe, energy, tool, caption, needs, plan, choice, null);
        }

        /** What one operation takes in all. A collision takes the same in every ring, whatever its ticks are rounded to in a faster one. */
        long total() {
            return plan != null && choice != null && outcome != null ? plan.collisionTakes(choice) : fe * ticks;
        }

        /** What a machine that eats a thing is told by: its time, and whether it is paid in FE. */
        static Setting eating(int ticks, boolean energy) {
            return new Setting(ticks, 0, energy, null, null, List.of(), null, null);
        }

        /** Longest form first; the energy bar's tooltip has the whole number. */
        List<Component> draws() {
            return fe > 0 ? List.of(Component.translatable("jei.actualgenerators.per_tick", PadWindowText.compact(fe)),
                    Component.translatable("jei.actualgenerators.per_tick", CalculatorPage.shortCount(fe)))
                    : tool != null ? List.of(Component.translatable("jei.actualgenerators.burns_coal")) : List.of();
        }
    }

    private record Amount(boolean fluid, int amount) {
    }

    public static final int WIDTH = 174;
    /** The pages with a strip, the ones without, and the ones without that have a gauge and its amount. */
    public static final int TALL = 94;
    public static final int SHORT = 62;
    public static final int GAUGED = 74;

    private static final int SLOT = 18;
    /** The most slots in a column beside the arrow: as tall as a gauge. */
    private static final int ROWS = 3;
    private static final int GAUGE_HEIGHT = 55;
    private static final int GAP = 2;
    private static final int TOP = 4;
    private static final int MIDDLE = 31;
    /** The line under the gauges: their amounts, and between those what the recipe needs. */
    private static final int AMOUNT_Y = TOP + GAUGE_HEIGHT + 2;
    /** The column of the arrow and its two lines, and where its middle stands while both sides fit. */
    private static final int CENTRE_WIDTH = 50;
    private static final int CENTRE_X = 72;
    private static final int LEFT = 4;
    /** Between the amounts of two gauges. */
    private static final int BETWEEN = 3;
    private static final int STRIP_Y = 75;
    /** Where the energy bar starts, and what stands left of it ends. */
    private static final int ENERGY_X = 156;
    private static final int RIGHT = ENERGY_X - 3;
    private static final int ARROW_WIDTH = 24;
    private static final int ARROW_HEIGHT = 13;

    public static RecipePage of(ChemicalRecipe recipe, MultiblockPlan at) {
        MultiblockPlan plan = at.bare();
        MultiblockPlan.Choice choice = MultiblockPlan.choice(recipe);
        plan.sizeFor(choice);
        MultiblockPlan.Figures figures = plan.figures(choice);
        // What only this recipe asks for, beside the block it is asked of: the speed the ring's
        // magnets have to give the particle, the dimension the pipe has to go down in.
        Block tool = null;
        Component caption = null;
        List<Component> needs = List.of();
        if (recipe.beam() > 0) {
            tool = ModBlocks.BEAM_MAGNET.get();
            needs = List.of(BeamSpeed.collision(recipe.beam()), BeamSpeed.textAt(recipe.beam()));
        } else if (recipe.vein() != null) {
            tool = ModBlocks.DRILL_PIPE.get();
            Component names = ComponentUtils.formatList(recipe.vein().dimensions(), Component.literal(", "), RecipePage::dimension);
            String key = "jei.actualgenerators.vein.dimension" + (recipe.vein().dimensions().size() == 1 ? "" : "s");
            caption = Component.translatable(key, Component.empty());
            needs = List.of(Component.translatable(key, names), names);
        }
        List<Amount> made = recipe.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE ? List.of(new Amount(false, 1)) : amounts(choice, true);
        return lay(amounts(choice, false), made, new Setting(figures.ticks(), figures.fe() / figures.lot(), true, tool, caption, needs, plan,
                choice, recipe.beam() > 0 ? recipe.outcome() : null), TALL);
    }

    /** "They collide at 0.132 c (7 TeV)", and for the speed at which everything breaks up that. */
    private static Component collideAt(ChemicalRecipe.@Nullable Outcome outcome, Component speed) {
        return Component.translatable(outcome == ChemicalRecipe.Outcome.BREAK_UP ? "jei.actualgenerators.break_up.at" : "gui.actualgenerators.collider.at", speed);
    }

    /** A dimension's name where we have one, else its id made readable: "the_bumblezone" as "The Bumblezone". */
    public static Component dimension(ResourceLocation id) {
        StringBuilder words = new StringBuilder();
        for (String word : id.getPath().split("[_/]")) {
            if (!word.isEmpty()) {
                words.append(words.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return Component.translatableWithFallback("jei.actualgenerators.dimension." + id.toLanguageKey(), words.toString());
    }

    /**
     * A furnace recipe on the coolest furnace that runs it: the crude one where it can, else the
     * electric one on the coolest coils that are hot enough. Either is null where a pack took it out,
     * and a recipe neither runs is not asked for ({@link #hasAPage}).
     */
    public static RecipePage of(BlastSmeltingRecipe recipe, @Nullable MultiblockPlan crude, @Nullable MultiblockPlan electric) {
        MultiblockPlan.Choice choice = MultiblockPlan.choice(recipe);
        boolean byHand = byHand(recipe, crude);
        MultiblockPlan plan = (byHand ? crude : electric).bare();
        if (!byHand) {
            plan.coilFor(recipe.heat());
        }
        MultiblockPlan.Figures figures = plan.figures(choice);
        return lay(amounts(choice, false), amounts(choice, true),
                new Setting(figures.ticks(), figures.fe() / figures.lot(), !byHand, byHand ? ModBlocks.CRUDE_BLAST_FURNACE.get() : plan.coil(), null,
                        List.of(Component.translatable("jei.actualgenerators.heat", Numbers.grouped(recipe.heat()))), plan, choice), TALL);
    }

    /** Whether a recipe's page is the Crude Blast Furnace's: where it can run there and the furnace can be had. */
    public static boolean byHand(BlastSmeltingRecipe recipe, @Nullable Object crude) {
        return crude != null && recipe.runsAt(CrudeBlastFurnaceBlockEntity.heat());
    }

    /** Whether a furnace that can be had runs a recipe at all: one no furnace runs has no page. */
    public static boolean hasAPage(BlastSmeltingRecipe recipe, @Nullable Object crude, @Nullable Object electric) {
        return byHand(recipe, crude)
                || electric != null && recipe.runsAt(MultiblockPlan.coils().getLast().heat());
    }

    public static RecipePage of(CrushingRecipe recipe, MultiblockPlan at) {
        MultiblockPlan plan = at.bare();
        MultiblockPlan.Choice choice = MultiblockPlan.choice(recipe);
        MultiblockPlan.Figures figures = plan.figures(choice);
        return lay(amounts(choice, false), amounts(choice, true),
                new Setting(figures.ticks(), figures.fe() / figures.lot(), true, null, null, List.of(), plan, choice), TALL);
    }

    /**
     * What one thing is worth to a machine that eats it: the thing, the time it lasts where that
     * is a figure, what is left of it, and what it pays in words on the right.
     *
     * @param ticks   how long one lasts, or nought where that is no figure of the thing
     * @param energy  whether the worth is FE, for the bar
     * @param returns whether something of it comes back out
     * @param worth   what it pays, the longest form first: beside the arrow, or under it where
     *                what comes back stands beside it
     */
    public static RecipePage worth(int ticks, boolean energy, boolean returns, Component... worth) {
        List<Amount> back = returns ? List.of(new Amount(false, 1)) : List.of();
        RecipePage page = lay(List.of(new Amount(false, 1)), back, Setting.eating(ticks, energy), SHORT);
        int x = CENTRE_X + CENTRE_WIDTH / 2;
        Line line = returns
                // One slot on either side ends above this line, so it may be wider than the arrow's column.
                ? PadWindowText.aligned(new MachineLayout.Box("what it is worth", CENTRE_X - CENTRE_WIDTH, MIDDLE + 10, 2 * CENTRE_WIDTH, 9),
                        Align.CENTRE, 0, Tone.TEXT, worth)
                : PadWindowText.line(new MachineLayout.Box("what it is worth", x, MIDDLE - 4, (energy ? RIGHT : WIDTH - LEFT) - x, 9),
                        Tone.TEXT, worth);
        return page.with(line, ticks > 0, energy ? worth[0] : null);
    }

    /**
     * A bucket of a fluid a machine brings up beside its work: how long it takes one of this size, and what that one does
     * meanwhile, in words.
     */
    public static RecipePage byproduct(int millibuckets, int ticks, Component size, Component... price) {
        RecipePage page = lay(List.of(), List.of(new Amount(true, millibuckets)), Setting.eating(ticks, true), GAUGED);
        // Up to the arrow, where an ingredient would stand, and the size where another page says what it draws.
        return page.with(PadWindowText.aligned(new MachineLayout.Box("what it takes", LEFT, MIDDLE - 4,
                        CENTRE_X - ARROW_WIDTH / 2 - 4 - LEFT, 9), Align.RIGHT, 0, Tone.TEXT, price), true, price[0])
                .with(PadWindowText.aligned(new MachineLayout.Box("the size it is for", CENTRE_X - CENTRE_WIDTH / 2, MIDDLE + 10, CENTRE_WIDTH, 9),
                        Align.CENTRE, 0, Tone.TEXT, size), true, price[0]);
    }

    /** The page with one more line and what the energy bar says, and without its time where that is no figure of it. */
    private RecipePage with(Line line, boolean timed, @Nullable Component total) {
        List<Line> all = new ArrayList<>(timed ? lines : List.of());
        all.add(line);
        return new RecipePage(width, height, cells, arrow, timed ? arrowTicks : 100, energy, total, tool, List.copyOf(all), strip, hole);
    }

    private static List<Amount> amounts(MultiblockPlan.Choice choice, boolean made) {
        return choice.streams().stream().filter(stream -> stream.made() == made)
                .map(stream -> new Amount(stream.fluid(), stream.amount())).toList();
    }

    /** "5 s" for a hundred ticks, "1.5 s" for thirty. */
    public static Component seconds(int ticks) {
        String seconds = ticks % 20 == 0 ? Numbers.grouped(ticks / 20)
                : ticks < 20 && ticks % 2 != 0 ? Numbers.decimal(ticks / 20.0, 2)
                : Numbers.decimal(ticks / 20.0, 1);
        return Component.translatable("jei.actualgenerators.seconds", seconds);
    }

    /** "250 mB" under a bucket, buckets from there up ("4 B", "1.25 B"): one a gauge has room for. */
    public static String fluidAmount(long millibuckets) {
        String written = PadWindowText.buckets(millibuckets);
        int unit = written.endsWith("mB") ? 2 : 1;
        return written.substring(0, written.length() - unit).strip() + " " + written.substring(written.length() - unit);
    }

    // ------------------------------------------------------------------ the layout

    /** One side of the page, laid out from the arrow's column outward: how much of the page it needs, and its cells. */
    private record Side(int width, List<Cell> cells) {
    }

    private static RecipePage lay(List<Amount> inputs, List<Amount> outputs, Setting setting, int height) {
        int roomLeft = CENTRE_X - CENTRE_WIDTH / 2;
        int roomRight = WIDTH - CENTRE_X - CENTRE_WIDTH / 2;
        Side in = side(inputs, false);
        Side out = side(outputs, true);
        // The arrow has one place on every page, and gives way only where a pack's recipe has more on
        // one side than the page has room for.
        int middle = in.width() > roomLeft ? in.width() + CENTRE_WIDTH / 2
                : out.width() > roomRight ? Math.max(in.width() + CENTRE_WIDTH / 2, WIDTH - out.width() - CENTRE_WIDTH / 2) : CENTRE_X;
        List<Cell> cells = new ArrayList<>();
        int left = middle - CENTRE_WIDTH / 2;
        shift(in.cells(), left, cells);
        shift(out.cells(), middle + CENTRE_WIDTH / 2, cells);

        List<Line> lines = new ArrayList<>();
        lines.add(PadWindowText.aligned(new MachineLayout.Box("the time", left, MIDDLE - 18, CENTRE_WIDTH, 9),
                Align.CENTRE, 0, Tone.TEXT, seconds(setting.ticks())));
        if (!setting.draws().isEmpty()) {
            lines.add(PadWindowText.aligned(new MachineLayout.Box("what it draws", left, MIDDLE + 10, CENTRE_WIDTH, 9),
                    Align.CENTRE, 0, Tone.TEXT, setting.draws().toArray(Component[]::new)));
        }
        Tool tool = null;
        MachineLayout.Box hole = null;
        if (setting.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE) {
            hole = cells.removeLast().frame();
        }
        if (setting.outcome() != null && setting.tool() != null) {
            tool = new Tool(new MachineLayout.Box("the coil it needs", middle - ARROW_WIDTH / 2, AMOUNT_Y - 4, 16, 16), setting.tool(),
                    collideAt(setting.outcome(), BeamSpeed.collisionInFull(setting.choice().beam())));
            collides(setting, cells, tool, lines);
        } else if (setting.tool() != null) {
            int under = middle - ARROW_WIDTH / 2;
            tool = new Tool(new MachineLayout.Box("the coil it needs", under, AMOUNT_Y - 4, 16, 16), setting.tool(), setting.needs().getFirst());
            // A fluid result's amount stands where the words would: the picture's tooltip has them too.
            if (outputs.stream().noneMatch(Amount::fluid)) {
                int x = under + 19;
                List<Component> needs = setting.needs();
                // Names that are too long to stand behind their word have it over them, up to the energy bar;
                // a pack's third result reaches down there, and then the line says what it has room for.
                MachineLayout.Box over = new MachineLayout.Box("the word for what it needs", x, AMOUNT_Y - 10, RIGHT - x, 9);
                if (setting.caption() != null && cells.stream().noneMatch(cell -> cell.frame().overlaps(over))) {
                    lines.add(PadWindowText.line(over, Tone.TEXT, setting.caption()));
                    needs = needs.subList(1, needs.size());
                }
                lines.add(PadWindowText.line(new MachineLayout.Box("the heat it needs", x, AMOUNT_Y, WIDTH - LEFT - x, 9), Tone.TEXT,
                        needs.toArray(Component[]::new)));
            }
        }
        Strip strip = setting.plan() == null ? null : strip(setting.plan(), setting.choice(), lines);
        return new RecipePage(WIDTH, height, List.copyOf(cells),
                new MachineLayout.Box("the arrow", middle - ARROW_WIDTH / 2, MIDDLE - ARROW_HEIGHT / 2, ARROW_WIDTH, ARROW_HEIGHT),
                setting.ticks(),
                setting.energy() ? new MachineLayout.Box("the energy bar", ENERGY_X, TOP, 14, GAUGE_HEIGHT) : null,
                setting.fe() > 0 ? Component.translatable("jei.actualgenerators.total", Numbers.grouped(setting.total())) : null,
                tool, List.copyOf(lines), strip, hole);
    }

    /**
     * The speed over everything, what one collision takes in all beside the magnets, and over that, for the pairs that break up, whose page
     * this is. A pack's recipe with three things on a side reaches up to the first line and down to the last: then the speed stands beside the
     * magnets. Their tooltip says it with all its digits.
     */
    private static void collides(Setting setting, List<Cell> cells, Tool tool, List<Line> lines) {
        int x = tool.icon().x() + 18;
        MachineLayout.Box top = new MachineLayout.Box("how fast they collide", LEFT, TOP - 1, RIGHT - LEFT, 9);
        MachineLayout.Box under = new MachineLayout.Box("whose page it is", x, AMOUNT_Y - 9, RIGHT - x, 9);
        boolean flat = cells.stream().noneMatch(cell -> cell.frame().overlaps(top) || cell.frame().overlaps(under));
        if (flat) {
            lines.add(PadWindowText.aligned(top, Align.CENTRE, 0, Tone.TEXT, setting.needs().toArray(Component[]::new)));
            if (setting.outcome() == ChemicalRecipe.Outcome.BREAK_UP) {
                lines.add(PadWindowText.line(under, Tone.TEXT, Component.translatable("jei.actualgenerators.break_up")));
            }
        }
        if (cells.stream().noneMatch(cell -> cell.output() && cell.fluid())) {
            MachineLayout.Box beside = new MachineLayout.Box("what it takes in all", x, AMOUNT_Y + 1, WIDTH - LEFT - x, 9);
            lines.add(flat ? PadWindowText.line(beside, Tone.TEXT,
                    Component.translatable("jei.actualgenerators.total", Numbers.grouped(setting.total())),
                    Component.translatable("jei.actualgenerators.total", PadWindowText.compact(setting.total())))
                    : PadWindowText.line(beside, Tone.TEXT, setting.needs().getLast()));
        }
    }

    /**
     * The items in columns of at most three beside the arrow, then a gauge a fluid. The gauges
     * stand as close as their amounts let them: an amount is wider than its gauge, and reaches
     * under the slots beside it. A side is laid out as a result's, and an ingredient's is the same
     * thing seen in the mirror, its slots read from left to right all the same.
     */
    private static Side side(List<Amount> amounts, boolean output) {
        List<Amount> items = amounts.stream().filter(amount -> !amount.fluid()).toList();
        List<Amount> fluids = amounts.stream().filter(Amount::fluid).toList();
        String what = output ? "a result" : "an ingredient";
        List<Cell> cells = new ArrayList<>();
        int columns = (items.size() + ROWS - 1) / ROWS;
        int rows = columns == 0 ? 0 : (items.size() + columns - 1) / columns;
        int left = output ? 0 : -columns * SLOT;
        for (int index = 0; index < items.size(); index++) {
            cells.add(new Cell(output, false, items.get(index).amount(), new MachineLayout.Box(what + "'s frame " + (index + 1),
                    left + index % columns * SLOT, MIDDLE - rows * SLOT / 2 + index / columns * SLOT, SLOT, SLOT), null));
        }
        int width = columns * SLOT;
        // The middle of a gauge, and where the amount of the one before it ends.
        int middle = width + (columns == 0 ? 0 : GAP) + SLOT / 2;
        int taken = Integer.MIN_VALUE;
        for (int index = 0; index < fluids.size(); index++) {
            int wide = amountWidth(fluids.get(index));
            if (index > 0) {
                middle = Math.max(middle + SLOT + GAP, taken + BETWEEN + wide / 2);
            }
            taken = middle + (wide + 1) / 2;
            width = middle + SLOT / 2;
            int centre = output ? middle : -middle;
            cells.add(new Cell(output, true, fluids.get(index).amount(),
                    new MachineLayout.Box(what + "'s gauge " + (index + 1), centre - SLOT / 2, TOP, SLOT, GAUGE_HEIGHT),
                    PadWindowText.aligned(new MachineLayout.Box(what + "'s amount " + (index + 1), centre - wide / 2, AMOUNT_Y, wide, 9),
                            Align.CENTRE, 0, Tone.TEXT, Component.literal(fluidAmount(fluids.get(index).amount())))));
        }
        // The results end before the energy bar; an amount may reach under it.
        return new Side(Math.max(width + (output ? WIDTH - ENERGY_X + GAP : 0), taken), cells);
    }

    /** An even number, so that a gauge's amount has the gauge's own middle. */
    private static int amountWidth(Amount fluid) {
        return Math.max(SLOT, (TextWidth.width(fluidAmount(fluid.amount())) + 1) / 2 * 2);
    }

    private static void shift(List<Cell> from, int dx, List<Cell> into) {
        for (Cell cell : from) {
            into.add(new Cell(cell.output(), cell.fluid(), cell.amount(), moved(cell.frame(), dx),
                    cell.label() == null ? null : new Line(moved(cell.label().box(), dx), cell.label().align(), cell.label().lead(),
                            cell.label().tone(), cell.label().name(), cell.label().forms())));
        }
    }

    private static MachineLayout.Box moved(MachineLayout.Box box, int dx) {
        return new MachineLayout.Box(box.name(), box.x() + dx, box.y(), box.width(), box.height());
    }

    private static Strip strip(MultiblockPlan plan, MultiblockPlan.Choice choice, List<Line> lines) {
        MultiblockPlan.Figures figures = plan.figures(choice);
        lines.add(PadWindowText.aligned(new MachineLayout.Box("the size", LEFT, STRIP_Y + 6, 42, 9), Align.LEFT, 0, Tone.TEXT, plan.sizeName()));
        MachineLayout.Box lot = new MachineLayout.Box("what the box does", 73, STRIP_Y + 6, 97, 9);
        lines.add(figures.fe() > 0
                ? PadWindowText.aligned(lot, Align.RIGHT, 0, Tone.TEXT,
                        Component.translatable("jei.actualgenerators.batch", Numbers.grouped(figures.lot()), Numbers.grouped(figures.fe())),
                        Component.translatable("jei.actualgenerators.batch", Numbers.grouped(figures.lot()), PadWindowText.compact(figures.fe())))
                : PadWindowText.aligned(lot, Align.RIGHT, 0, Tone.TEXT,
                        Component.translatable("jei.actualgenerators.batch.fuel", Numbers.grouped(figures.lot()))));
        Extent extent = plan.sliders()[0];
        MultiblockPlan smaller = plan.copy();
        smaller.step(extent, -1);
        return new Strip(new MachineLayout.Box("the line over the strip", 0, STRIP_Y, WIDTH, 1),
                new MachineLayout.Box("the step down", 47, STRIP_Y + 4, 11, 11), new MachineLayout.Box("the step up", 59, STRIP_Y + 4, 11, 11),
                plan.canStep(extent, -1) && (smaller.runs(choice) || !plan.runs(choice) || plan.hasCoils()), plan.canStep(extent, 1), choice);
    }

    // ------------------------------------------------------------------ for the drawing and the test

    /** Everything the page draws, for a test that nothing stands in anything else. */
    public List<MachineLayout.Box> boxes() {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        for (Cell cell : cells) {
            boxes.add(cell.frame());
        }
        lines.forEach(line -> boxes.add(line.box()));
        for (Cell cell : cells) {
            if (cell.label() != null) {
                boxes.add(cell.label().box());
            }
        }
        boxes.add(arrow);
        if (energy != null) {
            boxes.add(energy);
        }
        if (tool != null) {
            boxes.add(tool.icon());
        }
        if (hole != null) {
            boxes.add(hole);
        }
        if (strip != null) {
            boxes.add(strip.divider());
            boxes.add(strip.minus());
            boxes.add(strip.plus());
        }
        return boxes;
    }

    /** Every line of the page, a fluid's amount included. */
    public List<Line> text() {
        List<Line> all = new ArrayList<>(lines);
        for (Cell cell : cells) {
            if (cell.label() != null) {
                all.add(cell.label());
            }
        }
        return all;
    }
}
