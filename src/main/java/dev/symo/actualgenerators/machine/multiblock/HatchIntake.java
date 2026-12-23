package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.Movers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What an item input hatch takes of its own accord for its controller, and the pull that takes
 * it. Symo's pick, 2026-12-12 ({@code design/hatch-directions-and-windows.md}, "What an input
 * hatch pulls by itself"): only items a recipe of the controller uses, one recipe a pass in that
 * recipe's ratio ("it pulls the max multiple of that recepie it can, and pulls nothing else"), a
 * slot kept free for every ingredient nobody has brought yet. Pipes, pads and hands still put
 * anything in; this is the hatch's own pull alone.
 *
 * <p>Before, the pull took whatever the store listed first, so a hatch beside one chest of iron
 * dust and calcite blend filled every slot with dust and the lot never started.
 *
 * <p>Cost: a pass reads every slot of the store three times (which recipe, then what it holds of
 * it) and looks each item up in a table built once per item kind (every ingredient tested once
 * for it); the multiple is found by halving from the hatch's room down, each step laying the
 * recipe's item KINDS (one or two, not the store's slots) into a model of the hatch's slots:
 * about fifteen steps of a dozen slots for the largest hatch.
 */
public final class HatchIntake {
    /** A controller that has not said what its hatches take: anything, as before. */
    public static final HatchIntake ANYTHING = new HatchIntake(List.of(), stack -> true, Integer.MAX_VALUE, false);

    private final List<List<SizedIngredient>> recipes;
    private final Predicate<ItemStack> loose;
    private final int looseSlots;
    private final boolean keepsASlotForTheLoose;
    /** Per recipe: whether every ingredient of it matches by item alone, so the table may answer for it. */
    private final boolean[] byItem;
    /** Per item kind: for every recipe, the ingredient it is (the first it fits), or -1. */
    private final Map<Item, int[]> table = new IdentityHashMap<>();

    private HatchIntake(List<List<SizedIngredient>> recipes, Predicate<ItemStack> loose, int looseSlots,
                        boolean keepsASlotForTheLoose) {
        this.recipes = recipes.stream().filter(list -> !list.isEmpty()).map(List::copyOf).toList();
        this.loose = loose;
        this.looseSlots = looseSlots;
        this.keepsASlotForTheLoose = keepsASlotForTheLoose;
        this.byItem = new boolean[this.recipes.size()];
        for (int recipe = 0; recipe < byItem.length; recipe++) {
            byItem[recipe] = this.recipes.get(recipe).stream().allMatch(sized -> sized.ingredient().isSimple());
        }
    }

    /**
     * Only these recipes' items, each list one recipe's item ingredients in the order the
     * controller sorts them by (a tie between two recipes goes to the first).
     */
    public static HatchIntake recipes(List<List<SizedIngredient>> recipes) {
        return new HatchIntake(recipes, stack -> false, 0, false);
    }

    /**
     * These recipes, and beside them an item taken with no recipe into one slot at most, with a
     * slot kept for it while the hatch holds none: the Crude Blast Furnace's fuel.
     */
    public static HatchIntake recipesAndFuel(List<List<SizedIngredient>> recipes, Predicate<ItemStack> fuel) {
        return new HatchIntake(recipes, fuel, 1, true);
    }

    /** No recipe, only what passes {@code takes}, into every slot: what the Annihilation Furnace burns. */
    public static HatchIntake anyOf(Predicate<ItemStack> takes) {
        return new HatchIntake(List.of(), takes, Integer.MAX_VALUE, false);
    }

    /**
     * Every recipe of a type that passes {@code runs}, as its item ingredients, in the order of
     * the recipes' ids; a recipe with no item ingredient is none of a hatch's business.
     */
    public static <I extends RecipeInput, R extends Recipe<I>> List<List<SizedIngredient>> ingredientsOf(
            ServerLevel level, RecipeType<R> type, Predicate<R> runs, Function<R, List<SizedIngredient>> ingredients) {
        List<RecipeHolder<R>> holders = new ArrayList<>(level.getRecipeManager().getAllRecipesFor(type));
        holders.sort((a, b) -> a.id().compareTo(b.id()));
        List<List<SizedIngredient>> lists = new ArrayList<>();
        for (RecipeHolder<R> holder : holders) {
            if (runs.test(holder.value())) {
                lists.add(ingredients.apply(holder.value()));
            }
        }
        return lists;
    }

    /** Whether the hatch's own pull would take this at all. */
    public boolean takes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        int[] row = row(stack);
        for (int recipe = 0; recipe < recipes.size(); recipe++) {
            if (ingredientOf(recipe, stack, row) >= 0) {
                return true;
            }
        }
        return loose.test(stack);
    }

    /** Pulls out of {@code store} into {@code hatch} what this intake takes. True when anything moved. */
    public boolean pull(MachineItemHandler hatch, IItemHandler store) {
        if (this == ANYTHING) {
            return Movers.pullItems(hatch, store);
        }
        boolean moved = false;
        int keep = 0;
        int recipe = choose(hatch, store);
        if (recipe >= 0) {
            Pull pull = new Pull(recipe, hatch, store);
            moved = pull.run();
            keep = pull.missing;
        }
        if (looseSlots > 0) {
            moved |= pullLoose(hatch, store, keep);
        }
        return moved;
    }

    // ------------------------------------------------------------------ which recipe

    /**
     * The recipe whose ingredients the store offers the most kinds of; a tie goes to the one
     * whose ingredients the hatch holds the most kinds of, then to the one with the fewest
     * ingredients neither has, then to the first. -1 when the store offers no ingredient.
     */
    private int choose(IItemHandler hatch, IItemHandler store) {
        int count = recipes.size();
        if (count == 0) {
            return -1;
        }
        // What the hatch's Filter keeps out is not on offer: a recipe that needs it would win and bring nothing.
        boolean[][] offered = kinds(store, stack -> lets(hatch, stack));
        boolean[][] held = kinds(hatch, stack -> true);
        int best = -1;
        int[] bestScore = null;
        for (int recipe = 0; recipe < count; recipe++) {
            int offers = 0;
            int holds = 0;
            int missing = 0;
            for (int ingredient = 0; ingredient < offered[recipe].length; ingredient++) {
                offers += offered[recipe][ingredient] ? 1 : 0;
                holds += held[recipe][ingredient] ? 1 : 0;
                missing += !offered[recipe][ingredient] && !held[recipe][ingredient] ? 1 : 0;
            }
            if (offers == 0) {
                continue;
            }
            int[] score = {offers, holds, -missing};
            if (bestScore == null || Arrays.compare(score, bestScore) > 0) {
                best = recipe;
                bestScore = score;
            }
        }
        return best;
    }

    /** Whether the hatch takes an item at all: its Filter's word, the same for each of its slots. */
    private static boolean lets(IItemHandler hatch, ItemStack stack) {
        return hatch.getSlots() > 0 && hatch.isItemValid(0, stack);
    }

    /** Per recipe and ingredient: whether a slot of the handler holds some of it that {@code counts}. */
    private boolean[][] kinds(IItemHandler handler, Predicate<ItemStack> counts) {
        boolean[][] found = new boolean[recipes.size()][];
        for (int recipe = 0; recipe < found.length; recipe++) {
            found[recipe] = new boolean[recipes.get(recipe).size()];
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty() || !counts.test(stack)) {
                continue;
            }
            int[] row = row(stack);
            for (int recipe = 0; recipe < found.length; recipe++) {
                int ingredient = ingredientOf(recipe, stack, row);
                if (ingredient >= 0) {
                    found[recipe][ingredient] = true;
                }
            }
        }
        return found;
    }

    // ------------------------------------------------------------------ the recipe's pull

    /**
     * One recipe's pull: the hatch topped up to the largest whole multiple of the recipe that the
     * store can hand over for every ingredient it offers and the hatch has room for, counting what
     * it already holds, with one empty slot left for every ingredient neither the store nor the
     * hatch has (and for the fuel while the hatch holds none).
     */
    private final class Pull {
        final List<SizedIngredient> ingredients;
        final MachineItemHandler hatch;
        final IItemHandler store;
        final int recipe;
        /** Per store slot: the ingredient it holds, or -1. */
        final int[] slotIngredient;
        /** Per ingredient: every kind of item the store holds of it, and how many over all its slots. */
        final List<List<ItemStack>> kinds;
        final List<List<long[]>> amounts;
        final long[] offered;
        final long[] held;
        /** Empty slots of the hatch, and how many of them the pull leaves empty. */
        final int empty;
        final int keep;
        /** Of {@link #keep}: the slots kept for ingredients, which the fuel may not take either. */
        final int missing;

        Pull(int recipe, MachineItemHandler hatch, IItemHandler store) {
            this.recipe = recipe;
            this.ingredients = recipes.get(recipe);
            this.hatch = hatch;
            this.store = store;
            int count = ingredients.size();
            offered = new long[count];
            held = new long[count];
            slotIngredient = new int[store.getSlots()];
            kinds = new ArrayList<>(count);
            amounts = new ArrayList<>(count);
            for (int ingredient = 0; ingredient < count; ingredient++) {
                this.kinds.add(new ArrayList<>(1));
                amounts.add(new ArrayList<>(1));
            }
            for (int slot = 0; slot < slotIngredient.length; slot++) {
                ItemStack stack = store.getStackInSlot(slot);
                int ingredient = stack.isEmpty() || !lets(hatch, stack) ? -1 : ingredientOf(recipe, stack, row(stack));
                slotIngredient[slot] = ingredient;
                if (ingredient >= 0) {
                    offered[ingredient] += stack.getCount();
                    tally(ingredient, stack);
                }
            }
            int free = 0;
            boolean fuelHeld = false;
            for (int slot = 0; slot < hatch.getSlots(); slot++) {
                ItemStack stack = hatch.getStackInSlot(slot);
                if (stack.isEmpty()) {
                    free++;
                    continue;
                }
                int ingredient = ingredientOf(recipe, stack, row(stack));
                if (ingredient >= 0) {
                    held[ingredient] += stack.getCount();
                }
                fuelHeld |= loose.test(stack);
            }
            int lacking = 0;
            for (int ingredient = 0; ingredient < count; ingredient++) {
                if (offered[ingredient] == 0 && held[ingredient] == 0 && couldCome(ingredient)) {
                    lacking++;
                }
            }
            empty = free;
            missing = lacking;
            keep = lacking + (keepsASlotForTheLoose && !fuelHeld ? 1 : 0);
        }

        /** Whether the hatch would take any item of an ingredient: no slot waits for one its Filter keeps out. */
        private boolean couldCome(int ingredient) {
            for (ItemStack item : ingredients.get(ingredient).ingredient().getItems()) {
                if (lets(hatch, item)) {
                    return true;
                }
            }
            return false;
        }

        private void tally(int ingredient, ItemStack stack) {
            List<ItemStack> seen = kinds.get(ingredient);
            for (int kind = 0; kind < seen.size(); kind++) {
                if (ItemStack.isSameItemSameComponents(seen.get(kind), stack)) {
                    amounts.get(ingredient).get(kind)[0] += stack.getCount();
                    return;
                }
            }
            seen.add(stack);
            amounts.get(ingredient).add(new long[] {stack.getCount()});
        }

        boolean run() {
            long most = Long.MAX_VALUE;
            long perRecipe = 0;
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                if (offered[ingredient] > 0) {
                    most = Math.min(most, (held[ingredient] + offered[ingredient]) / count(ingredient));
                    perRecipe += count(ingredient);
                }
            }
            if (most == Long.MAX_VALUE || most <= 0) {
                return false;
            }
            // What the store offers has to fit in the hatch's slots, so the multiple is never more
            // than their room: the halving below starts from there, not from the store's depth.
            long room = 0;
            for (int slot = 0; slot < hatch.getSlots(); slot++) {
                room += hatch.getSlotLimit(slot);
            }
            most = Math.min(most, room / perRecipe);
            long times = most;
            if (!fits(times)) {
                // Fitting is monotone (a bigger multiple places everything a smaller one did and
                // more), so the largest that fits is found by halving.
                long can = 0;
                long cannot = most;
                while (cannot - can > 1) {
                    long middle = (can + cannot) >>> 1;
                    if (fits(middle)) {
                        can = middle;
                    } else {
                        cannot = middle;
                    }
                }
                times = can;
            }
            if (times <= 0) {
                return false;
            }
            int[] budget = {Math.max(0, empty - keep)};
            boolean moved = false;
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                long want = wanted(ingredient, times);
                for (int slot = 0; slot < slotIngredient.length && want > 0; slot++) {
                    if (slotIngredient[slot] != ingredient) {
                        continue;
                    }
                    long took = move(hatch, store, slot, want, budget);
                    moved |= took > 0;
                    want -= took;
                }
            }
            return moved;
        }

        private long count(int ingredient) {
            return Math.max(1, ingredients.get(ingredient).count());
        }

        /** What the pull brings of one ingredient for {@code times} of the recipe; none of one the store lacks. */
        private long wanted(int ingredient, long times) {
            if (offered[ingredient] <= 0) {
                return 0;
            }
            return Math.max(0, count(ingredient) * times - held[ingredient]);
        }

        /**
         * Whether {@code times} of the recipe fit: the store's items, a kind at a time, laid into a
         * model of the hatch the way {@link #place} lays them, the slots holding the item first,
         * then empty ones, {@link #keep} of them left over.
         */
        private boolean fits(long times) {
            int slots = hatch.getSlots();
            ItemStack[] kind = new ItemStack[slots];
            long[] amount = new long[slots];
            for (int slot = 0; slot < slots; slot++) {
                kind[slot] = hatch.getStackInSlot(slot);
                amount[slot] = kind[slot].getCount();
            }
            int free = empty;
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                long need = wanted(ingredient, times);
                List<ItemStack> seen = kinds.get(ingredient);
                for (int sort = 0; sort < seen.size() && need > 0; sort++) {
                    ItemStack stack = seen.get(sort);
                    long left = Math.min(need, amounts.get(ingredient).get(sort)[0]);
                    need -= left;
                    for (int slot = 0; slot < slots && left > 0; slot++) {
                        if (!kind[slot].isEmpty() && ItemStack.isSameItemSameComponents(kind[slot], stack)) {
                            long put = Math.min(left, Math.max(0, hatch.limitFor(slot, stack) - amount[slot]));
                            amount[slot] += put;
                            left -= put;
                        }
                    }
                    for (int slot = 0; slot < slots && left > 0; slot++) {
                        if (kind[slot].isEmpty()) {
                            if (free <= keep) {
                                return false;
                            }
                            long put = Math.min(left, hatch.limitFor(slot, stack));
                            kind[slot] = stack;
                            amount[slot] = put;
                            left -= put;
                            free--;
                        }
                    }
                    if (left > 0) {
                        return false;
                    }
                }
                if (need > 0) {
                    return false;
                }
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ the fuel's pull

    /**
     * What passes {@link #loose} and is no recipe's ingredient: into the slots already holding it,
     * and into empty ones while the hatch holds it in fewer than {@link #looseSlots} slots and
     * the slots kept for missing ingredients stay empty.
     */
    private boolean pullLoose(MachineItemHandler hatch, IItemHandler store, int keep) {
        int holding = 0;
        int empty = 0;
        for (int slot = 0; slot < hatch.getSlots(); slot++) {
            ItemStack stack = hatch.getStackInSlot(slot);
            if (stack.isEmpty()) {
                empty++;
            } else if (loose.test(stack)) {
                holding++;
            }
        }
        int newSlots = looseSlots == Integer.MAX_VALUE ? empty : Math.max(0, looseSlots - holding);
        int[] budget = {Math.max(0, Math.min(newSlots, empty - keep))};
        boolean moved = false;
        for (int slot = 0; slot < store.getSlots(); slot++) {
            ItemStack stack = store.getStackInSlot(slot);
            if (stack.isEmpty() || !loose.test(stack) || isIngredient(stack)) {
                continue;
            }
            moved |= move(hatch, store, slot, Long.MAX_VALUE, budget) > 0;
        }
        return moved;
    }

    private boolean isIngredient(ItemStack stack) {
        int[] row = row(stack);
        for (int recipe = 0; recipe < recipes.size(); recipe++) {
            if (ingredientOf(recipe, stack, row) >= 0) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ moving

    /**
     * Up to {@code want} items out of one store slot into the hatch, the slot asked again while
     * the hatch took all it gave ({@link Movers#ASKS_PER_SLOT}), the hatch's empty slots spent
     * out of {@code budget}. What it moved.
     */
    private static long move(MachineItemHandler hatch, IItemHandler store, int slot, long want, int[] budget) {
        long moved = 0;
        for (int ask = 0; ask < Movers.ASKS_PER_SLOT && moved < want; ask++) {
            ItemStack offered = store.extractItem(slot, Movers.offerable(want - moved), true);
            if (offered.isEmpty()) {
                break;
            }
            ItemStack left = place(hatch, offered, budget[0], true, null);
            int movable = offered.getCount() - left.getCount();
            if (movable <= 0) {
                break;
            }
            ItemStack taken = store.extractItem(slot, movable, false);
            if (taken.isEmpty()) {
                break;
            }
            int got = taken.getCount();
            place(hatch, taken, budget[0], false, budget);
            moved += got;
            if (!left.isEmpty() || got < movable) {
                break;
            }
        }
        return moved;
    }

    /**
     * Lays a stack into the hatch: the slots already holding the item first, then at most
     * {@code newSlots} empty ones; what did not go in comes back. A real laying spends the empty
     * slots it used out of {@code spend}.
     */
    private static ItemStack place(MachineItemHandler hatch, ItemStack stack, int newSlots, boolean simulate,
                                   int[] spend) {
        ItemStack left = stack;
        for (int slot = 0; slot < hatch.getSlots() && !left.isEmpty(); slot++) {
            ItemStack there = hatch.getStackInSlot(slot);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, left)) {
                left = hatch.insertItem(slot, left, simulate);
            }
        }
        int used = 0;
        for (int slot = 0; slot < hatch.getSlots() && !left.isEmpty() && used < newSlots; slot++) {
            if (hatch.getStackInSlot(slot).isEmpty()) {
                ItemStack before = left;
                left = hatch.insertItem(slot, left, simulate);
                if (left.getCount() != before.getCount() || left.isEmpty()) {
                    used++;
                }
            }
        }
        if (!simulate && spend != null) {
            spend[0] = Math.max(0, spend[0] - used);
        }
        return left;
    }

    // ------------------------------------------------------------------ the table

    private int[] row(ItemStack stack) {
        return table.computeIfAbsent(stack.getItem(), item -> {
            int[] row = new int[recipes.size()];
            for (int recipe = 0; recipe < row.length; recipe++) {
                row[recipe] = byItem[recipe] ? firstFit(recipes.get(recipe), stack) : -1;
            }
            return row;
        });
    }

    /** Which ingredient of a recipe the stack is, the first it fits, or -1. */
    private int ingredientOf(int recipe, ItemStack stack, int[] row) {
        return byItem[recipe] ? row[recipe] : firstFit(recipes.get(recipe), stack);
    }

    private static int firstFit(List<SizedIngredient> ingredients, ItemStack stack) {
        for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
            if (ingredients.get(ingredient).ingredient().test(stack)) {
                return ingredient;
            }
        }
        return -1;
    }
}
