package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.Largest;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What an item input hatch takes of its own accord for its controller, and the pull that takes
 * it: only items a recipe of the controller uses, one recipe a pass in that
 * recipe's ratio (the largest multiple of it that can be had, and nothing else), a
 * slot kept free for every ingredient nobody has brought yet. Pipes, pads and hands still put
 * anything in; this is the hatch's own pull alone.
 *
 * <p>Before, the pull took whatever the store listed first, so a hatch beside one chest of iron
 * dust and calcite blend filled every slot with dust and the lot never started.
 *
 * <p>Cost: a pass reads every slot of the store once and looks each item up in a table built once
 * per item kind (every ingredient tested once for it); the slots no recipe takes from are not
 * looked at again. The multiple is found by halving from the hatch's room down, each step laying
 * the recipe's item KINDS (one or two, not the store's slots) into a model of the hatch's slots:
 * about fifteen steps of a dozen slots for the largest hatch. A recipe that cannot run once on
 * what is there costs one comparison an ingredient, and one that does not fit one such search.
 */
public final class HatchIntake {
    /** A controller that has not said what its hatches take: anything, as before. */
    public static final HatchIntake ANYTHING = new HatchIntake(List.of(), stack -> true, Integer.MAX_VALUE, false, null);

    private final List<List<SizedIngredient>> recipes;
    private final Predicate<ItemStack> loose;
    private final int looseSlots;
    private final boolean keepsASlotForTheLoose;
    /** Pulled after all of this, with a slot kept for it while the hatch holds none of it. */
    private final @Nullable HatchIntake beside;
    /** Per recipe: whether every ingredient of it matches by item alone, so the table may answer for it. */
    private final boolean[] byItem;
    /** Per item kind: for every recipe, the ingredient it is (the first it fits), or -1. */
    private final Map<Item, int[]> table = new IdentityHashMap<>();

    private HatchIntake(List<List<SizedIngredient>> recipes, Predicate<ItemStack> loose, int looseSlots,
                        boolean keepsASlotForTheLoose, @Nullable HatchIntake beside) {
        this.recipes = recipes.stream().filter(list -> !list.isEmpty()).map(List::copyOf).toList();
        this.loose = loose;
        this.looseSlots = looseSlots;
        this.keepsASlotForTheLoose = keepsASlotForTheLoose;
        this.beside = beside;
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
        return new HatchIntake(recipes, stack -> false, 0, false, null);
    }

    /**
     * These recipes, and beside them an item taken with no recipe into one slot at most, with a
     * slot kept for it while the hatch holds none: the Crude Blast Furnace's fuel.
     */
    public static HatchIntake recipesAndFuel(List<List<SizedIngredient>> recipes, Predicate<ItemStack> fuel) {
        return new HatchIntake(recipes, fuel, 1, true, null);
    }

    /** No recipe, only what passes {@code takes}, into every slot, a slot for each kind there is before a second for one: what a furnace smelts. */
    public static HatchIntake anyOf(Predicate<ItemStack> takes) {
        return new HatchIntake(List.of(), takes, Integer.MAX_VALUE, false, null);
    }

    /**
     * What passes {@code takes}, into every slot, and beside it the fuel as in {@link #recipesAndFuel}: into one slot at most,
     * with one kept for it while the hatch holds none. The Crude Blast Furnace set to smelting.
     */
    public static HatchIntake anyOfAndFuel(Predicate<ItemStack> takes, Predicate<ItemStack> fuel) {
        return new HatchIntake(List.of(), stack -> takes.test(stack) && !fuel.test(stack), Integer.MAX_VALUE, false,
                new HatchIntake(List.of(), fuel, 1, false, null));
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
        return loose.test(stack) || beside != null && beside.takes(stack);
    }

    /**
     * Pulls out of {@code store} into {@code hatch} what this intake takes; {@code floor} as for {@link Movers#pullSlot}. True
     * when anything moved.
     */
    public boolean pull(MachineItemHandler hatch, IItemHandler store, Consumer<ItemStack> floor) {
        if (this == ANYTHING) {
            return Movers.pullItems(hatch, store, floor);
        }
        boolean moved = false;
        int keep = 0;
        if (!recipes.isEmpty()) {
            List<Offer> offers = offers(hatch, store);
            boolean first = true;
            for (int recipe : ranked(hatch, offers)) {
                Pull pull = new Pull(recipe, hatch, store, offers, floor);
                boolean settled = pull.run();
                if (first || settled) {
                    // The slots the fuel leaves alone are those of the recipe that is being gathered.
                    keep = pull.missing;
                    first = false;
                }
                if (settled) {
                    moved = pull.moved;
                    break;
                }
            }
        }
        if (beside != null && !beside.isIn(hatch)) {
            keep++;
        }
        if (looseSlots > 0) {
            moved |= pullLoose(hatch, store, keep, floor);
        }
        return beside != null && beside.pull(hatch, store, floor) || moved;
    }

    /** Whether the hatch holds anything of this already. */
    private boolean isIn(IItemHandler hatch) {
        for (int slot = 0; slot < hatch.getSlots(); slot++) {
            if (takes(hatch.getStackInSlot(slot))) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ which recipe

    /** A slot of the store that gives an ingredient of some recipe: which slot, what is in it, and its row of the table. */
    private record Offer(int slot, ItemStack stack, int[] row) {
    }

    /**
     * What the store has for any recipe. What the hatch's Filter keeps out is not on offer: a recipe
     * that needs it would win and bring nothing. Nor is what the store shows and does not give, a
     * machine's own input slots seen through the face its products come out of.
     */
    private List<Offer> offers(IItemHandler hatch, IItemHandler store) {
        List<Offer> offers = new ArrayList<>();
        for (int slot = 0; slot < store.getSlots(); slot++) {
            ItemStack stack = store.getStackInSlot(slot);
            if (!stack.isEmpty() && isIngredient(stack) && lets(hatch, stack) && !store.extractItem(slot, 1, true).isEmpty()) {
                offers.add(new Offer(slot, stack, row(stack)));
            }
        }
        return offers;
    }

    /**
     * The recipes the pull tries, one after the other until one is settled: first the one whose
     * ingredients the store offers the most kinds of; a tie goes to the one whose ingredients the
     * hatch holds the most kinds of, then to the one with the fewest ingredients neither has, then
     * to the first. One that cannot run a single time on what is offered and held is passed over: a
     * dust left over from another recipe won every pass and brought nothing, and the machine stood
     * beside a full chest. Gate {@code HatchIntakeTests.aLeftoverTooSmallForItsRecipeStopsNoOther}.
     */
    private List<Integer> ranked(IItemHandler hatch, List<Offer> offers) {
        int count = recipes.size();
        long[][] offered = new long[count][];
        long[][] held = new long[count][];
        for (int recipe = 0; recipe < count; recipe++) {
            offered[recipe] = new long[recipes.get(recipe).size()];
            held[recipe] = new long[offered[recipe].length];
        }
        for (Offer offer : offers) {
            count(offered, offer.stack(), offer.row());
        }
        for (int slot = 0; slot < hatch.getSlots(); slot++) {
            ItemStack stack = hatch.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                count(held, stack, row(stack));
            }
        }
        int[][] scores = new int[count][];
        List<Integer> ranked = new ArrayList<>();
        for (int recipe = 0; recipe < count; recipe++) {
            int kinds = 0;
            int holds = 0;
            int missing = 0;
            boolean once = true;
            for (int ingredient = 0; ingredient < offered[recipe].length; ingredient++) {
                long there = offered[recipe][ingredient];
                long here = held[recipe][ingredient];
                kinds += there > 0 ? 1 : 0;
                holds += here > 0 ? 1 : 0;
                missing += there == 0 && here == 0 ? 1 : 0;
                once &= there == 0 || there + here >= recipes.get(recipe).get(ingredient).count();
            }
            if (kinds > 0 && once) {
                scores[recipe] = new int[] {kinds, holds, -missing};
                ranked.add(recipe);
            }
        }
        ranked.sort((a, b) -> Arrays.compare(scores[b], scores[a]));
        return ranked;
    }

    /** Adds a stack to the ingredient it is of every recipe. */
    private void count(long[][] amounts, ItemStack stack, int[] row) {
        for (int recipe = 0; recipe < amounts.length; recipe++) {
            int ingredient = ingredientOf(recipe, stack, row);
            if (ingredient >= 0) {
                amounts[recipe][ingredient] += stack.getCount();
            }
        }
    }

    /** Whether the hatch takes an item at all: its Filter's word, the same for each of its slots. */
    private static boolean lets(IItemHandler hatch, ItemStack stack) {
        return hatch.getSlots() > 0 && hatch.isItemValid(0, stack);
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
        final Consumer<ItemStack> floor;
        final List<Offer> offers;
        /** Per offer: the ingredient of this recipe it is, or -1, and which of that one's kinds. */
        final int[] offerIngredient;
        final int[] offerKind;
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
        /** Whether anything went into the hatch. */
        boolean moved;

        Pull(int recipe, MachineItemHandler hatch, IItemHandler store, List<Offer> offers, Consumer<ItemStack> floor) {
            this.offers = offers;
            this.ingredients = recipes.get(recipe);
            this.hatch = hatch;
            this.store = store;
            this.floor = floor;
            int count = ingredients.size();
            offered = new long[count];
            held = new long[count];
            offerIngredient = new int[offers.size()];
            offerKind = new int[offers.size()];
            kinds = new ArrayList<>(count);
            amounts = new ArrayList<>(count);
            for (int ingredient = 0; ingredient < count; ingredient++) {
                this.kinds.add(new ArrayList<>(1));
                amounts.add(new ArrayList<>(1));
            }
            for (int offer = 0; offer < offerIngredient.length; offer++) {
                ItemStack stack = offers.get(offer).stack();
                int ingredient = ingredientOf(recipe, stack, offers.get(offer).row());
                offerIngredient[offer] = ingredient;
                if (ingredient >= 0) {
                    offered[ingredient] += stack.getCount();
                    offerKind[offer] = tally(ingredient, stack);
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

        /** Counts a stack to the kind it is of; says which of the ingredient's that is. */
        private int tally(int ingredient, ItemStack stack) {
            List<ItemStack> seen = kinds.get(ingredient);
            for (int kind = 0; kind < seen.size(); kind++) {
                if (ItemStack.isSameItemSameComponents(seen.get(kind), stack)) {
                    amounts.get(ingredient).get(kind)[0] += stack.getCount();
                    return kind;
                }
            }
            // A copy: the store may show the very stack it keeps, and that is nothing any more once it is pulled.
            seen.add(stack.copyWithCount(1));
            amounts.get(ingredient).add(new long[] {stack.getCount()});
            return seen.size() - 1;
        }

        /**
         * Whether the pass is this recipe's: something moved, or the hatch already holds all it has
         * room for of it, and then nothing else comes in beside it. False when not one of it fits
         * into the hatch or the store kept what it had promised: the next recipe is asked.
         */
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
            int times = Largest.thatFits((int) Math.min(Integer.MAX_VALUE, Math.min(most, room / perRecipe)), this::fits);
            if (times <= 0) {
                return false;
            }
            int[] budget = {Math.max(0, empty - keep)};
            boolean wants = false;
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                long want = wanted(ingredient, times);
                wants |= want > 0;
                // A kind at a time and no more of it than was laid in fits(): taken as they lie in the store, one each of four
                // kinds had the slot of the other ingredient, and the machine never ran again. Gate
                // HatchIntakeTests.theKindsOfOneIngredientLeaveTheOtherItsSlot.
                for (int kind = 0; kind < kinds.get(ingredient).size() && want > 0; kind++) {
                    ItemStack one = kinds.get(ingredient).get(kind);
                    long left = Math.min(want, amounts.get(ingredient).get(kind)[0]);
                    want -= left;
                    for (int offer = 0; offer < offerIngredient.length && left > 0; offer++) {
                        if (offerIngredient[offer] != ingredient || offerKind[offer] != kind) {
                            continue;
                        }
                        long took = move(hatch, store, offers.get(offer).slot(), left,
                                stack -> ItemStack.isSameItemSameComponents(stack, one), budget, floor);
                        moved |= took > 0;
                        left -= took;
                    }
                }
            }
            return moved || !wants;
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
        private boolean fits(int times) {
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
     * the slots kept for missing ingredients stay empty. Where it may have every slot, each kind the store has gets one
     * before any gets a second: a store with no end of sand would leave none for the ore beside it.
     */
    private boolean pullLoose(MachineItemHandler hatch, IItemHandler store, int keep, Consumer<ItemStack> floor) {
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
        for (int slot = 0; looseSlots == Integer.MAX_VALUE && budget[0] > 0 && slot < store.getSlots(); slot++) {
            ItemStack stack = store.getStackInSlot(slot);
            if (!stack.isEmpty() && isLoose(stack) && !holds(hatch, stack)) {
                int[] one = {1};
                moved |= move(hatch, store, slot, Long.MAX_VALUE, this::isLoose, one, floor) > 0;
                budget[0] -= 1 - one[0];
            }
        }
        for (int slot = 0; slot < store.getSlots(); slot++) {
            ItemStack stack = store.getStackInSlot(slot);
            if (!stack.isEmpty() && isLoose(stack)) {
                moved |= move(hatch, store, slot, Long.MAX_VALUE, this::isLoose, budget, floor) > 0;
            }
        }
        return moved;
    }

    private static boolean holds(IItemHandler hatch, ItemStack stack) {
        for (int slot = 0; slot < hatch.getSlots(); slot++) {
            if (ItemStack.isSameItemSameComponents(hatch.getStackInSlot(slot), stack)) {
                return true;
            }
        }
        return false;
    }

    private boolean isLoose(ItemStack stack) {
        return loose.test(stack) && !isIngredient(stack);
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
     * out of {@code budget}. What it moved. The store may be a list that closes up as a place in it empties: whatever
     * is not {@code asked} for has moved up into this one and stays.
     */
    private static long move(MachineItemHandler hatch, IItemHandler store, int slot, long want, Predicate<ItemStack> asked,
                             int[] budget, Consumer<ItemStack> floor) {
        return Movers.pullSlot(store, slot, want, (stack, simulate) -> asked.test(stack)
                ? place(hatch, stack, budget[0], simulate, simulate ? null : budget) : stack, floor);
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
