package dev.symo.actualgenerators.storage;

import com.google.common.math.LongMath;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.menu.InventoryNews;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * One player's crafting grid at one Depot. Its cells hold marks and no items: one exact item with its data, or what a
 * recipe takes there, of which the Depot and the player's inventory have the most. A craft takes what is marked out of the
 * one and then out of the other, and puts what comes of it into either.
 *
 * <p>Nothing is taken before everything a craft makes is known and has a place, and what was taken is handed over whatever
 * another mod does with the news of it. It is counted as the game's crafting table counts.
 *
 * <p>Cost of a look: one lookup in the Depot's table for each different thing that is marked, one for each item a mark of
 * a recipe takes when none is chosen yet or the chosen one ran out, and the player's 36 slots for each of them. Every crafting
 * recipe of the world is asked once when the marks change, as the game's table does. A tool that may be worn is looked for
 * among all that is in the Depot.
 */
public final class CraftingGrid {
    public static final int SIDE = 3;
    public static final int CELLS = SIDE * SIDE;
    /** So many results are shown to pick from where several recipes take the same. */
    public static final int MOST_RESULTS = 10;

    /** Whether a click on the result makes something, or why not. */
    public enum State { EMPTY, NO_RECIPE, MISSING, NOT_KNOWN, INVENTORY_FULL, DEPOT_FULL, READY }

    /**
     * What the grid is and makes right now, as its window shows it.
     *
     * @param shown   what each cell takes, one of it
     * @param missing how many of that thing are missing for one craft; 0 in a cell that has its own
     * @param anyOf   the cells that take other items too, a bit each
     * @param results what the recipes that fit make, and {@code picked} the place of the one a craft makes
     * @param enough  how often it can be made of what there is
     */
    public record Look(List<ItemStack> shown, List<Integer> missing, int anyOf, List<ItemStack> results, int picked, State state, long enough,
                       boolean depotFirst, boolean intoInventory) {
        public static final Look NOTHING = new Look(Collections.nCopies(CELLS, ItemStack.EMPTY), Collections.nCopies(CELLS, 0), 0, List.of(), 0,
                State.EMPTY, 0, true, true);

        public ItemStack result() {
            return picked < results.size() ? results.get(picked) : ItemStack.EMPTY;
        }

        /** Whether a window that shows the one has nothing new to show for the other. */
        public boolean isSame(Look other) {
            return missing.equals(other.missing) && anyOf == other.anyOf && picked == other.picked && state == other.state && enough == other.enough
                    && depotFirst == other.depotFirst && intoInventory == other.intoInventory && areSame(shown, other.shown) && areSame(results, other.results);
        }

        private static boolean areSame(List<ItemStack> some, List<ItemStack> others) {
            boolean same = some.size() == others.size();
            for (int index = 0; same && index < some.size(); index++) {
                same = ItemStack.matches(some.get(index), others.get(index));
            }
            return same;
        }
    }

    /** What a cell takes: {@code one} alone, or any item of {@code anyOf}, of which that is the one chosen last, or only shown while there is none. */
    private static final class Mark {
        private ItemStack one;
        private boolean there;
        private final @Nullable Ingredient anyOf;

        private Mark(ItemStack one, @Nullable Ingredient anyOf) {
            this.one = one;
            this.anyOf = anyOf;
        }
    }

    private final @Nullable Mark[] marks = new Mark[CELLS];
    private boolean depotFirst = true;
    private boolean intoInventory = true;
    /** The recipe that is made where several fit: picked among the results, or the one a recipe viewer sent. */
    private @Nullable ResourceLocation picked;
    private int changes;
    private int[] choosing = {};
    private int choosingSince = -1;

    // The recipes that take what was marked at the last look.
    private List<ItemStack> fittedFor = List.of();
    private @Nullable RecipeManager fittedBy;
    private List<RecipeHolder<CraftingRecipe>> fitting = List.of();

    // ------------------------------------------------------------------ what a player sets

    /** A number that is another one after every change a player made to it. */
    public int changes() {
        return changes;
    }

    /** That very item, with whatever data it carries. */
    public void mark(int cell, ItemStack stack) {
        if (cell >= 0 && cell < CELLS && !stack.isEmpty()) {
            marks[cell] = new Mark(stack.copyWithCount(1), null);
            changes++;
        }
    }

    public void clear(int cell) {
        if (cell >= 0 && cell < CELLS) {
            marks[cell] = null;
            changes++;
        }
    }

    public void clear() {
        Arrays.fill(marks, null);
        picked = null;
        changes++;
    }

    public void turnSource() {
        depotFirst = !depotFirst;
        changes++;
    }

    public void turnTarget() {
        intoInventory = !intoInventory;
        changes++;
    }

    /** One of the results, by its place among those shown. */
    public void pick(int place, ServerPlayer player, DepotStock stock) {
        List<Fit> fits = new Plan(player, stock).fits();
        if (place >= 0 && place < fits.size()) {
            picked = fits.get(place).recipe.id();
            changes++;
        }
    }

    /** Whether a recipe can be marked: one of another kind, one too large and one that names no ingredients cannot. */
    public static boolean canMark(RecipeHolder<?> holder) {
        return holder.value() instanceof CraftingRecipe recipe && recipe.canCraftInDimensions(SIDE, SIDE) && recipe.getIngredients().size() <= CELLS
                && widthOf(recipe) <= SIDE && !recipe.getIngredients().stream().allMatch(Ingredient::isEmpty);
    }

    private static int widthOf(CraftingRecipe recipe) {
        return recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : SIDE;
    }

    /** Marks what a crafting recipe takes, as it lies in the grid. @return whether it can be marked */
    public boolean mark(RecipeHolder<?> holder) {
        if (!canMark(holder)) {
            return false;
        }
        CraftingRecipe recipe = (CraftingRecipe) holder.value();
        List<Ingredient> takes = recipe.getIngredients();
        int width = widthOf(recipe);
        Arrays.fill(marks, null);
        for (int index = 0; index < takes.size(); index++) {
            if (!takes.get(index).isEmpty()) {
                marks[index / width * SIDE + index % width] = new Mark(ItemStack.EMPTY, takes.get(index));
            }
        }
        picked = holder.id();
        changes++;
        return true;
    }

    /**
     * The marked cells in the order they choose in, those first that take the fewest things: a recipe with one mod's ingot in the
     * middle and any such ingot around it would else lay the only ones the middle takes around it, and say that one is missing.
     */
    private int[] choosing() {
        if (choosingSince != changes) {
            choosing = IntStream.range(0, CELLS).filter(cell -> marks[cell] != null).boxed()
                    .sorted(Comparator.comparingInt(cell -> marks[cell].anyOf == null ? 0 : marks[cell].anyOf.getItems().length)).mapToInt(Integer::intValue).toArray();
            choosingSince = changes;
        }
        return choosing;
    }

    // ------------------------------------------------------------------ what it takes

    /** One thing that is marked, in how many cells, and how much of it there is. */
    private static final class Want {
        private final ItemStack one;
        private final DepotStock.@Nullable Holding holding;
        private final int form;
        private final long unit;
        /** In the smallest form of its kind. */
        private final long inDepot;
        private final int carried;
        private int cells;

        private Want(ItemStack one, DepotStock.@Nullable Holding holding, long inDepot, long carried) {
            this.one = one;
            this.holding = holding;
            this.form = holding == null ? 0 : holding.family().formOf(one);
            this.unit = holding == null ? 1 : holding.family().unit(form);
            this.inDepot = Math.max(0, inDepot);
            this.carried = (int) Math.max(0, carried);
        }

        /** How many there are, in the Depot and in the inventory. */
        private long total() {
            return LongMath.saturatedAdd(carried, inDepot / unit);
        }

        /** What its cells take out of the Depot, in the smallest form, where the inventory has not enough. */
        private long outOfTheDepot() {
            return Math.max(0, cells - carried) * unit;
        }
    }

    private static int carried(Inventory inventory, ItemStack one) {
        int count = 0;
        for (ItemStack stack : inventory.items) {
            if (ItemStack.isSameItemSameComponents(stack, one)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** A recipe that takes what is marked, and what it makes of it. */
    private record Fit(RecipeHolder<CraftingRecipe> recipe, ItemStack result) {
    }

    /** One look at the marks: what each cell takes now, out of what there is. */
    private final class Plan {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final DepotStock stock;
        private final List<Want> wants = new ArrayList<>(CELLS);
        private final @Nullable Want[] ofCell = new Want[CELLS];
        /** Those of {@link #wants} that a cell takes already: what is only looked at is many more, every item of a tag. */
        private final List<Want> taken = new ArrayList<>(CELLS);
        private final CraftingInput.Positioned placed;
        private final ItemStack made;
        private final long times;

        private Plan(ServerPlayer player, DepotStock stock) {
            this(player, stock, ItemStack.EMPTY, 0);
        }

        /**
         * @param made  what the same press has made already, and {@code times} how often: none of it is an ingredient of the next one. A recipe
         *              that gives back what it takes (one that wipes a thing's data, a smithing template out of a smithing template) would go on
         *              with its own results
         */
        private Plan(ServerPlayer player, DepotStock stock, ItemStack made, long times) {
            this.player = player;
            this.level = player.serverLevel();
            this.stock = stock;
            this.made = made;
            this.times = times;
            for (int cell : choosing()) {
                Mark mark = marks[cell];
                if (mark.anyOf != null) {
                    mark.one = choose(mark, cell);
                }
                Want want = ofCell[cell] = mark.one.isEmpty() ? null : want(mark.one);
                if (want != null && want.cells++ == 0) {
                    taken.add(want);
                }
            }
            wants.removeIf(want -> want.cells == 0);
            placed = CraftingInput.ofPositioned(SIDE, SIDE, taken());
        }

        private List<ItemStack> taken() {
            return Arrays.stream(ofCell).map(want -> want == null ? ItemStack.EMPTY : want.one.copy()).toList();
        }

        private Want want(ItemStack one) {
            for (Want want : wants) {
                if (ItemStack.isSameItemSameComponents(want.one, one)) {
                    return want;
                }
            }
            DepotStock.Holding holding = stock.holdingOf(one);
            long carried = carried(player.getInventory(), one);
            long inDepot = holding == null ? 0 : holding.count();
            if (times > 0 && intoInventory && ItemStack.isSameItemSameComponents(one, made)) {
                carried -= times * made.getCount();
            } else if (times > 0 && !intoInventory && holding != null && holding == stock.holdingOf(made)) {
                inDepot -= times * made.getCount() * holding.family().unit(holding.family().formOf(made));
            }
            Want want = new Want(one, holding, inDepot, carried);
            wants.add(want);
            return want;
        }

        /** How many of them no cell takes yet, neither as they are nor in another form: the nuggets of a metal are its ingots too, where the Depot counts them as one. */
        private long left(Want want) {
            long inDepot = want.inDepot;
            for (Want other : taken) {
                inDepot -= other != want && other.holding != null && other.holding == want.holding ? other.outOfTheDepot() : 0;
            }
            return want.carried + Math.max(0, inDepot) / want.unit - want.cells;
        }

        /** What a cell of a recipe takes: what it took before as long as there is any, what a cell that chose before it takes, or what there is most of. */
        private ItemStack choose(Mark mark, int cell) {
            if (mark.there && left(want(mark.one)) > 0) {
                return mark.one;
            }
            mark.there = true;
            ItemStack shown = mark.one;
            for (int before : choosing()) {
                if (before == cell) {
                    break;
                }
                Mark other = marks[before];
                if (other.anyOf == mark.anyOf && ofCell[before] != null) {
                    if (left(ofCell[before]) > 0) {
                        return other.one;
                    }
                    // None of any: then more of what the cells before have are missing, and not of something else.
                    shown = other.one;
                }
            }
            ItemStack most = mostOf(mark.anyOf);
            ItemStack[] named = mark.anyOf.getItems();
            mark.there = !most.isEmpty();
            return mark.there ? most : !shown.isEmpty() ? shown : named.length == 0 ? ItemStack.EMPTY : named[0].copyWithCount(1);
        }

        private ItemStack mostOf(Ingredient anyOf) {
            ItemStack[] named = anyOf.getItems();
            if (!anyOf.isSimple() || Arrays.stream(named).anyMatch(ItemStack::isDamageableItem)) {
                return mostWorn(anyOf);
            }
            ItemStack best = ItemStack.EMPTY;
            long most = 0;
            for (ItemStack option : named) {
                long there = left(want(option));
                if (there > most) {
                    best = option;
                    most = there;
                }
            }
            return best.copyWithCount(1);
        }

        /** A tool is a thing of its own with every scratch: the one that is used up the most, out of all there are, and what there is most of among the rest. */
        private ItemStack mostWorn(Ingredient anyOf) {
            ItemStack best = ItemStack.EMPTY;
            long most = 0;
            for (ItemStack stack : allThatFits(anyOf)) {
                long there = left(want(stack));
                if (there > 0 && (best.isEmpty() || stack.getDamageValue() > best.getDamageValue()
                        || stack.getDamageValue() == best.getDamageValue() && there > most)) {
                    best = stack;
                    most = there;
                }
            }
            return best.copyWithCount(1);
        }

        private List<ItemStack> allThatFits(Ingredient anyOf) {
            List<ItemStack> fits = new ArrayList<>();
            for (DepotStock.Holding holding : stock.holdings()) {
                for (ItemStack form : holding.family().forms()) {
                    if (holding.count() > 0 && takes(anyOf, form)) {
                        fits.add(form);
                    }
                }
            }
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty() && takes(anyOf, stack)) {
                    fits.add(stack.copyWithCount(1));
                }
            }
            return fits;
        }

        /** An enchanted or a named one is not used up for a recipe that asks for any: whoever wants it gone marks it. */
        private static boolean takes(Ingredient anyOf, ItemStack stack) {
            if (!anyOf.test(stack)) {
                return false;
            }
            DataComponentPatch own = stack.getComponentsPatch();
            return !anyOf.isSimple() || own.isEmpty() || own.size() == 1 && own.get(DataComponents.DAMAGE) != null;
        }

        /** How many of each thing are missing for one craft. */
        private long[] missing() {
            long[] missing = new long[wants.size()];
            for (int index = 0; index < missing.length; index++) {
                Want want = wants.get(index);
                long before = 0;
                for (int other = 0; other < index && want.holding != null; other++) {
                    Want first = wants.get(other);
                    if (first.holding == want.holding) {
                        before += (Math.max(0, first.cells - first.carried) - missing[other]) * first.unit;
                    }
                }
                long inDepot = (want.inDepot - before) / want.unit;
                missing[index] = Math.max(0, want.cells - want.carried - inDepot);
            }
            return missing;
        }

        /** How often it can be made of what there is, up to {@code most} times. */
        private long enough(long most) {
            long high = wants.isEmpty() ? 0 : most;
            for (Want want : wants) {
                high = Math.min(high, want.total() / want.cells);
            }
            long low = 0;
            while (low < high) {
                long middle = low + (high - low - 1) / 2 + 1;
                if (covers(middle)) {
                    low = middle;
                } else {
                    high = middle - 1;
                }
            }
            return low;
        }

        /** Whether the kinds that are one number in the Depot, a metal's ingot and its block, have enough between them. */
        private boolean covers(long times) {
            for (Want want : wants) {
                if (want.holding != null && ofTheDepot(want.holding, times) > want.inDepot) {
                    return false;
                }
            }
            return true;
        }

        /** What has to come out of one kind's Crates, in its smallest form, since the inventory does not have it. */
        private long ofTheDepot(DepotStock.Holding holding, long times) {
            long needs = 0;
            for (Want want : wants) {
                if (want.holding == holding) {
                    long here = Math.max(0, LongMath.saturatedMultiply(want.cells, times) - want.carried);
                    needs = LongMath.saturatedAdd(needs, LongMath.saturatedMultiply(here, want.unit));
                }
            }
            return needs;
        }

        /** How many of each thing come out of the Depot for so many crafts: what the inventory does not have, and with the Depot first as many as it has. */
        private int[] outOfTheDepot(int times) {
            int[] out = new int[wants.size()];
            for (int index = 0; index < out.length; index++) {
                Want want = wants.get(index);
                out[index] = Math.max(0, want.cells * times - want.carried);
            }
            for (int index = 0; depotFirst && index < out.length; index++) {
                Want want = wants.get(index);
                if (want.holding != null) {
                    long taken = 0;
                    for (int other = 0; other < out.length; other++) {
                        taken += wants.get(other).holding == want.holding ? out[other] * wants.get(other).unit : 0;
                    }
                    out[index] += (int) Math.min(want.cells * times - out[index], (want.inDepot - taken) / want.unit);
                }
            }
            return out;
        }

        // -------------------------------------------------------------- what it makes

        private List<RecipeHolder<CraftingRecipe>> recipes() {
            List<ItemStack> cells = taken();
            RecipeManager all = level.getRecipeManager();
            if (fittedBy != all || !Look.areSame(fittedFor, cells)) {
                fitting = placed.input().isEmpty() ? List.of() : List.copyOf(all.getRecipesFor(RecipeType.CRAFTING, placed.input(), level));
                fittedFor = cells;
                fittedBy = all;
            }
            return fitting;
        }

        private @Nullable Fit fit(RecipeHolder<CraftingRecipe> recipe) {
            ItemStack result = recipe.value().assemble(placed.input(), level.registryAccess());
            return result.isEmpty() || !result.isItemEnabled(level.enabledFeatures()) ? null : new Fit(recipe, result);
        }

        /**
         * Every recipe that fits and makes something no other does, the picked one in its place, at most {@link #MOST_RESULTS}. A recipe viewer can pick
         * one that comes after those: it has the last place then.
         */
        private List<Fit> fits() {
            List<Fit> fits = new ArrayList<>();
            for (RecipeHolder<CraftingRecipe> recipe : recipes()) {
                Fit fit = fit(recipe);
                int same = -1;
                for (int place = 0; fit != null && same < 0 && place < fits.size(); place++) {
                    same = ItemStack.matches(fits.get(place).result, fit.result) ? place : -1;
                }
                if (fit != null && same >= 0 && recipe.id().equals(picked)) {
                    fits.set(same, fit);
                } else if (fit != null && same < 0) {
                    fits.add(fit);
                }
            }
            if (fits.size() <= MOST_RESULTS) {
                return fits;
            }
            Fit wanted = fits.get(placeOf(fits));
            List<Fit> first = fits.subList(0, MOST_RESULTS);
            if (!first.contains(wanted)) {
                first.set(MOST_RESULTS - 1, wanted);
            }
            return first;
        }

        private boolean knows(RecipeHolder<?> recipe) {
            return recipe.value().isSpecial() || !level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING)
                    || player.getRecipeBook().contains(recipe);
        }
    }

    private int placeOf(List<Fit> fits) {
        for (int place = 0; place < fits.size(); place++) {
            if (fits.get(place).recipe.id().equals(picked)) {
                return place;
            }
        }
        return 0;
    }

    /** How many of these have room where they are to go, as it is before anything is taken out. */
    private int room(ServerPlayer player, DepotBlockEntity depot, ItemStack result, int most) {
        if (!intoInventory) {
            return depot.putByHand(result, most, true);
        }
        int room = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.isEmpty()) {
                room += result.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(stack, result)) {
                room += Math.max(0, stack.getMaxStackSize() - stack.getCount());
            }
        }
        return Math.min(room, most);
    }

    // ------------------------------------------------------------------ the look

    /** What it makes now, and what of. */
    public Look look(ServerPlayer player, DepotBlockEntity depot) {
        Plan plan = new Plan(player, depot.stock());
        List<Fit> fits = plan.fits();
        int place = placeOf(fits);
        long enough = plan.enough(Long.MAX_VALUE);
        long[] missing = plan.missing();
        State state = plan.wants.isEmpty() ? State.EMPTY : fits.isEmpty() ? State.NO_RECIPE : enough == 0 ? State.MISSING
                : !plan.knows(fits.get(place).recipe) ? State.NOT_KNOWN : stateOfTheRoom(player, depot, fits.get(place).result);
        List<ItemStack> shown = new ArrayList<>(CELLS);
        List<Integer> lacks = new ArrayList<>(CELLS);
        int anyOf = 0;
        long[] there = new long[missing.length];
        for (int index = 0; index < there.length; index++) {
            there[index] = plan.wants.get(index).cells - missing[index];
        }
        for (int cell = 0; cell < CELLS; cell++) {
            Want want = plan.ofCell[cell];
            int index = want == null ? -1 : plan.wants.indexOf(want);
            shown.add(want == null ? ItemStack.EMPTY : want.one.copy());
            lacks.add(index >= 0 && there[index]-- <= 0 ? (int) missing[index] : 0);
            anyOf |= marks[cell] != null && marks[cell].anyOf != null && marks[cell].anyOf.getItems().length > 1 ? 1 << cell : 0;
        }
        return new Look(List.copyOf(shown), List.copyOf(lacks), anyOf, fits.stream().map(Fit::result).toList(), place, state, enough, depotFirst, intoInventory);
    }

    private State stateOfTheRoom(ServerPlayer player, DepotBlockEntity depot, ItemStack result) {
        return room(player, depot, result, result.getCount()) >= result.getCount() ? State.READY : intoInventory ? State.INVENTORY_FULL : State.DEPOT_FULL;
    }

    // ------------------------------------------------------------------ the craft

    /**
     * Makes it once, or as often as makes one stack of it. @return how often it was made
     */
    public int craft(ServerPlayer player, DepotBlockEntity depot, boolean aStack) {
        int made = 0;
        int most = 1;
        ItemStack first = ItemStack.EMPTY;
        RecipeHolder<CraftingRecipe> last = null;
        while (made < most) {
            // Worked out again every time: what is marked by a recipe goes on with another item when one runs out, and a tool is another one after each craft.
            Plan plan = new Plan(player, depot.stock(), first, made);
            Fit fit = last != null && last.value().matches(plan.placed.input(), plan.level) ? plan.fit(last) : null;
            if (fit == null) {
                List<Fit> fits = plan.fits();
                fit = fits.isEmpty() ? null : fits.get(placeOf(fits));
            }
            if (fit == null || !plan.knows(fit.recipe) || !first.isEmpty() && !ItemStack.isSameItemSameComponents(first, fit.result)) {
                break;
            }
            if (first.isEmpty()) {
                first = fit.result;
                most = aStack ? Math.max(1, first.getMaxStackSize() / first.getCount()) : 1;
            }
            last = fit.recipe;
            int done = make(depot, plan, fit, most - made);
            if (done == 0) {
                break;
            }
            made += done;
        }
        return made;
    }

    private int make(DepotBlockEntity depot, Plan plan, Fit fit, int most) {
        ServerPlayer player = plan.player;
        CraftingInput input = plan.placed.input();
        ItemStack[] leaves = leaves(plan, fit.recipe.value(), player);
        boolean followsATool = false;
        for (int cell = 0; cell < CELLS; cell++) {
            followsATool |= !leaves[cell].isEmpty() && ItemStack.isSameItem(leaves[cell], plan.ofCell[cell].one);
        }
        int each = fit.result.getCount();
        int times = (int) Math.min(plan.enough(followsATool ? 1 : most), room(player, depot, fit.result, each * most) / each);
        if (times <= 0) {
            return 0;
        }
        List<ItemStack> made = new ArrayList<>(times);
        for (int time = 0; time < times; time++) {
            made.add(fit.result.copy());
        }
        InventoryNews news = InventoryNews.ofThePress(player);
        int[] out = plan.outOfTheDepot(times);
        if (!takeOut(depot, plan, news, out, times)) {
            return 0;
        }
        try {
            NonNullList<ItemStack> lay = NonNullList.withSize(CELLS, ItemStack.EMPTY);
            for (int cell = 0; cell < CELLS; cell++) {
                lay.set(cell, plan.ofCell[cell] == null ? ItemStack.EMPTY : plan.ofCell[cell].one.copy());
            }
            for (ItemStack result : made) {
                result.onCraftedBy(plan.level, player, result.getCount());
                EventHooks.firePlayerCraftingEvent(player, result, new TransientCraftingContainer(player.containerMenu, SIDE, SIDE, lay));
                player.triggerRecipeCrafted(fit.recipe, lay);
            }
            if (!fit.recipe.value().isSpecial()) {
                player.awardRecipes(Collections.singleton(fit.recipe));
            }
        } finally {
            try {
                made.forEach(result -> hand(player, depot, result));
            } finally {
                leave(depot, plan, news, leaves, out, times);
            }
        }
        return times;
    }

    /** What each cell is left with: a bucket, a tool with one more scratch. */
    private static ItemStack[] leaves(Plan plan, CraftingRecipe recipe, ServerPlayer player) {
        CraftingInput input = plan.placed.input();
        List<ItemStack> left;
        CommonHooks.setCraftingPlayer(player);
        try {
            left = recipe.getRemainingItems(input);
        } finally {
            CommonHooks.setCraftingPlayer(null);
        }
        ItemStack[] leaves = new ItemStack[CELLS];
        Arrays.fill(leaves, ItemStack.EMPTY);
        for (int index = 0; index < Math.min(left.size(), input.size()); index++) {
            int cell = (plan.placed.top() + index / input.width()) * SIDE + plan.placed.left() + index % input.width();
            leaves[cell] = plan.ofCell[cell] == null ? ItemStack.EMPTY : left.get(index).copy();
        }
        return leaves;
    }

    /**
     * Takes what so many crafts take; where any of it is not there after all, or another mod throws meanwhile, everything
     * goes back.
     *
     * @param out how many of each come out of the Depot, and after it how many did
     */
    private static boolean takeOut(DepotBlockEntity depot, Plan plan, InventoryNews news, int[] out, int times) {
        int[] taken = new int[out.length];
        int[] carried = new int[out.length];
        boolean all = false;
        try {
            int whole = 0;
            for (int index = 0; index < out.length; index++) {
                Want want = plan.wants.get(index);
                int needs = want.cells * times;
                taken[index] = want.holding == null || out[index] <= 0 ? 0 : plan.stock.extract(want.holding, want.form, out[index], false);
                int asks = needs - taken[index];
                carried[index] = asks <= 0 ? 0 : news.take(stack -> ItemStack.isSameItemSameComponents(stack, want.one), asks).getCount();
                whole += taken[index] + carried[index] == needs ? 1 : 0;
            }
            all = whole == out.length;
        } finally {
            for (int index = 0; !all && index < out.length; index++) {
                putBack(depot, news, plan.wants.get(index).one, taken[index], carried[index]);
            }
        }
        System.arraycopy(taken, 0, out, 0, out.length);
        return all;
    }

    /** What is left goes where its item came from. */
    private void leave(DepotBlockEntity depot, Plan plan, InventoryNews news, ItemStack[] leaves, int[] out, int times) {
        for (int cell = 0; cell < CELLS; cell++) {
            Want want = plan.ofCell[cell];
            if (want == null) {
                continue;
            }
            int index = plan.wants.indexOf(want);
            int ofTheDepot = Math.min(out[index], times);
            out[index] -= ofTheDepot;
            ItemStack left = leaves[cell];
            if (!left.isEmpty()) {
                putBack(depot, news, left, ofTheDepot * left.getCount(), (times - ofTheDepot) * left.getCount());
                if (ItemStack.isSameItem(left, want.one) && marks[cell] != null) {
                    marks[cell].one = left.copyWithCount(1);
                }
            }
        }
    }

    /** So many into the Crates and so many into the inventory; what the Crates have no room for goes there too, and what neither has onto the floor. */
    private static void putBack(DepotBlockEntity depot, InventoryNews news, ItemStack one, int intoDepot, int intoInventory) {
        int put = intoDepot <= 0 ? 0 : depot.putByHand(one, intoDepot, false);
        news.giveBack(one.copyWithCount(intoInventory + intoDepot - put));
    }

    /** What was made, where the switch says. */
    private void hand(ServerPlayer player, DepotBlockEntity depot, ItemStack made) {
        int put = intoInventory ? 0 : depot.putByHand(made, made.getCount(), false);
        PadSnapshot.giveBack(player, made.copyWithCount(made.getCount() - put));
    }
}
