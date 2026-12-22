package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on one of our recipe pages goes. A page is the machine's own window (Symo's
 * pick of 2026-12-22, "A: our window"): slots, a tall gauge for a fluid with its amount under it,
 * the arrow with the time over it and what it draws under it, the energy bar, and at the foot of
 * a multiblock's page a strip that steps through its sizes. The pages of the recipe viewer draw
 * from this and from nothing else, and it names no class of the viewer, so a test on a server
 * without it lays out every recipe and reads the result.
 *
 * <p>It exists because the pages laid results eighteen pixels apart inside frames twenty-six
 * wide, so three results stood in each other, and a fluid said nowhere how much of it (Symo,
 * 2026-12-15: "the output slot thingies are cooked for multiple outputs ... also it doesnt say
 * how much input and output is needed for a recepie").
 *
 * @param arrowTicks how long the arrow takes to fill: the recipe's own time, bare
 * @param energy     the energy bar, or null for a machine that burns coal
 * @param total      what one operation takes in all, for the energy bar's tooltip, or null
 * @param tool       what a furnace needs in its walls, drawn as an item beside its line, or null
 */
public record RecipePage(int width, int height, List<Cell> cells, MachineLayout.Box arrow, int arrowTicks,
                         MachineLayout.@Nullable Box energy, @Nullable Component total, @Nullable Tool tool,
                         List<Line> lines, @Nullable Strip strip) {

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

    /** The coil, or the furnace, a recipe needs; the magnets of its ring, the pipe that goes down for it. */
    public record Tool(MachineLayout.Box icon, Block block) {
    }

    /**
     * The strip at the foot: a step down, the size, a step up, what the box does at that size.
     *
     * @param choice the recipe the size is for: a step down stops at the smallest box that can do it
     */
    public record Strip(MachineLayout.Box divider, MachineLayout.Box minus, MachineLayout.Box plus, boolean down, boolean up,
                        MultiblockPlan.Choice choice) {
        /** The sign on each step that is there: a step that would move nothing is not drawn. */
        List<Line> signs() {
            List<Line> signs = new ArrayList<>();
            if (down) {
                signs.add(CalculatorPage.sign(minus, "-"));
            }
            if (up) {
                signs.add(CalculatorPage.sign(plus, "+"));
            }
            return signs;
        }
    }

    /** What a page is told by: its machine's price, time and size. */
    private record Setting(int ticks, long fe, boolean energy, @Nullable Block tool, List<Component> needs,
                           @Nullable MultiblockPlan plan, MultiblockPlan.@Nullable Choice choice) {
        /** What a machine that eats a thing is told by: its time, and whether it is paid in FE. */
        static Setting eating(int ticks, boolean energy) {
            return new Setting(ticks, 0, energy, null, List.of(), null, null);
        }

        @Nullable Component draws() {
            return fe > 0 ? Component.translatable("jei.actualgenerators.per_tick", PadWindowText.compact(fe))
                    : tool != null ? Component.translatable("jei.actualgenerators.burns_coal") : null;
        }
    }

    private record Amount(boolean fluid, int amount) {
    }

    public static final int WIDTH = 174;
    /** The pages with a strip, the ones without, and the ones without that have a gauge and its amount. */
    public static final int TALL = 92;
    public static final int SHORT = 62;
    public static final int GAUGED = 74;

    private static final int SLOT = 18;
    private static final int GAUGE_HEIGHT = 55;
    private static final int GAP = 2;
    private static final int TOP = 4;
    private static final int MIDDLE = 31;
    /** The column of the arrow and its two lines, and where its middle stands while both sides fit. */
    private static final int CENTRE_WIDTH = 52;
    private static final int CENTRE_X = 75;
    private static final int LEFT = 4;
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
        // What only this recipe asks for, beside the block it is asked of: the beam of the ring's
        // magnets, the dimension the pipe has to go down in.
        Block tool = null;
        List<Component> needs = List.of();
        if (recipe.beam() > 0) {
            tool = ModBlocks.BEAM_MAGNET.get();
            needs = List.of(Component.translatable("jei.actualgenerators.beam", recipe.beam()));
        } else if (recipe.vein() != null) {
            tool = ModBlocks.DRILL_PIPE.get();
            Component names = ComponentUtils.formatList(recipe.vein().dimensions(), Component.literal(", "), RecipePage::dimension);
            needs = List.of(Component.translatable("jei.actualgenerators.under", names), names);
        }
        return lay(amounts(choice, false), amounts(choice, true),
                new Setting(figures.ticks(), figures.fe() / figures.lot(), true, tool, needs, plan, choice), TALL);
    }

    /** A dimension's name where we have one, else its id made readable: "the_bumblezone" as "The Bumblezone". */
    static Component dimension(ResourceLocation id) {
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
                new Setting(figures.ticks(), figures.fe() / figures.lot(), !byHand, byHand ? ModBlocks.CRUDE_BLAST_FURNACE.get() : plan.coil(),
                        List.of(Component.translatable("jei.actualgenerators.heat", recipe.heat())), plan, choice), TALL);
    }

    /** Whether a recipe's page is the Crude Blast Furnace's: where it can run there and the furnace can be had. */
    public static boolean byHand(BlastSmeltingRecipe recipe, @Nullable Object crude) {
        return crude != null && CrudeBlastFurnaceBlockEntity.runs(recipe, CrudeBlastFurnaceBlockEntity.heat());
    }

    /** Whether a furnace that can be had runs a recipe at all: one no furnace runs has no page. */
    public static boolean hasAPage(BlastSmeltingRecipe recipe, @Nullable Object crude, @Nullable Object electric) {
        return byHand(recipe, crude)
                || electric != null && ElectricBlastFurnaceBlockEntity.runs(recipe, MultiblockPlan.coils().getLast().heat());
    }

    public static RecipePage of(CrushingRecipe recipe) {
        int ticks = recipe.ticks() > 0 ? recipe.ticks() : ServerConfig.valueOr(ServerConfig.CRUSHER_TICKS, 100);
        return lay(List.of(new Amount(false, recipe.inputCount())), List.of(new Amount(false, recipe.result().getCount())),
                new Setting(ticks, EnergyTier.perTick(ServerConfig.CRUSHER_ENERGY_TIER, 1), true, null, List.of(), null, null), SHORT);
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
                ? PadWindowText.aligned(new MachineLayout.Box("what it is worth", CENTRE_X - CENTRE_WIDTH / 2, MIDDLE + 10, CENTRE_WIDTH, 9),
                        Align.CENTRE, 0, Tone.TEXT, worth)
                : PadWindowText.line(new MachineLayout.Box("what it is worth", x, MIDDLE - 4, (energy ? RIGHT : WIDTH - LEFT) - x, 9),
                        Tone.TEXT, worth);
        return page.with(line, ticks > 0, energy ? worth[0] : null);
    }

    /** A bucket of a fluid a machine brings up beside its work, and what it does for it, in words. */
    public static RecipePage byproduct(int millibuckets, Component... price) {
        RecipePage page = lay(List.of(), List.of(new Amount(true, millibuckets)), Setting.eating(0, true), GAUGED);
        return page.with(PadWindowText.line(new MachineLayout.Box("what it takes", LEFT, MIDDLE - 4,
                CENTRE_X - ARROW_WIDTH / 2 - 2 - LEFT, 9), Tone.TEXT, price), false, price[0]);
    }

    /** The page with one more line and what the energy bar says, and without its time where that is no figure of it. */
    private RecipePage with(Line line, boolean timed, @Nullable Component total) {
        List<Line> all = new ArrayList<>(timed ? lines : List.of());
        all.add(line);
        return new RecipePage(width, height, cells, arrow, timed ? arrowTicks : 100, energy, total, tool, List.copyOf(all), strip);
    }

    private static List<Amount> amounts(MultiblockPlan.Choice choice, boolean made) {
        return choice.streams().stream().filter(stream -> stream.made() == made)
                .map(stream -> new Amount(stream.fluid(), stream.amount())).toList();
    }

    /** "5 s" for a hundred ticks, "1.5 s" for thirty. */
    public static Component seconds(int ticks) {
        String seconds = ticks % 20 == 0 ? Numbers.grouped(ticks / 20)
                : ticks < 20 && ticks % 2 != 0 ? String.format(java.util.Locale.ROOT, "%.2f", ticks / 20.0)
                : String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
        return Component.translatable("jei.actualgenerators.seconds", seconds);
    }

    /** "250 mB" under a bucket, buckets from there up ("4 B", "1.25 B"): one a gauge has room for. */
    public static String fluidAmount(long millibuckets) {
        String written = PadWindowText.buckets(millibuckets);
        int unit = written.endsWith("mB") ? 2 : 1;
        return written.substring(0, written.length() - unit) + " " + written.substring(written.length() - unit);
    }

    // ------------------------------------------------------------------ the layout

    /** One side of the page, laid out from its left edge. */
    private record Side(int width, List<Cell> cells) {
    }

    private static RecipePage lay(List<Amount> inputs, List<Amount> outputs, Setting setting, int height) {
        int most = setting.tool() == null ? 3 : 2;
        int roomLeft = CENTRE_X - CENTRE_WIDTH / 2 - LEFT;
        int roomRight = RIGHT - CENTRE_X - CENTRE_WIDTH / 2;
        Side in = side(inputs, false, roomLeft, most);
        Side out = side(outputs, true, roomRight, most);
        // The arrow keeps its place from page to page, and gives way only where a side needs the room.
        int middle = CENTRE_X;
        if (in.width() > roomLeft) {
            middle = LEFT + in.width() + CENTRE_WIDTH / 2;
        } else if (out.width() > roomRight) {
            middle = Math.max(LEFT + in.width() + CENTRE_WIDTH / 2, RIGHT - out.width() - CENTRE_WIDTH / 2);
        }
        int up = setting.tool() == null ? 0 : -6;
        List<Cell> cells = new ArrayList<>();
        // A gauge stands down to where the tool is, so beside a tool it goes to the edge of the page.
        boolean aside = setting.tool() != null && inputs.stream().anyMatch(Amount::fluid);
        shift(in.cells(), aside ? LEFT : middle - CENTRE_WIDTH / 2 - in.width(), up, cells);
        shift(out.cells(), middle + CENTRE_WIDTH / 2, up, cells);

        List<Line> lines = new ArrayList<>();
        int left = middle - CENTRE_WIDTH / 2;
        lines.add(PadWindowText.aligned(new MachineLayout.Box("the time", left, MIDDLE + up - 18, CENTRE_WIDTH, 9),
                Align.CENTRE, 0, Tone.TEXT, seconds(setting.ticks())));
        if (setting.draws() != null) {
            lines.add(PadWindowText.aligned(new MachineLayout.Box("what it draws", left, MIDDLE + up + 10, CENTRE_WIDTH, 9),
                    Align.CENTRE, 0, Tone.TEXT, setting.draws()));
        }
        Tool tool = null;
        if (setting.tool() != null) {
            int x = aside ? LEFT + in.width() + 2 : 26;
            tool = new Tool(new MachineLayout.Box("the coil it needs", x, 51, 16, 16), setting.tool());
            lines.add(PadWindowText.line(new MachineLayout.Box("the heat it needs", x + 19, 56, ENERGY_X - 3 - x - 19, 9), Tone.TEXT,
                    setting.needs().toArray(Component[]::new)));
        }
        Strip strip = setting.plan() == null ? null : strip(setting.plan(), setting.choice(), lines);
        return new RecipePage(WIDTH, height, List.copyOf(cells),
                new MachineLayout.Box("the arrow", middle - ARROW_WIDTH / 2, MIDDLE + up - ARROW_HEIGHT / 2, ARROW_WIDTH, ARROW_HEIGHT),
                setting.ticks(),
                setting.energy() ? new MachineLayout.Box("the energy bar", ENERGY_X, TOP, 14, GAUGE_HEIGHT) : null,
                setting.fe() > 0 ? Component.translatable("jei.actualgenerators.total", Numbers.grouped(setting.fe() * setting.ticks())) : null,
                tool, List.copyOf(lines), strip);
    }

    /**
     * The items in as few rows as the room allows, then a gauge a fluid, each as wide as its
     * amount; the items stand next to the arrow on the way in and on the way out.
     */
    private static Side side(List<Amount> amounts, boolean output, int room, int most) {
        List<Amount> items = amounts.stream().filter(amount -> !amount.fluid()).toList();
        List<Amount> fluids = amounts.stream().filter(Amount::fluid).toList();
        int gauges = 0;
        for (Amount fluid : fluids) {
            gauges += gaugeWidth(fluid) + GAP;
        }
        int rows = 1;
        while (rows < most && columns(items.size(), rows) * SLOT + gauges > room) {
            rows++;
        }
        int columns = columns(items.size(), rows);
        int width = columns * SLOT + gauges - (items.isEmpty() && gauges > 0 ? GAP : 0);
        String what = output ? "a result" : "an ingredient";
        List<Cell> cells = new ArrayList<>();
        int itemsX = output ? 0 : width - columns * SLOT;
        for (int index = 0; index < items.size(); index++) {
            int inColumn = Math.min(rows, items.size() - index / rows * rows);
            int x = itemsX + index / rows * SLOT;
            int y = MIDDLE - inColumn * SLOT / 2 + index % rows * SLOT;
            cells.add(new Cell(output, false, items.get(index).amount(),
                    new MachineLayout.Box(what + "'s frame " + (index + 1), x, y, SLOT, SLOT), null));
        }
        int x = output ? columns * SLOT + (columns > 0 ? GAP : 0) : 0;
        for (int index = 0; index < fluids.size(); index++) {
            Amount fluid = fluids.get(index);
            int wide = gaugeWidth(fluid);
            cells.add(new Cell(output, true, fluid.amount(),
                    new MachineLayout.Box(what + "'s gauge " + (index + 1), x + (wide - SLOT) / 2, TOP, SLOT, GAUGE_HEIGHT),
                    PadWindowText.aligned(new MachineLayout.Box(what + "'s amount " + (index + 1), x, TOP + GAUGE_HEIGHT + 2, wide, 9),
                            Align.CENTRE, 0, Tone.TEXT, Component.literal(fluidAmount(fluid.amount())))));
            x += wide + GAP;
        }
        return new Side(width, cells);
    }

    private static int columns(int items, int rows) {
        return (items + rows - 1) / rows;
    }

    private static int gaugeWidth(Amount fluid) {
        return Math.max(SLOT, TextWidth.width(fluidAmount(fluid.amount())) + 1);
    }

    private static void shift(List<Cell> from, int dx, int dy, List<Cell> into) {
        for (Cell cell : from) {
            // A gauge is as tall as the page has room for and never moves up.
            into.add(new Cell(cell.output(), cell.fluid(), cell.amount(), moved(cell.frame(), dx, cell.fluid() ? 0 : dy),
                    cell.label() == null ? null : new Line(moved(cell.label().box(), dx, 0), cell.label().align(), cell.label().lead(),
                            cell.label().tone(), cell.label().name(), cell.label().forms())));
        }
    }

    private static MachineLayout.Box moved(MachineLayout.Box box, int dx, int dy) {
        return new MachineLayout.Box(box.name(), box.x() + dx, box.y() + dy, box.width(), box.height());
    }

    private static Strip strip(MultiblockPlan plan, MultiblockPlan.Choice choice, List<Line> lines) {
        MultiblockPlan.Figures figures = plan.figures(choice);
        lines.add(PadWindowText.aligned(new MachineLayout.Box("the size", 16, 79, 42, 9), Align.CENTRE, 0, Tone.TEXT, plan.sizeName()));
        MachineLayout.Box lot = new MachineLayout.Box("what the box does", 73, 79, 97, 9);
        lines.add(figures.fe() > 0
                ? PadWindowText.aligned(lot, Align.RIGHT, 0, Tone.TEXT,
                        Component.translatable("jei.actualgenerators.batch", Numbers.grouped(figures.lot()), Numbers.grouped(figures.fe())),
                        Component.translatable("jei.actualgenerators.batch", Numbers.grouped(figures.lot()), PadWindowText.compact(figures.fe())))
                : PadWindowText.aligned(lot, Align.RIGHT, 0, Tone.TEXT,
                        Component.translatable("jei.actualgenerators.batch.fuel", Numbers.grouped(figures.lot()))));
        Extent extent = plan.sliders()[0];
        MultiblockPlan smaller = plan.copy();
        smaller.step(extent, -1);
        return new Strip(new MachineLayout.Box("the line over the strip", 0, 73, WIDTH, 1),
                new MachineLayout.Box("the step down", 4, 77, 11, 11), new MachineLayout.Box("the step up", 59, 77, 11, 11),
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
        if (strip != null) {
            boxes.add(strip.divider());
            boxes.add(strip.minus());
            boxes.add(strip.plus());
        }
        return boxes;
    }

    /** Every line of the page, a fluid's amount and the signs on the steps included. */
    public List<Line> text() {
        List<Line> all = new ArrayList<>(lines);
        if (strip != null) {
            all.addAll(strip.signs());
        }
        for (Cell cell : cells) {
            if (cell.label() != null) {
                all.add(cell.label());
            }
        }
        return all;
    }
}
