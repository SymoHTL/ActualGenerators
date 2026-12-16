package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.MachineLayout;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on one of our recipe pages goes: every ingredient and result with the frame
 * round it and its amount written beside it, the arrow, and the line under them. The pages of
 * the recipe viewer draw from this and from nothing else, and it names no class of the viewer,
 * so a test on a server without it lays out every recipe and reads the result.
 *
 * <p>It exists because the pages laid results eighteen pixels apart inside frames twenty-six
 * wide, so three results stood in each other, and a fluid said nowhere how much of it (Symo,
 * 2026-12-15: "the output slot thingies are cooked for multiple outputs ... also it doesnt say
 * how much input and output is needed for a recepie").
 */
public record RecipePage(int width, int height, List<Cell> cells, MachineLayout.Box arrow, MachineLayout.Box text) {
    /** Rows a page of each kind has room for; a recipe with more ingredients or results is a longer page. */
    public static final int CHEMICAL_ROWS = 3;
    public static final int BLAST_ROWS = 2;
    public static final int CRUSHING_ROWS = 1;

    /**
     * One ingredient or result: where its sixteen-pixel picture goes, the frame drawn round it,
     * and where its amount is written. Cells come inputs first, items before fluids.
     */
    public record Cell(boolean output, boolean fluid, int x, int y, MachineLayout.Box frame, MachineLayout.Box label,
                       String amount) {
    }

    /** What a cell holds: an item count or millibuckets. */
    public record Amount(boolean fluid, int amount) {
        /**
         * "x2" for items, "250 mB" for a fluid; from ten buckets up a fluid is written in buckets
         * ("16 B", "12.5 B"), so every amount a recipe can name fits the room beside its slot.
         */
        String text() {
            if (!fluid) {
                return "x" + Numbers.grouped(amount);
            }
            if (amount < 10_000) {
                return Numbers.grouped(amount) + " mB";
            }
            String buckets = amount % 1000 == 0 ? Numbers.grouped(amount / 1000)
                    : String.format(java.util.Locale.ROOT, "%.3f", amount / 1000.0).replaceAll("0+$", "");
            return buckets + " B";
        }
    }

    public static RecipePage of(ChemicalRecipe recipe) {
        return lay(CHEMICAL_ROWS,
                amounts(recipe.ingredients(), recipe.fluidIngredients()), results(recipe.results(), recipe.fluidResults()));
    }

    public static RecipePage of(BlastSmeltingRecipe recipe) {
        return lay(BLAST_ROWS,
                amounts(recipe.ingredients(), recipe.fluidIngredients()), results(recipe.results(), recipe.fluidResults()));
    }

    public static RecipePage of(CrushingRecipe recipe) {
        return lay(CRUSHING_ROWS,
                List.of(new Amount(false, recipe.inputCount())), List.of(new Amount(false, recipe.result().getCount())));
    }

    /** The page of a kind with nothing on it: the size the viewer is told before it has a recipe. */
    public static RecipePage empty(int rows) {
        return lay(rows, List.of(), List.of());
    }

    private static List<Amount> amounts(List<SizedIngredient> items, List<SizedFluidIngredient> fluids) {
        List<Amount> amounts = new ArrayList<>();
        items.forEach(item -> amounts.add(new Amount(false, item.count())));
        fluids.forEach(fluid -> amounts.add(new Amount(true, fluid.amount())));
        return amounts;
    }

    private static List<Amount> results(List<ItemStack> items, List<FluidStack> fluids) {
        List<Amount> amounts = new ArrayList<>();
        items.forEach(item -> amounts.add(new Amount(false, item.getCount())));
        fluids.forEach(fluid -> amounts.add(new Amount(true, fluid.getAmount())));
        return amounts;
    }

    /** A slot's frame, the step from one row to the next: frames stand edge to edge down a column. */
    private static final int SLOT = 18;
    private static final int MARGIN = 4;
    /** Room for an amount beside its slot: "9,999 mB" is 42 pixels, "x1,024" 32. */
    public static final int LABEL_WIDTH = 46;
    private static final int LABEL_GAP = 2;
    private static final int ARROW_WIDTH = 24;
    private static final int ARROW_HEIGHT = 17;
    private static final int ARROW_GAP = 5;
    private static final int COLUMN = SLOT + LABEL_GAP + LABEL_WIDTH;
    private static final int INPUT_X = MARGIN;
    private static final int ARROW_X = INPUT_X + COLUMN + ARROW_GAP;
    private static final int OUTPUT_X = ARROW_X + ARROW_WIDTH + ARROW_GAP;
    /** Every page is this wide: two columns of a slot and its amount, the arrow between them. */
    public static final int WIDTH = OUTPUT_X + COLUMN + MARGIN;

    /**
     * Ingredients down the left, results down the right, one a row, each with its amount to its
     * right, the arrow between the columns at the height of the rows' middle, and the line under
     * the rows. A recipe with more of either than the page has rows makes a longer page.
     */
    private static RecipePage lay(int rows, List<Amount> inputs, List<Amount> outputs) {
        int deep = Math.max(rows, Math.max(inputs.size(), outputs.size()));
        List<Cell> cells = new ArrayList<>();
        column(cells, false, INPUT_X, inputs);
        column(cells, true, OUTPUT_X, outputs);
        int textY = MARGIN + deep * SLOT + 3;
        return new RecipePage(WIDTH, textY + 9 + 2, List.copyOf(cells),
                new MachineLayout.Box("the arrow", ARROW_X, MARGIN + (deep * SLOT - ARROW_HEIGHT) / 2, ARROW_WIDTH, ARROW_HEIGHT),
                new MachineLayout.Box("the line under the recipe", MARGIN, textY, WIDTH - 2 * MARGIN, 9));
    }

    private static void column(List<Cell> cells, boolean output, int left, List<Amount> amounts) {
        String what = output ? "a result" : "an ingredient";
        for (int row = 0; row < amounts.size(); row++) {
            Amount amount = amounts.get(row);
            int top = MARGIN + row * SLOT;
            cells.add(new Cell(output, amount.fluid(), left + 1, top + 1,
                    new MachineLayout.Box(what + "'s frame, row " + (row + 1), left, top, SLOT, SLOT),
                    new MachineLayout.Box(what + "'s amount, row " + (row + 1), left + SLOT + LABEL_GAP, top + 5, LABEL_WIDTH, 9),
                    amount.text()));
        }
    }

    /** Everything the page draws, for a test that nothing stands in anything else. */
    public List<MachineLayout.Box> boxes() {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        for (Cell cell : cells) {
            boxes.add(cell.frame());
            if (!cell.amount().isEmpty()) {
                boxes.add(cell.label());
            }
        }
        boxes.add(arrow);
        boxes.add(text);
        return boxes;
    }
}
